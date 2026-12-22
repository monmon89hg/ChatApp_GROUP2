package vn.edu.hcmute.group2.chatapp.ui.group;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import vn.edu.hcmute.group2.chatapp.databinding.ItemGroupContactBinding;
import vn.edu.hcmute.group2.chatapp.domain.GroupInput;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;

/** Smooth RecyclerView adapter for Zalo-style group contact picking. */
final class GroupContactAdapter extends RecyclerView.Adapter<GroupContactAdapter.Holder> {
    interface OnToggle {
        void onToggle(UserProfile contact, boolean nextChecked);
    }

    private final OnToggle onToggle;
    private final List<UserProfile> items = new ArrayList<>();
    private final Set<String> selected = new HashSet<>();
    private boolean enabled = true;
    private int capacity = GroupInput.MAX_MEMBERS - 1;

    void setCapacity(int capacity) { this.capacity = capacity; }

    GroupContactAdapter(OnToggle onToggle) {
        this.onToggle = onToggle;
    }

    void submit(List<UserProfile> contacts, Set<String> selectedIds, boolean enabled) {
        boolean availabilityChanged = this.enabled != enabled
                || (selected.size() < capacity) != (selectedIds.size() < capacity);
        androidx.recyclerview.widget.DiffUtil.DiffResult diff = androidx.recyclerview.widget.DiffUtil.calculateDiff(
                new androidx.recyclerview.widget.DiffUtil.Callback() {
                    @Override public int getOldListSize() { return items.size(); }
                    @Override public int getNewListSize() { return contacts.size(); }
                    @Override public boolean areItemsTheSame(int oldIndex, int newIndex) {
                        return items.get(oldIndex).getUid().equals(contacts.get(newIndex).getUid());
                    }
                    @Override public boolean areContentsTheSame(int oldIndex, int newIndex) {
                        UserProfile user = items.get(oldIndex);
                        return !availabilityChanged && java.util.Objects.equals(user, contacts.get(newIndex))
                                && selected.contains(user.getUid()) == selectedIds.contains(user.getUid());
                    }
                }, false);
        items.clear();
        items.addAll(contacts);
        selected.clear();
        selected.addAll(selectedIds);
        this.enabled = enabled;
        diff.dispatchUpdatesTo(this);
    }

    @NonNull @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemGroupContactBinding binding = ItemGroupContactBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new Holder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        UserProfile contact = items.get(position);
        boolean isChecked = selected.contains(contact.getUid());
        boolean canToggle = enabled && (isChecked || selected.size() < capacity);
        holder.binding.avatar.bind(contact);
        holder.binding.name.setText(contact.getDisplayName());
        holder.binding.check.setChecked(isChecked);
        holder.binding.check.setEnabled(canToggle);
        holder.binding.getRoot().setEnabled(canToggle);
        holder.binding.getRoot().setAlpha(canToggle ? 1f : 0.55f);
        holder.binding.getRoot().setOnClickListener(v -> onToggle.onToggle(contact, !isChecked));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemGroupContactBinding binding;
        Holder(ItemGroupContactBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
