package vn.edu.hcmute.group2.chatapp.data.local;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(
        entities = {DraftEntity.class, PendingMessageEntity.class},
        version = 1,
        exportSchema = false)
public abstract class ChatDatabase extends RoomDatabase {
    public abstract DraftDao draftDao();
    public abstract PendingMessageDao pendingMessageDao();

    public static ChatDatabase create(Context context) {
        return Room.databaseBuilder(
                        context.getApplicationContext(),
                        ChatDatabase.class,
                        "chatapp_local.db")
                .build();
    }
}
