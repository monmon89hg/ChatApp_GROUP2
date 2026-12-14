package vn.edu.hcmute.group2.chatapp.domain;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class GroupInputTest {
    @Test public void trimsAndLimitsTitle() {
        assertEquals("Nhóm học", GroupInput.title("  Nhóm học  "));
        assertFalse(GroupInput.validTitle(null));
        assertFalse(GroupInput.validTitle(" \t "));
        assertFalse(GroupInput.validTitle("two\nlines"));
        assertFalse(GroupInput.validTitle("two\rlines"));
        String max = repeat("a", 60);
        assertTrue(GroupInput.validTitle(max));
        assertFalse(GroupInput.validTitle(max + "a"));
    }
    @Test public void titleCountsUnicodeCodePoints() {
        assertTrue(GroupInput.validTitle(repeat("😀", 60)));
        assertFalse(GroupInput.validTitle(repeat("😀", 61)));
    }
    @Test public void deduplicatesBeforeCheckingLimitsAndCopiesInput() {
        List<String> input = new ArrayList<>(Arrays.asList("owner", "peer", "peer", "owner"));
        List<String> members = GroupInput.initialMembers("owner", input);
        assertEquals(Arrays.asList("owner", "peer"), members);
        input.clear(); assertEquals(2, members.size());
        List<String> twenty = members(20); twenty.addAll(members(20));
        assertEquals(20, GroupInput.initialMembers("owner", twenty).size());
    }
    @Test public void requiresOwnerAndTwoToTwentyDistinctMembers() {
        assertThrows(IllegalArgumentException.class, () -> GroupInput.initialMembers("owner", null));
        assertThrows(IllegalArgumentException.class, () -> GroupInput.initialMembers("owner", Arrays.asList("peer", "other")));
        assertThrows(IllegalArgumentException.class, () -> GroupInput.initialMembers("owner", Arrays.asList("owner", "owner")));
        assertThrows(IllegalArgumentException.class, () -> GroupInput.initialMembers("owner", members(21)));
        assertEquals(20, GroupInput.initialMembers("owner", members(20)).size());
    }
    @Test public void rejectsInvalidMemberIds() {
        for (String invalid : Arrays.asList(null, "", " ", ".", "..", "x/y", " peer"))
            assertThrows(IllegalArgumentException.class,
                    () -> GroupInput.initialMembers("owner", Arrays.asList("owner", invalid)));
    }
    @Test public void generatesDistinctGroupUuidV4Ids() {
        String id = GroupInput.newId();
        assertTrue(GroupInput.validId(id));
        assertNotEquals(id, GroupInput.newId());
        assertFalse(GroupInput.validId(null));
        assertFalse(GroupInput.validId("group_"));
        assertFalse(GroupInput.validId("dm_" + id.substring(6)));
        assertFalse(GroupInput.validId(id.toUpperCase(java.util.Locale.ROOT)));
    }
    static List<String> members(int count) {
        List<String> members = new ArrayList<>(); members.add("owner");
        for (int i = 1; i < count; i++) members.add("peer" + i);
        return members;
    }
    private static String repeat(String value, int count) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }
}
