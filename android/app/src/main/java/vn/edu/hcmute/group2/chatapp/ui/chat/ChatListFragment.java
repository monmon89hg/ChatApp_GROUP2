package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.os.Bundle;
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

        setupMenu();
        layoutManager = new LinearLayoutManager(requireContext());
        adapter = new ConversationListAdapter(row ->
                ChatFragment.open(this, row.conversation.getId()));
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

        boolean hasItems = !state.items.isEmpty();
        boolean hasQuery = !state.query.trim().isEmpty();

        if (state.errorMessage != 0 && hasItems) {
            binding.errorBanner.setText(state.errorMessage);
            binding.errorBanner.setVisibility(View.VISIBLE);
        } else {
            binding.errorBanner.setVisibility(View.GONE);
        }

        adapter.submitList(state.items, () -> restoreAnchorIfNeeded(state));

        if (state.loading) {
            binding.statePanel.setVisibility(View.GONE);
            return;
        }

        if (!hasItems) {
            binding.statePanel.setVisibility(View.VISIBLE);
            if (state.errorMessage != 0 && !state.hasAnyLoaded) {
                binding.stateMessage.setText(state.errorMessage);
                AccountUi.action(binding.stateAction, R.drawable.ic_retry, R.string.common_retry);
                binding.stateAction.setOnClickListener(v -> model.retry());
            } else if (hasQuery) {
                binding.stateMessage.setText(R.string.chat_search_empty);
                AccountUi.action(binding.stateAction, R.drawable.ic_close, R.string.chat_clear_search);
                binding.stateAction.setOnClickListener(v -> binding.searchInput.setText(""));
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
        for (int i = 0; i < state.items.size(); i++) {
            if (anchorId.equals(state.items.get(i).conversation.getId())) {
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
        binding = null;
        super.onDestroyView();
    }
}
