package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.app.Application;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.DocumentSnapshot;
import vn.edu.hcmute.group2.chatapp.domain.Inbox;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.SearchNormalizer;
import vn.edu.hcmute.group2.chatapp.domain.model.AppError;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Conversation;
import vn.edu.hcmute.group2.chatapp.domain.model.ConversationType;
import vn.edu.hcmute.group2.chatapp.domain.model.MessagePreview;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.domain.repository.ChatRepository;
import vn.edu.hcmute.group2.chatapp.domain.repository.DataObserver;
import vn.edu.hcmute.group2.chatapp.domain.repository.Subscription;
import vn.edu.hcmute.group2.chatapp.domain.repository.UserRepository;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class ChatListViewModel extends AndroidViewModel {
    private static final String KEY_QUERY = "chat_list_query";
    private static final String KEY_ANCHOR_ID = "chat_list_anchor_id";
    private static final long SEARCH_DEBOUNCE_MS = 300L;

    public static final class ConversationRow {
        public final Conversation conversation;
        public final String title;
        @Nullable public final String senderName;
        public final boolean lastFromSelf;
        @Nullable public final UserProfile peer;

        ConversationRow(
                Conversation conversation,
                String title,
                @Nullable String senderName,
                boolean lastFromSelf, @Nullable UserProfile peer) {
            this.conversation = conversation;
            this.title = title;
            this.senderName = senderName;
            this.lastFromSelf = lastFromSelf;
            this.peer = peer;
        }
    }

    public static final class UiState {
        public final boolean loading;
        public final List<ConversationRow> items;
        public final int strangerCount;
        public final long strangerTime;
        public final String query;
        public final boolean hasAnyLoaded;
        @StringRes public final int errorMessage;

        UiState(
                boolean loading,
                List<ConversationRow> items,
                int strangerCount, long strangerTime, String query,
                boolean hasAnyLoaded,
                @StringRes int errorMessage) {
            this.loading = loading;
            this.items = items;
            this.strangerCount = strangerCount;
            this.strangerTime = strangerTime;
            this.query = query;
            this.hasAnyLoaded = hasAnyLoaded;
            this.errorMessage = errorMessage;
        }
    }

    private final SavedStateHandle savedState;
    private final MutableLiveData<UiState> state = new MutableLiveData<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, UserProfile> profileCache = new HashMap<>();
    private final Set<String> loadingProfiles = new HashSet<>();

    private List<Conversation> loadedConversations = Collections.emptyList();
    private boolean initialLoadDone;
    @StringRes private int currentError;
    private String activeQuery;
    private long searchGeneration;
    private Runnable pendingSearch;
    private Subscription subscription;
    private String observedUid;
    private ListenerRegistration contactListener;
    private Set<String> contacts;
    private boolean contactsFailed;
    public final boolean strangers;

    public ChatListViewModel(@NonNull Application application, @NonNull SavedStateHandle savedState) {
        super(application);
        this.savedState = savedState;
        strangers = Boolean.TRUE.equals(savedState.get("strangers"));
        String restored = savedState.get(KEY_QUERY);
        this.activeQuery = restored == null ? "" : restored;
        ensureObserving();
    }

    public LiveData<UiState> state() {
        return state;
    }

    public String savedQuery() {
        String value = savedState.get(KEY_QUERY);
        return value == null ? "" : value;
    }

    @Nullable
    public String anchorConversationId() {
        return savedState.get(KEY_ANCHOR_ID);
    }

    public void setAnchorConversationId(@Nullable String conversationId) {
        savedState.set(KEY_ANCHOR_ID, conversationId);
    }

    public void ensureObserving() {
        String uid = currentUid();
        if (Objects.equals(observedUid, uid) && subscription != null) {
            return;
        }
        stopObserving();
        observedUid = uid;
        loadedConversations = Collections.emptyList();
        initialLoadDone = false;
        contacts = null;
        contactsFailed = false;
        currentError = 0;
        profileCache.clear();
        loadingProfiles.clear();

        ChatApplication app = (ChatApplication) getApplication();
        ChatRepository chats = app.chats();
        if (uid == null || chats == null || app.firestore() == null) {
            initialLoadDone = true;
            currentError = uid == null ? R.string.common_sign_in_required : R.string.common_error;
            publish();
            return;
        }
        publish();
        // Use all contact IDs, not the 30-profile page used by Contacts.
        contactListener = app.firestore().collection("users").document(uid).collection("contacts")
                .addSnapshotListener((snapshot, error) -> {
                    if (!uid.equals(observedUid) || !uid.equals(currentUid())) return;
                    contactsFailed = error != null || snapshot == null;
                    contacts = null;
                    if (!contactsFailed) {
                        contacts = new HashSet<>();
                        for (DocumentSnapshot doc : snapshot.getDocuments()) contacts.add(doc.getId());
                    }
                    publish();
                });
        subscription = chats.observeConversations(new DataObserver<List<Conversation>>() {
            @Override
            public void onData(List<Conversation> data) {
                if (!uid.equals(observedUid) || !uid.equals(currentUid())) return;
                loadedConversations = data == null ? Collections.emptyList() : data;
                initialLoadDone = true;
                currentError = 0;
                fetchMissingProfiles(uid, loadedConversations);
                publish();
            }

            @Override
            public void onError(AppError error) {
                if (!uid.equals(observedUid) || !uid.equals(currentUid())) return;
                initialLoadDone = true;
                currentError = AccountUi.errorText(new AppException(error.getCode(), error.getCause()));
                publish();
            }
        });
    }

    public void retry() {
        stopObserving();
        observedUid = null;
        ensureObserving();
    }

    public void setQuery(String raw) {
        String value = raw == null ? "" : raw;
        if (value.equals(savedQuery()) && value.equals(activeQuery)) {
            return;
        }
        savedState.set(KEY_QUERY, value);
        if (pendingSearch != null) {
            handler.removeCallbacks(pendingSearch);
        }
        final long gen = ++searchGeneration;
        pendingSearch = () -> {
            if (gen != searchGeneration) {
                return;
            }
            activeQuery = value;
            publish();
        };
        handler.postDelayed(pendingSearch, SEARCH_DEBOUNCE_MS);
    }

    private void fetchMissingProfiles(String uid, List<Conversation> conversations) {
        ChatApplication app = (ChatApplication) getApplication();
        UserRepository users = app.accounts();
        if (users == null) {
            return;
        }
        Set<String> needed = new HashSet<>();
        for (Conversation conv : conversations) {
            if (conv.getType() == ConversationType.DIRECT) {
                String peer = conv.peerUidFor(uid);
                if (peer != null) {
                    needed.add(peer);
                }
            }
            MessagePreview preview = conv.getLastMessage();
            if (preview != null && !uid.equals(preview.getSenderId())) {
                needed.add(preview.getSenderId());
            }
        }
        for (String targetUid : needed) {
            if (profileCache.containsKey(targetUid) || loadingProfiles.contains(targetUid)) {
                continue;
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
    }

    private void publish() {
        String uid = observedUid;
        List<ConversationRow> rows = new ArrayList<>();
        String query = activeQuery == null ? "" : activeQuery;
        int count = 0;
        long latest = 0;
        for (Conversation conv : loadedConversations) {
            Inbox inbox = Inbox.classify(conv, uid, contacts);
            if (inbox == Inbox.HIDDEN) continue;
            String title = resolveTitle(uid, conv);
            if (!SearchNormalizer.matches(title, query)) {
                continue;
            }
            if (inbox == Inbox.STRANGERS) {
                count++;
                latest = Math.max(latest, conv.getLastMessageAtMs());
                if (!strangers) continue;
            } else if (strangers) continue;
            MessagePreview preview = conv.getLastMessage();
            boolean fromSelf = preview != null && uid != null && uid.equals(preview.getSenderId());
            String senderName = null;
            if (preview != null && !fromSelf && conv.getType() == ConversationType.GROUP) {
                UserProfile sender = profileCache.get(preview.getSenderId());
                senderName = sender != null
                        ? sender.getDisplayName()
                        : getApplication().getString(R.string.profile_default_name);
            }
            UserProfile peer = conv.getType() == ConversationType.DIRECT
                    ? profileCache.get(conv.peerUidFor(uid)) : null;
            rows.add(new ConversationRow(conv, title, senderName, fromSelf, peer));
        }
        state.setValue(new UiState(
                !initialLoadDone || (currentError == 0 && !contactsFailed && contacts == null),
                Collections.unmodifiableList(rows),
                count, latest, query,
                !rows.isEmpty(),
                contactsFailed ? R.string.common_error : currentError));
    }

    private String resolveTitle(@Nullable String uid, Conversation conv) {
        if (conv.getType() == ConversationType.GROUP) {
            String title = conv.getTitle();
            if (title != null && !title.trim().isEmpty()) {
                return title;
            }
            return getApplication().getString(R.string.chat_default_group_title);
        }
        String peerUid = conv.peerUidFor(uid);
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

    private void stopObserving() {
        if (contactListener != null) {
            contactListener.remove();
            contactListener = null;
        }
        if (subscription != null) {
            subscription.close();
            subscription = null;
        }
    }

    @Override
    protected void onCleared() {
        if (pendingSearch != null) {
            handler.removeCallbacks(pendingSearch);
        }
        stopObserving();
        super.onCleared();
    }
}
