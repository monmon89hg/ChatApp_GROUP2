package vn.edu.hcmute.group2.chatapp.domain.repository;

import com.google.android.gms.tasks.Task;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;

public interface UserRepository {
    Task<UserProfile> getProfile(String uid);
    Task<UserProfile> findUserByPhone(String phoneE164);
    Task<Void> addContact(String peerUid);
    Task<Void> removeContact(String peerUid);
}
