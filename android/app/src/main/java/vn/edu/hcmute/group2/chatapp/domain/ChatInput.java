package vn.edu.hcmute.group2.chatapp.domain;

import java.util.UUID;
import java.util.regex.Pattern;

/** Shared validation helpers for ChatApp v1 message and ID contracts. */
public final class ChatInput {
    public static final int MAX_TEXT_LENGTH = 2000;
    public static final int PAGE_SIZE = 30;
    private static final Pattern UUID_V4_LOWER = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$");

    private ChatInput() {}

    public static String normalizeMessageText(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Message text is null");
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException("Message text must be 1..2000 characters");
        }
        return trimmed;
    }

    public static boolean isValidMessageText(String raw) {
        if (raw == null) {
            return false;
        }
        String trimmed = raw.trim();
        return !trimmed.isEmpty() && trimmed.length() <= MAX_TEXT_LENGTH;
    }

    public static boolean isValidUuidV4(String id) {
        return id != null && UUID_V4_LOWER.matcher(id).matches();
    }

    public static String newMessageId() {
        return UUID.randomUUID().toString().toLowerCase(java.util.Locale.ROOT);
    }

    public static boolean isValidDocId(String id) {
        return id != null && !id.trim().isEmpty() && !id.contains("/")
                && !".".equals(id) && !"..".equals(id);
    }
}
