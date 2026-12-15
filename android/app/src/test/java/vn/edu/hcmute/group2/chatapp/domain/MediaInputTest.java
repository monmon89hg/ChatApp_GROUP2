package vn.edu.hcmute.group2.chatapp.domain;

import org.junit.Test;
import static org.junit.Assert.*;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

public final class MediaInputTest {
    private static final String CID = "group_12345678-1234-4abc-8abc-123456789012";
    private static final String MID = "12345678-1234-4abc-8abc-123456789012";
    private static final String UID = "firebaseUid";
    private Attachment attachment(String provider, String path, String mime, long size, Long duration, Long width, Long height) {
        return new Attachment(provider, "chat-media", path, "test.bin", mime, size, duration, width, height);
    }
    private String path() { return MediaInput.objectPath(CID, MID, UID); }

    @Test public void deterministicPathAndSegments() {
        assertEquals(CID + "/" + MID + "/" + UID + "/" + MID, path());
        assertFalse(MediaInput.validIds(CID, MID.toUpperCase(), UID));
        for (String invalid : new String[]{"..", "uid/x", "uid%2Fx", "uid?token=secret", "", "a b"})
            assertFalse(MediaInput.validIds(CID, MID, invalid));
    }
    @Test public void rejectsFakeProviderBucketPathTextAndNull() {
        Attachment a = attachment("SUPABASE", path(), "application/pdf", 100, null, null, null);
        assertTrue(MediaInput.validAttachment(CID, MID, UID, MessageType.FILE, a));
        assertFalse(MediaInput.validAttachment(CID, MID, UID, MessageType.TEXT, a));
        assertFalse(MediaInput.validAttachment(CID, MID, UID, MessageType.FILE, null));
        assertFalse(MediaInput.validAttachment(CID, MID, UID, MessageType.FILE,
                attachment("FAKE", path(), "application/pdf", 100, null, null, null)));
        assertFalse(MediaInput.validAttachment(CID, MID, UID, MessageType.FILE,
                attachment("SUPABASE", path() + "x", "application/pdf", 100, null, null, null)));
        assertFalse(MediaInput.validAttachment(CID, MID, UID, MessageType.FILE,
                new Attachment("SUPABASE", "public", path(), "x.pdf", "application/pdf", 100, null, null, null)));
    }
    @Test public void exactSizeBoundaries() {
        assertEquals(5 * 1024 * 1024, MediaInput.IMAGE_LIMIT_BYTES);
        assertEquals(20 * 1024 * 1024, MediaInput.VIDEO_LIMIT_BYTES);
        assertEquals(5 * 1024 * 1024, MediaInput.AUDIO_LIMIT_BYTES);
        assertEquals(10 * 1024 * 1024, MediaInput.FILE_LIMIT_BYTES);
        for (long size : new long[]{0, -1, MediaInput.FILE_LIMIT_BYTES + 1L})
            assertFalse(MediaInput.validAttachment(CID, MID, UID, MessageType.FILE,
                    attachment("SUPABASE", path(), "text/plain", size, null, null, null)));
        assertTrue(MediaInput.validAttachment(CID, MID, UID, MessageType.FILE,
                attachment("SUPABASE", path(), "application/zip", MediaInput.FILE_LIMIT_BYTES, null, null, null)));
    }
    @Test public void mimeAndMetadataAreTypeSpecific() {
        assertTrue(MediaInput.validAttachment(CID, MID, UID, MessageType.IMAGE,
                attachment("SUPABASE", path(), "image/webp", 10, null, 100L, 100L)));
        assertFalse(MediaInput.validAttachment(CID, MID, UID, MessageType.IMAGE,
                attachment("SUPABASE", path(), "image/gif", 10, null, 100L, 100L)));
        assertFalse(MediaInput.validAttachment(CID, MID, UID, MessageType.IMAGE,
                attachment("SUPABASE", path(), "image/png", 10, null, null, null)));
        assertFalse(MediaInput.validAttachment(CID, MID, UID, MessageType.IMAGE,
                attachment("SUPABASE", path(), "image/png", 10, null, Long.MAX_VALUE, Long.MAX_VALUE)));
        assertTrue(MediaInput.validAttachment(CID, MID, UID, MessageType.VIDEO,
                attachment("SUPABASE", path(), "video/mp4", 10, 1000L, 100L, 100L)));
        assertFalse(MediaInput.validAttachment(CID, MID, UID, MessageType.FILE,
                attachment("SUPABASE", path(), "text/plain", 10, 1000L, null, null)));
    }
    @Test public void audioHasSixtySecondMaximum() {
        assertTrue(MediaInput.validAttachment(CID, MID, UID, MessageType.AUDIO,
                attachment("SUPABASE", path(), "audio/mp4", 10, 60_000L, null, null)));
        for (Long duration : new Long[]{null, 0L, -1L, 60_001L})
            assertFalse(MediaInput.validAttachment(CID, MID, UID, MessageType.AUDIO,
                    attachment("SUPABASE", path(), "audio/mp4", 10, duration, null, null)));
        assertFalse(MediaInput.supportedMime(MessageType.AUDIO, "audio/mpeg"));
    }
    @Test public void filenamesCannotContainUrlsOrTraversal() {
        for (String name : new String[]{"../x.pdf", "x..pdf", "https://secret", "a/b", ".hidden", "", "x\n.pdf"})
            assertFalse(MediaInput.validFileName(name));
        assertTrue(MediaInput.validFileName("attachment_1.pdf"));
    }
    @Test public void retryEqualityIncludesEveryMetadataField() {
        Attachment a = attachment("SUPABASE", path(), "audio/mp4", 100, 1000L, null, null);
        assertTrue(MediaInput.attachmentsEqual(a, attachment("SUPABASE", path(), "audio/mp4", 100, 1000L, null, null)));
        assertFalse(MediaInput.attachmentsEqual(a, attachment("SUPABASE", path(), "audio/mp4", 101, 1000L, null, null)));
        assertFalse(MediaInput.attachmentsEqual(a, attachment("SUPABASE", path(), "audio/mp4", 100, 1001L, null, null)));
        assertFalse(MediaInput.attachmentsEqual(a, attachment("SUPABASE", path(), "audio/mp4", 100, 1000L, 1L, null)));
        assertFalse(MediaInput.attachmentsEqual(a, attachment("FAKE", path(), "audio/mp4", 100, 1000L, null, null)));
        assertFalse(MediaInput.attachmentsEqual(a, null));
        assertTrue(MediaInput.attachmentsEqual(null, null));
    }
}
