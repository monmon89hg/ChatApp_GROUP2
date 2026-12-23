package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.content.Context;
import android.view.View;
import android.widget.ArrayAdapter;
import androidx.appcompat.app.AlertDialog;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.data.mapper.ChatMapper;
import vn.edu.hcmute.group2.chatapp.domain.MessageMerger.DisplayMessage;
import vn.edu.hcmute.group2.chatapp.domain.call.CallSession;
import vn.edu.hcmute.group2.chatapp.domain.call.CallType;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;

/** Query the server, including messages outside the current timeline. */
final class RoomHistory {
    private static final int PAGE = 30;
    private final View view;
    private final Context context;
    private final ChatApplication app;
    private final FirebaseFirestore db;
    private final String room, uid;
    private AlertDialog dialog;
    private final ArrayList<String> labels = new ArrayList<>();
    private final ArrayList<Runnable> actions = new ArrayList<>();

    RoomHistory(View view, String room, String uid) {
        this.view = view;
        this.room = room;
        this.uid = uid;
        context = view.getContext();
        app = (ChatApplication) context.getApplicationContext();
        db = app.firestore();
    }

    void dismiss() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }

    private boolean valid() {
        return view.isAttachedToWindow() && app.auth().getCurrentUser() != null
                && uid.equals(app.auth().getCurrentUser().getUid());
    }

    private void loading(int title) {
        dismiss();
        dialog = new MaterialAlertDialogBuilder(context).setTitle(title)
                .setMessage(R.string.social_loading).setNegativeButton(R.string.social_dismiss, null).show();
    }

    private void show(int title, int empty) {
        dismiss();
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context).setTitle(title)
                .setNegativeButton(R.string.social_dismiss, null);
        if (labels.isEmpty()) builder.setMessage(empty);
        else builder.setAdapter(new ArrayAdapter<>(context, R.layout.history_row, labels),
                (d, index) -> { if (valid()) actions.get(index).run(); });
        dialog = builder.show();
    }

    private void error() {
        dismiss();
        if (valid()) Snackbar.make(view, R.string.social_problem, Snackbar.LENGTH_LONG).show();
    }

    private void add(String label, Runnable action) {
        labels.add(label);
        actions.add(action);
    }

    void media(Consumer<DisplayMessage> open) {
        labels.clear();
        actions.clear();
        Query query = db.collection("conversations").document(room).collection("messages")
                .whereIn("type", Arrays.asList("IMAGE", "VIDEO", "AUDIO", "FILE"))
                .orderBy("sequence", Query.Direction.DESCENDING).limit(PAGE + 1);
        page(query, open);
    }

    private void page(Query query, Consumer<DisplayMessage> open) {
        loading(R.string.social_media);
        AlertDialog request = dialog;
        query.get(Source.SERVER).addOnCompleteListener(result -> {
            if (!valid() || dialog != request || !request.isShowing()) return;
            if (!result.isSuccessful()) { error(); return; }
            List<DocumentSnapshot> docs = result.getResult().getDocuments();
            for (int i = 0; i < Math.min(docs.size(), PAGE); i++) {
                DocumentSnapshot doc = docs.get(i);
                try {
                    Message m = ChatMapper.messageFromDocument(room, doc);
                    if (m.getAttachment() == null || m.extras.recalled) continue;
                    String label = ChatTimeFormat.mediaLabel(context, m.getType()) + " · "
                            + ChatTimeFormat.formatSearchTimestamp(context, m.getCreatedAtMs())
                            + "\n" + m.getAttachment().getFileName();
                    add(label, () -> open.accept(DisplayMessage.fromServer(m)));
                } catch (AppException ignored) { /* Skip unreadable legacy records. */ }
            }
            if (docs.size() > PAGE) {
                add(context.getString(R.string.social_more), () -> {
                    labels.remove(labels.size()-1);
                    actions.remove(actions.size()-1);
                    page(query.startAfter(docs.get(PAGE-1)), open);
                });
            }
            show(R.string.social_media, R.string.social_no_media);
        });
    }

    void calls(Consumer<CallType> dial) {
        labels.clear();
        actions.clear();
        loading(R.string.social_history);
        AlertDialog request = dialog;
        Query q = db.collection("calls").whereEqualTo("conversationId", room)
                .orderBy("createdAt", Query.Direction.DESCENDING).limit(PAGE);
        Tasks.<QuerySnapshot>whenAllSuccess(
                q.whereEqualTo("callerUid", uid).get(Source.SERVER),
                q.whereEqualTo("calleeUid", uid).get(Source.SERVER)).addOnCompleteListener(task -> {
            if (!valid() || dialog != request || !request.isShowing()) return;
            if (!task.isSuccessful()) { error(); return; }
            List<CallSession> all = new ArrayList<>();
            for (QuerySnapshot batch : task.getResult()) all.addAll(batch.toObjects(CallSession.class));
            all.removeIf(c -> c.getCreatedAt() == null || c.getStatus() == null);
            all.sort(Comparator.comparing(CallSession::getCreatedAt).reversed());
            for (CallSession c : all) {
                if (labels.size() >= PAGE) break;
                CallType type = "VIDEO".equals(c.getType()) ? CallType.VIDEO : CallType.VOICE;
                String label = describe(c, type);
                add(label, () -> dialog = new MaterialAlertDialogBuilder(context)
                        .setTitle(R.string.social_redial).setMessage(label)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.social_redial, (d, which) -> {
                            if (valid()) dial.accept(type);
                        }).show());
            }
            show(R.string.social_history, R.string.social_no_calls);
        });
    }

    private String describe(CallSession c, CallType type) {
        boolean outgoing = uid.equals(c.getCallerUid());
        int status = outgoing ? R.string.social_outgoing : R.string.social_incoming;
        switch (c.getStatus()) {
            case "MISSED": status = R.string.social_missed; break;
            case "CANCELLED": status = outgoing ? R.string.social_canceled : R.string.social_missed; break;
            case "DECLINED": status = R.string.social_declined; break;
            case "FAILED": status = R.string.social_failed; break;
        }
        String title = context.getString(type == CallType.VIDEO ? R.string.call_video : R.string.call_voice);
        String duration = "";
        if (c.getAnsweredAt() != null && c.getEndedAt() != null) {
            long ms = c.getEndedAt().toDate().getTime() - c.getAnsweredAt().toDate().getTime();
            duration = " · " + android.text.format.DateUtils.formatElapsedTime(
                    Math.max(0L, TimeUnit.MILLISECONDS.toSeconds(ms)));
        }
        return (outgoing ? "↗ " : "↙ ") + title + " · " + context.getString(status)
                + "\n" + ChatTimeFormat.formatSearchTimestamp(context, c.getCreatedAt().toDate().getTime())
                + duration;
    }
}
