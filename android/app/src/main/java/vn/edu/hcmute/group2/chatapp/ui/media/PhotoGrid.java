package vn.edu.hcmute.group2.chatapp.ui.media;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.CancellationSignal;
import android.provider.MediaStore;
import android.util.LruCache;
import android.util.Size;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import vn.edu.hcmute.group2.chatapp.R;

/** Reads only photos visible to the current process. Thumbnails never leave the tray. */
final class PhotoGrid extends RecyclerView.Adapter<PhotoGrid.Tile> {
    private static final ExecutorService IO = Executors.newFixedThreadPool(3);
    private final Consumer<Uri> choose;
    private final LruCache<Uri, Bitmap> cache = new LruCache<Uri, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(Uri key, Bitmap value) { return value.getAllocationByteCount(); }
    };
    private List<Uri> photos = Collections.emptyList();
    private int generation;

    static final class Albums {
        final List<Uri> all = new ArrayList<>();
        final Map<String, List<Uri>> folders = new LinkedHashMap<>();
    }

    static Albums query(ContentResolver resolver, CancellationSignal cancel) throws IOException {
        Uri album = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String[] columns = {MediaStore.Images.Media._ID, MediaStore.Images.Media.BUCKET_DISPLAY_NAME};
        String where = MediaStore.Images.Media.MIME_TYPE + " IN (?,?,?)";
        String[] formats = {"image/jpeg", "image/png", "image/webp"};
        Albums result = new Albums();
        try (Cursor c = resolver.query(album, columns, where, formats,
                MediaStore.Images.Media.DATE_ADDED + " DESC, _id DESC", cancel)) {
            if (c == null) throw new IOException("No photo provider");
            while (c.moveToNext()) {
                cancel.throwIfCanceled();
                Uri image = ContentUris.withAppendedId(album, c.getLong(0));
                result.all.add(image);
                String bucket = c.getString(1);
                if (bucket != null && !bucket.isEmpty()) {
                    result.folders.computeIfAbsent(bucket, ignored -> new ArrayList<>()).add(image);
                }
            }
        }
        return result;
    }

    PhotoGrid(Consumer<Uri> choose) { this.choose = choose; }

    void show(List<Uri> items) {
        generation++;
        int previous = photos.size();
        photos = items;
        if (previous > 0) notifyItemRangeRemoved(0, previous);
        if (!items.isEmpty()) notifyItemRangeInserted(0, items.size());
    }

    void clear() {
        show(Collections.emptyList());
        cache.evictAll();
    }

    static final class Tile extends RecyclerView.ViewHolder {
        final ImageView image;
        Future<?> work;
        CancellationSignal cancel;
        Tile(ImageView image) { super(image); this.image = image; }

        void reset() {
            if (cancel != null) cancel.cancel();
            if (work != null) work.cancel(false);
            work = null;
            cancel = null;
            image.setImageDrawable(null);
            image.setOnClickListener(null);
        }
    }

    @NonNull @Override public Tile onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        ImageView image = new androidx.appcompat.widget.AppCompatImageView(parent.getContext()) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int width = MeasureSpec.getSize(widthSpec);
                setMeasuredDimension(width, width);
            }
        };
        image.setLayoutParams(new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setPadding(1, 1, 1, 1);
        image.setBackgroundColor(ContextCompat.getColor(parent.getContext(), R.color.chat_bubble_received));
        return new Tile(image);
    }

    @Override public void onBindViewHolder(@NonNull Tile tile, int position) {
        tile.reset();
        Uri uri = photos.get(position);
        ImageView image = tile.image;
        image.setContentDescription(image.getContext().getString(R.string.tray_photo, position + 1));
        image.setOnClickListener(v -> choose.accept(uri));
        Bitmap hit = cache.get(uri);
        if (hit != null) { image.setImageBitmap(hit); return; }
        ContentResolver resolver = image.getContext().getApplicationContext().getContentResolver();
        int epoch = generation;
        CancellationSignal signal = new CancellationSignal();
        tile.cancel = signal;
        tile.work = IO.submit(() -> {
            if (signal.isCanceled()) return;
            try {
                Bitmap thumbnail = Build.VERSION.SDK_INT >= 29
                        ? resolver.loadThumbnail(uri, new Size(340, 340), signal)
                        : MediaImages.decode(resolver, uri, 120_000);
                if (signal.isCanceled()) return;
                image.post(() -> {
                    if (generation != epoch || signal.isCanceled()) return;
                    cache.put(uri, thumbnail);
                    image.setImageBitmap(thumbnail);
                });
            } catch (IOException | RuntimeException ignored) {
                image.post(() -> {
                    if (generation == epoch && !signal.isCanceled()) image.setImageResource(R.drawable.ic_account_photo);
                });
            }
        });
    }

    @Override public int getItemCount() { return photos.size(); }
    @Override public void onViewRecycled(@NonNull Tile tile) { tile.reset(); }
}
