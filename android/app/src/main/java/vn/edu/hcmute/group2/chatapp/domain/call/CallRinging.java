package vn.edu.hcmute.group2.chatapp.domain.call;

/** The UI counts from the server's creation timestamp, not from when a snapshot arrived. */
public final class CallRinging {
    public static final long TIMEOUT_MS = 60_000L;

    private CallRinging() {}

    public static long remainingMillis(long createdAt, long now) {
        if (createdAt <= 0 || now <= 0) return 0;
        long elapsed = now - createdAt;
        // Tolerate small device clock differences, never ring indefinitely for a future timestamp.
        if (elapsed < -TIMEOUT_MS || elapsed >= TIMEOUT_MS) return 0;
        return TIMEOUT_MS - Math.max(0L, elapsed);
    }

    public static long remainingMillis(CallSession call, long now) {
        if (call == null || !CallStatus.RINGING.name().equals(call.getStatus())
                || call.getCreatedAt() == null) return 0;
        return remainingMillis(call.getCreatedAt().toDate().getTime(), now);
    }
}
