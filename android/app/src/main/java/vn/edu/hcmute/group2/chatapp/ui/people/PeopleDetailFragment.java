package vn.edu.hcmute.group2.chatapp.ui.people;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.snackbar.Snackbar;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.MainActivity;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentPeopleDetailBinding;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class PeopleDetailFragment extends Fragment {
    private FragmentPeopleDetailBinding binding;
    private PeopleViewModel model;
    private String uid;

    public PeopleDetailFragment() { super(R.layout.fragment_people_detail); }

    static void open(Fragment origin, String peerUid) {
        Bundle args = new Bundle();
        args.putString("peerUid", peerUid);
        NavHostFragment.findNavController(origin).navigate(R.id.people_detail, args);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentPeopleDetailBinding.bind(view);
        uid = requireArguments().getString("peerUid");
        model = new ViewModelProvider(this).get(PeopleViewModel.class);
        binding.retry.setOnClickListener(v -> model.loadDetail(uid));
        binding.add.setOnClickListener(v -> model.add());
        binding.message.setOnClickListener(v -> openChat());
        model.detailState.observe(getViewLifecycleOwner(), this::render);
        if (model.detailState.getValue() == null) {
            model.loadDetail(uid);
        }
    }

    private void render(PeopleViewModel.Result state) {
        int visibility = state.profile == null ? View.GONE : View.VISIBLE;
        ChatApplication app = (ChatApplication) requireActivity().getApplication();
        binding.progress.setVisibility(state.busy ? View.VISIBLE : View.GONE);
        binding.retry.setVisibility(state.error && state.profile == null ? View.VISIBLE : View.GONE);
        binding.avatar.setVisibility(visibility);
        binding.name.setVisibility(visibility);
        binding.add.setVisibility(visibility);
        binding.message.setVisibility(state.profile != null && app.directChat() != null ? View.VISIBLE : View.GONE);
        binding.add.setEnabled(!state.added && !state.busy);
        binding.add.setText(state.added ? R.string.people_added : R.string.people_add_contact);
        if (state.profile != null) {
            binding.name.setText(state.profile.getDisplayName());
            binding.avatar.setText(AccountUi.initials(state.profile.getDisplayName()));
        }
        AccountUi.notice(binding.status, state.added && !state.error ? 0 : state.message, state.error);
    }

    private void openChat() {
        MainActivity activity = (MainActivity) requireActivity();
        ChatApplication app = (ChatApplication) activity.getApplication();
        ChatApplication.DirectChatNavigation chat = app.directChat();
        if (chat == null || !binding.message.isEnabled()) {
            return;
        }
        FragmentPeopleDetailBinding requestedBy = binding;
        requestedBy.message.setEnabled(false);
        chat.openDirect(uid).addOnCompleteListener(task -> {
            if (binding != requestedBy || !model.sameSession()) {
                return;
            }
            binding.message.setEnabled(true);
            if (task.isSuccessful()) {
                chat.showConversation(activity, task.getResult());
            } else {
                Snackbar.make(binding.getRoot(), AccountUi.errorText(task.getException()), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
