package vn.edu.hcmute.group2.chatapp.domain;

import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.domain.model.PendingMessage;
import vn.edu.hcmute.group2.chatapp.domain.model.SendState;

/**
 * Pure merge helper combining paginated/realtime server messages with Room pending
 * messages by {@code messageId} so retries and confirmations never render duplicate bubbles.
 */
public final class MessageMerger {
    private MessageMerger() {}

    public static List<Message> mergeServerMessages(
            Collection<Message> existing,
            Collection<Message> incoming) {
        Map<String, Message> byId = new HashMap<>();
        if (existing != null) {
            for (Message m : existing) {
                byId.put(m.getId(), m);
            }
        }
        if (incoming != null) {
            for (Message m : incoming) {
                byId.put(m.getId(), m);
            }
        }
        List<Message> sorted = new ArrayList<>(byId.values());
        sorted.sort(Comparator.comparingLong(Message::getSequence)
                .thenComparingLong(Message::getCreatedAtMs)
                .thenComparing(Message::getId));
        return sorted;
    }

    public static List<DisplayMessage> mergeTimeline(
            List<Message> serverMessages,
            List<PendingMessage> pendingMessages) {
        List<DisplayMessage> result = new ArrayList<>();
        Set<String> confirmedIds = new HashSet<>();
        if (serverMessages != null) {
            for (Message m : serverMessages) {
                confirmedIds.add(m.getId());
                result.add(DisplayMessage.fromServer(m));
            }
        }
        if (pendingMessages != null) {
            List<PendingMessage> activePending = new ArrayList<>();
            for (PendingMessage p : pendingMessages) {
                if (confirmedIds.contains(p.getMessageId())) {
                    continue;
                }
                if (p.getState() == SendState.CANCELLED || p.getState() == SendState.SENT) {
                    continue;
                }
                activePending.add(p);
            }
            activePending.sort(Comparator.comparingLong(PendingMessage::getLocalCreatedAtMs)
                    .thenComparing(PendingMessage::getMessageId));
            for (PendingMessage p : activePending) {
                result.add(DisplayMessage.fromPending(p));
            }
        }
        return result;
    }

    public static final class DisplayMessage {
        private final String id;
        private final String conversationId;
        private final String senderId;
        private final MessageType type;
        @Nullable private final String text;
        @Nullable private final Attachment attachment;
        private final long sequence;
        private final long timestampMs;
        private final SendState sendState;
        @Nullable private final ErrorCode lastErrorCode;
        @Nullable private final String localFilePath;

        public final vn.edu.hcmute.group2.chatapp.domain.model.MessageExtras extras;
        private DisplayMessage(
                String id,
                String conversationId,
                String senderId,
                MessageType type,
                @Nullable String text,
                @Nullable Attachment attachment,
                long sequence,
                long timestampMs,
                SendState sendState,
                @Nullable ErrorCode lastErrorCode,
                @Nullable String localFilePath,
                vn.edu.hcmute.group2.chatapp.domain.model.MessageExtras extras) {
            this.extras = extras;
            this.id = id;
            this.conversationId = conversationId;
            this.senderId = senderId;
            this.type = type;
            this.text = text;
            this.attachment = attachment;
            this.sequence = sequence;
            this.timestampMs = timestampMs;
            this.sendState = sendState;
            this.lastErrorCode = lastErrorCode;
            this.localFilePath = localFilePath;
        }

        public static DisplayMessage fromServer(Message m) {
            return new DisplayMessage(
                    m.getId(), m.getConversationId(), m.getSenderId(), m.getType(),
                    m.getText(), m.getAttachment(), m.getSequence(), m.getCreatedAtMs(),
                    SendState.SENT, null, null, m.extras);
        }

        public static DisplayMessage fromPending(PendingMessage p) {
            return new DisplayMessage(
                    p.getMessageId(), p.getConversationId(), p.getUid(), p.getType(),
                    p.getText(), p.getAttachment(), -1L, p.getLocalCreatedAtMs(),
                    p.getState(), p.getLastErrorCode(), p.getLocalFilePath(), p.extras);
        }

        public String getId() { return id; }
        public String getConversationId() { return conversationId; }
        public String getSenderId() { return senderId; }
        public MessageType getType() { return type; }
        @Nullable public String getText() { return text; }
        @Nullable public Attachment getAttachment() { return attachment; }
        public long getSequence() { return sequence; }
        public long getTimestampMs() { return timestampMs; }
        public SendState getSendState() { return sendState; }
        @Nullable public ErrorCode getLastErrorCode() { return lastErrorCode; }
        @Nullable public String getLocalFilePath() { return localFilePath; }
        public boolean isPending() { return sendState != SendState.SENT; }
    }
}
