package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.SavedStateHandle;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.data.local.OutboxManager;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreChatRepository;
import vn.edu.hcmute.group2.chatapp.domain.ChatInput;
import vn.edu.hcmute.group2.chatapp.domain.MessageMerger;
import vn.edu.hcmute.group2.chatapp.domain.model.AppError;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Conversation;
import vn.edu.hcmute.group2.chatapp.domain.model.ConversationType;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageCursor;
import vn.edu.hcmute.group2.chatapp.domain.model.MessagePage;
import vn.edu.hcmute.group2.chatapp.domain.model.PendingMessage;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.domain.repository.DataObserver;
import vn.edu.hcmute.group2.chatapp.domain.repository.Subscription;
import vn.edu.hcmute.group2.chatapp.domain.repository.UserRepository;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class ChatViewModel extends AndroidViewModel {
    private static final String KEY_CONVERSATION_ID = "conversationId";
    private static final String KEY_DRAFT = "chat_draft";
    private static final String KEY_ANCHOR_MESSAGE_ID = "chat_anchor_message_id";
    private static final String KEY_JUMP_MESSAGE_ID = "chat_jump_message_id";
    private static final long DRAFT_DEBOUNCE_MS = 300L;

    public static final class UiState {
        public final String currentUid;
        public final String title;
        public final boolean isGroup;
        @Nullable public final String peerUid;
        public final boolean loadingInitial;
        public final boolean loadingOlder;
        public final boolean hasMoreOlder;
        public final List<MessageMerger.DisplayMessage> messages;
        public final Map<String, String> senderNames;
        @StringRes public final int errorMessage;
        public final boolean accessLost;

        UiState(
                String currentUid,
                String title,
                boolean isGroup,
                @Nullable String peerUid,
                boolean loadingInitial,
                boolean loadingOlder,
                boolean hasMoreOlder,
                List<MessageMerger.DisplayMessage> messages,
                Map<String, String> senderNames,
                @StringRes int errorMessage,
                boolean accessLost) {
            this.currentUid = currentUid;
            this.title = title;
            this.isGroup = isGroup;
            this.peerUid = peerUid;
            this.loadingInitial = loadingInitial;
            this.loadingOlder = loadingOlder;
            this.hasMoreOlder = hasMoreOlder;
            this.messages = messages;
            this.senderNames = senderNames;
            this.errorMessage = errorMessage;
            this.accessLost = accessLost;
        }
    }

    private final SavedStateHandle savedState;
    private final MutableLiveData<UiState> state = new MutableLiveData<>();
    private final MutableLiveData<String> loadedDraftEvent = new MutableLiveData<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, UserProfile> profileCache = new HashMap<>();
    private final Set<String> loadingProfiles = new HashSet<>();

    private String conversationId;
    private String observedUid;
    private Conversation conversation;
    private List<Message> serverMessages = Collections.emptyList();
    private List<PendingMessage> pendingMessages = Collections.emptyList();
    private boolean initialMessagesLoaded;
    private boolean loadingOlder;
    private boolean hasMoreOlder = true;
    private boolean loadingGap;
    private long lastSyncedSequence;
    @StringRes private int currentError;
    private boolean accessLost;
    private boolean draftLoadedFromDb;

    private Subscription conversationSub;
    private Subscription messagesSub;
    private LiveData<List<PendingMessage>> pendingLiveData;
    private Observer<List<PendingMessage>> pendingObserver;
    private OutboxManager.SentListener sentListener;
    private Runnable pendingDraftSave;

    public ChatViewModel(@NonNull Application application, @NonNull SavedStateHandle savedState) {
        super(application);
        this.savedState = savedState;
        String argId = savedState.get(KEY_CONVERSATION_ID);
        if (argId != null && !argId.isEmpty()) {
            init(argId);
        }
    }

    public void init(String convId) {
        String uid = currentUid();
        if (Objects.equals(conversationId, convId) && Objects.equals(observedUid, uid)
                && messagesSub != null) {
            return;
        }
        cleanupSubscriptions();
        conversationId = convId;
        observedUid = uid;
        savedState.set(KEY_CONVERSATION_ID, convId);
        conversation = null;
        serverMessages = Collections.emptyList();
        pendingMessages = Collections.emptyList();
        initialMessagesLoaded = false;
        loadingOlder = false;
        hasMoreOlder = true;
        loadingGap = false;
        lastSyncedSequence = 0L;
        currentError = 0;
        accessLost = false;

        ChatApplication app = (ChatApplication) getApplication();
        FirestoreChatRepository repo = app.chatRepository();
        OutboxManager outbox = app.outbox();

        if (uid == null || repo == null || outbox == null) {
            initialMessagesLoaded = true;
            currentError = uid == null ? R.string.common_sign_in_required : R.string.common_error;
            publish();
            return;
        }

        if (!draftLoadedFromDb) {
            String savedDraft = savedState.get(KEY_DRAFT);
            if (savedDraft != null) {
                draftLoadedFromDb = true;
                loadedDraftEvent.setValue(savedDraft);
            } else {
                outbox.loadDraft(uid, convId, text -> {
                    if (!Objects.equals(conversationId, convId) || !Objects.equals(observedUid, uid)) {
                        return;
                    }
                    draftLoadedFromDb = true;
                    String existing = savedState.get(KEY_DRAFT);
                    if (existing == null || existing.isEmpty()) {
                        savedState.set(KEY_DRAFT, text);
                        loadedDraftEvent.setValue(text);
                    }
                });
            }
        }

        sentListener = sent -> {
            if (!Objects.equals(conversationId, sent.getConversationId())) {
                return;
            }
            serverMessages = MessageMerger.mergeServerMessages(
                    serverMessages, Collections.singletonList(sent));
            if (sent.getSequence() > lastSyncedSequence) {
                lastSyncedSequence = sent.getSequence();
            }
            publish();
        };
        outbox.addSentListener(sentListener);

        pendingLiveData = outbox.observePending(uid, convId);
        pendingObserver = list -> {
            pendingMessages = list == null ? Collections.emptyList() : list;
            publish();
        };
        pendingLiveData.observeForever(pendingObserver);

        conversationSub = repo.observeConversation(convId, new DataObserver<Conversation>() {
            @Override
            public void onData(Conversation data) {
                conversation = data;
                accessLost = false;
                fetchProfilesForConversation(uid, data);
                publish();
            }

            @Override
            public void onError(AppError error) {
                if (error.getCode() == ErrorCode.PERMISSION_DENIED
                        || error.getCode() == ErrorCode.NOT_FOUND) {
                    accessLost = true;
                    currentError = R.string.chat_access_lost;
                } else {
                    currentError = AccountUi.errorText(new AppException(error.getCode(), error.getCause()));
                }
                publish();
            }
        });

        messagesSub = repo.observeMessages(convId, new DataObserver<List<Message>>() {
            @Override
            public void onData(List<Message> window) {
                List<Message> incoming = window == null ? Collections.emptyList() : window;
                boolean needGap = false;
                if (lastSyncedSequence > 0L && !incoming.isEmpty()) {
                    long windowOldest = incoming.get(0).getSequence();
                    if (windowOldest > lastSyncedSequence + 1L) {
                        needGap = true;
                    }
                }
                serverMessages = MessageMerger.mergeServerMessages(serverMessages, incoming);
                if (!initialMessagesLoaded) {
                    initialMessagesLoaded = true;
                    if (incoming.size() < ChatInput.PAGE_SIZE
                            || (!incoming.isEmpty() && incoming.get(0).getSequence() <= 1L)) {
                        hasMoreOlder = false;
                    }
                }
                if (needGap) {
                    recoverGap(repo, uid, convId, lastSyncedSequence);
                } else if (!serverMessages.isEmpty()) {
                    long newest = serverMessages.get(serverMessages.size() - 1).getSequence();
                    if (newest > lastSyncedSequence) {
                        lastSyncedSequence = newest;
                    }
                }
                fetchProfilesForMessages(uid, incoming);
                currentError = 0;
                publish();
            }

            @Override
            public void onError(AppError error) {
                initialMessagesLoaded = true;
                if (error.getCode() == ErrorCode.PERMISSION_DENIED) {
                    accessLost = true;
                    currentError = R.string.chat_access_lost;
                } else {
                    currentError = AccountUi.errorText(new AppException(error.getCode(), error.getCause()));
                }
                publish();
            }
        });

        publish();
    }

    private void recoverGap(
            FirestoreChatRepository repo,
            String uid,
            String convId,
            long afterSeq) {
        if (loadingGap) {
            return;
        }
        loadingGap = true;
        repo.loadGap(convId, afterSeq).addOnCompleteListener(task -> {
            loadingGap = false;
            if (!Objects.equals(conversationId, convId) || !Objects.equals(observedUid, uid)) {
                return;
            }
            if (task.isSuccessful() && task.getResult() != null) {
                List<Message> gap = task.getResult();
                serverMessages = MessageMerger.mergeServerMessages(serverMessages, gap);
                if (!serverMessages.isEmpty()) {
                    lastSyncedSequence = serverMessages.get(serverMessages.size() - 1).getSequence();
                }
                fetchProfilesForMessages(uid, gap);
                publish();
            }
        });
    }

    public void loadOlder() {
        if (loadingOlder || !hasMoreOlder || serverMessages.isEmpty() || conversationId == null) {
            return;
        }
        long oldestSeq = serverMessages.get(0).getSequence();
        if (oldestSeq <= 1L) {
            hasMoreOlder = false;
            publish();
            return;
        }
        ChatApplication app = (ChatApplication) getApplication();
        FirestoreChatRepository repo = app.chatRepository();
        if (repo == null) {
            return;
        }
        String convId = conversationId;
        String uid = observedUid;
        loadingOlder = true;
        publish();

        repo.loadOlder(convId, new MessageCursor(convId, oldestSeq))
                .addOnCompleteListener(task -> {
                    if (!Objects.equals(conversationId, convId) || !Objects.equals(observedUid, uid)) {
                        return;
                    }
                    loadingOlder = false;
                    if (task.isSuccessful() && task.getResult() != null) {
                        MessagePage page = task.getResult();
                        serverMessages = MessageMerger.mergeServerMessages(
                                serverMessages, page.getItems());
                        hasMoreOlder = page.hasMore();
                        fetchProfilesForMessages(uid, page.getItems());
                        currentError = 0;
                    } else {
                        currentError = R.string.chat_load_older_error;
                    }
                    publish();
                });
    }

    public void onDraftChanged(String text) {
        String value = text == null ? "" : text;
        String current = savedState.get(KEY_DRAFT);
        if (value.equals(current)) {
            return;
        }
        savedState.set(KEY_DRAFT, value);
        if (pendingDraftSave != null) {
            handler.removeCallbacks(pendingDraftSave);
        }
        final String uid = observedUid;
        final String convId = conversationId;
        pendingDraftSave = () -> saveDraftToRoom(uid, convId, value);
        handler.postDelayed(pendingDraftSave, DRAFT_DEBOUNCE_MS);
    }

    public void flushDraftNow() {
        if (pendingDraftSave != null) {
            handler.removeCallbacks(pendingDraftSave);
            pendingDraftSave = null;
        }
        String value = savedState.get(KEY_DRAFT);
        if (value != null && observedUid != null && conversationId != null) {
            saveDraftToRoom(observedUid, conversationId, value);
        }
    }

    public boolean sendText(String rawText) {
        if (!ChatInput.isValidMessageText(rawText) || observedUid == null || conversationId == null) {
            return false;
        }
        ChatApplication app = (ChatApplication) getApplication();
        OutboxManager outbox = app.outbox();
        if (outbox == null) {
            return false;
        }
        if (pendingDraftSave != null) {
            handler.removeCallbacks(pendingDraftSave);
            pendingDraftSave = null;
        }
        savedState.set(KEY_DRAFT, "");
        outbox.enqueueText(observedUid, conversationId, rawText);
        return true;
    }

    public void retryMessage(String messageId) {
        ChatApplication app = (ChatApplication) getApplication();
        OutboxManager outbox = app.outbox();
        if (outbox != null && observedUid != null && conversationId != null) {
            outbox.retry(observedUid, conversationId, messageId);
        }
    }

    public void cancelMessage(String messageId) {
        ChatApplication app = (ChatApplication) getApplication();
        OutboxManager outbox = app.outbox();
        if (outbox != null && observedUid != null && conversationId != null) {
            outbox.cancel(observedUid, conversationId, messageId);
        }
    }

    public LiveData<UiState> state() {
        return state;
    }

    public LiveData<String> loadedDraftEvent() {
        return loadedDraftEvent;
    }

    public List<Message> loadedServerMessages() {
        return serverMessages;
    }

    public String senderNameFor(String senderId) {
        if (senderId == null) {
            return getApplication().getString(R.string.profile_default_name);
        }
        UserProfile profile = profileCache.get(senderId);
        if (profile != null && !profile.getDisplayName().trim().isEmpty()) {
            return profile.getDisplayName();
        }
        return getApplication().getString(R.string.profile_default_name);
    }

    @Nullable
    public String currentUidValue() {
        return observedUid;
    }

    @Nullable
    public String anchorMessageId() {
        return savedState.get(KEY_ANCHOR_MESSAGE_ID);
    }

    public void setAnchorMessageId(@Nullable String messageId) {
        savedState.set(KEY_ANCHOR_MESSAGE_ID, messageId);
    }

    public void requestJumpToMessage(@Nullable String messageId) {
        savedState.set(KEY_JUMP_MESSAGE_ID, messageId);
    }

    @Nullable
    public String consumeJumpToMessage() {
        String target = savedState.get(KEY_JUMP_MESSAGE_ID);
        if (target != null) {
            savedState.set(KEY_JUMP_MESSAGE_ID, null);
        }
        return target;
    }

    private void saveDraftToRoom(@Nullable String uid, @Nullable String convId, String value) {
        if (uid == null || convId == null) {
            return;
        }
        ChatApplication app = (ChatApplication) getApplication();
        OutboxManager outbox = app.outbox();
        if (outbox != null) {
            outbox.saveDraft(uid, convId, value);
        }
    }

    private void fetchProfilesForConversation(String uid, Conversation conv) {
        for (String memberId : conv.getMemberIds()) {
            fetchProfileIfNeeded(uid, memberId);
        }
    }

    private void fetchProfilesForMessages(String uid, List<Message> messages) {
        for (Message msg : messages) {
            fetchProfileIfNeeded(uid, msg.getSenderId());
        }
    }

    private void fetchProfileIfNeeded(String uid, String targetUid) {
        if (targetUid == null || profileCache.containsKey(targetUid)
                || loadingProfiles.contains(targetUid)) {
            return;
        }
        ChatApplication app = (ChatApplication) getApplication();
        UserRepository users = app.accounts();
        if (users == null) {
            return;
        }
        loadingProfiles.add(targetUid);
        users.getProfile(targetUid).addOnCompleteListener(task -> {
            loadingProfiles.remove(targetUid);
            if (!Objects.equals(observedUid, uid)) {
                return;
            }
            if (task.isSuccessful() && task.getResult() != null) {
                profileCache.put(targetUid, task.getResult());
                publish();
            }
        });
    }

    private void publish() {
        String uid = observedUid == null ? "" : observedUid;
        boolean isGroup = conversation != null && conversation.getType() == ConversationType.GROUP;
        String peerUid = conversation == null ? null : conversation.peerUidFor(uid);
        String title = resolveTitle(isGroup, peerUid);
        List<MessageMerger.DisplayMessage> merged =
                MessageMerger.mergeTimeline(serverMessages, pendingMessages);
        Map<String, String> names = new HashMap<>();
        for (Map.Entry<String, UserProfile> entry : profileCache.entrySet()) {
            names.put(entry.getKey(), entry.getValue().getDisplayName());
        }
        state.setValue(new UiState(
                uid,
                title,
                isGroup,
                peerUid,
                !initialMessagesLoaded,
                loadingOlder,
                hasMoreOlder,
                Collections.unmodifiableList(merged),
                Collections.unmodifiableMap(names),
                currentError,
                accessLost));
    }

    private String resolveTitle(boolean isGroup, @Nullable String peerUid) {
        if (conversation == null) {
            return getApplication().getString(R.string.chat_title);
        }
        if (isGroup) {
            String t = conversation.getTitle();
            return (t != null && !t.trim().isEmpty())
                    ? t
                    : getApplication().getString(R.string.chat_default_group_title);
        }
        UserProfile peer = peerUid == null ? null : profileCache.get(peerUid);
        if (peer != null && !peer.getDisplayName().trim().isEmpty()) {
            return peer.getDisplayName();
        }
        return getApplication().getString(R.string.profile_default_name);
    }

    @Nullable
    private String currentUid() {
        ChatApplication app = (ChatApplication) getApplication();
        FirebaseAuth auth = app.auth();
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        return user == null ? null : user.getUid();
    }

    private void cleanupSubscriptions() {
        if (conversationSub != null) {
            conversationSub.close();
            conversationSub = null;
        }
        if (messagesSub != null) {
            messagesSub.close();
            messagesSub = null;
        }
        if (pendingLiveData != null && pendingObserver != null) {
            pendingLiveData.removeObserver(pendingObserver);
            pendingLiveData = null;
            pendingObserver = null;
        }
        if (sentListener != null) {
            ChatApplication app = (ChatApplication) getApplication();
            OutboxManager outbox = app.outbox();
            if (outbox != null) {
                outbox.removeSentListener(sentListener);
            }
            sentListener = null;
        }
    }

    @Override
    protected void onCleared() {
        flushDraftNow();
        cleanupSubscriptions();
        super.onCleared();
    }
}
