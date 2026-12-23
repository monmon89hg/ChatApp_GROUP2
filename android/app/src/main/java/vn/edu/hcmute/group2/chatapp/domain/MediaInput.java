package vn.edu.hcmute.group2.chatapp.domain;

import java.util.Objects;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Shared v1 limits and confirmed attachment validation. No URLs or credentials are metadata. */
public final class MediaInput {
    public static final int IMAGE_LIMIT_BYTES = 5 * 1024 * 1024;
    public static final int VIDEO_LIMIT_BYTES = 20 * 1024 * 1024;
    public static final int AUDIO_LIMIT_BYTES = 5 * 1024 * 1024;
    public static final int FILE_LIMIT_BYTES = 10 * 1024 * 1024;
    public static final long AUDIO_MAX_DURATION_MS = 60_000L;
    public static final long MAX_IMAGE_PIXELS = 32_000_000L;
    public static final String BUCKET = "chat-media";
    private MediaInput() {}

    public static int limitBytes(MessageType type) {
        if (type == MessageType.IMAGE) return IMAGE_LIMIT_BYTES;
        if (type == MessageType.VIDEO) return VIDEO_LIMIT_BYTES;
        if (type == MessageType.AUDIO) return AUDIO_LIMIT_BYTES;
        if (type == MessageType.FILE) return FILE_LIMIT_BYTES;
        return 0;
    }

    /** URL/path-safe Firebase UID and conversation ID segments; no percent escaping ambiguity. */
    public static boolean validSegment(String value) {
        return value != null && value.matches("[A-Za-z0-9_-]{1,128}");
    }

    public static boolean validIds(String cid, String mid, String uid) {
        return validSegment(cid) && ChatInput.isValidUuidV4(mid) && validSegment(uid);
    }

    public static String objectPath(String cid, String mid, String uid) {
        if (!validIds(cid, mid, uid)) throw new IllegalArgumentException("Invalid media identity");
        return cid + "/" + mid + "/" + uid + "/" + mid;
    }

    public static boolean supportedMime(MessageType type, String mime) {
        if (type == MessageType.IMAGE) return "image/jpeg".equals(mime)
                || "image/png".equals(mime) || "image/webp".equals(mime);
        if (type == MessageType.VIDEO) return "video/mp4".equals(mime);
        if (type == MessageType.AUDIO) return "audio/mp4".equals(mime);
        if (type == MessageType.FILE) return "application/pdf".equals(mime)
                || "text/plain".equals(mime) || "application/zip".equals(mime);
        return false;
    }

    public static boolean validFileName(String name) {
        return name != null && name.length() <= 120 && name.matches("[A-Za-z0-9][A-Za-z0-9._-]*")
                && !name.contains("..");
    }

    public static boolean validAttachment(String cid, String mid, String uid,
                                          MessageType type, Attachment attachment) {
        if (!validIds(cid, mid, uid) || attachment == null || limitBytes(type) == 0) return false;
        if (!"SUPABASE".equals(attachment.getProvider()) || !BUCKET.equals(attachment.getBucket())
                || !objectPath(cid, mid, uid).equals(attachment.getObjectPath())
                || !validFileName(attachment.getFileName())
                || !supportedMime(type, attachment.getMimeType())
                || attachment.getSizeBytes() <= 0 || attachment.getSizeBytes() > limitBytes(type)) return false;
        Long duration = attachment.getDurationMs(), width = attachment.getWidth(), height = attachment.getHeight();
        if (type == MessageType.IMAGE) return duration == null && positive(width) && positive(height)
                && width <= MAX_IMAGE_PIXELS / height;
        if (type == MessageType.VIDEO) return positive(duration) && positive(width) && positive(height);
        if (type == MessageType.AUDIO) return positive(duration) && duration <= AUDIO_MAX_DURATION_MS
                && width == null && height == null;
        return duration == null && width == null && height == null;
    }

    private static boolean positive(Long value) { return value != null && value > 0; }

    /** Exact retry equality, including all optional fields (Attachment deliberately has no identity equals). */
    public static boolean attachmentsEqual(Attachment a, Attachment b) {
        if (a == null || b == null) return a == b;
        return Objects.equals(a.getProvider(), b.getProvider()) && Objects.equals(a.getBucket(), b.getBucket())
                && Objects.equals(a.getObjectPath(), b.getObjectPath()) && Objects.equals(a.getFileName(), b.getFileName())
                && Objects.equals(a.getMimeType(), b.getMimeType()) && a.getSizeBytes() == b.getSizeBytes()
                && Objects.equals(a.getDurationMs(), b.getDurationMs()) && Objects.equals(a.getWidth(), b.getWidth())
                && Objects.equals(a.getHeight(), b.getHeight());
    }
}
