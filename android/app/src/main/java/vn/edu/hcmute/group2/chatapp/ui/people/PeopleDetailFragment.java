package vn.edu.hcmute.group2.chatapp.ui.people;

import android.os.Bundle;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import android.widget.Toast;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.android.gms.tasks.Task;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.MainActivity;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentPeopleDetailBinding;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class PeopleDetailFragment extends Fragment {
    static final String CONTACT_CHANGED = "people.contactChanged";
    private AlertDialog confirmation;
    private FragmentPeopleDetailBinding binding;
    private PeopleViewModel model;
    private String uid;
    private ListenerRegistration received, sent, contact;
    private Boolean incoming, outgoing;
    private boolean working;
    private boolean requestError;

    public PeopleDetailFragment() { super(R.layout.fragment_people_detail); }

    public static void open(Fragment origin, String peerUid) {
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
        binding.add.setOnClickListener(v -> changeRequest());
        binding.unfriend.setOnClickListener(v -> confirmUnfriend());
        binding.message.setOnClickListener(v -> model.openChat());
        model.conversation.observe(getViewLifecycleOwner(), id -> {
            if (id == null || !model.sameSession()) return;
            MainActivity activity = (MainActivity) requireActivity();
            ChatApplication app = (ChatApplication) activity.getApplication();
            if (app.directChat() != null) {
                model.conversation.setValue(null);
                app.directChat().showConversation(activity, id);
            }
        });
        model.detailState.observe(getViewLifecycleOwner(), this::render);
        if (model.detailState.getValue() == null) {
            model.loadDetail(uid);
        }
    }

    @Override public void onStart() {
        super.onStart();
        if (!model.sameSession() || uid == null || uid.isEmpty() || uid.contains("/")) return;
        incoming = outgoing = null;
        requestError = false;
        observeInvites();
        ChatApplication app = (ChatApplication) requireActivity().getApplication();
        contact = app.firestore().collection("users").document(app.auth().getUid())
                .collection("contacts").document(uid).addSnapshotListener((snapshot, error) -> {
                    PeopleViewModel.Result current = model.detailState.getValue();
                    if (binding == null || !model.sameSession() || current == null || current.busy
                            || current.profile == null || snapshot == null || current.added == snapshot.exists()) return;
                    model.detailState.setValue(new PeopleViewModel.Result(current.profile,
                            snapshot.exists(), false, snapshot.exists() ? R.string.people_added : 0, false));
                });
    }

    private void observeInvites() {
        received = model.requests.watch(uid, true, value -> {
            incoming = value;
            requestError |= value == null;
            updateButton();
        });
        sent = model.requests.watch(uid, false, value -> {
            outgoing = value;
            requestError |= value == null;
            updateButton();
        });
        updateButton();
    }

    @Override public void onStop() {
        if (received != null) received.remove();
        if (sent != null) sent.remove();
        if (contact != null) contact.remove();
        super.onStop();
    }

    private void updateButton() {
        PeopleViewModel.Result state = model.detailState.getValue();
        if (binding == null || state == null || state.profile == null) return;
        binding.unfriend.setEnabled(!working && !state.busy);
        boolean accept = Boolean.TRUE.equals(incoming);
        boolean cancel = Boolean.TRUE.equals(outgoing);
        boolean added = state.added && !accept;
        int label = added ? R.string.people_added : requestError ? R.string.common_retry
                : accept ? R.string.friend_accept : cancel ? R.string.friend_cancel : R.string.friend_send;
        binding.add.setText(label);
        binding.add.setTooltipText(getString(label));
        binding.add.setContentDescription(getString(label));
        binding.add.setEnabled(!working && !added && !state.busy
                && (requestError || (incoming != null && outgoing != null)));
        binding.add.setIconResource(added ? R.drawable.ic_account_check
                : requestError ? R.drawable.ic_retry : cancel ? R.drawable.ic_close : R.drawable.ic_account_add);
        if (!state.busy && !state.error && added) AccountUi.notice(binding.status, 0, false);
        if (!state.busy && !state.error && !added) {
            AccountUi.notice(binding.status, requestError ? R.string.friend_failure
                    : accept ? R.string.friend_incoming : cancel ? R.string.friend_sent : state.message, requestError);
        }
    }

    private void confirmUnfriend() {
        PeopleViewModel.Result state = model.detailState.getValue();
        if (working || !model.sameSession() || state == null || state.profile == null
                || state.busy || !state.added || confirmation != null) return;
        confirmation = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.unfriend_title, state.profile.getDisplayName()))
                .setMessage(R.string.unfriend_body)
                .setNegativeButton(R.string.unfriend_keep, null)
                .setPositiveButton(R.string.unfriend, (dialog, which) -> model.unfriend(uid))
                .setOnDismissListener(dialog -> confirmation = null)
                .show();
        confirmation.getButton(AlertDialog.BUTTON_POSITIVE)
                .setTextColor(requireContext().getColor(R.color.chat_error));
    }

    private void changeRequest() {
        if (!model.sameSession() || working) return;
        if (requestError) {
            received.remove();
            sent.remove();
            incoming = outgoing = null;
            requestError = false;
            observeInvites();
            return;
        }
        if (incoming == null || outgoing == null) return;
        working = true;
        updateButton();
        Task<Void> change = incoming ? model.requests.accept(uid)
                : outgoing ? model.requests.cancel(uid) : model.requests.send(uid);
        change.addOnCompleteListener(task -> {
            working = false;
            if (binding == null || !model.sameSession()) return;
            if (!task.isSuccessful()) {
                Toast.makeText(requireContext(), R.string.friend_failure, Toast.LENGTH_LONG).show();
            }
            updateButton();
        });
    }

    private void render(PeopleViewModel.Result state) {
        int visibility = state.profile == null ? View.GONE : View.VISIBLE;
        ChatApplication app = (ChatApplication) requireActivity().getApplication();
        binding.progress.setVisibility(state.busy ? View.VISIBLE : View.GONE);
        binding.retry.setVisibility(state.error && state.profile == null ? View.VISIBLE : View.GONE);
        binding.detailCard.setVisibility(visibility);
        binding.name.setVisibility(visibility);
        binding.add.setVisibility(visibility);
        binding.message.setVisibility(state.profile != null && app.directChat() != null ? View.VISIBLE : View.GONE);
        binding.message.setEnabled(!state.busy);
        binding.unfriend.setVisibility(state.profile != null && state.added ? View.VISIBLE : View.GONE);
        if (!state.added && confirmation != null) confirmation.dismiss();
        if (state.profile != null && !state.busy && !state.error) {
            Bundle result = new Bundle();
            result.putString("peerUid", uid);
            result.putBoolean("added", state.added);
            getParentFragmentManager().setFragmentResult(CONTACT_CHANGED, result);
        }
        if (state.profile != null) {
            binding.name.setText(state.profile.getDisplayName());
            binding.avatar.bind(state.profile);
        }
        AccountUi.notice(binding.status, state.added && !state.error ? 0 : state.message, state.error);
        updateButton();
    }

    @Override
    public void onDestroyView() {
        if (confirmation != null) confirmation.dismiss();
        confirmation = null;
        binding = null;
        super.onDestroyView();
    }
}
