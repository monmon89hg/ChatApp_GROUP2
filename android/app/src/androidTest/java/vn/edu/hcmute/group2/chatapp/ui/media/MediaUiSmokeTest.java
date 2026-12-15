package vn.edu.hcmute.group2.chatapp.ui.media;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.MainActivity;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Opt-in read-only UI test: local file preview/cancel; never enqueue or upload to the dev service. */
@RunWith(AndroidJUnit4.class)
public final class MediaUiSmokeTest {
    @Test public void imagePreviewAndMediaControlsPreserveSelectionUntilCancelled() throws Exception {
        assumeTrue("Explicit existing-demo UI opt-in", "true".equals(InstrumentationRegistry.getArguments().getString("tv4MediaUi")));
        String cid=InstrumentationRegistry.getArguments().getString("conversationId");
        assertNotNull(cid);
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        ChatApplication app=(ChatApplication)context.getApplicationContext();
        assumeTrue("Existing signed-in test session required",app.auth()!=null&&app.auth().getCurrentUser()!=null);
        File source=new File(context.getCacheDir(),"tv4-ui-preview.png");
        Bitmap picture=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);picture.eraseColor(0xffcc3366);
        try(FileOutputStream out=new FileOutputStream(source)){assertTrue(picture.compress(Bitmap.CompressFormat.PNG,100,out));}picture.recycle();
        AtomicReference<ChatMediaViewModel> model=new AtomicReference<>();
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            // Session restoration is asynchronous; an early openConversation call is intentionally ignored.
            java.util.concurrent.atomic.AtomicBoolean ready=new java.util.concurrent.atomic.AtomicBoolean();
            AtomicReference<String> sessionDiagnostic=new AtomicReference<>("No session state");
            long sessionDeadline=System.currentTimeMillis()+90_000;
            while(!ready.get()&&System.currentTimeMillis()<sessionDeadline){
                scenario.onActivity(activity->{
                    NavHostFragment host=(NavHostFragment)activity.getSupportFragmentManager().findFragmentById(R.id.nav_host);
                    try{ready.set(host!=null&&host.getNavController().getGraph().getId()==R.id.main_graph
                            &&activity.findViewById(R.id.shell).getVisibility()==android.view.View.VISIBLE);
                        android.widget.TextView message=activity.findViewById(R.id.session_message);
                        sessionDiagnostic.set("graph="+(host==null?"none":host.getNavController().getGraph().getId())
                                +"; session="+(message==null?"none":message.getText()));}
                    catch(IllegalStateException ignored){ }
                });
                if(!ready.get())Thread.sleep(100);
            }
            assertTrue("Signed-in session did not restore the main graph: "+sessionDiagnostic.get(),ready.get());
            scenario.onActivity(activity->{activity.openConversation(cid);});
            onView(withId(R.id.attach_button)).check(matches(isDisplayed()));
            onView(withId(R.id.record_button)).check(matches(isDisplayed()));
            scenario.onActivity(activity->{
                NavHostFragment host=(NavHostFragment)activity.getSupportFragmentManager().findFragmentById(R.id.nav_host);
                if(host==null){
                    for(androidx.fragment.app.Fragment f:activity.getSupportFragmentManager().getFragments())if(f instanceof NavHostFragment)host=(NavHostFragment)f;
                }
                assertNotNull(host);
                ChatMediaViewModel vm=new ViewModelProvider(host.getNavController().getBackStackEntry(R.id.chat_detail)).get(ChatMediaViewModel.class);
                model.set(vm);vm.prepare(Uri.fromFile(source),MessageType.IMAGE);
            });
            long deadline=System.currentTimeMillis()+20_000;
            while(System.currentTimeMillis()<deadline){ChatMediaViewModel.State s=model.get().state().getValue();
                if(s!=null&&(s.stage==ChatMediaViewModel.Stage.READY||s.stage==ChatMediaViewModel.Stage.ERROR))break;Thread.sleep(100);}
            assertEquals(ChatMediaViewModel.Stage.READY,model.get().state().getValue().stage);
            onView(withId(R.id.media_preview)).check(matches(isDisplayed()));
            onView(withId(R.id.media_thumbnail)).check(matches(isDisplayed()));
            onView(withId(R.id.media_send_button)).check(matches(isEnabled()));
            Bitmap screen=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
            assertNotNull(screen);try(FileOutputStream out=new FileOutputStream(new File(context.getFilesDir(),"tv4-media-ui-preview.png"))){screen.compress(Bitmap.CompressFormat.PNG,100,out);}screen.recycle();
            scenario.onActivity(activity->{model.get().clear();});
            onView(withId(R.id.media_preview)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        }
    }
}
