package vn.edu.hcmute.group2.chatapp.ui.people;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import java.util.Objects;
import java.util.function.Consumer;
import vn.edu.hcmute.group2.chatapp.databinding.ItemPeopleBinding;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;

final class ContactsAdapter extends ListAdapter<UserProfile, ContactsAdapter.Holder> {
    private final Consumer<String> openContact;

    ContactsAdapter(Consumer<String> openContact) {
        super(new DiffUtil.ItemCallback<UserProfile>() {
            @Override
            public boolean areItemsTheSame(@NonNull UserProfile old, @NonNull UserProfile next) {
                return old.getUid().equals(next.getUid());
            }

            @Override
            public boolean areContentsTheSame(@NonNull UserProfile old, @NonNull UserProfile next) {
                return old.getDisplayName().equals(next.getDisplayName())
                        && Objects.equals(old.getAvatar(), next.getAvatar());
            }
        });
        this.openContact = openContact;
        setStateRestorationPolicy(StateRestorationPolicy.PREVENT_WHEN_EMPTY);
    }

    @NonNull @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(ItemPeopleBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        UserProfile contact = getItem(position);
        holder.item.name.setText(contact.getDisplayName());
        holder.item.avatar.bind(contact);
        holder.item.getRoot().setOnClickListener(v -> openContact.accept(contact.getUid()));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemPeopleBinding item;

        Holder(ItemPeopleBinding item) {
            super(item.getRoot());
            this.item = item;
        }
    }
}
