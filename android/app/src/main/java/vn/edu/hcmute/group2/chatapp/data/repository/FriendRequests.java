package vn.edu.hcmute.group2.chatapp.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class FriendRequests {
    private final FirebaseFirestore db;
    private final String owner;

    public FriendRequests(FirebaseFirestore db, String owner) {
        this.db = db;
        this.owner = owner;
    }

    private DocumentReference user(String uid) {
        return db.collection("users").document(uid);
    }

    private DocumentReference invite(String recipient, String sender) {
        return user(recipient).collection("friendRequests").document(sender);
    }

    private DocumentReference contact(String uid, String peer) {
        return user(uid).collection("contacts").document(peer);
    }

    public ListenerRegistration watchInbox(Consumer<List<String>> callback) {
        return user(owner).collection("friendRequests").orderBy("sentAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null) {
                        callback.accept(null);
                        return;
                    }
                    List<String> ids = new ArrayList<>();
                    snapshot.forEach(doc -> ids.add(doc.getId()));
                    callback.accept(ids);
                });
    }

    public ListenerRegistration watch(String peer, boolean incoming, Consumer<Boolean> callback) {
        DocumentReference ref = incoming ? invite(owner, peer) : invite(peer, owner);
        return ref.addSnapshotListener((doc, error) ->
                callback.accept(error == null && doc != null ? doc.exists() : null));
    }

    public Task<Void> send(String peer) {
        return db.runTransaction(tx -> {
            DocumentReference outgoing = invite(peer, owner);
            if (tx.get(outgoing).exists()) return null;
            if (owner.equals(peer) || tx.get(invite(owner, peer)).exists()
                    || tx.get(contact(owner, peer)).exists()) {
                throw new IllegalStateException("Relationship changed");
            }
            tx.set(outgoing, Collections.singletonMap("sentAt", FieldValue.serverTimestamp()));
            return null;
        });
    }

    public Task<Void> accept(String sender) {
        return db.runTransaction(tx -> {
            DocumentReference incoming = invite(owner, sender);
            if (owner.equals(sender) || !tx.get(incoming).exists()) {
                throw new IllegalStateException("Request no longer pending");
            }
            Map<String, Object> values = new HashMap<>();
            values.put("addedAt", FieldValue.serverTimestamp());
            values.put("schemaVersion", 1);
            DocumentReference mine = contact(owner, sender);
            if (!tx.get(mine).exists()) tx.set(mine, values);
            tx.set(contact(sender, owner), values);
            tx.delete(incoming);
            return null;
        });
    }

    /** Only the two contact entries and any pending invitations are affected. */
    public Task<Void> unfriend(String peer) {
        return db.runTransaction(tx -> {
            if (owner.equals(peer)) throw new IllegalArgumentException("Invalid peer");
            DocumentReference mine = contact(owner, peer);
            if (!tx.get(mine).exists()) return null;
            // The other address book stays private. Rules verify the paired delete.
            tx.delete(mine);
            tx.delete(contact(peer, owner));
            tx.delete(invite(owner, peer));
            tx.delete(invite(peer, owner));
            return null;
        });
    }

    public Task<Void> decline(String sender) { return invite(owner, sender).delete(); }

    public Task<Void> cancel(String recipient) { return invite(recipient, owner).delete(); }
}
