package vn.edu.hcmute.group2.chatapp.data.media;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;

public final class MediaFilesContractTest {
    @Test public void copyNeverWritesBeyondLimit() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        MediaFiles.copyBounded(new ByteArrayInputStream(new byte[8192]), out, 8192);
        assertEquals(8192, out.size());
        out.reset();
        try { MediaFiles.copyBounded(new ByteArrayInputStream(new byte[8193]), out, 8192); fail(); }
        catch (AppException e) { assertEquals(ErrorCode.VALIDATION, e.getError().getCode()); }
        assertTrue(out.size() <= 8192);
        try { MediaFiles.copyBounded(new ByteArrayInputStream(new byte[0]), out, 8192); fail(); }
        catch (AppException e) { assertEquals(ErrorCode.VALIDATION, e.getError().getCode()); }
    }
    @Test public void filenameIsSanitizedAndCanonicalExtensionIsUsed() {
        for (String name : new String[]{"../../photo.gif", "a\\b.png", "https://secret?token=x", "", null,
                "Vietnamese_ảnh.txt", "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"}) {
            String result = MediaFiles.sanitizeName(name, ".jpg");
            assertTrue(result, MediaInput.validFileName(result));
            assertTrue(result.endsWith(".jpg"));
        }
    }
    @Test public void sniffSupportedHeadersAndRejectNonMp4Containers() {
        byte[] png = {(byte)137,80,78,71,13,10,26,10};
        assertEquals("image/png", MediaFiles.sniff(png, png.length));
        byte[] jpg = {(byte)255,(byte)216,(byte)255};
        assertEquals("image/jpeg", MediaFiles.sniff(jpg, jpg.length));
        assertHeader("RIFF1234WEBP", "image/webp");
        assertHeader("0000ftypisom", "video/mp4");
        assertHeader("0000ftypM4A ", "video/mp4");
        assertHeader("0000ftypqt  ", "application/octet-stream");
        assertHeader("%PDF-1.7", "application/pdf");
        byte[] zip = {80,75,3,4};
        assertEquals("application/zip", MediaFiles.sniff(zip, zip.length));
        assertHeader("GIF89a", null);
        assertNull(MediaFiles.sniff(new byte[0], 0));
    }
    private void assertHeader(String header, String expected) {
        byte[] bytes = header.getBytes(StandardCharsets.US_ASCII);
        assertEquals(expected, MediaFiles.sniff(bytes, bytes.length));
    }
}
