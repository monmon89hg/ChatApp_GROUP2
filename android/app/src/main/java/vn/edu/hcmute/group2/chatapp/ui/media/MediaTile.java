package vn.edu.hcmute.group2.chatapp.ui.media;

import android.content.Context;
import android.graphics.*;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.Formatter;
import android.util.AttributeSet;
import android.view.View;
import androidx.core.content.ContextCompat;
import java.util.Locale;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.MessageMerger.DisplayMessage;
import vn.edu.hcmute.group2.chatapp.domain.model.*;

public final class MediaTile extends View {
    private final TextPaint pen = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final float density = getResources().getDisplayMetrics().density;
    private final int accent = color(R.color.chat_primary);
    private DisplayMessage message;
    private MediaPreview preview;
    private String time, size;
    private boolean failed;
    private Runnable request;

    public MediaTile(Context context, AttributeSet attrs) { super(context, attrs); }
    private int color(int id) { return ContextCompat.getColor(getContext(), id); }

    public void bind(DisplayMessage msg, String description) {
        request = null;
        message = msg;
        preview = null;
        failed = false;
        setContentDescription(msg == null ? null : description);
        setVisibility(msg == null ? GONE : VISIBLE);
        if (msg == null) return;
        Attachment a = msg.getAttachment();
        time = duration(a.getDurationMs() == null ? 0 : Math.max(1000,a.getDurationMs()));
        if (a.getDurationMs() != null) setContentDescription(description + ", " + time);
        size = Formatter.formatShortFileSize(getContext(), a.getSizeBytes());
        boolean visual = msg.getType() == MessageType.IMAGE || msg.getType() == MessageType.VIDEO;
        getLayoutParams().height = Math.round(density * (visual ? 119 : 48));
        getLayoutParams().width = Math.round(density * (visual ? 192 : 212));
        requestLayout();
        invalidate();
    }

    void whenAttached(Runnable callback) {
        request = callback;
        if (isAttachedToWindow()) callback.run();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (preview == null && request != null) request.run();
    }

    boolean displays(DisplayMessage expected) {
        return message == expected && isAttachedToWindow();
    }

    public void show(DisplayMessage expected, MediaPreview result) {
        if (message != expected) return;
        preview = result;
        failed = result == null;
        invalidate();
    }

    static String duration(long ms) {
        long seconds = Math.max(0, ms / 1000);
        return String.format(Locale.ROOT,"%d:%02d", seconds / 60, seconds % 60);
    }

    static void bars(Canvas c, Paint p, float[] peaks, float x, float y, float width,
                     float height, int active, int rest, float progress) {
        int count = peaks == null ? 32 : peaks.length;
        float step = width / count;
        for (int i=0; i<count; i++) {
            float half = Math.max(1.4f, (peaks == null ? .06f : peaks[i]) * height * .48f);
            p.setColor(i < progress*count ? active : rest);
            c.drawRoundRect(x+step*(i+.15f), y-half, x+step*(i+.85f), y+half, step/2, step/2, p);
        }
    }

    private void text(Canvas c, String value, float x, float y, float sp, int tint, float max) {
        pen.setColor(tint);
        pen.setTextSize(sp);
        pen.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        c.drawText(TextUtils.ellipsize(value,pen,max,TextUtils.TruncateAt.END).toString(), x,y,pen);
    }

    private void play(Canvas c, float x, float y, int tint) {
        pen.setColor(tint);
        c.drawCircle(x,y,18,pen);
        Path path = new Path();
        path.moveTo(x-4,y-7); path.lineTo(x+7,y); path.lineTo(x-4,y+7); path.close();
        pen.setColor(Color.WHITE);
        c.drawPath(path,pen);
    }

    @Override protected void onDraw(Canvas c) {
        if (message == null) return;
        c.save();
        c.scale(density,density);
        float w=getWidth()/density, h=getHeight()/density;
        MessageType type=message.getType();
        String name=message.getAttachment().getFileName();
        int fg=color(R.color.chat_text_primary);
        if (type == MessageType.FILE) {
            pen.setColor(0xffd04450);
            c.drawRoundRect(0,3,39,45,8,8,pen);
            String ext = name.substring(name.lastIndexOf('.')+1).toUpperCase(Locale.ROOT);
            text(c,ext,8,28,11,Color.WHITE,30);
            text(c,name,50,20,14,fg,w-50);
            text(c,size,50,38,12,color(R.color.chat_text_secondary),w-50);
        } else if (type == MessageType.AUDIO) {
            play(c,19,24,accent);
            bars(c,pen,preview == null ? null : preview.peaks,45,24,w-86,32,accent,accent,1);
            text(c,time,w-34,29,13,fg,34);
        } else {
            RectF target=new RectF(0,0,w,h);
            Path clip=new Path();
            clip.addRoundRect(target,11,11,Path.Direction.CW);
            c.clipPath(clip);
            c.drawColor(0xff263449);
            if (preview != null && preview.frame != null) {
                Bitmap frame=preview.frame;
                float scale=Math.max(w/frame.getWidth(),h/frame.getHeight());
                float dx=(w-frame.getWidth()*scale)/2,dy=(h-frame.getHeight()*scale)/2;
                pen.setColor(Color.WHITE);
                c.drawBitmap(frame,null,new RectF(dx,dy,w-dx,h-dy),pen);
            } else {
                text(c, failed ? name : getResources().getString(R.string.media_loading),
                        10,h-12,12,Color.WHITE,type == MessageType.VIDEO ? w-66 : w-20);
            }
            if (type == MessageType.VIDEO) {
                play(c,w/2,h/2,0x99000000);
                pen.setColor(0xaa000000);
                c.drawRoundRect(w-50,h-26,w-6,h-6,8,8,pen);
                text(c,time,w-42,h-12,12,Color.WHITE,35);
            }
        }
        c.restore();
    }
}
