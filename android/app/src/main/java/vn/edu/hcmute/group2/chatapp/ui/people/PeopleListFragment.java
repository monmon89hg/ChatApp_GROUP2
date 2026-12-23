package vn.edu.hcmute.group2.chatapp.ui.people;

import android.os.Bundle;
import android.widget.TextView;
import vn.edu.hcmute.group2.chatapp.databinding.ItemFriendRequestBinding;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.journeyapps.barcodescanner.BarcodeEncoder;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.domain.ContactCode;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import java.util.ArrayList;
import java.util.List;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentPeopleListBinding;
import vn.edu.hcmute.group2.chatapp.domain.SearchNormalizer;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class PeopleListFragment extends Fragment {
    private FragmentPeopleListBinding binding;
    private PeopleViewModel model;
    private ContactsAdapter adapter;
    private AlertDialog qrDialog;
    private boolean expanded;
    private final java.util.Set<String> busyRequests = new java.util.HashSet<>();
    private final ActivityResultLauncher<ScanOptions> scanner = registerForActivityResult(
            new ScanContract(), result -> {
                if (result.getContents() == null || binding == null || !model.sameSession()) return;
                String peer = ContactCode.parse(result.getContents(), ownId());
                if (peer == null) {
                    Toast.makeText(requireContext(), R.string.social_bad_qr, Toast.LENGTH_SHORT).show();
                    return;
                }
                // Only open the profile. Adding a contact still needs explicit user interaction.
                PeopleDetailFragment.open(this, peer);
            });

    private String ownId() {
        ChatApplication app = (ChatApplication) requireActivity().getApplication();
        return app.auth() == null || app.auth().getCurrentUser() == null ? null
                : app.auth().getCurrentUser().getUid();
    }

    private void showCode() {
        String uid = ownId();
        if (uid == null || !model.sameSession()) return;
        ImageView image = new ImageView(requireContext());
        image.setAdjustViewBounds(true);
        image.setMaxHeight(Math.round(getResources().getDisplayMetrics().density * 250));
        image.setContentDescription(getString(R.string.social_qr));
        try {
            image.setImageBitmap(new BarcodeEncoder().encodeBitmap(ContactCode.encode(uid),
                    BarcodeFormat.QR_CODE, 540, 540));
        } catch (WriterException | IllegalArgumentException e) {
            Toast.makeText(requireContext(), R.string.social_bad_qr, Toast.LENGTH_SHORT).show();
            return;
        }
        qrDialog = new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.social_qr)
                .setMessage(R.string.social_qr_info).setView(image)
                .setPositiveButton(R.string.social_scan, (d, i) -> scanner.launch(new ScanOptions()
                        .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        .setPrompt(getString(R.string.social_scan)).setBeepEnabled(false)
                        .setOrientationLocked(false)))
                .setNegativeButton(R.string.social_dismiss, null).show();
    }

    public PeopleListFragment() { super(R.layout.fragment_people_list); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentPeopleListBinding.bind(view);
        binding.contactQr.setOnClickListener(v -> showCode());
        model = new ViewModelProvider(this).get(PeopleViewModel.class);
        expanded = savedInstanceState != null && savedInstanceState.getBoolean("expanded");
        binding.notifications.setOnClickListener(v -> {
            expanded = !expanded;
            showRequests(model.pending.getValue());
        });
        model.pending.observe(getViewLifecycleOwner(), this::showRequests);
        adapter = new ContactsAdapter(uid -> {
            AccountUi.hideKeyboard(binding.filter);
            PeopleDetailFragment.open(this, uid);
        });
        binding.contacts.setAdapter(adapter);
        binding.findPeople.setOnClickListener(v -> {
            AccountUi.hideKeyboard(binding.filter);
            NavHostFragment.findNavController(this).navigate(R.id.people_search);
        });
        binding.retry.setOnClickListener(v -> model.list());
        AccountUi.watch(binding.filter, ignored -> render());
        model.contacts.observe(getViewLifecycleOwner(), ignored -> render());
        model.listState.observe(getViewLifecycleOwner(), ignored -> render());
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("expanded", expanded);
    }

    @Override public void onStart() {
        super.onStart();
        model.observeRequests();
    }

    @Override public void onStop() {
        model.stopRequests();
        super.onStop();
    }

    private void showRequests(List<String> ids) {
        binding.notifications.setText(ids == null || ids.isEmpty()
                ? getString(R.string.friend_notifications)
                : getString(R.string.friend_count, getString(R.string.friend_notifications), ids.size()));
        binding.requests.removeAllViews();
        binding.requests.setVisibility(expanded ? View.VISIBLE : View.GONE);
        if (!expanded) return;
        if (ids == null && !model.pending.isInitialized()) {
            binding.requests.addView(new android.widget.ProgressBar(requireContext()));
            return;
        }
        if (ids == null || ids.isEmpty()) {
            TextView info = new TextView(requireContext());
            info.setMinHeight(getResources().getDimensionPixelSize(R.dimen.touch_target_min));
            info.setGravity(android.view.Gravity.CENTER);
            info.setText(ids == null ? R.string.friend_retry : R.string.friend_empty);
            if (ids == null) info.setOnClickListener(v -> {
                model.stopRequests();
                model.observeRequests();
            });
            binding.requests.addView(info);
            return;
        }
        ChatApplication app = (ChatApplication) requireActivity().getApplication();
        for (String peer : ids) {
            ItemFriendRequestBinding row = ItemFriendRequestBinding.inflate(
                    getLayoutInflater(), binding.requests, true);
            row.accept.setEnabled(false);
            row.decline.setEnabled(!busyRequests.contains(peer));
            row.name.setOnClickListener(v -> PeopleDetailFragment.open(this, peer));
            row.accept.setOnClickListener(v -> respond(row, peer, true));
            row.decline.setOnClickListener(v -> respond(row, peer, false));
            app.accounts().getProfile(peer).addOnCompleteListener(task -> {
                if (binding == null || !model.sameSession()
                        || row.getRoot().getParent() != binding.requests) return;
                if (!task.isSuccessful()) {
                    row.name.setText(R.string.friend_retry);
                    row.name.setOnClickListener(v -> showRequests(model.pending.getValue()));
                    return;
                }
                row.name.setText(task.getResult().getDisplayName());
                row.avatar.bind(task.getResult());
                row.accept.setEnabled(!busyRequests.contains(peer));
            });
        }
    }

    private void respond(ItemFriendRequestBinding row, String peer, boolean accept) {
        if (!model.sameSession() || !busyRequests.add(peer)) return;
        row.accept.setEnabled(false);
        row.decline.setEnabled(false);
        (accept ? model.requests.accept(peer) : model.requests.decline(peer))
                .addOnCompleteListener(task -> {
                    busyRequests.remove(peer);
                    if (!model.sameSession()) return;
                    if (task.isSuccessful() && accept) model.list();
                    if (binding == null) return;
                    if (!task.isSuccessful()) showRequests(model.pending.getValue());
                    if (accept || !task.isSuccessful()) Toast.makeText(requireContext(),
                            task.isSuccessful() ? R.string.friend_success : R.string.friend_failure,
                            Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onResume() {
        super.onResume();
        model.list();
    }

    private void render() {
        PeopleViewModel.Result state = model.listState.getValue();
        List<UserProfile> all = model.contacts.getValue();
        if (state == null || all == null) {
            return;
        }
        String query = SearchNormalizer.normalize(AccountUi.text(binding.filter));
        List<UserProfile> visible = new ArrayList<>();
        for (UserProfile profile : all) {
            if (SearchNormalizer.normalize(profile.getDisplayName()).contains(query)) {
                visible.add(profile);
            }
        }
        adapter.submitList(visible);
        int notice = state.message;
        if (!state.busy && !state.error && !all.isEmpty() && visible.isEmpty()) {
            notice = R.string.people_empty_filter;
        }
        AccountUi.notice(binding.status, notice, state.error);
        binding.progress.setVisibility(state.busy ? View.VISIBLE : View.GONE);
        binding.retry.setVisibility(state.error ? View.VISIBLE : View.GONE);
        binding.pageHint.setVisibility(all.isEmpty() || state.error ? View.GONE : View.VISIBLE);
        binding.pageHint.setText(all.size() >= 30 ? getString(R.string.people_page_hint)
                : getString(R.string.people_results, visible.size(), all.size()));
        binding.emptyIcon.setVisibility(!state.busy && !state.error && visible.isEmpty()
                ? View.VISIBLE : View.GONE);
        binding.contacts.setVisibility(visible.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        binding.contacts.setAdapter(null);
        if (qrDialog != null) qrDialog.dismiss();
        qrDialog = null;
        binding = null;
        adapter = null;
        super.onDestroyView();
    }
}
