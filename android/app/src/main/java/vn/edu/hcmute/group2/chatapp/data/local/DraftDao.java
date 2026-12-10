package vn.edu.hcmute.group2.chatapp.data.local;

import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface DraftDao {
    @Nullable
    @Query("SELECT * FROM drafts WHERE uid = :uid AND conversationId = :conversationId LIMIT 1")
    DraftEntity get(String uid, String conversationId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(DraftEntity draft);

    @Query("DELETE FROM drafts WHERE uid = :uid AND conversationId = :conversationId")
    void delete(String uid, String conversationId);
}
