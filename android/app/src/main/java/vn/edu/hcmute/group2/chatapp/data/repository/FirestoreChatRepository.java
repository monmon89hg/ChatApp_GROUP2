package vn.edu.hcmute.group2.chatapp.data.repository;

import android.os.Handler;
import android.os.Looper;
import androidx.annotation.Nullable;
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
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import vn.edu.hcmute.group2.chatapp.data.mapper.ChatMapper;
import vn.edu.hcmute.group2.chatapp.domain.ChatInput;
import vn.edu.hcmute.group2.chatapp.domain.DirectConversationId;
import vn.edu.hcmute.group2.chatapp.domain.model.AppError;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.Conversation;
import vn.edu.hcmute.group2.chatapp.domain.model.ConversationType;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageCursor;
import vn.edu.hcmute.group2.chatapp.domain.model.MessagePage;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.domain.repository.ChatRepository;
import vn.edu.hcmute.group2.chatapp.domain.repository.DataObserver;
import vn.edu.hcmute.group2.chatapp.domain.repository.Subscription;

public final class FirestoreChatRepository implements ChatRepository {
    private static final int SCHEMA_VERSION = 1;
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public FirestoreChatRepository(FirebaseAuth auth, FirebaseFirestore db) {
        this.auth = auth;
        this.db = db;
    }

    @Override
    public Task<String> openDirect(String peerUid) {
        String uid = currentUid();
        if (uid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!ChatInput.isValidDocId(peerUid) || uid.equals(peerUid)) {
            return failure(ErrorCode.VALIDATION);
        }
        String conversationId = DirectConversationId.of(uid, peerUid);
        List<String> members = DirectConversationId.sortedMembers(uid, peerUid);
        DocumentReference peerRef = db.collection("users").document(peerUid);
        DocumentReference convRef = conversationRef(conversationId);

        return scoped(uid, db.runTransaction(transaction -> {
            DocumentSnapshot peerSnap = transaction.get(peerRef);
            DocumentSnapshot convSnap = transaction.get(convRef);
            if (!peerSnap.exists()) {
                throw new FirebaseFirestoreException("Peer profile not found",
                        FirebaseFirestoreException.Code.NOT_FOUND);
            }
            if (convSnap.exists()) {
                String type = convSnap.getString("type");
                List<String> existingMembers = readMemberIds(convSnap);
                if (!ConversationType.DIRECT.name().equals(type)
                        || existingMembers.size() != 2
                        || !existingMembers.contains(uid)
                        || !existingMembers.contains(peerUid)) {
                    throw new FirebaseFirestoreException("Conversation conflict",
                            FirebaseFirestoreException.Code.ALREADY_EXISTS);
                }
                return conversationId;
            }
            Map<String, Object> data = new HashMap<>();
            data.put("type", ConversationType.DIRECT.name());
            data.put("memberIds", members);
            data.put("ownerId", null);
            data.put("title", null);
            data.put("avatar", null);
            data.put("createdBy", uid);
            data.put("createdAt", FieldValue.serverTimestamp());
            data.put("updatedAt", FieldValue.serverTimestamp());
            data.put("nextSequence", 1L);
            data.put("lastMessage", null);
            data.put("lastMessageAt", FieldValue.serverTimestamp());
            data.put("schemaVersion", SCHEMA_VERSION);
            transaction.set(convRef, data);
            return conversationId;
        }));
    }

    @Override
    public Subscription observeConversations(DataObserver<List<Conversation>> observer) {
        String uid = currentUid();
        if (uid == null) {
            postError(observer, new AppError(ErrorCode.UNAUTHENTICATED, null));
            return () -> {};
        }
        AtomicBoolean closed = new AtomicBoolean(false);
        ListenerRegistration reg = db.collection("conversations")
                .whereArrayContains("memberIds", uid)
                .orderBy("lastMessageAt", Query.Direction.DESCENDING)
                .limit(ChatInput.PAGE_SIZE)
                .addSnapshotListener((snapshot, error) -> {
                    if (closed.get()) {
                        return;
                    }
                    if (!uid.equals(currentUid())) {
                        postIfOpen(closed, () -> observer.onError(new AppError(ErrorCode.UNAUTHENTICATED, null)));
                        return;
                    }
                    if (error != null) {
                        postIfOpen(closed, () -> observer.onError(toAppError(error)));
                        return;
                    }
                    if (snapshot == null) {
                        return;
                    }
                    List<Conversation> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        try {
                            list.add(ChatMapper.conversationFromDocument(doc));
                        } catch (AppException ignored) {
                            // Skip malformed documents rather than crashing the whole list.
                        }
                    }
                    postIfOpen(closed, () -> observer.onData(Collections.unmodifiableList(list)));
                });
        return new SafeSubscription(closed, reg);
    }

    public Subscription observeConversation(String conversationId, DataObserver<Conversation> observer) {
        String uid = currentUid();
        if (uid == null) {
            postError(observer, new AppError(ErrorCode.UNAUTHENTICATED, null));
            return () -> {};
        }
        if (!ChatInput.isValidDocId(conversationId)) {
            postError(observer, new AppError(ErrorCode.VALIDATION, null));
            return () -> {};
        }
        AtomicBoolean closed = new AtomicBoolean(false);
        ListenerRegistration reg = conversationRef(conversationId)
                .addSnapshotListener((snapshot, error) -> {
                    if (closed.get()) {
                        return;
                    }
                    if (!uid.equals(currentUid())) {
                        postIfOpen(closed, () -> observer.onError(new AppError(ErrorCode.UNAUTHENTICATED, null)));
                        return;
                    }
                    if (error != null) {
                        postIfOpen(closed, () -> observer.onError(toAppError(error)));
                        return;
                    }
                    if (snapshot == null || !snapshot.exists()) {
                        postIfOpen(closed, () -> observer.onError(new AppError(ErrorCode.NOT_FOUND, null)));
                        return;
                    }
                    try {
                        Conversation conv = ChatMapper.conversationFromDocument(snapshot);
                        if (!conv.getMemberIds().contains(uid)) {
                            postIfOpen(closed, () -> observer.onError(new AppError(ErrorCode.PERMISSION_DENIED, null)));
                            return;
                        }
                        postIfOpen(closed, () -> observer.onData(conv));
                    } catch (AppException e) {
                        postIfOpen(closed, () -> observer.onError(e.getError()));
                    }
                });
        return new SafeSubscription(closed, reg);
    }

    @Override
    public Subscription observeMessages(String conversationId, DataObserver<List<Message>> observer) {
        String uid = currentUid();
        if (uid == null) {
            postError(observer, new AppError(ErrorCode.UNAUTHENTICATED, null));
            return () -> {};
        }
        if (!ChatInput.isValidDocId(conversationId)) {
            postError(observer, new AppError(ErrorCode.VALIDATION, null));
            return () -> {};
        }
        AtomicBoolean closed = new AtomicBoolean(false);
        ListenerRegistration reg = messagesRef(conversationId)
                .orderBy("sequence", Query.Direction.DESCENDING)
                .limit(ChatInput.PAGE_SIZE)
                .addSnapshotListener((snapshot, error) -> {
                    if (closed.get()) {
                        return;
                    }
                    if (!uid.equals(currentUid())) {
                        postIfOpen(closed, () -> observer.onError(new AppError(ErrorCode.UNAUTHENTICATED, null)));
                        return;
                    }
                    if (error != null) {
                        postIfOpen(closed, () -> observer.onError(toAppError(error)));
                        return;
                    }
                    if (snapshot == null) {
                        return;
                    }
                    List<Message> desc = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        try {
                            desc.add(ChatMapper.messageFromDocument(conversationId, doc));
                        } catch (AppException ignored) {
                            // Skip malformed message documents.
                        }
                    }
                    Collections.reverse(desc);
                    postIfOpen(closed, () -> observer.onData(Collections.unmodifiableList(desc)));
                });
        return new SafeSubscription(closed, reg);
    }

    @Override
    public Task<MessagePage> loadOlder(String conversationId, MessageCursor cursor) {
        String uid = currentUid();
        if (uid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!ChatInput.isValidDocId(conversationId)
                || cursor == null
                || !conversationId.equals(cursor.getConversationId())
                || cursor.getBeforeSequence() <= 1L) {
            if (cursor != null && conversationId != null
                    && conversationId.equals(cursor.getConversationId())
                    && cursor.getBeforeSequence() <= 1L) {
                return Tasks.forResult(new MessagePage(Collections.emptyList(), null, false));
            }
            return failure(ErrorCode.VALIDATION);
        }
        return scoped(uid, messagesRef(conversationId)
                .whereLessThan("sequence", cursor.getBeforeSequence())
                .orderBy("sequence", Query.Direction.DESCENDING)
                .limit(ChatInput.PAGE_SIZE)
                .get(Source.SERVER))
                .continueWith(task -> {
                    QuerySnapshot snapshot = await(task);
                    List<Message> asc = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        asc.add(ChatMapper.messageFromDocument(conversationId, doc));
                    }
                    Collections.reverse(asc);
                    if (asc.isEmpty()) {
                        return new MessagePage(Collections.emptyList(), null, false);
                    }
                    long oldestSeq = asc.get(0).getSequence();
                    boolean hasMore = asc.size() == ChatInput.PAGE_SIZE && oldestSeq > 1L;
                    MessageCursor next = hasMore ? new MessageCursor(conversationId, oldestSeq) : null;
                    return new MessagePage(asc, next, hasMore);
                });
    }

    /**
     * Loads missing messages after {@code afterSequence} in ascending pages
     * (DATA_CONTRACTS v1 section 9 gap recovery).
     */
    public Task<List<Message>> loadGap(String conversationId, long afterSequence) {
        String uid = currentUid();
        if (uid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!ChatInput.isValidDocId(conversationId) || afterSequence < 0L) {
            return failure(ErrorCode.VALIDATION);
        }
        return loadGapRecursive(uid, conversationId, afterSequence, new ArrayList<>());
    }

    private Task<List<Message>> loadGapRecursive(
            String uid,
            String conversationId,
            long afterSequence,
            List<Message> acc) {
        return scoped(uid, messagesRef(conversationId)
                .whereGreaterThan("sequence", afterSequence)
                .orderBy("sequence", Query.Direction.ASCENDING)
                .limit(ChatInput.PAGE_SIZE)
                .get(Source.SERVER))
                .onSuccessTask(snapshot -> {
                    List<Message> page = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        try {
                            page.add(ChatMapper.messageFromDocument(conversationId, doc));
                        } catch (AppException e) {
                            return Tasks.forException(e);
                        }
                    }
                    acc.addAll(page);
                    if (page.size() < ChatInput.PAGE_SIZE) {
                        return Tasks.forResult(Collections.unmodifiableList(acc));
                    }
                    long lastSeq = page.get(page.size() - 1).getSequence();
                    return loadGapRecursive(uid, conversationId, lastSeq, acc);
                });
    }

    @Override
    public Task<Message> sendText(String conversationId, String messageId, String text) {
        String uid = currentUid();
        if (uid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!ChatInput.isValidDocId(conversationId) || !ChatInput.isValidUuidV4(messageId)) {
            return failure(ErrorCode.VALIDATION);
        }
        final String normalized;
        try {
            normalized = ChatInput.normalizeMessageText(text);
        } catch (IllegalArgumentException e) {
            return failure(ErrorCode.VALIDATION);
        }
        return sendInternal(uid, conversationId, messageId, MessageType.TEXT, normalized, null);
    }

    @Override
    public Task<Message> sendMedia(
            String conversationId,
            String messageId,
            MessageType type,
            Attachment attachment) {
        String uid = currentUid();
        if (uid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!ChatInput.isValidDocId(conversationId)
                || !ChatInput.isValidUuidV4(messageId)
                || type == null
                || type == MessageType.TEXT
                || attachment == null
                || attachment.getSizeBytes() <= 0L) {
            return failure(ErrorCode.VALIDATION);
        }
        return sendInternal(uid, conversationId, messageId, type, null, attachment);
    }

    private Task<Message> sendInternal(
            String uid,
            String conversationId,
            String messageId,
            MessageType type,
            @Nullable String text,
            @Nullable Attachment attachment) {
        DocumentReference convRef = conversationRef(conversationId);
        DocumentReference msgRef = messagesRef(conversationId).document(messageId);
        Map<String, Object> attachmentMap = attachment == null ? null : ChatMapper.writeAttachment(attachment);

        return scoped(uid, db.runTransaction(transaction -> {
            DocumentSnapshot convSnap = transaction.get(convRef);
            DocumentSnapshot msgSnap = transaction.get(msgRef);
            if (!convSnap.exists()) {
                throw new FirebaseFirestoreException("Conversation not found",
                        FirebaseFirestoreException.Code.NOT_FOUND);
            }
            List<String> members = readMemberIds(convSnap);
            if (!members.contains(uid)) {
                throw new FirebaseFirestoreException("Not a conversation member",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED);
            }
            if (msgSnap.exists()) {
                String existingSender = msgSnap.getString("senderId");
                String existingType = msgSnap.getString("type");
                String existingText = msgSnap.getString("text");
                if (uid.equals(existingSender)
                        && type.name().equals(existingType)
                        && Objects.equals(text, existingText)) {
                    Long seq = msgSnap.getLong("sequence");
                    return seq == null ? 1L : seq;
                }
                throw new FirebaseFirestoreException("Conflicting messageId content",
                        FirebaseFirestoreException.Code.ALREADY_EXISTS);
            }

            Long nextSeqObj = convSnap.getLong("nextSequence");
            long seq = nextSeqObj == null ? 1L : nextSeqObj;

            Map<String, Object> msgData = new HashMap<>();
            msgData.put("senderId", uid);
            msgData.put("type", type.name());
            msgData.put("text", text);
            msgData.put("attachment", attachmentMap);
            msgData.put("sequence", seq);
            msgData.put("createdAt", FieldValue.serverTimestamp());
            msgData.put("schemaVersion", SCHEMA_VERSION);
            transaction.set(msgRef, msgData);

            Map<String, Object> preview = new HashMap<>();
            preview.put("messageId", messageId);
            preview.put("sequence", seq);
            preview.put("senderId", uid);
            preview.put("type", type.name());
            preview.put("text", type == MessageType.TEXT ? text : null);
            preview.put("createdAt", FieldValue.serverTimestamp());

            Map<String, Object> convUpdate = new HashMap<>();
            convUpdate.put("nextSequence", seq + 1L);
            convUpdate.put("lastMessage", preview);
            convUpdate.put("lastMessageAt", FieldValue.serverTimestamp());
            convUpdate.put("updatedAt", FieldValue.serverTimestamp());
            transaction.update(convRef, convUpdate);
            return seq;
        })).onSuccessTask(seq -> scoped(uid, msgRef.get(Source.SERVER)).continueWith(task -> {
            if (task.isSuccessful() && task.getResult().exists()) {
                return ChatMapper.messageFromDocument(conversationId, task.getResult());
            }
            return new Message(
                    messageId, conversationId, uid, type, text, attachment,
                    seq, System.currentTimeMillis());
        }));
    }

    private DocumentReference conversationRef(String conversationId) {
        return db.collection("conversations").document(conversationId);
    }

    private com.google.firebase.firestore.CollectionReference messagesRef(String conversationId) {
        return conversationRef(conversationId).collection("messages");
    }

    private static List<String> readMemberIds(DocumentSnapshot snapshot) {
        Object raw = snapshot.get("memberIds");
        List<String> out = new ArrayList<>();
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                if (item instanceof String) {
                    out.add((String) item);
                }
            }
        }
        return out;
    }

    private void postIfOpen(AtomicBoolean closed, Runnable action) {
        mainHandler.post(() -> {
            if (!closed.get()) {
                action.run();
            }
        });
    }

    private void postError(DataObserver<?> observer, AppError error) {
        mainHandler.post(() -> observer.onError(error));
    }

    private <T> Task<T> scoped(String uid, Task<T> task) {
        return task.continueWith(result -> {
            if (!uid.equals(currentUid())) {
                throw new AppException(ErrorCode.UNAUTHENTICATED);
            }
            return await(result);
        });
    }

    private static <T> T await(Task<T> task) throws AppException {
        if (task.isSuccessful()) {
            return task.getResult();
        }
        Exception error = task.getException();
        if (error instanceof AppException) {
            throw (AppException) error;
        }
        AppError appError = toAppError(error);
        throw new AppException(appError.getCode(), error);
    }

    private static AppError toAppError(@Nullable Exception error) {
        if (error instanceof AppException) {
            return ((AppException) error).getError();
        }
        ErrorCode code = ErrorCode.UNKNOWN;
        if (error instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException) error).getCode()) {
                case UNAUTHENTICATED: code = ErrorCode.UNAUTHENTICATED; break;
                case PERMISSION_DENIED: code = ErrorCode.PERMISSION_DENIED; break;
                case NOT_FOUND: code = ErrorCode.NOT_FOUND; break;
                case INVALID_ARGUMENT: code = ErrorCode.VALIDATION; break;
                case ALREADY_EXISTS:
                case ABORTED: code = ErrorCode.CONFLICT; break;
                case DEADLINE_EXCEEDED:
                case UNAVAILABLE: code = ErrorCode.NETWORK; break;
                case RESOURCE_EXHAUSTED: code = ErrorCode.QUOTA; break;
                default: break;
            }
        }
        return new AppError(code, error);
    }

    @Nullable
    private String currentUid() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? null : user.getUid();
    }

    private static <T> Task<T> failure(ErrorCode code) {
        return Tasks.forException(new AppException(code));
    }

    private static final class SafeSubscription implements Subscription {
        private final AtomicBoolean closed;
        private final ListenerRegistration registration;

        SafeSubscription(AtomicBoolean closed, ListenerRegistration registration) {
            this.closed = closed;
            this.registration = registration;
        }

        @Override
        public void close() {
            if (closed.compareAndSet(false, true)) {
                registration.remove();
            }
        }
    }
}
