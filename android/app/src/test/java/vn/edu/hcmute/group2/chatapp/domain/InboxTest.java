package vn.edu.hcmute.group2.chatapp.domain;

import static org.junit.Assert.assertEquals;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.domain.model.Conversation;
import vn.edu.hcmute.group2.chatapp.domain.model.ConversationType;
import vn.edu.hcmute.group2.chatapp.domain.model.MessagePreview;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

public class InboxTest {
    private static Conversation room(ConversationType type, String sender) {
        MessagePreview preview = sender == null ? null :
                new MessagePreview("msg", 1, sender, MessageType.TEXT, "hello", 1);
        return new Conversation("id", type, Arrays.asList("a", "b"), null, null, null,
                "a", 1, 1, 2, preview, 1);
    }

    @Test public void staysInRequestsEvenAfterReply() {
        for (String sender : Arrays.asList("a", "b")) {
            assertEquals(Inbox.STRANGERS, Inbox.classify(room(ConversationType.DIRECT, sender),
                    "b", Collections.emptySet()));
        }
    }

    @Test public void movesAfterAcceptanceAndHandlesLargeContactList() {
        Conversation conversation = room(ConversationType.DIRECT, "a");
        Set<String> contacts = new HashSet<>();
        for (int i = 0; i < 40; i++) contacts.add("person" + i);
        assertEquals(Inbox.STRANGERS, Inbox.classify(conversation, "b", contacts));
        contacts.add("a");
        assertEquals(Inbox.MAIN, Inbox.classify(conversation, "b", contacts));
        assertEquals(Inbox.MAIN, Inbox.classify(conversation, "a", Collections.singleton("b")));
    }

    @Test public void noFlashBeforeContactsAndNoCrossAccountRows() {
        Conversation conversation = room(ConversationType.DIRECT, "a");
        assertEquals(Inbox.HIDDEN, Inbox.classify(conversation, "b", null));
        assertEquals(Inbox.HIDDEN, Inbox.classify(conversation, "c", Collections.singleton("a")));
    }

    @Test public void unfriendKeepsHistoryInRequestsOnBothSides() {
        Conversation chat = room(ConversationType.DIRECT, "b");
        for (String uid : chat.getMemberIds()) {
            Set<String> contacts = new HashSet<>(Collections.singleton(chat.peerUidFor(uid)));
            assertEquals(Inbox.MAIN, Inbox.classify(chat, uid, contacts));
            contacts.clear();
            assertEquals(Inbox.STRANGERS, Inbox.classify(chat, uid, contacts));
            assertEquals("hello", chat.getLastMessage().getText());
            contacts.add(chat.peerUidFor(uid));
            assertEquals(Inbox.MAIN, Inbox.classify(chat, uid, contacts));
        }
    }

    @Test public void groupRemainsInMain() {
        assertEquals(Inbox.MAIN, Inbox.classify(room(ConversationType.GROUP, "a"), "b", null));
    }

    @Test public void openingEmptyRoomIsNotAMessageRequest() {
        assertEquals(Inbox.HIDDEN, Inbox.classify(room(ConversationType.DIRECT, null),
                "b", Collections.emptySet()));
    }
}
