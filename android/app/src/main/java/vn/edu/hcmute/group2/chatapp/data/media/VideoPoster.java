package vn.edu.hcmute.group2.chatapp.data.media;

import android.content.Context;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.ui.media.MediaImages;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;

/** Extract once on the outbox worker. No playback file is needed by the receiving list. */
public final class VideoPoster {
    public static final int MAX_BYTES = 16 * 1024;
    private static final int EDGE = 384;
    private VideoPoster() {}

    public static byte[] create(Context context, String path, String uid, String cid, String mid) {
        return create(context, path, uid, cid, mid, MessageType.VIDEO);
    }

    public static byte[] create(Context context, String path, String uid, String cid, String mid, MessageType type) {
        if (context == null || path == null || type == MessageType.TEXT || type == MessageType.FILE) return null;
        Bitmap frame = null;
        try {
            File file = MediaFiles.ownedFile(context, path, uid, cid, mid);
            if (type == MessageType.AUDIO) return file.length() > AudioPeaks.COUNT ? AudioPeaks.encode(file) : null;
            if (type == MessageType.IMAGE) {
                frame = MediaImages.decode(file, EDGE * EDGE);
                int edge = Math.max(frame.getWidth(), frame.getHeight());
                if (edge > EDGE) {
                    Bitmap scaled = Bitmap.createScaledBitmap(frame, Math.max(1, frame.getWidth() * EDGE / edge),
                            Math.max(1, frame.getHeight() * EDGE / edge), true);
                    frame.recycle();
                    frame = scaled;
                }
            } else frame = extract(file);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            for (int quality : new int[]{76, 56, 36}) {
                buffer.reset();
                if (frame.compress(Bitmap.CompressFormat.JPEG, quality, buffer)
                        && buffer.size() <= MAX_BYTES && (type == MessageType.IMAGE || buffer.size() < file.length()))
                    return buffer.toByteArray();
            }
        } catch (AppException | IOException | RuntimeException unavailable) {
            // Unsupported codecs or a missing local copy must not block a confirmed upload.
        } finally {
            if (frame != null) frame.recycle();
        }
        return null;
    }

    public static Bitmap decode(byte[] jpeg) throws IOException {
        if (jpeg == null || jpeg.length == 0 || jpeg.length > MAX_BYTES)
            throw new IOException("Poster unavailable");
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, bounds);
        if (!"image/jpeg".equals(bounds.outMimeType) || bounds.outHeight <= 0 || bounds.outWidth <= 0
                || bounds.outWidth > EDGE || bounds.outHeight > EDGE)
            throw new IOException("Invalid video poster");
        Bitmap result = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
        if (result == null) throw new IOException("Cannot decode poster");
        return result;
    }

    private static Bitmap extract(File file) throws IOException {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(file.getPath());
            Bitmap frame;
            if (android.os.Build.VERSION.SDK_INT >= 27) {
                int w = Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
                int h = Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
                float scale = Math.min(1f, (float) EDGE / Math.max(w,h));
                frame = retriever.getScaledFrameAtTime(500000, MediaMetadataRetriever.OPTION_CLOSEST,
                        Math.max(1, Math.round(w*scale)), Math.max(1, Math.round(h*scale)));
            } else {
                // API 26 has no scaled frame extraction.
                int w = Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
                int h = Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
                if ((long)w * h > 4096000) throw new IOException("Video too large for unscaled frame");
                frame = retriever.getFrameAtTime(0);
                if (frame != null && Math.max(w,h) > EDGE) {
                    float scale = (float) EDGE / Math.max(w,h);
                    frame = Bitmap.createScaledBitmap(frame, Math.max(1,Math.round(frame.getWidth()*scale)),
                            Math.max(1,Math.round(frame.getHeight()*scale)), true);
                }
            }
            if (frame == null) throw new IOException("No video frame");
            return frame;
        } finally { retriever.release(); }
    }
}
