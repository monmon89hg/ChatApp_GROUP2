package vn.edu.hcmute.group2.chatapp.domain;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public final class GroupTitleDraftTest {
    @Test public void defaultTitleJoinsSelectedNamesAndStripsLineBreaks() {
        assertEquals("An, Bình", GroupTitleDraft.defaultTitle(Arrays.asList("An", "Bình\n"), "Nhóm mới"));
    }

    @Test public void defaultTitleTruncatesToMaxLength() {
        String title = GroupTitleDraft.defaultTitle(
                Arrays.asList("Nguyen Van A", "Tran Thi B", "Le Van C", "Pham Thi D", "Hoang Van E", "Vu Thi F"),
                "Nhóm mới");
        assertTrue(GroupInput.validTitle(title));
        assertTrue(title.codePointCount(0, title.length()) <= GroupInput.MAX_TITLE_LENGTH);
        assertTrue(title.endsWith("…"));
    }

    @Test public void defaultTitleUsesFallbackWhenNamesEmpty() {
        assertEquals("Nhóm mới", GroupTitleDraft.defaultTitle(Collections.emptyList(), "Nhóm mới"));
    }
}
