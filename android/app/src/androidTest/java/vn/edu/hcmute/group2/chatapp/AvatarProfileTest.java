package vn.edu.hcmute.group2.chatapp;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;
import static vn.edu.hcmute.group2.chatapp.Tv2EmulatorFlowTest.*;

import android.Manifest;
import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.MediaStore;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.data.mapper.ProfileMapper;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;
import vn.edu.hcmute.group2.chatapp.domain.repository.AvatarStorage;
import vn.edu.hcmute.group2.chatapp.ui.UserAvatarView;

@RunWith(AndroidJUnit4.class)
public final class AvatarProfileTest {
    private final ChatApplication app = (ChatApplication) InstrumentationRegistry.getInstrumentation()
            .getTargetContext().getApplicationContext();

    /** Explicit opt-in. Only the chosen dev test user's avatar may be touched. */
    @Test public void devProfileRoundTrip() throws Exception {
        assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("tv2DevAvatar")));
        assumeTrue(!BuildConfig.USE_LOCAL_EMULATORS && Build.VERSION.SDK_INT >= 29);
        FirebaseUser user = app.auth().getCurrentUser();
        assertNotNull("Sign in with a team test account", user);
        assertEquals("chatapp-group-2-dev", app.auth().getApp().getOptions().getProjectId());
        assertTrue(Arrays.asList(BuildConfig.CLOUD_TEST_PHONES.split(",")).contains(user.getPhoneNumber()));
        AvatarStorage real = app.avatarStorage();
        assertNotNull(real);
        FirebaseFirestore db = FirebaseFirestore.getInstance(app.auth().getApp());
        DocumentReference profile = db.collection("users").document(user.getUid());
        Object original = await(profile.get(Source.SERVER)).get("avatar");
        Uri sample = fixture();
        RecordingStorage tracker = new RecordingStorage(real);
        app.registerAvatarStorage(tracker);
        try {
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                choose(sample);
                scenario.recreate();
                awaitVisible(allOf(withId(R.id.save), isEnabled()));
                onView(withId(R.id.save)).perform(activate());
                awaitVisible(withId(R.id.edit));
                assertNotNull("Upload did not finish", tracker.uploaded);
                assertTrue("Missing reference on server", ProfileMapper.writeAvatar(tracker.uploaded)
                        .equals(await(profile.get(Source.SERVER)).get("avatar")));
                awaitPhoto(scenario);
            }
            try (ActivityScenario<MainActivity> reopened = ActivityScenario.launch(MainActivity.class)) {
                awaitVisible(withId(R.id.bottom_nav));
                onView(withId(R.id.profile)).perform(activate());
                awaitVisible(withId(R.id.edit));
                awaitPhoto(reopened);
            }
        } finally {
            app.registerAvatarStorage(real);
            app.getContentResolver().delete(sample, null, null);
            if (tracker.uploaded != null) {
                await(db.runTransaction(tx -> {
                    Object now = tx.get(profile).get("avatar");
                    if (Objects.equals(now, original)) return null;
                    if (!ProfileMapper.writeAvatar(tracker.uploaded).equals(now)) {
                        throw new IllegalStateException("Profile changed elsewhere. Do not overwrite.");
                    }
                    tx.update(profile, "avatar", original, "updatedAt", FieldValue.serverTimestamp());
                    return null;
                }));
            }
            assertTrue("Verify restoration of the dev profile", Objects.equals(original,
                    await(profile.get(Source.SERVER)).get("avatar")));
        }
    }

    private static AvatarRef testAvatar(String owner) {
        return new AvatarRef("SUPABASE", "avatars-private", "users/" + owner + "/" + java.util.UUID.randomUUID());
    }

    private void startLocalSession() {
        assumeTrue(BuildConfig.USE_LOCAL_EMULATORS && Build.VERSION.SDK_INT >= 29);
        if (Build.VERSION.SDK_INT >= 37) {
            InstrumentationRegistry.getInstrumentation().getUiAutomation().grantRuntimePermission(
                    app.getPackageName(), Manifest.permission.ACCESS_LOCAL_NETWORK);
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.auth().signOut());
    }

    /** Local Auth + Firestore, no Supabase access. Exercise failure recovery and a different viewer. */
    @Test public void localRetryAndOtherViewer() throws Exception {
        startLocalSession();
        Uri sample = fixture();
        AvatarStorage original = app.avatarStorage();
        String ownerPhone = "+16505550186";
        String viewerPhone = "+16505550187";
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            signIn(scenario, app, ownerPhone, false);
            String owner = app.auth().getCurrentUser().getUid();
            AvatarRef ref = testAvatar(owner);
            AtomicBoolean failUpload = new AtomicBoolean(true);
            AtomicBoolean failDownload = new AtomicBoolean(false);
            AtomicBoolean otherViewer = new AtomicBoolean(false);
            app.registerAvatarStorage(new AvatarStorage() {
                @Override public Task<AvatarRef> uploadUserAvatar(Uri source) {
                    if (failUpload.getAndSet(false)) return Tasks.forException(new java.io.IOException());
                    failDownload.set(true);
                    return Tasks.forResult(ref);
                }

                @Override public Task<Bitmap> downloadUserAvatar(String uid, AvatarRef photo) {
                    if (!ref.equals(photo) || !owner.equals(uid) || failDownload.getAndSet(false)) {
                        return Tasks.forException(new java.io.IOException());
                    }
                    if (!owner.equals(app.auth().getCurrentUser().getUid())) otherViewer.set(true);
                    return Tasks.forResult(sampleBitmap());
                }
            });
            choose(sample);
            String oldName = await(app.accounts().getProfile(owner)).getDisplayName();
            String newName = "Minh".equals(oldName) ? "An" : "Minh";
            onView(withId(R.id.name)).perform(replaceText(newName));
            scenario.recreate();
            awaitVisible(allOf(withId(R.id.save), isEnabled()));
            onView(withId(R.id.save)).perform(activate());
            awaitVisible(withText(R.string.profile_avatar_upload_failed));
            assertNotEquals(ref, await(app.accounts().getProfile(owner)).getAvatar());
            assertEquals(oldName, await(app.accounts().getProfile(owner)).getDisplayName());
            onView(withId(R.id.save)).perform(activate());
            // A repeated run can briefly show the previous profile and its own retry button.
            // Wait until the failed download belongs to this update before retrying it.
            awaitVisible(withId(R.id.edit));
            awaitVisible(allOf(withId(R.id.name), withText(newName)));
            awaitVisible(withId(R.id.retry_photo));
            onView(withId(R.id.retry_photo)).perform(activate());
            awaitPhoto(scenario);
            assertEquals(ref, await(app.accounts().getProfile(owner)).getAvatar());
            awaitVisible(allOf(withId(R.id.name), withText(newName)));
            screenshot("10-avatar");
            signOut(app);
            signIn(scenario, app, viewerPhone, false);
            await(app.accounts().removeContact(owner));
            onView(withId(R.id.people_list)).perform(activate());
            awaitVisible(withId(R.id.find_people));
            onView(withId(R.id.find_people)).perform(activate());
            awaitVisible(withId(R.id.search));
            onView(withId(R.id.phone)).perform(replaceText(ownerPhone));
            onView(withId(R.id.search)).perform(activate());
            awaitVisible(withId(R.id.details));
            awaitPhoto(scenario);
            assertTrue(otherViewer.get());
            onView(withId(R.id.details)).perform(activate());
            awaitVisible(withId(R.id.add));
            awaitPhoto(scenario);
            screenshot("11-peer-avatar");
            onView(withId(R.id.add)).perform(activate());
            awaitVisible(allOf(withId(R.id.add), withContentDescription(R.string.people_added)));
            onView(withId(R.id.message)).perform(activate());
            awaitVisible(withId(R.id.message_input));
            androidx.test.espresso.Espresso.pressBack();
            awaitVisible(withId(R.id.add));
            androidx.test.espresso.Espresso.pressBack();
            awaitVisible(withId(R.id.details));
            androidx.test.espresso.Espresso.pressBack();
            awaitVisible(withId(R.id.filter));
            awaitPhoto(scenario);
            onView(withId(R.id.chat_list)).perform(activate());
            awaitVisible(withId(R.id.conversation_list));
            awaitPhoto(scenario);
        } finally {
            app.registerAvatarStorage(original);
            app.getContentResolver().delete(sample, null, null);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.auth().signOut());
        }
    }

    @Test public void avatarOnlyShouldPreserveUpdatedServerName() throws Exception {
        startLocalSession();
        Uri sample = fixture();
        AvatarStorage original = app.avatarStorage();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            signIn(scenario, app, "+16505550188", false);
            String owner = app.auth().getCurrentUser().getUid();
            AvatarRef ref = testAvatar(owner);
            app.registerAvatarStorage(new AvatarStorage() {
                @Override public Task<AvatarRef> uploadUserAvatar(Uri source) { return Tasks.forResult(ref); }
                @Override public Task<Bitmap> downloadUserAvatar(String uid, AvatarRef avatar) {
                    return Tasks.forResult(sampleBitmap());
                }
            });
            DocumentReference profile = FirebaseFirestore.getInstance(app.auth().getApp())
                    .collection("users").document(owner);
            await(app.accounts().saveProfile("Original", null));
            choose(sample);
            awaitVisible(allOf(withId(R.id.name), withText("Original")));

            // Simulate the same user's other session updating the name while the edit screen is open.
            await(profile.update("displayName", "Edited elsewhere", "updatedAt", FieldValue.serverTimestamp()));
            assertEquals("Edited elsewhere", await(profile.get(Source.SERVER)).getString("displayName"));
            onView(withId(R.id.save)).perform(activate());
            awaitVisible(withId(R.id.edit));
            DocumentSnapshot saved = await(profile.get(Source.SERVER));
            assertEquals(ProfileMapper.writeAvatar(ref), saved.get("avatar"));
            assertEquals("Edited elsewhere", saved.getString("displayName"));
            awaitVisible(allOf(withId(R.id.name), withText("Edited elsewhere")));
        } finally {
            app.registerAvatarStorage(original);
            app.getContentResolver().delete(sample, null, null);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.auth().signOut());
        }
    }

    @Test public void nameOnlyShouldPreserveUpdatedServerAvatar() throws Exception {
        startLocalSession();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            signIn(scenario, app, "+16505550189", false);
            String owner = app.auth().getCurrentUser().getUid();
            DocumentReference profile = FirebaseFirestore.getInstance(app.auth().getApp())
                    .collection("users").document(owner);
            AvatarRef first = testAvatar(owner);
            await(app.accounts().saveProfile("Original", first));
            DocumentSnapshot initial = await(profile.get(Source.SERVER));
            assertEquals("Original", initial.getString("displayName"));
            assertEquals(ProfileMapper.writeAvatar(first), initial.get("avatar"));

            onView(withId(R.id.profile)).perform(activate());
            awaitVisible(withId(R.id.edit));
            onView(withId(R.id.edit)).perform(activate());
            awaitVisible(allOf(withId(R.id.name), withText("Original"), isEnabled()));
            onView(withId(R.id.name)).perform(replaceText("  Updated here  "));
            AvatarRef other = testAvatar(owner);
            await(profile.update("avatar", ProfileMapper.writeAvatar(other), "updatedAt", FieldValue.serverTimestamp()));
            onView(withId(R.id.save)).perform(activate());
            awaitVisible(withId(R.id.edit));
            DocumentSnapshot saved = await(profile.get(Source.SERVER));
            assertEquals("Updated here", saved.getString("displayName"));
            assertEquals(ProfileMapper.writeAvatar(other), saved.get("avatar"));
            assertEquals(initial.getTimestamp("createdAt"), saved.getTimestamp("createdAt"));
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.auth().signOut());
        }
    }

    private void choose(Uri sample) {
        awaitVisible(withId(R.id.bottom_nav));
        onView(withId(R.id.profile)).perform(activate());
        awaitVisible(withId(R.id.edit));
        onView(withId(R.id.edit)).perform(activate());
        awaitVisible(allOf(withId(R.id.pick_avatar), isEnabled()));
        // Intercept only the system picker. Exercise the button and the real activity-result callback.
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        String action = new ActivityResultContracts.PickVisualMedia().createIntent(app,
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build()).getAction();
        Instrumentation.ActivityMonitor picker = new Instrumentation.ActivityMonitor() {
            @Override public Instrumentation.ActivityResult onStartActivity(Intent intent) {
                if (!Objects.equals(action, intent.getAction())) return null;
                return new Instrumentation.ActivityResult(Activity.RESULT_OK, new Intent().setData(sample));
            }
        };
        instrumentation.addMonitor(picker);
        try {
            onView(withId(R.id.pick_avatar)).perform(activate());
            awaitVisible(withId(R.id.preview));
        } finally {
            instrumentation.removeMonitor(picker);
        }
        awaitVisible(allOf(withId(R.id.save), isEnabled()));
    }

    private static void awaitPhoto(ActivityScenario<MainActivity> scenario) {
        long until = SystemClock.elapsedRealtime() + 30000;
        AtomicBoolean visible = new AtomicBoolean();
        while (SystemClock.elapsedRealtime() < until) {
            scenario.onActivity(activity -> {
                UserAvatarView photo = activity.findViewById(R.id.avatar);
                visible.set(photo != null && photo.isShown() && photo.state() == UserAvatarView.State.READY);
            });
            if (visible.get()) return;
            SystemClock.sleep(150);
        }
        fail("No decoded avatar in the current screen");
    }

    private static Bitmap sampleBitmap() {
        Bitmap image = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        canvas.drawColor(0xff2651ac);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xff82d8ff);
        canvas.drawCircle(120, 25, 54, paint);
        paint.setColor(0xffffd874);
        canvas.drawCircle(45, 65, 22, paint);
        paint.setColor(0xff35bcac);
        canvas.drawCircle(58, 175, 83, paint);
        paint.setColor(0xff113975);
        canvas.drawCircle(142, 166, 78, paint);
        return image;
    }

    private Uri fixture() throws Exception {
        ContentResolver resolver = app.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "tv2-test-avatar.png");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        assertNotNull(uri);
        try (OutputStream stream = resolver.openOutputStream(uri)) {
            assertTrue(sampleBitmap().compress(Bitmap.CompressFormat.PNG, 100, stream));
        }
        return uri;
    }

    private static <T> T await(Task<T> task) throws Exception {
        return Tasks.await(task, 30, TimeUnit.SECONDS);
    }

    private static final class RecordingStorage implements AvatarStorage {
        final AvatarStorage delegate;
        volatile AvatarRef uploaded;
        RecordingStorage(AvatarStorage delegate) { this.delegate = delegate; }

        @Override public Task<AvatarRef> uploadUserAvatar(Uri source) {
            return delegate.uploadUserAvatar(source).continueWith(task -> {
                uploaded = task.getResult();
                return uploaded;
            });
        }
        @Override public Task<Bitmap> downloadUserAvatar(String uid, AvatarRef ref) {
            return delegate.downloadUserAvatar(uid, ref);
        }
    }
}
