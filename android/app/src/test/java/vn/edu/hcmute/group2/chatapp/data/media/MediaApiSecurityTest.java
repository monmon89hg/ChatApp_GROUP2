package vn.edu.hcmute.group2.chatapp.data.media;

import org.junit.Test;
import static org.junit.Assert.*;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;

public final class MediaApiSecurityTest {
    private static final String CID = "group_test";
    private static final String MID = "12345678-1234-4abc-8abc-123456789012";
    private String url(boolean upload) {
        return MediaApi.ORIGIN + "/storage/v1/object/" + (upload ? "upload/" : "")
                + "sign/chat-media/" + CID + "/" + MID + "/uid/" + MID + "?token=short_lived";
    }
    @Test public void acceptsOnlyExactUploadAndDownloadPaths() throws Exception {
        assertEquals(url(true), MediaApi.signedUrl(url(true), CID, MID, "uid", true).toString());
        assertEquals(url(false), MediaApi.downloadUrl(url(false), CID, MID).toString());
        rejected(url(true), false);
        rejected(url(false), true);
    }
    @Test public void rejectsOriginUserinfoRedirectAndEncodingTricks() {
        for (String candidate : new String[]{
                url(true).replace("https:", "http:"),
                url(true).replace(".supabase.co/", ".supabase.co.evil/"),
                url(true).replace("https://", "https://evil@"),
                url(true).replace(".supabase.co/", ".supabase.co:443/"),
                url(true).replace("/uid/", "/%75id/"),
                url(true).replace("/uid/", "/uid/../"),
                url(true).replace("chat-media", "public"),
                url(true) + "#secret", url(true).replace("uid", "anotherUid"),
                url(true).replace("?token=short_lived", ""),
                url(true) + "&token=second", url(true).replace("token=short_lived", "token=")}) rejected(candidate, true);
    }
    @Test public void downloadCannotSubstituteConversationMessageOrFileId() {
        for (String candidate : new String[]{url(false).replace("group_test", "group_other"),
                url(false).replace("/uid/" + MID, "/uid/other-file"),
                url(false).replace("/uid/", "/uid/extra/")}) {
            try { MediaApi.downloadUrl(candidate, CID, MID); fail("accepted foreign path"); }
            catch (AppException e) { assertEquals(ErrorCode.VALIDATION, e.getError().getCode()); }
        }
    }
    private void rejected(String candidate, boolean upload) {
        try { MediaApi.signedUrl(candidate, CID, MID, "uid", upload); fail("accepted untrusted URL"); }
        catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.getError().getCode());
            assertEquals("VALIDATION", e.getMessage());
            assertNull(e.getCause());
        }
    }
}
