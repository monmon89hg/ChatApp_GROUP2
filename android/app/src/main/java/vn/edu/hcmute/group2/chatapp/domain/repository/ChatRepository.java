package vn.edu.hcmute.group2.chatapp.domain.repository;

import com.google.android.gms.tasks.Task;
import java.util.List;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.Conversation;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageCursor;
import vn.edu.hcmute.group2.chatapp.domain.model.MessagePage;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

public interface ChatRepository {
    Task<String> openDirect(String peerUid);

    Subscription observeConversations(DataObserver<List<Conversation>> observer);

    Subscription observeMessages(String conversationId, DataObserver<List<Message>> observer);

    Task<MessagePage> loadOlder(String conversationId, MessageCursor cursor);

    Task<Message> sendText(String conversationId, String messageId, String text);

    Task<Message> sendMedia(
            String conversationId,
            String messageId,
            MessageType type,
            Attachment attachment);
}
