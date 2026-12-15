package vn.edu.hcmute.group2.chatapp.data.avatar;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import androidx.exifinterface.media.ExifInterface;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import vn.edu.hcmute.group2.chatapp.domain.AccountInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;

/** Decode at thumbnail resolution and bound the stream even when its length is unknown. */
public final class AvatarImages {
    private AvatarImages() {}

    static final class Picture {
        final byte[] bytes;
        final String mimeType;
        final Bitmap bitmap;

        Picture(byte[] bytes, String mimeType, Bitmap bitmap) {
            this.bytes = bytes;
            this.mimeType = mimeType;
            this.bitmap = bitmap;
        }
    }

    public static Bitmap preview(ContentResolver resolver, Uri uri) throws IOException, AppException {
        return read(resolver, uri).bitmap;
    }

    static Picture read(ContentResolver resolver, Uri uri) throws IOException, AppException {
        if (!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()) || !allowed(resolver.getType(uri))) {
            throw invalid();
        }
        try (InputStream stream = resolver.openInputStream(uri)) {
            if (stream == null) throw invalid();
            return decode(bounded(stream, AccountInput.AVATAR_LIMIT_BYTES));
        }
    }

    static byte[] bounded(InputStream stream, int limit) throws IOException, AppException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int length;
        while ((length = stream.read(buffer)) != -1) {
            if (bytes.size() + length > limit) throw invalid();
            bytes.write(buffer, 0, length);
        }
        return bytes.toByteArray();
    }

    static Picture decode(byte[] data) throws AppException {
        if (data.length == 0 || data.length > AccountInput.AVATAR_LIMIT_BYTES) throw invalid();
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || !allowed(bounds.outMimeType)) throw invalid();
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / options.inSampleSize > 384) {
            options.inSampleSize *= 2;
        }
        Bitmap bitmap = BitmapFactory.decodeByteArray(data, 0, data.length, options);
        if (bitmap == null) throw invalid();
        if ("image/jpeg".equals(bounds.outMimeType)) bitmap = orient(bitmap, data);
        return new Picture(data, bounds.outMimeType, bitmap);
    }

    private static Bitmap orient(Bitmap bitmap, byte[] data) {
        try {
            ExifInterface exif = new ExifInterface(new ByteArrayInputStream(data));
            if (!exif.isFlipped() && exif.getRotationDegrees() == 0) return bitmap;
            Matrix matrix = new Matrix();
            if (exif.isFlipped()) matrix.setScale(-1, 1);
            matrix.postRotate(exif.getRotationDegrees());
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        } catch (IOException malformedExif) {
            return bitmap;
        }
    }

    private static boolean allowed(String type) {
        return "image/jpeg".equals(type) || "image/png".equals(type) || "image/webp".equals(type);
    }

    private static AppException invalid() { return new AppException(ErrorCode.VALIDATION); }
}
