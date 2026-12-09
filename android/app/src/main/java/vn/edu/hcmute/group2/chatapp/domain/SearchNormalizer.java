package vn.edu.hcmute.group2.chatapp.domain;

import androidx.annotation.Nullable;
import java.text.Normalizer;
import java.util.Locale;

/**
 * Normalizes whitespace, case, and Vietnamese diacritics consistently for
 * conversation and loaded-message search (DATA_CONTRACTS v1 section 10).
 */
public final class SearchNormalizer {
    private SearchNormalizer() {}

    public static String normalize(@Nullable String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        StringBuilder out = new StringBuilder(decomposed.length());
        boolean lastWasSpace = true;
        for (int i = 0; i < decomposed.length(); i++) {
            char c = decomposed.charAt(i);
            if (Character.getType(c) == Character.NON_SPACING_MARK) {
                continue;
            }
            if (c == '\u0111' || c == '\u0110') { // đ / Đ
                c = 'd';
            }
            if (Character.isWhitespace(c)) {
                if (!lastWasSpace) {
                    out.append(' ');
                    lastWasSpace = true;
                }
            } else {
                out.append(Character.toLowerCase(c));
                lastWasSpace = false;
            }
        }
        int len = out.length();
        if (len > 0 && out.charAt(len - 1) == ' ') {
            out.setLength(len - 1);
        }
        return out.toString();
    }

    public static boolean matches(@Nullable String text, @Nullable String query) {
        String normalizedQuery = normalize(query);
        if (normalizedQuery.isEmpty()) {
            return true;
        }
        return normalize(text).contains(normalizedQuery);
    }

    /**
     * Finds the first [start, end) character span in {@code original} that corresponds
     * to {@code rawQuery} after normalization, or {@code null} if not found.
     */
    @Nullable
    public static int[] findMatchRange(@Nullable String original, @Nullable String rawQuery) {
        if (original == null || original.isEmpty()) {
            return null;
        }
        String query = normalize(rawQuery);
        if (query.isEmpty()) {
            return null;
        }

        StringBuilder norm = new StringBuilder(original.length());
        int[] startMap = new int[original.length() * 2 + 1];
        int[] endMap = new int[original.length() * 2 + 1];
        boolean lastWasSpace = true;

        for (int i = 0; i < original.length(); ) {
            int cp = original.codePointAt(i);
            int charCount = Character.charCount(cp);
            String piece = original.substring(i, i + charCount);
            String pieceDecomposed = Normalizer.normalize(piece, Normalizer.Form.NFD);
            for (int j = 0; j < pieceDecomposed.length(); j++) {
                char c = pieceDecomposed.charAt(j);
                if (Character.getType(c) == Character.NON_SPACING_MARK) {
                    continue;
                }
                if (c == '\u0111' || c == '\u0110') {
                    c = 'd';
                }
                if (Character.isWhitespace(c)) {
                    if (!lastWasSpace) {
                        int idx = norm.length();
                        if (idx < startMap.length) {
                            startMap[idx] = i;
                            endMap[idx] = i + charCount;
                        }
                        norm.append(' ');
                        lastWasSpace = true;
                    }
                } else {
                    int idx = norm.length();
                    if (idx < startMap.length) {
                        startMap[idx] = i;
                        endMap[idx] = i + charCount;
                    }
                    norm.append(String.valueOf(c).toLowerCase(Locale.ROOT));
                    lastWasSpace = false;
                }
            }
            i += charCount;
        }
        int len = norm.length();
        if (len > 0 && norm.charAt(len - 1) == ' ') {
            norm.setLength(len - 1);
        }

        int matchIndex = norm.indexOf(query);
        if (matchIndex < 0) {
            return null;
        }
        int matchEndIndex = matchIndex + query.length() - 1;
        if (matchIndex >= startMap.length || matchEndIndex >= endMap.length) {
            return null;
        }
        return new int[] { startMap[matchIndex], endMap[matchEndIndex] };
    }
}
