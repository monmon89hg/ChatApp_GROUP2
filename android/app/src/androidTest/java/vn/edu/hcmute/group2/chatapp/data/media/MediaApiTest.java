package vn.edu.hcmute.group2.chatapp.data.media;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import static org.junit.Assert.*;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Fully offline transport tests; never contact Supabase or Firebase. */
@RunWith(AndroidJUnit4.class)
public final class MediaApiTest {
    private static final String CID = "group_test", UID = "uid";
    private static final String MID = "12345678-1234-4abc-8abc-123456789012";
    private static final class Session implements MediaApi.Session {
        boolean active = true;
        final List<Boolean> refreshes = new ArrayList<>();
        @Override public String uid() { return UID; }
        @Override public String token(boolean refresh) { refreshes.add(refresh); return "firebase-secret"; }
        @Override public void check() throws AppException { if (!active) throw new AppException(ErrorCode.UNAUTHENTICATED); }
    }
    private Attachment expected() {
        return new Attachment("SUPABASE", "chat-media", MediaInput.objectPath(CID, MID, UID),
                "picture.jpg", "image/jpeg", 3, null, 2L, 2L);
    }
    private byte[] confirmed() {
        return ("{\"attachment\":{\"provider\":\"SUPABASE\",\"bucket\":\"chat-media\",\"objectPath\":\""
                + expected().getObjectPath() + "\",\"fileName\":\"picture.jpg\",\"mimeType\":\"image/jpeg\","
                + "\"sizeBytes\":3,\"durationMs\":null,\"width\":2,\"height\":2}}").getBytes(StandardCharsets.UTF_8);
    }
    private byte[] permission() {
        return ("{\"bucket\":\"chat-media\",\"objectPath\":\"" + expected().getObjectPath()
                + "\",\"uploadUrl\":\"" + MediaApi.ORIGIN + "/storage/v1/object/upload/sign/chat-media/"
                + expected().getObjectPath() + "?token=signed-secret\",\"token\":\"signed-secret\"}")
                .getBytes(StandardCharsets.UTF_8);
    }
    private String action(byte[] body) {
        try { return new JSONObject(new String(body, StandardCharsets.UTF_8)).getString("action"); }
        catch (Exception e) { throw new AssertionError(e); }
    }
    private File file() throws Exception {
        File f = File.createTempFile("media-test-", ".jpg");
        try (FileOutputStream out = new FileOutputStream(f)) { out.write(new byte[]{1,2,3}); }
        return f;
    }
    @Test public void existingConfirmedObjectSkipsPut() throws Exception {
        Session session = new Session();
        MediaApi api = new MediaApi((uri, method, bearer, mime, body, file, ignored) -> {
            assertEquals(MediaApi.FUNCTION, uri);
            assertEquals("confirm_chat_attachment", action(body));
            assertEquals("firebase-secret", bearer);
            assertNull(file);
            return confirmed();
        });
        File f = file();
        try { assertTrue(MediaInput.attachmentsEqual(expected(), api.upload(session, CID, MID, MessageType.IMAGE, f, expected()))); }
        finally { f.delete(); }
        assertEquals(1, session.refreshes.size());
    }
    @Test public void confirm404ThenSignedPutThenConfirmNoBearerOnStorage() throws Exception {
        Session session = new Session();
        List<String> actions = new ArrayList<>();
        MediaApi api = new MediaApi((uri, method, bearer, mime, body, f, ignored) -> {
            if ("PUT".equals(method)) {
                actions.add("PUT"); assertNull(bearer); assertNull(body); assertNotNull(f);
                assertEquals("image/jpeg", mime); return new byte[0];
            }
            String action = action(body); actions.add(action);
            assertEquals("firebase-secret", bearer);
            if (actions.size() == 1) throw new AppException(ErrorCode.NOT_FOUND);
            return "upload_chat_attachment".equals(action) ? permission() : confirmed();
        });
        File f = file();
        try { assertTrue(MediaInput.attachmentsEqual(expected(), api.upload(session, CID, MID, MessageType.IMAGE, f, expected()))); }
        finally { f.delete(); }
        assertEquals(java.util.Arrays.asList("confirm_chat_attachment", "upload_chat_attachment", "PUT", "confirm_chat_attachment"), actions);
    }
    @Test public void only401RefreshesOnce() throws Exception {
        Session session = new Session();
        final int[] count = {0};
        MediaApi api = new MediaApi((uri, method, bearer, mime, body, file, ignored) -> {
            if (++count[0] == 1) throw new AppException(ErrorCode.UNAUTHENTICATED);
            return confirmed();
        });
        File f = file();
        try { api.upload(session, CID, MID, MessageType.IMAGE, f, expected()); } finally { f.delete(); }
        assertEquals(java.util.Arrays.asList(false, true), session.refreshes);
        assertEquals(2, count[0]);
    }
    @Test public void permanentErrorDoesNotRefreshOrUpload() throws Exception {
        Session session = new Session();
        AppException original = new AppException(ErrorCode.PERMISSION_DENIED);
        MediaApi api = new MediaApi((uri, method, bearer, mime, body, file, ignored) -> { throw original; });
        File f = file();
        try { api.upload(session, CID, MID, MessageType.IMAGE, f, expected()); fail(); }
        catch (AppException e) { assertSame(original, e); }
        finally { f.delete(); }
        assertEquals(java.util.Arrays.asList(false), session.refreshes);
    }
    @Test public void lostPutAckOr409CanReuseConfirmedObject() throws Exception {
        for (ErrorCode lost : new ErrorCode[]{ErrorCode.NETWORK, ErrorCode.CONFLICT}) {
            Session session = new Session();
            final int[] count = {0};
            MediaApi api = new MediaApi((uri, method, bearer, mime, body, file, ignored) -> {
                if (++count[0] == 1) throw new AppException(ErrorCode.NOT_FOUND);
                if ("PUT".equals(method)) throw new AppException(lost);
                return "upload_chat_attachment".equals(action(body)) ? permission() : confirmed();
            });
            File f = file();
            try { assertTrue(MediaInput.attachmentsEqual(expected(), api.upload(session, CID, MID, MessageType.IMAGE, f, expected()))); }
            finally { f.delete(); }
        }
    }
    @Test public void failedRecoveryKeepsOriginalUploadError() throws Exception {
        Session session = new Session();
        AppException original = new AppException(ErrorCode.CONFLICT);
        MediaApi api = new MediaApi((uri, method, bearer, mime, body, file, ignored) -> {
            if ("PUT".equals(method)) throw original;
            if ("upload_chat_attachment".equals(action(body))) return permission();
            throw new AppException(ErrorCode.NOT_FOUND);
        });
        File f = file();
        try { api.upload(session, CID, MID, MessageType.IMAGE, f, expected()); fail(); }
        catch (AppException e) { assertSame(original, e); }
        finally { f.delete(); }
    }
    @Test public void sessionSwitchAfterFunctionStopsBeforePut() throws Exception {
        Session session = new Session();
        final int[] count = {0};
        MediaApi api = new MediaApi((uri, method, bearer, mime, body, file, ignored) -> {
            if (++count[0] == 1) throw new AppException(ErrorCode.NOT_FOUND);
            session.active = false;
            return permission();
        });
        File f = file();
        try { api.upload(session, CID, MID, MessageType.IMAGE, f, expected()); fail(); }
        catch (AppException e) { assertEquals(ErrorCode.UNAUTHENTICATED, e.getError().getCode()); }
        finally { f.delete(); }
        assertEquals(2, count[0]);
    }
}
