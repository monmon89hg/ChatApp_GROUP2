package vn.edu.hcmute.group2.chatapp.domain;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.domain.model.PendingMessage;
import vn.edu.hcmute.group2.chatapp.domain.model.SendState;

public class MessageMergerTest {

    @Test
    public void mergesPagesAndDeduplicatesByIdInSequenceOrder() {
        Message m1 = new Message("id-1", "c1", "u1", MessageType.TEXT, "one", null, 1, 100);
        Message m2 = new Message("id-2", "c1", "u2", MessageType.TEXT, "two", null, 2, 200);
        Message m3 = new Message("id-3", "c1", "u1", MessageType.TEXT, "three", null, 3, 300);

        List<Message> merged = MessageMerger.mergeServerMessages(
                Arrays.asList(m2, m3),
                Arrays.asList(m1, m2));

        assertEquals(3, merged.size());
        assertEquals("id-1", merged.get(0).getId());
        assertEquals("id-2", merged.get(1).getId());
        assertEquals("id-3", merged.get(2).getId());
    }

    @Test
    public void deduplicatesConfirmedPendingMessageByMessageId() {
        Message confirmed = new Message("msg-1", "c1", "u1", MessageType.TEXT, "hi", null, 5, 500);
        PendingMessage dup = new PendingMessage(
                "u1", "c1", "msg-1", MessageType.TEXT, "hi", null, null,
                SendState.SENDING, 490, 1, null);
        PendingMessage failed = new PendingMessage(
                "u1", "c1", "msg-2", MessageType.TEXT, "retry me", null, null,
                SendState.FAILED, 600, 1, ErrorCode.NETWORK);
        PendingMessage cancelled = new PendingMessage(
                "u1", "c1", "msg-3", MessageType.TEXT, "drop", null, null,
                SendState.CANCELLED, 700, 1, null);

        List<MessageMerger.DisplayMessage> timeline = MessageMerger.mergeTimeline(
                Collections.singletonList(confirmed),
                Arrays.asList(dup, failed, cancelled));

        assertEquals(2, timeline.size());
        assertEquals("msg-1", timeline.get(0).getId());
        assertEquals(SendState.SENT, timeline.get(0).getSendState());
        assertEquals("msg-2", timeline.get(1).getId());
        assertEquals(SendState.FAILED, timeline.get(1).getSendState());
    }
}
