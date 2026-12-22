package vn.edu.hcmute.group2.chatapp.ui.chat;

import static org.junit.Assert.assertEquals;

import java.util.Calendar;
import java.util.GregorianCalendar;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.domain.MessageMerger.DisplayMessage;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.ui.chat.MessageAdapter.SenderDisplay;

public class MessageAvatarTest {
    private static final long NOON =
            new GregorianCalendar(2026, Calendar.DECEMBER, 22, 12, 0).getTimeInMillis();

    private static DisplayMessage message(String sender, long time) {
        return DisplayMessage.fromServer(new Message(sender + time, "chat", sender,
                MessageType.TEXT, "Hi", null, 1, time));
    }

    @Test public void avatarMovesToLastIncomingMessageAsNewMessagesArrive() {
        DisplayMessage first = message("peer", NOON);
        DisplayMessage second = message("peer", NOON + 1000);
        assertEquals(SenderDisplay.AVATAR, SenderDisplay.forMessage(false, false, first, null));
        assertEquals(SenderDisplay.AVATAR_SPACE, SenderDisplay.forMessage(false, false, first, second));
        assertEquals(SenderDisplay.AVATAR, SenderDisplay.forMessage(false, false, second, null));
        assertEquals(SenderDisplay.AVATAR, SenderDisplay.forMessage(false, false, second,
                message("me", NOON + 2000)));
    }

    @Test public void sentAndGroupMessagesKeepTheirExistingPresentation() {
        assertEquals(SenderDisplay.NONE, SenderDisplay.forMessage(true, false, message("me", NOON), null));
        assertEquals(SenderDisplay.NONE, SenderDisplay.forMessage(true, true, message("me", NOON), null));
        assertEquals(SenderDisplay.GROUP_NAME, SenderDisplay.forMessage(false, true,
                message("peer", NOON), message("peer", NOON + 1000)));
    }

    @Test public void fiveMinuteGapStartsAnotherGroup() {
        DisplayMessage first = message("peer", NOON);
        assertEquals(SenderDisplay.AVATAR_SPACE, SenderDisplay.forMessage(false, false, first,
                message("peer", NOON + 299_999)));
        assertEquals(SenderDisplay.AVATAR, SenderDisplay.forMessage(false, false, first,
                message("peer", NOON + 300_000)));
    }

    @Test public void dateHeaderSeparatesMessagesEvenOneSecondApart() {
        long midnight = new GregorianCalendar(2026, Calendar.DECEMBER, 23).getTimeInMillis();
        assertEquals(SenderDisplay.AVATAR, SenderDisplay.forMessage(false, false,
                message("peer", midnight - 1000), message("peer", midnight)));
    }

    @Test public void sentBubblesJoinOnlyConsecutiveMessagesUnderFiveMinutes() {
        DisplayMessage first = message("me", NOON);
        org.junit.Assert.assertTrue(MessageAdapter.grouped(first, message("me", NOON + 299999)));
        org.junit.Assert.assertFalse(MessageAdapter.grouped(first, message("me", NOON + 300000)));
        org.junit.Assert.assertFalse(MessageAdapter.grouped(first, message("peer", NOON + 100)));
        org.junit.Assert.assertFalse(MessageAdapter.grouped(first, null));
    }

    @Test public void quotesAndRecallsStartFreshBubbles() {
        DisplayMessage first = message("peer", NOON);
        for (boolean recall : new boolean[]{false, true}) {
            DisplayMessage next = DisplayMessage.fromServer(new Message("b", "chat", "peer",
                    MessageType.TEXT, "text", null, 2, NOON + 4,
                    new vn.edu.hcmute.group2.chatapp.domain.model.MessageExtras("a", null, recall)));
            org.junit.Assert.assertFalse(MessageAdapter.grouped(first, next));
        }
    }
}
