package vn.edu.hcmute.group2.chatapp.domain.model;

import androidx.annotation.Nullable;
import java.util.Objects;

public final class UserProfile {
    private final String uid;
    private final String displayName;
    private final AvatarRef avatar;
    private final long createdAtMs;
    private final long updatedAtMs;

    public UserProfile(String uid, String displayName, @Nullable AvatarRef avatar,
                       long createdAtMs, long updatedAtMs) {
        this.uid = Objects.requireNonNull(uid);
        this.displayName = Objects.requireNonNull(displayName);
        this.avatar = avatar;
        this.createdAtMs = createdAtMs;
        this.updatedAtMs = updatedAtMs;
    }

    public String getUid() { return uid; }
    public String getDisplayName() { return displayName; }
    @Nullable public AvatarRef getAvatar() { return avatar; }
    public long getCreatedAtMs() { return createdAtMs; }
    public long getUpdatedAtMs() { return updatedAtMs; }
}
