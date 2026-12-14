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
        if (!ChatInput.isValidDocId(uid) || !uid.equals(uid.trim()))
            throw new IllegalArgumentException("Invalid UID");
    }

    public static List<String> initialMembers(String owner, List<String> input) {
        requireUid(owner);
        if (input == null) throw new IllegalArgumentException("Missing members");
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String uid : input) { requireUid(uid); unique.add(uid); }
        if (!unique.contains(owner) || unique.size() < 2 || unique.size() > MAX_MEMBERS)
            throw new IllegalArgumentException("Group requires owner and 2..20 unique members");
        return new ArrayList<>(unique);
    }

    public static String newId() {
        return "group_" + UUID.randomUUID().toString().toLowerCase(Locale.ROOT);
    }

    public static boolean validId(String id) {
        return id != null && id.startsWith("group_") && ChatInput.isValidUuidV4(id.substring(6));
    }
}
