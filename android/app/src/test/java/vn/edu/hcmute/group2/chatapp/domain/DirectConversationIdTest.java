package vn.edu.hcmute.group2.chatapp.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DirectConversationIdTest {

    @Test
    public void sameIdRegardlessOfUidOrder() {
        String id1 = DirectConversationId.of("uid_alice", "uid_bob");
        String id2 = DirectConversationId.of("uid_bob", "uid_alice");
        assertEquals(id1, id2);
        assertTrue(id1.startsWith("dm_"));
        assertEquals(3 + 64, id1.length());
        assertTrue(id1.substring(3).matches("[0-9a-f]{64}"));
    }

    @Test
    public void differentPairsProduceDifferentIds() {
        String ab = DirectConversationId.of("uid_a", "uid_b");
        String ac = DirectConversationId.of("uid_a", "uid_c");
        assertNotEquals(ab, ac);
    }

    @Test
    public void escapesJsonCharactersConsistently() {
        String id1 = DirectConversationId.of("a\"b", "c\\d");
        String id2 = DirectConversationId.of("c\\d", "a\"b");
        assertEquals(id1, id2);
        assertEquals("\"a\\\"b\"", DirectConversationId.jsonString("a\"b"));
        assertEquals("\"c\\\\d\"", DirectConversationId.jsonString("c\\d"));
    }

    @Test
    public void rejectsSelfChatAndInvalidUids() {
        assertThrows(IllegalArgumentException.class, () -> DirectConversationId.of("uid_1", "uid_1"));
        assertThrows(IllegalArgumentException.class, () -> DirectConversationId.of("", "uid_2"));
        assertThrows(IllegalArgumentException.class, () -> DirectConversationId.of("uid/1", "uid_2"));
    }
}
