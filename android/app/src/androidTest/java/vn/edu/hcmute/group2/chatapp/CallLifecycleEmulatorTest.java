package vn.edu.hcmute.group2.chatapp;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

import android.Manifest;
import android.app.Instrumentation;
import android.os.Build;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreCallRepository;
import vn.edu.hcmute.group2.chatapp.domain.call.CallRinging;
import vn.edu.hcmute.group2.chatapp.domain.call.CallSession;
import vn.edu.hcmute.group2.chatapp.domain.call.CallType;
import vn.edu.hcmute.group2.chatapp.ui.call.CallViewModel;

@RunWith(AndroidJUnit4.class)
public class CallLifecycleEmulatorTest {
    private static <T> T await(Task<T> task) throws Exception {
        return Tasks.await(task, 30, TimeUnit.SECONDS);
    }

    private static String createUser(FirebaseAuth auth, FirebaseFirestore db) throws Exception {
        String uid = await(auth.signInAnonymously()).getUser().getUid();
        Map<String, Object> profile = new HashMap<>();
        profile.put("displayName", "Test participant");
        profile.put("avatar", null);
        profile.put("createdAt", FieldValue.serverTimestamp());
        profile.put("updatedAt", FieldValue.serverTimestamp());
        profile.put("schemaVersion", 1);
        await(db.collection("users").document(uid).set(profile));
        return uid;
    }

    private static void until(BooleanSupplier ready, long timeout) {
        long end = SystemClock.elapsedRealtime() + timeout;
        while (!ready.getAsBoolean() && SystemClock.elapsedRealtime() < end) SystemClock.sleep(150);
        assertTrue(ready.getAsBoolean());
    }

    @Test public void twoClientsHandleSignalingAndUnansweredCalls() throws Exception {
        assumeTrue(BuildConfig.USE_LOCAL_EMULATORS);
        Instrumentation inst = InstrumentationRegistry.getInstrumentation();
        ChatApplication app = (ChatApplication) inst.getTargetContext().getApplicationContext();
        assertEquals("demo-chatapp-group2", app.auth().getApp().getOptions().getProjectId());
        if (Build.VERSION.SDK_INT >= 37) {
            inst.getUiAutomation().grantRuntimePermission(app.getPackageName(), Manifest.permission.ACCESS_LOCAL_NETWORK);
        }
        // Auth keeps emulator callbacks by API key across named FirebaseApp instances.
        // Isolate this disposable client so deleting it cannot affect the next test.
        String peerId = "demo-call-" + UUID.randomUUID();
        FirebaseOptions options = new FirebaseOptions.Builder(app.auth().getApp().getOptions())
                .setApiKey(peerId)
                .build();
        FirebaseApp peer = FirebaseApp.initializeApp(app, options, peerId);
        FirebaseAuth auth = FirebaseAuth.getInstance(peer);
        FirebaseFirestore db = FirebaseFirestore.getInstance(peer);
        auth.useEmulator("10.0.2.2", 19099);
        db.useEmulator("10.0.2.2", 18080);
        FirebaseFirestore mine = FirebaseFirestore.getInstance(app.auth().getApp());
        CallViewModel model = new CallViewModel(app);
        try {
            inst.runOnMainSync(() -> app.auth().signOut());
            String a = createUser(app.auth(), mine);
            String b = createUser(auth, db);
            String room = await(app.chats().openDirect(b));
            FirestoreCallRepository other = new FirestoreCallRepository(auth, db);
            for (CallType type : CallType.values()) {
                String id = await(app.calls().createCall(room, b, type));
                await(other.acceptCall(id));
                assertEquals("ACCEPTED", await(mine.collection("calls").document(id).get(Source.SERVER)).getString("status"));
                await(app.calls().endCall(id));
                assertEquals("ENDED", await(db.collection("calls").document(id).get(Source.SERVER)).getString("status"));
            }
            String declined = await(app.calls().createCall(room, b, CallType.VOICE));
            await(other.declineCall(declined));
            assertEquals("DECLINED", await(mine.collection("calls").document(declined).get(Source.SERVER)).getString("status"));

            if (!"true".equals(InstrumentationRegistry.getArguments().getString("tv5Timeout"))) return;
            inst.runOnMainSync(model::startIncomingListener);
            String abandoned = await(other.createCall(room, a, CallType.VOICE));
            until(() -> !model.incomingCalls().getValue().isEmpty(), 10000);
            String outgoing = await(app.calls().createCall(room, b, CallType.VIDEO));
            inst.runOnMainSync(() -> model.observeCall(outgoing));
            until(() -> {
                CallSession call = model.activeCall().getValue();
                return call != null && "CANCELLED".equals(call.getStatus())
                        && model.incomingCalls().getValue().isEmpty();
            }, CallRinging.TIMEOUT_MS + 18000);
            assertEquals("CANCELLED", await(db.collection("calls").document(outgoing).get(Source.SERVER)).getString("status"));
            assertEquals("RINGING", await(db.collection("calls").document(abandoned).get(Source.SERVER)).getString("status"));
            await(other.cancelCall(abandoned));
        } finally {
            inst.runOnMainSync(model::resetSession);
            inst.runOnMainSync(() -> app.auth().signOut());
            auth.signOut();
            await(db.terminate());
            peer.delete();
        }
    }
}
