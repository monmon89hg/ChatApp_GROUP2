package vn.edu.hcmute.group2.chatapp.data.avatar;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;

@RunWith(AndroidJUnit4.class)
public class AvatarApiTest {
    private static final String FILE = "123e4567-e89b-42d3-a456-426614174000";
    private static final String PATH = "users/alice/" + FILE;
    private static final String STORAGE = AvatarApi.ORIGIN + "/storage/v1/object/";
    private static final String SIGNED = "sign/avatars-private/" + PATH + "?token=example";
    private static final AvatarRef PHOTO = new AvatarRef("SUPABASE", "avatars-private", PATH);

    private static final class Session implements AvatarApi.Session {
        boolean valid = true;
        @Override public String uid() { return "alice"; }
        @Override public String token(boolean refresh) { return refresh ? "new" : "old"; }
        @Override public void check() throws AppException {
            if (!valid) throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
    }

    private static byte[] image(Bitmap.CompressFormat type) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Bitmap bitmap = Bitmap.createBitmap(800, 400, Bitmap.Config.ARGB_8888);
        assertTrue(bitmap.compress(type, 90, bytes));
        return bytes.toByteArray();
    }

    @Test public void verifiesBinaryContentAndDecodesSmallPreviews() throws Exception {
        for (Bitmap.CompressFormat type : new Bitmap.CompressFormat[]{
                Bitmap.CompressFormat.JPEG, Bitmap.CompressFormat.PNG, Bitmap.CompressFormat.WEBP}) {
            AvatarImages.Picture decoded = AvatarImages.decode(image(type));
            assertTrue(decoded.bitmap.getWidth() <= 384);
            assertEquals(2 * decoded.bitmap.getHeight(), decoded.bitmap.getWidth());
        }
        assertThrows(AppException.class, () -> AvatarImages.decode(new byte[]{1, 2, 3, 4}));
        assertThrows(AppException.class, () -> AvatarImages.decode(new byte[2 * 1024 * 1024 + 1]));
    }

    @Test public void tokenRefreshIsBoundedAndOnlyFunctionReceivesCredentials() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        byte[] png = image(Bitmap.CompressFormat.PNG);
        AvatarApi api = new AvatarApi((url, method, token, type, body) -> {
            switch (calls.incrementAndGet()) {
                case 1:
                    assertEquals(AvatarApi.FUNCTION, url);
                    assertEquals("old", token);
                    throw new AppException(ErrorCode.UNAUTHENTICATED);
                case 2:
                    assertEquals(AvatarApi.FUNCTION, url);
                    assertEquals("POST", method);
                    assertEquals("new", token);
                    assertTrue(new String(body, StandardCharsets.UTF_8).contains("upload_user_avatar"));
                    return uploadReply();
                case 3:
                    assertEquals(STORAGE + "upload/" + SIGNED, url.toString());
                    assertEquals("PUT", method);
                    assertNull(token);
                    assertEquals("image/png", type);
                    assertArrayEquals(png, body);
                    return new byte[0];
                case 4:
                    assertEquals(AvatarApi.FUNCTION, url);
                    assertEquals("old", token);
                    String data = new String(body, StandardCharsets.UTF_8);
                    assertTrue(data.contains("download_user_avatar") && data.contains("alice") && data.contains(FILE));
                    return ("{\"downloadUrl\":\"" + STORAGE + SIGNED + "\",\"expiresIn\":300}")
                            .getBytes(StandardCharsets.UTF_8);
                default:
                    assertNull(token);
                    assertEquals("GET", method);
                    assertEquals(STORAGE + SIGNED, url.toString());
                    return png;
            }
        });
        Session session = new Session();
        assertEquals(PHOTO, api.upload(session, AvatarImages.decode(png)));
        assertArrayEquals(png, api.download(session, "alice", PHOTO));
        assertEquals(5, calls.get());
    }

    @Test public void logoutWhileSigningAbortsBeforeUpload() throws Exception {
        Session session = new Session();
        AvatarApi api = new AvatarApi((url, method, token, type, body) -> {
            assertEquals("POST", method);
            session.valid = false;
            return uploadReply();
        });
        AvatarImages.Picture picture = AvatarImages.decode(image(Bitmap.CompressFormat.PNG));
        AppException error = assertThrows(AppException.class, () -> api.upload(session, picture));
        assertEquals(ErrorCode.UNAUTHENTICATED, error.getError().getCode());
    }

    @Test public void logoutWhileDownloadingDoesNotDeliverBytes() {
        Session session = new Session();
        AvatarApi api = new AvatarApi((url, method, token, type, body) -> {
            if (method.equals("POST")) {
                return ("{\"downloadUrl\":\"" + STORAGE + SIGNED + "\"}").getBytes(StandardCharsets.UTF_8);
            }
            session.valid = false;
            return new byte[]{1};
        });
        AppException error = assertThrows(AppException.class, () -> api.download(session, "alice", PHOTO));
        assertEquals(ErrorCode.UNAUTHENTICATED, error.getError().getCode());
    }

    @Test public void repeatedUnauthorizedStopsAfterOneRefresh() {
        AtomicInteger calls = new AtomicInteger();
        AvatarApi api = new AvatarApi((url, method, token, type, body) -> {
            calls.incrementAndGet();
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        });
        assertThrows(AppException.class, () -> api.download(new Session(), "alice", PHOTO));
        assertEquals(2, calls.get());
    }

    private static byte[] uploadReply() {
        return ("{\"bucket\":\"avatars-private\",\"objectPath\":\"" + PATH
                + "\",\"uploadUrl\":\"" + STORAGE + "upload/" + SIGNED + "\"}").getBytes(StandardCharsets.UTF_8);
    }
}
