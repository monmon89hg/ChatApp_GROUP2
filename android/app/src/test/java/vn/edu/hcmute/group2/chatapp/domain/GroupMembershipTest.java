package vn.edu.hcmute.group2.chatapp.domain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.GroupMembership;
import static org.junit.Assert.*;

public class GroupMembershipTest {
    private static GroupMembership group() { return new GroupMembership("owner", Arrays.asList("owner", "a", "b")); }
    private interface Work { void run() throws AppException; }
    private static void error(ErrorCode code, Work work) {
        AppException failure = assertThrows(AppException.class, work::run);
        assertEquals(code, failure.getError().getCode());
    }
    @Test public void validatesOwnerMembershipUniqueUidsAndMaximum() {
        assertThrows(IllegalArgumentException.class, () -> new GroupMembership(null, Arrays.asList("a")));
        assertThrows(IllegalArgumentException.class, () -> new GroupMembership("owner", null));
        assertThrows(IllegalArgumentException.class, () -> new GroupMembership("owner", Collections.emptyList()));
        assertThrows(IllegalArgumentException.class, () -> new GroupMembership("owner", Arrays.asList("a", "b")));
        assertThrows(IllegalArgumentException.class, () -> new GroupMembership("owner", Arrays.asList("owner", "a", "a")));
        assertThrows(IllegalArgumentException.class, () -> new GroupMembership("owner", Arrays.asList("owner", "bad/uid")));
        assertThrows(IllegalArgumentException.class, () -> new GroupMembership("owner", GroupInputTest.members(21)));
        assertEquals(1, new GroupMembership("owner", Arrays.asList("owner")).getMemberIds().size());
    }
    @Test public void appendIsOrderedImmutableAndIdempotentIncludingAtCapacity() throws Exception {
        List<String> input = new ArrayList<>(Arrays.asList("owner", "a"));
        GroupMembership before = new GroupMembership("owner", input); input.clear();
        GroupMembership after = before.add("owner", "b");
        assertEquals(Arrays.asList("owner", "a", "b"), after.getMemberIds());
        assertEquals(Arrays.asList("owner", "a"), before.getMemberIds());
        assertSame(after, after.add("owner", "b")); assertSame(after, after.add("owner", "owner"));
        assertThrows(UnsupportedOperationException.class, () -> after.getMemberIds().clear());
        GroupMembership full = new GroupMembership("owner", GroupInputTest.members(20));
        assertSame(full, full.add("owner", "peer1"));
        error(ErrorCode.VALIDATION, () -> full.add("owner", "extra"));
    }
    @Test public void onlyOwnerCanAddRemoveOrTransferAndOutsidersCannotSelfJoin() {
        GroupMembership group = group();
        error(ErrorCode.PERMISSION_DENIED, () -> group.add("a", "c"));
        error(ErrorCode.PERMISSION_DENIED, () -> group.add("outsider", "outsider"));
        error(ErrorCode.PERMISSION_DENIED, () -> group.remove("a", "b"));
        error(ErrorCode.PERMISSION_DENIED, () -> group.transfer("a", "b"));
        error(ErrorCode.PERMISSION_DENIED, () -> group.requireMember("outsider"));
        error(ErrorCode.PERMISSION_DENIED, () -> group.requireOwner("a"));
    }
    @Test public void ownerCannotBeRemovedOrLeaveWithoutTransfer() throws Exception {
        GroupMembership group = group();
        error(ErrorCode.CONFLICT, () -> group.remove("owner", "owner"));
        error(ErrorCode.CONFLICT, () -> group.leave("owner"));
        assertEquals(Arrays.asList("owner", "b"), group.leave("a").getMemberIds());
        error(ErrorCode.PERMISSION_DENIED, () -> group.leave("outsider"));
        error(ErrorCode.CONFLICT, () -> new GroupMembership("owner", Arrays.asList("owner")).leave("owner"));
    }
    @Test public void transferRequiresExistingMemberThenOldOwnerMayLeave() throws Exception {
        GroupMembership group = group();
        error(ErrorCode.VALIDATION, () -> group.transfer("owner", "outsider"));
        assertSame(group, group.transfer("owner", "owner"));
        GroupMembership transferred = group.transfer("owner", "a");
        assertEquals("a", transferred.getOwnerId()); assertEquals(group.getMemberIds(), transferred.getMemberIds());
        GroupMembership left = transferred.leave("owner");
        assertEquals("a", left.getOwnerId()); assertEquals(Arrays.asList("a", "b"), left.getMemberIds());
    }
    @Test public void removalIsOneMemberAndMissingPeerIsIdempotent() throws Exception {
        GroupMembership group = group();
        assertSame(group, group.remove("owner", "missing"));
        GroupMembership after = group.remove("owner", "a");
        assertEquals(Arrays.asList("owner", "b"), after.getMemberIds());
        assertSame(after, after.remove("owner", "a"));
    }
    @Test public void contentionRetryRequiresChangedServerMembershipAndCurrentOwner() {
        List<String> observed = Arrays.asList("owner", "a");
        GroupMembership latest = group();
        assertTrue(GroupMembership.canRetryAddAfterContention(ErrorCode.PERMISSION_DENIED, 0,
                observed, latest, "owner", "c"));
        assertTrue(GroupMembership.canRetryAddAfterContention(ErrorCode.CONFLICT, 1,
                observed, latest, "owner", "c"));
        assertFalse(GroupMembership.canRetryAddAfterContention(ErrorCode.PERMISSION_DENIED, 0,
                latest.getMemberIds(), latest, "owner", "c"));
        assertFalse(GroupMembership.canRetryAddAfterContention(ErrorCode.PERMISSION_DENIED, 0,
                observed, new GroupMembership("a", latest.getMemberIds()), "owner", "c"));
        assertFalse(GroupMembership.canRetryAddAfterContention(ErrorCode.PERMISSION_DENIED, 0,
                observed, latest, "outsider", "c"));
        assertFalse(GroupMembership.canRetryAddAfterContention(ErrorCode.PERMISSION_DENIED, 0,
                observed, new GroupMembership("a", Arrays.asList("a", "b")), "owner", "c"));
    }
    @Test public void contentionRecoveryNeverRetriesInvalidCapacityOrUnrelatedErrorsAndIsBounded() {
        List<String> observed = Arrays.asList("owner", "a");
        GroupMembership full = new GroupMembership("owner", GroupInputTest.members(20));
        assertFalse(GroupMembership.canRetryAddAfterContention(ErrorCode.PERMISSION_DENIED, 0,
                observed, full, "owner", "extra"));
        assertTrue(GroupMembership.canRetryAddAfterContention(ErrorCode.PERMISSION_DENIED, 0,
                observed, full, "owner", "peer1")); // Same peer already added: safe transaction no-op.
        for (ErrorCode code : Arrays.asList(ErrorCode.NETWORK, ErrorCode.VALIDATION,
                ErrorCode.QUOTA, ErrorCode.UNAUTHENTICATED, ErrorCode.NOT_FOUND, ErrorCode.UNKNOWN))
            assertFalse(GroupMembership.canRetryAddAfterContention(code, 0, observed, group(), "owner", "c"));
        assertFalse(GroupMembership.canRetryAddAfterContention(ErrorCode.CONFLICT,
                GroupMembership.MAX_ADD_CONTENTION_RETRIES, observed, group(), "owner", "c"));
        assertFalse(GroupMembership.canRetryAddAfterContention(ErrorCode.CONFLICT, -1,
                observed, group(), "owner", "c"));
        assertFalse(GroupMembership.canRetryAddAfterContention(ErrorCode.CONFLICT, 0,
                observed, group(), "owner", "bad/uid"));
        assertFalse(GroupMembership.canRetryAddAfterContention(ErrorCode.CONFLICT, 0,
                null, group(), "owner", "c"));
        assertFalse(GroupMembership.canRetryAddAfterContention(ErrorCode.CONFLICT, 0,
                observed, null, "owner", "c"));
    }
    @Test public void invalidPeerIdsAreValidationFailures() {
        for (String invalid : Arrays.asList(null, "", " ", "bad/uid", " peer")) {
            error(ErrorCode.VALIDATION, () -> group().add("owner", invalid));
            error(ErrorCode.VALIDATION, () -> group().remove("owner", invalid));
            error(ErrorCode.VALIDATION, () -> group().transfer("owner", invalid));
        }
    }
}
