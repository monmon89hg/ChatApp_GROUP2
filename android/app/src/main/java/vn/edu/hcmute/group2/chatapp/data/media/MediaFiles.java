package vn.edu.hcmute.group2.chatapp.data.media;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.provider.OpenableColumns;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import java.io.*;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Picker permissions are temporary. Queue only validated bytes in filesDir, never the picker URI. */
public final class MediaFiles {
    private static final ExecutorService IO = Executors.newFixedThreadPool(2);
    private MediaFiles() {}

    public static Task<String> prepare(Context context, Uri source, MessageType type,
                                       String uid, String cid, String mid) {
        return prepare(context, source, type, uid, cid, mid, false);
    }

    public static final class TooLarge extends IOException {}
    private static AppException oversized() {
        return new AppException(ErrorCode.VALIDATION, new TooLarge());
    }

    public static final class PhotoTooLarge extends IOException {}

    public static Task<String> prepare(Context context, Uri source, MessageType type,
                                       String uid, String cid, String mid, boolean optimize) {
        Context app = context.getApplicationContext();
        boolean shrink = optimize && type == MessageType.IMAGE;
        // The larger local input budget is only for downsampling. Upload limits never change.
        int inputLimit = shrink ? 20 * 1024 * 1024 : MediaInput.limitBytes(type);
        return Tasks.call(IO, () -> {
            if (source == null || !MediaInput.validIds(cid, mid, uid) || MediaInput.limitBytes(type) == 0)
                throw invalid();
            File dir = directory(app, uid, cid, mid);
            File temporary = null;
            try {
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException();
                temporary = File.createTempFile("copy-", ".part", dir);
                String display = "attachment";
                try (Cursor cursor = app.getContentResolver().query(source,
                        new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        int name = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        if (name >= 0 && !cursor.isNull(name)) display = cursor.getString(name);
                        int size = cursor.getColumnIndex(OpenableColumns.SIZE);
                        if (size >= 0 && !cursor.isNull(size) && cursor.getLong(size) > inputLimit) {
                            if (type == MessageType.IMAGE && !shrink) throw new PhotoTooLarge();
                            throw oversized();
                        }
                    }
                }
                try (InputStream in = app.getContentResolver().openInputStream(source);
                     FileOutputStream out = new FileOutputStream(temporary)) {
                    if (in == null) throw invalid();
                    copyBounded(in, out, inputLimit);
                    out.getFD().sync();
                }
                if (shrink) optimizePhoto(temporary);
                // Resolver MIME/extension are hints only: inspect the copied, stable bytes instead.
                Attachment metadata = inspect(temporary, type, uid, cid, mid, "attachment");
                String name = sanitizeName(display, extension(metadata.getMimeType()));
                File target = new File(dir, name);
                // Never replace bytes already bound to a queued message ID.
                if (target.exists() || !temporary.renameTo(target)) throw invalid();
                return target.getCanonicalPath();
            } catch (PhotoTooLarge e) {
                throw e;
            } catch (IOException | SecurityException | IllegalArgumentException e) {
                throw invalid();
            } finally {
                if (temporary != null && temporary.exists()) temporary.delete();
            }
        });
    }

    // Only called before a private outbox file is finalized. Never touch a provider URI or a retry.
    private static void optimizePhoto(File copy) throws IOException, AppException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(copy.getPath(), bounds);
        if (!MediaInput.supportedMime(MessageType.IMAGE, bounds.outMimeType)) throw invalid();
        if (Math.max(bounds.outWidth, bounds.outHeight) <= 1600
                && copy.length() <= MediaInput.IMAGE_LIMIT_BYTES) return;
        Bitmap decoded = PhotoDecoder.decode(copy, 3_200_000);
        Bitmap output = decoded;
        try {
            int longest = Math.max(decoded.getWidth(), decoded.getHeight());
            if (longest > 1600) {
                float ratio = 1600f / longest;
                output = Bitmap.createScaledBitmap(decoded, Math.max(1, Math.round(decoded.getWidth() * ratio)),
                        Math.max(1, Math.round(decoded.getHeight() * ratio)), true);
            }
            Bitmap.CompressFormat format = output.hasAlpha() ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG;
            try (FileOutputStream stream = new FileOutputStream(copy)) {
                if (!output.compress(format, 86, stream)) throw invalid();
                stream.getFD().sync();
            }
        } finally {
            if (output != decoded) output.recycle();
            decoded.recycle();
        }
    }

    static File directory(Context context, String uid, String cid, String mid) {
        return new File(new File(new File(new File(context.getFilesDir(), "media-outbox"), uid), cid), mid);
    }

    /** Outbox calls this off the UI thread after checking Room ownership. Never delete picker URIs. */
    public static void discard(Context context, String path, String uid, String cid, String mid) {
        if (context != null && path != null) deletePrivateCopy(context, path, uid, cid, mid);
    }

    public static void deletePrivateCopy(Context context, String path, String uid, String cid, String mid) {
        try {
            File file = ownedFile(context, path, uid, cid, mid);
            if (file.delete()) {
                // Only this message's directory, and only if empty.
                file.getParentFile().delete();
            }
        } catch (AppException | SecurityException ignored) {
            // Missing files and paths outside this exact account/room/message are left alone.
        }
    }

    public static File ownedFile(Context context, String path, String uid, String cid, String mid) throws AppException {
        if (!MediaInput.validIds(cid, mid, uid) || path == null) throw invalid();
        try {
            File file = new File(path).getCanonicalFile();
            if (!file.isFile() || !directory(context, uid, cid, mid).getCanonicalFile().equals(file.getParentFile())
                    || !MediaInput.validFileName(file.getName())) throw invalid();
            return file;
        } catch (IOException | SecurityException e) { throw invalid(); }
    }

    static Attachment inspect(File file, MessageType type, String uid, String cid, String mid,
                              String name) throws AppException {
        if (!MediaInput.validIds(cid, mid, uid) || file.length() <= 0
                || file.length() > MediaInput.limitBytes(type)) throw invalid();
        try {
            byte[] header = new byte[64];
            int n;
            try (InputStream in = new FileInputStream(file)) { n = in.read(header); }
            String mime = sniff(header, n);
            Long duration = null, width = null, height = null;
            if (type == MessageType.IMAGE) {
                if (!MediaInput.supportedMime(type, mime)) throw invalid();
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(file.getPath(), bounds);
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0
                        || (long) bounds.outWidth * bounds.outHeight > MediaInput.MAX_IMAGE_PIXELS
                        || !mime.equals(bounds.outMimeType)) throw invalid();
                BitmapFactory.Options decode = new BitmapFactory.Options();
                decode.inSampleSize = 1;
                while ((long) (bounds.outWidth / decode.inSampleSize) * (bounds.outHeight / decode.inSampleSize) > 2_000_000)
                    decode.inSampleSize *= 2;
                Bitmap bitmap = BitmapFactory.decodeFile(file.getPath(), decode);
                if (bitmap == null) throw invalid();
                bitmap.recycle();
                width = (long) bounds.outWidth; height = (long) bounds.outHeight;
            } else if (type == MessageType.VIDEO || type == MessageType.AUDIO) {
                if (!"video/mp4".equals(mime)) throw invalid();
                long[] details = inspectMp4(file, type);
                duration = details[0];
                if (type == MessageType.VIDEO) { width = details[1]; height = details[2]; }
                else mime = "audio/mp4";
            } else if (type == MessageType.FILE) {
                if (mime == null) { validateText(file); mime = "text/plain"; }
                if (!MediaInput.supportedMime(type, mime)) throw invalid();
                if ("application/pdf".equals(mime)) validatePdf(file);
                if ("application/zip".equals(mime)) validateZip(file);
            } else throw invalid();
            Attachment result = new Attachment("SUPABASE", MediaInput.BUCKET,
                    MediaInput.objectPath(cid, mid, uid), name, mime, file.length(), duration, width, height);
            if (!MediaInput.validAttachment(cid, mid, uid, type, result)) throw invalid();
            return result;
        } catch (IOException | RuntimeException e) { throw invalid(); }
    }

    /** Header sniff is only the first gate; images/MP4/text get an additional decoder/metadata gate. */
    static String sniff(byte[] b, int n) {
        if (n >= 3 && (b[0] & 255) == 255 && (b[1] & 255) == 216 && (b[2] & 255) == 255) return "image/jpeg";
        if (n >= 8 && b[0] == (byte)137 && b[1] == 80 && b[2] == 78 && b[3] == 71
                && b[4] == 13 && b[5] == 10 && b[6] == 26 && b[7] == 10) return "image/png";
        if (n >= 12 && ascii(b, 0, "RIFF") && ascii(b, 8, "WEBP")) return "image/webp";
        if (n >= 12 && ascii(b, 4, "ftyp")) {
            String brand = new String(b, 8, 4, StandardCharsets.US_ASCII);
            return brand.matches("isom|iso[2-9]|mp4[12]|avc1|M4A |M4V ") ? "video/mp4" : "application/octet-stream";
        }
        if (n >= 5 && ascii(b, 0, "%PDF-")) return "application/pdf";
        if (n >= 4 && b[0] == 80 && b[1] == 75 && ((b[2] == 3 && b[3] == 4)
                || (b[2] == 5 && b[3] == 6))) return "application/zip";
        return null;
    }

    private static boolean ascii(byte[] b, int offset, String value) {
        for (int i = 0; i < value.length(); i++) if (b[offset + i] != value.charAt(i)) return false;
        return true;
    }

    private static long[] inspectMp4(File file, MessageType type) throws IOException, AppException {
        MediaExtractor extractor = new MediaExtractor();
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            extractor.setDataSource(file.getPath());
            boolean video = false, audio = false;
            long width = 0, height = 0;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat format = extractor.getTrackFormat(i);
                String mime = format.getString(MediaFormat.KEY_MIME);
                if ("video/avc".equals(mime) && !video && type == MessageType.VIDEO) {
                    video = true;
                    width = format.getInteger(MediaFormat.KEY_WIDTH);
                    height = format.getInteger(MediaFormat.KEY_HEIGHT);
                } else if ("audio/mp4a-latm".equals(mime) && !audio) audio = true;
                else throw invalid();
                extractor.selectTrack(i);
                if (extractor.getSampleTime() < 0) throw invalid();
                extractor.unselectTrack(i);
            }
            if (!audio || (type == MessageType.VIDEO && !video)) throw invalid();
            retriever.setDataSource(file.getPath());
            String raw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            long duration = raw == null ? 0 : Long.parseLong(raw);
            return new long[]{duration, width, height};
        } finally { extractor.release(); retriever.release(); }
    }

    private static void validatePdf(File file) throws IOException, AppException {
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            byte[] header = new byte[8];
            in.readFully(header);
            String version = new String(header, StandardCharsets.US_ASCII);
            if (!version.matches("%PDF-[12]\\.[0-9]")) throw invalid();
            byte[] tail = new byte[(int) Math.min(4096, file.length())];
            in.seek(file.length() - tail.length);
            in.readFully(tail);
            if (!new String(tail, StandardCharsets.ISO_8859_1).contains("%%EOF")) throw invalid();
        }
    }

    private static void validateZip(File file) throws IOException, AppException {
        // Validate the central directory; never extract or execute untrusted archive contents.
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(file)) {
            java.util.Enumeration<? extends java.util.zip.ZipEntry> entries = zip.entries();
            int count = 0;
            while (entries.hasMoreElements()) {
                entries.nextElement();
                if (++count > 10_000) throw invalid();
            }
        }
    }

    private static void validateText(File file) throws IOException, AppException {
        // UTF-8 REPORT rejects arbitrary binary rather than labelling an unknown extension as TXT.
        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT))) {
            char[] chars = new char[8192];
            int count;
            while ((count = reader.read(chars)) != -1) for (int i = 0; i < count; i++) {
                char c = chars[i];
                if ((c < 32 && c != '\n' && c != '\r' && c != '\t') || c == 127) throw invalid();
            }
        } catch (CharacterCodingException e) { throw invalid(); }
    }

    static void copyBounded(InputStream in, OutputStream out, long limit) throws IOException, AppException {
        long total = 0;
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) != -1) {
            total += n;
            if (total > limit) throw oversized();
            out.write(buffer, 0, n);
        }
        if (total == 0) throw invalid();
    }

    static String sanitizeName(String display, String extension) {
        String base = display == null ? "attachment" : display;
        int dot = base.lastIndexOf('.');
        if (dot > 0) base = base.substring(0, dot);
        base = base.replaceAll("[^A-Za-z0-9_-]", "_").replaceAll("_+", "_");
        if (base.isEmpty() || !Character.isLetterOrDigit(base.charAt(0))) base = "attachment_" + base;
        if (base.length() > 100) base = base.substring(0, 100);
        return base + extension;
    }

    private static String extension(String mime) {
        switch (mime) {
            case "image/jpeg": return ".jpg";
            case "image/png": return ".png";
            case "image/webp": return ".webp";
            case "video/mp4": return ".mp4";
            case "audio/mp4": return ".m4a";
            case "application/pdf": return ".pdf";
            case "application/zip": return ".zip";
            default: return ".txt";
        }
    }
    private static AppException invalid() { return new AppException(ErrorCode.VALIDATION); }
}
