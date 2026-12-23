package vn.edu.hcmute.group2.chatapp.ui.media;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.MediaExtractor;
import android.view.Gravity;
import android.view.View;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowCompat;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import java.util.List;
import java.util.concurrent.Executors;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.ChatInput;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Non-exported, account-bound viewer. Video never auto-plays; audio is released on pause. */
public final class MediaViewerActivity extends AppCompatActivity {
    private static final java.util.concurrent.ExecutorService IMAGE_IO = Executors.newSingleThreadExecutor();
    private Uri uri;
    private MessageType type;
    private String uid, mime;
    private TextView status;
    private ImageView image;
    private VideoView video;
    private MaterialButton play;
    private MediaPlayer player;
    private Bitmap bitmap;
    private boolean resumed;
    private int videoPosition, audioPosition;
    private PdfPages pdf;
    private SeekBar seek;
    private TextView clock;
    private View waveform;
    private float[] peaks;
    private boolean ready;
    private static final int ACCENT = 0xff66cbff;

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView label(int size, int color) {
        TextView text = new TextView(this);
        text.setTextColor(color);
        text.setTextSize(size);
        text.setGravity(Gravity.CENTER);
        return text;
    }

    private MaterialButton button(int title) {
        MaterialButton b = new MaterialButton(this);
        b.setAllCaps(false);
        b.setText(title);
        b.setCornerRadius(dp(24));
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff25344c));
        b.setTextColor(Color.WHITE);
        return b;
    }
    private FirebaseAuth viewerAuth;
    private final FirebaseAuth.AuthStateListener sessionListener = auth -> {
        if (!sameUser()) {
            stopPlayback();
            clearImage();
            finish();
        }
    };

    static boolean validLocalUri(Uri uri, String packageName, String uid) {
        if (uri == null || !MediaInput.validSegment(uid) || !"content".equals(uri.getScheme())
                || !(packageName + ".media-files").equals(uri.getAuthority())
                || uri.getQuery() != null || uri.getFragment() != null) return false;
        List<String> path = uri.getPathSegments();
        return path.size() == 4 && "media_viewer".equals(path.get(0)) && uid.equals(path.get(1))
                && MediaInput.validSegment(path.get(2)) && validCacheName(path.get(3));
    }
    private static boolean validCacheName(String name) {
        return MediaInput.validFileName(name) || (name.length() > 37
                && ChatInput.isValidUuidV4(name.substring(0, 36)) && name.charAt(36) == '-'
                && MediaInput.validFileName(name.substring(37)));
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        try {
            uri = getIntent().getData();
            type = MessageType.valueOf(getIntent().getStringExtra("mediaType"));
            uid = getIntent().getStringExtra("mediaUid");
            mime = getIntent().getStringExtra("mediaMime");
            if (!MediaInput.supportedMime(type, mime) || !validLocalUri(uri, getPackageName(), uid) || !sameUser()) {
                finish(); return;
            }
        } catch (RuntimeException e) { finish(); return; }
        if (saved != null) audioPosition = saved.getInt("audioPosition", 0);
        if (saved != null) videoPosition = saved.getInt("videoPosition", 0);
        LinearLayout root = new LinearLayout(this);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(0xff101a2a);
        ViewCompat.setOnApplyWindowInsetsListener(root,(view,insets) -> {
            androidx.core.graphics.Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left+dp(12),safe.top+dp(6),safe.right+dp(12),safe.bottom+dp(12));
            return insets;
        });
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView kind = label(13,ACCENT);
        kind.setGravity(Gravity.START);
        kind.setText(type == MessageType.IMAGE ? R.string.viewer_photo :
                type == MessageType.AUDIO ? R.string.viewer_voice :
                type == MessageType.VIDEO ? R.string.viewer_video : R.string.media_file);
        if ("application/pdf".equals(mime)) kind.setText(R.string.tv4_pdf);
        titles.addView(kind);
        TextView title = label(18,Color.WHITE);
        title.setSingleLine();
        title.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        title.setGravity(Gravity.START);
        title.setText(getIntent().getStringExtra("mediaName"));
        titles.addView(title);
        header.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
        MaterialButton close = button(R.string.media_close);
        close.setOnClickListener(v -> finish());
        header.addView(close);
        root.addView(header,new LinearLayout.LayoutParams(-1,-2));
        status = label(14,0xffb4c6de);
        status.setVisibility(View.GONE);
        root.addView(status);
        if (type == MessageType.IMAGE) {
            image = new ImageView(this); image.setAdjustViewBounds(true);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setContentDescription(getString(R.string.media_image));
            root.addView(image, new LinearLayout.LayoutParams(-1, 0, 1));
            Tasks.call(IMAGE_IO, () -> MediaImages.decode(getContentResolver(), uri, 1_000_000))
                    .addOnCompleteListener(done -> {
                        if (isFinishing() || isDestroyed() || !sameUser()) {
                            if (done.isSuccessful()) done.getResult().recycle(); return;
                        }
                        if (done.isSuccessful()) { bitmap = done.getResult(); image.setImageBitmap(bitmap); }
                        else showStatus(R.string.media_open_error);
                    });
        } else if (type == MessageType.VIDEO) {
            video = new VideoView(this);
            FrameLayout frame = new FrameLayout(this);
            frame.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
            root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
            video.setOnPreparedListener(mp -> {
                if (!resumed || !sameUser()) { video.stopPlayback(); return; }
                video.seekTo(videoPosition);
                prepared();
            });
            video.setOnCompletionListener(mp -> completed());
            video.setOnErrorListener((mp, what, extra) -> { playbackError(); return true; });
            video.setOnClickListener(v -> play.performClick());
            controls(root);
        } else if (type == MessageType.AUDIO) {
            waveform = new View(this) {
                final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas c) {
                    float progress = seek.getProgress() / (float)Math.max(1,seek.getMax());
                    bars(c,paint,peaks,dp(8),getHeight()/2f,getWidth()-dp(16),
                            Math.min(getHeight(),dp(132)),ACCENT,0xff526986,progress);
                }
            };
            root.addView(waveform,new LinearLayout.LayoutParams(-1,0,1));
            Tasks.call(IMAGE_IO, () -> {
                MediaExtractor extractor = new MediaExtractor();
                try {
                    extractor.setDataSource(this,uri,null);
                    return vn.edu.hcmute.group2.chatapp.data.media.AudioPeaks.waveform(extractor);
                } finally { extractor.release(); }
            }).addOnSuccessListener(values -> {
                if (!isDestroyed() && sameUser()) { peaks=values; waveform.invalidate(); }
            });
            controls(root);
        } else if (type == MessageType.FILE) {
            if ("application/pdf".equals(mime)) {
                pdf = new PdfPages(this,uri,saved == null ? 0 : saved.getInt("page"));
                root.addView(pdf,new LinearLayout.LayoutParams(-1,0,1));
            }
            MaterialButton open = button(R.string.media_external_open);
            root.addView(open);
            open.setOnClickListener(v -> {
                if (!sameUser()) { finish(); return; }
                Intent intent = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try { startActivity(intent); }
                catch (ActivityNotFoundException | SecurityException e) { showStatus(R.string.media_no_viewer); }
            });
        }
        setContentView(root);
        WindowCompat.getInsetsController(getWindow(),root).setAppearanceLightStatusBars(false);
        WindowCompat.getInsetsController(getWindow(),root).setAppearanceLightNavigationBars(false);
        ViewCompat.requestApplyInsets(root);
        viewerAuth = ((ChatApplication) getApplication()).auth();
        if (viewerAuth != null) viewerAuth.addAuthStateListener(sessionListener);
    }
    private void showStatus(int resource) {
        status.setText(resource);
        status.setVisibility(View.VISIBLE);
    }

    private void controls(LinearLayout root) {
        clock = label(15,0xffd7e5f5);
        clock.setTypeface(android.graphics.Typeface.MONOSPACE);
        root.addView(clock);
        seek = new SeekBar(this);
        seek.setContentDescription(getString(R.string.viewer_position));
        seek.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        seek.setThumbTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        seek.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff526986));
        seek.setEnabled(false);
        root.addView(seek,new LinearLayout.LayoutParams(-1,dp(48)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
            public void onProgressChanged(SeekBar bar,int position,boolean user) {
                if (user && ready) {
                    if (video != null) video.seekTo(position);
                    else if (player != null) player.seekTo(position);
                }
                if (waveform != null) waveform.invalidate();
            }
        });
        play = button(R.string.media_play);
        play.setTooltipText(getString(R.string.media_manual_play));
        play.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        play.setTextColor(0xff102138);
        play.setEnabled(false);
        root.addView(play,new LinearLayout.LayoutParams(dp(152),dp(58)));
        play.setOnClickListener(v -> {
            if (!ready || !resumed || !sameUser()) return;
            if (video != null) {
                if (video.isPlaying()) video.pause(); else video.start();
            } else if (player != null) {
                if (player.isPlaying()) player.pause(); else player.start();
            }
            updateClock();
        });
    }

    private final Runnable tick = this::updateClock;
    private static String duration(long ms) {
        long seconds = Math.max(0, ms / 1000);
        return String.format(java.util.Locale.ROOT,"%d:%02d", seconds / 60, seconds % 60);
    }

    private static void bars(Canvas c, Paint p, float[] peaks, float x, float y, float width,
                     float height, int active, int rest, float progress) {
        int count = peaks == null ? 32 : peaks.length;
        float step = width / count;
        for (int i=0; i<count; i++) {
            float half = Math.max(1.4f, (peaks == null ? .06f : peaks[i]) * height * .48f);
            p.setColor(i < progress*count ? active : rest);
            c.drawRoundRect(x+step*(i+.15f), y-half, x+step*(i+.85f), y+half, step/2, step/2, p);
        }
    }

    private void updateClock() {
        if (!ready || !resumed) return;
        boolean playing = video != null ? video.isPlaying() : player.isPlaying();
        int position = video != null ? video.getCurrentPosition() : player.getCurrentPosition();
        if (!seek.isPressed()) seek.setProgress(position);
        clock.setText(getString(R.string.tv4_clock, duration(seek.getProgress()), duration(seek.getMax())));
        play.setText(playing ? R.string.media_pause : R.string.media_play);
        seek.removeCallbacks(tick);
        seek.postDelayed(tick, 200);
    }

    private void prepared() {
        ready = true;
        seek.setMax(video != null ? video.getDuration() : player.getDuration());
        play.setEnabled(true);
        seek.setEnabled(true);
        status.setVisibility(View.GONE);
        updateClock();
    }

    private void completed() {
        if (!ready) return;
        if (video != null) video.seekTo(0); else player.seekTo(0);
        play.setText(R.string.media_play);
    }

    private void playbackError() {
        ready = false;
        seek.setEnabled(false);
        play.setEnabled(false);
        showStatus(R.string.media_open_error);
    }

    private boolean sameUser() {
        ChatApplication app = (ChatApplication) getApplication();
        return uid != null && app.auth() != null && app.auth().getCurrentUser() != null
                && uid.equals(app.auth().getCurrentUser().getUid());
    }
    @Override protected void onResume() {
        super.onResume(); resumed = true;
        if (isFinishing() || !sameUser()) { finish(); return; }
        if (video != null) video.setVideoURI(uri);
        if (type == MessageType.AUDIO && player == null) {
            player = new MediaPlayer(); MediaPlayer own = player;
            try {
                own.setDataSource(this, uri);
                own.setOnPreparedListener(mp -> {
                    if (resumed && player == mp && sameUser()) {
                        mp.setOnSeekCompleteListener(p -> {
                            if (resumed && player == p) updateClock();
                        });
                        if (audioPosition > 0) mp.seekTo(audioPosition, MediaPlayer.SEEK_CLOSEST);
                        prepared();
                    }
                });
                own.setOnCompletionListener(mp -> { if (player == mp) completed(); });
                own.setOnErrorListener((mp, what, extra) -> {
                    if (player == mp) playbackError(); return true;
                });
                own.prepareAsync();
            } catch (Exception e) { own.release(); player = null; showStatus(R.string.media_open_error); }
        }
    }
    private void rememberAudio() {
        if (player != null && ready) audioPosition = player.getCurrentPosition();
    }
    private void stopPlayback() {
        rememberAudio();
        ready = false;
        if (seek != null) { seek.removeCallbacks(tick); seek.setEnabled(false); }
        if (video != null) {
            if (resumed) videoPosition = video.getCurrentPosition();
            video.stopPlayback();
        }
        resumed = false;
        if (player != null) { player.release(); player = null; }
        if (play != null) { play.setEnabled(false); play.setText(R.string.media_play); }
    }
    private void clearImage() {
        if (image != null) image.setImageDrawable(null);
        if (bitmap != null) { bitmap.recycle(); bitmap = null; }
    }
    @Override protected void onPause() { stopPlayback(); super.onPause(); }
    @Override protected void onSaveInstanceState(Bundle out) {
        if (video != null && resumed) videoPosition = video.getCurrentPosition();
        rememberAudio();
        out.putInt("audioPosition", audioPosition);
        if (pdf != null) out.putInt("page",pdf.position());
        out.putInt("videoPosition", videoPosition); super.onSaveInstanceState(out);
    }
    @Override protected void onDestroy() {
        if (viewerAuth != null) viewerAuth.removeAuthStateListener(sessionListener);
        if (pdf != null) pdf.release();
        stopPlayback(); clearImage(); super.onDestroy();
    }
}
