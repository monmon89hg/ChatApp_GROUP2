package vn.edu.hcmute.group2.chatapp.data.repository;

import android.os.Handler;
import android.os.Looper;
import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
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
import com.google.firebase.firestore.Blob;
import vn.edu.hcmute.group2.chatapp.data.media.VideoPoster;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import vn.edu.hcmute.group2.chatapp.data.mapper.ChatMapper;
import vn.edu.hcmute.group2.chatapp.domain.ChatInput;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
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
    static final int MAX_SEND_CONTENTION_RETRIES = 6;
    private static final long RETRY_BASE_DELAY_MS = 25L;
    private static final long RETRY_JITTER_MS = 40L;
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
        AtomicBoolean attemptedCreate = new AtomicBoolean(false);

        return scoped(uid, db.runTransaction(transaction -> {
            DocumentSnapshot peerSnap = transaction.get(peerRef);
            DocumentSnapshot convSnap = transaction.get(convRef);
            if (!peerSnap.exists()) {
                throw new FirebaseFirestoreException("Peer profile not found",
                        FirebaseFirestoreException.Code.NOT_FOUND);
            }
            if (convSnap.exists()) {
                if (!isValidDirectConversation(
                        convSnap.getString("type"), readMemberIds(convSnap), uid, peerUid)) {
                    throw new FirebaseFirestoreException("Conversation conflict",
                            FirebaseFirestoreException.Code.ALREADY_EXISTS);
                }
                return conversationId;
            }
            attemptedCreate.set(true);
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
        })).continueWithTask(txTask -> {
            if (txTask.isSuccessful()) {
                return txTask;
            }
            Exception originalError = txTask.getException();
            ErrorCode code = toAppError(originalError).getCode();
            if (!attemptedCreate.get()
                    || (code != ErrorCode.PERMISSION_DENIED && code != ErrorCode.CONFLICT)) {
                return Tasks.forException(originalError);
            }
            // If the peer created the same deterministic DM concurrently, Firestore evaluates
            // our set() as an update and rejects it with PERMISSION_DENIED. Verify the server
            // document is the valid DM between uid and peerUid before returning conversationId.
            return scoped(uid, convRef.get(Source.SERVER)).continueWithTask(verifyTask -> {
                if (verifyTask.isSuccessful()) {
                    DocumentSnapshot latest = verifyTask.getResult();
                    if (latest.exists() && isValidDirectConversation(
                            latest.getString("type"), readMemberIds(latest), uid, peerUid)) {
                        return Tasks.forResult(conversationId);
                    }
                }
                return Tasks.forException(originalError);
            });
        });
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
        return sendTextForUser(currentUid(), conversationId, messageId, text, () -> true);
    }

    /** Outbox-only session/cancellation fence; checked again inside each transaction attempt. */
    public Task<Message> sendTextForUser(String uid, String conversationId, String messageId,
                                         String text, BooleanSupplier active) {
        return sendTextForUser(uid, conversationId, messageId, text, null, active);
    }

    public Task<Message> sendTextForUser(String uid, String conversationId, String messageId,
                                         String text, @Nullable String replyTo, BooleanSupplier active) {
        if (replyTo != null && !ChatInput.isValidUuidV4(replyTo)) return failure(ErrorCode.VALIDATION);
        if (uid == null || !uid.equals(currentUid()) || !active.getAsBoolean()) {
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
        return sendInternal(uid, conversationId, messageId, MessageType.TEXT, normalized, null, replyTo, active, null);
    }

    @Override
    public Task<Message> sendMedia(
            String conversationId,
            String messageId,
            MessageType type,
            Attachment attachment) {
        return sendMediaForUser(currentUid(), conversationId, messageId, type, attachment, () -> true);
    }

    public Task<Message> sendMediaForUser(String uid, String conversationId, String messageId,
                                          MessageType type, Attachment attachment, BooleanSupplier active) {
        return sendMediaForUser(uid, conversationId, messageId, type, attachment, active, null);
    }

    public Task<byte[]> mediaPreview(String uid, String cid, String mid, MessageType type) {
        if (uid == null || !uid.equals(currentUid())) return failure(ErrorCode.UNAUTHENTICATED);
        if (!MediaInput.validIds(cid, mid, uid)) return failure(ErrorCode.VALIDATION);
        return scoped(uid, conversationRef(cid).collection(type == MessageType.VIDEO ? "videoPosters" : "mediaPreviews").document(mid)
                .get(Source.SERVER)).continueWith(task -> {
            if (!task.isSuccessful()) throw task.getException();
            Blob jpeg = task.getResult().getBlob(type == MessageType.VIDEO ? "jpeg" : "preview");
            if (jpeg == null) throw new AppException(ErrorCode.NOT_FOUND);
            return jpeg.toBytes();
        });
    }

    public Task<Message> sendMediaForUser(String uid, String conversationId, String messageId,
                                          MessageType type, Attachment attachment, BooleanSupplier active,
                                          @Nullable byte[] jpeg) {
        if (uid == null || !uid.equals(currentUid()) || !active.getAsBoolean()) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!MediaInput.validAttachment(conversationId, messageId, uid, type, attachment)) {
            return failure(ErrorCode.VALIDATION);
        }
        Blob poster = (type == MessageType.VIDEO || type == MessageType.IMAGE || type == MessageType.AUDIO)
                && jpeg != null && jpeg.length > 0
                && jpeg.length <= VideoPoster.MAX_BYTES ? Blob.fromBytes(jpeg) : null;
        return sendInternal(uid, conversationId, messageId, type, null, attachment, null, active, poster);
    }

    private Task<Message> sendInternal(
            String uid,
            String conversationId,
            String messageId,
            MessageType type,
            @Nullable String text,
            @Nullable Attachment attachment,
            @Nullable String replyTo, BooleanSupplier active, @Nullable Blob poster) {
        Map<String, Object> attachmentMap = attachment == null ? null : ChatMapper.writeAttachment(attachment);
        return sendInternalAttempt(uid, conversationId, messageId, type, text, attachment, attachmentMap, 0, replyTo, active, poster);
    }

    private Task<Message> sendInternalAttempt(
            String uid,
            String conversationId,
            String messageId,
            MessageType type,
            @Nullable String text,
            @Nullable Attachment attachment,
            @Nullable Map<String, Object> attachmentMap,
            int attempt,
            @Nullable String replyTo, BooleanSupplier active, @Nullable Blob poster) {
        if (!uid.equals(currentUid()) || !active.getAsBoolean()) return failure(ErrorCode.UNAUTHENTICATED);
        DocumentReference convRef = conversationRef(conversationId);
        DocumentReference msgRef = messagesRef(conversationId).document(messageId);
        AtomicLong attemptedSequence = new AtomicLong(-1L);

        return scoped(uid, db.runTransaction(transaction -> {
            if (!uid.equals(currentUid()) || !active.getAsBoolean()) throw new FirebaseFirestoreException(
                    "Session no longer active", FirebaseFirestoreException.Code.UNAUTHENTICATED);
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
                        && Objects.equals(text, existingText)
                        && Objects.equals(replyTo, msgSnap.getString("replyTo"))
                        && sameAttachmentMap(attachmentMap, msgSnap.get("attachment"))) {
                    Long seq = msgSnap.getLong("sequence");
                    return seq == null ? 1L : seq;
                }
                throw new FirebaseFirestoreException("Conflicting messageId content",
                        FirebaseFirestoreException.Code.ALREADY_EXISTS);
            }

            Long nextSeqObj = convSnap.getLong("nextSequence");
            long seq = nextSeqObj == null ? 1L : nextSeqObj;
            attemptedSequence.set(seq);

            Map<String, Object> msgData = new HashMap<>();
            msgData.put("senderId", uid);
            msgData.put("type", type.name());
            msgData.put("text", text);
            if (replyTo != null) msgData.put("replyTo", replyTo);
            msgData.put("attachment", attachmentMap);
            msgData.put("sequence", seq);
            msgData.put("createdAt", FieldValue.serverTimestamp());
            msgData.put("schemaVersion", SCHEMA_VERSION);
            if (!uid.equals(currentUid()) || !active.getAsBoolean()) throw new FirebaseFirestoreException(
                    "Session no longer active", FirebaseFirestoreException.Code.UNAUTHENTICATED);
            transaction.set(msgRef, msgData);
            if (poster != null) {
                transaction.set(convRef.collection(type == MessageType.VIDEO ? "videoPosters" : "mediaPreviews").document(messageId),
                        Collections.singletonMap(type == MessageType.VIDEO ? "jpeg" : "preview", poster));
            }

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
        })).continueWithTask(txTask -> {
            if (txTask.isSuccessful()) {
                long seq = txTask.getResult();
                return scoped(uid, msgRef.get(Source.SERVER)).continueWith(task -> {
                    if (task.isSuccessful() && task.getResult().exists()) {
                        return ChatMapper.messageFromDocument(conversationId, task.getResult());
                    }
                    return new Message(
                            messageId, conversationId, uid, type, text, attachment,
                            seq, System.currentTimeMillis());
                });
            }
            Exception originalError = txTask.getException();
            ErrorCode code = toAppError(originalError).getCode();
            long attempted = attemptedSequence.get();
            if (!isContentionCandidate(code, attempted, attempt)) {
                return Tasks.forException(originalError);
            }
            // Firestore evaluates strict sequence Security Rules against the latest committed
            // conversation state, so concurrent sends can fail with PERMISSION_DENIED instead
            // of ABORTED. Re-read the conversation from the server and retry with the same
            // messageId ONLY if the user is still a member and nextSequence actually advanced.
            return scoped(uid, convRef.get(Source.SERVER)).continueWithTask(verifyTask -> {
                if (!verifyTask.isSuccessful()) {
                    return Tasks.forException(originalError);
                }
                DocumentSnapshot latestConv = verifyTask.getResult();
                boolean stillMember = latestConv.exists() && readMemberIds(latestConv).contains(uid);
                Long latestNextSeq = latestConv.getLong("nextSequence");
                if (!shouldRetryAfterSequenceContention(
                        code, attempted, stillMember, latestNextSeq, attempt)) {
                    // Only omit the optional preview on older rules after ruling out a race.
                    if (poster != null && stillMember && code == ErrorCode.PERMISSION_DENIED
                            && latestNextSeq != null && latestNextSeq == attempted) {
                        return sendInternalAttempt(uid, conversationId, messageId, type, text,
                                attachment, attachmentMap, attempt, replyTo, active, null);
                    }
                    return Tasks.forException(originalError);
                }
                long delayMs = retryDelayMs(attempt);
                return delayTask(delayMs).continueWithTask(ignored ->
                        sendInternalAttempt(
                                uid, conversationId, messageId, type, text,
                                attachment, attachmentMap, attempt + 1, replyTo, active, poster));
            });
        });
    }

    static boolean sameAttachmentMap(@Nullable Map<String, Object> expected, @Nullable Object existing) {
        return Objects.equals(expected, existing);
    }

    static boolean isValidDirectConversation(
            @Nullable String type,
            List<String> members,
            String uid,
            String peerUid) {
        return ConversationType.DIRECT.name().equals(type)
                && members != null
                && members.size() == 2
                && members.contains(uid)
                && members.contains(peerUid);
    }

    static boolean isContentionCandidate(ErrorCode code, long attemptedSequence, int attempt) {
        return attempt < MAX_SEND_CONTENTION_RETRIES
                && attemptedSequence > 0L
                && (code == ErrorCode.PERMISSION_DENIED || code == ErrorCode.CONFLICT);
    }

    static boolean shouldRetryAfterSequenceContention(
            ErrorCode code,
            long attemptedSequence,
            boolean stillMember,
            @Nullable Long latestNextSequence,
            int attempt) {
        return isContentionCandidate(code, attemptedSequence, attempt)
                && stillMember
                && latestNextSequence != null
                && latestNextSequence > attemptedSequence;
    }

    private long retryDelayMs(int attempt) {
        long base = RETRY_BASE_DELAY_MS * (attempt + 1L);
        long jitter = ThreadLocalRandom.current().nextLong(RETRY_JITTER_MS + 1L);
        return base + jitter;
    }

    private Task<Void> delayTask(long delayMs) {
        TaskCompletionSource<Void> source = new TaskCompletionSource<>();
        mainHandler.postDelayed(() -> source.trySetResult(null), delayMs);
        return source.getTask();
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
