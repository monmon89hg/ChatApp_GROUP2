package vn.edu.hcmute.group2.chatapp.data.media;

import static org.junit.Assert.*;
import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Synthetic image/AVC+AAC/AAC/text fixtures, local only; no auth or cloud writes. */
@RunWith(AndroidJUnit4.class)
public final class Tv4SyntheticMediaFixturesTest {
    @Test public void allFourFixturesAreValidAndResumeKeepsExactBytes() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String cid="group_"+UUID.randomUUID(),mid=UUID.randomUUID().toString();
        File directory=new File(context.getCacheDir(),"tv4-synthetic-"+cid);
        Tv4SyntheticMediaFixtures.ensure(directory);
        Map<MessageType,byte[]> originals=new HashMap<>();
        for(MessageType type:new MessageType[]{MessageType.IMAGE,MessageType.VIDEO,MessageType.AUDIO,MessageType.FILE}){
            File file=new File(directory,Tv4SyntheticMediaFixtures.name(type));
            Attachment a=MediaFiles.inspect(file,type,"alice",cid,mid,file.getName());
            assertTrue(type.name(),MediaInput.validAttachment(cid,mid,"alice",type,a));
            originals.put(type,Files.readAllBytes(file.toPath()));
        }
        Tv4SyntheticMediaFixtures.ensure(directory);
        for(MessageType type:originals.keySet())assertArrayEquals(type.name(),originals.get(type),
                Files.readAllBytes(new File(directory,Tv4SyntheticMediaFixtures.name(type)).toPath()));
    }
}
