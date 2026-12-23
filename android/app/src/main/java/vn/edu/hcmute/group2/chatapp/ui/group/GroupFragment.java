package vn.edu.hcmute.group2.chatapp.ui.group;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import java.util.ArrayList;
import java.util.List;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentGroupBinding;
import vn.edu.hcmute.group2.chatapp.databinding.ItemGroupContactBinding;
import vn.edu.hcmute.group2.chatapp.domain.GroupInput;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;
import vn.edu.hcmute.group2.chatapp.ui.chat.ChatFragment;

/** Create and manage share a small form, but use separate navigation destinations. */
public final class GroupFragment extends Fragment {
    private FragmentGroupBinding binding;
    private GroupViewModel model;
    private GroupContactAdapter contactAdapter;
    private final List<String> renderedChipUids = new ArrayList<>();
    private final List<String> renderedChipNames = new ArrayList<>();
    private boolean managing;
    private boolean navigationHandled;
    private boolean syncingTitle;

    public GroupFragment() { super(R.layout.fragment_group); }
    public static void open(Fragment origin, String id) {
        Bundle args = new Bundle(); args.putString("conversationId", id);
        NavHostFragment.findNavController(origin).navigate(R.id.group_detail, args);
    }
    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentGroupBinding.bind(view);
        model = new ViewModelProvider(this).get(GroupViewModel.class);
        String id = getArguments() == null ? null : getArguments().getString("conversationId");
        managing = id != null;
        navigationHandled = false;
        model.init(id);
        binding.titleLayout.setHint(getString(managing ? R.string.group_name : R.string.group_name_optional));
        binding.titleInput.setText(model.title());
        AccountUi.watch(binding.titleInput, text -> {
            if (!syncingTitle) model.titleChanged(text);
            binding.titleLayout.setError(text.trim().isEmpty() || GroupInput.validTitle(text)
                    ? null : getString(R.string.group_title_error));
            updateButtons();
        });
        binding.searchInput.setText(model.query());
        AccountUi.watch(binding.searchInput, text -> model.setQuery(text));
        contactAdapter = new GroupContactAdapter((contact, checked) -> {
            model.select(contact.getUid(), checked);
            if (checked && model.selected.contains(contact.getUid()) && !model.query().isEmpty()) {
                binding.searchInput.setText("");
                binding.contactsList.scrollToPosition(0);
            }
        });
        binding.contactsList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.contactsList.setAdapter(contactAdapter);
        binding.save.setText(R.string.common_save);
        binding.save.setOnClickListener(v -> model.rename());
        binding.createButton.setOnClickListener(v -> model.create());
        binding.retry.setOnClickListener(v -> model.retry());
        binding.openCreated.setOnClickListener(v -> {
            if (model.creation != null && !model.creation.isComplete())
                confirm(R.string.group_open_partial_confirm, model::openCreated);
            else model.openCreated();
        });
        binding.addMember.setOnClickListener(v -> chooseMember());
        binding.leave.setOnClickListener(v -> {
            if (model.soleOwner()) confirm(R.string.tv4_close_confirm, model::closeGroup);
            else confirm(R.string.group_leave_confirm, model::leave);
        });
        model.changes.observe(getViewLifecycleOwner(), ignored -> render());
    }
    private void render() {
        if (binding == null) return;
        if (!navigationHandled && model.createdId != null) {
            navigationHandled = true;
            String id = model.createdId; model.createdId = null;
            Bundle args = new Bundle(); args.putString(ChatFragment.ARG_CONVERSATION_ID, id);
            // Keep an incomplete creation screen on the back stack so pending additions can resume.
            NavOptions options = model.creation != null && model.creation.isComplete()
                    ? new NavOptions.Builder().setPopUpTo(R.id.group_create, true).build() : null;
            NavHostFragment.findNavController(this).navigate(R.id.chat_detail, args, options);
            return;
        }
        if (!navigationHandled && (model.left || model.accessLost)) {
            navigationHandled = true;
            Snackbar.make(binding.getRoot(), model.left ? R.string.group_left
                    : R.string.chat_access_lost, Snackbar.LENGTH_LONG).show();
            androidx.navigation.NavController nav = NavHostFragment.findNavController(this);
            if (!nav.popBackStack(R.id.chat_list, false)) nav.popBackStack();
            return;
        }
        binding.progress.setVisibility(model.busy || model.loading ? View.VISIBLE : View.GONE);
        AccountUi.notice(binding.status, model.error != 0 ? model.error : model.notice, model.error != 0);
        boolean creationPending = !managing && model.creation != null && !model.creation.isComplete();
        binding.retry.setText(creationPending ? R.string.group_retry_pending : R.string.common_retry);
        if (model.canRetryAdds())
            binding.retry.setText(getString(R.string.tv4_retry_members, model.remainingAdds));
        binding.retry.setVisibility((model.error != 0 || creationPending || model.canRetryAdds()) && !model.busy
                ? View.VISIBLE : View.GONE);
        binding.openCreated.setVisibility(!managing && model.creation != null
                && model.creation.isCreated() ? View.VISIBLE : View.GONE);
        binding.openCreated.setEnabled(!model.busy && !model.accessLost);
        renderCreationStatus();
        boolean createPickerMode = !managing && model.creation == null;
        binding.save.setVisibility(managing ? View.VISIBLE : View.GONE);
        binding.searchLayout.setVisibility(createPickerMode ? View.VISIBLE : View.GONE);
        binding.createBar.setVisibility(createPickerMode ? View.VISIBLE : View.GONE);
        binding.contactsList.setVisibility(createPickerMode ? View.VISIBLE : View.GONE);
        binding.manageScroll.setVisibility(createPickerMode ? View.GONE : View.VISIBLE);
        binding.members.removeAllViews();
        binding.leave.setText(model.soleOwner() ? R.string.tv4_close : R.string.group_leave);
        binding.ownerHint.setVisibility(managing && model.owner() && !model.soleOwner() ? View.VISIBLE : View.GONE);
        binding.addMember.setVisibility(managing && model.owner() ? View.VISIBLE : View.GONE);
        binding.leave.setVisibility(managing ? View.VISIBLE : View.GONE);
        if (managing) {
            binding.contactsEmpty.setVisibility(View.GONE);
            binding.selectedChipsScroll.setVisibility(View.GONE);
            renderMembers();
        } else {
            renderContacts();
        }
        if (managing && binding.titleInput.getText() != null
                && !binding.titleInput.getText().toString().equals(model.title())) {
            syncingTitle = true;
            try { binding.titleInput.setText(model.title()); }
            finally { syncingTitle = false; }
        }
        updateButtons();
    }
    private void updateButtons() {
        if (binding == null) return;
        boolean ready = !model.busy && !model.accessLost && model.actor() != null;
        boolean editable = managing ? model.owner() : model.creation == null;
        binding.titleInput.setEnabled(ready && editable);
        binding.searchInput.setEnabled(ready && !managing && model.creation == null);
        binding.save.setEnabled(ready && managing && model.owner()
                && GroupInput.validTitle(model.title()) && model.titleEdited());
        binding.createButton.setEnabled(model.canCreate());
        binding.addMember.setText(model.group != null && model.group.getMemberIds().size() >= GroupInput.MAX_MEMBERS
                ? R.string.tv4_full : R.string.group_add_member);
        binding.addMember.setEnabled(ready && !model.loading && model.owner() && model.group != null
                && model.group.getMemberIds().size() < GroupInput.MAX_MEMBERS);
        binding.leave.setEnabled(ready && model.group != null && (!model.owner() || model.soleOwner()));
    }
    private void renderCreationStatus() {
        if (managing || model.creation == null) {
            binding.creationStatus.setVisibility(View.GONE); return;
        }
        binding.creationStatus.setVisibility(View.VISIBLE);
        int message = model.creation.isComplete() ? R.string.group_creation_complete
                : model.creation.isCreated() ? R.string.group_creation_partial
                : R.string.group_creation_unconfirmed;
        String summary = getString(message, model.creation.getId(),
                model.creation.getConfirmedCount(), model.creation.getMembers().size());
        if (model.busy) summary += "\n" + getString(model.creation.isCreated()
                ? R.string.group_creation_adding : R.string.group_creation_creating);
        binding.creationStatus.setText(summary);
    }
    private void renderContacts() {
        if (model.creation != null) {
            binding.contactsEmpty.setVisibility(View.GONE);
            binding.selectedChipsScroll.setVisibility(View.GONE);
            binding.memberCount.setText(getString(R.string.group_selection_count,
                    model.creation.getMembers().size(), GroupInput.MAX_MEMBERS));
            for (String uid : model.creation.getMembers()) {
                boolean confirmed = model.creation.isCreated() && !model.creation.getPending().contains(uid);
                binding.members.addView(label(getString(confirmed ? R.string.group_creation_member_added
                        : R.string.group_creation_member_pending, model.name(uid))));
            }
            return;
        }
        binding.createMemberCount.setText(getString(R.string.group_selection_count,
                model.selected.size() + 1, GroupInput.MAX_MEMBERS));
        renderSelectedChips();
        List<UserProfile> visible = model.filteredContacts();
        boolean pickerEnabled = !model.busy && !model.accessLost && model.actor() != null;
        contactAdapter.submit(visible, model.selected, pickerEnabled);
        if (visible.isEmpty() && !model.loading) {
            binding.contactsEmpty.setText(model.contacts.isEmpty()
                    ? R.string.group_contacts_empty : R.string.group_search_no_results);
            binding.contactsEmpty.setVisibility(View.VISIBLE);
        } else {
            binding.contactsEmpty.setVisibility(View.GONE);
        }
    }
    private void renderSelectedChips() {
        List<String> current = new ArrayList<>(model.selected);
        binding.selectedChipsScroll.setVisibility(current.isEmpty() ? View.GONE : View.VISIBLE);
        List<String> names = new ArrayList<>();
        for (String uid : current) names.add(model.name(uid));
        if (current.equals(renderedChipUids) && names.equals(renderedChipNames)) return;
        renderedChipNames.clear();
        renderedChipNames.addAll(names);
        renderedChipUids.clear();
        renderedChipUids.addAll(current);
        binding.selectedChips.removeAllViews();
        for (String uid : current) {
            Chip chip = new Chip(requireContext());
            chip.setText(model.name(uid));
            chip.setCloseIconVisible(true);
            chip.setOnCloseIconClickListener(v -> model.select(uid, false));
            chip.setOnClickListener(v -> model.select(uid, false));
            binding.selectedChips.addView(chip);
        }
        binding.selectedChipsScroll.post(() -> {
            if (binding != null) binding.selectedChipsScroll.smoothScrollTo(
                    binding.selectedChips.getWidth(), 0);
        });
    }
    private void renderMembers() {
        if (model.group == null) {
            binding.memberCount.setText(R.string.group_loading); return;
        }
        binding.memberCount.setText(getString(R.string.group_member_count, model.group.getMemberIds().size()));
        for (String uid : model.group.getMemberIds()) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            boolean isOwner = uid.equals(model.group.getOwnerId());
            ItemGroupContactBinding member = ItemGroupContactBinding.inflate(
                            getLayoutInflater(), row, false);
            UserProfile profile = model.profiles.get(uid);
            if (profile == null) profile = new UserProfile(uid, model.name(uid), null, 0, 0);
            member.avatar.bind(profile);
            member.name.setText(isOwner ? getString(R.string.group_owner_name, model.name(uid)) : model.name(uid));
            member.name.setMaxLines(2);
            member.check.setVisibility(View.GONE);
            member.getRoot().setClickable(false);
            member.getRoot().setFocusable(false);
            row.addView(member.getRoot(), new LinearLayout.LayoutParams(0, -2, 1f));
            if (model.owner() && !isOwner) {
                MaterialButton transfer = button(R.string.group_transfer);
                transfer.setOnClickListener(v -> confirm(R.string.group_transfer_confirm, () -> model.transfer(uid)));
                row.addView(transfer);
                MaterialButton remove = button(R.string.group_remove);
                remove.setOnClickListener(v -> confirm(R.string.group_remove_confirm, () -> model.remove(uid)));
                row.addView(remove);
            }
            binding.members.addView(row);
        }
    }
    private void chooseMember() {
        if (model.group == null || model.busy) return;
        List<UserProfile> available = new ArrayList<>();
        for (UserProfile p : model.contacts)
            if (!model.group.getMemberIds().contains(p.getUid())) available.add(p);
        if (available.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.group_no_candidates, Snackbar.LENGTH_LONG).show(); return;
        }
        int capacity = GroupInput.MAX_MEMBERS - model.group.getMemberIds().size();
        MemberPicker.show(this, available, capacity, model.pendingAdds(), model::addMembers);
    }
    private void confirm(int message, Runnable action) {
        new MaterialAlertDialogBuilder(requireContext()).setMessage(message)
                .setPositiveButton(R.string.group_confirm, (dialog, which) -> action.run())
                .setNegativeButton(R.string.group_cancel, null).show();
    }
    private int touchTarget() { return getResources().getDimensionPixelSize(R.dimen.touch_target_min); }
    private TextView label(String text) {
        TextView label = new TextView(requireContext()); label.setText(text);
        label.setTextAppearance(R.style.TextAppearance_ChatApp_Support);
        label.setMinHeight(touchTarget()); label.setGravity(android.view.Gravity.CENTER_VERTICAL);
        return label;
    }
    private MaterialButton button(int title) {
        MaterialButton button = new MaterialButton(requireContext(), null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setLayoutParams(new LinearLayout.LayoutParams(touchTarget(), touchTarget()));
        button.setMinWidth(0);
        button.setPadding(0, 0, 0, 0);
        button.setStrokeWidth(0);
        button.setIconPadding(0);
        button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        button.setIconResource(title == R.string.group_transfer ? R.drawable.ic_crown : R.drawable.ic_person_remove);
        button.setContentDescription(getString(title));
        button.setTooltipText(getString(title));
        button.setEnabled(!model.busy);
        return button;
    }
    @Override public void onDestroyView() {
        renderedChipNames.clear();
        renderedChipUids.clear();
        contactAdapter = null;
        binding = null;
        super.onDestroyView();
    }
}
