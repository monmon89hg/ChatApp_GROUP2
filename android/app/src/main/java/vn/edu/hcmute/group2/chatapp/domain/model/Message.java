package vn.edu.hcmute.group2.chatapp.domain.model;

import androidx.annotation.Nullable;
import java.util.Objects;

public final class Message {
    private final String id;
    private final String conversationId;
    private final String senderId;
    private final MessageType type;
    @Nullable private final String text;
    @Nullable private final Attachment attachment;
    private final long sequence;
    private final long createdAtMs;

    public final MessageExtras extras;

    public Message(
            String id,
            String conversationId,
            String senderId,
            MessageType type,
            @Nullable String text,
            @Nullable Attachment attachment,
            long sequence,
            long createdAtMs) {
        this(id, conversationId, senderId, type, text, attachment, sequence, createdAtMs, MessageExtras.EMPTY);
    }

    public Message(
            String id,
            String conversationId,
            String senderId,
            MessageType type,
            @Nullable String text,
            @Nullable Attachment attachment,
            long sequence,
            long createdAtMs,
            MessageExtras extras) {
        this.extras = extras;
        this.id = Objects.requireNonNull(id, "id");
        this.conversationId = Objects.requireNonNull(conversationId, "conversationId");
        this.senderId = Objects.requireNonNull(senderId, "senderId");
        this.type = Objects.requireNonNull(type, "type");
        this.text = text;
        this.attachment = attachment;
        this.sequence = sequence;
        this.createdAtMs = createdAtMs;
    }

    public String getId() { return id; }
    public String getConversationId() { return conversationId; }
    public String getSenderId() { return senderId; }
    public MessageType getType() { return type; }
    @Nullable public String getText() { return text; }
    @Nullable public Attachment getAttachment() { return attachment; }
    public long getSequence() { return sequence; }
    public long getCreatedAtMs() { return createdAtMs; }
}
