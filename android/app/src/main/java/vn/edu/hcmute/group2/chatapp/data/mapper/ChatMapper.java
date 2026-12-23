package vn.edu.hcmute.group2.chatapp.data.mapper;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;
import vn.edu.hcmute.group2.chatapp.data.local.PendingMessageEntity;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;
import vn.edu.hcmute.group2.chatapp.domain.model.Conversation;
import vn.edu.hcmute.group2.chatapp.domain.model.ConversationType;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;
import vn.edu.hcmute.group2.chatapp.domain.model.MessagePreview;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageExtras;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.domain.model.PendingMessage;
import vn.edu.hcmute.group2.chatapp.domain.model.SendState;

public final class ChatMapper {
    private ChatMapper() {}

    public static Conversation conversationFromDocument(DocumentSnapshot doc) throws AppException {
        if (!doc.exists()) {
            throw new AppException(ErrorCode.NOT_FOUND);
        }
        String rawType = doc.getString("type");
        ConversationType type = parseConversationType(rawType);
        List<String> memberIds = readStringList(doc.get("memberIds"));
        String createdBy = doc.getString("createdBy");
        if (type == null || memberIds.isEmpty() || createdBy == null) {
            throw new AppException(ErrorCode.UNKNOWN);
        }
        String ownerId = doc.getString("ownerId");
        String title = doc.getString("title");
        AvatarRef avatar = readAvatar(doc.get("avatar"));
        long createdAtMs = timestampMs(doc.getTimestamp("createdAt"));
        long updatedAtMs = timestampMs(doc.getTimestamp("updatedAt"));
        Long nextSeqObj = doc.getLong("nextSequence");
        long nextSequence = nextSeqObj == null ? 1L : nextSeqObj;
        MessagePreview lastMessage = readPreview(doc.get("lastMessage"));
        long lastMessageAtMs = timestampMs(doc.getTimestamp("lastMessageAt"));
        if (lastMessageAtMs == 0L) {
            lastMessageAtMs = lastMessage != null ? lastMessage.getCreatedAtMs() : createdAtMs;
        }
        return new Conversation(
                doc.getId(), type, memberIds, ownerId, title, avatar,
                createdBy, createdAtMs, updatedAtMs, nextSequence, lastMessage, lastMessageAtMs);
    }

    public static Message messageFromDocument(String conversationId, DocumentSnapshot doc)
            throws AppException {
        if (!doc.exists()) {
            throw new AppException(ErrorCode.NOT_FOUND);
        }
        String senderId = doc.getString("senderId");
        MessageType type = parseMessageType(doc.getString("type"));
        Long seqObj = doc.getLong("sequence");
        if (senderId == null || type == null || seqObj == null) {
            throw new AppException(ErrorCode.UNKNOWN);
        }
        String text = doc.getString("text");
        Attachment attachment = readAttachment(doc.get("attachment"));
        long createdAtMs = timestampMs(doc.getTimestamp("createdAt"));
        return new Message(
                doc.getId(), conversationId, senderId, type, text, attachment, seqObj, createdAtMs,
                new MessageExtras(doc.getString("replyTo"), doc.get("reactions"),
                        Boolean.TRUE.equals(doc.getBoolean("recalled"))));
    }

    public static Map<String, Object> writeAttachment(Attachment attachment) {
        Map<String, Object> data = new HashMap<>();
        data.put("provider", attachment.getProvider());
        data.put("bucket", attachment.getBucket());
        data.put("objectPath", attachment.getObjectPath());
        data.put("fileName", attachment.getFileName());
        data.put("mimeType", attachment.getMimeType());
        data.put("sizeBytes", attachment.getSizeBytes());
        data.put("durationMs", attachment.getDurationMs());
        data.put("width", attachment.getWidth());
        data.put("height", attachment.getHeight());
        return data;
    }

    @Nullable
    public static String attachmentToJson(@Nullable Attachment attachment) {
        if (attachment == null) {
            return null;
        }
        try {
            JSONObject obj = new JSONObject();
            obj.put("provider", attachment.getProvider());
            obj.put("bucket", attachment.getBucket());
            obj.put("objectPath", attachment.getObjectPath());
            obj.put("fileName", attachment.getFileName());
            obj.put("mimeType", attachment.getMimeType());
            obj.put("sizeBytes", attachment.getSizeBytes());
            if (attachment.getDurationMs() != null) {
                obj.put("durationMs", attachment.getDurationMs());
            }
            if (attachment.getWidth() != null) {
                obj.put("width", attachment.getWidth());
            }
            if (attachment.getHeight() != null) {
                obj.put("height", attachment.getHeight());
            }
            return obj.toString();
        } catch (JSONException e) {
            return null;
        }
    }

    @Nullable
    public static Attachment attachmentFromJson(@Nullable String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            JSONObject obj = new JSONObject(json);
            return new Attachment(
                    obj.getString("provider"),
                    obj.getString("bucket"),
                    obj.getString("objectPath"),
                    obj.getString("fileName"),
                    obj.getString("mimeType"),
                    obj.getLong("sizeBytes"),
                    obj.has("durationMs") && !obj.isNull("durationMs") ? obj.getLong("durationMs") : null,
                    obj.has("width") && !obj.isNull("width") ? obj.getLong("width") : null,
                    obj.has("height") && !obj.isNull("height") ? obj.getLong("height") : null);
        } catch (JSONException e) {
            return null;
        }
    }

    public static PendingMessage pendingFromEntity(PendingMessageEntity entity) {
        MessageType type = parseMessageType(entity.type);
        if (type == null) {
            type = MessageType.TEXT;
        }
        SendState state;
        try {
            state = SendState.valueOf(entity.state);
        } catch (IllegalArgumentException e) {
            state = SendState.FAILED;
        }
        ErrorCode errorCode = null;
        if (entity.lastErrorCode != null) {
            try {
                errorCode = ErrorCode.valueOf(entity.lastErrorCode);
            } catch (IllegalArgumentException ignored) {
                errorCode = ErrorCode.UNKNOWN;
            }
        }
        return new PendingMessage(
                entity.uid,
                entity.conversationId,
                entity.messageId,
                type,
                entity.text,
                attachmentFromJson(entity.attachmentJson),
                entity.localFilePath,
                state,
                entity.localCreatedAtMs,
                entity.attemptCount,
                errorCode, new MessageExtras(entity.replyTo, null, false));
    }

    @Nullable
    private static MessagePreview readPreview(@Nullable Object raw) {
        if (!(raw instanceof Map)) {
            return null;
        }
        Map<?, ?> map = (Map<?, ?>) raw;
        Object messageId = map.get("messageId");
        Object sequence = map.get("sequence");
        Object senderId = map.get("senderId");
        Object typeObj = map.get("type");
        if (!(messageId instanceof String) || !(sequence instanceof Number)
                || !(senderId instanceof String) || !(typeObj instanceof String)) {
            return null;
        }
        MessageType type = parseMessageType((String) typeObj);
        if (type == null) {
            return null;
        }
        String text = map.get("text") instanceof String ? (String) map.get("text") : null;
        long createdAtMs = rawTimestampMs(map.get("createdAt"));
        return new MessagePreview(
                (String) messageId,
                ((Number) sequence).longValue(),
                (String) senderId,
                type,
                text,
                createdAtMs);
    }

    @Nullable
    private static Attachment readAttachment(@Nullable Object raw) {
        if (!(raw instanceof Map)) {
            return null;
        }
        Map<?, ?> map = (Map<?, ?>) raw;
        Object provider = map.get("provider");
        Object bucket = map.get("bucket");
        Object objectPath = map.get("objectPath");
        Object fileName = map.get("fileName");
        Object mimeType = map.get("mimeType");
        Object sizeBytes = map.get("sizeBytes");
        if (!(provider instanceof String) || !(bucket instanceof String)
                || !(objectPath instanceof String) || !(fileName instanceof String)
                || !(mimeType instanceof String) || !(sizeBytes instanceof Number)) {
            return null;
        }
        return new Attachment(
                (String) provider,
                (String) bucket,
                (String) objectPath,
                (String) fileName,
                (String) mimeType,
                ((Number) sizeBytes).longValue(),
                asLong(map.get("durationMs")),
                asLong(map.get("width")),
                asLong(map.get("height")));
    }

    @Nullable
    private static AvatarRef readAvatar(@Nullable Object raw) {
        if (!(raw instanceof Map)) {
            return null;
        }
        Map<?, ?> map = (Map<?, ?>) raw;
        Object provider = map.get("provider");
        Object bucket = map.get("bucket");
        Object objectPath = map.get("objectPath");
        if (provider instanceof String && bucket instanceof String && objectPath instanceof String) {
            return new AvatarRef((String) provider, (String) bucket, (String) objectPath);
        }
        return null;
    }

    private static List<String> readStringList(@Nullable Object raw) {
        List<String> list = new ArrayList<>();
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                if (item instanceof String) {
                    list.add((String) item);
                }
            }
        }
        return list;
    }

    @Nullable
    private static ConversationType parseConversationType(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return ConversationType.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Nullable
    private static MessageType parseMessageType(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return MessageType.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Nullable
    private static Long asLong(@Nullable Object raw) {
        return raw instanceof Number ? ((Number) raw).longValue() : null;
    }

    private static long timestampMs(@Nullable Timestamp ts) {
        return ts == null ? 0L : ts.toDate().getTime();
    }

    private static long rawTimestampMs(@Nullable Object raw) {
        if (raw instanceof Timestamp) {
            return ((Timestamp) raw).toDate().getTime();
        }
        if (raw instanceof Number) {
            return ((Number) raw).longValue();
        }
        return 0L;
    }
}
