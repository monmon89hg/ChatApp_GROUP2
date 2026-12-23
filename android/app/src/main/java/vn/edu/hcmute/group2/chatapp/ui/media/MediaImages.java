package vn.edu.hcmute.group2.chatapp.ui.media;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import java.io.File;
import java.io.IOException;
import vn.edu.hcmute.group2.chatapp.data.media.PhotoDecoder;

public final class MediaImages {
    private MediaImages() {}
    public static Bitmap decode(File file, int maxPixels) throws IOException {
        return PhotoDecoder.decode(file, maxPixels);
    }
    public static Bitmap decode(ContentResolver resolver, Uri uri, int maxPixels) throws IOException {
        return PhotoDecoder.decode(resolver, uri, maxPixels);
    }
    public static Bitmap videoPoster(File file) throws IOException {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(file.getPath());
            Bitmap frame;
            if (Build.VERSION.SDK_INT >= 27) {
                frame = retriever.getScaledFrameAtTime(0,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 640, 640);
            } else {
                int width = Integer.parseInt(retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
                int height = Integer.parseInt(retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
                if (width <= 0 || height <= 0 || (long) width * height > 2_100_000) return null;
                frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            }
            return frame;
        } finally {
            retriever.release();
        }
    }
}
