package vn.edu.hcmute.group2.chatapp.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatTextView;
import com.google.firebase.auth.FirebaseUser;
import java.util.Objects;
import java.util.function.Consumer;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.domain.repository.AvatarStorage;

/** Keeps the existing initials and ring until a valid thumbnail for this binding arrives. */
public final class UserAvatarView extends AppCompatTextView {
    public enum State { EMPTY, LOADING, READY, FAILED }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix();
    private AvatarRef ref;
    private String viewer;
    private String subject;
    private Bitmap thumbnail;
    private int generation;
    private State state = State.EMPTY;
    private Consumer<State> listener;

    public UserAvatarView(Context context, AttributeSet attrs) { super(context, attrs); }

    public State state() { return state; }

    public void onState(Consumer<State> observer) {
        listener = observer;
        listener.accept(state);
    }

    public void bind(UserProfile profile) {
        bind(profile, AccountUi.initials(profile.getDisplayName()));
    }

    public void bind(@Nullable UserProfile profile, String initials) {
        setText(initials);
        AvatarRef next = profile == null ? null : profile.getAvatar();
        String uid = profile == null ? null : profile.getUid();
        String account = currentUid();
        // Give initials a stable tint on compact rows, retaining the profile portrait ring.
        if (getPaddingLeft() == 0) {
            int[] tints = {0xffc92a58, 0xff4262bf, 0xff1c806f, 0xff8e4eb0, 0xff98631b};
            int key = uid == null ? 0 : Math.floorMod(uid.hashCode(), tints.length);
            int base = getContext().getColor(vn.edu.hcmute.group2.chatapp.R.color.chat_surface);
            boolean dark = androidx.core.graphics.ColorUtils.calculateLuminance(base) < .4;
            int tint = tints[key];
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    androidx.core.graphics.ColorUtils.blendARGB(base, tint, dark ? .32f : .14f)));
            setTextColor(androidx.core.graphics.ColorUtils.blendARGB(tint,
                    dark ? android.graphics.Color.WHITE : android.graphics.Color.BLACK, dark ? .67f : .24f));
        }
        if (Objects.equals(ref, next) && Objects.equals(viewer, account) && Objects.equals(subject, uid)) return;
        ref = next;
        subject = uid;
        viewer = account;
        reset();
        if (isAttachedToWindow()) load();
    }

    private ChatApplication app() { return (ChatApplication) getContext().getApplicationContext(); }

    private String currentUid() {
        FirebaseUser user = app().auth() == null ? null : app().auth().getCurrentUser();
        return user == null ? null : user.getUid();
    }

    public void retry() {
        if (state == State.FAILED) load();
    }

    private void load() {
        AvatarStorage storage = app().avatarStorage();
        if (ref == null || storage == null || viewer == null || !viewer.equals(currentUid())) return;
        int request = ++generation;
        setState(State.LOADING);
        storage.downloadUserAvatar(subject, ref).addOnCompleteListener(result -> {
            if (generation != request || !isAttachedToWindow() || !viewer.equals(currentUid())) return;
            if (!result.isSuccessful() || result.getResult() == null) {
                setState(State.FAILED);
                return;
            }
            thumbnail = result.getResult();
            paint.setShader(new BitmapShader(thumbnail, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            setState(State.READY);
        });
    }

    private void setState(State value) {
        state = value;
        if (listener != null) listener.accept(value);
        invalidate();
    }

    private void reset() {
        generation++;
        thumbnail = null;
        paint.setShader(null);
        setState(State.EMPTY);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (thumbnail == null) load();
    }

    @Override protected void onDetachedFromWindow() {
        generation++;
        thumbnail = null;
        paint.setShader(null);
        state = State.EMPTY;
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (thumbnail == null) {
            super.onDraw(canvas);
            return;
        }
        float size = Math.min(getWidth(), getHeight()) - 2f * getPaddingLeft();
        float scale = size / Math.min(thumbnail.getWidth(), thumbnail.getHeight());
        matrix.setScale(scale, scale);
        matrix.postTranslate((getWidth() - thumbnail.getWidth() * scale) / 2f,
                (getHeight() - thumbnail.getHeight() * scale) / 2f);
        paint.getShader().setLocalMatrix(matrix);
        canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, size / 2f, paint);
    }
}
