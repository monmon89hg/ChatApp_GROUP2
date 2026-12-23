package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentChatSearchBinding;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class ChatSearchFragment extends Fragment {
    public static final String ARG_CONVERSATION_ID = "conversationId";

    private FragmentChatSearchBinding binding;
    private ChatSearchViewModel searchModel;
    private ChatViewModel chatModel;
    private ChatSearchResultAdapter adapter;
    private LinearLayoutManager layoutManager;
    private boolean anchorRestored;

    public ChatSearchFragment() {
        super(R.layout.fragment_chat_search);
    }

    public static void open(Fragment origin, String conversationId) {
        Bundle args = new Bundle();
        args.putString(ARG_CONVERSATION_ID, conversationId);
        NavHostFragment.findNavController(origin).navigate(R.id.chat_search, args);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentChatSearchBinding.bind(view);
        NavController nav = NavHostFragment.findNavController(this);
        chatModel = new ViewModelProvider(nav.getBackStackEntry(R.id.chat_detail)).get(ChatViewModel.class);
        searchModel = new ViewModelProvider(this).get(ChatSearchViewModel.class);
        anchorRestored = false;

        layoutManager = new LinearLayoutManager(requireContext());
        adapter = new ChatSearchResultAdapter(item -> {
            chatModel.requestJumpToMessage(item.message.getId());
            nav.popBackStack();
        });
        binding.resultList.setLayoutManager(layoutManager);
        binding.resultList.setAdapter(adapter);
        binding.resultList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    saveAnchor();
                }
            }
        });

        binding.clearAction.setOnClickListener(v -> binding.searchInput.setText(""));

        String restored = searchModel.savedQuery();
        if (!restored.isEmpty() && !restored.equals(AccountUi.text(binding.searchInput))) {
            binding.searchInput.setText(restored);
            binding.searchInput.setSelection(restored.length());
        }
        AccountUi.watch(binding.searchInput, text -> searchModel.onQueryChanged(text));

        chatModel.state().observe(getViewLifecycleOwner(), chatState ->
                searchModel.bindSource(
                        chatModel.loadedServerMessages(),
                        senderId -> chatModel.senderNameFor(senderId)));

        searchModel.state().observe(getViewLifecycleOwner(), this::render);
    }

    private void render(ChatSearchViewModel.UiState state) {
        boolean hasQuery = !state.query.isEmpty();
        boolean hasResults = !state.results.isEmpty();

        adapter.setQuery(state.query);
        adapter.submitList(state.results, () -> restoreAnchorIfNeeded(state));

        if (hasQuery) {
            binding.resultCount.setText(getString(R.string.chat_search_results_count, state.results.size()));
            binding.resultCount.setVisibility(View.VISIBLE);
        } else {
            binding.resultCount.setVisibility(View.GONE);
        }

        if (!hasQuery) {
            binding.statePanel.setVisibility(View.VISIBLE);
            binding.stateMessage.setText(R.string.chat_search_prompt);
            binding.clearAction.setVisibility(View.GONE);
        } else if (!hasResults) {
            binding.statePanel.setVisibility(View.VISIBLE);
            binding.stateMessage.setText(R.string.chat_search_empty);
            binding.clearAction.setVisibility(View.VISIBLE);
        } else {
            binding.statePanel.setVisibility(View.GONE);
        }
    }

    private void restoreAnchorIfNeeded(ChatSearchViewModel.UiState state) {
        if (anchorRestored || binding == null || state.results.isEmpty()) {
            return;
        }
        String anchorId = searchModel.anchorMessageId();
        anchorRestored = true;
        if (anchorId == null) {
            return;
        }
        for (int i = 0; i < state.results.size(); i++) {
            if (anchorId.equals(state.results.get(i).message.getId())) {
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
            searchModel.setAnchorMessageId(adapter.getCurrentList().get(first).message.getId());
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
