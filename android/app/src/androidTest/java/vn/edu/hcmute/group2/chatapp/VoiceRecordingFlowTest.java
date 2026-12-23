package vn.edu.hcmute.group2.chatapp;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;
import static vn.edu.hcmute.group2.chatapp.Tv2EmulatorFlowTest.*;

import android.Manifest;
import android.app.Instrumentation;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.os.Build;
import android.os.SystemClock;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import java.io.File;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.ui.media.ChatMediaViewModel;

@RunWith(AndroidJUnit4.class)
public class VoiceRecordingFlowTest {
    private static void await(BooleanSupplier ready) {
        long end = SystemClock.elapsedRealtime() + 15000;
        while (!ready.getAsBoolean() && SystemClock.elapsedRealtime() < end) SystemClock.sleep(100);
        assertTrue(ready.getAsBoolean());
    }

    private static int recordingCount(File dir) {
        File[] files = dir.listFiles((d, name) -> name.endsWith(".m4a"));
        return files == null ? 0 : files.length;
    }

    private static File selection(ActivityScenario<MainActivity> scenario) {
        AtomicReference<File> file = new AtomicReference<>();
        scenario.onActivity(activity -> {
            NavController nav = Navigation.findNavController(activity.findViewById(R.id.message_input));
            ChatMediaViewModel vm = new ViewModelProvider(nav.getBackStackEntry(R.id.chat_detail))
                    .get(ChatMediaViewModel.class);
            file.set(new File(vm.state().getValue().path));
        });
        return file.get();
    }

    private static void record() {
        awaitVisible(allOf(withId(R.id.record_button), isEnabled()));
        onView(withId(R.id.record_button)).perform(activate());
        awaitVisible(withId(R.id.record_timer));
        awaitVisible(allOf(withId(R.id.record_button), withContentDescription(R.string.media_stop)));
        SystemClock.sleep(2100);
    }

    @Test public void rotatePreviewRedoCancelAndProtectPendingCopy() throws Exception {
        assumeTrue(BuildConfig.USE_LOCAL_EMULATORS);
        assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("tv4Record")));
        Instrumentation inst = InstrumentationRegistry.getInstrumentation();
        ChatApplication app = (ChatApplication) inst.getTargetContext().getApplicationContext();
        assertTrue(app.getPackageName().endsWith(".local"));
        assertNull(app.mediaStorage());
        inst.getUiAutomation().grantRuntimePermission(app.getPackageName(), Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 37) {
            inst.getUiAutomation().grantRuntimePermission(app.getPackageName(), Manifest.permission.ACCESS_LOCAL_NETWORK);
        }
        File dir = new File(app.getCacheDir(), "media-recordings");
        int initial = recordingCount(dir);
        inst.runOnMainSync(() -> app.auth().signOut());
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            signIn(scenario, app, "+16505550193", false);
            String peer = app.auth().getCurrentUser().getUid();
            signOut(app);
            signIn(scenario, app, "+16505550194", false);
            String uid = app.auth().getCurrentUser().getUid();
            String room = Tasks.await(app.chats().openDirect(peer), 20, TimeUnit.SECONDS);
            scenario.onActivity(a -> a.openConversation(room));
            record();
            scenario.onActivity(a -> a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));
            await(() -> app.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE);
            awaitVisible(allOf(withId(R.id.media_send_button), isEnabled()));
            File first = selection(scenario);
            assertTrue(first.length() > 0);
            await(() -> recordingCount(dir) == initial);
            onView(withId(R.id.audio_preview_button)).perform(activate());
            awaitVisible(allOf(withId(R.id.audio_preview_button), withContentDescription(R.string.media_stop)));
            awaitVisible(allOf(withId(R.id.audio_preview_button), withContentDescription(R.string.media_listen)));
            onView(withId(R.id.record_button)).perform(activate());
            awaitVisible(withText(R.string.media_replace_audio));
            onView(withId(android.R.id.button2)).perform(activate());
            assertEquals(first, selection(scenario));
            onView(withId(R.id.record_button)).perform(activate());
            awaitVisible(withText(R.string.media_replace_audio));
            awaitVisible(allOf(withId(android.R.id.button1), isEnabled()));
            onView(withId(android.R.id.button1)).perform(activate());
            awaitVisible(withId(R.id.record_timer));
            await(() -> !first.exists());
            SystemClock.sleep(1400);
            onView(withId(R.id.media_cancel_button)).perform(activate());
            await(() -> recordingCount(dir) == initial);
            onView(withId(R.id.media_preview)).check(matches(not(isDisplayed())));
            scenario.onActivity(a -> a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
            await(() -> app.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT);
            inst.waitForIdleSync();
            record();
            onView(withId(R.id.record_button)).perform(activate());
            awaitVisible(allOf(withId(R.id.media_send_button), isEnabled()));
            File pending = selection(scenario);
            String mid = pending.getParentFile().getName();
            // No cloud storage in this variant. The queued copy must remain available for retry.
            onView(withId(R.id.media_send_button)).perform(activate());
            awaitVisible(allOf(withId(R.id.record_button), isEnabled(), withContentDescription(R.string.media_record)));
            app.outbox().discardSelection(uid, room, mid, pending.getPath());
            java.util.concurrent.CountDownLatch fence = new java.util.concurrent.CountDownLatch(1);
            app.outbox().loadDraft(uid, room, ignored -> fence.countDown());
            assertTrue(fence.await(10, TimeUnit.SECONDS));
            assertTrue(pending.isFile());
            app.outbox().cancel(uid, room, mid);
            await(() -> !pending.exists() && recordingCount(dir) == initial);
        } finally {
            inst.runOnMainSync(() -> app.auth().signOut());
        }
    }
}
