package vn.edu.hcmute.group2.chatapp;

import static androidx.test.espresso.Espresso.onView;
import static org.hamcrest.Matchers.allOf;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static vn.edu.hcmute.group2.chatapp.Tv2EmulatorFlowTest.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

public class SocialFlowTest {
    @Test public void reactReplyRotateAndRecall() throws Exception {
        ChatApplication app = prepareLocalSession();
        try (ActivityScenario<MainActivity> screen = ActivityScenario.launch(MainActivity.class)) {
            signIn(screen, app, "+16505550195", false);
            String peer = app.auth().getCurrentUser().getUid();
            signOut(app);
            signIn(screen, app, "+16505550196", false);
            String room = Tasks.await(app.chats().openDirect(peer), 30, TimeUnit.SECONDS);
            String original = "Sunset " + UUID.randomUUID().toString().substring(0, 6);
            Tasks.await(app.chats().sendText(room, UUID.randomUUID().toString(), original),
                    30, TimeUnit.SECONDS);
            screen.onActivity(activity -> activity.openConversation(room));
            awaitVisible(withText(original));
            onView(withText(original)).perform(longClick());
            awaitVisible(withText("❤️"));
            onView(withText("❤️")).perform(activate());
            // Older messages may carry the same emoji or already have been recalled.
            org.hamcrest.Matcher<android.view.View> reaction = allOf(withId(R.id.reaction_summary),
                    withText("❤️"), withParent(hasDescendant(withText(original))));
            awaitVisible(reaction);
            onView(withText(original)).perform(longClick());
            awaitVisible(withText(R.string.social_reply));
            onView(withText(R.string.social_reply)).perform(activate());
            awaitVisible(withId(R.id.reply_banner));
            screen.recreate();
            awaitVisible(withId(R.id.reply_banner));
            String response = "Re " + original;
            onView(withId(R.id.message_input)).perform(replaceText(response));
            onView(withId(R.id.send_button)).perform(activate());
            awaitVisible(withText(response));
            awaitVisible(withSubstring("↩ " + original));
            onView(reaction).perform(activate());
            awaitVisible(withText(R.string.social_recall));
            onView(withText(R.string.social_recall)).perform(activate());
            awaitVisible(withText(R.string.social_recall_check));
            onView(withText(R.string.social_recall)).perform(activate());
            awaitVisible(allOf(withId(R.id.reply_quote), withParent(hasDescendant(withText(response))),
                    withSubstring(app.getString(R.string.social_removed))));
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.auth().signOut());
        }
    }
}
