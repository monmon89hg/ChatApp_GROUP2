package vn.edu.hcmute.group2.chatapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreChatRepository;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;

/** Android SDK integration test. Run only against local Auth and Firestore emulators. */
@RunWith(AndroidJUnit4.class)
public class ChatConcurrentSendEmulatorTest {
    private static final String PROJECT = "demo-chatapp-group2";

    @Test
    public void twoClientsCanOpenAndSendConcurrently() throws Exception {
        assumeTrue("This test requires the local emulator build", BuildConfig.USE_LOCAL_EMULATORS);
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        FirebaseOptions options = new FirebaseOptions.Builder()
                .setProjectId(PROJECT)
                .setApplicationId("1:1234567890:android:0000000000000000")
                .setApiKey(PROJECT)
                .build();
        String suffix = UUID.randomUUID().toString();
        FirebaseApp aliceApp = FirebaseApp.initializeApp(context, options, "race-alice-" + suffix);
        FirebaseApp bobApp = FirebaseApp.initializeApp(context, options, "race-bob-" + suffix);
        FirebaseAuth aliceAuth = FirebaseAuth.getInstance(aliceApp);
        FirebaseAuth bobAuth = FirebaseAuth.getInstance(bobApp);
        FirebaseFirestore aliceDb = FirebaseFirestore.getInstance(aliceApp);
        FirebaseFirestore bobDb = FirebaseFirestore.getInstance(bobApp);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            aliceAuth.useEmulator("10.0.2.2", 19099);
            bobAuth.useEmulator("10.0.2.2", 19099);
            aliceDb.useEmulator("10.0.2.2", 18080);
            bobDb.useEmulator("10.0.2.2", 18080);
            String aliceUid = Tasks.await(aliceAuth.signInAnonymously(), 30, TimeUnit.SECONDS)
                    .getUser().getUid();
            String bobUid = Tasks.await(bobAuth.signInAnonymously(), 30, TimeUnit.SECONDS)
                    .getUser().getUid();
            assertNotEquals(aliceUid, bobUid);
            Tasks.await(aliceDb.collection("users").document(aliceUid).set(profile("Alice")),
                    30, TimeUnit.SECONDS);
            Tasks.await(bobDb.collection("users").document(bobUid).set(profile("Bob")),
                    30, TimeUnit.SECONDS);

            FirestoreChatRepository alice = new FirestoreChatRepository(aliceAuth, aliceDb);
            FirestoreChatRepository bob = new FirestoreChatRepository(bobAuth, bobDb);
            CountDownLatch startOpen = new CountDownLatch(1);
            Future<String> openAlice = workers.submit(() -> {
                startOpen.await();
                return Tasks.await(alice.openDirect(bobUid), 30, TimeUnit.SECONDS);
            });
            Future<String> openBob = workers.submit(() -> {
                startOpen.await();
                return Tasks.await(bob.openDirect(aliceUid), 30, TimeUnit.SECONDS);
            });
            startOpen.countDown();
            String conversationId = openAlice.get(45, TimeUnit.SECONDS);
            assertEquals(conversationId, openBob.get(45, TimeUnit.SECONDS));

            Set<Long> sequences = new HashSet<>();
            for (int round = 0; round < 10; round++) {
                CountDownLatch startSend = new CountDownLatch(1);
                Future<Message> first = workers.submit(() -> {
                    startSend.await();
                    return Tasks.await(alice.sendText(conversationId, UUID.randomUUID().toString(), "Alice"),
                            30, TimeUnit.SECONDS);
                });
                Future<Message> second = workers.submit(() -> {
                    startSend.await();
                    return Tasks.await(bob.sendText(conversationId, UUID.randomUUID().toString(), "Bob"),
                            30, TimeUnit.SECONDS);
                });
                startSend.countDown();
                sequences.add(first.get(45, TimeUnit.SECONDS).getSequence());
                sequences.add(second.get(45, TimeUnit.SECONDS).getSequence());
            }
            assertEquals("All messages must have a unique sequence", 20, sequences.size());
            for (long sequence = 1; sequence <= 20; sequence++) {
                org.junit.Assert.assertTrue("Missing sequence " + sequence, sequences.contains(sequence));
            }
        } finally {
            workers.shutdownNow();
            aliceAuth.signOut();
            bobAuth.signOut();
            Tasks.await(aliceDb.terminate(), 10, TimeUnit.SECONDS);
            Tasks.await(bobDb.terminate(), 10, TimeUnit.SECONDS);
            aliceApp.delete();
            bobApp.delete();
        }
    }

    private static Map<String, Object> profile(String name) {
        Map<String, Object> data = new HashMap<>();
        data.put("displayName", name);
        data.put("avatar", null);
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("updatedAt", FieldValue.serverTimestamp());
        data.put("schemaVersion", 1);
        return data;
    }
}
