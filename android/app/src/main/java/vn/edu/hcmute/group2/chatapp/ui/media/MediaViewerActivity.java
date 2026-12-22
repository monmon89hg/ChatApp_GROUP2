package vn.edu.hcmute.group2.chatapp.ui.media;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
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
    private int videoPosition;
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
        if (saved != null) videoPosition = saved.getInt("videoPosition", 0);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setPadding(24, 24, 24, 24);
        TextView title = new TextView(this);
        title.setText(getIntent().getStringExtra("mediaName")); title.setTextSize(20); root.addView(title);
        status = new TextView(this); root.addView(status);
        MaterialButton close = new MaterialButton(this);
        action(close, R.drawable.ic_close, R.string.media_close); close.setOnClickListener(v -> finish()); root.addView(close);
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
                        else status.setText(R.string.media_open_error);
                    });
        } else if (type == MessageType.VIDEO) {
            video = new VideoView(this); root.addView(video, new LinearLayout.LayoutParams(-1, 0, 1));
            MediaController controller = new MediaController(this);
            controller.setAnchorView(video); video.setMediaController(controller);
            video.setOnPreparedListener(mp -> {
                if (!resumed || !sameUser()) { video.stopPlayback(); return; }
                video.seekTo(videoPosition); status.setText(R.string.media_manual_play);
            });
            video.setOnErrorListener((mp, what, extra) -> { status.setText(R.string.media_open_error); return true; });
        } else if (type == MessageType.AUDIO) {
            play = new MaterialButton(this); action(play, R.drawable.ic_play, R.string.media_play);
            play.setEnabled(false); root.addView(play);
            play.setOnClickListener(v -> {
                if (player == null || !resumed || !sameUser()) return;
                if (player.isPlaying()) { player.pause(); action(play, R.drawable.ic_play, R.string.media_play); }
                else { player.start(); action(play, R.drawable.ic_pause, R.string.media_pause); }
            });
        } else if (type == MessageType.FILE) {
            MaterialButton open = new MaterialButton(this); open.setText(R.string.media_external_open); root.addView(open);
            open.setOnClickListener(v -> {
                if (!sameUser()) { finish(); return; }
                Intent intent = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try { startActivity(intent); }
                catch (ActivityNotFoundException | SecurityException e) { status.setText(R.string.media_no_viewer); }
            });
        }
        setContentView(root);
        viewerAuth = ((ChatApplication) getApplication()).auth();
        if (viewerAuth != null) viewerAuth.addAuthStateListener(sessionListener);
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
                        play.setEnabled(true); status.setText(R.string.media_manual_play);
                    }
                });
                own.setOnCompletionListener(mp -> { if (player == mp) action(play, R.drawable.ic_play, R.string.media_play); });
                own.setOnErrorListener((mp, what, extra) -> {
                    if (player == mp) status.setText(R.string.media_open_error); return true;
                });
                own.prepareAsync();
            } catch (Exception e) { own.release(); player = null; status.setText(R.string.media_open_error); }
        }
    }
    private void action(MaterialButton button, int icon, int label) {
        button.setIconResource(icon);
        button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        button.setIconPadding(0);
        button.setContentDescription(getString(label));
        button.setTooltipText(getString(label));
        button.setMinHeight((int) (48 * getResources().getDisplayMetrics().density));
    }

    private void stopPlayback() {
        if (video != null) {
            if (resumed) videoPosition = video.getCurrentPosition();
            video.stopPlayback();
        }
        resumed = false;
        if (player != null) { player.release(); player = null; }
        if (play != null) { play.setEnabled(false); action(play, R.drawable.ic_play, R.string.media_play); }
    }
    private void clearImage() {
        if (image != null) image.setImageDrawable(null);
        if (bitmap != null) { bitmap.recycle(); bitmap = null; }
    }
    @Override protected void onPause() { stopPlayback(); super.onPause(); }
    @Override protected void onSaveInstanceState(Bundle out) {
        if (video != null && resumed) videoPosition = video.getCurrentPosition();
        out.putInt("videoPosition", videoPosition); super.onSaveInstanceState(out);
    }
    @Override protected void onDestroy() {
        if (viewerAuth != null) viewerAuth.removeAuthStateListener(sessionListener);
        stopPlayback(); clearImage(); super.onDestroy();
    }
}
