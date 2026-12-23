package vn.edu.hcmute.group2.chatapp.domain;

import static org.junit.Assert.*;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageExtras;

public class SocialTest {
    @Test public void contactCodesOnlyOpenAnotherProfile() {
        assertEquals("member_2", ContactCode.parse(ContactCode.encode("member_2"), "me"));
        assertNull(ContactCode.parse(ContactCode.encode("me"), "me"));
        assertNull(ContactCode.parse("chatapp:contact:v1:../users/foo", "me"));
        assertNull(ContactCode.parse("https://example.org", "me"));
        assertNull(ContactCode.parse(null, "me"));
    }

    @Test public void staleStatusAndFutureClockDoNotShowOnline() {
        assertTrue(LiveStatus.online(500000, 499000, true));
        assertFalse(LiveStatus.online(500000, 300000, true));
        assertFalse(LiveStatus.online(500000, 499999, false));
        assertFalse(LiveStatus.online(500000, 600000, true));
        assertTrue(LiveStatus.typing(12000, 9000));
        assertFalse(LiveStatus.typing(15000, 9000));
    }

    @Test public void countReactionsAndClearWhenRecalled() {
        Map<String, String> m = new HashMap<>();
        m.put("a", "❤️");
        m.put("b", "❤️");
        m.put("c", "😂");
        m.put("d", "unknown");
        MessageExtras normal = new MessageExtras("reply", m, false);
        assertEquals("❤️ 2  😂", normal.summary());
        MessageExtras removed = new MessageExtras("reply", m, true);
        assertTrue(removed.reactions.isEmpty());
        assertNull(removed.replyTo);
    }
}
