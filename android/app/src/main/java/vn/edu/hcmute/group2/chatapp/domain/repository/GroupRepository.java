package vn.edu.hcmute.group2.chatapp.domain.repository;

import com.google.android.gms.tasks.Task;
import java.util.List;
import vn.edu.hcmute.group2.chatapp.domain.model.Conversation;

public interface GroupRepository {
    /** Creates with exactly two distinct UIDs, including the authenticated owner. */
    Task<String> createGroup(String title, List<String> memberIds);
    /**
     * Additive stable-ID API. Implementations must return the existing same request without
     * rewriting it, or CONFLICT for a different request. Never fall back to generating an ID.
     * Legacy implementations remain source-compatible but explicitly do not support recovery.
     */
    default Task<String> createGroup(String conversationId, String title, List<String> memberIds) {
        return com.google.android.gms.tasks.Tasks.forException(
                new vn.edu.hcmute.group2.chatapp.domain.model.AppException(
                        vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode.CONFLICT));
    }
    Task<Void> renameGroup(String conversationId, String title);
    Task<Void> addMember(String conversationId, String peerUid);
    Task<Void> removeMember(String conversationId, String peerUid);
    /** Close an owner-only group without deleting conversation history. */
    Task<Void> closeEmptyGroup(String conversationId);
    Task<Void> leaveGroup(String conversationId);
    Task<Void> transferOwnership(String conversationId, String newOwnerUid);
    /** One current group, not the limited conversation-list window. */
    Subscription observeGroup(String conversationId, DataObserver<Conversation> observer);
}
