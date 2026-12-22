package vn.edu.hcmute.group2.chatapp.ui.media;

import android.graphics.Bitmap;
import java.io.IOException;
import vn.edu.hcmute.group2.chatapp.data.media.AudioPeaks;
import vn.edu.hcmute.group2.chatapp.data.media.VideoPoster;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Small, memory-only representation of a validated private attachment. */
public final class MediaPreview {
    final Bitmap frame;
    final float[] peaks;

    private MediaPreview(Bitmap frame, float[] peaks) {
        this.frame = frame;
        this.peaks = peaks;
    }

    static MediaPreview decode(byte[] bytes, MessageType type) throws IOException {
        if (type != MessageType.AUDIO) return new MediaPreview(VideoPoster.decode(bytes), null);
        if (bytes.length != AudioPeaks.COUNT) throw new IOException("Invalid waveform");
        float[] peaks = new float[bytes.length];
        for (int i = 0; i < bytes.length; i++) peaks[i] = (bytes[i] & 255) / 255f;
        return new MediaPreview(null, peaks);
    }
}
