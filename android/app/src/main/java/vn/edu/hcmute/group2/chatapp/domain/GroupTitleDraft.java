package vn.edu.hcmute.group2.chatapp.domain;

import java.util.Objects;

/** Pure title reconciliation: remote snapshots refresh untouched forms, never a deliberate draft. */
public final class GroupTitleDraft {
    private GroupTitleDraft() {}
    public static boolean hasChanges(String draft, String server, boolean edited) {
        return edited && !Objects.equals(draft, server);
    }
    public static String afterSnapshot(String draft, String server, boolean edited) {
        return hasChanges(draft, server, edited) ? draft : server;
    }
}
