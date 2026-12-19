package vn.edu.hcmute.group2.chatapp.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import vn.edu.hcmute.group2.chatapp.domain.GroupInput;

/** Immutable membership transition model. Never a substitute for server authorization. */
public final class GroupMembership {
    public static final int MAX_ADD_CONTENTION_RETRIES = 2;
    private final String ownerId;
    private final List<String> memberIds;

    public GroupMembership(String ownerId, List<String> members) {
        GroupInput.requireUid(ownerId);
        if (members == null || members.isEmpty() || members.size() > GroupInput.MAX_MEMBERS
                || !members.contains(ownerId) || new HashSet<>(members).size() != members.size())
            throw new IllegalArgumentException("Invalid group state");
        for (String uid : members) GroupInput.requireUid(uid);
        this.ownerId = ownerId;
        this.memberIds = Collections.unmodifiableList(new ArrayList<>(members));
    }
    public String getOwnerId() { return ownerId; }
    public List<String> getMemberIds() { return memberIds; }
    public void requireMember(String actor) throws AppException {
        if (!memberIds.contains(actor)) throw new AppException(ErrorCode.PERMISSION_DENIED);
    }
    public void requireOwner(String actor) throws AppException {
        requireMember(actor);
        if (!ownerId.equals(actor)) throw new AppException(ErrorCode.PERMISSION_DENIED);
    }
    public GroupMembership add(String actor, String peer) throws AppException {
        requireOwner(actor);
        requirePeer(peer);
        if (memberIds.contains(peer)) return this; // Idempotent retry.
        if (memberIds.size() >= GroupInput.MAX_MEMBERS) throw new AppException(ErrorCode.VALIDATION);
        List<String> updated = new ArrayList<>(memberIds); updated.add(peer);
        return new GroupMembership(ownerId, updated);
    }
    public GroupMembership remove(String actor, String peer) throws AppException {
        requireOwner(actor);
        requirePeer(peer);
        if (ownerId.equals(peer)) throw new AppException(ErrorCode.CONFLICT);
        if (!memberIds.contains(peer)) return this;
        List<String> updated = new ArrayList<>(memberIds); updated.remove(peer);
        return new GroupMembership(ownerId, updated);
    }
    public GroupMembership leave(String actor) throws AppException {
        requireMember(actor);
        if (ownerId.equals(actor)) throw new AppException(ErrorCode.CONFLICT);
        List<String> updated = new ArrayList<>(memberIds); updated.remove(actor);
        return new GroupMembership(ownerId, updated);
    }
    public GroupMembership transfer(String actor, String nextOwner) throws AppException {
        requireOwner(actor);
        requirePeer(nextOwner);
        if (!memberIds.contains(nextOwner)) throw new AppException(ErrorCode.VALIDATION);
        return ownerId.equals(nextOwner) ? this : new GroupMembership(nextOwner, memberIds);
    }
    /** A Rules error alone is never permission to retry; require evidence of concurrent change. */
    public static boolean canRetryAddAfterContention(ErrorCode code, int retries,
            List<String> observedMembers, GroupMembership latest, String actor, String peer) {
        if ((code != ErrorCode.PERMISSION_DENIED && code != ErrorCode.CONFLICT)
                || retries < 0 || retries >= MAX_ADD_CONTENTION_RETRIES
                || latest == null || observedMembers == null
                || observedMembers.equals(latest.memberIds)) return false;
        try {
            GroupInput.requireUid(actor); GroupInput.requireUid(peer);
            latest.requireOwner(actor);
        } catch (IllegalArgumentException | AppException e) { return false; }
        return latest.memberIds.contains(peer) || latest.memberIds.size() < GroupInput.MAX_MEMBERS;
    }
    private static void requirePeer(String peer) throws AppException {
        try { GroupInput.requireUid(peer); }
        catch (IllegalArgumentException e) { throw new AppException(ErrorCode.VALIDATION, e); }
    }
}
