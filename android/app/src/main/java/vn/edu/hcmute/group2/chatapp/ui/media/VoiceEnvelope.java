package vn.edu.hcmute.group2.chatapp.ui.media;

import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.SystemClock;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Decode the short voice note on a worker. A missing envelope never blocks playback. */
final class VoiceEnvelope {
    static final Executor WORKER = Executors.newSingleThreadExecutor();
    private VoiceEnvelope() {}

    static float[] read(File file, long durationMs) {
        if (durationMs <= 0 || durationMs > 60_000 || !file.isFile()) return null;
        MediaExtractor input = new MediaExtractor();
        MediaCodec decoder = null;
        try {
            input.setDataSource(file.getAbsolutePath());
            for (int track = 0; track < input.getTrackCount(); track++) {
                MediaFormat format = input.getTrackFormat(track);
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime == null || !mime.startsWith("audio/")) continue;
                input.selectTrack(track);
                decoder = MediaCodec.createDecoderByType(mime);
                decoder.configure(format, null, null, 0);
                decoder.start();
                return collect(input, decoder, durationMs * 1000L);
            }
        } catch (IOException | RuntimeException ignored) {
            // Some devices can play a file without exposing a PCM decoder.
        } finally {
            if (decoder != null) decoder.release();
            input.release();
        }
        return null;
    }

    private static float[] collect(MediaExtractor input, MediaCodec codec, long lengthUs) {
        float[] peaks = new float[96];
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        boolean end = false;
        int rate = 44100, channels = 1;
        long deadline = SystemClock.elapsedRealtime() + 5000;
        while (SystemClock.elapsedRealtime() < deadline) {
            if (!end) {
                int slot = codec.dequeueInputBuffer(3000);
                if (slot >= 0) {
                    ByteBuffer bytes = codec.getInputBuffer(slot);
                    if (bytes == null) return null;
                    int size = input.readSampleData(bytes, 0);
                    end = size < 0;
                    codec.queueInputBuffer(slot, 0, Math.max(0, size), end ? 0 : input.getSampleTime(),
                            end ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    if (!end) input.advance();
                }
            }
            int slot = codec.dequeueOutputBuffer(info, 3000);
            if (slot == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                MediaFormat out = codec.getOutputFormat();
                if (out.containsKey(MediaFormat.KEY_PCM_ENCODING)
                        && out.getInteger(MediaFormat.KEY_PCM_ENCODING) != AudioFormat.ENCODING_PCM_16BIT) return null;
                rate = out.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                channels = out.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            } else if (slot >= 0) {
                ByteBuffer pcm = codec.getOutputBuffer(slot);
                if (pcm != null && info.size > 0) {
                    pcm.order(ByteOrder.nativeOrder());
                    long stamp = Math.max(0, Math.min(lengthUs, info.presentationTimeUs));
                    int bin = Math.min(peaks.length-1, (int) (stamp * peaks.length / lengthUs));
                    int last = info.offset + info.size - 1;
                    for (int index = info.offset; index < last; index += 2) {
                        if ((index - info.offset) % 256 == 0) {
                            long time = stamp + (index - info.offset) * 500000L / rate / channels;
                            bin = (int) Math.min(peaks.length-1, time * peaks.length / lengthUs);
                        }
                        peaks[bin] = Math.max(peaks[bin], Math.abs((int) pcm.getShort(index)));
                    }
                }
                codec.releaseOutputBuffer(slot, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
            }
        }
        float max = 1;
        for (float peak : peaks) max = Math.max(peak, max);
        for (int i = 0; i < peaks.length; i++) peaks[i] = (float) Math.sqrt(peaks[i] / max);
        return peaks;
    }
}
