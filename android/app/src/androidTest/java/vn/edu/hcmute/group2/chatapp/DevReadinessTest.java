package vn.edu.hcmute.group2.chatapp;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.*;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Before;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.domain.ContactCode;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;

/** Opt-in server checks using an existing dev session. Never send, edit or recall a real message. */
public final class DevReadinessTest {
    private ChatApplication app;
    private FirebaseFirestore db;
    private FirebaseUser user;

    @Before public void requireDevSession() {
        assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("checkDev")));
        assertFalse(BuildConfig.USE_LOCAL_EMULATORS);
        app = (ChatApplication) InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getApplicationContext();
        assertNotNull(app.auth());
        assertEquals("chatapp-group-2-dev", app.auth().getApp().getOptions().getProjectId());
        user = app.auth().getCurrentUser();
        assertNotNull("Sign in with a team dev account first", user);
        assertTrue("Only test accounts configured on this device are allowed",
                Arrays.asList(BuildConfig.CLOUD_TEST_PHONES.split(",")).contains(user.getPhoneNumber()));
        db = app.firestore();
    }

    private static <T> T await(Task<T> task) throws Exception {
        return Tasks.await(task, 30, TimeUnit.SECONDS);
    }

    @Test public void sessionProfileAndPhoneLookup() throws Exception {
        assertNotNull(await(user.getIdToken(true)).getToken());
        DocumentSnapshot allowed = await(db.collection("testPhoneAllowlist")
                .document(user.getPhoneNumber()).get(Source.SERVER));
        assertTrue("Test account not enabled", Boolean.TRUE.equals(allowed.getBoolean("enabled")));
        assertTrue(await(db.collection("userPrivate").document(user.getUid()).get(Source.SERVER)).exists());
        assertTrue(user.getUid().equals(await(app.accounts().findUserByPhone(user.getPhoneNumber())).getUid()));
    }

    @Test public void contactsAndQrProfile() throws Exception {
        List<UserProfile> contacts = await(app.accounts().listContacts());
        assertNotNull(contacts);
        String peer = peer(direct());
        String decoded = ContactCode.parse(ContactCode.encode(peer), user.getUid());
        assertTrue(peer.equals(decoded));
        assertTrue(peer.equals(await(app.accounts().getProfile(decoded)).getUid()));
    }

    @Test public void ownAvatarIfConfigured() throws Exception {
        UserProfile profile = await(app.accounts().getProfile(user.getUid()));
        assumeTrue("No avatar set", profile.getAvatar() != null);
        assertNotNull(await(app.avatarStorage().downloadUserAvatar(user.getUid(), profile.getAvatar())));
    }

    private List<DocumentSnapshot> inbox() throws Exception {
        return await(db.collection("conversations").whereArrayContains("memberIds", user.getUid())
                .orderBy("lastMessageAt", Query.Direction.DESCENDING).limit(20).get(Source.SERVER)).getDocuments();
    }

    private DocumentSnapshot direct() throws Exception {
        for (DocumentSnapshot room : inbox()) {
            if ("DIRECT".equals(room.getString("type"))) return room;
        }
        throw new AssertionError("Need an existing direct conversation");
    }

    private String peer(DocumentSnapshot room) {
        List<?> members = (List<?>) room.get("memberIds");
        assertNotNull(members);
        assertEquals(2, members.size());
        return (String) members.get(user.getUid().equals(members.get(0)) ? 1 : 0);
    }

    @Test public void directMessages() throws Exception {
        assertFalse(await(direct().getReference().collection("messages")
                .orderBy("sequence", Query.Direction.DESCENDING).limit(5).get(Source.SERVER)).isEmpty());
    }

    @Test public void groupMessagesIfJoined() throws Exception {
        for (DocumentSnapshot room : inbox()) {
            if (!"GROUP".equals(room.getString("type"))) continue;
            await(room.getReference().collection("messages")
                    .orderBy("sequence", Query.Direction.DESCENDING).limit(5).get(Source.SERVER));
            return;
        }
        assumeTrue("No group in this account's recent conversations", false);
    }

    @Test public void presencePermission() throws Exception {
        await(db.collection("presence").document(user.getUid()).get(Source.SERVER));
    }

    @Test public void typingAndReadReceiptsPermission() throws Exception {
        await(direct().getReference().collection("signals").limit(2).get(Source.SERVER));
    }

    @Test public void sharedMediaIndex() throws Exception {
        await(direct().getReference().collection("messages")
                .whereIn("type", Arrays.asList("IMAGE", "VIDEO", "AUDIO", "FILE"))
                .orderBy("sequence", Query.Direction.DESCENDING).limit(31).get(Source.SERVER));
    }

    @Test public void incomingCallIndex() throws Exception { calls("calleeUid"); }
    @Test public void outgoingCallIndex() throws Exception { calls("callerUid"); }

    private void calls(String field) throws Exception {
        await(db.collection("calls").whereEqualTo("conversationId", direct().getId())
                .whereEqualTo(field, user.getUid()).orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30).get(Source.SERVER));
    }
}
