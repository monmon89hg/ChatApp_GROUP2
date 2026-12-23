package vn.edu.hcmute.group2.chatapp.data.media;

import static org.junit.Assert.*;
import android.net.Uri;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import java.io.File;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.*;
import vn.edu.hcmute.group2.chatapp.data.local.*;
import vn.edu.hcmute.group2.chatapp.domain.model.*;
import vn.edu.hcmute.group2.chatapp.domain.repository.MediaStorage;

/** Opt in with a local signed-in group. No cloud storage or microphone. */
public class LocalMediaQueueTest {
    @Test public void oversizedSelectionIsReportedWithoutRemovingSource() throws Exception {
        org.junit.Assume.assumeTrue(BuildConfig.USE_LOCAL_EMULATORS);
        ChatApplication app = ApplicationProvider.getApplicationContext();
        File original = File.createTempFile("large", ".png", app.getCacheDir());
        String cid = "group_" + UUID.randomUUID();
        String mid = UUID.randomUUID().toString();
        try {
            try (java.io.RandomAccessFile file = new java.io.RandomAccessFile(original, "rw")) {
                file.setLength(vn.edu.hcmute.group2.chatapp.domain.MediaInput.IMAGE_LIMIT_BYTES + 1L);
            }
            try {
                Tasks.await(MediaFiles.prepare(app, Uri.fromFile(original), MessageType.IMAGE,
                        "alice", cid, mid), 10, TimeUnit.SECONDS);
                fail("oversized file was accepted");
            } catch (ExecutionException e) {
                assertTrue(e.getCause().getCause() instanceof MediaFiles.TooLarge);
            }
            assertTrue(original.exists());
            assertFalse(MediaFiles.directory(app, "alice", cid, mid).exists());
        } finally {
            original.delete();
        }
    }

    @Test public void cancelPreservesOriginalAndRetryableCopy() throws Exception {
        org.junit.Assume.assumeTrue(BuildConfig.USE_LOCAL_EMULATORS);
        ChatApplication app = ApplicationProvider.getApplicationContext();
        String cid = "group_" + UUID.randomUUID();
        String mid = UUID.randomUUID().toString();
        File source = File.createTempFile("source", ".txt", app.getCacheDir());
        Files.write(source.toPath(), "local fixture".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String path = Tasks.await(MediaFiles.prepare(app, Uri.fromFile(source), MessageType.FILE,
                "alice", cid, mid), 10, TimeUnit.SECONDS);
        ChatDatabase db = Room.inMemoryDatabaseBuilder(app, ChatDatabase.class).build();
        OutboxManager queue = new OutboxManager(db, app.chats(), null, app);
        try {
            db.pendingMessageDao().insert(new PendingMessageEntity("alice", cid, mid, "FILE",
                    null, null, path, "FAILED", 1, 1, "NETWORK"));
            queue.discardSelection("alice", cid, mid, path);
            String second = UUID.randomUUID().toString();
            String preview = Tasks.await(MediaFiles.prepare(app, Uri.fromFile(source), MessageType.FILE,
                    "alice", cid, second), 10, TimeUnit.SECONDS);
            queue.discardSelection("alice", cid, second, preview);
            awaitDeleted(preview);
            assertTrue(new File(path).isFile());
            queue.cancel("alice", cid, mid);
            awaitDeleted(path);
            assertEquals("CANCELLED", db.pendingMessageDao().getById("alice", cid, mid).state);
            assertTrue(source.isFile());
        } finally {
            db.close();
            source.delete();
        }
    }

    private static void awaitDeleted(String path) throws InterruptedException {
        File file = new File(path);
        for (int n = 0; n < 100 && file.exists(); n++) Thread.sleep(50);
        assertFalse(file.exists());
    }

    @Test public void sendGeneratedCopies() throws Exception {
        String cid = androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("localGroup");
        org.junit.Assume.assumeTrue(BuildConfig.USE_LOCAL_EMULATORS && cid != null);
        ChatApplication app = ApplicationProvider.getApplicationContext();
        assertEquals("demo-chatapp-group2", app.auth().getApp().getOptions().getProjectId());
        String uid = app.auth().getCurrentUser().getUid();
        File dir = new File(app.getCacheDir(), "fixture-" + UUID.randomUUID());
        Tv4SyntheticMediaFixtures.ensure(dir);
        ChatDatabase db = Room.inMemoryDatabaseBuilder(app, ChatDatabase.class).build();
        MediaStorage storage = new MediaStorage() {
            public Task<Attachment> upload(String group, String mid, MessageType type, String path) {
                try {
                    File copy = MediaFiles.ownedFile(app, path, uid, group, mid);
                    File object = new File(dir, mid);
                    Files.copy(copy.toPath(), object.toPath());
                    return Tasks.forResult(MediaFiles.inspect(object, type, uid, group, mid, copy.getName()));
                } catch (Exception e) { return Tasks.forException(e); }
            }
            public Task<String> download(String group, String mid) {
                throw new UnsupportedOperationException();
            }
        };
        OutboxManager queue = new OutboxManager(db, app.chats(), storage, app);
        BlockingQueue<Message> sent = new LinkedBlockingQueue<>();
        queue.addSentListener(sent::offer);
        queue.onSessionChanged(uid);
        try {
            for (MessageType type : new MessageType[]{MessageType.IMAGE, MessageType.VIDEO,
                    MessageType.AUDIO, MessageType.FILE}) {
                File source = new File(dir, Tv4SyntheticMediaFixtures.name(type));
                String id = UUID.randomUUID().toString();
                String copy = Tasks.await(MediaFiles.prepare(app, Uri.fromFile(source), type, uid, cid, id),
                        20, TimeUnit.SECONDS);
                MediaFiles.discard(app, source.getPath(), uid, cid, id);
                MediaFiles.discard(app, copy, "other", cid, id);
                assertTrue(source.exists() && new File(copy).exists());
                Tasks.await(queue.enqueueMedia(uid, cid, id, type, copy), 10, TimeUnit.SECONDS);
                Message message = sent.poll(20, TimeUnit.SECONDS);
                assertNotNull(type.name(), message);
                assertEquals(id, message.getId());
                assertEquals(type, message.getType());
                assertFalse(new File(copy).exists());
                assertArrayEquals(Files.readAllBytes(source.toPath()), Files.readAllBytes(new File(dir,id).toPath()));
            }
        } finally {
            queue.onSessionChanged(null);
            db.close();
            File[] files = dir.listFiles();
            if (files != null) for (File file : files) file.delete();
            dir.delete();
        }
    }
}
