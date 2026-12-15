package vn.edu.hcmute.group2.chatapp.data.avatar;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.net.Uri;
import android.util.LruCache;
import androidx.annotation.MainThread;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.repository.AvatarStorage;

public final class SupabaseAvatarStorage implements AvatarStorage {
    private final ContentResolver resolver;
    private final FirebaseAuth auth;
    private final AvatarApi api;
    private final ExecutorService io = Executors.newFixedThreadPool(3);
    private final Map<AvatarRef, Task<Bitmap>> pending = new HashMap<>();
    private final LruCache<AvatarRef, Bitmap> cache = new LruCache<AvatarRef, Bitmap>(4 * 1024 * 1024) {
        @Override protected int sizeOf(AvatarRef ref, Bitmap value) { return value.getByteCount(); }
    };
    private volatile UserSession session;

    public SupabaseAvatarStorage(ContentResolver resolver, FirebaseAuth auth) {
        this(resolver, auth, new AvatarApi(AvatarApi::https));
    }

    SupabaseAvatarStorage(ContentResolver resolver, FirebaseAuth auth, AvatarApi api) {
        this.resolver = resolver;
        this.auth = auth;
        this.api = api;
        auth.addAuthStateListener(ignored -> currentSession());
    }

    @MainThread
    private UserSession currentSession() {
        FirebaseUser user = auth.getCurrentUser();
        String uid = user == null ? null : user.getUid();
        if (!Objects.equals(uid, session == null ? null : session.uid())) {
            session = uid == null ? null : new UserSession(uid);
            pending.clear();
            cache.evictAll();
        }
        return session;
    }

    @MainThread @Override public Task<AvatarRef> uploadUserAvatar(Uri source) {
        UserSession owner = currentSession();
        if (owner == null) return Tasks.forException(new AppException(ErrorCode.UNAUTHENTICATED));
        return Tasks.call(io, () -> {
            owner.check();
            AvatarImages.Picture picture;
            try {
                picture = AvatarImages.read(resolver, source);
            } catch (IOException | SecurityException e) {
                throw new AppException(ErrorCode.VALIDATION);
            }
            return api.upload(owner, picture);
        });
    }

    @MainThread @Override public Task<Bitmap> downloadUserAvatar(String userId, AvatarRef ref) {
        UserSession viewer = currentSession();
        if (viewer == null) return Tasks.forException(new AppException(ErrorCode.UNAUTHENTICATED));
        if (!ref.belongsToUser(userId)) return Tasks.forException(new AppException(ErrorCode.VALIDATION));
        Bitmap bitmap = cache.get(ref);
        if (bitmap != null) return Tasks.forResult(bitmap);
        Task<Bitmap> existing = pending.get(ref);
        if (existing != null) return existing;

        Task<Bitmap> load = Tasks.call(io, () -> {
            Bitmap result = AvatarImages.decode(api.download(viewer, userId, ref)).bitmap;
            viewer.check();
            return result;
        });
        pending.put(ref, load);
        load.addOnCompleteListener(done -> {
            if (currentSession() != viewer) return;
            pending.remove(ref);
            if (done.isSuccessful()) cache.put(ref, done.getResult());
        });
        return load;
    }

    private final class UserSession implements AvatarApi.Session {
        private final String uid;

        UserSession(String uid) { this.uid = uid; }

        @Override public String uid() { return uid; }

        @Override public void check() throws AppException {
            FirebaseUser user = auth.getCurrentUser();
            if (session != this || user == null || !uid.equals(user.getUid())) {
                throw new AppException(ErrorCode.UNAUTHENTICATED);
            }
        }

        @Override public String token(boolean refresh) throws AppException {
            FirebaseUser user = auth.getCurrentUser();
            if (user == null || !uid.equals(user.getUid())) throw new AppException(ErrorCode.UNAUTHENTICATED);
            try {
                String value = Tasks.await(user.getIdToken(refresh), 20, TimeUnit.SECONDS).getToken();
                if (value == null || value.isEmpty()) throw new AppException(ErrorCode.UNAUTHENTICATED);
                return value;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AppException(ErrorCode.NETWORK);
            } catch (ExecutionException | TimeoutException e) {
                throw new AppException(ErrorCode.NETWORK);
            }
        }
    }
}
