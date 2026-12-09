package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import java.util.Objects;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.ItemChatSearchResultBinding;
import vn.edu.hcmute.group2.chatapp.domain.SearchNormalizer;

public final class ChatSearchResultAdapter
        extends ListAdapter<ChatSearchViewModel.SearchItem, ChatSearchResultAdapter.Holder> {
    public interface Listener {
        void onSelect(ChatSearchViewModel.SearchItem item);
    }

    private final Listener listener;
    private String query = "";

    public ChatSearchResultAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    public void setQuery(String query) {
        this.query = query == null ? "" : query;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemChatSearchResultBinding binding = ItemChatSearchResultBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new Holder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(getItem(position), query, listener);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        private final ItemChatSearchResultBinding binding;

        Holder(ItemChatSearchResultBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(ChatSearchViewModel.SearchItem item, String query, Listener listener) {
            Context context = binding.getRoot().getContext();
            binding.senderName.setText(item.senderName);
            binding.time.setText(ChatTimeFormat.formatSearchTimestamp(
                    context, item.message.getCreatedAtMs()));
            String text = item.message.getText() == null ? "" : item.message.getText();
            binding.snippet.setText(highlight(context, text, query));
            binding.getRoot().setOnClickListener(v -> listener.onSelect(item));
        }

        private static CharSequence highlight(Context context, String text, String query) {
            int[] range = SearchNormalizer.findMatchRange(text, query);
            if (range == null || range[0] < 0 || range[1] > text.length() || range[0] >= range[1]) {
                return text;
            }
            SpannableString span = new SpannableString(text);
            int bg = ContextCompat.getColor(context, R.color.chat_bubble_sent);
            span.setSpan(new BackgroundColorSpan(bg), range[0], range[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            span.setSpan(new StyleSpan(Typeface.BOLD), range[0], range[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return span;
        }
    }

    private static final DiffUtil.ItemCallback<ChatSearchViewModel.SearchItem> DIFF =
            new DiffUtil.ItemCallback<ChatSearchViewModel.SearchItem>() {
                @Override
                public boolean areItemsTheSame(
                        @NonNull ChatSearchViewModel.SearchItem oldItem,
                        @NonNull ChatSearchViewModel.SearchItem newItem) {
                    return oldItem.message.getId().equals(newItem.message.getId());
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull ChatSearchViewModel.SearchItem oldItem,
                        @NonNull ChatSearchViewModel.SearchItem newItem) {
                    return Objects.equals(oldItem.senderName, newItem.senderName)
                            && Objects.equals(oldItem.message.getText(), newItem.message.getText())
                            && oldItem.message.getCreatedAtMs() == newItem.message.getCreatedAtMs();
                }
            };
}
