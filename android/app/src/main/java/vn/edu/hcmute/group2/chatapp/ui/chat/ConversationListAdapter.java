package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import java.util.Objects;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.ItemConversationBinding;
import vn.edu.hcmute.group2.chatapp.domain.model.ConversationType;
import vn.edu.hcmute.group2.chatapp.domain.model.MessagePreview;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class ConversationListAdapter
        extends ListAdapter<ChatListViewModel.ConversationRow, ConversationListAdapter.Holder> {
    public interface Listener {
        void onOpen(ChatListViewModel.ConversationRow row);
    }

    private final Listener listener;
    java.util.function.Consumer<String> onProfile;

    public ConversationListAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemConversationBinding binding = ItemConversationBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new Holder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ChatListViewModel.ConversationRow row = getItem(position);
        holder.bind(row, listener);
        if (onProfile != null) {
            android.view.View button = holder.binding.profileAction;
            button.setVisibility(row.peer == null ? android.view.View.GONE : android.view.View.VISIBLE);
            button.setContentDescription(button.getContext().getString(R.string.stranger_profile, row.title));
            button.setOnClickListener(v -> onProfile.accept(row.peer.getUid()));
        }
    }

    static final class Holder extends RecyclerView.ViewHolder {
        private final ItemConversationBinding binding;

        Holder(ItemConversationBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(ChatListViewModel.ConversationRow row, Listener listener) {
            Context context = binding.getRoot().getContext();
            boolean pinned = new ChatPreferences(context).pinned(row.conversation.getId());
            binding.title.setText(pinned ? "📌 " + row.title : row.title);
            binding.avatar.bind(row.peer, row.conversation.getType() == ConversationType.GROUP
                    ? "G"
                    : AccountUi.initials(row.title));
            binding.time.setText(ChatTimeFormat.formatConversationTime(
                    context, row.conversation.getLastMessageAtMs()));
            binding.preview.setText(formatPreview(context, row));
            MessagePreview latest = row.conversation.getLastMessage();
            int icon = 0;
            if (latest != null) {
                switch (latest.getType()) {
                    case FILE: icon = R.drawable.ic_doc; break;
                    case IMAGE: icon = R.drawable.ic_gallery_chat; break;
                    case VIDEO: icon = R.drawable.ic_video_call; break;
                    case AUDIO: icon = R.drawable.ic_mic; break;
                    default: break;
                }
            }
            android.graphics.drawable.Drawable glyph = icon == 0 ? null :
                    androidx.appcompat.content.res.AppCompatResources.getDrawable(context, icon);
            if (glyph != null) {
                int size = Math.round(16 * context.getResources().getDisplayMetrics().density);
                glyph = glyph.mutate();
                glyph.setBounds(0, 0, size, size);
                glyph.setTint(context.getColor(R.color.chat_text_tertiary));
            }
            binding.preview.setCompoundDrawablesRelative(glyph, null, null, null);
            binding.getRoot().setOnClickListener(v -> listener.onOpen(row));
        }

        private static String formatPreview(Context context, ChatListViewModel.ConversationRow row) {
            MessagePreview preview = row.conversation.getLastMessage();
            if (preview == null) {
                return context.getString(R.string.chat_preview_empty);
            }
            String body;
            if (preview.getType() == MessageType.TEXT && preview.getText() == null) {
                return context.getString(R.string.social_removed);
            }
            if (preview.getType() == MessageType.TEXT && preview.getText() != null) {
                body = preview.getText();
            } else {
                body = ChatTimeFormat.mediaLabel(context, preview.getType());
            }
            if (row.lastFromSelf) {
                return context.getString(R.string.chat_preview_you, body);
            }
            if (row.senderName != null && !row.senderName.isEmpty()) {
                return context.getString(R.string.chat_preview_sender, row.senderName, body);
            }
            return body;
        }
    }

    private static final DiffUtil.ItemCallback<ChatListViewModel.ConversationRow> DIFF =
            new DiffUtil.ItemCallback<ChatListViewModel.ConversationRow>() {
                @Override
                public boolean areItemsTheSame(
                        @NonNull ChatListViewModel.ConversationRow oldItem,
                        @NonNull ChatListViewModel.ConversationRow newItem) {
                    return oldItem.conversation.getId().equals(newItem.conversation.getId());
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull ChatListViewModel.ConversationRow oldItem,
                        @NonNull ChatListViewModel.ConversationRow newItem) {
                    MessagePreview oldP = oldItem.conversation.getLastMessage();
                    MessagePreview newP = newItem.conversation.getLastMessage();
                    return Objects.equals(oldItem.title, newItem.title)
                            && Objects.equals(oldItem.peer == null ? null : oldItem.peer.getAvatar(),
                                              newItem.peer == null ? null : newItem.peer.getAvatar())
                            && Objects.equals(oldItem.senderName, newItem.senderName)
                            && oldItem.lastFromSelf == newItem.lastFromSelf
                            && oldItem.conversation.getLastMessageAtMs() == newItem.conversation.getLastMessageAtMs()
                            && Objects.equals(
                                    oldP == null ? null : oldP.getMessageId(),
                                    newP == null ? null : newP.getMessageId())
                            && Objects.equals(
                                    oldP == null ? null : oldP.getText(),
                                    newP == null ? null : newP.getText());
                }
            };
}
