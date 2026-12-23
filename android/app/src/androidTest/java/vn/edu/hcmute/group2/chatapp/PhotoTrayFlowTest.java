package vn.edu.hcmute.group2.chatapp;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;
import static vn.edu.hcmute.group2.chatapp.Tv2EmulatorFlowTest.*;

import android.app.Instrumentation;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.MediaStore;
import com.google.android.gms.tasks.Tasks;
import java.util.concurrent.TimeUnit;
import android.widget.ImageView;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import vn.edu.hcmute.group2.chatapp.domain.AccountInput;
import vn.edu.hcmute.group2.chatapp.ui.media.ChatMediaViewModel;

/** Explicit opt-in, signed-in demo room. Only creates local temporary test images, never sends. */
public final class PhotoTrayFlowTest {
    @Test public void albumBackRotationAndQuality() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        assumeTrue("true".equals(args.getString("trayCheck")) && Build.VERSION.SDK_INT >= 29);
        Instrumentation runner = InstrumentationRegistry.getInstrumentation();
        ChatApplication app = (ChatApplication) runner.getTargetContext().getApplicationContext();
        assertTrue(BuildConfig.DEBUG);
        boolean local = BuildConfig.USE_LOCAL_EMULATORS;
        if (local) {
            Tv2EmulatorFlowTest.requireLocalNetwork();
            assertEquals("demo-chatapp-group2", app.auth().getApp().getOptions().getProjectId());
            runner.runOnMainSync(() -> app.auth().signOut());
        } else {
            assertEquals("chatapp-group-2-dev", app.auth().getApp().getOptions().getProjectId());
            assertNotNull(app.auth().getCurrentUser());
            List<String> allowed = Arrays.asList(BuildConfig.CLOUD_TEST_PHONES.split(","));
            assertTrue(allowed.contains(app.auth().getCurrentUser().getPhoneNumber()));
            String expected = args.getString("expectedPhones");
            if (expected != null) {
                assertEquals(Arrays.asList(expected.split(",")), allowed);
                for (String number : allowed) {
                    String formatted = number.substring(0,2)+" "+number.substring(2,5)+"-"
                            + number.substring(5,8)+"-"+number.substring(8);
                    assertEquals(number, AccountInput.phoneE164(formatted));
                }
            }
        }
        List<Uri> samples = new ArrayList<>();
        String album = "ChatApp Demo";
        ContentResolver resolver = app.getContentResolver();
        try {
            for (int i = 0; i < 9; i++) addPhoto(resolver, samples, album, i);
            try (ActivityScenario<MainActivity> screen = ActivityScenario.launch(MainActivity.class)) {
                String room;
                if (local) {
                    signIn(screen, app, "+16505550195", false);
                    String peer = app.auth().getCurrentUser().getUid();
                    Tasks.await(app.accounts().saveProfile("Minh Anh", null), 20, TimeUnit.SECONDS);
                    signOut(app);
                    signIn(screen, app, "+16505550196", false);
                    room = Tasks.await(app.chats().openDirect(peer), 20, TimeUnit.SECONDS);
                } else {
                    awaitVisible(withId(R.id.bottom_nav));
                    room = args.getString("conversationId");
                    assertNotNull(room);
                }
                screen.onActivity(a -> a.openConversation(room));
                awaitVisible(withId(R.id.gallery_button));
                onView(withId(R.id.gallery_button)).perform(activate());
                awaitVisible(allOf(withId(R.id.album), isEnabled()));
                androidx.test.espresso.Espresso.pressBack();
                awaitVisible(withId(R.id.message_input));
                screen.onActivity(a -> assertFalse(a.findViewById(R.id.photo_tray).isShown()));
                onView(withId(R.id.gallery_button)).perform(activate());
                screen.recreate();
                awaitVisible(allOf(withId(R.id.album), isEnabled()));
                for (boolean hd : new boolean[]{false, true}) {
                    if (hd) {
                        onView(withId(R.id.gallery_button)).perform(activate());
                        awaitVisible(allOf(withId(R.id.album), isEnabled()));
                        onView(withId(R.id.quality)).perform(activate());
                    }
                    awaitVisible(withText(hd ? R.string.tray_hd_on : R.string.tray_hd_off));
                    onView(withId(R.id.album)).perform(activate());
                    awaitVisible(withText(album));
                    onView(withText(album)).perform(androidx.test.espresso.action.ViewActions.click());
                    awaitVisible(allOf(withId(R.id.album), withText(album)));
                    awaitPhotos(screen);
                    if (local && hd && "true".equals(args.getString("trayScreenshot"))) {
                        SystemClock.sleep(450);
                        Bitmap screenshot = runner.getUiAutomation().takeScreenshot();
                        try (FileOutputStream output = app.openFileOutput("photo-tray.png", Context.MODE_PRIVATE)) {
                            assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output));
                        } finally { screenshot.recycle(); }
                    }
                    screen.onActivity(a -> {
                        RecyclerView list = a.findViewById(R.id.photos);
                        assertEquals(samples.size(), list.getAdapter().getItemCount());
                        list.getChildAt(0).performClick();
                    });
                    awaitVisible(allOf(withId(R.id.media_send_button), isEnabled()));
                    awaitVisible(withId(R.id.media_thumbnail));
                    AtomicReference<File> copy = new AtomicReference<>();
                    screen.onActivity(a -> {
                        assertFalse(a.findViewById(R.id.photo_tray).isShown());
                        ChatMediaViewModel media = new ViewModelProvider(Navigation.findNavController(
                                a.findViewById(R.id.message_input)).getBackStackEntry(R.id.chat_detail))
                                .get(ChatMediaViewModel.class);
                        copy.set(new File(media.state().getValue().path));
                    });
                    BitmapFactory.Options bounds = new BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    BitmapFactory.decodeFile(copy.get().getPath(), bounds);
                    assertEquals(hd ? 2000 : 1600, bounds.outWidth);
                    onView(withId(R.id.media_cancel_button)).perform(activate());
                    awaitVisible(allOf(withId(R.id.gallery_button), isEnabled()));
                    screen.onActivity(a -> assertFalse(a.findViewById(R.id.media_preview).isShown()));
                }
            }
        } finally {
            if (local) runner.runOnMainSync(() -> app.auth().signOut());
            for (Uri image : samples) resolver.delete(image, null, null);
        }
    }

    private static void awaitPhotos(ActivityScenario<MainActivity> screen) {
        AtomicBoolean ready = new AtomicBoolean();
        long end = SystemClock.elapsedRealtime() + 15000;
        do {
            screen.onActivity(a -> {
                RecyclerView list = a.findViewById(R.id.photos);
                if (list.getChildCount() < 3) return;
                for (int i = 0; i < list.getChildCount(); ++i) {
                    if (((ImageView)list.getChildAt(i)).getDrawable() == null) return;
                }
                ready.set(true);
            });
            if (!ready.get()) SystemClock.sleep(100);
        } while (!ready.get() && SystemClock.elapsedRealtime() < end);
        assertTrue("Missing photo thumbnails", ready.get());
    }

    @androidx.annotation.RequiresApi(29)
    private static void addPhoto(ContentResolver resolver, List<Uri> owned, String album, int i) throws Exception {
        ContentValues row = new ContentValues();
        row.put(MediaStore.Images.Media.DISPLAY_NAME, "fixture-"+i+".jpg");
        row.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/"+album+"/");
        row.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, row);
        assertNotNull(uri);
        owned.add(uri);
        Bitmap image = Bitmap.createBitmap(2000, 1400, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        float hue = (i * 103 + 20) % 360;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        canvas.drawColor(android.graphics.Color.HSVToColor(new float[]{hue, .35f, 1}));
        paint.setColor(0xfffff1c4);
        canvas.drawCircle(580 + (i % 3) * 400, 380 + (i % 2) * 130, 210, paint);
        for (int layer = 0; layer < 3; layer++) {
            paint.setColor(android.graphics.Color.HSVToColor(new float[]{
                    (hue + layer * 18) % 360, .50f + .1f * layer, .77f - .16f * layer}));
            float x = (layer + i) % 2 == 0 ? 350 : 1570;
            canvas.drawCircle(x, 1670 + 235 * layer, 1100, paint);
        }
        try (OutputStream stream = resolver.openOutputStream(uri)) {
            assertNotNull(stream);
            assertTrue(image.compress(Bitmap.CompressFormat.JPEG, 92, stream));
        } finally { image.recycle(); }
    }
}
