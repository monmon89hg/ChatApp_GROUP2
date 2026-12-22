package vn.edu.hcmute.group2.chatapp.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public final class SocialRepository {
    private final FirebaseFirestore db;
    private final String uid;
    public final DocumentReference room;

    public SocialRepository(FirebaseFirestore db, String id, String uid) {
        this.db = db;
        this.uid = uid;
        this.room = db.collection("conversations").document(id);
    }

    public Task<Void> react(String id, String emoji) {
        DocumentReference target = room.collection("messages").document(id);
        FieldPath key = FieldPath.of("reactions", uid);
        return db.runTransaction(tx -> {
            DocumentSnapshot before = tx.get(target);
            tx.update(target, key, emoji.equals(before.get(key)) ? FieldValue.delete() : emoji);
            return null;
        });
    }

    public Task<Void> recall(String id) {
        DocumentReference target = room.collection("messages").document(id);
        return db.runTransaction(tx -> {
            DocumentSnapshot conversation = tx.get(room);
            DocumentSnapshot message = tx.get(target);
            if (!uid.equals(message.getString("senderId"))) throw new IllegalStateException("Not sender");
            if (Boolean.TRUE.equals(message.getBoolean("recalled"))) return null;
            Map<String, Object> changes = new HashMap<>();
            changes.put("type", "TEXT");
            changes.put("text", null);
            changes.put("attachment", null);
            changes.put("recalled", true);
            changes.put("replyTo", FieldValue.delete());
            changes.put("reactions", FieldValue.delete());
            tx.update(target, changes);
            if (id.equals(conversation.getString("lastMessage.messageId"))) {
                tx.update(room, "lastMessage.type", "TEXT", "lastMessage.text", null);
            }
            return null;
        });
    }
}
