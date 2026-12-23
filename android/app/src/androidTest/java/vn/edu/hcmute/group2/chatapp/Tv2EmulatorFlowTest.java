package vn.edu.hcmute.group2.chatapp;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withParent;
import static androidx.test.espresso.matcher.ViewMatchers.withSubstring;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import android.Manifest;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import androidx.appcompat.widget.Toolbar;
import androidx.lifecycle.Lifecycle;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import java.io.BufferedReader;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.hamcrest.Matcher;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class Tv2EmulatorFlowTest {
    private static final String AUTH_CODES =
            "http://10.0.2.2:19099/emulator/v1/projects/demo-chatapp-group2/verificationCodes";

    // API 37 blocks the host emulator until the test APK has local-network access.
    static ChatApplication requireLocalNetwork() {
        assumeTrue(BuildConfig.USE_LOCAL_EMULATORS);
        ChatApplication app = (ChatApplication) InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        if (Build.VERSION.SDK_INT >= 37) {
            InstrumentationRegistry.getInstrumentation().getUiAutomation().grantRuntimePermission(
                    app.getPackageName(), Manifest.permission.ACCESS_LOCAL_NETWORK);
        }
        return app;
    }

    static ChatApplication prepareLocalSession() {
        ChatApplication app = requireLocalNetwork();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.auth().signOut());
        return app;
    }

    @Test
    public void chatAndSearchRestoreAcrossRotationAndClearOnSignOut() throws Exception {
        ChatApplication app = prepareLocalSession();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        String message = "Hẹn gặp ở Đà Nẵng " + tag;
        String query = "da nang " + tag;
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            signIn(scenario, app, "+16505550191", false);
            String peer = app.auth().getCurrentUser().getUid();
            signOut(app);
            signIn(scenario, app, "+16505550192", false);
            String room = Tasks.await(app.chats().openDirect(peer), 15, TimeUnit.SECONDS);
            Tasks.await(app.chats().sendText(room, UUID.randomUUID().toString(), message),
                    15, TimeUnit.SECONDS);
            Matcher<View> preview = allOf(withId(R.id.preview), withSubstring(message));
            awaitVisible(preview);
            // Activate the clickable row itself, not the non-clickable preview TextView.
            onView(allOf(withParent(withId(R.id.conversation_list)), hasDescendant(preview)))
                    .perform(activate());
            awaitVisible(withId(R.id.message_input));
            String draft = "Nháp " + tag;
            onView(withId(R.id.message_input)).perform(replaceText(draft));
            int[] orientations = {Configuration.ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_PORTRAIT};
            for (int orientation : orientations) {
                rotate(scenario, app, orientation);
                awaitVisible(allOf(withId(R.id.message_input), withText(draft)));
                assertOpenRoom(scenario, room);
            }

            scenario.onActivity(activity -> {
                Toolbar toolbar = activity.findViewById(R.id.toolbar);
                assertTrue(toolbar.getMenu().performIdentifierAction(R.id.action_search_messages, 0));
            });
            awaitVisible(withId(R.id.search_input));
            onView(withId(R.id.search_input)).perform(replaceText(query));
            Matcher<View> result = allOf(withId(R.id.snippet), withText(message));
            awaitVisible(result);
            for (int orientation : orientations) {
                rotate(scenario, app, orientation);
                awaitVisible(allOf(withId(R.id.search_input), withText(query)));
                awaitVisible(result);
            }
            pressBack();
            awaitVisible(allOf(withId(R.id.message_input), withText(draft)));
            assertOpenRoom(scenario, room);
            onView(withId(R.id.message_input)).perform(replaceText(""));
            scenario.recreate();
            awaitVisible(allOf(withId(R.id.message_input), withText("")));

            // Simulate the session ending while Android has saved the chat screen.
            scenario.moveToState(Lifecycle.State.CREATED);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.auth().signOut());
            scenario.recreate();
            scenario.moveToState(Lifecycle.State.RESUMED);
            awaitVisible(withId(R.id.request_code));
            scenario.onActivity(activity -> {
                NavController nav = Navigation.findNavController(activity.findViewById(R.id.request_code));
                assertEquals(R.id.auth_login, nav.getCurrentDestination().getId());
                assertTrue(nav.getPreviousBackStackEntry() == null);
            });
        }
    }

    private static void assertOpenRoom(ActivityScenario<MainActivity> scenario, String room) {
        scenario.onActivity(activity -> {
            NavController nav = Navigation.findNavController(activity.findViewById(R.id.message_input));
            assertEquals(R.id.chat_detail, nav.getCurrentDestination().getId());
            assertEquals(room, nav.getCurrentBackStackEntry().getArguments().getString("conversationId"));
        });
    }

    @Test
    public void otpProfileContactsAndLogoutUseTheFirebaseEmulators() throws Exception {
        ChatApplication app = prepareLocalSession();
        final String firstPhone = "+16505550181";
        final String secondPhone = "+16505550182";
        String firstName = "Minh Anh";
        String secondName = "An Nguyễn";
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            awaitVisible(withId(R.id.request_code));
            screenshot("01-login");
            onView(withId(R.id.phone)).perform(replaceText("12"));
            onView(withId(R.id.request_code)).perform(activate());
            awaitVisible(withText(R.string.auth_error_phone));
            signIn(scenario, app, secondPhone, false);
            FirebaseUser second = app.auth().getCurrentUser();
            String secondUid = second.getUid();
            if (secondName.equals(Tasks.await(app.accounts().getProfile(secondUid), 12, TimeUnit.SECONDS)
                    .getDisplayName())) secondName = "An Trần";
            editProfile(scenario, secondName);
            signOut(app);

            signIn(scenario, app, firstPhone, true);
            String firstUid = app.auth().getCurrentUser().getUid();
            if (firstName.equals(Tasks.await(app.accounts().getProfile(firstUid), 12, TimeUnit.SECONDS)
                    .getDisplayName())) firstName = "Minh Quân";
            editProfile(scenario, firstName);
            screenshot("04-profile");
            FirebaseFirestore db = FirebaseFirestore.getInstance(app.auth().getApp());
            Tasks.await(db.disableNetwork(), 10, TimeUnit.SECONDS);
            try {
                onView(withId(R.id.people_list)).perform(activate());
                awaitVisible(withId(R.id.retry));
            } finally {
                Tasks.await(db.enableNetwork(), 10, TimeUnit.SECONDS);
            }
            onView(withId(R.id.retry)).perform(activate());
            awaitVisible(withId(R.id.find_people));
            onView(withId(R.id.profile)).perform(activate());
            awaitVisible(allOf(withId(R.id.name), withText(firstName)));
            rotate(scenario, app, Configuration.ORIENTATION_LANDSCAPE);
            awaitVisible(allOf(withId(R.id.name), withText(firstName)));
            rotate(scenario, app, Configuration.ORIENTATION_PORTRAIT);
            awaitVisible(allOf(withId(R.id.name), withText(firstName)));
            // Clear invitations left by an interrupted run on the local emulator.
            vn.edu.hcmute.group2.chatapp.data.repository.FriendRequests invitations =
                    new vn.edu.hcmute.group2.chatapp.data.repository.FriendRequests(db, firstUid);
            Tasks.await(invitations.cancel(secondUid), 12, TimeUnit.SECONDS);
            Tasks.await(invitations.decline(secondUid), 12, TimeUnit.SECONDS);
            Tasks.await(app.accounts().removeContact(secondUid), 12, TimeUnit.SECONDS);
            assertFalse(Tasks.await(app.accounts().isContact(secondUid), 12, TimeUnit.SECONDS));
            onView(withId(R.id.people_list)).perform(activate());
            awaitVisible(withId(R.id.find_people));
            onView(withId(R.id.find_people)).perform(activate());
            awaitVisible(withId(R.id.search));

            onView(withId(R.id.phone)).perform(replaceText("123"));
            onView(withId(R.id.search)).perform(activate());
            awaitVisible(withText(R.string.auth_error_phone));
            onView(withId(R.id.phone)).perform(replaceText(firstPhone));
            onView(withId(R.id.search)).perform(activate());
            awaitVisible(withText(R.string.people_self));
            onView(withId(R.id.phone)).perform(replaceText("+16505550199"));
            onView(withId(R.id.search)).perform(activate());
            awaitVisible(withText(R.string.people_not_found));
            screenshot("05-not-found");
            onView(withId(R.id.phone)).perform(replaceText(secondPhone));
            onView(withId(R.id.search)).perform(activate());
            awaitVisible(withText(secondName));
            scenario.recreate();
            awaitVisible(allOf(withId(R.id.result_name), withText(secondName)));
            awaitVisible(withText(R.string.people_add));
            screenshot("06-search");
            onView(withId(R.id.details)).perform(activate());
            awaitVisible(allOf(withId(R.id.add), withText(R.string.friend_send),
                    androidx.test.espresso.matcher.ViewMatchers.isEnabled()));
            onView(withId(R.id.add)).perform(activate());
            awaitVisible(withText(R.string.friend_sent));
            assertFalse(Tasks.await(app.accounts().isContact(secondUid), 12, TimeUnit.SECONDS));
            pressBack();
            pressBack();
            signOut(app);

            signIn(scenario, app, secondPhone, false);
            onView(withId(R.id.people_list)).perform(activate());
            awaitVisible(withId(R.id.notifications));
            onView(withId(R.id.notifications)).perform(activate());
            awaitVisible(allOf(withId(R.id.accept), androidx.test.espresso.matcher.ViewMatchers.isEnabled()));
            onView(withId(R.id.accept)).perform(activate());
            awaitVisible(allOf(withId(R.id.name), withText(firstName)));
            assertTrue(Tasks.await(app.accounts().isContact(firstUid), 12, TimeUnit.SECONDS));
            signOut(app);

            signIn(scenario, app, firstPhone, false);
            onView(withId(R.id.people_list)).perform(activate());
            awaitVisible(allOf(withId(R.id.name), withText(secondName)));
            onView(withId(R.id.find_people)).perform(activate());
            awaitVisible(withId(R.id.phone));
            onView(withId(R.id.phone)).perform(replaceText(secondPhone));
            onView(withId(R.id.search)).perform(activate());
            awaitVisible(withId(R.id.details));
            onView(withId(R.id.details)).perform(activate());
            awaitVisible(allOf(withId(R.id.add), withText(R.string.people_added)));
            Tasks.await(app.accounts().addContact(secondUid), 12, TimeUnit.SECONDS);
            assertEquals(1L, Tasks.await(app.accounts().listContacts(), 12, TimeUnit.SECONDS).stream()
                    .filter(contact -> secondUid.equals(contact.getUid())).count());
            scenario.recreate();
            awaitVisible(allOf(withId(R.id.name), withText(secondName)));
            onView(withId(R.id.toolbar)).check(matches(isDisplayed()));
            awaitVisible(withText(R.string.people_details));
            screenshot("07-added");
            onView(withId(R.id.message)).perform(activate());
            awaitVisible(withId(R.id.message_input));
            screenshot("09-direct");
            pressBack();
            awaitVisible(withId(R.id.add));
            pressBack();
            awaitVisible(allOf(withId(R.id.status), withText(R.string.people_added)));
            pressBack();
            awaitVisible(allOf(withId(R.id.name), withText(secondName)));
            screenshot("08-contacts");
            onView(withId(R.id.filter)).perform(replaceText("no match"));
            awaitVisible(withText(R.string.people_empty_filter));
            onView(withId(R.id.filter)).perform(replaceText("an"));
            awaitVisible(allOf(withId(R.id.name), withText(secondName)));
            signOut(app);

            signIn(scenario, app, secondPhone, false);
            onView(withId(R.id.people_list)).perform(activate());
            awaitVisible(allOf(withId(R.id.filter), withText("")));
            assertTrue(Tasks.await(app.accounts().isContact(firstUid), 12, TimeUnit.SECONDS));
            assertEquals(secondName, Tasks.await(app.accounts().getProfile(secondUid), 12, TimeUnit.SECONDS)
                    .getDisplayName());
            awaitVisible(allOf(withId(R.id.name), withText(firstName)));
            onView(allOf(withId(R.id.name), withText(firstName))).perform(activate());
            awaitVisible(withId(R.id.unfriend));
            onView(withId(R.id.unfriend)).perform(activate());
            onView(withText(R.string.unfriend_keep)).perform(activate());
            assertTrue(Tasks.await(app.accounts().isContact(firstUid), 12, TimeUnit.SECONDS));
            onView(withId(R.id.unfriend)).perform(activate());
            onView(withId(android.R.id.button1)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                    .perform(activate());
            awaitVisible(withText(R.string.friend_removed));
            assertFalse(Tasks.await(app.accounts().isContact(firstUid), 12, TimeUnit.SECONDS));
            pressBack();
            signOut(app);
            signIn(scenario, app, firstPhone, false);
            assertFalse(Tasks.await(app.accounts().isContact(secondUid), 12, TimeUnit.SECONDS));
            Tasks.await(invitations.send(secondUid), 12, TimeUnit.SECONDS);
            Tasks.await(invitations.cancel(secondUid), 12, TimeUnit.SECONDS);
            signOut(app);
            assertTrue(app.auth().getCurrentUser() == null);
            scenario.onActivity(activity -> {
                androidx.navigation.NavController nav = androidx.navigation.Navigation.findNavController(
                        activity.findViewById(R.id.nav_host).findViewById(R.id.phone));
                assertEquals(R.id.auth_login, nav.getCurrentDestination().getId());
                assertTrue(nav.getPreviousBackStackEntry() == null);
            });
        }
    }

    static void signIn(ActivityScenario<MainActivity> scenario, ChatApplication app, String phone,
                               boolean checkWrongOtp) throws Exception {
        awaitVisible(withId(R.id.request_code));
        onView(withId(R.id.phone)).perform(replaceText(phone));
        onView(withId(R.id.request_code)).perform(activate());
        awaitVisible(withId(R.id.otp_code));
        onView(withId(R.id.resend_code)).check(matches(not(isEnabled())));
        screenshot("02-verify");
        String code = verificationCode(phone);
        if (checkWrongOtp) {
            scenario.recreate();
            awaitVisible(withId(R.id.otp_code));
            onView(withId(R.id.resend_code)).check(matches(not(isEnabled())));
            String wrong = code.equals("000000") ? "111111" : "000000";
            onView(withId(R.id.otp_code)).perform(replaceText(wrong));
            onView(withId(R.id.verify_code)).perform(activate());
            awaitVisible(withText(R.string.auth_error_code));
        }
        onView(withId(R.id.otp_code)).perform(replaceText(code));
        onView(withId(R.id.verify_code)).perform(activate());
        awaitVisible(withId(R.id.bottom_nav));
        assertEquals(phone, app.auth().getCurrentUser().getPhoneNumber());
    }

    private static void editProfile(ActivityScenario<MainActivity> scenario, String name) {
        onView(withId(R.id.profile)).perform(activate());
        awaitVisible(withId(R.id.edit));
        onView(withId(R.id.edit)).perform(activate());
        awaitVisible(withId(R.id.name));
        awaitVisible(withId(R.id.avatar));
        awaitVisible(allOf(withId(R.id.pick_avatar), isEnabled()));
        onView(withId(R.id.name)).perform(replaceText("    "));
        awaitVisible(withText(R.string.profile_name_error));
        onView(withId(R.id.save)).check(matches(not(isEnabled())));
        onView(withId(R.id.name)).perform(replaceText("123456789012345678901234567890123456789012345678901"));
        onView(withId(R.id.save)).check(matches(not(isEnabled())));
        onView(withId(R.id.name)).perform(replaceText(name));
        pressBack();
        awaitVisible(withText(R.string.profile_discard_question));
        onView(withId(android.R.id.button2)).perform(activate());
        awaitVisible(allOf(withId(R.id.name), withText(name)));
        screenshot("03-edit");
        scenario.recreate();
        awaitVisible(allOf(withId(R.id.name), withText(name)));
        onView(withId(R.id.save)).perform(activate());
        awaitVisible(allOf(withId(R.id.name), withText(name)));
        awaitVisible(withId(R.id.logout));
    }

    // Espresso's timed down/up can turn into a long press on a busy software-rendered AVD.
    static ViewAction activate() {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return allOf(isDisplayed(), isEnabled()); }
            @Override public String getDescription() { return "Activate a visible enabled control"; }
            @Override public void perform(UiController controller, View view) {
                assertTrue(view.performClick());
                controller.loopMainThreadUntilIdle();
            }
        };
    }

    private static void rotate(ActivityScenario<MainActivity> scenario, ChatApplication app, int orientation) {
        scenario.onActivity(activity -> activity.setRequestedOrientation(
                orientation == Configuration.ORIENTATION_LANDSCAPE
                ? ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
        long end = SystemClock.elapsedRealtime() + 12000;
        while (app.getResources().getConfiguration().orientation != orientation
                && SystemClock.elapsedRealtime() < end) SystemClock.sleep(100);
        assertEquals(orientation, app.getResources().getConfiguration().orientation);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    // Only enabled explicitly during an isolated Firebase Emulator demo. Never capture an entered code.
    static void screenshot(String name) {
        if (!BuildConfig.USE_LOCAL_EMULATORS
                || !"true".equals(InstrumentationRegistry.getArguments().getString("tv2Screens"))) return;
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        SystemClock.sleep(350);
        Bitmap bitmap = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
        try (FileOutputStream output = context.openFileOutput(name + ".png", Context.MODE_PRIVATE)) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output));
        } catch (IOException error) {
            throw new AssertionError(error);
        } finally {
            bitmap.recycle();
        }
    }

    static void signOut(ChatApplication app) {
        onView(withId(R.id.profile)).perform(activate());
        awaitVisible(withId(R.id.logout));
        onView(withId(R.id.logout)).perform(activate());
        onView(withId(android.R.id.button1)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .perform(activate());
        awaitVisible(withId(R.id.request_code));
        assertTrue(app.auth().getCurrentUser() == null);
    }

    private static String verificationCode(String phone) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(AUTH_CODES).openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        try (InputStream body = connection.getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(body, StandardCharsets.UTF_8))) {
            StringBuilder json = new StringBuilder();
            for (String line; (line = reader.readLine()) != null;) {
                json.append(line);
            }
            JSONArray codes = new JSONObject(json.toString()).getJSONArray("verificationCodes");
            for (int index = codes.length() - 1; index >= 0; index--) {
                JSONObject entry = codes.getJSONObject(index);
                if (phone.equals(entry.getString("phoneNumber"))) {
                    return entry.getString("code");
                }
            }
            throw new IllegalStateException("Auth Emulator did not issue a code for the test account");
        } finally {
            connection.disconnect();
        }
    }

    static void awaitVisible(Matcher<View> matcher) {
        long stop = SystemClock.elapsedRealtime() + 25000;
        Throwable last = null;
        while (SystemClock.elapsedRealtime() < stop) {
            try {
                onView(matcher).check(matches(isDisplayed()));
                return;
            } catch (AssertionError | RuntimeException e) {
                last = e;
                SystemClock.sleep(150);
            }
        }
        fail("View did not become visible: " + matcher + " (" + last + ")");
    }
}
