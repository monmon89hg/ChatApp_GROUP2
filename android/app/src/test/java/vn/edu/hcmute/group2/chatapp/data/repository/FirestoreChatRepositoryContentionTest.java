package vn.edu.hcmute.group2.chatapp.data.repository;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;

public class FirestoreChatRepositoryContentionTest {

    @Test
    public void retriesPermissionDeniedOnlyWhenMemberAndSequenceAdvanced() {
        assertTrue(FirestoreChatRepository.shouldRetryAfterSequenceContention(
                ErrorCode.PERMISSION_DENIED, 1L, true, 2L, 0));
        assertTrue(FirestoreChatRepository.shouldRetryAfterSequenceContention(
                ErrorCode.CONFLICT, 5L, true, 7L, 2));
    }

    @Test
    public void neverRetriesGenuinePermissionDeniedOrUnchangedSequence() {
        // Rejected before writing (e.g. outsider failed transaction.get)
        assertFalse(FirestoreChatRepository.shouldRetryAfterSequenceContention(
                ErrorCode.PERMISSION_DENIED, -1L, true, 2L, 0));
        // User lost membership concurrently
        assertFalse(FirestoreChatRepository.shouldRetryAfterSequenceContention(
                ErrorCode.PERMISSION_DENIED, 1L, false, 2L, 0));
        // Sequence did not advance: rules rejected payload or unsupported conversation type
        assertFalse(FirestoreChatRepository.shouldRetryAfterSequenceContention(
                ErrorCode.PERMISSION_DENIED, 3L, true, 3L, 0));
        assertFalse(FirestoreChatRepository.shouldRetryAfterSequenceContention(
                ErrorCode.PERMISSION_DENIED, 3L, true, null, 0));
    }

    @Test
    public void respectsMaxRetryBoundAndNonContentionErrors() {
        assertFalse(FirestoreChatRepository.shouldRetryAfterSequenceContention(
                ErrorCode.PERMISSION_DENIED, 1L, true, 2L,
                FirestoreChatRepository.MAX_SEND_CONTENTION_RETRIES));
        assertFalse(FirestoreChatRepository.shouldRetryAfterSequenceContention(
                ErrorCode.VALIDATION, 1L, true, 2L, 0));
        assertFalse(FirestoreChatRepository.shouldRetryAfterSequenceContention(
                ErrorCode.UNAUTHENTICATED, 1L, true, 2L, 0));
        assertFalse(FirestoreChatRepository.shouldRetryAfterSequenceContention(
                ErrorCode.NETWORK, 1L, true, 2L, 0));
    }

    @Test
    public void validatesDirectConversationForConcurrentOpen() {
        assertTrue(FirestoreChatRepository.isValidDirectConversation(
                "DIRECT", Arrays.asList("alice", "bob"), "alice", "bob"));
        assertFalse(FirestoreChatRepository.isValidDirectConversation(
                "GROUP", Arrays.asList("alice", "bob"), "alice", "bob"));
        assertFalse(FirestoreChatRepository.isValidDirectConversation(
                "DIRECT", Arrays.asList("alice", "mallory"), "alice", "bob"));
        assertFalse(FirestoreChatRepository.isValidDirectConversation(
                "DIRECT", Collections.singletonList("alice"), "alice", "bob"));
    }
}
