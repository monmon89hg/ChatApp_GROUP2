package vn.edu.hcmute.group2.chatapp.ui.call;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import java.util.Locale;

final class RingingCallUi {
    private static final String TAG = "RingingCallUi";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Ringtone ringtone;
    private ToneGenerator ringback;

    static String initials(CharSequence name) {
        String text = name == null ? "" : name.toString().trim();
        return text.isEmpty() ? "?" : new String(Character.toChars(
                text.codePointAt(0))).toUpperCase(Locale.ROOT);
    }

    static void installInsets(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
    }

    static void fullScreen(Dialog dialog, View root) {
        if (dialog == null || root == null || dialog.getWindow() == null) return;
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        WindowCompat.setDecorFitsSystemWindows(window, false);
        WindowCompat.getInsetsController(window, root).setAppearanceLightStatusBars(false);
        WindowCompat.getInsetsController(window, root).setAppearanceLightNavigationBars(false);
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        ViewCompat.requestApplyInsets(root);
    }

    private final Runnable legacyLoop = new Runnable() {
        @Override public void run() {
            if (ringtone == null) return;
            try {
                if (!ringtone.isPlaying()) ringtone.play();
                handler.postDelayed(this, 1500);
            } catch (RuntimeException error) {
                stop();
                Log.w(TAG, "Unable to repeat ringtone", error);
            }
        }
    };

    void startIncoming(Context context) {
        if (ringtone != null) return;
        stop();
        try {
            AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (audio != null && audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
            ringtone = RingtoneManager.getRingtone(context.getApplicationContext(),
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE));
            if (ringtone == null) return;
            ringtone.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            if (Build.VERSION.SDK_INT >= 28) ringtone.setLooping(true);
            ringtone.play();
            if (Build.VERSION.SDK_INT < 28) handler.postDelayed(legacyLoop, 1500);
        } catch (RuntimeException error) {
            stop();
            Log.w(TAG, "Unable to play incoming ringtone", error);
        }
    }

    void startOutgoing() {
        if (ringback != null) return;
        stop();
        try {
            ringback = new ToneGenerator(AudioManager.STREAM_MUSIC, 45);
            if (!ringback.startTone(ToneGenerator.TONE_SUP_RINGTONE)) stop();
        } catch (RuntimeException error) {
            stop();
            Log.w(TAG, "Unable to play outgoing tone", error);
        }
    }

    void stop() {
        handler.removeCallbacks(legacyLoop);
        if (ringtone != null) {
            try { ringtone.stop(); } catch (RuntimeException ignored) { }
            ringtone = null;
        }
        if (ringback != null) {
            try { ringback.stopTone(); } catch (RuntimeException ignored) { }
            try { ringback.release(); } catch (RuntimeException ignored) { }
            ringback = null;
        }
    }
}
