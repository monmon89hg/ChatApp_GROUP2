package vn.edu.hcmute.group2.chatapp.ui.media;

import static org.junit.Assert.*;
import android.net.Uri;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class MediaViewerUriTest {
    private static final String PACKAGE="vn.edu.hcmute.group2.chatapp.local";
    private static final String BASE="content://"+PACKAGE+".media-files/media_viewer/";
    @Test public void onlyCurrentAccountPrivateCacheIsAccepted(){
        assertTrue(valid(BASE+"uid/viewer-test/image.png"));
        for(String url:new String[]{BASE+"other/viewer-test/image.png",BASE+"uid/../image.png",
                BASE+"uid/%2e%2e/image.png",BASE+"uid/a%2Fb/image.png",BASE+"uid/a/a%2Fb.png",
                BASE+"uid/a/image.png?token=secret",BASE+"uid/a/image.png#fragment",
                BASE+"uid/a/extra/image.png","file:///tmp/image.png",
                "content://wrong.media-files/media_viewer/uid/a/image.png"})assertFalse(url,valid(url));
    }
    @Test public void maximumAttachmentNameWithUniqueCachePrefixIsAccepted(){
        String name="a".repeat(116)+".pdf";
        assertTrue(valid(BASE+"uid/viewer-test/12345678-1234-4abc-8abc-123456789012-"+name));
    }
    @Test public void missingUriOrUnsafeAccountIsRejected(){
        assertFalse(MediaViewerActivity.validLocalUri(null,PACKAGE,"uid"));
        assertFalse(MediaViewerActivity.validLocalUri(Uri.parse(BASE+"uid/a/image.png"),PACKAGE,"../uid"));
    }
    private static boolean valid(String url){return MediaViewerActivity.validLocalUri(Uri.parse(url),PACKAGE,"uid");}
}
