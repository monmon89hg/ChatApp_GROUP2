package vn.edu.hcmute.group2.chatapp.domain.model;

import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class MessagePage {
    private final List<Message> items;
    @Nullable private final MessageCursor nextCursor;
    private final boolean hasMore;

    public MessagePage(List<Message> items, @Nullable MessageCursor nextCursor, boolean hasMore) {
        this.items = items == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(items));
        this.nextCursor = nextCursor;
        this.hasMore = hasMore;
    }

    public List<Message> getItems() { return items; }
    @Nullable public MessageCursor getNextCursor() { return nextCursor; }
    public boolean hasMore() { return hasMore; }
}
