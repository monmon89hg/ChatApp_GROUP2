package vn.edu.hcmute.group2.chatapp.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Small immutable, serializable-by-fields creation checkpoint; contains no tokens or profiles. */
public final class GroupCreationState {
    private final String id, owner, title;
    private final List<String> members, pending;
    private final boolean created;

    public static GroupCreationState start(String id, String owner, String title, List<String> members) {
        List<String> selected = GroupInput.selectedMembers(owner, members);
        return new GroupCreationState(id, owner, title, selected, false,
                selected.subList(2, selected.size()));
    }

    public static GroupCreationState restore(String id, String owner, String title,
            List<String> members, boolean created, List<String> pending) {
        return new GroupCreationState(id, owner, title, members, created, pending);
    }

    private GroupCreationState(String id, String owner, String title, List<String> members,
            boolean created, List<String> pending) {
        if (!GroupInput.validId(id)) throw new IllegalArgumentException("Invalid group ID");
        List<String> selected = GroupInput.selectedMembers(owner, members);
        if (!selected.equals(members) || pending == null || pending.size() > selected.size() - 2
                || !pending.equals(selected.subList(selected.size() - pending.size(), selected.size()))
                || (!created && pending.size() != selected.size() - 2))
            throw new IllegalArgumentException("Invalid creation checkpoint");
        this.id = id; this.owner = owner; this.title = GroupInput.title(title);
        this.members = Collections.unmodifiableList(new ArrayList<>(selected));
        this.pending = Collections.unmodifiableList(new ArrayList<>(pending));
        this.created = created;
    }

    public String getId() { return id; }
    public String getOwner() { return owner; }
    public String getTitle() { return title; }
    public List<String> getMembers() { return members; }
    public List<String> getInitialMembers() { return members.subList(0, 2); }
    public List<String> getPending() { return pending; }
    public boolean isCreated() { return created; }
    public boolean isComplete() { return created && pending.isEmpty(); }
    public int getConfirmedCount() { return created ? members.size() - pending.size() : 0; }

    public GroupCreationState created(String acknowledgedId) {
        if (!id.equals(acknowledgedId)) throw new IllegalArgumentException("Unexpected creation ID");
        return new GroupCreationState(id, owner, title, members, true, pending);
    }

    public GroupCreationState added(String uid) {
        if (!created || pending.isEmpty() || !pending.get(0).equals(uid))
            throw new IllegalArgumentException("Out-of-order addition");
        return new GroupCreationState(id, owner, title, members, true, pending.subList(1, pending.size()));
    }
}
