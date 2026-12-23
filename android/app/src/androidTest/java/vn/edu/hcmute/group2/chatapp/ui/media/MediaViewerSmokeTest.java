package vn.edu.hcmute.group2.chatapp.ui.media;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.widget.ImageView;
import androidx.core.content.FileProvider;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.ChatApplication;

/** Private local image viewer only; no signed-URL request or upload. */
@RunWith(AndroidJUnit4.class)
public final class MediaViewerSmokeTest {
    @Test public void localPrivateImageCanBeOpenedByCurrentUser() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        ChatApplication app=(ChatApplication)context.getApplicationContext();
        assumeTrue("Signed-in test session required",app.auth()!=null&&app.auth().getCurrentUser()!=null);
        String uid=app.auth().getCurrentUser().getUid();
        File folder=new File(context.getCacheDir(),"media-viewer/"+uid+"/viewer-test");assertTrue(folder.isDirectory()||folder.mkdirs());
        File file=new File(folder,"image.png");Bitmap bitmap=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);bitmap.eraseColor(0xffcc3366);
        try(FileOutputStream out=new FileOutputStream(file)){bitmap.compress(Bitmap.CompressFormat.PNG,100,out);}bitmap.recycle();
        Uri uri=FileProvider.getUriForFile(context,context.getPackageName()+".media-files",file);
        Intent intent=new Intent(context,MediaViewerActivity.class).setData(uri).putExtra("mediaUid",uid)
                .putExtra("mediaType","IMAGE").putExtra("mediaName","image.png").putExtra("mediaMime","image/png");
        AtomicBoolean shown=new AtomicBoolean();
        try(ActivityScenario<MediaViewerActivity> scenario=ActivityScenario.launch(intent)){
            long deadline=System.currentTimeMillis()+10000;
            while(!shown.get()&&System.currentTimeMillis()<deadline){scenario.onActivity(activity->{
                android.view.ViewGroup root=activity.findViewById(android.R.id.content);
                shown.set(hasImage(root));});if(!shown.get())Thread.sleep(100);
            }
            assertTrue("Decoded image was not displayed",shown.get());
        }
    }
    private static boolean hasImage(android.view.View view){
        if(view instanceof ImageView&&((ImageView)view).getDrawable()!=null)return true;
        if(view instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)if(hasImage(group.getChildAt(i)))return true;}
        return false;
    }
}
