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
    private boolean iconApplied;
    private final android.graphics.drawable.Drawable previousOverflow;

    ChatToolbar(@Nullable MaterialToolbar toolbar) {
        this.toolbar = toolbar;
        previousOverflow = toolbar == null ? null : toolbar.getOverflowIcon();
    }

    void render(ChatViewModel.UiState state) {
        if (toolbar == null) return;
        if (!iconApplied) {
            toolbar.setOverflowIcon(androidx.appcompat.content.res.AppCompatResources.getDrawable(
                    toolbar.getContext(), R.drawable.ic_info));
            iconApplied = true;
        }
        if (state.isGroup || state.peerUid == null || state.accessLost) {
            boolean showGroup = state.isGroup && !state.accessLost;
            if (header != null || groupHeader != showGroup) clearHeader();
            toolbar.setTitle(state.title);
            if (showGroup && !groupHeader) {
                groupHeader = true;
                toolbar.setLogo(R.drawable.ic_people);
                toolbar.setOnClickListener(v -> openDetails());
            }
            return;
        }
        if (groupHeader) clearHeader();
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
        clearHeader();
        iconApplied = false;
        if (toolbar != null) toolbar.setOverflowIcon(previousOverflow);
    }

    private void clearHeader() {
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
