package vn.edu.hcmute.group2.chatapp.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Deterministic direct conversation ID per DATA_CONTRACTS v1 section 6.1:
 * {@code "dm_" + sha256HexLower(jsonArrayOfSortedTwoUidsUtf8)}.
 */
public final class DirectConversationId {
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private DirectConversationId() {}

    public static String of(String uidA, String uidB) {
        if (!ChatInput.isValidDocId(uidA) || !ChatInput.isValidDocId(uidB) || uidA.equals(uidB)) {
            throw new IllegalArgumentException("Two distinct valid UIDs are required");
        }
        List<String> sorted = sortedMembers(uidA, uidB);
        String json = "[" + jsonString(sorted.get(0)) + "," + jsonString(sorted.get(1)) + "]";
        return "dm_" + sha256Hex(json.getBytes(StandardCharsets.UTF_8));
    }

    public static List<String> sortedMembers(String uidA, String uidB) {
        if (uidA.compareTo(uidB) <= 0) {
            return Collections.unmodifiableList(Arrays.asList(uidA, uidB));
        }
        return Collections.unmodifiableList(Arrays.asList(uidB, uidA));
    }

    static String jsonString(String value) {
        StringBuilder out = new StringBuilder(value.length() + 2);
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"': out.append("\\\""); break;
                case '\\': out.append("\\\\"); break;
                case '\b': out.append("\\b"); break;
                case '\f': out.append("\\f"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                    break;
            }
        }
        out.append('"');
        return out.toString();
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(bytes);
            char[] hex = new char[hash.length * 2];
            for (int i = 0; i < hash.length; i++) {
                int v = hash[i] & 0xFF;
                hex[i * 2] = HEX[v >>> 4];
                hex[i * 2 + 1] = HEX[v & 0x0F];
            }
            return new String(hex);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
