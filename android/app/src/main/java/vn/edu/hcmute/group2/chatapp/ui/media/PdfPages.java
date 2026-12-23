package vn.edu.hcmute.group2.chatapp.ui.media;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.view.Gravity;
import android.widget.*;
import com.google.android.gms.tasks.Tasks;
import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import vn.edu.hcmute.group2.chatapp.R;

/** Render one bounded page at a time off the UI thread. */
// Only constructed programmatically with a private, validated PDF URI.
@android.annotation.SuppressLint("ViewConstructor")
final class PdfPages extends LinearLayout {
    private static final Executor IO = Executors.newSingleThreadExecutor();
    private final ImageView page;
    private final TextView number;
    private final Button previous, next;
    private final Uri uri;
    private int index, request, pageCount;
    private Bitmap current;

    PdfPages(Context context, Uri uri, int initial) {
        super(context);
        this.uri = uri;
        setOrientation(VERTICAL);
        page = new ImageView(context);
        page.setScaleType(ImageView.ScaleType.FIT_CENTER);
        addView(page,new LayoutParams(-1,0,1));
        LinearLayout tools = new LinearLayout(context);
        tools.setGravity(Gravity.CENTER);
        previous = control(R.string.pdf_previous);
        next = control(R.string.pdf_next);
        number = new TextView(context);
        number.setGravity(Gravity.CENTER);
        number.setTextColor(Color.WHITE);
        tools.addView(previous);
        tools.addView(number, new LayoutParams(0,-2,1));
        tools.addView(next);
        addView(tools);
        previous.setOnClickListener(v -> load(index-1));
        next.setOnClickListener(v -> load(index+1));
        load(initial);
    }

    private Button control(int label) {
        Button button = new Button(getContext(),null,android.R.attr.borderlessButtonStyle);
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        return button;
    }

    private void enable(Button button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : .35f);
    }

    private void load(int target) {
        int token = ++request;
        enable(previous,false);
        enable(next,false);
        number.setOnClickListener(null);
        number.setClickable(false);
        number.setText(R.string.media_loading);
        Tasks.call(IO, () -> {
            try (ParcelFileDescriptor fd = getContext().getContentResolver().openFileDescriptor(uri,"r");
                 PdfRenderer renderer = new PdfRenderer(fd)) {
                int count = renderer.getPageCount();
                if (target < 0 || target >= count) throw new IOException();
                try (PdfRenderer.Page item = renderer.openPage(target)) {
                    float scale = 2048f / Math.max(item.getWidth(),item.getHeight());
                    Bitmap image = Bitmap.createBitmap(Math.max(1,Math.round(item.getWidth()*scale)),
                            Math.max(1,Math.round(item.getHeight()*scale)),Bitmap.Config.ARGB_8888);
                    image.eraseColor(Color.WHITE);
                    item.render(image,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    return android.util.Pair.create(image,count);
                }
            }
        }).addOnCompleteListener(done -> {
            if (token != request) {
                if (done.isSuccessful()) done.getResult().first.recycle();
                return;
            }
            if (!done.isSuccessful()) {
                number.setText(R.string.common_retry);
                number.setOnClickListener(v -> load(target));
                if (current != null) {
                    enable(previous, index > 0);
                    enable(next, index + 1 < pageCount);
                }
                return;
            }
            int count = done.getResult().second;
            pageCount = count;
            index = target;
            current = done.getResult().first;
            page.setImageBitmap(current);
            number.setText(getResources().getString(R.string.pdf_page,index+1,count));
            page.setContentDescription(number.getText());
            previous.setVisibility(count > 1 ? VISIBLE : GONE);
            next.setVisibility(count > 1 ? VISIBLE : GONE);
            enable(previous,index > 0);
            enable(next,index+1 < count);
        });
    }

    int position() { return index; }

    void release() {
        request++;
        page.setImageDrawable(null);
        current = null;
    }
}
