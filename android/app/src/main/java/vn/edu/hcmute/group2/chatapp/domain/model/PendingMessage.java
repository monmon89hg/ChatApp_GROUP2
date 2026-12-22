package vn.edu.hcmute.group2.chatapp.domain.model;

import androidx.annotation.Nullable;
import java.util.Objects;

public final class PendingMessage {
    private final String uid;
    private final String conversationId;
    private final String messageId;
    private final MessageType type;
    @Nullable private final String text;
    @Nullable private final Attachment attachment;
    @Nullable private final String localFilePath;
    private final SendState state;
    private final long localCreatedAtMs;
    private final int attemptCount;
    @Nullable private final ErrorCode lastErrorCode;

    public final MessageExtras extras;

    public PendingMessage(
            String uid,
            String conversationId,
            String messageId,
            MessageType type,
            @Nullable String text,
            @Nullable Attachment attachment,
            @Nullable String localFilePath,
            SendState state,
            long localCreatedAtMs,
            int attemptCount,
            @Nullable ErrorCode lastErrorCode) {
        this(uid, conversationId, messageId, type, text, attachment, localFilePath, state, localCreatedAtMs, attemptCount, lastErrorCode, MessageExtras.EMPTY);
    }

    public PendingMessage(
            String uid,
            String conversationId,
            String messageId,
            MessageType type,
            @Nullable String text,
            @Nullable Attachment attachment,
            @Nullable String localFilePath,
            SendState state,
            long localCreatedAtMs,
            int attemptCount,
            @Nullable ErrorCode lastErrorCode,
            MessageExtras extras) {
        this.extras = extras;
        this.uid = Objects.requireNonNull(uid, "uid");
        this.conversationId = Objects.requireNonNull(conversationId, "conversationId");
        this.messageId = Objects.requireNonNull(messageId, "messageId");
        this.type = Objects.requireNonNull(type, "type");
        this.text = text;
        this.attachment = attachment;
        this.localFilePath = localFilePath;
        this.state = Objects.requireNonNull(state, "state");
        this.localCreatedAtMs = localCreatedAtMs;
        this.attemptCount = attemptCount;
        this.lastErrorCode = lastErrorCode;
    }

    public String getUid() { return uid; }
    public String getConversationId() { return conversationId; }
    public String getMessageId() { return messageId; }
    public MessageType getType() { return type; }
    @Nullable public String getText() { return text; }
    @Nullable public Attachment getAttachment() { return attachment; }
    @Nullable public String getLocalFilePath() { return localFilePath; }
    public SendState getState() { return state; }
    public long getLocalCreatedAtMs() { return localCreatedAtMs; }
    public int getAttemptCount() { return attemptCount; }
    @Nullable public ErrorCode getLastErrorCode() { return lastErrorCode; }
}
