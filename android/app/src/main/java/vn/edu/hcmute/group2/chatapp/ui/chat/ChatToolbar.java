package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.view.LayoutInflater;
import androidx.annotation.Nullable;
import com.google.android.material.appbar.MaterialToolbar;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.ChatPeerHeaderBinding;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

final class ChatToolbar {
    private final MaterialToolbar toolbar;
    private ChatPeerHeaderBinding header;
    private boolean groupHeader;

    ChatToolbar(@Nullable MaterialToolbar toolbar) {
        this.toolbar = toolbar;
    }

    void render(ChatViewModel.UiState state) {
        if (toolbar == null) return;
        if (state.isGroup || state.peerUid == null || state.accessLost) {
            boolean showGroup = state.isGroup && !state.accessLost;
            if (header != null || groupHeader != showGroup) clear();
            toolbar.setTitle(state.title);
            if (showGroup && !groupHeader) {
                groupHeader = true;
                toolbar.setLogo(R.drawable.ic_people);
                toolbar.setOnClickListener(v -> openDetails());
            }
            return;
        }
        if (groupHeader) clear();
        toolbar.setTitle(null);
        if (header == null) {
            header = ChatPeerHeaderBinding.inflate(LayoutInflater.from(toolbar.getContext()), toolbar, true);
            header.getRoot().setOnClickListener(v -> openDetails());
        }
        header.getRoot().setContentDescription(state.title + ", "
                + toolbar.getContext().getString(R.string.chat_menu_info));
        header.peerName.setText(state.title);
        header.peerAvatar.bind(state.senderProfiles.get(state.peerUid), AccountUi.initials(state.title));
    }

    private void openDetails() {
        toolbar.getMenu().performIdentifierAction(R.id.action_conversation_info, 0);
    }

    // The activity may have already set the next screen's title.
    void clear() {
        if (groupHeader) {
            toolbar.setLogo(null);
            toolbar.setOnClickListener(null);
            toolbar.setClickable(false);
            groupHeader = false;
        }
        if (header != null) {
            toolbar.removeView(header.getRoot());
            header = null;
        }
    }
}
