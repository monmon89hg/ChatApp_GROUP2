package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.content.Context;
import android.view.LayoutInflater;
import android.widget.FrameLayout;
import android.widget.TextView;
import vn.edu.hcmute.group2.chatapp.ui.media.InlineMedia;
import vn.edu.hcmute.group2.chatapp.databinding.InlineMediaBinding;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.ItemDateHeaderBinding;
import vn.edu.hcmute.group2.chatapp.databinding.ItemMessageReceivedBinding;
import vn.edu.hcmute.group2.chatapp.databinding.ItemMessageSentBinding;
import vn.edu.hcmute.group2.chatapp.domain.MessageMerger;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.domain.model.SendState;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;

public final class MessageAdapter extends ListAdapter<MessageAdapter.Row, RecyclerView.ViewHolder> {
    private static final int TYPE_DATE = 0;
    private static final int TYPE_SENT = 1;
    private static final int TYPE_RECEIVED = 2;

    public interface Listener {
        void onRetry(String messageId);
        void onCancel(String messageId);
        InlineMedia inlineMedia();
        default void onActions(MessageMerger.DisplayMessage msg) {}
        default void onQuote(String id) {}
        default void onOpenMedia(MessageMerger.DisplayMessage message) {}
    }

    enum SenderDisplay {
        NONE, GROUP_NAME, AVATAR, AVATAR_SPACE;

        private static final long GROUP_GAP_MS = TimeUnit.MINUTES.toMillis(5);

        static SenderDisplay forMessage(boolean sent, boolean isGroup,
                MessageMerger.DisplayMessage current, @Nullable MessageMerger.DisplayMessage next) {
            if (sent) return NONE;
            if (isGroup) return GROUP_NAME;
            if (next == null || !current.getSenderId().equals(next.getSenderId())) return AVATAR;

            long time = current.getTimestampMs();
            long nextTime = next.getTimestampMs();
            if (time <= 0 || nextTime < time || nextTime - time >= GROUP_GAP_MS
                    || ChatTimeFormat.dayKey(time) != ChatTimeFormat.dayKey(nextTime)) {
                return AVATAR;
            }
            return AVATAR_SPACE;
        }
    }

    public static final class Row {
        final int viewType;
        final String stableId;
        @Nullable final String dateLabel;
        @Nullable final MessageMerger.DisplayMessage message;
        @Nullable final UserProfile sender;
        final SenderDisplay senderDisplay;
        final boolean highlighted;
        String quote;
        String seen;
        boolean joinsPrevious;
        boolean joinsNext;
        boolean latestSent;

        static Row dateHeader(long dayKey, String label) {
            return new Row(TYPE_DATE, "date_" + dayKey, label, null, null, SenderDisplay.NONE, false);
        }

        static Row message(
                boolean sent,
                MessageMerger.DisplayMessage msg,
                @Nullable UserProfile sender,
                SenderDisplay senderDisplay,
                boolean highlighted) {
            return new Row(
                    sent ? TYPE_SENT : TYPE_RECEIVED,
                    msg.getId(),
                    null,
                    msg,
                    sender,
                    senderDisplay,
                    highlighted);
        }

        private Row(
                int viewType,
                String stableId,
                @Nullable String dateLabel,
                @Nullable MessageMerger.DisplayMessage message,
                @Nullable UserProfile sender,
                SenderDisplay senderDisplay,
                boolean highlighted) {
            this.viewType = viewType;
            this.stableId = stableId;
            this.dateLabel = dateLabel;
            this.message = message;
            this.sender = sender;
            this.senderDisplay = senderDisplay;
            this.highlighted = highlighted;
        }
    }

    private final Listener listener;

    public MessageAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    public static List<Row> buildRows(
            Context context,
            String currentUid,
            boolean isGroup,
            List<MessageMerger.DisplayMessage> messages,
            Map<String, UserProfile> senderProfiles,
            @Nullable String highlightedMessageId) {
        List<Row> rows = new ArrayList<>();
        long previousDay = Long.MIN_VALUE;
        Row lastOutgoing = null;
        for (int i = 0; i < messages.size(); i++) {
            MessageMerger.DisplayMessage msg = messages.get(i);
            long ts = msg.getTimestampMs();
            if (ts > 0L) {
                long day = ChatTimeFormat.dayKey(ts);
                if (day != previousDay) {
                    rows.add(Row.dateHeader(day, ChatTimeFormat.formatSearchTimestamp(context, ts)));
                    previousDay = day;
                }
            }
            boolean sent = currentUid != null && currentUid.equals(msg.getSenderId());
            MessageMerger.DisplayMessage next = i + 1 < messages.size() ? messages.get(i + 1) : null;
            SenderDisplay display = SenderDisplay.forMessage(sent, isGroup, msg, next);
            if (display == SenderDisplay.AVATAR_SPACE && !grouped(msg, next)) display = SenderDisplay.AVATAR;
            UserProfile sender = display == SenderDisplay.GROUP_NAME || display == SenderDisplay.AVATAR
                    ? senderProfiles.get(msg.getSenderId()) : null;
            boolean highlighted = highlightedMessageId != null
                    && highlightedMessageId.equals(msg.getId());
            Row row = Row.message(sent, msg, sender, display, highlighted);
            row.joinsPrevious = i > 0 && grouped(messages.get(i - 1), msg);
            row.joinsNext = grouped(msg, next);
            if (sent && !msg.isPending()) lastOutgoing = row;
            rows.add(row);
        }
        if (lastOutgoing != null) lastOutgoing.latestSent = true;
        return rows;
    }

    static boolean grouped(MessageMerger.DisplayMessage first, @Nullable MessageMerger.DisplayMessage second) {
        if (second == null || first.isPending() || second.isPending()
                || first.extras.recalled || second.extras.recalled || second.extras.replyTo != null) return false;
        return SenderDisplay.forMessage(false, false, first, second) == SenderDisplay.AVATAR_SPACE;
    }

    public int findPositionByMessageId(String messageId) {
        List<Row> current = getCurrentList();
        for (int i = 0; i < current.size(); i++) {
            Row row = current.get(i);
            if (row.message != null && messageId.equals(row.message.getId())) {
                return i;
            }
        }
        return -1;
    }

    @Nullable
    public String messageIdAt(int position) {
        List<Row> current = getCurrentList();
        if (position < 0 || position >= current.size()) {
            return null;
        }
        Row row = current.get(position);
        return row.message == null ? null : row.message.getId();
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).viewType;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_DATE) {
            return new DateHolder(ItemDateHeaderBinding.inflate(inflater, parent, false));
        }
        if (viewType == TYPE_SENT) {
            return new SentHolder(ItemMessageSentBinding.inflate(inflater, parent, false));
        }
        return new ReceivedHolder(ItemMessageReceivedBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = getItem(position);
        if (row.message != null) {
            View bubble = holder.itemView.findViewById(R.id.bubble);
            TextView quote = bubble.findViewById(R.id.reply_quote);
            TextView reactions = bubble.findViewById(R.id.reaction_summary);
            MessageMerger.DisplayMessage msg = row.message;
            quote.setText(row.quote);
            quote.setVisibility(row.quote == null ? View.GONE : View.VISIBLE);
            quote.setOnClickListener(v -> listener.onQuote(msg.extras.replyTo));
            reactions.setText(msg.extras.summary());
            reactions.setVisibility(msg.extras.reactions.isEmpty() ? View.GONE : View.VISIBLE);
            reactions.setOnClickListener(v -> listener.onActions(msg));
            bubble.setOnLongClickListener(msg.isPending() || msg.extras.recalled ? null : v -> {
                listener.onActions(msg);
                return true;
            });
            bubble.setLongClickable(!msg.isPending() && !msg.extras.recalled);
        }
        if (holder instanceof DateHolder) {
            ((DateHolder) holder).binding.dateLabel.setText(row.dateLabel);
        } else if (holder instanceof SentHolder && row.message != null) {
            ((SentHolder) holder).bind(row.message, row.highlighted, listener);
            styleMessage(holder.itemView, row, true);
        } else if (holder instanceof ReceivedHolder && row.message != null) {
            ((ReceivedHolder) holder).bind(row.message, row.sender, row.senderDisplay, row.highlighted, listener);
            if (row.joinsPrevious) ((ReceivedHolder) holder).binding.senderName.setVisibility(View.GONE);
            styleMessage(holder.itemView, row, false);
        }
    }

    private static void styleMessage(View root, Row row, boolean sent) {
        Context context = root.getContext();
        MessageMerger.DisplayMessage msg = row.message;
        float dp = root.getResources().getDisplayMetrics().density;
        View bubble = root.findViewById(R.id.bubble);
        TextView body = root.findViewById(R.id.message_text);
        TextView meta = root.findViewById(R.id.message_meta);
        boolean visual = msg.getType() == MessageType.IMAGE;
        int fill = sent ? R.color.chat_bubble_sent : R.color.chat_bubble_received;
        int ink = sent ? R.color.chat_on_sent : R.color.chat_text_primary;
        body.setTextColor(ContextCompat.getColor(context, ink));
        body.setTypeface(null, msg.extras.recalled ? android.graphics.Typeface.ITALIC : android.graphics.Typeface.NORMAL);
        androidx.core.widget.TextViewCompat.setCompoundDrawableTintList(body,
                android.content.res.ColorStateList.valueOf(ContextCompat.getColor(context, ink)));
        root.setPadding(0, Math.round((row.joinsPrevious ? 2 : 10) * dp), 0, Math.round(dp));
        boolean right = sent != (root.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
        float round = 21 * dp;
        float top = row.joinsPrevious ? 6 * dp : round;
        float bottom = row.joinsNext ? 6 * dp : round;
        float tl = right ? round : top, tr = right ? top : round;
        float bl = right ? round : bottom, br = right ? bottom : round;
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
        shape.setColor(visual ? android.graphics.Color.TRANSPARENT : ContextCompat.getColor(context, fill));
        if (row.highlighted) shape.setStroke(Math.round(2 * dp), ContextCompat.getColor(context,
                sent && !visual ? R.color.chat_voice_track : R.color.chat_primary));
        bubble.setBackground(shape);
        if (visual) {
            com.google.android.material.imageview.ShapeableImageView image = bubble.findViewById(R.id.poster);
            image.setShapeAppearanceModel(image.getShapeAppearanceModel().toBuilder()
                    .setTopLeftCornerSize(tl).setTopRightCornerSize(tr)
                    .setBottomLeftCornerSize(bl).setBottomRightCornerSize(br).build());
        }
        boolean receipt = row.latestSent || row.seen != null;
        boolean keep = msg.isPending() || receipt;
        meta.setVisibility(keep ? View.VISIBLE : View.GONE);
        meta.setCompoundDrawablesRelativeWithIntrinsicBounds(receipt ? R.drawable.ic_sent_check : 0, 0, 0, 0);
        if (receipt) {
            String time = ChatTimeFormat.formatMessageTime(context, msg.getTimestampMs());
            meta.setText(row.seen == null ? context.getString(R.string.chat_meta_sent, time)
                    : context.getString(R.string.chat_meta_seen, row.seen, time));
        }
        if (msg.getType() == MessageType.TEXT && !keep) {
            bubble.setOnClickListener(v -> meta.setVisibility(meta.getVisibility() == View.VISIBLE
                    ? View.GONE : View.VISIBLE));
        }
    }

    @Override
    public void onViewRecycled(@NonNull RecyclerView.ViewHolder holder) {
        if (holder instanceof SentHolder) clear(((SentHolder) holder).binding.mediaContainer);
        if (holder instanceof ReceivedHolder) clear(((ReceivedHolder) holder).binding.mediaContainer);
        super.onViewRecycled(holder);
    }

    private static void clear(FrameLayout slot) {
        if (slot.getTag() instanceof InlineMedia.Cell) {
            ((InlineMedia.Cell) slot.getTag()).clear();
        }
    }

    private static void bindBody(FrameLayout slot, TextView body, MessageMerger.DisplayMessage msg,
                                 Listener listener, boolean outgoing) {
        boolean inline = msg.getType() == MessageType.IMAGE || msg.getType() == MessageType.VIDEO
                || msg.getType() == MessageType.AUDIO;
        slot.setVisibility(inline ? View.VISIBLE : View.GONE);
        body.setVisibility(inline ? View.GONE : View.VISIBLE);
        if (inline) {
            if (slot.getTag() == null) {
                InlineMediaBinding binding = InlineMediaBinding.inflate(
                        LayoutInflater.from(slot.getContext()), slot, true);
                // Leave room for the incoming avatar and margins on narrow screens.
                android.content.res.Resources res = slot.getResources();
                int available = Math.round((res.getConfiguration().screenWidthDp - 110)
                        * res.getDisplayMetrics().density);
                ViewGroup.LayoutParams params = binding.getRoot().getLayoutParams();
                if (available > 0) params.width = Math.min(params.width, available);
                slot.setTag(listener.inlineMedia().new Cell(binding));
            }
            InlineMedia.Cell cell = (InlineMedia.Cell) slot.getTag();
            cell.bind(msg, outgoing);
            View visual = slot.findViewById(R.id.visual);
            visual.setOnLongClickListener(msg.isPending() ? null : v -> {
                listener.onActions(msg);
                return true;
            });
            visual.setLongClickable(!msg.isPending());
        } else {
            clear(slot);
            body.setText(renderBody(body.getContext(), msg));
            body.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    msg.getType() == MessageType.FILE ? R.drawable.ic_doc : 0, 0, 0, 0);
            body.setCompoundDrawablePadding((int) (8 * body.getResources().getDisplayMetrics().density));
        }
    }

    private static String renderBody(Context context, MessageMerger.DisplayMessage msg) {
        if (msg.extras.recalled) return context.getString(R.string.social_removed);
        if (msg.getType() == MessageType.TEXT && msg.getText() != null) {
            return msg.getText();
        }
        String label = ChatTimeFormat.mediaLabel(context, msg.getType());
        if (msg.getAttachment() != null && !msg.getAttachment().getFileName().isEmpty()) {
            return msg.getAttachment().getFileName();
        }
        return label;
    }

    static final class DateHolder extends RecyclerView.ViewHolder {
        final ItemDateHeaderBinding binding;

        DateHolder(ItemDateHeaderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    static final class SentHolder extends RecyclerView.ViewHolder {
        final ItemMessageSentBinding binding;

        SentHolder(ItemMessageSentBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(MessageMerger.DisplayMessage msg, boolean highlighted, Listener listener) {
            Context context = binding.getRoot().getContext();
            bindBody(binding.mediaContainer, binding.messageText, msg, listener, true);

            binding.bubble.setOnClickListener(msg.getType() == MessageType.FILE && msg.getAttachment() != null
                    && msg.getSendState() == SendState.SENT ? v -> listener.onOpenMedia(msg) : null);
            binding.retryAction.setVisibility(View.VISIBLE);
            SendState state = msg.getSendState();
            if (state == SendState.SENT) {
                binding.messageMeta.setText(ChatTimeFormat.formatMessageTime(context, msg.getTimestampMs()));
                binding.messageMeta.setTextColor(ContextCompat.getColor(context, R.color.chat_text_tertiary));
                binding.retryRow.setVisibility(View.GONE);
            } else if (state == SendState.SENDING) {
                binding.messageMeta.setText(R.string.chat_state_sending);
                binding.messageMeta.setTextColor(ContextCompat.getColor(context, R.color.chat_text_tertiary));
                binding.retryRow.setVisibility(View.VISIBLE);
                binding.retryAction.setVisibility(View.GONE);
            } else if (state == SendState.QUEUED) {
                binding.messageMeta.setText(msg.getLastErrorCode() == ErrorCode.NETWORK
                        ? R.string.tv4_wait_network : R.string.chat_state_queued);
                binding.messageMeta.setTextColor(ContextCompat.getColor(context, R.color.chat_text_secondary));
                binding.retryRow.setVisibility(View.VISIBLE);
            } else {
                ErrorCode reason = msg.getLastErrorCode();
                int label = R.string.chat_send_failed;
                if (reason != null && reason != ErrorCode.UNKNOWN) {
                    label = AccountUi.errorText(new AppException(reason));
                    if (reason == ErrorCode.MEDIA_MISSING) label = R.string.tv4_missing;
                    if (reason == ErrorCode.MEDIA_UNAVAILABLE) label = R.string.media_unavailable;
                    if (reason == ErrorCode.VALIDATION && msg.getType() != MessageType.TEXT)
                        label = R.string.tv4_invalid;
                    if (reason == ErrorCode.MEDIA_MISSING || reason == ErrorCode.MEDIA_UNAVAILABLE)
                        binding.retryAction.setVisibility(View.GONE);
                }
                binding.messageMeta.setText(label);
                binding.messageMeta.setTextColor(ContextCompat.getColor(context, R.color.chat_error));
                binding.retryRow.setVisibility(View.VISIBLE);
            }
            binding.retryAction.setOnClickListener(v -> listener.onRetry(msg.getId()));
            binding.cancelAction.setOnClickListener(v -> listener.onCancel(msg.getId()));
        }
    }

    static final class ReceivedHolder extends RecyclerView.ViewHolder {
        final ItemMessageReceivedBinding binding;

        ReceivedHolder(ItemMessageReceivedBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(
                MessageMerger.DisplayMessage msg,
                @Nullable UserProfile sender,
                SenderDisplay display,
                boolean highlighted,
                Listener listener) {
            Context context = binding.getRoot().getContext();
            boolean group = display == SenderDisplay.GROUP_NAME;
            binding.senderName.setVisibility(group ? View.VISIBLE : View.GONE);
            if (group) {
                binding.senderName.setText(sender == null
                        ? context.getString(R.string.profile_default_name) : sender.getDisplayName());
            }
            if (display == SenderDisplay.AVATAR) {
                binding.senderAvatar.setVisibility(View.VISIBLE);
                if (sender == null) {
                    binding.senderAvatar.bind(null, "?");
                } else {
                    binding.senderAvatar.bind(sender);
                }
            } else {
                binding.senderAvatar.setVisibility(group ? View.GONE : View.INVISIBLE);
                binding.senderAvatar.bind(null, "");
            }
            bindBody(binding.mediaContainer, binding.messageText, msg, listener, false);
            binding.messageMeta.setText(ChatTimeFormat.formatMessageTime(context, msg.getTimestampMs()));
            binding.bubble.setOnClickListener(msg.getType() == MessageType.FILE && msg.getAttachment() != null
                    ? v -> listener.onOpenMedia(msg) : null);
        }
    }

    private static final DiffUtil.ItemCallback<Row> DIFF = new DiffUtil.ItemCallback<Row>() {
        @Override
        public boolean areItemsTheSame(@NonNull Row oldItem, @NonNull Row newItem) {
            return oldItem.viewType == newItem.viewType && oldItem.stableId.equals(newItem.stableId);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Row oldItem, @NonNull Row newItem) {
            if (oldItem.viewType == TYPE_DATE) {
                return Objects.equals(oldItem.dateLabel, newItem.dateLabel);
            }
            if (oldItem.message == null || newItem.message == null) {
                return false;
            }
            return oldItem.highlighted == newItem.highlighted
                    && oldItem.joinsPrevious == newItem.joinsPrevious
                    && oldItem.joinsNext == newItem.joinsNext
                    && oldItem.latestSent == newItem.latestSent
                    && Objects.equals(oldItem.quote, newItem.quote)
                    && Objects.equals(oldItem.seen, newItem.seen)
                    && Objects.equals(oldItem.message.extras.replyTo, newItem.message.extras.replyTo)
                    && oldItem.message.extras.recalled == newItem.message.extras.recalled
                    && oldItem.message.extras.reactions.equals(newItem.message.extras.reactions)
                    && Objects.equals(oldItem.senderDisplay, newItem.senderDisplay)
                    && Objects.equals(oldItem.sender, newItem.sender)
                    && Objects.equals(oldItem.message.getText(), newItem.message.getText())
                    && Objects.equals(oldItem.message.getLocalFilePath(), newItem.message.getLocalFilePath())
                    && Objects.equals(oldItem.message.getType(), newItem.message.getType())
                    && vn.edu.hcmute.group2.chatapp.domain.MediaInput.attachmentsEqual(
                            oldItem.message.getAttachment(), newItem.message.getAttachment())
                    && Objects.equals(oldItem.message.getLastErrorCode(), newItem.message.getLastErrorCode())
                    && Objects.equals(oldItem.message.getSendState(), newItem.message.getSendState())
                    && oldItem.message.getTimestampMs() == newItem.message.getTimestampMs()
                    && oldItem.message.getSequence() == newItem.message.getSequence();
        }
    };
}
