package vn.edu.hcmute.group2.chatapp.data.local;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import vn.edu.hcmute.group2.chatapp.data.media.MediaFiles;
import vn.edu.hcmute.group2.chatapp.data.media.VideoPoster;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import vn.edu.hcmute.group2.chatapp.data.mapper.ChatMapper;
import vn.edu.hcmute.group2.chatapp.domain.ChatInput;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreChatRepository;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.repository.MediaStorage;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.domain.model.PendingMessage;
import vn.edu.hcmute.group2.chatapp.domain.model.SendState;
import vn.edu.hcmute.group2.chatapp.domain.repository.ChatRepository;

/**
 * Manages the Room-backed draft store and pending message outbox for the active user.
 * Enforces account isolation (DATA_CONTRACTS v1 section 7.2) and idempotent retries using
 * the same {@code messageId}.
 */
public final class OutboxManager {
    public interface SentListener {
        void onMessageSent(Message message);
    }

    private final DraftDao draftDao;
    private final PendingMessageDao pendingDao;
    private final ChatRepository chatRepository;
    @Nullable private final MediaStorage mediaStorage;
    @Nullable private final Context appContext;
    private final Set<String> cancelled = ConcurrentHashMap.newKeySet();
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService workerExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final CopyOnWriteArrayList<SentListener> sentListeners = new CopyOnWriteArrayList<>();

    private volatile String activeUid;
    private volatile long sessionGeneration;

    public OutboxManager(ChatDatabase db, ChatRepository chatRepository) {
        this(db, chatRepository, null);
    }

    public OutboxManager(ChatDatabase db, ChatRepository chatRepository, @Nullable MediaStorage mediaStorage) {
        this(db, chatRepository, mediaStorage, null);
    }

    public OutboxManager(ChatDatabase db, ChatRepository chatRepository, @Nullable MediaStorage mediaStorage,
                         @Nullable Context context) {
        this.appContext = context == null ? null : context.getApplicationContext();
        this.draftDao = db.draftDao();
        this.pendingDao = db.pendingMessageDao();
        this.chatRepository = chatRepository;
        this.mediaStorage = mediaStorage;
    }

    public void addSentListener(SentListener listener) {
        sentListeners.addIfAbsent(listener);
    }

    public void removeSentListener(SentListener listener) {
        sentListeners.remove(listener);
    }

    public synchronized void onSessionChanged(@Nullable String uid) {
        if (Objects.equals(activeUid, uid)) {
            if (uid != null) {
                triggerProcess(uid);
            }
            return;
        }
        sessionGeneration++;
        activeUid = uid;
        long generation = sessionGeneration;
        if (uid != null) {
            workerExecutor.execute(() -> {
                if (!sessionActive(uid, generation)) {
                    return;
                }
                pendingDao.resetInterruptedSending(uid);
                drainQueue(uid, generation);
            });
        }
    }

    public LiveData<List<PendingMessage>> observePending(String uid, String conversationId) {
        return Transformations.map(pendingDao.observeByConversation(uid, conversationId), entities -> {
            if (entities == null || entities.isEmpty()) {
                return Collections.emptyList();
            }
            List<PendingMessage> out = new ArrayList<>(entities.size());
            for (PendingMessageEntity entity : entities) {
                out.add(ChatMapper.pendingFromEntity(entity));
            }
            return Collections.unmodifiableList(out);
        });
    }

    public void enqueueText(String uid, String conversationId, String rawText) {
        enqueueText(uid, conversationId, rawText, null);
    }

    public void enqueueText(String uid, String conversationId, String rawText, String replyTo) {
        if (uid == null || !uid.equals(activeUid)) {
            return;
        }
        final String normalized;
        try {
            normalized = ChatInput.normalizeMessageText(rawText);
        } catch (IllegalArgumentException e) {
            return;
        }
        if (!ChatInput.isValidDocId(conversationId)) return;
        long generation = sessionGeneration;
        String messageId = ChatInput.newMessageId();
        long now = System.currentTimeMillis();
        PendingMessageEntity entity = new PendingMessageEntity(
                uid,
                conversationId,
                messageId,
                MessageType.TEXT.name(),
                normalized,
                null,
                null,
                SendState.QUEUED.name(),
                now,
                0,
                null);
        entity.replyTo = replyTo;
        ioExecutor.execute(() -> {
            if (!sessionActive(uid, generation)) {
                return;
            }
            pendingDao.insert(entity);
            draftDao.delete(uid, conversationId);
            triggerProcess(uid);
        });
    }

    /** UI generates mid once, after prepare; retry never changes the ID or file. */
    public Task<Void> enqueueMedia(String uid, String conversationId, String messageId,
                                   MessageType type, String localFilePath) {
        long generation = sessionGeneration;
        if (!sessionActive(uid, generation)) return Tasks.forException(new AppException(ErrorCode.UNAUTHENTICATED));
        if (!MediaInput.validIds(conversationId, messageId, uid) || MediaInput.limitBytes(type) == 0
                || localFilePath == null || !new File(localFilePath).isFile())
            return Tasks.forException(new AppException(ErrorCode.VALIDATION));
        return Tasks.call(ioExecutor, () -> {
            if (!sessionActive(uid, generation)) throw new AppException(ErrorCode.UNAUTHENTICATED);
            if (cancelled.contains(key(uid, conversationId, messageId))) throw new AppException(ErrorCode.CONFLICT);
            PendingMessageEntity entity = new PendingMessageEntity(uid, conversationId, messageId, type.name(),
                    null, null, localFilePath, SendState.QUEUED.name(), System.currentTimeMillis(), 0, null);
            if (pendingDao.insert(entity) == -1) {
                PendingMessageEntity existing = pendingDao.getById(uid, conversationId, messageId);
                if (existing == null || !type.name().equals(existing.type)
                        || !localFilePath.equals(existing.localFilePath) || SendState.CANCELLED.name().equals(existing.state))
                    throw new AppException(ErrorCode.CONFLICT);
            }
            triggerProcess(uid);
            return null;
        });
    }

    public void retry(String uid, String conversationId, String messageId) {
        if (uid == null || !uid.equals(activeUid)) {
            return;
        }
        long generation = sessionGeneration;
        ioExecutor.execute(() -> {
            if (!sessionActive(uid, generation)) return;
            pendingDao.retry(uid, conversationId, messageId);
            triggerProcess(uid);
        });
    }

    /** Serialize selection cleanup with enqueueMedia. A restored screen may lag behind Room. */
    public void discardSelection(String uid, String cid, String mid, String path) {
        if (appContext == null || path == null || !MediaInput.validIds(cid, mid, uid)) return;
        ioExecutor.execute(() -> {
            if (pendingDao.getById(uid, cid, mid) == null) {
                MediaFiles.deletePrivateCopy(appContext, path, uid, cid, mid);
            }
        });
    }

    private void deleteMediaCopy(PendingMessageEntity row) {
        if (appContext != null && row != null && row.localFilePath != null) {
            MediaFiles.deletePrivateCopy(appContext, row.localFilePath, row.uid, row.conversationId, row.messageId);
        }
    }

    public void cancel(String uid, String conversationId, String messageId) {
        if (uid == null) {
            return;
        }
        // Immediate fence plus persisted tombstone; a late upload callback must not resurrect the row.
        cancelled.add(key(uid, conversationId, messageId));
        ioExecutor.execute(() -> {
            pendingDao.cancel(uid, conversationId, messageId);
            PendingMessageEntity row = pendingDao.getById(uid, conversationId, messageId);
            if (row != null && SendState.CANCELLED.name().equals(row.state)) deleteMediaCopy(row);
        });
    }

    public void loadDraft(String uid, String conversationId, DraftCallback callback) {
        if (uid == null) {
            mainHandler.post(() -> callback.onLoaded(""));
            return;
        }
        ioExecutor.execute(() -> {
            DraftEntity entity = draftDao.get(uid, conversationId);
            String text = entity == null ? "" : entity.text;
            mainHandler.post(() -> callback.onLoaded(text));
        });
    }

    public void saveDraft(String uid, String conversationId, String text) {
        if (uid == null) {
            return;
        }
        String value = text == null ? "" : text;
        ioExecutor.execute(() -> {
            if (value.trim().isEmpty()) {
                draftDao.delete(uid, conversationId);
            } else {
                draftDao.upsert(new DraftEntity(uid, conversationId, value, System.currentTimeMillis()));
            }
        });
    }

    public void clearDraft(String uid, String conversationId) {
        if (uid == null) {
            return;
        }
        ioExecutor.execute(() -> draftDao.delete(uid, conversationId));
    }

    /** Wake only the currently active account when a validated network becomes available. */
    public synchronized void onConnectivityRestored() {
        if (activeUid != null) triggerProcess(activeUid);
    }

    private void triggerProcess(String uid) {
        long generation = sessionGeneration;
        // Always schedule a wake-up: skipping while draining can strand a newly inserted row.
        workerExecutor.execute(() -> drainQueue(uid, generation));
    }

    private boolean sessionActive(String uid, long generation) {
        return uid != null && uid.equals(activeUid) && generation == sessionGeneration;
    }

    private static String key(String uid, String cid, String mid) { return uid + "/" + cid + "/" + mid; }

    /** Safe on any thread, including Tasks' main-thread contention continuations. */
    private boolean requestActive(PendingMessageEntity item, long generation) {
        return sessionActive(item.uid, generation)
                && !cancelled.contains(key(item.uid, item.conversationId, item.messageId));
    }

    /** Worker-only durable row check; never call a Room DAO from a Firebase continuation. */
    private boolean canSend(PendingMessageEntity item, long generation) {
        if (!requestActive(item, generation)) return false;
        PendingMessageEntity row = pendingDao.getById(item.uid, item.conversationId, item.messageId);
        return row != null && SendState.SENDING.name().equals(row.state);
    }

    private Task<Message> send(PendingMessageEntity row, MessageType type, Attachment attachment, BooleanSupplier fence) {
        if (chatRepository instanceof FirestoreChatRepository) {
            FirestoreChatRepository firestore = (FirestoreChatRepository) chatRepository;
            byte[] poster = VideoPoster.create(appContext, row.localFilePath, row.uid,
                    row.conversationId, row.messageId, type);
            return type == MessageType.TEXT
                    ? firestore.sendTextForUser(row.uid, row.conversationId, row.messageId, row.text, row.replyTo, fence)
                    : firestore.sendMediaForUser(row.uid, row.conversationId, row.messageId, type, attachment, fence, poster);
        }
        // Test/alternative repositories must enforce their own auth scope, just like ChatRepository's contract.
        return type == MessageType.TEXT ? chatRepository.sendText(row.conversationId, row.messageId, row.text)
                : chatRepository.sendMedia(row.conversationId, row.messageId, type, attachment);
    }

    private void drainQueue(String uid, long generation) {
        if (!sessionActive(uid, generation)) return;
        // Preserve order within each conversation while other conversations keep draining.
        java.util.Set<String> blocked = new java.util.HashSet<>();
        boolean retryScheduled = false;
        for (PendingMessageEntity item : pendingDao.listQueuedForUser(uid)) {
            if (blocked.contains(item.conversationId)) continue;
            if (!sessionActive(uid, generation)) break;
            if (cancelled.contains(key(uid, item.conversationId, item.messageId))
                    || pendingDao.claim(uid, item.conversationId, item.messageId) == 0) continue;
            PendingMessageEntity row = pendingDao.getById(uid, item.conversationId, item.messageId);
            if (row == null) continue;
            try {
                if (!canSend(row, generation)) continue;
                MessageType type;
                try { type = MessageType.valueOf(row.type); }
                catch (IllegalArgumentException e) { throw new AppException(ErrorCode.VALIDATION); }
                Attachment attachment = null;
                if (type != MessageType.TEXT) {
                    if (row.attachmentJson == null) {
                        if (mediaStorage == null) throw new AppException(ErrorCode.MEDIA_UNAVAILABLE);
                        if (appContext != null && (row.localFilePath == null || !new java.io.File(row.localFilePath).isFile()))
                            throw new AppException(ErrorCode.MEDIA_MISSING);
                        attachment = Tasks.await(mediaStorage.upload(row.conversationId, row.messageId, type, row.localFilePath));
                        if (!canSend(row, generation)) continue;
                        if (!MediaInput.validAttachment(row.conversationId, row.messageId, uid, type, attachment))
                            throw new AppException(ErrorCode.VALIDATION);
                        String json = ChatMapper.attachmentToJson(attachment);
                        if (json == null) throw new AppException(ErrorCode.UNKNOWN);
                        // Only the confirmed upload Task may set this column; it is durable before Firestore send.
                        if (pendingDao.updateAttachment(uid, row.conversationId, row.messageId, json) == 0) continue;
                    } else {
                        attachment = ChatMapper.attachmentFromJson(row.attachmentJson);
                        if (!MediaInput.validAttachment(row.conversationId, row.messageId, uid, type, attachment))
                            throw new AppException(ErrorCode.VALIDATION);
                    }
                }
                if (!canSend(row, generation)) continue;
                Message sent = Tasks.await(send(row, type, attachment, () -> requestActive(row, generation)));
                // A confirmed committed send wins over a late cancel. It cannot be retracted in v1.
                pendingDao.delete(uid, row.conversationId, row.messageId);
                deleteMediaCopy(row);
                cancelled.remove(key(uid, row.conversationId, row.messageId));
                mainHandler.post(() -> {
                    if (!sessionActive(uid, generation)) return;
                    for (SentListener listener : sentListeners) listener.onMessageSent(sent);
                });
            } catch (ExecutionException | AppException e) {
                if (!sessionActive(uid, generation)) break;
                if (!canSend(row, generation)) continue;
                Throwable cause = e instanceof ExecutionException ? e.getCause() : e;
                ErrorCode code = cause instanceof AppException ? ((AppException) cause).getError().getCode() : ErrorCode.UNKNOWN;
                SendState state = code == ErrorCode.NETWORK ? SendState.QUEUED : SendState.FAILED;
                pendingDao.updateStatus(uid, row.conversationId, row.messageId, state.name(), row.attemptCount, code.name());
                if (code == ErrorCode.NETWORK) {
                    blocked.add(row.conversationId);
                    if (row.attemptCount <= 3 && !retryScheduled) {
                        retryScheduled = true;
                        mainHandler.postDelayed(() -> {
                            if (sessionActive(uid, generation)) triggerProcess(uid);
                        }, 2000L << Math.max(0, row.attemptCount - 1));
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                if (canSend(row, generation)) pendingDao.updateStatus(uid, row.conversationId, row.messageId,
                        SendState.QUEUED.name(), row.attemptCount, ErrorCode.NETWORK.name());
                break;
            }
        }
    }

    public interface DraftCallback {
        void onLoaded(String text);
    }
}
