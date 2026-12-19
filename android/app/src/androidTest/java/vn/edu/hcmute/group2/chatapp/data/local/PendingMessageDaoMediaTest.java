package vn.edu.hcmute.group2.chatapp.data.local;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class PendingMessageDaoMediaTest {
    private ChatDatabase db;
    private PendingMessageDao dao;
    @Before public void setup() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ChatDatabase.class)
                .allowMainThreadQueries().build();
        dao = db.pendingMessageDao();
    }
    @After public void close() { db.close(); }
    private PendingMessageEntity row(String uid) {
        return new PendingMessageEntity(uid, "cid", "mid", "IMAGE", null, null,
                "/private/picture.jpg", "QUEUED", 1, 0, null);
    }
    @Test public void attachmentIsOnlyPersistedWhileSendingAndNeverOverwritesCancel() {
        dao.insert(row("alice"));
        assertEquals(0, dao.updateAttachment("alice", "cid", "mid", "confirmed"));
        assertEquals(1, dao.claim("alice", "cid", "mid"));
        assertEquals(0, dao.claim("alice", "cid", "mid"));
        assertEquals(1, dao.updateAttachment("alice", "cid", "mid", "confirmed"));
        assertEquals("confirmed", dao.getById("alice", "cid", "mid").attachmentJson);
        dao.cancel("alice", "cid", "mid");
        assertEquals(0, dao.updateAttachment("alice", "cid", "mid", "late"));
        dao.updateStatus("alice", "cid", "mid", "QUEUED", 2, "NETWORK");
        dao.resetInterruptedSending("alice");
        assertEquals(0, dao.retry("alice", "cid", "mid"));
        assertEquals("CANCELLED", dao.getById("alice", "cid", "mid").state);
        assertTrue(dao.listQueuedForUser("alice").isEmpty());
    }
    @Test public void rowsAreAccountScopedAndDuplicateInsertCannotEraseUpload() {
        dao.insert(row("alice")); dao.insert(row("bob"));
        assertEquals(1, dao.claim("alice", "cid", "mid"));
        dao.updateAttachment("alice", "cid", "mid", "confirmed");
        assertEquals(-1, dao.insert(row("alice")));
        assertEquals("confirmed", dao.getById("alice", "cid", "mid").attachmentJson);
        assertNull(dao.getById("bob", "cid", "mid").attachmentJson);
        assertEquals("QUEUED", dao.getById("bob", "cid", "mid").state);
        dao.cancel("alice", "cid", "mid");
        assertEquals(1, dao.listQueuedForUser("bob").size());
    }
    @Test public void interruptedUploadKeepsConfirmedMetadataForSameIdRetry() {
        dao.insert(row("alice")); dao.claim("alice", "cid", "mid");
        dao.updateAttachment("alice", "cid", "mid", "confirmed");
        dao.resetInterruptedSending("alice");
        PendingMessageEntity resumed = dao.getById("alice", "cid", "mid");
        assertEquals("QUEUED", resumed.state);
        assertEquals("confirmed", resumed.attachmentJson);
        assertEquals(1, resumed.attemptCount);
    }
}
