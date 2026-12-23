package vn.edu.hcmute.group2.chatapp.ui.media;

import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import com.google.firebase.auth.FirebaseAuth;
import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.InlineMediaBinding;
import vn.edu.hcmute.group2.chatapp.domain.MessageMerger.DisplayMessage;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** One playback owner for a conversation. RecyclerView rows never own an independent player. */
public final class InlineMedia {
    private final ChatMediaController composer;
    private final InlineMediaLoader loader;
    private final FirebaseAuth auth;
    private final Set<Cell> visible = new HashSet<>();
    private final FirebaseAuth.AuthStateListener session;
    private Cell active;
    private MediaPlayer player;
    private boolean prepared;

    InlineMedia(ChatApplication app, String conversation, ChatMediaController composer) {
        this.composer = composer;
        loader = new InlineMediaLoader(app, conversation);
        auth = app.auth();
        session = changed -> {
            if (!loader.valid()) close();
        };
        if (auth != null) auth.addAuthStateListener(session);
    }

    public final class Cell implements View.OnAttachStateChangeListener {
        private final InlineMediaBinding ui;
        private DisplayMessage message;
        private InlineMediaLoader.Preview preview;
        private int generation;
        private boolean dragging;

        public Cell(InlineMediaBinding ui) {
            this.ui = ui;
            ui.getRoot().addOnAttachStateChangeListener(this);
            ui.visual.setClipToOutline(true);
            ui.retry.setOnClickListener(v -> load(preview != null));
            ui.play.setOnClickListener(v -> toggle());
            ui.expand.setOnClickListener(v -> expand());
            ui.seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onStartTrackingTouch(SeekBar view) { dragging = true; }
                @Override public void onProgressChanged(SeekBar view, int value, boolean user) {
                    if (user) showTime(value);
                }
                @Override public void onStopTrackingTouch(SeekBar view) {
                    dragging = false;
                    if (active == Cell.this && prepared) player.seekTo(view.getProgress());
                }
            });
        }

        public void bind(DisplayMessage next, boolean outgoing) {
            // Receipt, grouping and reaction updates must not restart playback.
            if (message != null && message.getId().equals(next.getId())
                    && message.getType() == next.getType()
                    && message.isPending() == next.isPending()
                    && java.util.Objects.equals(message.getLocalFilePath(), next.getLocalFilePath())
                    && vn.edu.hcmute.group2.chatapp.domain.MediaInput.attachmentsEqual(
                            message.getAttachment(), next.getAttachment())) {
                message = next;
                return;
            }
            clear();
            message = next;
            boolean audio = next.getType() == MessageType.AUDIO;
            boolean video = next.getType() == MessageType.VIDEO;
            ui.visual.setVisibility(audio ? View.GONE : View.VISIBLE);
            ui.controls.setVisibility(audio || video ? View.VISIBLE : View.GONE);
            ui.seek.configure(audio, outgoing);
            int light = ui.getRoot().getContext().getColor(R.color.chat_on_sent);
            int rose = ui.getRoot().getContext().getColor(R.color.chat_bubble_sent);
            int accent = ui.getRoot().getContext().getColor(R.color.chat_primary);
            ui.duration.setTextColor(outgoing ? light : accent);
            ui.retry.setTextColor(outgoing && (audio || video) ? light : accent);
            ui.play.setBackgroundTintList(android.content.res.ColorStateList.valueOf(outgoing ? light : rose));
            ui.play.setIconTint(android.content.res.ColorStateList.valueOf(outgoing ? rose : light));
            ui.visual.setClipToOutline(video);
            ui.visual.setBackgroundResource(video ? R.drawable.bg_media : android.R.color.transparent);
            if (video) ui.poster.setShapeAppearanceModel(ui.poster.getShapeAppearanceModel().toBuilder()
                    .setAllCornerSizes(0).build());
            ui.expand.setVisibility(video && !next.isPending() ? View.VISIBLE : View.GONE);
            ui.visual.setContentDescription(label(video ? R.string.media_video : R.string.media_image));
            ui.visual.setOnClickListener(v -> {
                if (ui.retry.getVisibility() == View.VISIBLE) load();
                else if (video) toggle();
                else expand();
            });
            ui.duration.setText(null);
            ui.play.setEnabled(false);
            ui.seek.setEnabled(false);
            ui.seek.setProgress(0);
            ui.retry.setVisibility(View.GONE);
            ui.inlineProgress.setVisibility(View.VISIBLE);
            playIcon(false);
            if (!audio) sizePoster(0, 0);
            if (ui.getRoot().isAttachedToWindow()) onViewAttachedToWindow(ui.getRoot());
        }

        private void sizePoster(int width, int height) {
            float ratio = width > 0 ? (float) height / width : 0.7f;
            if (message.getAttachment() != null && message.getAttachment().getWidth() != null
                    && message.getAttachment().getHeight() != null && width == 0) {
                ratio = (float) message.getAttachment().getHeight() / message.getAttachment().getWidth();
            }
            int target = Math.round(ui.getRoot().getLayoutParams().width * Math.max(.54f, Math.min(1.18f, ratio)));
            if (ui.visual.getLayoutParams().height != target) {
                ui.visual.getLayoutParams().height = target;
                ui.visual.requestLayout();
            }
        }

        @Override public void onViewAttachedToWindow(View v) {
            if (message != null && visible.add(this)) load();
        }

        @Override public void onViewDetachedFromWindow(View v) {
            visible.remove(this);
            generation++;
            if (active == this) stop();
            preview = null;
            ui.poster.setImageDrawable(null);
            ui.play.setEnabled(false);
            ui.seek.setEnabled(false);
        }

        public void clear() {
            onViewDetachedFromWindow(ui.getRoot());
            message = null;
            dragging = false;
        }

        private void load() { load(false); }

        private void load(boolean playWhenReady) {
            if (message == null || !loader.valid()) return;
            int request = ++generation;
            ui.inlineProgress.setVisibility(View.VISIBLE);
            ui.retry.setVisibility(View.GONE);
            ui.play.setEnabled(false);
            ui.seek.setEnabled(false);
            loader.load(message, playWhenReady).addOnCompleteListener(task -> {
                if (generation != request || !loader.valid() || !visible.contains(this)) return;
                if (!task.isSuccessful()) {
                    failed();
                    return;
                }
                preview = task.getResult();
                if (message.getType() == MessageType.AUDIO) {
                    preview.samples().addOnSuccessListener(samples -> {
                        if (request == generation && loader.valid() && visible.contains(this)) {
                            ui.seek.samples(samples);
                        }
                    });
                }
                ui.inlineProgress.setVisibility(View.GONE);
                ui.play.setEnabled(true);
                ui.seek.setEnabled(true);
                ui.seek.setMax((int) Math.min(Integer.MAX_VALUE, preview.duration));
                showTime(ui.seek.getProgress());
                if (preview.poster != null) {
                    ui.poster.setImageBitmap(preview.poster);
                    sizePoster(preview.poster.getWidth(), preview.poster.getHeight());
                } else if (message.getType() == MessageType.VIDEO) {
                    ui.poster.setImageResource(R.drawable.ic_video_call);
                } else if (message.getType() == MessageType.IMAGE) {
                    ui.poster.setImageResource(android.R.drawable.ic_menu_gallery);
                }
                if (playWhenReady && preview.file != null && preview.file.isFile()) toggle();
            });
        }

        private void expand() {
            if (message != null && !message.isPending() && loader.valid()) {
                stop();
                if (preview != null && preview.file != null && preview.file.isFile()) composer.showFile(message, preview.file);
                else composer.open(message);
            }
        }

        private void failed() {
            if (active == this) stop();
            ui.inlineProgress.setVisibility(View.GONE);
            ui.retry.setVisibility(View.VISIBLE);
            ui.play.setEnabled(false);
            ui.seek.setEnabled(false);
        }

        private void toggle() {
            if (preview == null || !loader.valid() || !composer.allowInline()) return;
            if ((preview.file == null || !preview.file.isFile()) && active != this) { load(true); return; }
            if (active == this) {
                if (!prepared) return;
                if (player.isPlaying()) {
                    player.pause();
                    playIcon(false);
                } else {
                    player.start();
                    playIcon(true);
                }
                return;
            }
            stop();
            active = this;
            ui.inlineProgress.setVisibility(View.VISIBLE);
            if (message.getType() == MessageType.AUDIO) {
                prepare(null);
                return;
            }
            TextureView texture = new TextureView(ui.getRoot().getContext());
            texture.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
                @Override public void onSurfaceTextureAvailable(SurfaceTexture surface, int w, int h) {
                    if (active == Cell.this) prepare(surface);
                }
                @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
                    // The parent detach callback stops playback. Removing this texture inside
                    // its own destruction callback would recursively release the same surface.
                    return true;
                }
                @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int w, int h) {}
                @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) {}
            });
            ui.videoSurface.setBackgroundColor(android.graphics.Color.BLACK);
            ui.videoSurface.addView(texture);
        }

        private void prepare(SurfaceTexture texture) {
            try {
                player = new MediaPlayer();
                if (texture != null) {
                    Surface surface = new Surface(texture);
                    try { player.setSurface(surface); } finally { surface.release(); }
                }
                player.setDataSource(preview.file.getAbsolutePath());
                player.setOnPreparedListener(mp -> {
                    if (mp != player) return;
                    if (!loader.valid() || !visible.contains(this)) { stop(); return; }
                    prepared = true;
                    int w = mp.getVideoWidth(), h = mp.getVideoHeight();
                    if (texture != null && w > 0 && h > 0) {
                        float scale = Math.min((float) ui.videoSurface.getWidth() / w,
                                (float) ui.videoSurface.getHeight() / h);
                        ui.videoSurface.getChildAt(0).setLayoutParams(new FrameLayout.LayoutParams(
                                Math.round(w * scale), Math.round(h * scale), Gravity.CENTER));
                    }
                    ui.inlineProgress.setVisibility(View.GONE);
                    ui.seek.setMax(mp.getDuration());
                    if (ui.seek.getProgress() > 0) mp.seekTo(ui.seek.getProgress());
                    mp.start();
                    playIcon(true);
                });
                player.setOnCompletionListener(mp -> {
                    if (mp == player) {
                        ui.seek.setProgress(0);
                        showTime(0);
                        stop();
                    }
                });
                player.setOnErrorListener((mp, what, extra) -> {
                    if (mp == player) failed();
                    return true;
                });
                player.prepareAsync();
            } catch (IOException | RuntimeException failure) {
                failed();
            }
        }

        private String label(int id) { return ui.getRoot().getContext().getString(id); }

        private void showTime(int position) {
            long seconds = Math.max(0L, ui.seek.getMax() - (long) position + 999) / 1000;
            ui.duration.setText(String.format(Locale.getDefault(), "%d:%02d", seconds / 60, seconds % 60));
        }

        private final Runnable tick = new Runnable() {
            @Override public void run() {
                if (active != Cell.this || !prepared) return;
                if (!loader.valid()) { stop(); return; }
                if (!dragging) {
                    int position = player.getCurrentPosition();
                    ui.seek.setProgress(position);
                    showTime(position);
                }
                ui.seek.postDelayed(this, 200);
            }
        };

        private void playIcon(boolean playing) {
            ui.seek.removeCallbacks(tick);
            if (playing) ui.seek.post(tick);
            ui.play.setIconResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
            String action = label(playing ? R.string.media_pause : R.string.media_play);
            ui.play.setContentDescription(action + " " + label(message.getType() == MessageType.AUDIO
                    ? R.string.inline_audio : R.string.media_video));
            ui.play.setTooltipText(action);
        }
    }

    void stop() {
        Cell cell = active;
        active = null;
        prepared = false;
        if (player != null) { player.release(); player = null; }
        if (cell == null) return;
        cell.ui.videoSurface.removeAllViews();
        cell.ui.videoSurface.setBackground(null);
        cell.ui.inlineProgress.setVisibility(View.GONE);
        cell.playIcon(false);
    }

    boolean sessionValid() { return loader.valid(); }

    void close() {
        stop();
        if (auth != null) auth.removeAuthStateListener(session);
        for (Cell cell : new HashSet<>(visible)) cell.clear();
        loader.close();
    }
}
