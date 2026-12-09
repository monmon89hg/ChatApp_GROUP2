package vn.edu.hcmute.group2.chatapp.data.local;

import androidx.lifecycle.LiveData;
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(PendingMessageEntity entity);

    @Query("UPDATE pending_messages SET state = :state, attemptCount = :attemptCount, "
            + "lastErrorCode = :lastErrorCode WHERE uid = :uid AND conversationId = :conversationId "
            + "AND messageId = :messageId")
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
