package vn.edu.hcmute.group2.chatapp.domain.repository;

import com.google.android.gms.tasks.Task;
import java.util.List;
import vn.edu.hcmute.group2.chatapp.domain.model.Conversation;

public interface GroupRepository {
    Task<String> createGroup(String title, List<String> memberIds);
    Task<Void> renameGroup(String conversationId, String title);
    Task<Void> addMember(String conversationId, String peerUid);
    Task<Void> removeMember(String conversationId, String peerUid);
    Task<Void> leaveGroup(String conversationId);
    Task<Void> transferOwnership(String conversationId, String newOwnerUid);
    /** One current group, not the limited conversation-list window. */
    Subscription observeGroup(String conversationId, DataObserver<Conversation> observer);
}
