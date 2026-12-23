package vn.edu.hcmute.group2.chatapp.data.media;

import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.BuildConfig;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.data.mapper.ChatMapper;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreChatRepository;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreGroupRepository;
import vn.edu.hcmute.group2.chatapp.domain.ChatInput;
import vn.edu.hcmute.group2.chatapp.domain.GroupInput;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/**
 * REAL dev-cloud writes, NEVER an ordinary smoke test. See docs/TV4_CLOUD_DEMO.md.
 * Only random locally recorded DEMO TV4 MEDIA IDs may be written by this test's repositories.
 * Firebase test phones/codes are supplied at runtime, never included in checkpoints or errors.
 * Two isolated named FirebaseApps avoid changing the application's default Auth/outbox session.
 */
@RunWith(AndroidJUnit4.class)
public final class Tv4MediaCloudDemoTest {
    private static final String PROJECT = "chatapp-group-2-dev";
    private static final String RESULT_FILE = "tv4-media-cloud-demo-result.txt";
    private static final MessageType[] TYPES = {
            MessageType.IMAGE, MessageType.VIDEO, MessageType.AUDIO, MessageType.FILE };
    private static final long WAIT_SECONDS = 90; // Production media transport has its own 60s deadline.
    private final Properties record = new Properties();
    private Context context;
    private String stage = "GATE", cid, title, uidA, uidB;
    private FirebaseAuth authA, authB;
    private FirebaseFirestore dbA, dbB;
    private FirebaseApp appA, appB;

    @Test public void realSyntheticMediaRoundTripAndAuthorization() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        // Must be the first gate: default connectedDebugAndroidTest does not authenticate or write fixtures.
        assumeTrue("TV4_MEDIA_OPT_IN_REQUIRED", "true".equals(args.getString("tv4MediaCloudDemo")));
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        try {
            assertTrue("DEV_BUILD_REQUIRED", BuildConfig.DEBUG && !BuildConfig.USE_LOCAL_EMULATORS);
            String phoneA = args.getString("phoneA"), phoneB = args.getString("phoneB");
            String codeA = args.getString("codeA"), codeB = args.getString("codeB");
            List<String> phones = Arrays.asList(BuildConfig.CLOUD_TEST_PHONES.split(","));
            assertTrue("TEST_PHONES_REQUIRED", phoneA != null && phoneB != null
                    && phones.contains(phoneA) && phones.contains(phoneB) && !phoneA.equals(phoneB));
            assertTrue("TEST_CODES_REQUIRED", codeA != null && codeB != null
                    && codeA.matches("[0-9]{6}") && codeB.matches("[0-9]{6}"));
            ChatApplication application = (ChatApplication) context.getApplicationContext();
            FirebaseAuth configuredAuth = application.auth();
            assertTrue("FIREBASE_CONFIG_REQUIRED", configuredAuth != null);
            assertTrue("DEV_PROJECT_REQUIRED", PROJECT.equals(configuredAuth.getApp().getOptions().getProjectId()));
            // Never launch MainActivity: it bootstraps the default user's profile.
            // Configured fictional test phones bypass app verification, so no Activity is needed.
            FirebaseUser defaultUser = configuredAuth.getCurrentUser();
            String defaultUid = defaultUser == null ? null : defaultUser.getUid();
            String sessionId = UUID.randomUUID().toString();
            appA = FirebaseApp.initializeApp(context, configuredAuth.getApp().getOptions(), "tv4-media-a-" + sessionId);
            appB = FirebaseApp.initializeApp(context, configuredAuth.getApp().getOptions(), "tv4-media-b-" + sessionId);
            authA = FirebaseAuth.getInstance(appA); authB = FirebaseAuth.getInstance(appB);
            dbA = FirebaseFirestore.getInstance(appA); dbB = FirebaseFirestore.getInstance(appB);
            {
                stage = "SIGN_IN";
                FirebaseUser a = signIn(authA, phoneA, codeA);
                FirebaseUser b = signIn(authB, phoneB, codeB);
                uidA = a.getUid(); uidB = b.getUid();
                assertTrue("DISTINCT_TEST_USERS", !uidA.equals(uidB));
                assertTrue("MEDIA_SAFE_UIDS", MediaInput.validSegment(uidA) && MediaInput.validSegment(uidB));
                stage = "EXISTING_PROFILES";
                assertTrue("PROFILE_A_REQUIRED", await(dbA.collection("users").document(uidA).get(Source.SERVER)).exists());
                assertTrue("PROFILE_B_REQUIRED", await(dbB.collection("users").document(uidB).get(Source.SERVER)).exists());
                // No create/update profile, contact, phone index or private-user API is called.
                stage = "CHECKPOINT";
                boolean resume = "true".equals(args.getString("resumeTv4MediaCloudDemo"));
                initializeRecord(resume);
                stage = "FIXTURES"; checkpoint("REQUESTED");
                File fixtures = new File(new File(context.getFilesDir(), "tv4-media-fixtures"), cid);
                Tv4SyntheticMediaFixtures.ensure(fixtures);
                for (MessageType type : TYPES) {
                    File original = new File(fixtures, Tv4SyntheticMediaFixtures.name(type));
                    Attachment metadata = MediaFiles.inspect(original, type, uidA, cid, mid(type), original.getName());
                    assertTrue("FIXTURE_METADATA", MediaInput.validAttachment(cid, mid(type), uidA, type, metadata));
                    String hash = sha256(readFile(original));
                    String previous = record.getProperty("FIXTURE_SHA256_" + type.name());
                    assertTrue("FIXTURE_CHANGED", previous == null || previous.equals(hash));
                    record.setProperty("FIXTURE_SHA256_" + type.name(), hash);
                }
                checkpoint("REQUESTED");
                FirestoreGroupRepository groups = new FirestoreGroupRepository(authA, dbA);
                stage = "CREATE_DEMO";
                DocumentSnapshot before = await(groupA());
                if (!resume) assertTrue("UUID_COLLISION_REFUSE_EXISTING_GROUP", !before.exists());
                if (before.exists()) {
                    assertScoped(before); // Only the locally recorded exact group, not an arbitrary argument.
                    assertMessagesScoped();
                    // A crash after removal may leave B absent. Restore ONLY this proven demo before resending.
                    if (!members(before).contains(uidB)) restorePeer(groups);
                } else {
                    assertTrue("RECORDED_CREATED_GROUP_MISSING", !record.containsKey("CREATED_AT_MS"));
                    assertTrue("CREATE_ID", cid.equals(await(groups.createGroup(cid, title, Arrays.asList(uidA, uidB)))));
                }
                DocumentSnapshot created = scopedGroup();
                assertTrue("TWO_DEMO_MEMBERS", members(created).equals(Arrays.asList(uidA, uidB)));
                assertTrue("CREATE_TIMESTAMP", created.getTimestamp("createdAt") != null);
                record.setProperty("CREATED_AT_MS", Long.toString(created.getTimestamp("createdAt").toDate().getTime()));
                record.setProperty("CREATE_STATE", "CREATED"); checkpoint("RUNNING");
                // Retry is a read-only same-ID ACK recovery, never another group creation request.
                scopedGroup();
                assertTrue("CREATE_RETRY_ID", cid.equals(await(groups.createGroup(cid, title, Arrays.asList(uidA, uidB)))));
                record.setProperty("CREATE_RETRY", "PASS"); checkpoint("RUNNING");

                AuditTransport auditA = new AuditTransport(cid, uidA, messageIds());
                AuditTransport auditB = new AuditTransport(cid, uidB, messageIds());
                SupabaseMediaStorage storageA = new SupabaseMediaStorage(context, authA, new MediaApi(auditA));
                SupabaseMediaStorage storageB = new SupabaseMediaStorage(context, authB, new MediaApi(auditB));
                FirestoreChatRepository chatA = new FirestoreChatRepository(authA, dbA);
                for (int i = 0; i < TYPES.length; i++) {
                    MessageType type = TYPES[i]; String mid = mid(type);
                    stage = "PREPARE_" + type.name(); checkpoint("RUNNING");
                    scopedGroup(); assertMessagesScoped();
                    File original = new File(fixtures, Tv4SyntheticMediaFixtures.name(type));
                    File prepared = prepareOrResume(original, type);
                    byte[] bytes = readFile(original);
                    assertTrue("PREPARED_BYTES", Arrays.equals(bytes, readFile(prepared)));
                    Attachment expected = MediaFiles.inspect(prepared, type, uidA, cid, mid, prepared.getName());
                    stage = "UPLOAD_" + type.name(); checkpoint("RUNNING");
                    Attachment confirmed = await(storageA.upload(cid, mid, type, prepared.getCanonicalPath()));
                    assertTrue("UPLOAD_CONFIRM_METADATA", MediaInput.attachmentsEqual(expected, confirmed));
                    assertTrue("CONFIRMED_OBJECT_PATH", MediaInput.objectPath(cid, mid, uidA).equals(confirmed.getObjectPath()));
                    int puts = auditA.puts.get();
                    Attachment retried = await(storageA.upload(cid, mid, type, prepared.getCanonicalPath()));
                    assertTrue("UPLOAD_RETRY_METADATA", MediaInput.attachmentsEqual(confirmed, retried));
                    assertTrue("UPLOAD_RETRY_MUST_CONFIRM_WITHOUT_PUT", puts == auditA.puts.get());
                    record.setProperty("UPLOAD_RETRY_" + type.name(), "PASS");
                    stage = "SEND_" + type.name(); checkpoint("RUNNING");
                    scopedGroup(); assertMessagesScoped();
                    Message sent = await(chatA.sendMedia(cid, mid, type, confirmed));
                    assertTrue("SEND_SEQUENCE", sent.getSequence() == i + 1L);
                    Message retry = await(chatA.sendMedia(cid, mid, type, confirmed));
                    assertTrue("MESSAGE_RETRY_SEQUENCE", retry.getSequence() == sent.getSequence());
                    stage = "READ_B_" + type.name();
                    DocumentSnapshot read = await(dbB.collection("conversations").document(cid)
                            .collection("messages").document(mid).get(Source.SERVER));
                    Message received = ChatMapper.messageFromDocument(cid, read);
                    assertTrue("B_MESSAGE_METADATA", mid.equals(received.getId()) && cid.equals(received.getConversationId())
                            && uidA.equals(received.getSenderId()) && type == received.getType()
                            && received.getSequence() == sent.getSequence() && received.getText() == null
                            && read.getTimestamp("createdAt") != null
                            && MediaInput.attachmentsEqual(confirmed, received.getAttachment()));
                    // storageB authorizes with B's Firebase session, then a separate credential-free GET.
                    String signed = await(storageB.download(cid, mid));
                    assertTrue("B_SIGNED_DOWNLOAD_BYTES", Arrays.equals(bytes, downloadSigned(signed, mid, confirmed)));
                    record.setProperty("READ_B_" + type.name(), "PASS");
                    record.setProperty("MESSAGE_RETRY_" + type.name(), "PASS");
                    assertMessagesScoped(); checkpoint("RUNNING");
                }
                stage = "NO_DUPLICATES";
                QuerySnapshot messages = await(dbB.collection("conversations").document(cid)
                        .collection("messages").get(Source.SERVER));
                assertTrue("EXACT_FOUR_MESSAGES", messages.size() == TYPES.length);
                assertTrue("NEXT_SEQUENCE_FIVE", Long.valueOf(5).equals(scopedGroup().getLong("nextSequence")));
                record.setProperty("MESSAGE_COUNT", "4"); record.setProperty("NEXT_SEQUENCE", "5");
                record.setProperty("STORAGE_NO_BEARER", "PASS");
                record.setProperty("ORIGIN_PATH_BYTES", "PASS"); checkpoint("RUNNING");

                stage = "MALFORMED_TOKEN";
                MediaApi.Session malformed = new MediaApi.Session() {
                    @Override public String uid() { return uidA; }
                    @Override public String token(boolean refresh) { return "not-a-firebase-token"; }
                    @Override public void check() { }
                };
                int requests = auditA.functions.get();
                try {
                    new MediaApi(auditA).download(malformed, cid, mid(MessageType.IMAGE));
                    throw new AssertionError("MALFORMED_TOKEN_ACCEPTED");
                } catch (AppException denied) {
                    assertTrue("MALFORMED_TOKEN_REJECTED", denied.getError().getCode() == ErrorCode.UNAUTHENTICATED);
                }
                assertTrue("MALFORMED_TOKEN_REACHED_REAL_FUNCTION", auditA.functions.get() == requests + 2);
                record.setProperty("NEG_MALFORMED_TOKEN", "PASS"); checkpoint("RUNNING");

                stage = "REMOVE_PEER";
                scopedGroup(); assertMessagesScoped(); checkpoint("RUNNING");
                try {
                    await(groups.removeMember(cid, uidB));
                    assertTrue("B_REMOVED_ONLY_FROM_DEMO", members(scopedGroup()).equals(Arrays.asList(uidA)));
                    stage = "NONMEMBER_DENIED"; checkpoint("RUNNING");
                    expectCode(dbB.collection("conversations").document(cid).get(Source.SERVER), ErrorCode.PERMISSION_DENIED);
                    expectCode(dbB.collection("conversations").document(cid).collection("messages")
                            .document(mid(MessageType.IMAGE)).get(Source.SERVER), ErrorCode.PERMISSION_DENIED);
                    for (MessageType type : TYPES) {
                        // Fresh authorization, NOT reuse of a previously issued still-valid signed URL.
                        expectCode(storageB.download(cid, mid(type)), ErrorCode.PERMISSION_DENIED);
                    }
                    record.setProperty("NEG_NONMEMBER_FIRESTORE", "PASS");
                    record.setProperty("NEG_NONMEMBER_MEDIA", "PASS"); checkpoint("RUNNING");
                } finally {
                    stage = "RESTORE_PEER";
                    restorePeer(groups); // Also attempts recovery if a removal ACK was lost.
                    record.setProperty("PEER_REJOIN", "PASS"); checkpoint("RUNNING");
                }
                assertTrue("B_REJOIN_READ", await(dbB.collection("conversations").document(cid).get(Source.SERVER)).exists());
                assertMessagesScoped(); assertTrue("FINAL_COUNTER", Long.valueOf(5).equals(scopedGroup().getLong("nextSequence")));
                FirebaseUser currentDefault = configuredAuth.getCurrentUser();
                assertTrue("DEFAULT_SESSION_UNCHANGED", java.util.Objects.equals(defaultUid,
                        currentDefault == null ? null : currentDefault.getUid()));
                record.setProperty("DEFAULT_SESSION_UNCHANGED", "PASS");
                stage = "COMPLETE"; checkpoint("PASS");
            }
        } catch (Exception | AssertionError failure) {
            // Never attach the cause: SDK exceptions can contain URLs, phone numbers or transport details.
            String code = redactedCode(failure);
            if (!record.isEmpty()) {
                record.setProperty("ERROR", code);
                try { checkpoint("FAIL"); } catch (Exception ignored) { }
            }
            throw new AssertionError("TV4_MEDIA_" + stage + "_" + code);
        } finally {
            closeLocalSession(authB, dbB, appB); closeLocalSession(authA, dbA, appA);
        }
    }

    static FirebaseUser signIn(FirebaseAuth auth, String phone, String code) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicBoolean started = new AtomicBoolean();
        AtomicReference<Exception> error = new AtomicReference<>();
        auth.getFirebaseAuthSettings().setAppVerificationDisabledForTesting(true);
        auth.getFirebaseAuthSettings().setAutoRetrievedSmsCodeForPhoneNumber(phone, code);
        PhoneAuthProvider.verifyPhoneNumber(
                PhoneAuthOptions.newBuilder(auth).setPhoneNumber(phone).setTimeout(60L, TimeUnit.SECONDS)
                        .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                            private void finish(PhoneAuthCredential credential) {
                                if (!started.compareAndSet(false, true)) return;
                                auth.signInWithCredential(credential).addOnCompleteListener(result -> {
                                    if (!result.isSuccessful()) error.set(result.getException());
                                    done.countDown();
                                });
                            }
                            @Override public void onVerificationCompleted(PhoneAuthCredential credential) { finish(credential); }
                            @Override public void onCodeSent(String verificationId, PhoneAuthProvider.ForceResendingToken token) {
                                finish(PhoneAuthProvider.getCredential(verificationId, code));
                            }
                            @Override public void onVerificationFailed(FirebaseException failure) { error.set(failure); done.countDown(); }
                        }).build());
        assertTrue("TEST_SIGN_IN_DEADLINE", done.await(80, TimeUnit.SECONDS));
        if (error.get() != null) throw error.get();
        FirebaseUser user = auth.getCurrentUser();
        assertTrue("TEST_SIGN_IN_USER", user != null && phone.equals(user.getPhoneNumber()));
        return user;
    }

    private void initializeRecord(boolean resume) throws Exception {
        if (resume) {
            Properties previous = new Properties();
            try (InputStream in = context.openFileInput(RESULT_FILE); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                MediaFiles.copyBounded(in, out, 16 * 1024);
                previous.load(new ByteArrayInputStream(out.toByteArray()));
            }
            assertTrue("CHECKPOINT_FORMAT", "TV4_MEDIA_V1".equals(previous.getProperty("FORMAT")));
            assertTrue("CHECKPOINT_PROJECT", PROJECT.equals(previous.getProperty("PROJECT")));
            String group = previous.getProperty("GROUP_ID");
            assertTrue("CHECKPOINT_GROUP_ID", GroupInput.validId(group));
            assertTrue("CHECKPOINT_TITLE", demoTitle(group).equals(previous.getProperty("GROUP_TITLE")));
            assertTrue("CHECKPOINT_OWNER", hashString(uidA).equals(previous.getProperty("OWNER_SHA256")));
            assertTrue("CHECKPOINT_PEER", hashString(uidB).equals(previous.getProperty("PEER_SHA256")));
            // Keep ONLY validated identity/hash fields; re-run all outcome assertions on resume.
            // Even a tampered report cannot copy phone-like values, URLs or arbitrary fields forward.
            Properties validated = new Properties();
            validated.setProperty("FORMAT", "TV4_MEDIA_V1"); validated.setProperty("PROJECT", PROJECT);
            validated.setProperty("GROUP_ID", group); validated.setProperty("GROUP_TITLE", demoTitle(group));
            validated.setProperty("OWNER_SHA256", hashString(uidA)); validated.setProperty("PEER_SHA256", hashString(uidB));
            Set<String> unique = new HashSet<>();
            for (MessageType type : TYPES) {
                String messageId = previous.getProperty("MID_" + type.name());
                assertTrue("CHECKPOINT_MESSAGE_ID", ChatInput.isValidUuidV4(messageId) && unique.add(messageId));
                validated.setProperty("MID_" + type.name(), messageId);
                String hash = previous.getProperty("FIXTURE_SHA256_" + type.name());
                assertTrue("CHECKPOINT_FIXTURE_HASH", hash == null || hash.matches("[0-9a-f]{64}"));
                if (hash != null) validated.setProperty("FIXTURE_SHA256_" + type.name(), hash);
            }
            String created = previous.getProperty("CREATED_AT_MS");
            assertTrue("CHECKPOINT_CREATED_AT", created == null || created.matches("[0-9]{1,16}"));
            if (created != null) validated.setProperty("CREATED_AT_MS", created);
            validated.setProperty("CREATE_STATE", created == null ? "REQUESTED" : "CREATED");
            record.putAll(validated); cid = group; title = demoTitle(cid);
        } else {
            // No conversationId/groupId input is supported. Never select a group from a cloud list.
            cid = GroupInput.newId(); title = demoTitle(cid);
            record.setProperty("FORMAT", "TV4_MEDIA_V1"); record.setProperty("PROJECT", PROJECT);
            record.setProperty("GROUP_ID", cid); record.setProperty("GROUP_TITLE", title);
            record.setProperty("OWNER_SHA256", hashString(uidA)); record.setProperty("PEER_SHA256", hashString(uidB));
            record.setProperty("CREATE_STATE", "REQUESTED");
            for (MessageType type : TYPES) record.setProperty("MID_" + type.name(), UUID.randomUUID().toString());
        }
        record.remove("ERROR"); checkpoint("REQUESTED"); // IDs durably recorded BEFORE any group/media write.
    }

    private static String demoTitle(String group) { return "DEMO TV4 MEDIA " + group.substring(6); }
    private String mid(MessageType type) { return record.getProperty("MID_" + type.name()); }
    private Set<String> messageIds() {
        Set<String> ids = new HashSet<>(); for (MessageType type : TYPES) ids.add(mid(type)); return ids;
    }
    private Task<DocumentSnapshot> groupA() { return dbA.collection("conversations").document(cid).get(Source.SERVER); }
    private DocumentSnapshot scopedGroup() throws Exception {
        DocumentSnapshot snapshot = await(groupA()); assertScoped(snapshot); return snapshot;
    }
    private void assertScoped(DocumentSnapshot snapshot) {
        assertTrue("RECORDED_GROUP_ONLY", GroupInput.validId(cid) && cid.equals(record.getProperty("GROUP_ID"))
                && title.equals(demoTitle(cid)) && title.equals(record.getProperty("GROUP_TITLE"))
                && snapshot.exists() && cid.equals(snapshot.getId()) && "GROUP".equals(snapshot.getString("type"))
                && title.equals(snapshot.getString("title")) && uidA.equals(snapshot.getString("createdBy"))
                && uidA.equals(snapshot.getString("ownerId")) && snapshot.getTimestamp("createdAt") != null);
        List<?> members = members(snapshot);
        assertTrue("ONLY_DEMO_TEST_MEMBERS", members.equals(Arrays.asList(uidA, uidB)) || members.equals(Arrays.asList(uidA)));
        String created = record.getProperty("CREATED_AT_MS");
        assertTrue("RECORDED_CREATION_TIMESTAMP", created == null
                || created.equals(Long.toString(snapshot.getTimestamp("createdAt").toDate().getTime())));
    }
    private static List<?> members(DocumentSnapshot snapshot) {
        Object value = snapshot.get("memberIds"); assertTrue("MEMBERS_LIST", value instanceof List); return (List<?>) value;
    }
    private void assertMessagesScoped() throws Exception {
        QuerySnapshot snapshot = await(dbA.collection("conversations").document(cid).collection("messages").get(Source.SERVER));
        assertTrue("DEMO_MESSAGE_BOUND", snapshot.size() <= TYPES.length);
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            MessageType expected = null; long expectedSequence = -1;
            for (int i = 0; i < TYPES.length; i++) if (mid(TYPES[i]).equals(document.getId())) {
                expected = TYPES[i]; expectedSequence = i + 1L;
            }
            assertTrue("ONLY_RECORDED_MESSAGES", expected != null && uidA.equals(document.getString("senderId"))
                    && expected.name().equals(document.getString("type")));
            Message message = ChatMapper.messageFromDocument(cid, document);
            assertTrue("SCOPED_MESSAGE_SEQUENCE", message.getSequence() == expectedSequence
                    && message.getSequence() <= snapshot.size() && message.getText() == null);
            assertTrue("SCOPED_ATTACHMENT", MediaInput.validAttachment(cid, document.getId(), uidA, expected, message.getAttachment()));
        }
        assertTrue("SCOPED_MESSAGE_COUNTER", Long.valueOf(snapshot.size() + 1L).equals(scopedGroup().getLong("nextSequence")));
    }
    private void restorePeer(FirestoreGroupRepository groups) throws Exception {
        DocumentSnapshot snapshot = scopedGroup(); assertMessagesScoped();
        if (!members(snapshot).contains(uidB)) await(groups.addMember(cid, uidB));
        assertTrue("DEMO_PEER_RESTORED", members(scopedGroup()).equals(Arrays.asList(uidA, uidB)));
    }
    private File prepareOrResume(File original, MessageType type) throws Exception {
        File directory = MediaFiles.directory(context, uidA, cid, mid(type));
        File[] existing = directory.listFiles(); File prepared = null;
        if (existing != null) for (File candidate : existing) {
            // Crash leftovers are not queued files. Never replace a stable prepared file.
            if (candidate.getName().startsWith("copy-") && candidate.getName().endsWith(".part")) continue;
            assertTrue("ONE_PREPARED_FILE", prepared == null);
            prepared = MediaFiles.ownedFile(context, candidate.getCanonicalPath(), uidA, cid, mid(type));
        }
        if (prepared == null) {
            String path = await(MediaFiles.prepare(context, Uri.fromFile(original), type, uidA, cid, mid(type)));
            prepared = MediaFiles.ownedFile(context, path, uidA, cid, mid(type));
        }
        assertTrue("RESUME_EXACT_PREPARED_BYTES", Arrays.equals(readFile(original), readFile(prepared)));
        return prepared;
    }

    /** Real production transport, with an assertion-only gate, not a fake server or mock upload. */
    static final class AuditTransport implements MediaApi.Transport {
        final String cid, uploader;
        final Set<String> mids;
        final AtomicInteger puts = new AtomicInteger(), functions = new AtomicInteger();
        AuditTransport(String cid, String uploader, Set<String> mids) { this.cid = cid; this.uploader = uploader; this.mids = mids; }
        @Override public byte[] request(URI endpoint, String method, String bearer, String mime, byte[] json,
                File file, MediaApi.Session session) throws java.io.IOException, AppException {
            if (MediaApi.FUNCTION.equals(endpoint)) {
                assertTrue("FUNCTION_AUTH_ONLY", "POST".equals(method) && bearer != null && json != null && file == null);
                try {
                    JSONObject payload = new JSONObject(new String(json, StandardCharsets.UTF_8));
                    assertTrue("FUNCTION_SCOPE", cid.equals(payload.getString("conversationId"))
                            && mids.contains(payload.getString("messageId")));
                } catch (org.json.JSONException ignored) { throw new AssertionError("FUNCTION_PAYLOAD"); }
                functions.incrementAndGet();
            } else {
                assertTrue("STORAGE_NEVER_BEARER", bearer == null && "PUT".equals(method) && json == null && file != null);
                String match = null;
                for (String mid : mids) if (endpoint.getRawPath().equals("/storage/v1/object/upload/sign/"
                        + MediaInput.BUCKET + "/" + MediaInput.objectPath(cid, mid, uploader))) match = mid;
                assertTrue("UPLOAD_RECORDED_PATH", match != null);
                MediaApi.signedUrl(endpoint.toASCIIString(), cid, match, uploader, true);
                puts.incrementAndGet();
            }
            return MediaApi.https(endpoint, method, bearer, mime, json, file, session);
        }
    }

    private byte[] downloadSigned(String signed, String mid, Attachment attachment) throws Exception {
        return downloadSigned(signed, cid, mid, uidA, attachment);
    }

    static byte[] downloadSigned(String signed, String cid, String mid, String sender,
            Attachment attachment) throws Exception {
        // Production validators reject other origins, userinfo/ports/fragments and malformed token/path.
        URI uri = MediaApi.downloadUrl(signed, cid, mid);
        URI exact = MediaApi.signedUrl(signed, cid, mid, sender, false);
        assertTrue("DOWNLOAD_EXACT_ORIGIN_PATH", uri.equals(exact)
                && uri.getRawPath().equals("/storage/v1/object/sign/" + MediaInput.BUCKET + "/" + attachment.getObjectPath()));
        HttpsURLConnection connection = (HttpsURLConnection) uri.toURL().openConnection();
        ScheduledExecutorService deadlines = Executors.newSingleThreadScheduledExecutor();
        ScheduledFuture<?> deadline = deadlines.schedule(connection::disconnect, 45, TimeUnit.SECONDS);
        try {
            connection.setInstanceFollowRedirects(false); connection.setUseCaches(false);
            connection.setConnectTimeout(10_000); connection.setReadTimeout(15_000); connection.setRequestMethod("GET");
            // No Authorization, apikey, Cookie, Firebase/Supabase access token or credentials on this GET.
            assertTrue("DOWNLOAD_NO_BEARER_HEADER", connection.getRequestProperty("Authorization") == null
                    && connection.getRequestProperty("apikey") == null && connection.getRequestProperty("Cookie") == null);
            assertTrue("DOWNLOAD_200_NO_REDIRECT", connection.getResponseCode() == 200);
            long length = connection.getContentLengthLong();
            assertTrue("DOWNLOAD_LENGTH", length == -1 || length == attachment.getSizeBytes());
            try (InputStream in = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                MediaFiles.copyBounded(in, out, attachment.getSizeBytes());
                assertTrue("DOWNLOAD_EXACT_SIZE", out.size() == attachment.getSizeBytes()); return out.toByteArray();
            }
        } finally { deadline.cancel(false); connection.disconnect(); deadlines.shutdownNow(); }
    }

    private void checkpoint(String result) throws Exception {
        record.setProperty("RESULT", result); record.setProperty("STAGE", stage);
        File temp = new File(context.getFilesDir(), RESULT_FILE + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            record.store(out, "TV4 media demo: redacted assertions and stable IDs only"); out.getFD().sync();
        }
        assertTrue("CHECKPOINT_COMMIT", temp.renameTo(new File(context.getFilesDir(), RESULT_FILE)));
    }
    static <T> T await(Task<T> task) throws Exception { return Tasks.await(task, WAIT_SECONDS, TimeUnit.SECONDS); }
    private static void expectCode(Task<?> task, ErrorCode expected) throws Exception {
        try { await(task); throw new AssertionError("NEGATIVE_REQUEST_SUCCEEDED"); }
        catch (ExecutionException failure) { assertTrue("EXPECTED_DENIAL_CODE", expected.name().equals(redactedCode(failure))); }
    }
    static String redactedCode(Throwable failure) {
        Throwable cursor = failure;
        for (int depth = 0; cursor != null && depth < 10; depth++, cursor = cursor.getCause()) {
            if (cursor instanceof AppException) return ((AppException) cursor).getError().getCode().name();
            if (cursor instanceof FirebaseFirestoreException) return ((FirebaseFirestoreException) cursor).getCode().name();
            if (cursor instanceof FirebaseAuthException) {
                String code = ((FirebaseAuthException) cursor).getErrorCode();
                return code != null && code.matches("ERROR_[A-Z0-9_]{1,80}") ? code : "AUTH_ERROR";
            }
            if (cursor instanceof java.util.concurrent.TimeoutException) return "TIMEOUT";
            if (cursor instanceof InterruptedException) { Thread.currentThread().interrupt(); return "INTERRUPTED"; }
        }
        if (failure instanceof AssertionError) {
            String assertion = failure.getMessage();
            return assertion != null && assertion.matches("[A-Z][A-Z0-9_]{0,100}") ? assertion : "ASSERTION";
        }
        return "UNKNOWN";
    }
    static byte[] readFile(File file) throws Exception {
        assertTrue("FIXTURE_FILE_BOUND", file.isFile() && file.length() > 0 && file.length() <= MediaInput.VIDEO_LIMIT_BYTES);
        try (InputStream in = new FileInputStream(file); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            MediaFiles.copyBounded(in, out, MediaInput.VIDEO_LIMIT_BYTES); return out.toByteArray();
        }
    }
    private static String hashString(String value) throws Exception { return sha256(value.getBytes(StandardCharsets.UTF_8)); }
    static String sha256(byte[] bytes) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder text = new StringBuilder();
        for (byte b : hash) text.append(String.format(java.util.Locale.ROOT, "%02x", b & 255)); return text.toString();
    }
    static void closeLocalSession(FirebaseAuth auth, FirebaseFirestore db, FirebaseApp app) {
        try { if (auth != null) auth.signOut(); } catch (RuntimeException ignored) { }
        try { if (db != null) Tasks.await(db.terminate(), 10, TimeUnit.SECONDS); } catch (Exception ignored) { }
        try { if (app != null) app.delete(); } catch (RuntimeException ignored) { }
        // These are local SDK instances only. No cloud account, group, message or object is deleted.
    }
}
