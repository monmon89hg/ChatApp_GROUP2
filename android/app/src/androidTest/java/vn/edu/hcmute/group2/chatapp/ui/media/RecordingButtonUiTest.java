package vn.edu.hcmute.group2.chatapp.ui.media;

import static org.junit.Assert.*;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.R;

/** Inflated UI/state only: never requests permission, records audio or touches cloud data. */
@RunWith(AndroidJUnit4.class)
public final class RecordingButtonUiTest {
    private ImageButton button() {
        Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
        Context themed=new ContextThemeWrapper(target,R.style.Theme_ChatApp);
        View root=LayoutInflater.from(themed).inflate(R.layout.fragment_chat,null,false);
        return root.findViewById(R.id.record_button);
    }
    @Test public void composerUsesIconOnlyWithAccessibleMinimumTouchTarget() {
        onMain(()->{
            ImageButton button=button();assertNotNull(button.getDrawable());
            assertEquals(button.getContext().getString(R.string.media_record),button.getContentDescription());
            int minimum=button.getResources().getDimensionPixelSize(R.dimen.touch_target_min);
            assertTrue(button.getLayoutParams().width>=minimum);assertTrue(button.getLayoutParams().height>=minimum);
            assertNotNull(button.getBackground()); // Transparent selectable feedback, not a filled button.
        });
    }
    @Test public void startStopAndReturnUseDifferentIconsAndTranslatedDescriptions() {
        onMain(()->{
            ImageButton button=button();RecordingButtonUi.render(button,false);Bitmap mic=draw(button.getDrawable());
            RecordingButtonUi.render(button,true);
            assertEquals(button.getContext().getString(R.string.media_stop_recording),button.getContentDescription());
            Bitmap stop=draw(button.getDrawable());assertFalse(mic.sameAs(stop));RecordingButtonUi.render(button,false);
            assertEquals(button.getContext().getString(R.string.media_record),button.getContentDescription());
            Bitmap restored=draw(button.getDrawable());assertTrue(mic.sameAs(restored));
            mic.recycle();stop.recycle();restored.recycle();
        });
    }
    @Test public void stateRenderingDoesNotEnableBusyControlAndDisabledTintIsDistinct() {
        onMain(()->{
            ImageButton button=button();button.setEnabled(false);RecordingButtonUi.render(button,true);assertFalse(button.isEnabled());
            int disabled=button.getImageTintList().getColorForState(new int[]{-android.R.attr.state_enabled},0);
            int enabled=button.getImageTintList().getColorForState(new int[]{android.R.attr.state_enabled},0);
            assertNotEquals(enabled,disabled);assertEquals(button.getContext().getColor(R.color.chat_text_tertiary),disabled);
        });
    }
    private static void onMain(Runnable action) {
        AtomicReference<Throwable> failure=new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            try{action.run();}catch(Throwable error){failure.set(error);}
        });
        if(failure.get()!=null)throw new AssertionError("Recording UI assertion failed",failure.get());
    }
    private static Bitmap draw(Drawable drawable) {
        Bitmap image=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);
        drawable.setBounds(0,0,32,32);drawable.draw(new Canvas(image));return image;
    }
}
