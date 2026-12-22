package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.snackbar.Snackbar;
import java.util.List;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.ui.media.InlineMedia;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentChatBinding;
import vn.edu.hcmute.group2.chatapp.domain.ChatInput;
import vn.edu.hcmute.group2.chatapp.domain.MessageMerger;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;
import vn.edu.hcmute.group2.chatapp.ui.call.CallViewModel;
import vn.edu.hcmute.group2.chatapp.domain.call.CallType;

public final class ChatFragment extends Fragment {
    public static final String ARG_CONVERSATION_ID = "conversationId";
    private static final long HIGHLIGHT_DURATION_MS = 2000L;

    private final vn.edu.hcmute.group2.chatapp.ui.media.ChatMediaController media =
            new vn.edu.hcmute.group2.chatapp.ui.media.ChatMediaController(this);
    private FragmentChatBinding binding;
    private ChatSocial social;
    private RoomHistory history;
    private ChatPreferences preferences;
    private androidx.appcompat.app.AlertDialog wallpaper;
    private ChatToolbar chatToolbar;
    private ChatViewModel model;
    private MessageAdapter adapter;
    private LinearLayoutManager layoutManager;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private String conversationId;
    private ChatViewModel.UiState latestState;
    private String highlightedMessageId;
    private Runnable clearHighlightTask;
    private boolean initialScrollDone;
    private String lastNewestMessageId;
    private boolean accessLostHandled;

    public ChatFragment() {
        super(R.layout.fragment_chat);
    }

    public static void open(Fragment origin, String conversationId) {
        Bundle args = new Bundle();
        args.putString(ARG_CONVERSATION_ID, conversationId);
        NavHostFragment.findNavController(origin).navigate(R.id.chat_detail, args);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentChatBinding.bind(view);
        chatToolbar = new ChatToolbar(requireActivity().findViewById(R.id.toolbar));
        conversationId = requireArguments().getString(ARG_CONVERSATION_ID);
        NavController nav = NavHostFragment.findNavController(this);
        model = new ViewModelProvider(nav.getBackStackEntry(R.id.chat_detail)).get(ChatViewModel.class);
        model.init(conversationId);
        initialScrollDone = false;
        accessLostHandled = false;

        preferences = new ChatPreferences(requireContext());
        preferences.apply(binding.messageList, conversationId);
        setupMenu();
        media.attach(binding, conversationId);
        layoutManager = new LinearLayoutManager(requireContext());
        layoutManager.setStackFromEnd(true);
        adapter = new MessageAdapter(new MessageAdapter.Listener() {
            @Override
            public void onRetry(String messageId) {
                model.retryMessage(messageId);
            }

            @Override
            public void onCancel(String messageId) {
                model.cancelMessage(messageId);
            }

            @Override public void onActions(MessageMerger.DisplayMessage msg) {
                if (social != null) social.actions(msg);
            }

            @Override public void onQuote(String id) {
                if (id == null) return;
                if (adapter.findPositionByMessageId(id) < 0 && social != null) social.original(id);
                else jumpToMessage(id);
            }

            @Override public InlineMedia inlineMedia() { return media.inline(); }

            @Override public void onOpenMedia(MessageMerger.DisplayMessage message) {
                media.open(message);
            }
        });
        binding.messageList.setLayoutManager(layoutManager);
        binding.messageList.setAdapter(adapter);
        RecyclerView.ItemAnimator animator = binding.messageList.getItemAnimator();
        if (animator instanceof androidx.recyclerview.widget.SimpleItemAnimator) {
            ((androidx.recyclerview.widget.SimpleItemAnimator) animator).setSupportsChangeAnimations(false);
            animator.setAddDuration(160);
        }
        binding.messageList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy < 0 && layoutManager.findFirstVisibleItemPosition() <= 3) {
                    model.loadOlder();
                }
                markVisible();
                if (isNearBottom()) {
                    binding.newMessagesPill.setVisibility(View.GONE);
                }
            }

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    saveAnchor();
                }
            }
        });

        binding.newMessagesPill.setOnClickListener(v -> {
            binding.newMessagesPill.setVisibility(View.GONE);
            scrollToBottom();
        });

        binding.greet.setOnClickListener(v -> {
            if (binding.messageInput.length() == 0) {
                binding.messageInput.setText(R.string.chat_greeting);
                binding.messageInput.setSelection(binding.messageInput.length());
            }
            binding.messageInput.requestFocus();
        });
        binding.sendButton.setOnClickListener(v -> {
            String text = AccountUi.text(binding.messageInput);
            if (model.sendText(text)) {
                if (social != null) social.banner();
                scrollToBottom();
            }
        });

        model.draft().observe(getViewLifecycleOwner(), draft -> {
            if (draft != null && !draft.equals(AccountUi.text(binding.messageInput))) {
                binding.messageInput.setText(draft);
                binding.messageInput.setSelection(draft.length());
            }
        });

        model.state().observe(getViewLifecycleOwner(), this::render);
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        // Android restores the EditText before this callback. Only track subsequent edits.
        binding.sendButton.setEnabled(ChatInput.isValidMessageText(AccountUi.text(binding.messageInput)));
        media.draftChanged(binding.messageInput.length() > 0);
        AccountUi.watch(binding.messageInput, text -> {
            binding.sendButton.setEnabled(ChatInput.isValidMessageText(text));
            media.draftChanged(!text.isEmpty());
            model.onDraftChanged(text);
            if (social != null) social.edited(text);
        });
    }

    private void setupMenu() {
        MenuHost host = requireActivity();
        host.addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
                inflater.inflate(R.menu.chat_detail_menu, menu);
            }


            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                boolean isDirectChat = latestState != null
                        && !latestState.isGroup
                        && latestState.peerUid != null;
                boolean canCall = isDirectChat
                        && !latestState.accessLost
                        && latestState.currentUid != null
                        && !latestState.currentUid.equals(latestState.peerUid);
                menu.findItem(R.id.action_history).setVisible(canCall);
                menu.findItem(R.id.action_pin).setTitle(preferences.pinned(conversationId)
                        ? R.string.social_unpin : R.string.social_pin);
                MenuItem infoItem =
                        menu.findItem(R.id.action_conversation_info);
                MenuItem voiceItem =
                        menu.findItem(R.id.action_voice_call);
                MenuItem videoItem =
                        menu.findItem(R.id.action_video_call);
                if (infoItem != null) {
                    infoItem.setVisible(latestState != null && (latestState.isGroup
                            || latestState.peerUid != null));
                    infoItem.setTitle(latestState != null && latestState.isGroup
                            ? R.string.group_details : R.string.chat_menu_info);
                }
                if (voiceItem != null) {
                    voiceItem.setVisible(canCall);
                    voiceItem.setEnabled(canCall);
                }
                if (videoItem != null) {
                    videoItem.setVisible(canCall);
                    videoItem.setEnabled(canCall);
                }
            }


            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem item) {
                int id = item.getItemId();


// TV5 - Start one-to-one voice call
                if (id == R.id.action_voice_call
                        || id == R.id.action_video_call) {
                    startCall(id == R.id.action_video_call ? CallType.VIDEO : CallType.VOICE);
                    return true;
                }

                if (id == R.id.action_pin) {
                    preferences.toggle(conversationId);
                    requireActivity().invalidateMenu();
                    return true;
                }
                if (id == R.id.action_wall) {
                    wallpaper = preferences.choose(binding.messageList, conversationId);
                    return true;
                }
                if (id == R.id.action_media && history != null) {
                    history.media(media::open);
                    return true;
                }
                if (id == R.id.action_history && history != null) {
                    history.calls(ChatFragment.this::startCall);
                    return true;
                }
                if (id == R.id.action_search_messages) {
                    ChatSearchFragment.open(ChatFragment.this, conversationId);
                    return true;
                }
                if (id == R.id.action_conversation_info && latestState != null && latestState.isGroup) {
                    vn.edu.hcmute.group2.chatapp.ui.group.GroupFragment.open(ChatFragment.this, conversationId);
                    return true;
                }
                if (id == R.id.action_conversation_info
                        && latestState != null && !latestState.isGroup && latestState.peerUid != null) {
                    Bundle args = new Bundle();
                    args.putString("peerUid", latestState.peerUid);
                    NavHostFragment.findNavController(ChatFragment.this)
                            .navigate(R.id.people_detail, args);
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    private void startCall(CallType type) {
        if (latestState == null
                || latestState.isGroup
                || latestState.accessLost
                || latestState.peerUid == null
                || latestState.currentUid == null
                || latestState.currentUid.equals(latestState.peerUid)
                || conversationId == null) {
            return;
        }
        if (!vn.edu.hcmute.group2.chatapp.ui.call.AgoraTokenClient.isConfigured()) {
            Snackbar.make(binding.getRoot(), R.string.call_not_configured, Snackbar.LENGTH_LONG).show();
            return;
        }
        CallViewModel callModel =
                new ViewModelProvider(requireActivity())
                        .get(CallViewModel.class);
        callModel.clearError();
        callModel.startCall(
                conversationId,
                latestState.peerUid,
                type
        );
    }

    private void markVisible() {
        if (binding == null || social == null || !isResumed() || adapter == null) return;
        int first = layoutManager.findFirstVisibleItemPosition();
        int last = layoutManager.findLastVisibleItemPosition();
        for (int i = first; i >= 0 && i <= last && i < adapter.getItemCount(); i++) {
            String id = adapter.messageIdAt(i);
            if (id != null) { social.checkOlder(id); break; }
        }
        for (int i = last; i >= 0 && i >= first && i < adapter.getItemCount(); i--) {
            String id = adapter.messageIdAt(i);
            if (id != null) { social.visible(id); break; }
        }
    }

    private void render(ChatViewModel.UiState state) {
        latestState = state;
        chatToolbar.render(state);
        requireActivity().invalidateMenu();

        if (state.accessLost && !accessLostHandled) {
            accessLostHandled = true;
            Snackbar.make(binding.getRoot(), R.string.chat_access_lost, Snackbar.LENGTH_LONG).show();
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }

        if (social == null && state.currentUid != null && !state.currentUid.isEmpty()) {
            social = new ChatSocial(this, model, binding, conversationId, state.currentUid,
                    this::resubmitForHighlight);
            history = new RoomHistory(binding.getRoot(), conversationId, state.currentUid);
            if (isResumed()) social.resume();
        }
        if (social != null) social.update(state);
        binding.loading.setVisibility(state.loadingInitial ? View.VISIBLE : View.GONE);
        binding.olderProgress.setVisibility(state.loadingOlder ? View.VISIBLE : View.GONE);
        if (!state.loadingInitial && state.messages.isEmpty()) {
            binding.greetingName.setText(state.title);
            binding.greetingAvatar.bind(state.peerUid == null ? null : state.senderProfiles.get(state.peerUid),
                    AccountUi.initials(state.title));
        }
        binding.emptyState.setVisibility(
                !state.loadingInitial && state.messages.isEmpty() ? View.VISIBLE : View.GONE);

        if (state.errorMessage != 0) {
            binding.errorBanner.setText(state.errorMessage);
            binding.errorBanner.setVisibility(View.VISIBLE);
        } else {
            binding.errorBanner.setVisibility(View.GONE);
        }

        boolean wasAtBottom = isNearBottom();
        String newNewestId = state.messages.isEmpty()
                ? null
                : state.messages.get(state.messages.size() - 1).getId();
        boolean hasNewIncoming = lastNewestMessageId != null
                && newNewestId != null
                && !lastNewestMessageId.equals(newNewestId);
        lastNewestMessageId = newNewestId;

        List<MessageAdapter.Row> rows = MessageAdapter.buildRows(
                requireContext(),
                state.currentUid,
                state.isGroup,
                state.messages,
                state.senderProfiles,
                highlightedMessageId);

        if (social != null) social.decorate(rows);
        adapter.submitList(rows, () -> {
            if (binding == null) {
                return;
            }
            binding.messageList.post(this::markVisible);
            String jumpTarget = model.consumeJumpToMessage();
            if (jumpTarget != null) {
                jumpToMessage(jumpTarget);
                initialScrollDone = true;
                return;
            }
            if (!initialScrollDone && !rows.isEmpty()) {
                initialScrollDone = true;
                String anchorId = model.anchorMessageId();
                if (anchorId != null) {
                    int pos = adapter.findPositionByMessageId(anchorId);
                    if (pos >= 0) {
                        layoutManager.scrollToPositionWithOffset(pos, 0);
                        return;
                    }
                }
                scrollToBottom();
                return;
            }
            if (hasNewIncoming) {
                MessageMerger.DisplayMessage newest = state.messages.get(state.messages.size() - 1);
                boolean fromSelf = state.currentUid.equals(newest.getSenderId());
                if (wasAtBottom || fromSelf) {
                    scrollToBottom();
                } else {
                    binding.newMessagesPill.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void jumpToMessage(String messageId) {
        int pos = adapter.findPositionByMessageId(messageId);
        if (pos < 0) {
            Snackbar.make(binding.getRoot(), R.string.chat_message_not_loaded, Snackbar.LENGTH_LONG).show();
            return;
        }
        layoutManager.scrollToPositionWithOffset(pos, binding.messageList.getHeight() / 3);
        highlightedMessageId = messageId;
        if (clearHighlightTask != null) {
            handler.removeCallbacks(clearHighlightTask);
        }
        resubmitForHighlight();
        clearHighlightTask = () -> {
            highlightedMessageId = null;
            resubmitForHighlight();
        };
        handler.postDelayed(clearHighlightTask, HIGHLIGHT_DURATION_MS);
    }

    private void resubmitForHighlight() {
        if (binding == null || latestState == null) {
            return;
        }
        List<MessageAdapter.Row> rows = MessageAdapter.buildRows(
                requireContext(),
                latestState.currentUid,
                latestState.isGroup,
                latestState.messages,
                latestState.senderProfiles,
                highlightedMessageId);
        if (social != null) social.decorate(rows);
        adapter.submitList(rows);
    }

    private boolean isNearBottom() {
        if (layoutManager == null || adapter == null || adapter.getItemCount() == 0) {
            return true;
        }
        int lastVisible = layoutManager.findLastVisibleItemPosition();
        return lastVisible >= adapter.getItemCount() - 2;
    }

    private void scrollToBottom() {
        if (adapter != null && adapter.getItemCount() > 0 && binding != null) {
            binding.messageList.scrollToPosition(adapter.getItemCount() - 1);
        }
    }

    private void saveAnchor() {
        if (layoutManager == null || adapter == null || adapter.getItemCount() == 0) {
            return;
        }
        int first = layoutManager.findFirstVisibleItemPosition();
        for (int i = Math.max(0, first); i < adapter.getItemCount(); i++) {
            String id = adapter.messageIdAt(i);
            if (id != null) {
                model.setAnchorMessageId(id);
                return;
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (social != null) social.resume();
        binding.messageList.post(this::markVisible);
    }

    @Override
    public void onPause() {
        if (social != null) social.pause();
        if (history != null) history.dismiss();
        if (wallpaper != null) wallpaper.dismiss();
        saveAnchor();
        model.flushDraftNow();
        super.onPause();
    }

    @Override public void onStop() {
        media.stop();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        if (social != null) social.pause();
        social = null;
        history = null;
        wallpaper = null;
        chatToolbar.clear();
        chatToolbar = null;
        binding.messageList.setAdapter(null);
        media.detach();
        adapter = null;
        layoutManager = null;
        if (clearHighlightTask != null) {
            handler.removeCallbacks(clearHighlightTask);
            clearHighlightTask = null;
        }
        binding = null;
        super.onDestroyView();
    }
}
