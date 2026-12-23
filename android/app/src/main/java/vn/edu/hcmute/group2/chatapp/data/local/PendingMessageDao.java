package vn.edu.hcmute.group2.chatapp.data.local;

import androidx.lifecycle.LiveData;
import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface PendingMessageDao {
    @Query("SELECT * FROM pending_messages WHERE uid = :uid AND conversationId = :conversationId "
            + "AND state != 'CANCELLED' ORDER BY localCreatedAtMs ASC, messageId ASC")
    LiveData<List<PendingMessageEntity>> observeByConversation(String uid, String conversationId);

    @Query("SELECT * FROM pending_messages WHERE uid = :uid AND state = 'QUEUED' "
            + "ORDER BY localCreatedAtMs ASC, messageId ASC")
    List<PendingMessageEntity> listQueuedForUser(String uid);

    @Query("UPDATE pending_messages SET state = 'QUEUED' WHERE uid = :uid AND state = 'SENDING'")
    void resetInterruptedSending(String uid);

    @Nullable
    @Query("SELECT * FROM pending_messages WHERE uid = :uid AND conversationId = :conversationId AND messageId = :messageId LIMIT 1")
    PendingMessageEntity getById(String uid, String conversationId, String messageId);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(PendingMessageEntity entity);

    @Query("UPDATE pending_messages SET state = 'SENDING', attemptCount = attemptCount + 1, lastErrorCode = NULL "
            + "WHERE uid = :uid AND conversationId = :conversationId AND messageId = :messageId AND state = 'QUEUED'")
    int claim(String uid, String conversationId, String messageId);

    @Query("UPDATE pending_messages SET attachmentJson = :attachmentJson WHERE uid = :uid "
            + "AND conversationId = :conversationId AND messageId = :messageId AND state = 'SENDING'")
    int updateAttachment(String uid, String conversationId, String messageId, String attachmentJson);

    @Query("UPDATE pending_messages SET state = 'CANCELLED' WHERE uid = :uid AND conversationId = :conversationId "
            + "AND messageId = :messageId AND state != 'SENT'")
    void cancel(String uid, String conversationId, String messageId);

    @Query("UPDATE pending_messages SET state = 'QUEUED', lastErrorCode = NULL WHERE uid = :uid "
            + "AND conversationId = :conversationId AND messageId = :messageId AND state = 'FAILED'")
    int retry(String uid, String conversationId, String messageId);

    @Query("UPDATE pending_messages SET state = :state, attemptCount = :attemptCount, "
            + "lastErrorCode = :lastErrorCode WHERE uid = :uid AND conversationId = :conversationId "
            + "AND messageId = :messageId AND state != 'CANCELLED' AND state != 'SENT'")
    void updateStatus(
            String uid,
            String conversationId,
            String messageId,
            String state,
            int attemptCount,
            String lastErrorCode);

    @Query("DELETE FROM pending_messages WHERE uid = :uid AND conversationId = :conversationId "
            + "AND messageId = :messageId")
    void delete(String uid, String conversationId, String messageId);
}
