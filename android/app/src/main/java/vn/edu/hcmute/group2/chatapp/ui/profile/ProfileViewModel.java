package vn.edu.hcmute.group2.chatapp.ui.profile;

import android.app.Application;
import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.AccountInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.domain.repository.AvatarStorage;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class ProfileViewModel extends AndroidViewModel {
    private static final String DRAFT_NAME = "profileDraftName";
    private final ChatApplication app;
    private final SavedStateHandle saved;
    private final ExecutorService imageIo = Executors.newSingleThreadExecutor();
    private final String owner;

    final MutableLiveData<UserProfile> profile = new MutableLiveData<>();
    final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    final MutableLiveData<Integer> notice = new MutableLiveData<>(0);
    final MutableLiveData<Integer> avatarNotice = new MutableLiveData<>(0);
    final MutableLiveData<AvatarPreview> preview = new MutableLiveData<>();
    final MutableLiveData<Boolean> savedSuccessfully = new MutableLiveData<>(false);
    private AvatarRef uploadedAvatar;
    private boolean cleared;

    public ProfileViewModel(Application application, SavedStateHandle handle) {
        super(application);
        app = (ChatApplication) application;
        saved = handle;
        FirebaseUser user = currentUser();
        owner = user == null ? null : user.getUid();
    }

    void load() {
        if (owner == null || isBusy()) {
            return;
        }
        busy.setValue(true);
        notice.setValue(0);
        app.accounts().getProfile(owner).addOnCompleteListener(task -> {
            if (!sameSession()) {
                return;
            }
            busy.setValue(false);
            if (task.isSuccessful()) {
                profile.setValue(task.getResult());
            } else {
                notice.setValue(AccountUi.errorText(task.getException()));
            }
        });
    }

    String phone() {
        FirebaseUser user = currentUser();
        return user == null ? null : user.getPhoneNumber();
    }

    String draft() {
        return saved.get(DRAFT_NAME);
    }

    void setDraft(String value) {
        saved.set(DRAFT_NAME, value);
    }

    boolean hasChanges(String draft) {
        UserProfile original = profile.getValue();
        return original != null && (!original.getDisplayName().equals(AccountInput.trimmedName(draft)) || preview.getValue() != null);
    }

    boolean canSave(String draft) {
        UserProfile original = profile.getValue();
        if (original == null || isBusy()) return false;
        try {
            String name = AccountInput.displayName(draft);
            return !original.getDisplayName().equals(name) || (preview.getValue() != null && hasAvatarStorage());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    boolean hasAvatarStorage() { return app.avatarStorage() != null; }

    boolean isBusy() { return Boolean.TRUE.equals(busy.getValue()); }

    void chooseAvatar(Uri uri) {
        if (isBusy()) {
            return;
        }
        busy.setValue(true);
        avatarNotice.setValue(0);
        Tasks.call(imageIo, () -> decodePreview(app.getContentResolver(), uri))
                .addOnCompleteListener(task -> {
                    if (!sameSession()) {
                        return;
                    }
                    busy.setValue(false);
                    if (task.isSuccessful() && task.getResult() != null) {
                        uploadedAvatar = null;
                        preview.setValue(new AvatarPreview(uri, task.getResult()));
                    } else {
                        avatarNotice.setValue(R.string.profile_avatar_invalid);
                    }
                });
    }

    void discardAvatar() {
        uploadedAvatar = null;
        preview.setValue(null);
        avatarNotice.setValue(0);
    }

    void save(String draft) {
        if (!canSave(draft)) {
            return;
        }
        busy.setValue(true);
        notice.setValue(0);
        AvatarPreview selected = preview.getValue();
        AvatarStorage storage = app.avatarStorage();
        // A local preview must never prevent the user saving their display name.
        Task<AvatarRef> upload = storage != null && selected != null && uploadedAvatar == null
                ? storage.uploadUserAvatar(selected.uri) : Tasks.forResult(uploadedAvatar);
        upload.onSuccessTask(avatar -> {
            if (!sameSession()) {
                return Tasks.forException(new IllegalStateException("Session ended"));
            }
            uploadedAvatar = avatar;
            return app.accounts().saveProfile(draft, avatar);
        }).addOnCompleteListener(task -> {
            if (!sameSession()) {
                return;
            }
            busy.setValue(false);
            if (task.isSuccessful()) {
                savedSuccessfully.setValue(true);
            } else {
                notice.setValue(AccountUi.errorText(task.getException()));
            }
        });
    }

    private FirebaseUser currentUser() {
        return Objects.requireNonNull(app.auth()).getCurrentUser();
    }

    private boolean sameSession() {
        FirebaseUser user = currentUser();
        return !cleared && user != null && user.getUid().equals(owner);
    }

    @Nullable
    private static Bitmap decodePreview(ContentResolver resolver, Uri uri) throws IOException {
        if (!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()) || !allowedType(resolver.getType(uri))) {
            return null;
        }
        try (InputStream stream = resolver.openInputStream(uri)) {
            if (stream == null) {
                return null;
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int length;
            while ((length = stream.read(buffer)) != -1) {
                if (bytes.size() + length > AccountInput.AVATAR_LIMIT_BYTES) {
                    return null;
                }
                bytes.write(buffer, 0, length);
            }
            byte[] data = bytes.toByteArray();
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || !allowedType(bounds.outMimeType)) {
                return null;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / options.inSampleSize > 384) {
                options.inSampleSize *= 2;
            }
            return BitmapFactory.decodeByteArray(data, 0, data.length, options);
        }
    }

    private static boolean allowedType(@Nullable String mime) {
        return "image/jpeg".equals(mime) || "image/png".equals(mime) || "image/webp".equals(mime);
    }

    @Override
    protected void onCleared() {
        cleared = true;
        imageIo.shutdownNow();
    }

    static final class AvatarPreview {
        final Uri uri;
        final Bitmap bitmap;

        AvatarPreview(Uri uri, Bitmap bitmap) {
            this.uri = uri;
            this.bitmap = bitmap;
        }
    }
}
