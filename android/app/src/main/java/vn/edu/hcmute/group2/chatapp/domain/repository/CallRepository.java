package vn.edu.hcmute.group2.chatapp.domain.repository;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

import vn.edu.hcmute.group2.chatapp.domain.call.CallSession;
import vn.edu.hcmute.group2.chatapp.domain.call.CallType;

public interface CallRepository {

    Task<String> createCall(
            String conversationId,
            String calleeUid,
            CallType type
    );

    Task<Void> acceptCall(String callId);

    Task<Void> declineCall(String callId);

    Task<Void> cancelCall(String callId);

    Task<Void> endCall(String callId);

    ListenerRegistration observeCall(
            String callId,
            CallListener listener
    );

    ListenerRegistration observeIncomingCalls(
            IncomingCallsListener listener
    );

    interface CallListener {

        void onChanged(CallSession session);

        void onError(Exception error);
    }

    interface IncomingCallsListener {

        void onChanged(List<CallSession> calls);

        void onError(Exception error);
    }
}
