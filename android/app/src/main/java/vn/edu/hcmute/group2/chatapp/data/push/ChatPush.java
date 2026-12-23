package vn.edu.hcmute.group2.chatapp.data.push;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import vn.edu.hcmute.group2.chatapp.BuildConfig;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.MainActivity;
import vn.edu.hcmute.group2.chatapp.R;

/** Data-only FCM: never display another account's notification, even after an offline sign-out. */
public final class ChatPush extends FirebaseMessagingService {
    private static final String CHANNEL = "chat_messages";
    private static final String OPT_IN = "enabledAccount";
    private static final String DEVICE = "installation";

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("chat_notifications", Context.MODE_PRIVATE);
    }

    private static String uid(ChatApplication app) {
        return app.auth() == null || app.auth().getCurrentUser() == null
                ? "" : app.auth().getCurrentUser().getUid();
    }

    public static boolean enabled(ChatApplication app) {
        String id = uid(app);
        return !BuildConfig.USE_LOCAL_EMULATORS && !id.isEmpty() && id.equals(prefs(app).getString(OPT_IN, ""));
    }

    private static synchronized DocumentReference device(ChatApplication app, String id) {
        String key = prefs(app).getString(DEVICE, null);
        if (key == null) {
            key = UUID.randomUUID().toString();
            prefs(app).edit().putString(DEVICE, key).apply();
        }
        return app.firestore().collection("users").document(id).collection("pushDevices").document(key);
    }

    public static Task<Void> enable(ChatApplication app, String expected) {
        if (BuildConfig.USE_LOCAL_EMULATORS || expected.isEmpty() || !expected.equals(uid(app)))
            return Tasks.forException(new IllegalStateException("Session changed"));
        return FirebaseMessaging.getInstance().getToken().onSuccessTask(token -> {
            if (!expected.equals(uid(app))) return Tasks.forException(new IllegalStateException("Session changed"));
            return register(app, expected, token).onSuccessTask(done -> {
                if (!expected.equals(uid(app))) return Tasks.forException(new IllegalStateException("Session changed"));
                prefs(app).edit().putString(OPT_IN, expected).apply();
                return Tasks.forResult(null);
            });
        });
    }

    private static Task<Void> register(ChatApplication app, String id, String token) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("token", token);
        fields.put("updatedAt", FieldValue.serverTimestamp());
        return device(app, id).set(fields);
    }

    public static void disable(ChatApplication app) {
        if (enabled(app)) device(app, uid(app)).delete();
        prefs(app).edit().remove(OPT_IN).apply();
        app.getSystemService(NotificationManager.class).cancelAll();
    }

    @Override public void onNewToken(@NonNull String token) {
        ChatApplication app = (ChatApplication) getApplication();
        if (enabled(app)) register(app, uid(app), token);
    }

    @Override public void onMessageReceived(@NonNull RemoteMessage message) {
        ChatApplication app = (ChatApplication) getApplication();
        Map<String, String> data = message.getData();
        if (!enabled(app) || !uid(app).equals(data.get("recipient"))
                || !"chat".equals(data.get("event")) || data.get("messageId") == null) return;
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return;
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                getString(R.string.social_notifications), NotificationManager.IMPORTANCE_DEFAULT));
        Intent intent = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE);
        manager.notify(data.get("messageId"), 1, new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_chat).setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.social_new_message))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(content).setAutoCancel(true).setOnlyAlertOnce(true).build());
    }
}
