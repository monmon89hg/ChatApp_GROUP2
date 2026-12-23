package vn.edu.hcmute.group2.chatapp;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.*;
import static vn.edu.hcmute.group2.chatapp.Tv2EmulatorFlowTest.*;

import android.app.Instrumentation;
import android.net.Uri;
import android.os.SystemClock;
import android.view.View;
import android.widget.ImageView;
import android.widget.SeekBar;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import java.io.File;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.data.media.Tv4SyntheticMediaFixtures;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.ui.chat.MessageAdapter;
import vn.edu.hcmute.group2.chatapp.ui.media.ChatMediaViewModel;

/** Real Room queue and codecs, no remote storage, real camera or microphone required. */
public class InlineMediaFlowTest {
    private static void await(ActivityScenario<MainActivity> screen, String label, Predicate<MainActivity> check) {
        long deadline = SystemClock.elapsedRealtime() + 18000;
        AtomicBoolean ok = new AtomicBoolean();
        while (SystemClock.elapsedRealtime() < deadline) {
            screen.onActivity(activity -> ok.set(check.test(activity)));
            if (ok.get()) return;
            SystemClock.sleep(50);
        }
        fail(label);
    }

    // Each text row also contains a hidden media slot. Always check the new pending message.
    private static int position(MainActivity activity, String id) {
        RecyclerView list = activity.findViewById(R.id.message_list);
        if (list == null || !(list.getAdapter() instanceof MessageAdapter)) return RecyclerView.NO_POSITION;
        return ((MessageAdapter) list.getAdapter()).findPositionByMessageId(id);
    }

    private static View mediaSlot(MainActivity activity, String id) {
        int pos = position(activity, id);
        if (pos == RecyclerView.NO_POSITION) return null;
        RecyclerView list = activity.findViewById(R.id.message_list);
        RecyclerView.ViewHolder row = list.findViewHolderForAdapterPosition(pos);
        return row == null ? null : row.itemView.findViewById(R.id.media_container);
    }

    @Test public void renderPendingMediaPlayAndCancel() throws Exception {
        Instrumentation runner = InstrumentationRegistry.getInstrumentation();
        ChatApplication app = requireLocalNetwork();
        assertNull(app.mediaStorage());
        File samples = new File(app.getCacheDir(), "inline-examples");
        Tv4SyntheticMediaFixtures.ensure(samples);
        runner.runOnMainSync(() -> app.auth().signOut());
        try (ActivityScenario<MainActivity> screen = ActivityScenario.launch(MainActivity.class)) {
            signIn(screen, app, "+16505550195", false);
            String peer = app.auth().getCurrentUser().getUid();
            signOut(app);
            signIn(screen, app, "+16505550196", false);
            String uid = app.auth().getCurrentUser().getUid();
            String room = Tasks.await(app.chats().openDirect(peer), 20, TimeUnit.SECONDS);
            screen.onActivity(activity -> activity.openConversation(room));
            awaitVisible(withId(R.id.message_input));
            screen.onActivity(activity -> {
                android.widget.EditText input = activity.findViewById(R.id.message_input);
                input.setText("Tin nhắn thử");
            });
            awaitVisible(withId(R.id.show_tools));
            onView(withId(R.id.show_tools)).perform(activate());
            awaitVisible(withId(R.id.attach_button));
            onView(withId(R.id.attach_button)).perform(activate());
            awaitVisible(withId(R.id.pick_image));
            awaitVisible(withId(R.id.pick_video));
            awaitVisible(withId(R.id.pick_file));
            androidx.test.espresso.Espresso.pressBack();
            awaitVisible(withId(R.id.message_input));
            screen.onActivity(activity -> {
                android.widget.EditText input = activity.findViewById(R.id.message_input);
                assertEquals("Tin nhắn thử", input.getText().toString());
                input.setText("");
            });
            for (MessageType type : new MessageType[]{MessageType.IMAGE, MessageType.VIDEO, MessageType.AUDIO}) {
                File sample = new File(samples, Tv4SyntheticMediaFixtures.name(type));
                AtomicReference<ChatMediaViewModel> draft = new AtomicReference<>();
                screen.onActivity(activity -> {
                    draft.set(new ViewModelProvider(Navigation.findNavController(
                            activity.findViewById(R.id.message_input)).getBackStackEntry(R.id.chat_detail))
                            .get(ChatMediaViewModel.class));
                    draft.get().prepare(Uri.fromFile(sample), type);
                });
                awaitVisible(allOf(withId(R.id.media_send_button), isEnabled()));
                File pending = new File(draft.get().state().getValue().path);
                String messageId = pending.getParentFile().getName();
                try {
                    onView(withId(R.id.media_send_button)).perform(activate());
                    await(screen, "Missing " + type, activity -> {
                        View slot = mediaSlot(activity, messageId);
                        if (slot == null || !slot.isShown() || slot.findViewById(R.id.inline_progress).isShown()) return false;
                        ImageView poster = slot.findViewById(R.id.poster);
                        SeekBar seek = slot.findViewById(R.id.seek);
                        return (type == MessageType.AUDIO || poster.getDrawable() != null)
                                && (type == MessageType.IMAGE || (seek.isEnabled() && seek.getMax() > 0));
                    });
                    screenshot("inline-" + type);
                    if (type != MessageType.IMAGE) {
                        screen.onActivity(activity -> mediaSlot(activity, messageId).findViewById(R.id.play).performClick());
                        await(screen, "Playback did not advance for " + type, activity -> {
                            View slot = mediaSlot(activity, messageId);
                            return slot != null && ((SeekBar) slot.findViewById(R.id.seek)).getProgress() > 0;
                        });
                        screen.onActivity(activity -> mediaSlot(activity, messageId).findViewById(R.id.play).performClick());
                    } else {
                        screen.recreate();
                        await(screen, "Image lost on recreation", activity -> {
                            View slot = mediaSlot(activity, messageId);
                            ImageView image = slot == null ? null : slot.findViewById(R.id.poster);
                            return image != null && image.getDrawable() != null;
                        });
                    }
                    assertTrue(pending.isFile());
                } finally {
                    app.outbox().cancel(uid, room, messageId);
                }
                await(screen, "Cancelled row retained", activity ->
                        !pending.exists() && position(activity, messageId) == RecyclerView.NO_POSITION);
            }
        } finally {
            runner.runOnMainSync(() -> app.auth().signOut());
        }
    }
}
