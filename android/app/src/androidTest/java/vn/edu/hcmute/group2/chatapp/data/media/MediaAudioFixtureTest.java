package vn.edu.hcmute.group2.chatapp.data.media;

import static org.junit.Assert.*;
import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Generates silence with the encoder; never opens or records the user's microphone. */
@RunWith(AndroidJUnit4.class)
public final class MediaAudioFixtureTest {
    @Test public void realAacM4aCanBePreparedWithoutMicrophone() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File file=File.createTempFile("silent-aac-",".m4a",context.getCacheDir());
        encodeSilence(file);
        String mid=UUID.randomUUID().toString(),cid="group_"+UUID.randomUUID();
        String path=Tasks.await(MediaFiles.prepare(context,Uri.fromFile(file),MessageType.AUDIO,"alice",cid,mid),30,TimeUnit.SECONDS);
        File prepared=MediaFiles.ownedFile(context,path,"alice",cid,mid);
        Attachment attachment=MediaFiles.inspect(prepared,MessageType.AUDIO,"alice",cid,mid,prepared.getName());
        assertEquals("audio/mp4",attachment.getMimeType());
        assertTrue(attachment.getDurationMs()>0&&attachment.getDurationMs()<=60000);
        assertNull(attachment.getWidth());assertNull(attachment.getHeight());
    }
    private static void encodeSilence(File output) throws Exception {
        MediaCodec encoder=MediaCodec.createEncoderByType("audio/mp4a-latm");
        MediaFormat format=MediaFormat.createAudioFormat("audio/mp4a-latm",44100,1);
        format.setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        format.setInteger(MediaFormat.KEY_BIT_RATE,64000);format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE,2048);
        MediaMuxer muxer=new MediaMuxer(output.getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        boolean muxing=false,ended=false,inputEnded=false;int track=-1,frames=0;
        try{
            encoder.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);encoder.start();
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long deadline=System.currentTimeMillis()+15000;
            while(!ended&&System.currentTimeMillis()<deadline){
                if(!inputEnded){int index=encoder.dequeueInputBuffer(10000);if(index>=0){
                    ByteBuffer data=encoder.getInputBuffer(index);assertNotNull(data);data.clear();
                    long pts=frames*1024L*1_000_000L/44100L;
                    if(frames<44){for(int i=0;i<2048;i++)data.put((byte)0);encoder.queueInputBuffer(index,0,2048,pts,0);frames++;}
                    else{encoder.queueInputBuffer(index,0,0,pts,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnded=true;}
                }}
                int index=encoder.dequeueOutputBuffer(info,10000);
                if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){track=muxer.addTrack(encoder.getOutputFormat());muxer.start();muxing=true;}
                else if(index>=0){ByteBuffer data=encoder.getOutputBuffer(index);assertNotNull(data);
                    if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){assertTrue(muxing);data.position(info.offset);data.limit(info.offset+info.size);muxer.writeSampleData(track,data,info);}
                    ended=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;encoder.releaseOutputBuffer(index,false);
                }
            }
            assertTrue("AAC encoder did not finish",ended);
        }finally{try{encoder.stop();}finally{encoder.release();}if(muxing)muxer.stop();muxer.release();}
    }
}
