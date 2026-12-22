package vn.edu.hcmute.group2.chatapp.data.media;

import static org.junit.Assert.*;
import android.content.Context;
import android.graphics.Bitmap;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.UUID;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

public final class VideoPosterTest {
    @Test public void posterIsSmallBoundedAndOwned() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String cid = "group_" + UUID.randomUUID(), mid = UUID.randomUUID().toString();
        File samples = new File(app.getCacheDir(), "poster-" + mid);
        File dir = MediaFiles.directory(app, "alice", cid, mid);
        File video = new File(dir, "sample.mp4");
        try {
            Tv4SyntheticMediaFixtures.ensure(samples);
            assertTrue(dir.mkdirs());
            Files.copy(new File(samples, Tv4SyntheticMediaFixtures.name(MessageType.VIDEO)).toPath(),
                    video.toPath());
            assertNull(VideoPoster.create(app, video.getPath(), "bob", cid, mid));
            byte[] jpeg = VideoPoster.create(app, video.getPath(), "alice", cid, mid);
            assertNotNull(jpeg);
            assertTrue(jpeg.length <= VideoPoster.MAX_BYTES && jpeg.length < video.length());
            Bitmap result = VideoPoster.decode(jpeg);
            assertTrue(result.getWidth() <= 384 && result.getHeight() <= 384);
            result.recycle();
        } finally {
            MediaFiles.discard(app, video.getPath(), "alice", cid, mid);
            File[] files = samples.listFiles();
            if (files != null) for (File file : files) file.delete();
            samples.delete();
        }
    }

    @Test public void rejectsMissingMalformedAndOversizedPreviews() {
        for (byte[] data : new byte[][]{null, new byte[0], new byte[100], new byte[16385]}) {
            try {
                VideoPoster.decode(data);
                fail("Unexpected preview");
            } catch (IOException expected) { /* placeholder instead of a video download */ }
        }
    }
}
