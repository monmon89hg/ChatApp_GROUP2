package vn.edu.hcmute.group2.chatapp.ui.media;

import com.google.android.material.button.MaterialButton;
import vn.edu.hcmute.group2.chatapp.R;

/** Icon-only recording control; does not start recording or change the enabled state. */
final class RecordingButtonUi {
    private RecordingButtonUi() {}
    static void render(MaterialButton button, boolean recording) {
        vn.edu.hcmute.group2.chatapp.ui.AccountUi.action(button,
                recording ? R.drawable.ic_media_stop : R.drawable.ic_mic,
                recording ? R.string.media_stop : R.string.media_record);
    }
}
