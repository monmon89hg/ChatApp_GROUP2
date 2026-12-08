package vn.edu.hcmute.group2.chatapp.domain.repository;

import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import java.util.List;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;

public interface AccountRepository extends UserRepository {
    Task<Void> ensureProfile(String defaultName, String locale);
    Task<Void> saveProfile(String displayName, @Nullable AvatarRef newAvatar);
    Task<List<UserProfile>> listContacts();
    Task<Boolean> isContact(String peerUid);
}
