package vn.edu.hcmute.group2.chatapp.ui.media;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import androidx.appcompat.widget.AppCompatSeekBar;
import androidx.core.content.ContextCompat;
import vn.edu.hcmute.group2.chatapp.R;

/** Native SeekBar keeps keyboard, touch and accessibility progress actions. */
public final class WaveSeekBar extends AppCompatSeekBar {
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private boolean voice;
    private int played, track;
    private float[] peaks;

    public WaveSeekBar(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        setPadding(Math.round(3 * dp), 0, Math.round(8 * dp), 0);
    }

    void configure(boolean audio, boolean outgoing) {
        voice = audio;
        peaks = null;
        played = ContextCompat.getColor(getContext(), outgoing ? R.color.chat_on_sent : R.color.chat_primary);
        track = outgoing ? 0x82FFFFFF : ContextCompat.getColor(getContext(), R.color.chat_voice_track);
        if (!voice) {
            android.content.res.ColorStateList ink = android.content.res.ColorStateList.valueOf(played);
            setThumbTintList(ink);
            setProgressTintList(ink);
            setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(track));
        }
        invalidate();
    }

    void samples(float[] values) {
        peaks = values;
        invalidate();
    }

    @Override protected synchronized void onDraw(Canvas canvas) {
        if (!voice) { super.onDraw(canvas); return; }
        float span = getWidth() - getPaddingLeft() - getPaddingRight();
        if (span <= 0) return;
        float mid = getHeight() * .5f;
        int count = Math.max(1, Math.min(48, (int) (span / (4.2f * dp))));
        float step = span / count;
        float width = Math.min(2.7f * dp, step * .66f);
        float fraction = getProgress() / (float) Math.max(1, getMax());
        for (int i = 0; i < count; i++) {
            float level = 0;
            if (peaks != null) {
                int to = (i + 1) * peaks.length / count;
                for (int j = i * peaks.length / count; j < to; j++) level = Math.max(level, peaks[j]);
            }
            float half = (2.25f + 11 * level) * dp;
            float x = getPaddingLeft() + step * (i + .5f);
            bar.setColor((i + .5f) / count <= fraction ? played : track);
            canvas.drawRoundRect(x-width/2, mid-half, x+width/2, mid+half, width/2, width/2, bar);
        }
    }
}
