package vn.edu.hcmute.group2.chatapp.ui.chat;

import static org.junit.Assert.*;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.appbar.MaterialToolbar;
import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.ui.UserAvatarView;

@RunWith(AndroidJUnit4.class)
public class ChatToolbarTest {
    @Test public void directHeaderFitsBesideCallsAndLeavesWithChat() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = new ContextThemeWrapper(
                    InstrumentationRegistry.getInstrumentation().getTargetContext(), R.style.Theme_ChatApp);
            MaterialToolbar toolbar = new MaterialToolbar(context);
            toolbar.setNavigationIcon(R.drawable.ic_back);
            toolbar.inflateMenu(R.menu.chat_detail_menu);
            toolbar.getMenu().findItem(R.id.action_voice_call).setVisible(true);
            toolbar.getMenu().findItem(R.id.action_video_call).setVisible(true);
            int[] detailRequests = {0};
            toolbar.getMenu().findItem(R.id.action_conversation_info).setOnMenuItemClickListener(item -> {
                detailRequests[0]++;
                return true;
            });
            ChatToolbar chat = new ChatToolbar(toolbar);
            chat.render(state("Member2", false));
            layout(toolbar, 360);
            UserAvatarView avatar = toolbar.findViewById(R.id.peer_avatar);
            TextView name = toolbar.findViewById(R.id.peer_name);
            assertEquals("M", avatar.getText().toString());
            assertTrue(((View) name.getParent()).performClick());
            assertEquals(1, detailRequests[0]);
            assertEquals("Member2", name.getText().toString());
            assertTrue(avatar.getWidth() > 0 && avatar.getRight() < name.getLeft());
            assertTrue(name.getWidth() > 0);
            assertEquals(0, name.getLayout().getEllipsisCount(0));

            chat.render(state("Nguyễn Văn A với tên hiển thị rất dài", false));
            layout(toolbar, 320);
            assertSame(avatar, toolbar.findViewById(R.id.peer_avatar));
            assertEquals("N", avatar.getText().toString());
            assertTrue(name.getLayout().getEllipsisCount(0) > 0);
            View voice = toolbar.findViewById(R.id.action_voice_call);
            View video = toolbar.findViewById(R.id.action_video_call);
            assertNotNull(voice);
            assertNotNull(video);
            assertTrue(((View) name.getParent()).getRight() <= ((View) voice.getParent()).getLeft());

            chat.render(state("Group", true));
            assertNull(toolbar.findViewById(R.id.peer_avatar));
            assertEquals("Group", toolbar.getTitle());
            assertTrue(toolbar.performClick());
            assertEquals(2, detailRequests[0]);
            chat.render(state("Member2", false));
            toolbar.setTitle("Search");
            chat.clear();
            assertNull(toolbar.findViewById(R.id.peer_avatar));
            assertEquals("Search", toolbar.getTitle());
            assertNull(toolbar.getLogo());
            assertFalse(toolbar.performClick());
            assertEquals(2, detailRequests[0]);
        });
    }

    private static void layout(MaterialToolbar toolbar, int widthDp) {
        float density = toolbar.getResources().getDisplayMetrics().density;
        int width = Math.round(widthDp * density);
        int height = Math.round(56 * density);
        toolbar.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        toolbar.layout(0, 0, width, height);
    }

    private static ChatViewModel.UiState state(String title, boolean group) {
        UserProfile peer = new UserProfile("peer", title, null, 0, 0);
        return new ChatViewModel.UiState("me", title, group, group ? null : "peer",
                false, false, false, Collections.emptyList(), Collections.singletonMap("peer", peer),
                0, false);
    }
}
