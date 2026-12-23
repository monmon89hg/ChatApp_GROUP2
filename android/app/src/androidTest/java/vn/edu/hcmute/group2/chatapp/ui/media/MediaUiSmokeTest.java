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
                com.google.android.material.button.MaterialButton record=activity.findViewById(R.id.record_button);
                assertNotNull(record);assertNotNull(record.getIcon());
                assertEquals(activity.getString(R.string.media_record),record.getContentDescription());
            });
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
            // Preview decoding is bounded background IO; wait for its result, not just ViewModel READY.
            java.util.concurrent.atomic.AtomicBoolean thumbnailReady=new java.util.concurrent.atomic.AtomicBoolean();
            long imageDeadline=System.currentTimeMillis()+10_000;
            while(!thumbnailReady.get()&&System.currentTimeMillis()<imageDeadline){
                scenario.onActivity(activity->{
                    android.widget.ImageView thumbnail=activity.findViewById(R.id.media_thumbnail);
                    thumbnailReady.set(thumbnail!=null&&thumbnail.getVisibility()==android.view.View.VISIBLE
                            &&thumbnail.getDrawable()!=null);
                });
                if(!thumbnailReady.get())Thread.sleep(50);
            }
            assertTrue("Prepared image thumbnail did not finish decoding",thumbnailReady.get());
            onView(withId(R.id.media_thumbnail)).check(matches(isDisplayed()));
            onView(withId(R.id.media_send_button)).check(matches(isEnabled()));
            Bitmap screen=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
            assertNotNull(screen);try(FileOutputStream out=new FileOutputStream(new File(context.getFilesDir(),"tv4-media-ui-preview.png"))){screen.compress(Bitmap.CompressFormat.PNG,100,out);}screen.recycle();
            scenario.onActivity(activity->{model.get().clear();});
            onView(withId(R.id.media_preview)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            int expectedMessages=Integer.parseInt(InstrumentationRegistry.getArguments().getString("expectedMessages","0"));
            if(expectedMessages>0){
                // Optional read-only cloud-list assertion. Never send/enqueue or alter a text draft.
                java.util.concurrent.atomic.AtomicBoolean received=new java.util.concurrent.atomic.AtomicBoolean();
                long messagesDeadline=System.currentTimeMillis()+30_000;
                while(!received.get()&&System.currentTimeMillis()<messagesDeadline){
                    scenario.onActivity(activity->{
                        NavHostFragment host=(NavHostFragment)activity.getSupportFragmentManager().findFragmentById(R.id.nav_host);
                        vn.edu.hcmute.group2.chatapp.ui.chat.ChatViewModel chat=new ViewModelProvider(
                                host.getNavController().getBackStackEntry(R.id.chat_detail))
                                .get(vn.edu.hcmute.group2.chatapp.ui.chat.ChatViewModel.class);
                        vn.edu.hcmute.group2.chatapp.ui.chat.ChatViewModel.UiState state=chat.state().getValue();
                        received.set(state!=null&&!state.loadingInitial&&state.messages.size()==expectedMessages);
                    });
                    if(!received.get())Thread.sleep(100);
                }
                assertTrue("Expected demo cloud messages were not rendered",received.get());
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                scenario.onActivity(activity->{
                    // This opt-in fixture is a GROUP: retain its info menu, never show direct-call actions.
                    com.google.android.material.appbar.MaterialToolbar toolbar=activity.findViewById(R.id.toolbar);
                    assertNotNull(toolbar);
                    android.view.MenuItem info=toolbar.getMenu().findItem(R.id.action_conversation_info);
                    android.view.MenuItem voice=toolbar.getMenu().findItem(R.id.action_voice_call);
                    android.view.MenuItem video=toolbar.getMenu().findItem(R.id.action_video_call);
                    assertNotNull(info);assertTrue(info.isVisible());
                    assertEquals(activity.getString(R.string.group_details),info.getTitle().toString());
                    assertNotNull(voice);assertFalse(voice.isVisible());
                    assertNotNull(video);assertFalse(video.isVisible());
                });
                Bitmap cloud=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
                assertNotNull(cloud);
                try(FileOutputStream out=new FileOutputStream(new File(context.getFilesDir(),"tv4-media-chat-cloud.png"))){
                    cloud.compress(Bitmap.CompressFormat.PNG,100,out);
                }finally{cloud.recycle();}
            }
        }
    }
}
