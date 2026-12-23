package vn.edu.hcmute.group2.chatapp.domain;

public final class LiveStatus {
    private LiveStatus() {}
    public static final long HEARTBEAT_MS = 60_000;
    public static boolean fresh(long now, long stamp, long lifetime) {
        return stamp > 0 && now - stamp >= -3_000 && now - stamp < lifetime;
    }
    public static boolean online(long now, long lastSeen, boolean foreground) {
        return foreground && fresh(now, lastSeen, HEARTBEAT_MS * 2);
    }
    public static boolean typing(long now, long updated) { return fresh(now, updated, 6_000); }
}
