package vn.edu.hcmute.group2.chatapp.ui.media;

import static org.junit.Assert.*;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import androidx.exifinterface.media.ExifInterface;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class MediaImagesTest {
    private static final int R=Color.RED, G=Color.GREEN, B=Color.BLUE, Y=Color.YELLOW;
    @Test public void displaysAllEightExifOrientationsWithoutChangingBytes() throws Exception {
        int[][] corners={{R,G,B,Y},{G,R,Y,B},{Y,B,G,R},{B,Y,R,G},
                {R,B,G,Y},{B,R,Y,G},{Y,G,B,R},{G,Y,R,B}};
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        for(int orientation=1;orientation<=8;orientation++){
            File file=File.createTempFile("exif-", ".jpg",context.getCacheDir());
            Bitmap source=Bitmap.createBitmap(80,40,Bitmap.Config.ARGB_8888);
            for(int x=0;x<80;x++)for(int y=0;y<40;y++)source.setPixel(x,y,
                    y<20?(x<40?R:G):(x<40?B:Y));
            try(FileOutputStream out=new FileOutputStream(file)){assertTrue(source.compress(Bitmap.CompressFormat.JPEG,100,out));}
            source.recycle();
            ExifInterface exif=new ExifInterface(file);
            exif.setAttribute(ExifInterface.TAG_ORIENTATION,Integer.toString(orientation));exif.saveAttributes();
            byte[] before=Files.readAllBytes(file.toPath());
            Bitmap result=MediaImages.decode(file,10000);
            try{
                assertEquals(orientation>=5?40:80,result.getWidth());assertEquals(orientation>=5?80:40,result.getHeight());
                int w=result.getWidth(),h=result.getHeight();
                int[] actual={result.getPixel(w/4,h/4),result.getPixel(3*w/4,h/4),
                        result.getPixel(w/4,3*h/4),result.getPixel(3*w/4,3*h/4)};
                for(int i=0;i<4;i++)assertColor("EXIF "+orientation+" corner "+i,corners[orientation-1][i],actual[i]);
                assertArrayEquals(before,Files.readAllBytes(file.toPath()));
            }finally{result.recycle();assertTrue(file.delete());}
        }
    }
    @Test public void oddDimensionsStayWithinDisplayPixelLimit() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File file=File.createTempFile("bounded-", ".png",context.getCacheDir());
        Bitmap source=Bitmap.createBitmap(1025,513,Bitmap.Config.ARGB_8888);
        try(FileOutputStream out=new FileOutputStream(file)){assertTrue(source.compress(Bitmap.CompressFormat.PNG,100,out));}
        source.recycle();Bitmap result=MediaImages.decode(file,131072);
        try{assertTrue((long)result.getWidth()*result.getHeight()<=131072);}finally{result.recycle();assertTrue(file.delete());}
    }
    @Test public void rejectsMalformedImageAndInvalidDisplayLimit() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File file=File.createTempFile("invalid-", ".png",context.getCacheDir());
        try{
            try{MediaImages.decode(file,100);fail("Malformed image accepted");}catch(java.io.IOException expected){}
            try{MediaImages.decode(file,0);fail("Invalid limit accepted");}catch(IllegalArgumentException expected){}
        }finally{assertTrue(file.delete());}
    }
    private static void assertColor(String label,int expected,int actual){
        assertTrue(label,Math.abs(Color.red(expected)-Color.red(actual))<20
                &&Math.abs(Color.green(expected)-Color.green(actual))<20
                &&Math.abs(Color.blue(expected)-Color.blue(actual))<20);
    }
}
