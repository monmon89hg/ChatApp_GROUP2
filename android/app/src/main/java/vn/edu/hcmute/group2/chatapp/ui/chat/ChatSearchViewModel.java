package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import vn.edu.hcmute.group2.chatapp.domain.SearchNormalizer;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

public final class ChatSearchViewModel extends ViewModel {
    private static final String KEY_QUERY = "chat_search_query";
    private static final String KEY_ANCHOR_ID = "chat_search_anchor_id";
    private static final long SEARCH_DEBOUNCE_MS = 300L;

    public static final class SearchItem {
        public final Message message;
        public final String senderName;

        SearchItem(Message message, String senderName) {
            this.message = message;
            this.senderName = senderName;
        }
    }

    public static final class UiState {
        public final String query;
        public final List<SearchItem> results;

        UiState(String query, List<SearchItem> results) {
            this.query = query;
            this.results = results;
        }
    }

    private final SavedStateHandle savedState;
    private final MutableLiveData<UiState> state = new MutableLiveData<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private List<Message> sourceMessages = Collections.emptyList();
    private SenderLookup senderLookup = id -> "";
    private long generation;
    private Runnable pendingTask;

    public interface SenderLookup {
        String nameFor(String senderId);
    }

    public ChatSearchViewModel(@NonNull SavedStateHandle savedState) {
        this.savedState = savedState;
    }

    public LiveData<UiState> state() {
        return state;
    }

    public String savedQuery() {
        String value = savedState.get(KEY_QUERY);
        return value == null ? "" : value;
    }

    @Nullable
    public String anchorMessageId() {
        return savedState.get(KEY_ANCHOR_ID);
    }

    public void setAnchorMessageId(@Nullable String messageId) {
        savedState.set(KEY_ANCHOR_ID, messageId);
    }

    public void bindSource(List<Message> loadedMessages, SenderLookup lookup) {
        this.sourceMessages = loadedMessages == null ? Collections.emptyList() : loadedMessages;
        this.senderLookup = lookup;
        runFilterNow(savedQuery());
    }

    public void onQueryChanged(String raw) {
        String value = raw == null ? "" : raw;
        if (value.equals(savedQuery()) && state.getValue() != null) {
            return;
        }
        savedState.set(KEY_QUERY, value);
        if (pendingTask != null) {
            handler.removeCallbacks(pendingTask);
        }
        final long gen = ++generation;
        pendingTask = () -> {
            if (gen != generation) {
                return;
            }
            runFilterNow(value);
        };
        handler.postDelayed(pendingTask, SEARCH_DEBOUNCE_MS);
    }

    private void runFilterNow(String query) {
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) {
            state.setValue(new UiState("", Collections.emptyList()));
            return;
        }
        List<SearchItem> matches = new ArrayList<>();
        // Iterate newest-first so most recent matches appear at top.
        for (int i = sourceMessages.size() - 1; i >= 0; i--) {
            Message msg = sourceMessages.get(i);
            if (msg.getType() != MessageType.TEXT || msg.getText() == null) {
                continue;
            }
            if (SearchNormalizer.matches(msg.getText(), trimmed)) {
                matches.add(new SearchItem(msg, senderLookup.nameFor(msg.getSenderId())));
            }
        }
        state.setValue(new UiState(trimmed, Collections.unmodifiableList(matches)));
    }

    @Override
    protected void onCleared() {
        if (pendingTask != null) {
            handler.removeCallbacks(pendingTask);
        }
        super.onCleared();
    }
}
