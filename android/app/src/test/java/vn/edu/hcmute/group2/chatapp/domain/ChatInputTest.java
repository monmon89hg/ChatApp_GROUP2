package vn.edu.hcmute.group2.chatapp.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ChatInputTest {

    @Test
    public void normalizesAndValidatesMessageText() {
        assertEquals("Xin chào", ChatInput.normalizeMessageText("  Xin chào \n "));
        assertTrue(ChatInput.isValidMessageText("hello"));
        assertFalse(ChatInput.isValidMessageText("   \t\n "));
        assertFalse(ChatInput.isValidMessageText(null));
    }

    @Test
    public void enforcesMaxLength2000() {
        StringBuilder max = new StringBuilder();
        for (int i = 0; i < ChatInput.MAX_TEXT_LENGTH; i++) {
            max.append('a');
        }
        assertTrue(ChatInput.isValidMessageText(max.toString()));
        max.append('b');
        assertFalse(ChatInput.isValidMessageText(max.toString()));
        assertThrows(IllegalArgumentException.class, () -> ChatInput.normalizeMessageText(max.toString()));
    }

    @Test
    public void generatesValidLowercaseUuidV4() {
        String id = ChatInput.newMessageId();
        assertTrue(ChatInput.isValidUuidV4(id));
        assertFalse(ChatInput.isValidUuidV4(id.toUpperCase(java.util.Locale.ROOT)));
        assertFalse(ChatInput.isValidUuidV4("not-a-uuid"));
    }
}
