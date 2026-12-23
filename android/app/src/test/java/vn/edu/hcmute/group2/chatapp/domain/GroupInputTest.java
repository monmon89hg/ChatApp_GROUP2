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
    @Test public void exactTwoCreationDeduplicatesCopiesAndPlacesOwnerFirst() {
        List<String> input = new ArrayList<>(Arrays.asList("peer", "owner", "peer", "owner"));
        List<String> members = GroupInput.initialMembers("owner", input);
        assertEquals(Arrays.asList("owner", "peer"), members);
        input.clear(); assertEquals(2, members.size());
    }
    @Test public void creationRejectsAnythingOtherThanOwnerAndOneDistinctPeer() {
        assertThrows(IllegalArgumentException.class, () -> GroupInput.initialMembers("owner", null));
        assertThrows(IllegalArgumentException.class, () -> GroupInput.initialMembers("owner", Arrays.asList("peer", "other")));
        assertThrows(IllegalArgumentException.class, () -> GroupInput.initialMembers("owner", Arrays.asList("owner", "owner")));
        assertThrows(IllegalArgumentException.class, () -> GroupInput.initialMembers("owner", members(3)));
        assertThrows(IllegalArgumentException.class, () -> GroupInput.initialMembers("owner", members(20)));
    }
    @Test public void fullSelectionDeduplicatesBeforeCheckingTwentyAndPreservesPeerOrder() {
        List<String> twenty = members(20); twenty.addAll(members(20));
        assertEquals(members(20), GroupInput.selectedMembers("owner", twenty));
        assertEquals(Arrays.asList("owner", "b", "a"),
                GroupInput.selectedMembers("owner", Arrays.asList("b", "owner", "a", "b")));
        assertThrows(IllegalArgumentException.class, () -> GroupInput.selectedMembers("owner", members(21)));
        assertThrows(IllegalArgumentException.class, () -> GroupInput.selectedMembers("owner", Arrays.asList("owner")));
        assertThrows(IllegalArgumentException.class, () -> GroupInput.selectedMembers("owner", Arrays.asList("a", "b")));
    }
    @Test public void rejectsInvalidOwnerAndMemberIdsIncludingRulesUidLimit() {
        for (String invalid : Arrays.asList(null, "", " ", ".", "..", "x/y", " peer", repeat("a", 129))) {
            assertThrows(IllegalArgumentException.class,
                    () -> GroupInput.initialMembers("owner", Arrays.asList("owner", invalid)));
            assertThrows(IllegalArgumentException.class,
                    () -> GroupInput.initialMembers(invalid, Arrays.asList(invalid, "peer")));
        }
        GroupInput.requireUid(repeat("a", 128));
    }
    @Test public void sameRequestRecoveryAllowsAppendedMembersButNotChangedIdentity() {
        List<String> initial = Arrays.asList("owner", "a");
        List<String> existing = Arrays.asList("owner", "a", "b");
        assertTrue(GroupInput.matchesCreatedGroup("GROUP", "owner", "owner", "Title", initial, "owner", "Title", initial));
        assertTrue(GroupInput.matchesCreatedGroup("GROUP", "owner", "owner", "Title", existing, "owner", "Title", initial));
        assertFalse(GroupInput.matchesCreatedGroup("DIRECT", "owner", "owner", "Title", existing, "owner", "Title", initial));
        assertFalse(GroupInput.matchesCreatedGroup("GROUP", "other", "owner", "Title", existing, "owner", "Title", initial));
        assertFalse(GroupInput.matchesCreatedGroup("GROUP", "owner", "other", "Title", existing, "owner", "Title", initial));
        assertFalse(GroupInput.matchesCreatedGroup("GROUP", "owner", "owner", "Changed", existing, "owner", "Title", initial));
        assertFalse(GroupInput.matchesCreatedGroup("GROUP", "owner", "owner", "Title", Arrays.asList("owner", "b"), "owner", "Title", initial));
        assertFalse(GroupInput.matchesCreatedGroup("GROUP", "owner", "owner", "Title", null, "owner", "Title", initial));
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
