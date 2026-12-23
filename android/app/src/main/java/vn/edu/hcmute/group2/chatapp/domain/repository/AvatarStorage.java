package vn.edu.hcmute.group2.chatapp.domain.repository;

import android.graphics.Bitmap;
import android.net.Uri;
import com.google.android.gms.tasks.Task;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;

public interface AvatarStorage {
    // Never store a signed URL or token in a profile.
    Task<AvatarRef> uploadUserAvatar(Uri source);
    Task<Bitmap> downloadUserAvatar(String userId, AvatarRef ref);
}
