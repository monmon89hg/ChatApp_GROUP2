package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.os.Bundle;
import android.os.Build;
import android.Manifest;
import android.content.pm.PackageManager;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.BuildConfig;
import vn.edu.hcmute.group2.chatapp.data.push.ChatPush;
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
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentChatListBinding;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class ChatListFragment extends Fragment {
    private FragmentChatListBinding binding;
    private ChatListViewModel model;
    private ConversationListAdapter adapter;
    private LinearLayoutManager layoutManager;
    private boolean anchorRestored;
    private String requestingUid;
    private androidx.appcompat.app.AlertDialog notificationDialog;
    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted && requestingUid != null) enableAlerts();
                else if (!granted) notice(R.string.social_notify_denied);
            });

    private void notice(int label) {
        if (binding != null) Toast.makeText(requireContext(), label, Toast.LENGTH_LONG).show();
    }

    private void enableAlerts() {
        ChatApplication app = (ChatApplication) requireActivity().getApplication();
        ChatPush.enable(app, requestingUid).addOnCompleteListener(result ->
                notice(result.isSuccessful() ? R.string.social_notify_enabled : R.string.social_problem));
    }

    private void notificationSettings() {
        if (BuildConfig.USE_LOCAL_EMULATORS) { notice(R.string.social_notify_local); return; }
        ChatApplication app = (ChatApplication) requireActivity().getApplication();
        if (app.auth() == null || app.auth().getCurrentUser() == null) return;
        requestingUid = app.auth().getCurrentUser().getUid();
        boolean enabled = ChatPush.enabled(app);
        notificationDialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.social_notifications)
                .setMessage(enabled ? R.string.social_notify_off : R.string.social_notify_on)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, i) -> {
                    if (enabled) {
                        ChatPush.disable(app);
                        notice(R.string.social_notify_disabled);
                    } else if (Build.VERSION.SDK_INT >= 33 && requireContext().checkSelfPermission(
                            Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS);
                    } else enableAlerts();
                }).show();
    }

    public ChatListFragment() {
        super(R.layout.fragment_chat_list);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentChatListBinding.bind(view);
        model = new ViewModelProvider(this).get(ChatListViewModel.class);
        model.ensureObserving();
        new ViewModelProvider(requireActivity()).get(
                vn.edu.hcmute.group2.chatapp.ui.call.CallViewModel.class)
                .incomingUnavailable().observe(getViewLifecycleOwner(), unavailable ->
                        binding.callNotice.setVisibility(Boolean.TRUE.equals(unavailable)
                                ? View.VISIBLE : View.GONE));
        anchorRestored = false;

        if (!model.strangers) setupMenu();
        binding.strangerFolder.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.stranger_list));
        layoutManager = new LinearLayoutManager(requireContext());
        adapter = new ConversationListAdapter(row ->
                ChatFragment.open(this, row.conversation.getId()));
        if (model.strangers) {
            adapter.onProfile = uid ->
                    vn.edu.hcmute.group2.chatapp.ui.people.PeopleDetailFragment.open(this, uid);
        }
        binding.conversationList.setLayoutManager(layoutManager);
        binding.conversationList.setAdapter(adapter);
        binding.conversationList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    saveAnchor();
                }
            }
        });

        String restoredQuery = model.savedQuery();
        if (!restoredQuery.isEmpty() && !restoredQuery.equals(AccountUi.text(binding.searchInput))) {
            binding.searchInput.setText(restoredQuery);
        }
        AccountUi.watch(binding.searchInput, text -> model.setQuery(text));

        model.state().observe(getViewLifecycleOwner(), this::render);
    }

    private void setupMenu() {
        MenuHost host = requireActivity();
        host.addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
                inflater.inflate(R.menu.chat_list_menu, menu);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem item) {
                if (item.getItemId() == R.id.action_notifications) {
                    notificationSettings();
                    return true;
                }
                if (item.getItemId() == R.id.action_create_group) {
                    NavHostFragment.findNavController(ChatListFragment.this)
                            .navigate(R.id.group_create);
                    return true;
                }
                if (item.getItemId() == R.id.action_new_chat) {
                    NavHostFragment.findNavController(ChatListFragment.this)
                            .navigate(R.id.people_search);
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    private void render(ChatListViewModel.UiState state) {
        binding.loading.setVisibility(state.loading ? View.VISIBLE : View.GONE);

        boolean folder = !model.strangers && state.strangerCount > 0;
        binding.strangerFolder.setVisibility(folder ? View.VISIBLE : View.GONE);
        if (folder) {
            binding.strangerTitle.setText(getString(R.string.friend_count,
                    getString(R.string.stranger_title), state.strangerCount));
            binding.strangerTime.setText(ChatTimeFormat.formatConversationTime(requireContext(), state.strangerTime));
        }
        boolean hasItems = folder || !state.items.isEmpty();
        boolean hasQuery = !state.query.trim().isEmpty();
        binding.scopeHint.setVisibility(hasQuery ? View.VISIBLE : View.GONE);

        if (state.errorMessage != 0 && hasItems) {
            binding.errorBanner.setOnClickListener(v -> model.retry());
            binding.errorBanner.setText(state.errorMessage);
            binding.errorBanner.setVisibility(View.VISIBLE);
        } else {
            binding.errorBanner.setVisibility(View.GONE);
        }

        ChatPreferences prefs = new ChatPreferences(requireContext());
        java.util.List<ChatListViewModel.ConversationRow> sorted = new java.util.ArrayList<>(state.items);
        sorted.sort(java.util.Comparator.comparing(row -> !prefs.pinned(row.conversation.getId())));
        adapter.submitList(sorted, () -> { if (binding != null) restoreAnchorIfNeeded(state); });

        if (state.loading) {
            binding.statePanel.setVisibility(View.GONE);
            return;
        }

        if (!hasItems) {
            binding.statePanel.setVisibility(View.VISIBLE);
            binding.stateAction.setVisibility(View.VISIBLE);
            if (state.errorMessage != 0 && !state.hasAnyLoaded) {
                binding.stateMessage.setText(state.errorMessage);
                AccountUi.action(binding.stateAction, R.drawable.ic_retry, R.string.common_retry);
                binding.stateAction.setOnClickListener(v -> model.retry());
            } else if (hasQuery) {
                binding.stateMessage.setText(R.string.chat_search_empty);
                AccountUi.action(binding.stateAction, R.drawable.ic_close, R.string.chat_clear_search);
                binding.stateAction.setOnClickListener(v -> binding.searchInput.setText(""));
            } else if (model.strangers) {
                binding.stateMessage.setText(R.string.stranger_empty);
                binding.stateAction.setVisibility(View.GONE);
            } else {
                binding.stateMessage.setText(R.string.chat_list_empty);
                AccountUi.action(binding.stateAction, R.drawable.ic_account_add, R.string.chat_list_empty_action);
                binding.stateAction.setOnClickListener(v ->
                        NavHostFragment.findNavController(this).navigate(R.id.people_search));
            }
        } else {
            binding.statePanel.setVisibility(View.GONE);
        }
    }

    private void restoreAnchorIfNeeded(ChatListViewModel.UiState state) {
        if (anchorRestored || binding == null || state.items.isEmpty()) {
            return;
        }
        String anchorId = model.anchorConversationId();
        anchorRestored = true;
        if (anchorId == null) {
            return;
        }
        for (int i = 0; i < adapter.getItemCount(); i++) {
            if (anchorId.equals(adapter.getCurrentList().get(i).conversation.getId())) {
                layoutManager.scrollToPositionWithOffset(i, 0);
                break;
            }
        }
    }

    private void saveAnchor() {
        if (layoutManager == null || adapter == null) {
            return;
        }
        int first = layoutManager.findFirstVisibleItemPosition();
        if (first >= 0 && first < adapter.getItemCount()) {
            model.setAnchorConversationId(adapter.getCurrentList().get(first).conversation.getId());
        }
    }

    @Override
    public void onPause() {
        saveAnchor();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        if (notificationDialog != null) notificationDialog.dismiss();
        notificationDialog = null;
        binding = null;
        super.onDestroyView();
    }
}
