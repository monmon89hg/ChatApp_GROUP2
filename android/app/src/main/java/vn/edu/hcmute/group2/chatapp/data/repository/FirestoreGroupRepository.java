package vn.edu.hcmute.group2.chatapp.data.repository;

import android.os.Handler;
import android.os.Looper;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import vn.edu.hcmute.group2.chatapp.data.mapper.ChatMapper;
import vn.edu.hcmute.group2.chatapp.domain.GroupInput;
import vn.edu.hcmute.group2.chatapp.domain.model.*;
import vn.edu.hcmute.group2.chatapp.domain.repository.*;

/** TV4 group operations. Existing Rules currently DENY group writes; do not weaken them. */
public final class FirestoreGroupRepository implements GroupRepository {
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final Handler main = new Handler(Looper.getMainLooper());

    public FirestoreGroupRepository(FirebaseAuth auth, FirebaseFirestore db) {
        this.auth = auth;
        this.db = db;
    }

    @Override public Task<String> createGroup(String rawTitle, List<String> memberIds) {
        String uid = uid();
        if (uid == null) return failure(ErrorCode.UNAUTHENTICATED);
        final String title;
        final List<String> members;
        try {
            title = GroupInput.title(rawTitle);
            members = GroupInput.initialMembers(uid, memberIds);
        } catch (IllegalArgumentException e) { return failure(ErrorCode.VALIDATION); }
        // Generated once outside the retryable callback.
        String id = GroupInput.newId();
        DocumentReference ref = db.collection("conversations").document(id);
        return scoped(uid, transaction(tx -> {
            requireSession(uid);
            DocumentSnapshot existing = tx.get(ref);
            if (existing.exists()) throw new AppException(ErrorCode.CONFLICT);
            // Every read precedes every write. Existing public profiles are required.
            for (String member : members) {
                if (!tx.get(db.collection("users").document(member)).exists())
                    throw new AppException(ErrorCode.VALIDATION);
            }
            Map<String, Object> data = new HashMap<>();
            data.put("type", "GROUP"); data.put("memberIds", members);
            data.put("ownerId", uid); data.put("title", title); data.put("avatar", null);
            data.put("createdBy", uid); data.put("createdAt", FieldValue.serverTimestamp());
            data.put("updatedAt", FieldValue.serverTimestamp()); data.put("nextSequence", 1L);
            data.put("lastMessage", null); data.put("lastMessageAt", FieldValue.serverTimestamp());
            data.put("schemaVersion", 1L);
            requireSession(uid);
            tx.set(ref, data);
            return id;
        }));
    }

    @Override public Task<Void> renameGroup(String id, String rawTitle) {
        final String title;
        try { title = GroupInput.title(rawTitle); }
        catch (IllegalArgumentException e) { return failure(ErrorCode.VALIDATION); }
        return change(id, null, Operation.RENAME, title);
    }
    @Override public Task<Void> addMember(String id, String peer) {
        return change(id, peer, Operation.ADD, null);
    }
    @Override public Task<Void> removeMember(String id, String peer) {
        return change(id, peer, Operation.REMOVE, null);
    }
    @Override public Task<Void> leaveGroup(String id) {
        return change(id, null, Operation.LEAVE, null);
    }
    @Override public Task<Void> transferOwnership(String id, String peer) {
        return change(id, peer, Operation.TRANSFER, null);
    }
    private enum Operation { RENAME, ADD, REMOVE, LEAVE, TRANSFER }

    private Task<Void> change(String id, String peer, Operation op, String title) {
        String actor = uid();
        if (actor == null) return failure(ErrorCode.UNAUTHENTICATED);
        if (!GroupInput.validId(id)) return failure(ErrorCode.VALIDATION);
        if (op == Operation.ADD || op == Operation.REMOVE || op == Operation.TRANSFER) {
            try { GroupInput.requireUid(peer); }
            catch (IllegalArgumentException e) { return failure(ErrorCode.VALIDATION); }
        }
        DocumentReference ref = db.collection("conversations").document(id);
        return scoped(actor, transaction(tx -> {
            requireSession(actor);
            DocumentSnapshot doc = tx.get(ref);
            if (!doc.exists()) throw new AppException(ErrorCode.NOT_FOUND);
            Conversation group = ChatMapper.conversationFromDocument(doc);
            if (group.getType() != ConversationType.GROUP) throw new AppException(ErrorCode.VALIDATION);
            GroupMembership before;
            try { before = new GroupMembership(group.getOwnerId(), group.getMemberIds()); }
            catch (IllegalArgumentException e) { throw new AppException(ErrorCode.CONFLICT, e); }
            GroupMembership after = before;
            Map<String, Object> updates = new HashMap<>();
            switch (op) {
                case RENAME:
                    before.requireOwner(actor);
                    if (title.equals(group.getTitle())) return null;
                    updates.put("title", title);
                    break;
                case ADD:
                    before.requireOwner(actor);
                    after = before.add(actor, peer);
                    if (after == before) return null;
                    if (!tx.get(db.collection("users").document(peer)).exists())
                        throw new AppException(ErrorCode.VALIDATION);
                    updates.put("memberIds", after.getMemberIds());
                    break;
                case REMOVE:
                    after = before.remove(actor, peer);
                    if (after == before) return null;
                    updates.put("memberIds", after.getMemberIds());
                    break;
                case LEAVE:
                    after = before.leave(actor);
                    updates.put("memberIds", after.getMemberIds());
                    break;
                case TRANSFER:
                    after = before.transfer(actor, peer);
                    if (after == before) return null;
                    updates.put("ownerId", after.getOwnerId());
                    break;
            }
            // Only group metadata changes; never overwrite preview, counter, creation fields or DM.
            updates.put("updatedAt", FieldValue.serverTimestamp());
            requireSession(actor);
            tx.update(ref, updates);
            return (Void) null;
        }));
    }

    @Override public Subscription observeGroup(String id, DataObserver<Conversation> observer) {
        String actor = uid();
        AtomicBoolean closed = new AtomicBoolean();
        if (actor == null || !GroupInput.validId(id)) {
            main.post(() -> {
                if (!closed.get()) observer.onError(new AppError(actor == null
                        ? ErrorCode.UNAUTHENTICATED : ErrorCode.VALIDATION, null));
            });
            return () -> closed.set(true);
        }
        ListenerRegistration registration = db.collection("conversations").document(id)
                .addSnapshotListener((doc, error) -> main.post(() -> {
                    if (closed.get()) return;
                    try {
                        requireSession(actor);
                        if (error != null) throw wrap(error);
                        if (doc == null) throw new AppException(ErrorCode.UNKNOWN);
                        Conversation group = ChatMapper.conversationFromDocument(doc);
                        if (group.getType() != ConversationType.GROUP)
                            throw new AppException(ErrorCode.VALIDATION);
                        new GroupMembership(group.getOwnerId(), group.getMemberIds()).requireMember(actor);
                        observer.onData(group);
                    } catch (AppException e) { observer.onError(e.getError()); }
                    catch (IllegalArgumentException e) {
                        observer.onError(new AppError(ErrorCode.CONFLICT, e));
                    }
                }));
        return () -> { if (closed.compareAndSet(false, true)) registration.remove(); };
    }
    private interface TransactionWork<T> {
        T run(com.google.firebase.firestore.Transaction tx)
                throws AppException, FirebaseFirestoreException;
    }
    private <T> Task<T> transaction(TransactionWork<T> work) {
        return db.runTransaction(tx -> {
            try { return work.run(tx); }
            catch (AppException e) {
                // The SDK callback only permits FirebaseFirestoreException (checked).
                throw new FirebaseFirestoreException(e.getMessage(),
                        FirebaseFirestoreException.Code.UNKNOWN, e);
            }
        });
    }
    private String uid() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? null : user.getUid();
    }
    private void requireSession(String expected) throws AppException {
        if (!expected.equals(uid())) throw new AppException(ErrorCode.UNAUTHENTICATED);
    }
    private <T> Task<T> scoped(String actor, Task<T> task) {
        return task.continueWith(done -> {
            requireSession(actor);
            if (!done.isSuccessful()) throw wrap(done.getException());
            return done.getResult();
        });
    }
    private static <T> Task<T> failure(ErrorCode code) {
        return Tasks.forException(new AppException(code));
    }
    private static AppException wrap(Exception error) {
        if (error instanceof AppException) return (AppException) error;
        if (error != null && error.getCause() instanceof AppException)
            return (AppException) error.getCause();
        ErrorCode code = ErrorCode.UNKNOWN;
        if (error instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException) error).getCode()) {
                case UNAUTHENTICATED: code = ErrorCode.UNAUTHENTICATED; break;
                case PERMISSION_DENIED: code = ErrorCode.PERMISSION_DENIED; break;
                case NOT_FOUND: code = ErrorCode.NOT_FOUND; break;
                case INVALID_ARGUMENT: code = ErrorCode.VALIDATION; break;
                case ALREADY_EXISTS: case ABORTED: code = ErrorCode.CONFLICT; break;
                case DEADLINE_EXCEEDED: case UNAVAILABLE: code = ErrorCode.NETWORK; break;
                case RESOURCE_EXHAUSTED: code = ErrorCode.QUOTA; break;
                default: break;
            }
        }
        return new AppException(code, error);
    }
}
