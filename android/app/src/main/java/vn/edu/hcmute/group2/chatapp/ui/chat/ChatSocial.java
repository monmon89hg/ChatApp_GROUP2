package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.format.DateUtils;
import android.view.View;
import androidx.appcompat.app.AlertDialog;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.data.mapper.ChatMapper;
import vn.edu.hcmute.group2.chatapp.data.repository.SocialRepository;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentChatBinding;
import vn.edu.hcmute.group2.chatapp.domain.LiveStatus;
import vn.edu.hcmute.group2.chatapp.domain.MessageMerger.DisplayMessage;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageExtras;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** View-scoped signals. No draft text or duplicated quoted text is stored in Firestore. */
final class ChatSocial {
    private final ChatFragment host;
    private final ChatApplication app;
    private final FragmentChatBinding ui;
    private final ChatViewModel model;
    private final String uid;
    private final Runnable refresh;
    final SocialRepository repo;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ListenerRegistration signals, presence, older;
    private long newest, rangeStart, rangeEnd;
    private String peer;
    private boolean active, online, typing;
    private long lastBeat, lastTyping, read;
    private final Map<String, Long> reads = new HashMap<>();
    private final Map<String, Long> writers = new HashMap<>();
    private final Map<String, DisplayMessage> timeline = new HashMap<>();
    private boolean group;
    private AlertDialog dialog;
    private final Runnable stopTyping = () -> writeTyping(false);
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!current()) return;
            status();
            handler.postDelayed(this, 2000);
        }
    };

    ChatSocial(ChatFragment host, ChatViewModel model, FragmentChatBinding ui,
               String conversation, String uid, Runnable refresh) {
        this.host = host;
        this.ui = ui;
        this.model = model;
        this.uid = uid;
        this.refresh = refresh;
        app = (ChatApplication) host.requireActivity().getApplication();
        repo = new SocialRepository(app.firestore(), conversation, uid);
        ui.replyCancel.setOnClickListener(v -> { model.replyTo(null); banner(); });
    }

    private boolean current() {
        return active && app.auth().getCurrentUser() != null
                && uid.equals(app.auth().getCurrentUser().getUid());
    }

    void resume() {
        if (active) return;
        active = true;
        if (!current()) return;
        signals = repo.room.collection("signals").addSnapshotListener((snapshot, error) -> {
            if (!current() || snapshot == null) return;
            Map<String, Long> next = new HashMap<>();
            writers.clear();
            for (DocumentSnapshot doc : snapshot) {
                Long seq = doc.getLong("readSequence");
                if (doc.getId().equals(uid)) {
                    if (seq != null) read = Math.max(read, seq);
                    continue;
                }
                if (seq != null) next.put(doc.getId(), seq);
                Timestamp at = doc.getTimestamp("typingAt");
                if (at != null) writers.put(doc.getId(), at.toDate().getTime());
            }
            status();
            if (!reads.equals(next)) {
                reads.clear();
                reads.putAll(next);
                refresh.run();
            }
        });
        observePresence();
        tick.run();
    }

    private void observePresence() {
        if (presence != null) presence.remove();
        presence = null;
        online = false;
        lastBeat = 0;
        if (!current() || peer == null || group) return;
        presence = app.firestore().collection("presence").document(peer)
                .addSnapshotListener((doc, error) -> {
                    if (!current() || doc == null || !doc.getId().equals(peer)) return;
                    Timestamp stamp = doc.getTimestamp("lastSeen");
                    lastBeat = stamp == null ? 0 : stamp.toDate().getTime();
                    online = Boolean.TRUE.equals(doc.getBoolean("active"));
                    status();
                });
    }

    void pause() {
        handler.removeCallbacksAndMessages(null);
        if (typing) writeTyping(false);
        active = false;
        if (signals != null) signals.remove();
        if (presence != null) presence.remove();
        signals = presence = null;
        stopOlder();
        if (dialog != null) dialog.dismiss();
    }

    void edited(String value) {
        if (!current() || !ui.messageInput.hasFocus()) return;
        handler.removeCallbacks(stopTyping);
        if (value.trim().isEmpty()) {
            if (typing) writeTyping(false);
        } else {
            if (!typing || SystemClock.elapsedRealtime() - lastTyping > 3000) writeTyping(true);
            handler.postDelayed(stopTyping, 3000);
        }
    }

    private void writeTyping(boolean value) {
        if (!current()) return;
        typing = value;
        lastTyping = SystemClock.elapsedRealtime();
        repo.room.collection("signals").document(uid).set(
                Collections.singletonMap("typingAt", value ? FieldValue.serverTimestamp() : null),
                SetOptions.merge());
    }

    private void stopOlder() {
        if (older != null) older.remove();
        older = null;
        rangeStart = rangeEnd = 0;
    }

    // The main subscription covers 30 recent messages. Keep one extra bounded window only
    // while looking at history so a recalled message cannot remain visible on that page.
    void checkOlder(String firstId) {
        DisplayMessage first = timeline.get(firstId);
        int size = vn.edu.hcmute.group2.chatapp.domain.ChatInput.PAGE_SIZE;
        if (!current() || first == null || first.isPending() || first.getSequence() > newest - size) {
            stopOlder();
            return;
        }
        long seq = first.getSequence();
        if (older != null && seq >= rangeStart && seq + size / 2 <= rangeEnd) return;
        stopOlder();
        rangeStart = Math.max(1, seq - size / 2);
        rangeEnd = seq + size;
        older = repo.room.collection("messages")
                .whereGreaterThanOrEqualTo("sequence", rangeStart)
                .whereLessThanOrEqualTo("sequence", rangeEnd)
                .addSnapshotListener((snapshot, error) -> {
                    if (!current() || snapshot == null || snapshot.getMetadata().isFromCache()) return;
                    java.util.List<vn.edu.hcmute.group2.chatapp.domain.model.Message> changes = new java.util.ArrayList<>();
                    for (DocumentSnapshot doc : snapshot) {
                        DisplayMessage old = timeline.get(doc.getId());
                        if (old == null) continue;
                        try {
                            vn.edu.hcmute.group2.chatapp.domain.model.Message next =
                                    ChatMapper.messageFromDocument(repo.room.getId(), doc);
                            if (old.extras.recalled != next.extras.recalled
                                    || !old.extras.reactions.equals(next.extras.reactions)) changes.add(next);
                        } catch (AppException ignored) { /* Ignore malformed history. */ }
                    }
                    if (!changes.isEmpty()) model.refreshMessages(changes);
                });
    }

    void visible(String id) {
        DisplayMessage msg = timeline.get(id);
        if (!current() || msg == null || msg.isPending() || msg.getSequence() <= read) return;
        long before = read;
        long next = msg.getSequence();
        read = next;
        repo.room.collection("signals").document(uid).set(
                Collections.singletonMap("readSequence", next), SetOptions.merge())
                .addOnFailureListener(e -> { if (read == next) read = before; });
    }

    private void status() {
        if (!current()) return;
        long now = System.currentTimeMillis();
        CharSequence text = null;
        for (Map.Entry<String, Long> entry : writers.entrySet()) {
            if (model.member(entry.getKey()) && LiveStatus.typing(now, entry.getValue())) {
                text = group ? host.getString(R.string.social_typing_name, model.senderNameFor(entry.getKey()))
                        : host.getString(R.string.social_typing);
                break;
            }
        }
        if (text == null && !group && lastBeat > 0) {
            text = LiveStatus.online(now, lastBeat, online) ? host.getString(R.string.social_online)
                    : host.getString(R.string.social_last_seen, DateUtils.getRelativeTimeSpanString(
                    Math.min(now, lastBeat), now, DateUtils.MINUTE_IN_MILLIS));
        }
        ui.socialStatus.setVisibility(text == null ? View.GONE : View.VISIBLE);
        if (!Objects.equals(ui.socialStatus.getText(), text)) ui.socialStatus.setText(text);
    }

    void update(ChatViewModel.UiState state) {
        group = state.isGroup;
        if (!Objects.equals(peer, state.peerUid)) {
            peer = state.peerUid;
            observePresence();
        }
        timeline.clear();
        newest = 0;
        for (DisplayMessage msg : state.messages) {
            timeline.put(msg.getId(), msg);
            if (!msg.isPending()) newest = Math.max(newest, msg.getSequence());
        }
        banner();
        status();
    }

    private String preview(String id) {
        DisplayMessage target = timeline.get(id);
        if (target == null) return host.getString(R.string.social_original);
        if (target.extras.recalled) return host.getString(R.string.social_removed);
        String value = target.getType() == MessageType.TEXT ? target.getText()
                : ChatTimeFormat.mediaLabel(host.requireContext(), target.getType());
        if (value == null) return host.getString(R.string.social_original);
        value = value.replace((char) 10, ' ');
        return value.codePointCount(0, value.length()) <= 38 ? value
                : value.substring(0, value.offsetByCodePoints(0, 38)) + "…";
    }

    void banner() {
        String id = model.replyTarget();
        if (id != null && timeline.containsKey(id) && timeline.get(id).extras.recalled) {
            model.replyTo(null);
            id = null;
        }
        ui.replyBanner.setVisibility(id == null ? View.GONE : View.VISIBLE);
        ui.replyPreview.setText(id == null ? null : preview(id));
    }

    void decorate(List<MessageAdapter.Row> rows) {
        boolean marked = false;
        for (int i = rows.size() - 1; i >= 0; i--) {
            MessageAdapter.Row row = rows.get(i);
            DisplayMessage m = row.message;
            if (m == null) continue;
            if (m.extras.replyTo != null)
                row.quote = host.getString(R.string.social_quote, preview(m.extras.replyTo));
            if (marked || m.isPending() || !uid.equals(m.getSenderId())) continue;
            int count = 0;
            for (Map.Entry<String, Long> receipt : reads.entrySet()) {
                if (model.member(receipt.getKey()) && receipt.getValue() >= m.getSequence()) count++;
            }
            if (count > 0) {
                row.seen = group ? host.getResources().getQuantityString(R.plurals.social_seen_group, count, count)
                        : host.getString(R.string.social_seen);
                marked = true;
            }
        }
    }

    void original(String id) {
        if (!current()) return;
        repo.room.collection("messages").document(id).get(com.google.firebase.firestore.Source.SERVER)
                .addOnCompleteListener(result -> {
                    if (!current()) return;
                    if (!result.isSuccessful() || !result.getResult().exists()) {
                        Snackbar.make(ui.getRoot(), R.string.social_problem, Snackbar.LENGTH_LONG).show();
                        return;
                    }
                    try {
                        DisplayMessage original = DisplayMessage.fromServer(
                                ChatMapper.messageFromDocument(repo.room.getId(), result.getResult()));
                        String text = original.extras.recalled ? host.getString(R.string.social_removed)
                                : original.getType() == MessageType.TEXT ? original.getText()
                                : ChatTimeFormat.mediaLabel(host.requireContext(), original.getType());
                        dialog = new MaterialAlertDialogBuilder(host.requireContext())
                                .setTitle(model.senderNameFor(original.getSenderId()))
                                .setMessage(text).setPositiveButton(R.string.social_dismiss, null).show();
                    } catch (AppException ignored) {
                        Snackbar.make(ui.getRoot(), R.string.social_problem, Snackbar.LENGTH_LONG).show();
                    }
                });
    }

    void actions(DisplayMessage msg) {
        if (!current() || msg.isPending() || msg.extras.recalled) return;
        boolean mine = uid.equals(msg.getSenderId());
        android.widget.LinearLayout strip = new android.widget.LinearLayout(host.requireContext());
        strip.setGravity(android.view.Gravity.CENTER);
        strip.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        int target = Math.round(48 * host.getResources().getDisplayMetrics().density);
        String selected = msg.extras.reactions.get(uid);
        for (String emoji : MessageExtras.EMOJI) {
            android.widget.TextView button = new android.widget.TextView(host.requireContext());
            button.setGravity(android.view.Gravity.CENTER);
            button.setTextSize(24);
            button.setText(emoji);
            button.setFocusable(true);
            button.setSelected(emoji.equals(selected));
            if (button.isSelected()) button.setBackgroundResource(R.drawable.bg_preview);
            button.setOnClickListener(v -> {
                dialog.dismiss();
                if (current()) change(msg.getId(), repo.react(msg.getId(), emoji));
            });
            strip.addView(button, new android.widget.LinearLayout.LayoutParams(0, target, 1));
        }
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(host.requireContext())
                .setTitle(R.string.social_react).setView(strip)
                .setPositiveButton(R.string.social_reply, (d, i) -> {
                    if (!current()) return;
                    model.replyTo(msg.getId());
                    banner();
                    ui.messageInput.requestFocus();
                    androidx.core.view.WindowInsetsControllerCompat keyboard =
                            androidx.core.view.ViewCompat.getWindowInsetsController(ui.messageInput);
                    if (keyboard != null) keyboard.show(androidx.core.view.WindowInsetsCompat.Type.ime());
                })
                .setNegativeButton(android.R.string.cancel, null);
        if (mine) builder.setNeutralButton(R.string.social_recall, (d, i) -> {
            if (!current()) return;
            dialog = new MaterialAlertDialogBuilder(host.requireContext())
                    .setMessage(R.string.social_recall_check)
                    .setPositiveButton(R.string.social_recall, (confirm, which) -> {
                        if (current()) change(msg.getId(), repo.recall(msg.getId()));
                    }).setNegativeButton(android.R.string.cancel, null).show();
        });
        dialog = builder.show();
    }

    private void change(String id, Task<Void> task) {
        task.addOnCompleteListener(result -> {
            if (!current()) return;
            if (!result.isSuccessful()) {
                Snackbar.make(ui.getRoot(), R.string.social_problem, Snackbar.LENGTH_LONG).show();
                return;
            }
            // An older paginated row may be outside the repository's live window.
            repo.room.collection("messages").document(id).get().addOnSuccessListener(doc -> {
                if (!current() || !doc.exists()) return;
                try { model.refreshMessages(Collections.singletonList(ChatMapper.messageFromDocument(repo.room.getId(), doc))); }
                catch (AppException ignored) { /* The repository reports malformed snapshots. */ }
            });
        });
    }
}
