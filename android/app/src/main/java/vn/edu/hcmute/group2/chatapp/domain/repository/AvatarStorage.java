package vn.edu.hcmute.group2.chatapp.domain.repository;

import android.net.Uri;
import com.google.android.gms.tasks.Task;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;

public interface AvatarStorage {
    // TV4 supplies the authorized uploader and returns metadata only after the object is uploaded.
    Task<AvatarRef> uploadUserAvatar(Uri source);
}
