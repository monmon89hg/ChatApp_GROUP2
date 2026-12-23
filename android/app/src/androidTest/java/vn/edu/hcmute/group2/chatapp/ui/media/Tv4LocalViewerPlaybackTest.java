package vn.edu.hcmute.group2.chatapp.ui.media;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;
import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import android.widget.VideoView;
import androidx.core.content.FileProvider;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.button.MaterialButton;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.data.media.Tv4DocumentFixtures;
import vn.edu.hcmute.group2.chatapp.data.media.Tv4SyntheticMediaFixtures;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Local real decoder/viewer tests, not cloud receive or two-device E2E. Synthetic bytes only.
 * Does not switch Auth, record a microphone, open camera, enqueue/send or change volume. */
@RunWith(AndroidJUnit4.class)
public final class Tv4LocalViewerPlaybackTest {
    private Context context;
    private String uid;
    private void session() {
        context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        ChatApplication app=(ChatApplication)context.getApplicationContext();
        assumeTrue("EXISTING_SIGNED_IN_TEST_SESSION",app.auth()!=null&&app.auth().getCurrentUser()!=null);
        uid=app.auth().getCurrentUser().getUid();
    }
    private File directory(String name) throws Exception {
        File dir=new File(context.getCacheDir(),name+"-"+UUID.randomUUID());assertTrue(dir.mkdirs());return dir;
    }
    private Intent intent(File source,MessageType type,String mime) throws Exception {
        File folder=new File(context.getCacheDir(),"media-viewer/"+uid+"/"+UUID.randomUUID());assertTrue(folder.mkdirs());
        File local=new File(folder,source.getName());Files.copy(source.toPath(),local.toPath());
        Uri uri=FileProvider.getUriForFile(context,context.getPackageName()+".media-files",local);
        assertTrue(MediaViewerActivity.validLocalUri(uri,context.getPackageName(),uid));
        return new Intent(context,MediaViewerActivity.class).setData(uri).putExtra("mediaUid",uid)
                .putExtra("mediaType",type.name()).putExtra("mediaMime",mime).putExtra("mediaName",source.getName());
    }
    @Test public void syntheticVideoIsManualPlayAdvancesAndReturnsPaused() throws Exception {
        session();File fixtures=directory("tv4-playback");Tv4SyntheticMediaFixtures.ensure(fixtures);
        File file=new File(fixtures,Tv4SyntheticMediaFixtures.name(MessageType.VIDEO));
        try(ActivityScenario<MediaViewerActivity> scenario=ActivityScenario.launch(intent(file,MessageType.VIDEO,"video/mp4"))) {
            waitFor(scenario,a->{VideoView video=find(a.findViewById(android.R.id.content),VideoView.class,null);
                return video!=null&&video.getDuration()>0;},30_000);
            scenario.onActivity(a->{VideoView video=find(a.findViewById(android.R.id.content),VideoView.class,null);
                assertFalse("VIDEO_MUST_NOT_AUTOPLAY",video.isPlaying());video.start();});
            waitFor(scenario,a->{VideoView video=find(a.findViewById(android.R.id.content),VideoView.class,null);
                return video.isPlaying()&&video.getCurrentPosition()>50;},10_000);
            screenshot("tv4-local-video.png");
            scenario.moveToState(Lifecycle.State.CREATED);
            scenario.onActivity(a->assertFalse(find(a.findViewById(android.R.id.content),VideoView.class,null).isPlaying()));
            scenario.moveToState(Lifecycle.State.RESUMED);
            waitFor(scenario,a->find(a.findViewById(android.R.id.content),VideoView.class,null).getDuration()>0,30_000);
            scenario.onActivity(a->assertFalse("RESUME_MUST_NOT_AUTOPLAY",
                    find(a.findViewById(android.R.id.content),VideoView.class,null).isPlaying()));
        }
    }
    @Test public void syntheticAudioPlaysCompletesAndReleasesOnPause() throws Exception {
        session();File fixtures=directory("tv4-playback");Tv4SyntheticMediaFixtures.ensure(fixtures);
        File file=new File(fixtures,Tv4SyntheticMediaFixtures.name(MessageType.AUDIO));
        try(ActivityScenario<MediaViewerActivity> scenario=ActivityScenario.launch(intent(file,MessageType.AUDIO,"audio/mp4"))) {
            waitFor(scenario,a->{MaterialButton play=button(a,R.string.media_play);return play!=null&&play.isEnabled();},30_000);
            scenario.onActivity(a->{assertFalse("AUDIO_MUST_NOT_AUTOPLAY",player(a).isPlaying());button(a,R.string.media_play).performClick();});
            waitFor(scenario,a->player(a)!=null&&player(a).isPlaying()&&player(a).getCurrentPosition()>50,10_000);
            scenario.onActivity(a -> button(a,R.string.media_pause).performClick());
            scenario.recreate();
            waitFor(scenario,a->player(a)!=null && button(a,R.string.media_play)!=null
                    && button(a,R.string.media_play).isEnabled() && player(a).getCurrentPosition()>0,10_000);
            scenario.onActivity(a -> {
                assertFalse(player(a).isPlaying());
                button(a,R.string.media_play).performClick();
            });
            screenshot("tv4-local-audio.png");
            waitFor(scenario,a->player(a)!=null&&!player(a).isPlaying()&&button(a,R.string.media_play)!=null,10_000);
            scenario.moveToState(Lifecycle.State.CREATED);scenario.onActivity(a->assertNull("AUDIO_RELEASE_ON_PAUSE",player(a)));
            scenario.moveToState(Lifecycle.State.RESUMED);
            waitFor(scenario,a->{MaterialButton play=button(a,R.string.media_play);return play!=null&&play.isEnabled();},30_000);
            scenario.onActivity(a->assertFalse("AUDIO_RESUME_IS_MANUAL",player(a).isPlaying()));
        }
    }
    @Test public void pdfOpensInternallyAndChangesPage() throws Exception {
        session();
        File file = new File(directory("tv4-pages"), "two-pages.pdf");
        android.graphics.pdf.PdfDocument document = new android.graphics.pdf.PdfDocument();
        try (FileOutputStream out = new FileOutputStream(file)) {
            for (int i = 1; i <= 2; i++) {
                android.graphics.pdf.PdfDocument.Page page = document.startPage(
                        new android.graphics.pdf.PdfDocument.PageInfo.Builder(240, 320, i).create());
                page.getCanvas().drawColor(i == 1 ? android.graphics.Color.RED : android.graphics.Color.BLUE);
                document.finishPage(page);
            }
            document.writeTo(out);
        } finally { document.close(); }
        try (ActivityScenario<MediaViewerActivity> scenario = ActivityScenario.launch(
                intent(file, MessageType.FILE, "application/pdf"))) {
            waitFor(scenario, a -> renderedPage(a, 1, android.graphics.Color.RED), 10000);
            scenario.onActivity(a -> assertTrue(find(a.findViewById(android.R.id.content),
                    android.widget.Button.class, b -> a.getString(R.string.pdf_next)
                            .contentEquals(b.getText())).performClick()));
            waitFor(scenario, a -> renderedPage(a, 2, android.graphics.Color.BLUE), 10000);
            scenario.recreate();
            waitFor(scenario, a -> renderedPage(a, 2, android.graphics.Color.BLUE), 10000);
            scenario.onActivity(a -> assertTrue(find(a.findViewById(android.R.id.content),
                    android.widget.Button.class, b -> a.getString(R.string.pdf_previous)
                            .contentEquals(b.getText())).performClick()));
            waitFor(scenario, a -> renderedPage(a, 1, android.graphics.Color.RED), 10000);
        }
    }

    private static boolean renderedPage(MediaViewerActivity a, int page, int color) {
        android.widget.ImageView image = find(a.findViewById(android.R.id.content),
                android.widget.ImageView.class, v -> a.getString(R.string.pdf_page, page, 2)
                        .equals(v.getContentDescription()));
        if (image == null || !(image.getDrawable() instanceof android.graphics.drawable.BitmapDrawable))
            return false;
        Bitmap bitmap = ((android.graphics.drawable.BitmapDrawable)image.getDrawable()).getBitmap();
        return bitmap.getPixel(bitmap.getWidth()/2, bitmap.getHeight()/2) == color;
    }

    @Test public void externalPdfViewerOpensGrantedSyntheticPrivateFile() throws Exception {
        assumeTrue("EXTERNAL_PDF_OPT_IN_REQUIRED","true".equals(InstrumentationRegistry.getArguments().getString("tv4ExternalPdf")));
        session();File file=Tv4DocumentFixtures.pdf(directory("tv4-documents"));
        try(ActivityScenario<MediaViewerActivity> scenario=ActivityScenario.launch(intent(file,MessageType.FILE,"application/pdf"))) {
            scenario.onActivity(a->button(a,R.string.media_external_open).performClick());
            String text="";boolean opened=false;long deadline=SystemClock.elapsedRealtime()+30_000;
            while(!opened&&SystemClock.elapsedRealtime()<deadline) {
                AccessibilityNodeInfo root=InstrumentationRegistry.getInstrumentation().getUiAutomation().getRootInActiveWindow();
                if(root!=null) {
                    opened="com.google.android.apps.docs".equals(String.valueOf(root.getPackageName()));
                    if(opened){StringBuilder out=new StringBuilder();text(root,out,0);text=out.toString();}
                    root.recycle();
                }
                if(!opened)Thread.sleep(100);
            }
            assertTrue("EXTERNAL_PDF_ACTIVITY_NOT_OPENED",opened);
            Thread.sleep(1500); // Allow the small local PDF page to render before capturing evidence.
            screenshot("tv4-external-pdf.png");
            assertFalse("PDF_ERROR_SCREEN",text.toLowerCase(java.util.Locale.ROOT).contains("couldn't open"));
        } finally {
            AccessibilityNodeInfo root=InstrumentationRegistry.getInstrumentation().getUiAutomation().getRootInActiveWindow();
            if(root!=null){boolean external="com.google.android.apps.docs".equals(String.valueOf(root.getPackageName()));root.recycle();
                if(external)InstrumentationRegistry.getInstrumentation().getUiAutomation().performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);}
        }
    }
    @Test public void missingExternalZipViewerIsReportedWithoutCrash() throws Exception {
        assumeTrue("ZIP_NO_VIEWER_ENVIRONMENT_REQUIRED","true".equals(InstrumentationRegistry.getArguments().getString("tv4NoZipViewer")));
        session();File file=Tv4DocumentFixtures.zip(directory("tv4-documents"));
        try(ActivityScenario<MediaViewerActivity> scenario=ActivityScenario.launch(intent(file,MessageType.FILE,"application/zip"))) {
            scenario.onActivity(a->button(a,R.string.media_external_open).performClick());
            waitFor(scenario,a->find(a.findViewById(android.R.id.content),TextView.class,
                    view->a.getString(R.string.media_no_viewer).contentEquals(view.getText()))!=null,10_000);
            screenshot("tv4-zip-no-viewer.png");
        }
    }
    private static MaterialButton button(MediaViewerActivity activity,int resource) {
        return find(activity.findViewById(android.R.id.content),MaterialButton.class,
                button->activity.getString(resource).contentEquals(button.getText()));
    }
    private static MediaPlayer player(MediaViewerActivity activity) {
        try{java.lang.reflect.Field field=MediaViewerActivity.class.getDeclaredField("player");field.setAccessible(true);
            return (MediaPlayer)field.get(activity);}catch(ReflectiveOperationException e){throw new AssertionError("PLAYER_OBSERVATION_FAILED");}
    }
    private static <T extends View> T find(View view,Class<T> type,Predicate<T> condition) {
        if(type.isInstance(view)&&(condition==null||condition.test(type.cast(view))))return type.cast(view);
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){
            T found=find(group.getChildAt(i),type,condition);if(found!=null)return found;}}return null;
    }
    private static void waitFor(ActivityScenario<MediaViewerActivity> scenario,Predicate<MediaViewerActivity> condition,long timeout) throws Exception {
        AtomicBoolean ready=new AtomicBoolean();long deadline=SystemClock.elapsedRealtime()+timeout;
        while(!ready.get()&&SystemClock.elapsedRealtime()<deadline){scenario.onActivity(a->ready.set(condition.test(a)));if(!ready.get())Thread.sleep(50);}
        assertTrue("VIEWER_STATE_TIMEOUT",ready.get());
    }
    private void screenshot(String name) throws Exception {
        Bitmap image=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();assertNotNull(image);
        try(FileOutputStream out=new FileOutputStream(new File(context.getFilesDir(),name))){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));}
        finally{image.recycle();}
    }
    private static void text(AccessibilityNodeInfo node,StringBuilder out,int depth) {
        if(depth>12)return;if(node.getText()!=null)out.append(node.getText()).append('\n');
        for(int i=0;i<node.getChildCount();i++){AccessibilityNodeInfo child=node.getChild(i);if(child!=null){text(child,out,depth+1);child.recycle();}}
    }
}
