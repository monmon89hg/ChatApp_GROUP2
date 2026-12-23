package vn.edu.hcmute.group2.chatapp.data.avatar;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.domain.AccountInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;

public class AvatarContractTest {
    private static final String ID = "123e4567-e89b-42d3-a456-426614174000";
    private static final String PATH = "users/alice/" + ID;
    private static final AvatarRef REF = new AvatarRef("SUPABASE", "avatars-private", PATH);
    private static final String ROOT = AvatarApi.ORIGIN + "/storage/v1/object/";
    private static final String SIGNED = "sign/avatars-private/" + PATH + "?token=example";

    @Test public void referenceMatchesOnlyItsOwnerAndBucket() {
        assertTrue(REF.belongsToUser("alice"));
        assertFalse(REF.belongsToUser("bob"));
        assertFalse(new AvatarRef("SUPABASE", "chat-media", PATH).belongsToUser("alice"));
        assertFalse(new AvatarRef("OTHER", "avatars-private", PATH).belongsToUser("alice"));
        assertFalse(new AvatarRef("SUPABASE", "avatars-private", PATH + "/other").belongsToUser("alice"));
        assertFalse(new AvatarRef("SUPABASE", "avatars-private", "users/alice/file").belongsToUser("alice"));
    }

    @Test public void identicalRefsCompareByContentAndNewImageRebinds() {
        assertEquals(REF, new AvatarRef("SUPABASE", "avatars-private", PATH));
        assertNotEquals(REF, new AvatarRef("SUPABASE", "avatars-private", PATH.replace("4000", "4001")));
    }

    @Test public void uploadAndDownloadUrlsAreDistinct() throws Exception {
        assertEquals(ROOT + SIGNED, AvatarApi.signedUrl(ROOT + SIGNED, REF, false).toString());
        assertEquals(ROOT + "upload/" + SIGNED,
                AvatarApi.signedUrl(ROOT + "upload/" + SIGNED, REF, true).toString());
        assertThrows(AppException.class, () -> AvatarApi.signedUrl(ROOT + SIGNED, REF, true));
        assertThrows(AppException.class, () -> AvatarApi.signedUrl(ROOT + "upload/" + SIGNED, REF, false));
    }

    @Test public void rejectsUntrustedLinksAndWrongPath() {
        String valid = ROOT + SIGNED;
        for (String url : new String[] {valid.replace("https:", "http:"), valid.replace(".co/", ".co.example/"),
                valid.replace("alice", "bob"), valid.replace("token=", "other="), valid + "#fragment",
                valid.replace("/sign/", "/sign/../sign/"), "invalid link"}) {
            assertThrows(AppException.class, () -> AvatarApi.signedUrl(url, REF, false));
        }
    }

    @Test public void checksActualByteCountAtTwoMiBBoundary() throws Exception {
        int limit = AccountInput.AVATAR_LIMIT_BYTES;
        assertEquals(2 * 1024 * 1024, limit);
        assertEquals(limit, AvatarImages.bounded(new ByteArrayInputStream(new byte[limit]), limit).length);
        assertThrows(AppException.class,
                () -> AvatarImages.bounded(new ByteArrayInputStream(new byte[limit + 1]), limit));
    }
}
