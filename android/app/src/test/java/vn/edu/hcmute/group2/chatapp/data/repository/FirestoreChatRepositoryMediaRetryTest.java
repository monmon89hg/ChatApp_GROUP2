package vn.edu.hcmute.group2.chatapp.data.repository;

import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public final class FirestoreChatRepositoryMediaRetryTest {
    private Map<String, Object> metadata() {
        Map<String, Object> map = new HashMap<>();
        map.put("provider", "SUPABASE"); map.put("bucket", "chat-media");
        map.put("objectPath", "cid/mid/uid/mid"); map.put("fileName", "audio.m4a");
        map.put("mimeType", "audio/mp4"); map.put("sizeBytes", 100L);
        map.put("durationMs", 1000L); map.put("width", null); map.put("height", null);
        return map;
    }
    @Test public void exactAttachmentCanRetryWithoutDuplicate() {
        assertTrue(FirestoreChatRepository.sameAttachmentMap(metadata(), metadata()));
        assertTrue(FirestoreChatRepository.sameAttachmentMap(null, null));
    }
    @Test public void changedAttachmentOrMalformedPayloadIsConflict() {
        for (String field : metadata().keySet()) {
            Map<String, Object> altered = metadata();
            altered.put(field, "changed");
            assertFalse(field, FirestoreChatRepository.sameAttachmentMap(metadata(), altered));
        }
        assertFalse(FirestoreChatRepository.sameAttachmentMap(metadata(), null));
        assertFalse(FirestoreChatRepository.sameAttachmentMap(null, metadata()));
        assertFalse(FirestoreChatRepository.sameAttachmentMap(metadata(), "fake attachment"));
    }
}
