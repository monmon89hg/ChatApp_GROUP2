package vn.edu.hcmute.group2.chatapp.data.media;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.SystemClock;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class AudioPeaks {
    private AudioPeaks() {}
    public static final int COUNT = 44;

    static byte[] encode(java.io.File file) throws IOException {
        MediaExtractor extractor = new MediaExtractor();
        try {
            extractor.setDataSource(file.getPath());
            float[] peaks = waveform(extractor);
            byte[] result = new byte[COUNT];
            for (int i = 0; i < COUNT; i++) result[i] = (byte) Math.round(255 * peaks[i]);
            return result;
        } finally { extractor.release(); }
    }

    // Reduce decoded PCM to a fixed number of peaks without retaining the recording.
    public static float[] waveform(MediaExtractor extractor) throws IOException {
        MediaFormat format = extractor.getTrackFormat(0);
        long duration = Math.max(1, format.getLong(MediaFormat.KEY_DURATION));
        extractor.selectTrack(0);
        MediaCodec codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
        float[] bars = new float[COUNT];
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        long deadline = SystemClock.elapsedRealtime() + 1500;
        try {
            codec.configure(format, null, null, 0);
            codec.start();
            boolean eof = false;
            while (SystemClock.elapsedRealtime() < deadline) {
                int input = eof ? -1 : codec.dequeueInputBuffer(5000);
                if (input >= 0) {
                    int size = extractor.readSampleData(codec.getInputBuffer(input), 0);
                    eof = size < 0;
                    codec.queueInputBuffer(input, 0, Math.max(0,size), eof ? 0 : extractor.getSampleTime(),
                            eof ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    if (!eof) extractor.advance();
                }
                int output = codec.dequeueOutputBuffer(info, 5000);
                if (output < 0) continue;
                ByteBuffer pcm = codec.getOutputBuffer(output).order(ByteOrder.LITTLE_ENDIAN);
                int index = (int)Math.max(0, Math.min(bars.length-1, info.presentationTimeUs*bars.length/duration));
                while (pcm.remaining() >= 2) bars[index] = Math.max(bars[index], Math.abs((int)pcm.getShort()));
                codec.releaseOutputBuffer(output, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
            }
            float max = 1;
            for (float bar : bars) max = Math.max(max, bar);
            for (int i=0; i<bars.length; i++) bars[i] /= max;
            return bars;
        } finally { codec.release(); }
    }
}
