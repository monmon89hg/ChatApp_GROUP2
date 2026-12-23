package vn.edu.hcmute.group2.chatapp.domain.model;

import androidx.annotation.Nullable;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A reply stores a pointer only. No copy of the original survives a recall. */
public final class MessageExtras {
    public static final List<String> EMOJI = Collections.unmodifiableList(
            Arrays.asList("❤️", "😂", "😮", "👍", "😢"));
    public static final MessageExtras EMPTY = new MessageExtras(null, null, false);
    @Nullable public final String replyTo;
    public final Map<String, String> reactions;
    public final boolean recalled;

    public MessageExtras(@Nullable String replyTo, @Nullable Object raw, boolean recalled) {
        this.recalled = recalled;
        this.replyTo = recalled ? null : replyTo;
        Map<String, String> valid = new HashMap<>();
        if (!recalled && raw instanceof Map) {
            for (Map.Entry<?, ?> item : ((Map<?, ?>) raw).entrySet()) {
                if (item.getKey() instanceof String && EMOJI.contains(item.getValue())) {
                    valid.put((String) item.getKey(), (String) item.getValue());
                }
            }
        }
        reactions = Collections.unmodifiableMap(valid);
    }

    public String summary() {
        StringBuilder result = new StringBuilder();
        for (String emoji : EMOJI) {
            int n = Collections.frequency(reactions.values(), emoji);
            if (n == 0) continue;
            if (result.length() > 0) result.append("  ");
            result.append(emoji);
            if (n > 1) result.append(' ').append(n);
        }
        return result.toString();
    }
}
