package vn.edu.hcmute.group2.chatapp.domain;

import java.util.Set;
import vn.edu.hcmute.group2.chatapp.domain.model.Conversation;
import vn.edu.hcmute.group2.chatapp.domain.model.ConversationType;

public enum Inbox {
    MAIN, STRANGERS, HIDDEN;

    public static Inbox classify(Conversation room, String uid, Set<String> contacts) {
        if (uid == null || !room.getMemberIds().contains(uid)) return HIDDEN;
        if (room.getType() == ConversationType.GROUP) return MAIN;
        String peer = room.peerUidFor(uid);
        if (contacts == null || peer == null) return HIDDEN;
        if (contacts.contains(peer)) return MAIN;
        // Opening a profile/chat without sending anything should not create a request.
        return room.getLastMessage() == null ? HIDDEN : STRANGERS;
    }
}
