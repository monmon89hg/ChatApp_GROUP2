package vn.edu.hcmute.group2.chatapp.data.media;

import android.content.Context;
import android.graphics.Bitmap;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

@RunWith(AndroidJUnit4.class)
public final class MediaFilesTest {
    private static final String MID = "12345678-1234-4abc-8abc-123456789012";
    private File temp(byte[] bytes) throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        File f = File.createTempFile("media-file-", ".bin", context.getCacheDir());
        try (FileOutputStream out = new FileOutputStream(f)) { out.write(bytes); }
        return f;
    }
    private Attachment inspect(File f, MessageType type) throws Exception {
        return MediaFiles.inspect(f, type, "uid", "group_test", MID, "attachment.bin");
    }
    @Test public void realImageDecodeNotExtensionDeterminesMimeAndDimensions() throws Exception {
        File f = temp(new byte[]{1});
        Bitmap bitmap = Bitmap.createBitmap(20, 10, Bitmap.Config.ARGB_8888);
        try {
            try (FileOutputStream out = new FileOutputStream(f)) { bitmap.compress(Bitmap.CompressFormat.PNG, 100, out); }
            Attachment a = inspect(f, MessageType.IMAGE);
            assertEquals("image/png", a.getMimeType()); assertEquals(Long.valueOf(20), a.getWidth());
            assertEquals(Long.valueOf(10), a.getHeight());
            assertThrows(AppException.class, () -> inspect(f, MessageType.VIDEO));
        } finally { bitmap.recycle(); f.delete(); }
    }
    @Test public void fakeImageAndMp4HeadersCannotPassDecoderGate() throws Exception {
        for (byte[] header : new byte[][]{{(byte)255,(byte)216,(byte)255,0},
                "0000ftypisom0123456789".getBytes(StandardCharsets.US_ASCII)}) {
            File f = temp(header);
            try {
                assertThrows(AppException.class, () -> inspect(f, MessageType.IMAGE));
                assertThrows(AppException.class, () -> inspect(f, MessageType.VIDEO));
                assertThrows(AppException.class, () -> inspect(f, MessageType.AUDIO));
            } finally { f.delete(); }
        }
    }
    @Test public void fileValidationRejectsBinaryTxtAndBrokenArchives() throws Exception {
        File text = temp("Xin chào\nHello\tworld".getBytes(StandardCharsets.UTF_8));
        File binary = temp(new byte[]{0, 1, 2, (byte)255});
        File brokenPdf = temp("%PDF-1.7\njust a fake header".getBytes(StandardCharsets.US_ASCII));
        File brokenZip = temp(new byte[]{80,75,3,4,0,0});
        try {
            assertEquals("text/plain", inspect(text, MessageType.FILE).getMimeType());
            assertThrows(AppException.class, () -> inspect(binary, MessageType.FILE));
            assertThrows(AppException.class, () -> inspect(brokenPdf, MessageType.FILE));
            assertThrows(AppException.class, () -> inspect(brokenZip, MessageType.FILE));
            try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(brokenZip))) {
                out.putNextEntry(new ZipEntry("readme.txt")); out.write("hello".getBytes(StandardCharsets.UTF_8)); out.closeEntry();
            }
            assertEquals("application/zip", inspect(brokenZip, MessageType.FILE).getMimeType());
        } finally { text.delete(); binary.delete(); brokenPdf.delete(); brokenZip.delete(); }
    }
    @Test public void uploadAcceptsOnlyMatchingDurablePrivateFolder() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        File dir = MediaFiles.directory(context, "uid", "group_test", MID);
        dir.mkdirs();
        File f = new File(dir, "attachment.txt");
        try {
            try (FileOutputStream out = new FileOutputStream(f)) { out.write(1); }
            assertEquals(f.getCanonicalFile(), MediaFiles.ownedFile(context, f.getPath(), "uid", "group_test", MID));
            assertThrows(AppException.class, () -> MediaFiles.ownedFile(context, f.getPath(), "otherUid", "group_test", MID));
        } finally { f.delete(); }
    }
}
