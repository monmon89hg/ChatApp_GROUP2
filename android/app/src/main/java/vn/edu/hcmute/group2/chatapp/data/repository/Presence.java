package vn.edu.hcmute.group2.chatapp.data.repository;

import android.os.Handler;
import android.os.Looper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import java.util.HashMap;
import java.util.Map;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.domain.LiveStatus;

public final class Presence implements FirebaseAuth.AuthStateListener {
    private final Handler clock = new Handler(Looper.getMainLooper());
    private final ChatApplication app;
    private final Runnable beat = this::pulse;

    public Presence(ChatApplication app) { this.app = app; }

    public void start() {
        if (app.auth() != null) app.auth().addAuthStateListener(this);
    }

    @Override public void onAuthStateChanged(FirebaseAuth auth) { pulse(); }

    private void pulse() {
        clock.removeCallbacks(beat);
        if (app.auth().getCurrentUser() == null) return;
        publish(app, true);
        clock.postDelayed(beat, LiveStatus.HEARTBEAT_MS);
    }

    public void stop() {
        if (app.auth() == null) return;
        app.auth().removeAuthStateListener(this);
        clock.removeCallbacks(beat);
        publish(app, false);
    }

    public static void publish(ChatApplication app, boolean active) {
        if (app.auth() == null || app.auth().getCurrentUser() == null) return;
        Map<String, Object> update = new HashMap<>();
        update.put("active", active);
        update.put("lastSeen", FieldValue.serverTimestamp());
        app.firestore().collection("presence").document(app.auth().getCurrentUser().getUid()).set(update);
    }
}
