package vn.edu.hcmute.group2.chatapp.domain;

import java.util.List;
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

    /** Builds a valid single-line group title from selected member names when the user leaves it blank. */
    public static String defaultTitle(List<String> names, String fallback) {
        StringBuilder joined = new StringBuilder();
        if (names != null) {
            for (String raw : names) {
                if (raw == null) continue;
                String clean = raw.replace('\r', ' ').replace('\n', ' ').trim();
                if (clean.isEmpty()) continue;
                if (joined.length() > 0) joined.append(", ");
                joined.append(clean);
            }
        }
        String candidate = joined.length() > 0 ? joined.toString()
                : (fallback == null ? "" : fallback.replace('\r', ' ').replace('\n', ' ').trim());
        if (candidate.isEmpty()) candidate = "Group";
        if (candidate.codePointCount(0, candidate.length()) > GroupInput.MAX_TITLE_LENGTH) {
            int end = candidate.offsetByCodePoints(0, GroupInput.MAX_TITLE_LENGTH - 1);
            candidate = candidate.substring(0, end).trim() + "…";
        }
        return GroupInput.title(candidate);
    }
}
