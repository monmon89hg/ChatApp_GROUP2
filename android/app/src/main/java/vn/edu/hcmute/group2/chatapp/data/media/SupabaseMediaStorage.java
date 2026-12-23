package vn.edu.hcmute.group2.chatapp.data.media;

import android.content.Context;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.io.File;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.domain.repository.MediaStorage;

public final class SupabaseMediaStorage implements MediaStorage {
    private final Context context;
    private final FirebaseAuth auth;
    private final MediaApi api;
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private volatile UserSession session;

    public SupabaseMediaStorage(Context context, FirebaseAuth auth) {
        this(context, auth, new MediaApi(MediaApi::https));
    }

    SupabaseMediaStorage(Context context, FirebaseAuth auth, MediaApi api) {
        this.context = context.getApplicationContext();
        this.auth = auth;
        this.api = api;
        auth.addAuthStateListener(ignored -> currentSession());
    }

    private synchronized UserSession currentSession() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) { session = null; return null; }
        if (session == null || session.user != user) session = new UserSession(user);
        return session;
    }

    @Override public Task<Attachment> upload(String cid, String mid, MessageType type, String localFilePath) {
        UserSession owner = currentSession();
        if (owner == null) return Tasks.forException(new AppException(ErrorCode.UNAUTHENTICATED));
        return Tasks.call(io, () -> {
            owner.check();
            File file = MediaFiles.ownedFile(context, localFilePath, owner.uid(), cid, mid);
            Attachment expected = MediaFiles.inspect(file, type, owner.uid(), cid, mid, file.getName());
            owner.check();
            return api.upload(owner, cid, mid, type, file, expected);
        });
    }

    @Override public Task<String> download(String cid, String mid) {
        UserSession viewer = currentSession();
        if (viewer == null) return Tasks.forException(new AppException(ErrorCode.UNAUTHENTICATED));
        return Tasks.call(io, () -> { viewer.check(); return api.download(viewer, cid, mid); });
    }

    private final class UserSession implements MediaApi.Session {
        private final FirebaseUser user;
        UserSession(FirebaseUser user) { this.user = user; }
        @Override public String uid() { return user.getUid(); }
        @Override public void check() throws AppException {
            if (session != this || auth.getCurrentUser() != user) throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        @Override public String token(boolean refresh) throws AppException {
            check();
            try {
                String value = Tasks.await(user.getIdToken(refresh), 20, TimeUnit.SECONDS).getToken();
                check();
                if (value == null || value.isEmpty()) throw new AppException(ErrorCode.UNAUTHENTICATED);
                return value;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AppException(ErrorCode.NETWORK);
            } catch (ExecutionException | TimeoutException e) { throw new AppException(ErrorCode.NETWORK); }
        }
    }
}
