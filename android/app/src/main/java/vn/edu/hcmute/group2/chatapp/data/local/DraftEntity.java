package vn.edu.hcmute.group2.chatapp.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;

@Entity(tableName = "drafts", primaryKeys = {"uid", "conversationId"})
public final class DraftEntity {
    @NonNull public String uid;
    @NonNull public String conversationId;
    @NonNull public String text;
    public long updatedAtMs;

    public DraftEntity(
            @NonNull String uid,
            @NonNull String conversationId,
            @NonNull String text,
            long updatedAtMs) {
        this.uid = uid;
        this.conversationId = conversationId;
        this.text = text;
        this.updatedAtMs = updatedAtMs;
    }
}
