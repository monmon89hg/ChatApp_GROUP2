package vn.edu.hcmute.group2.chatapp.ui.media;

import android.widget.ImageButton;
import vn.edu.hcmute.group2.chatapp.R;

/** Icon-only recording control; does not start recording or change the enabled state. */
final class RecordingButtonUi {
    private RecordingButtonUi() {}
    static void render(ImageButton button, boolean recording) {
        button.setImageResource(recording ? R.drawable.ic_media_stop : R.drawable.ic_mic);
        button.setContentDescription(button.getContext().getString(
                recording ? R.string.media_stop_recording : R.string.media_record));
    }
}
