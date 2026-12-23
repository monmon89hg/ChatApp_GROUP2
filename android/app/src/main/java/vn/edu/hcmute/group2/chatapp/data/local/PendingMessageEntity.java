package vn.edu.hcmute.group2.chatapp.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;

@Entity(
        tableName = "pending_messages",
        primaryKeys = {"uid", "conversationId", "messageId"})
public final class PendingMessageEntity {
    @NonNull public String uid;
    @NonNull public String conversationId;
    @NonNull public String messageId;
    @NonNull public String type;
    @Nullable public String text;
    @Nullable public String replyTo;
    @Nullable public String attachmentJson;
    @Nullable public String localFilePath;
    @NonNull public String state;
    public long localCreatedAtMs;
    public int attemptCount;
    @Nullable public String lastErrorCode;

    public PendingMessageEntity(
            @NonNull String uid,
            @NonNull String conversationId,
            @NonNull String messageId,
            @NonNull String type,
            @Nullable String text,
            @Nullable String attachmentJson,
            @Nullable String localFilePath,
            @NonNull String state,
            long localCreatedAtMs,
            int attemptCount,
            @Nullable String lastErrorCode) {
        this.uid = uid;
        this.conversationId = conversationId;
        this.messageId = messageId;
        this.type = type;
        this.text = text;
        this.attachmentJson = attachmentJson;
        this.localFilePath = localFilePath;
        this.state = state;
        this.localCreatedAtMs = localCreatedAtMs;
        this.attemptCount = attemptCount;
        this.lastErrorCode = lastErrorCode;
    }
}
