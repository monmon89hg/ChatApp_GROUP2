package vn.edu.hcmute.group2.chatapp;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import android.Manifest;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import java.io.BufferedReader;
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

    @Test
    public void otpProfileContactsAndLogoutUseTheFirebaseEmulators() throws Exception {
        assumeTrue(BuildConfig.USE_LOCAL_EMULATORS);
        ChatApplication app = (ChatApplication) InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        if (Build.VERSION.SDK_INT >= 37) {
            InstrumentationRegistry.getInstrumentation().getUiAutomation().grantRuntimePermission(
                    app.getPackageName(), Manifest.permission.ACCESS_LOCAL_NETWORK);
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.auth().signOut());
        final String firstPhone = "+16505550181";
        final String secondPhone = "+16505550182";
        final String firstName = "Minh " + UUID.randomUUID().toString().substring(0, 4);
        final String secondName = "An " + UUID.randomUUID().toString().substring(0, 4);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            signIn(app, secondPhone, false);
            FirebaseUser second = app.auth().getCurrentUser();
            String secondUid = second.getUid();
            editProfile(scenario, secondName);
            signOut(app);

            signIn(app, firstPhone, true);
            String firstUid = app.auth().getCurrentUser().getUid();
            editProfile(scenario, firstName);
            Tasks.await(app.accounts().removeContact(secondUid), 12, TimeUnit.SECONDS);
            assertFalse(Tasks.await(app.accounts().isContact(secondUid), 12, TimeUnit.SECONDS));
            onView(withId(R.id.people_list)).perform(click());
            awaitVisible(withId(R.id.find_people));
            onView(withId(R.id.find_people)).perform(click());
            awaitVisible(withId(R.id.search));

            onView(withId(R.id.phone)).perform(replaceText(firstPhone), closeSoftKeyboard());
            onView(withId(R.id.search)).perform(click());
            awaitVisible(withText(R.string.people_self));
            onView(withId(R.id.phone)).perform(replaceText("+16505550199"), closeSoftKeyboard());
            onView(withId(R.id.search)).perform(click());
            awaitVisible(withText(R.string.people_not_found));
            onView(withId(R.id.phone)).perform(replaceText(secondPhone), closeSoftKeyboard());
            onView(withId(R.id.search)).perform(click());
            awaitVisible(withText(secondName));
            onView(withId(R.id.details)).perform(click());
            awaitVisible(withId(R.id.add));
            onView(withId(R.id.add)).perform(click());
            awaitVisible(withText(R.string.people_added));
            Tasks.await(app.accounts().addContact(secondUid), 12, TimeUnit.SECONDS);
            assertEquals(1L, Tasks.await(app.accounts().listContacts(), 12, TimeUnit.SECONDS).stream()
                    .filter(contact -> secondUid.equals(contact.getUid())).count());
            scenario.recreate();
            awaitVisible(allOf(withId(R.id.name), withText(secondName)));
            onView(withId(R.id.toolbar)).check(matches(isDisplayed()));
            signOutFromDetail(app);

            signIn(app, secondPhone, false);
            assertFalse(Tasks.await(app.accounts().isContact(firstUid), 12, TimeUnit.SECONDS));
            assertEquals(secondName, Tasks.await(app.accounts().getProfile(secondUid), 12, TimeUnit.SECONDS)
                    .getDisplayName());
            signOut(app);
            assertTrue(app.auth().getCurrentUser() == null);
        }
    }

    private static void signIn(ChatApplication app, String phone, boolean checkWrongOtp) throws Exception {
        awaitVisible(withId(R.id.request_code));
        onView(withId(R.id.phone)).perform(replaceText(phone), closeSoftKeyboard());
        onView(withId(R.id.request_code)).perform(click());
        awaitVisible(withId(R.id.otp_code));
        String code = verificationCode(phone);
        if (checkWrongOtp) {
            String wrong = code.equals("000000") ? "111111" : "000000";
            onView(withId(R.id.otp_code)).perform(replaceText(wrong), closeSoftKeyboard());
            onView(withId(R.id.verify_code)).perform(click());
            awaitVisible(withText(R.string.auth_error_code));
        }
        onView(withId(R.id.otp_code)).perform(replaceText(code), closeSoftKeyboard());
        onView(withId(R.id.verify_code)).perform(click());
        awaitVisible(withId(R.id.bottom_nav));
        assertEquals(phone, app.auth().getCurrentUser().getPhoneNumber());
    }

    private static void editProfile(ActivityScenario<MainActivity> scenario, String name) {
        onView(withId(R.id.profile)).perform(click());
        awaitVisible(withId(R.id.edit));
        onView(withId(R.id.edit)).perform(click());
        awaitVisible(withId(R.id.name));
        awaitVisible(withId(R.id.avatar));
        awaitVisible(allOf(withId(R.id.pick_avatar), isEnabled()));
        onView(withId(R.id.name)).perform(replaceText(name), closeSoftKeyboard());
        scenario.recreate();
        awaitVisible(allOf(withId(R.id.name), withText(name)));
        onView(withId(R.id.save)).perform(click());
        awaitVisible(allOf(withId(R.id.name), withText(name)));
        awaitVisible(withId(R.id.logout));
    }

    private static void signOutFromDetail(ChatApplication app) {
        pressBack();
        awaitVisible(withId(R.id.search));
        pressBack();
        awaitVisible(withId(R.id.bottom_nav));
        signOut(app);
    }

    private static void signOut(ChatApplication app) {
        onView(withId(R.id.profile)).perform(click());
        awaitVisible(withId(R.id.logout));
        onView(withId(R.id.logout)).perform(click());
        onView(withId(android.R.id.button1)).perform(click());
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

    private static void awaitVisible(Matcher<View> matcher) {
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
