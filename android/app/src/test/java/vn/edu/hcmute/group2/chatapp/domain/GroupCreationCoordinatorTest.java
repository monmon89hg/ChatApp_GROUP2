package vn.edu.hcmute.group2.chatapp.domain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class GroupCreationCoordinatorTest {
    private static final String ID = "group_12345678-1234-4234-8234-123456789abc";
    private static final List<String> MEMBERS = Arrays.asList("owner", "a", "b", "c", "d");

    private static class Harness implements GroupCreationCoordinator.Backend, GroupCreationCoordinator.Listener {
        final List<String> calls = new ArrayList<>();
        final List<String> events = new ArrayList<>();
        GroupCreationState checkpoint;
        GroupCreationCoordinator.Result<String> createResult;
        GroupCreationCoordinator.Result<Void> addResult;
        int failures;
        Harness(GroupCreationState checkpoint) { this.checkpoint = checkpoint; }
        @Override public void create(String id, String title, List<String> initial,
                GroupCreationCoordinator.Result<String> result) {
            assertEquals(checkpoint.getId(), id); // Must already be persisted before dispatch.
            assertEquals("Title", title);
            assertEquals(Arrays.asList("owner", "a"), initial);
            assertFalse(checkpoint.isCreated());
            calls.add("create:" + id); events.add("create"); createResult = result;
        }
        @Override public void add(String id, String peer, GroupCreationCoordinator.Result<Void> result) {
            assertEquals(checkpoint.getId(), id);
            assertTrue(checkpoint.isCreated());
            assertEquals(checkpoint.getPending().get(0), peer);
            calls.add("add:" + peer); events.add("add:" + peer); addResult = result;
        }
        @Override public void changed(GroupCreationState state, boolean running) {
            checkpoint = state; events.add("save:" + state.getConfirmedCount() + ":" + running);
        }
        @Override public void failed(Exception error) { assertNotNull(error); failures++; }
        GroupCreationCoordinator coordinator() { return new GroupCreationCoordinator(checkpoint, this, this); }
    }
    private static Harness start() {
        return new Harness(GroupCreationState.start(ID, "owner", " Title ", MEMBERS));
    }
    private static GroupCreationState roundTrip(GroupCreationState state) {
        return GroupCreationState.restore(state.getId(), state.getOwner(), state.getTitle(),
                new ArrayList<>(state.getMembers()), state.isCreated(), new ArrayList<>(state.getPending()));
    }

    @Test public void persistsIdBeforeExactTwoCreateThenAddsSequentially() {
        Harness h = start(); GroupCreationCoordinator coordinator = h.coordinator();
        coordinator.resume(); coordinator.resume(); // Rotation / duplicate tap cannot dispatch twice.
        assertEquals(Arrays.asList("create:" + ID), h.calls);
        assertEquals(Arrays.asList("save:0:true", "create"), h.events);
        h.createResult.success(ID);
        assertEquals(Arrays.asList("create:" + ID, "add:b"), h.calls);
        h.addResult.success(null);
        assertEquals(Arrays.asList("create:" + ID, "add:b", "add:c"), h.calls);
        h.addResult.success(null); h.addResult.success(null);
        assertTrue(h.checkpoint.isComplete()); assertEquals(5, h.checkpoint.getConfirmedCount());
        assertFalse(coordinator.isRunning()); assertEquals(0, h.failures);
        assertEquals(Arrays.asList("create:" + ID, "add:b", "add:c", "add:d"), h.calls);
        coordinator.resume(); assertEquals(4, h.calls.size());
    }
    @Test public void failureStopsAndRetryOnlyAddsFailedAndUnattemptedPeople() {
        Harness h = start(); GroupCreationCoordinator coordinator = h.coordinator(); coordinator.resume();
        h.createResult.success(ID); h.addResult.success(null);
        h.addResult.failure(new Exception("c failed"));
        assertFalse(coordinator.isRunning()); assertTrue(h.checkpoint.isCreated());
        assertEquals(ID, h.checkpoint.getId()); assertEquals(Arrays.asList("c", "d"), h.checkpoint.getPending());
        assertEquals(3, h.checkpoint.getConfirmedCount()); assertEquals(1, h.failures);
        coordinator.resume(); h.addResult.success(null); h.addResult.success(null);
        assertTrue(h.checkpoint.isComplete());
        assertEquals(Arrays.asList("create:" + ID, "add:b", "add:c", "add:c", "add:d"), h.calls);
    }
    @Test public void lostCreateAckRetriesSameIdAndExactSameRequest() {
        Harness h = start(); GroupCreationCoordinator coordinator = h.coordinator(); coordinator.resume();
        h.createResult.failure(new Exception("server ACK lost"));
        assertFalse(h.checkpoint.isCreated()); assertFalse(coordinator.isRunning());
        assertEquals(Arrays.asList("b", "c", "d"), h.checkpoint.getPending());
        coordinator.resume(); assertEquals(Arrays.asList("create:" + ID, "create:" + ID), h.calls);
        h.createResult.success(ID); h.addResult.success(null); h.addResult.success(null); h.addResult.success(null);
        assertTrue(h.checkpoint.isComplete()); assertEquals(ID, h.checkpoint.getId());
    }
    @Test public void restoreAfterPartialFailureContinuesWithoutCreateOrAcknowledgedMembers() {
        Harness first = start(); GroupCreationCoordinator coordinator = first.coordinator(); coordinator.resume();
        first.createResult.success(ID); first.addResult.success(null);
        first.addResult.failure(new Exception("process stopped")); coordinator.cancel();
        Harness restored = new Harness(roundTrip(first.checkpoint));
        GroupCreationCoordinator resumed = restored.coordinator(); resumed.resume();
        restored.addResult.success(null); restored.addResult.success(null);
        assertEquals(Arrays.asList("add:c", "add:d"), restored.calls);
        assertTrue(restored.checkpoint.isComplete()); assertEquals(ID, restored.checkpoint.getId());
    }
    @Test public void restoreInterruptedCreateKeepsStableId() {
        Harness first = start(); GroupCreationCoordinator coordinator = first.coordinator(); coordinator.resume();
        coordinator.cancel();
        Harness restored = new Harness(roundTrip(first.checkpoint)); restored.coordinator().resume();
        assertEquals(Arrays.asList("create:" + ID), restored.calls);
        first.createResult.success(ID); assertEquals(1, first.calls.size()); // Old callback suppressed.
    }
    @Test public void interruptedAdditionCanRetrySamePeerAfterLostAck() {
        Harness first = start(); GroupCreationCoordinator coordinator = first.coordinator(); coordinator.resume();
        first.createResult.success(ID); coordinator.cancel(); // b may have committed; no ACK checkpoint.
        Harness restored = new Harness(roundTrip(first.checkpoint)); restored.coordinator().resume();
        assertEquals(Arrays.asList("add:b"), restored.calls);
        restored.addResult.success(null); restored.addResult.success(null); restored.addResult.success(null);
        assertTrue(restored.checkpoint.isComplete());
    }
    @Test public void cancelledAuthGenerationSuppressesSuccessAndFailureCallbacks() {
        Harness h = start(); GroupCreationCoordinator coordinator = h.coordinator(); coordinator.resume();
        GroupCreationCoordinator.Result<String> old = h.createResult;
        int eventCount = h.events.size(); coordinator.cancel();
        old.success(ID); old.failure(new Exception("old auth"));
        assertEquals(eventCount, h.events.size()); assertEquals(0, h.failures); assertFalse(h.checkpoint.isCreated());
        coordinator.resume(); old.success(ID); assertFalse(h.checkpoint.isCreated());
        h.createResult.success(ID); assertTrue(h.checkpoint.isCreated());
    }
    @Test public void duplicateAndStaleOperationCallbacksCannotSkipPendingMembers() {
        Harness h = start(); GroupCreationCoordinator coordinator = h.coordinator(); coordinator.resume();
        GroupCreationCoordinator.Result<String> create = h.createResult;
        create.success(ID); create.success(ID); assertEquals(2, h.calls.size());
        GroupCreationCoordinator.Result<Void> b = h.addResult;
        b.success(null); b.success(null); b.failure(new Exception("late"));
        assertEquals(Arrays.asList("c", "d"), h.checkpoint.getPending()); assertEquals(3, h.calls.size());
        assertEquals(0, h.failures);
    }
    @Test public void unexpectedReturnedIdDoesNotProceedOrReplaceSavedId() {
        Harness h = start(); GroupCreationCoordinator coordinator = h.coordinator(); coordinator.resume();
        h.createResult.success(GroupInput.newId());
        assertEquals(ID, h.checkpoint.getId()); assertFalse(h.checkpoint.isCreated());
        assertEquals(1, h.calls.size()); assertEquals(1, h.failures); assertFalse(coordinator.isRunning());
    }
    @Test public void twoPersonGroupCompletesWithoutAddAndRestoredCompleteDoesNothing() {
        Harness h = new Harness(GroupCreationState.start(ID, "owner", "Title", Arrays.asList("owner", "a")));
        GroupCreationCoordinator coordinator = h.coordinator(); coordinator.resume(); h.createResult.success(ID);
        assertTrue(h.checkpoint.isComplete()); assertEquals(1, h.calls.size());
        Harness restored = new Harness(roundTrip(h.checkpoint)); restored.coordinator().resume();
        assertTrue(restored.calls.isEmpty());
    }
    @Test public void synchronousBackendExceptionRetainsCheckpointForRetry() {
        Harness h = start();
        GroupCreationCoordinator.Backend backend = new GroupCreationCoordinator.Backend() {
            @Override public void create(String id, String title, List<String> initial,
                    GroupCreationCoordinator.Result<String> result) { throw new IllegalStateException("offline"); }
            @Override public void add(String id, String peer, GroupCreationCoordinator.Result<Void> result) {
                fail("Must not add before create");
            }
        };
        GroupCreationCoordinator coordinator = new GroupCreationCoordinator(h.checkpoint, backend, h);
        coordinator.resume(); assertFalse(coordinator.isRunning()); assertEquals(1, h.failures);
        assertEquals(ID, h.checkpoint.getId()); assertFalse(h.checkpoint.isCreated());
    }
    @Test public void maximumTwentyMembersUsesOneCreateAndEighteenOrderedAdds() {
        List<String> members = new ArrayList<>(Arrays.asList("owner", "a"));
        for (int i = 2; i < 20; i++) members.add("peer" + i);
        Harness h = new Harness(GroupCreationState.start(ID, "owner", "Title", members));
        GroupCreationCoordinator coordinator = h.coordinator(); coordinator.resume(); h.createResult.success(ID);
        for (int i = 2; i < 20; i++) {
            assertEquals("add:peer" + i, h.calls.get(h.calls.size() - 1));
            h.addResult.success(null);
        }
        assertEquals(19, h.calls.size()); assertEquals(20, h.checkpoint.getConfirmedCount());
        assertTrue(h.checkpoint.isComplete()); assertFalse(coordinator.isRunning());
    }
    @Test public void firstAdditionFailureKeepsTheCreatedPairAndAllRemainingPending() {
        Harness h = start(); GroupCreationCoordinator coordinator = h.coordinator(); coordinator.resume();
        h.createResult.success(ID); h.addResult.failure(new Exception("b failed"));
        assertTrue(h.checkpoint.isCreated()); assertEquals(2, h.checkpoint.getConfirmedCount());
        assertEquals(Arrays.asList("b", "c", "d"), h.checkpoint.getPending());
        coordinator.resume();
        assertEquals(Arrays.asList("create:" + ID, "add:b", "add:b"), h.calls);
    }
    @Test public void checkpointsRejectSkippedOutOfOrderOrForgedProgressAndAreImmutable() {
        GroupCreationState state = GroupCreationState.start(ID, "owner", "Title", MEMBERS);
        assertThrows(IllegalArgumentException.class, () -> state.added("b"));
        GroupCreationState created = state.created(ID);
        assertThrows(IllegalArgumentException.class, () -> created.added("c"));
        assertThrows(UnsupportedOperationException.class, () -> state.getMembers().clear());
        assertThrows(UnsupportedOperationException.class, () -> state.getPending().clear());
        assertThrows(IllegalArgumentException.class, () -> GroupCreationState.restore(ID, "owner", "Title", MEMBERS,
                true, Arrays.asList("b", "d")));
        assertThrows(IllegalArgumentException.class, () -> GroupCreationState.restore(ID, "owner", "Title", MEMBERS,
                false, Arrays.asList("c", "d")));
        assertThrows(IllegalArgumentException.class, () -> GroupCreationState.start("bad", "owner", "Title", MEMBERS));
        assertThrows(IllegalArgumentException.class, () -> GroupCreationState.start(ID, "missing", "Title", MEMBERS));
        assertThrows(IllegalArgumentException.class, () -> GroupCreationState.start(ID, "owner", "Title", GroupInputTest.members(21)));
    }
}
