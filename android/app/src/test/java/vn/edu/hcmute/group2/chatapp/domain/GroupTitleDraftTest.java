package vn.edu.hcmute.group2.chatapp.domain;

import static org.junit.Assert.*;
import org.junit.Test;

public final class GroupTitleDraftTest {
    @Test public void initialSnapshotPopulatesUntouchedForm() {
        assertEquals("Server", GroupTitleDraft.afterSnapshot("", "Server", false));
        assertFalse(GroupTitleDraft.hasChanges("Server", "Server", false));
    }
    @Test public void remoteRenameRefreshesUntouchedForm() {
        assertEquals("New", GroupTitleDraft.afterSnapshot("Old", "New", false));
    }
    @Test public void remoteRenameDoesNotClobberDraft() {
        assertEquals("Mine", GroupTitleDraft.afterSnapshot("Mine", "New", true));
        assertTrue(GroupTitleDraft.hasChanges("Mine", "New", true));
    }
    @Test public void clearingTitleIsStillADeliberateDraft() {
        assertEquals("", GroupTitleDraft.afterSnapshot("", "Server", true));
        assertTrue(GroupTitleDraft.hasChanges("", "Server", true));
    }
    @Test public void serverAcknowledgementClearsDirtyState() {
        assertEquals("Mine", GroupTitleDraft.afterSnapshot("Mine", "Mine", true));
        assertFalse(GroupTitleDraft.hasChanges("Mine", "Mine", true));
    }
    @Test public void returningToOriginalTitleIsNotAChange() {
        assertFalse(GroupTitleDraft.hasChanges("Original", "Original", true));
        assertEquals("Remote", GroupTitleDraft.afterSnapshot("Original", "Remote", false));
    }
    @Test public void untouchedRestoredValueDoesNotEnableSave() {
        assertFalse(GroupTitleDraft.hasChanges("Old", "New", false));
    }
}
