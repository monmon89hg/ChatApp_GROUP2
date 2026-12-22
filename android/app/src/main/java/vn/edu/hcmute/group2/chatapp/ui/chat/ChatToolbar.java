package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.view.LayoutInflater;
import androidx.annotation.Nullable;
import com.google.android.material.appbar.MaterialToolbar;
import vn.edu.hcmute.group2.chatapp.databinding.ChatPeerHeaderBinding;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

final class ChatToolbar {
    private final MaterialToolbar toolbar;
    private ChatPeerHeaderBinding header;

    ChatToolbar(@Nullable MaterialToolbar toolbar) {
        this.toolbar = toolbar;
    }

    void render(ChatViewModel.UiState state) {
        if (toolbar == null) return;
        if (state.isGroup || state.peerUid == null || state.accessLost) {
            clear();
            toolbar.setTitle(state.title);
            return;
        }
        toolbar.setTitle(null);
        if (header == null) {
            header = ChatPeerHeaderBinding.inflate(LayoutInflater.from(toolbar.getContext()), toolbar, true);
        }
        header.peerName.setText(state.title);
        header.peerAvatar.bind(state.senderProfiles.get(state.peerUid), AccountUi.initials(state.title));
    }

    // The activity may have already set the next screen's title.
    void clear() {
        if (header != null) {
            toolbar.removeView(header.getRoot());
            header = null;
        }
    }
}
