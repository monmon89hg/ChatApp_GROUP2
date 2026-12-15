package vn.edu.hcmute.group2.chatapp.domain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Pure v1 validation shared by UI and repository; server Rules must also enforce it. */
public final class GroupInput {
    public static final int MAX_TITLE_LENGTH = 60;
    public static final int MAX_MEMBERS = 20;
    private GroupInput() {}

    public static String title(String raw) {
        if (raw == null) throw new IllegalArgumentException("Missing title");
        String value = raw.trim();
        int length = value.codePointCount(0, value.length());
        if (length < 1 || length > MAX_TITLE_LENGTH || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0) throw new IllegalArgumentException("Invalid title");
        return value;
    }

    public static boolean validTitle(String raw) {
        try { title(raw); return true; } catch (IllegalArgumentException e) { return false; }
    }

    public static void requireUid(String uid) {
        if (!ChatInput.isValidDocId(uid) || !uid.equals(uid.trim()) || uid.length() > 128)
            throw new IllegalArgumentException("Invalid UID");
    }

    /** Exact-two repository creation input, after deduplication. Never truncates silently. */
    public static List<String> initialMembers(String owner, List<String> input) {
        List<String> members = selectedMembers(owner, input);
        if (members.size() != 2) throw new IllegalArgumentException("Creation requires exactly two UIDs");
        return members;
    }

    /** Full UI selection, preserving the selected peers' order and placing owner first. */
    public static List<String> selectedMembers(String owner, List<String> input) {
        requireUid(owner);
        if (input == null) throw new IllegalArgumentException("Missing members");
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String uid : input) { requireUid(uid); unique.add(uid); }
        if (!unique.contains(owner) || unique.size() < 2 || unique.size() > MAX_MEMBERS)
            throw new IllegalArgumentException("Group requires owner and 2..20 unique members");
        unique.remove(owner);
        List<String> members = new ArrayList<>(); members.add(owner); members.addAll(unique);
        return members;
    }

    /** Conservative same-request recovery; allow subsequently appended members, never overwrite. */
    public static boolean matchesCreatedGroup(String type, String createdBy, String ownerId,
            String existingTitle, List<String> existingMembers, String actor, String title,
            List<String> initialMembers) {
        return "GROUP".equals(type) && actor.equals(createdBy) && actor.equals(ownerId)
                && title.equals(existingTitle) && existingMembers != null
                && existingMembers.size() >= 2 && existingMembers.size() <= MAX_MEMBERS
                && initialMembers.equals(existingMembers.subList(0, 2));
    }

    public static String newId() {
        return "group_" + UUID.randomUUID().toString().toLowerCase(Locale.ROOT);
    }

    public static boolean validId(String id) {
        return id != null && id.startsWith("group_") && ChatInput.isValidUuidV4(id.substring(6));
    }
}
