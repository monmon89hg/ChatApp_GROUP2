package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.content.Context;
import vn.edu.hcmute.group2.chatapp.ui.media.MediaTile;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;
import android.view.LayoutInflater;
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
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.ItemDateHeaderBinding;
import vn.edu.hcmute.group2.chatapp.databinding.ItemMessageReceivedBinding;
import vn.edu.hcmute.group2.chatapp.databinding.ItemMessageSentBinding;
import vn.edu.hcmute.group2.chatapp.domain.MessageMerger;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.domain.model.SendState;

public final class MessageAdapter extends ListAdapter<MessageAdapter.Row, RecyclerView.ViewHolder> {
    private static final int TYPE_DATE = 0;
    private static final int TYPE_SENT = 1;
    private static final int TYPE_RECEIVED = 2;

    public interface Listener {
        void onRetry(String messageId);
        void onCancel(String messageId);
        default void onPreview(MessageMerger.DisplayMessage msg, MediaTile tile) {}
        default void onOpenMedia(MessageMerger.DisplayMessage message) {}
    }

    public static final class Row {
        final int viewType;
        final String stableId;
        @Nullable final String dateLabel;
        @Nullable final MessageMerger.DisplayMessage message;
        @Nullable final String senderName;
        final boolean showSenderName;
        final boolean highlighted;

        static Row dateHeader(long dayKey, String label) {
            return new Row(TYPE_DATE, "date_" + dayKey, label, null, null, false, false);
        }

        static Row message(
                boolean sent,
                MessageMerger.DisplayMessage msg,
                @Nullable String senderName,
                boolean showSenderName,
                boolean highlighted) {
            return new Row(
                    sent ? TYPE_SENT : TYPE_RECEIVED,
                    msg.getId(),
                    null,
                    msg,
                    senderName,
                    showSenderName,
                    highlighted);
        }

        private Row(
                int viewType,
                String stableId,
                @Nullable String dateLabel,
                @Nullable MessageMerger.DisplayMessage message,
                @Nullable String senderName,
                boolean showSenderName,
                boolean highlighted) {
            this.viewType = viewType;
            this.stableId = stableId;
            this.dateLabel = dateLabel;
            this.message = message;
            this.senderName = senderName;
            this.showSenderName = showSenderName;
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
            Map<String, String> senderNames,
            @Nullable String highlightedMessageId) {
        List<Row> rows = new ArrayList<>();
        long previousDay = Long.MIN_VALUE;
        for (MessageMerger.DisplayMessage msg : messages) {
            long ts = msg.getTimestampMs();
            if (ts > 0L) {
                long day = ChatTimeFormat.dayKey(ts);
                if (day != previousDay) {
                    rows.add(Row.dateHeader(day, ChatTimeFormat.formatDateHeader(context, ts)));
                    previousDay = day;
                }
            }
            boolean sent = currentUid != null && currentUid.equals(msg.getSenderId());
            String senderName = senderNames.get(msg.getSenderId());
            if (senderName == null) {
                senderName = context.getString(R.string.profile_default_name);
            }
            boolean highlighted = highlightedMessageId != null
                    && highlightedMessageId.equals(msg.getId());
            rows.add(Row.message(sent, msg, senderName, isGroup && !sent, highlighted));
        }
        return rows;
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
        if (holder instanceof DateHolder) {
            ((DateHolder) holder).binding.dateLabel.setText(row.dateLabel);
        } else if (holder instanceof SentHolder && row.message != null) {
            ((SentHolder) holder).bind(row.message, row.highlighted, listener);
        } else if (holder instanceof ReceivedHolder && row.message != null) {
            ((ReceivedHolder) holder).bind(row.message, row.senderName, row.showSenderName, row.highlighted, listener);
        }
    }

    private static void bindBody(android.widget.TextView body, MediaTile tile,
                                 MessageMerger.DisplayMessage msg, Listener listener) {
        String label = renderBody(body.getContext(), msg);
        boolean ready = msg.getType() != MessageType.TEXT && msg.getAttachment() != null
                && msg.getSendState() == SendState.SENT;
        body.setVisibility(ready ? View.GONE : View.VISIBLE);
        body.setText(ready ? null : label);
        tile.bind(ready ? msg : null, label);
        if (ready && msg.getType() != MessageType.FILE) listener.onPreview(msg, tile);
    }

    private static String renderBody(Context context, MessageMerger.DisplayMessage msg) {
        if (msg.getType() == MessageType.TEXT && msg.getText() != null) {
            return msg.getText();
        }
        String label = ChatTimeFormat.mediaLabel(context, msg.getType());
        if (msg.getAttachment() != null && !msg.getAttachment().getFileName().isEmpty()) {
            return "[" + label + "] " + msg.getAttachment().getFileName();
        }
        return "[" + label + "]";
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
            binding.bubble.setBackgroundResource(
                    highlighted ? R.drawable.bg_bubble_highlight : R.drawable.bg_bubble_sent);
            bindBody(binding.messageText, binding.mediaTile, msg, listener);

            binding.bubble.setOnClickListener(msg.getType() != MessageType.TEXT && msg.getAttachment() != null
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
                @Nullable String senderName,
                boolean showSenderName,
                boolean highlighted,
                Listener listener) {
            Context context = binding.getRoot().getContext();
            binding.senderName.setVisibility(showSenderName ? View.VISIBLE : View.GONE);
            if (showSenderName) {
                binding.senderName.setText(senderName);
            }
            binding.bubble.setBackgroundResource(
                    highlighted ? R.drawable.bg_bubble_highlight : R.drawable.bg_bubble_received);
            bindBody(binding.messageText, binding.mediaTile, msg, listener);
            binding.messageMeta.setText(ChatTimeFormat.formatMessageTime(context, msg.getTimestampMs()));
            binding.bubble.setOnClickListener(msg.getType() != MessageType.TEXT && msg.getAttachment() != null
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
                    && oldItem.showSenderName == newItem.showSenderName
                    && Objects.equals(oldItem.senderName, newItem.senderName)
                    && Objects.equals(oldItem.message.getText(), newItem.message.getText())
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
