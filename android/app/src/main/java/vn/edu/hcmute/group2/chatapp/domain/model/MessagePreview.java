package vn.edu.hcmute.group2.chatapp.domain.model;

import androidx.annotation.Nullable;
import java.util.Objects;

public final class MessagePreview {
    private final String messageId;
    private final long sequence;
    private final String senderId;
    private final MessageType type;
    @Nullable private final String text;
    private final long createdAtMs;

    public MessagePreview(
            String messageId,
            long sequence,
            String senderId,
            MessageType type,
            @Nullable String text,
            long createdAtMs) {
        this.messageId = Objects.requireNonNull(messageId, "messageId");
        this.sequence = sequence;
        this.senderId = Objects.requireNonNull(senderId, "senderId");
        this.type = Objects.requireNonNull(type, "type");
        this.text = text;
        this.createdAtMs = createdAtMs;
    }

    public String getMessageId() { return messageId; }
    public long getSequence() { return sequence; }
    public String getSenderId() { return senderId; }
    public MessageType getType() { return type; }
    @Nullable public String getText() { return text; }
    public long getCreatedAtMs() { return createdAtMs; }
}
