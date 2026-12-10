package vn.edu.hcmute.group2.chatapp.data.local;

import android.os.Handler;
import android.os.Looper;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;
import com.google.android.gms.tasks.Tasks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import vn.edu.hcmute.group2.chatapp.data.mapper.ChatMapper;
import vn.edu.hcmute.group2.chatapp.domain.ChatInput;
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
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService workerExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final CopyOnWriteArrayList<SentListener> sentListeners = new CopyOnWriteArrayList<>();

    private volatile String activeUid;
    private volatile boolean processing;

    public OutboxManager(ChatDatabase db, ChatRepository chatRepository) {
        this.draftDao = db.draftDao();
        this.pendingDao = db.pendingMessageDao();
        this.chatRepository = chatRepository;
    }

    public void addSentListener(SentListener listener) {
        sentListeners.addIfAbsent(listener);
    }

    public void removeSentListener(SentListener listener) {
        sentListeners.remove(listener);
    }

    public void onSessionChanged(@Nullable String uid) {
        if (Objects.equals(activeUid, uid)) {
            if (uid != null) {
                triggerProcess(uid);
            }
            return;
        }
        activeUid = uid;
        if (uid != null) {
            workerExecutor.execute(() -> {
                if (!uid.equals(activeUid)) {
                    return;
                }
                pendingDao.resetInterruptedSending(uid);
                drainQueue(uid);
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
        if (uid == null || !uid.equals(activeUid)) {
            return;
        }
        final String normalized;
        try {
            normalized = ChatInput.normalizeMessageText(rawText);
        } catch (IllegalArgumentException e) {
            return;
        }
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
        ioExecutor.execute(() -> {
            if (!uid.equals(activeUid)) {
                return;
            }
            pendingDao.insert(entity);
            draftDao.delete(uid, conversationId);
            triggerProcess(uid);
        });
    }

    public void retry(String uid, String conversationId, String messageId) {
        if (uid == null || !uid.equals(activeUid)) {
            return;
        }
        ioExecutor.execute(() -> {
            if (!uid.equals(activeUid)) {
                return;
            }
            pendingDao.updateStatus(uid, conversationId, messageId, SendState.QUEUED.name(), 0, null);
            triggerProcess(uid);
        });
    }

    public void cancel(String uid, String conversationId, String messageId) {
        if (uid == null) {
            return;
        }
        ioExecutor.execute(() -> pendingDao.delete(uid, conversationId, messageId));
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

    private void triggerProcess(String uid) {
        if (processing) {
            return;
        }
        workerExecutor.execute(() -> drainQueue(uid));
    }

    private void drainQueue(String uid) {
        if (!uid.equals(activeUid)) {
            return;
        }
        processing = true;
        try {
            List<PendingMessageEntity> queued = pendingDao.listQueuedForUser(uid);
            for (PendingMessageEntity item : queued) {
                if (!uid.equals(activeUid)) {
                    break;
                }
                int nextAttempt = item.attemptCount + 1;
                pendingDao.updateStatus(
                        uid, item.conversationId, item.messageId,
                        SendState.SENDING.name(), nextAttempt, null);
                try {
                    Message sent = Tasks.await(chatRepository.sendText(
                            item.conversationId,
                            item.messageId,
                            item.text == null ? "" : item.text));
                    if (!uid.equals(activeUid)) {
                        break;
                    }
                    pendingDao.delete(uid, item.conversationId, item.messageId);
                    mainHandler.post(() -> {
                        for (SentListener listener : sentListeners) {
                            listener.onMessageSent(sent);
                        }
                    });
                } catch (ExecutionException e) {
                    if (!uid.equals(activeUid)) {
                        break;
                    }
                    Throwable cause = e.getCause();
                    ErrorCode code = cause instanceof AppException
                            ? ((AppException) cause).getError().getCode()
                            : ErrorCode.UNKNOWN;
                    // Per DATA_CONTRACTS section 7.2: temporary NETWORK errors return to QUEUED;
                    // permission/validation/permanent errors move to FAILED without infinite retry.
                    SendState nextState = code == ErrorCode.NETWORK ? SendState.QUEUED : SendState.FAILED;
                    pendingDao.updateStatus(
                            uid, item.conversationId, item.messageId,
                            nextState.name(), nextAttempt, code.name());
                    if (code == ErrorCode.NETWORK) {
                        // Stop draining on network outage to avoid tight retry loops.
                        break;
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    pendingDao.updateStatus(
                            uid, item.conversationId, item.messageId,
                            SendState.QUEUED.name(), item.attemptCount, ErrorCode.NETWORK.name());
                    break;
                }
            }
        } finally {
            processing = false;
        }
    }

    public interface DraftCallback {
        void onLoaded(String text);
    }
}
