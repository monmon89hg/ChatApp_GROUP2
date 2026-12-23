package vn.edu.hcmute.group2.chatapp.domain.model;

import java.util.Objects;

public final class MessageCursor {
    private final String conversationId;
    private final long beforeSequence;

    public MessageCursor(String conversationId, long beforeSequence) {
        this.conversationId = Objects.requireNonNull(conversationId, "conversationId");
        this.beforeSequence = beforeSequence;
    }

    public String getConversationId() { return conversationId; }
    public long getBeforeSequence() { return beforeSequence; }
}
