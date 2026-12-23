package vn.edu.hcmute.group2.chatapp.domain;

import androidx.annotation.Nullable;

/** No phone number, session token or URL is accepted by this scanner. */
public final class ContactCode {
    private static final String PREFIX = "chatapp:contact:v1:";
    private ContactCode() {}

    public static String encode(String uid) {
        if (uid == null || !uid.matches("[A-Za-z0-9_-]{1,128}")) throw new IllegalArgumentException();
        return PREFIX + uid;
    }

    @Nullable public static String parse(String data, String ownUid) {
        if (data == null || ownUid == null || !data.startsWith(PREFIX)) return null;
        String uid = data.substring(PREFIX.length());
        return !ownUid.equals(uid) && uid.matches("[A-Za-z0-9_-]{1,128}") ? uid : null;
    }
}
