package vn.edu.hcmute.group2.chatapp.domain.model;

import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class Conversation {
    private final String id;
    private final ConversationType type;
    private final List<String> memberIds;
    @Nullable private final String ownerId;
    @Nullable private final String title;
    @Nullable private final AvatarRef avatar;
    private final String createdBy;
    private final long createdAtMs;
    private final long updatedAtMs;
    private final long nextSequence;
    @Nullable private final MessagePreview lastMessage;
    private final long lastMessageAtMs;

    public Conversation(
            String id,
            ConversationType type,
            List<String> memberIds,
            @Nullable String ownerId,
            @Nullable String title,
            @Nullable AvatarRef avatar,
            String createdBy,
            long createdAtMs,
            long updatedAtMs,
            long nextSequence,
            @Nullable MessagePreview lastMessage,
            long lastMessageAtMs) {
        this.id = Objects.requireNonNull(id, "id");
        this.type = Objects.requireNonNull(type, "type");
        this.memberIds = memberIds == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(memberIds));
        this.ownerId = ownerId;
        this.title = title;
        this.avatar = avatar;
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy");
        this.createdAtMs = createdAtMs;
        this.updatedAtMs = updatedAtMs;
        this.nextSequence = nextSequence;
        this.lastMessage = lastMessage;
        this.lastMessageAtMs = lastMessageAtMs;
    }

    public String getId() { return id; }
    public ConversationType getType() { return type; }
    public List<String> getMemberIds() { return memberIds; }
    @Nullable public String getOwnerId() { return ownerId; }
    @Nullable public String getTitle() { return title; }
    @Nullable public AvatarRef getAvatar() { return avatar; }
    public String getCreatedBy() { return createdBy; }
    public long getCreatedAtMs() { return createdAtMs; }
    public long getUpdatedAtMs() { return updatedAtMs; }
    public long getNextSequence() { return nextSequence; }
    @Nullable public MessagePreview getLastMessage() { return lastMessage; }
    public long getLastMessageAtMs() { return lastMessageAtMs; }

    @Nullable
    public String peerUidFor(String currentUid) {
        if (type != ConversationType.DIRECT || currentUid == null) {
            return null;
        }
        for (String memberId : memberIds) {
            if (!currentUid.equals(memberId)) {
                return memberId;
            }
        }
        return null;
    }
}
