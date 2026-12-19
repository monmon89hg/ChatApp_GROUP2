package vn.edu.hcmute.group2.chatapp.ui.media;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import androidx.exifinterface.media.ExifInterface;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;

/** Shared bounded display decoder. EXIF changes display only, never uploaded bytes or retry identity. */
public final class MediaImages {
    private MediaImages() {}
    private interface Source { InputStream open() throws IOException; }
    public static Bitmap decode(File file, int maxPixels) throws IOException {
        return decode(() -> new FileInputStream(file), maxPixels);
    }
    public static Bitmap decode(ContentResolver resolver, Uri uri, int maxPixels) throws IOException {
        return decode(() -> resolver.openInputStream(uri), maxPixels);
    }
    private static Bitmap decode(Source source, int maxPixels) throws IOException {
        if (maxPixels <= 0) throw new IllegalArgumentException("Invalid display limit");
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = source.open()) {
            if (input == null) throw new IOException("Image unavailable");
            BitmapFactory.decodeStream(input, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0
                || (long) bounds.outWidth * bounds.outHeight > MediaInput.MAX_IMAGE_PIXELS)
            throw new IOException("Invalid image dimensions");
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (((long) bounds.outWidth + options.inSampleSize - 1) / options.inSampleSize
                * (((long) bounds.outHeight + options.inSampleSize - 1) / options.inSampleSize) > maxPixels)
            options.inSampleSize *= 2;
        Bitmap decoded;
        try (InputStream input = source.open()) {
            if (input == null) throw new IOException("Image unavailable");
            decoded = BitmapFactory.decodeStream(input, null, options);
        }
        if (decoded == null) throw new IOException("Invalid image");
        Matrix matrix = new Matrix();
        try (InputStream input = source.open()) {
            if (input != null) {
                ExifInterface exif = new ExifInterface(input);
                if (exif.isFlipped()) matrix.setScale(-1, 1);
                matrix.postRotate(exif.getRotationDegrees());
            }
        } catch (IOException malformedExif) {
            return decoded;
        }
        if (matrix.isIdentity()) return decoded;
        Bitmap oriented = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), matrix, true);
        if (oriented != decoded) decoded.recycle();
        return oriented;
    }
}
