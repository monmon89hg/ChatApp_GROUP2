package vn.edu.hcmute.group2.chatapp.domain.repository;

import com.google.android.gms.tasks.Task;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

public interface MediaStorage {
    /** Completes only after server confirmation of the deterministic object, never just a PUT acknowledgement. */
    Task<Attachment> upload(String conversationId, String messageId, MessageType type, String localFilePath);
    /** Membership-checked, same-project signed URL, expires after at most 300 seconds. Never persist it. */
    Task<String> download(String conversationId, String messageId);
}
