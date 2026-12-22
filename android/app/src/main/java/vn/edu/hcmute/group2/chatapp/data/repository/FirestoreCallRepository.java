package vn.edu.hcmute.group2.chatapp.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import vn.edu.hcmute.group2.chatapp.domain.call.CallSession;
import vn.edu.hcmute.group2.chatapp.domain.call.CallRinging;
import vn.edu.hcmute.group2.chatapp.domain.call.CallStatus;
import vn.edu.hcmute.group2.chatapp.domain.call.CallType;
import vn.edu.hcmute.group2.chatapp.domain.repository.CallRepository;

public final class FirestoreCallRepository
        implements CallRepository {

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private final CollectionReference calls;

    public FirestoreCallRepository(
            FirebaseAuth auth,
            FirebaseFirestore firestore
    ) {
        this.auth = auth;
        this.firestore = firestore;
        this.calls = firestore.collection("calls");
    }

    private String currentUid() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? null : user.getUid();
    }

    // Create an outgoing call
    @Override
    public Task<String> createCall(
            String conversationId,
            String calleeUid,
            CallType type
    ) {

        String callerUid = currentUid();

        if (callerUid == null) {
            return Tasks.forException(
                    new IllegalStateException("Not signed in"));
        }

        if (conversationId == null
                || conversationId.isEmpty()
                || calleeUid == null
                || calleeUid.isEmpty()
                || callerUid.equals(calleeUid)
                || type == null) {

            return Tasks.forException(
                    new IllegalArgumentException("Invalid call"));
        }

        String callId = UUID.randomUUID().toString();
        String channelName = "call_" + callId;

        Map<String, Object> data = new HashMap<>();

        data.put("callId", callId);
        data.put("conversationId", conversationId);
        data.put("callerUid", callerUid);
        data.put("calleeUid", calleeUid);
        data.put("channelName", channelName);
        data.put("type", type.name());
        data.put("status", CallStatus.RINGING.name());
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("answeredAt", null);
        data.put("endedAt", null);

        return calls.document(callId)
                .set(data)
                .continueWith(task -> {
                    if (!task.isSuccessful()) {
                        throw task.getException();
                    }
                    return callId;
                });
    }

    // Accept an incoming call
    @Override
    public Task<Void> acceptCall(String callId) {
        return updateStatus(callId, CallStatus.ACCEPTED);
    }

    // Decline an incoming call
    @Override
    public Task<Void> declineCall(String callId) {
        return updateStatus(callId, CallStatus.DECLINED);
    }

    // Cancel an outgoing call
    @Override
    public Task<Void> cancelCall(String callId) {
        return updateStatus(callId, CallStatus.CANCELLED);
    }

    // End an active call
    @Override
    public Task<Void> endCall(String callId) {
        return updateStatus(callId, CallStatus.ENDED);
    }

    private Task<Void> updateStatus(
            String callId,
            CallStatus nextStatus
    ) {

        String uid = currentUid();

        if (uid == null) {
            return Tasks.forException(
                    new IllegalStateException("Not signed in"));
        }

        if (callId == null || callId.isEmpty()) {
            return Tasks.forException(
                    new IllegalArgumentException("Invalid call ID"));
        }

        DocumentReference ref = calls.document(callId);

        return firestore.<Void>runTransaction(transaction -> {

            DocumentSnapshot snapshot = transaction.get(ref);

            if (!snapshot.exists()) {
                throw new FirebaseFirestoreException(
                        "Call not found",
                        FirebaseFirestoreException.Code.NOT_FOUND);
            }

            String caller = snapshot.getString("callerUid");
            String callee = snapshot.getString("calleeUid");
            String status = snapshot.getString("status");

            boolean isCaller = uid.equals(caller);
            boolean isCallee = uid.equals(callee);

            boolean ringing =
                    CallStatus.RINGING.name().equals(status);

            boolean accepted =
                    CallStatus.ACCEPTED.name().equals(status);

            boolean allowed = false;

            Map<String, Object> updates = new HashMap<>();

            updates.put("status", nextStatus.name());

            switch (nextStatus) {

                case ACCEPTED:
                    com.google.firebase.Timestamp created = snapshot.getTimestamp("createdAt");
                    allowed = ringing && isCallee && created != null
                            && CallRinging.remainingMillis(created.toDate().getTime(),
                                    System.currentTimeMillis()) > 0;
                    updates.put(
                            "answeredAt",
                            FieldValue.serverTimestamp());
                    break;

                case DECLINED:
                    allowed = ringing && isCallee;
                    updates.put(
                            "endedAt",
                            FieldValue.serverTimestamp());
                    break;

                case CANCELLED:
                    allowed = ringing && isCaller;
                    updates.put(
                            "endedAt",
                            FieldValue.serverTimestamp());
                    break;

                case ENDED:
                    allowed = accepted && (isCaller || isCallee);
                    updates.put(
                            "endedAt",
                            FieldValue.serverTimestamp());
                    break;

                default:
                    break;
            }

            if (!allowed) {
                throw new FirebaseFirestoreException(
                        "Invalid call state transition",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED);
            }

            transaction.update(ref, updates);

            return null;
        });
    }

    // Observe a specific call
    @Override
    public ListenerRegistration observeCall(
            String callId,
            CallListener listener
    ) {

        return calls.document(callId)
                .addSnapshotListener((snapshot, error) -> {

                    if (error != null) {
                        listener.onError(error);
                        return;
                    }

                    if (snapshot == null || !snapshot.exists()) {
                        listener.onError(
                                new IllegalStateException(
                                        "Call not found"));
                        return;
                    }

                    try {
                        CallSession session =
                                snapshot.toObject(CallSession.class);

                        if (session != null) {
                            listener.onChanged(session);
                        }

                    } catch (Exception e) {
                        listener.onError(e);
                    }
                });
    }

    // Observe incoming calls for the current user
    @Override
    public ListenerRegistration observeIncomingCalls(
            IncomingCallsListener listener
    ) {

        String uid = currentUid();

        if (uid == null) {
            listener.onError(
                    new IllegalStateException("Not signed in"));

            return () -> {};
        }

        return calls
                .whereEqualTo("calleeUid", uid)
                .whereEqualTo(
                        "status",
                        CallStatus.RINGING.name())
                .addSnapshotListener((snapshot, error) -> {

                    if (error != null) {
                        listener.onError(error);
                        return;
                    }

                    List<CallSession> incoming = new ArrayList<>();

                    if (snapshot != null) {
                        try {
                            for (DocumentSnapshot doc
                                    : snapshot.getDocuments()) {

                                CallSession session =
                                        doc.toObject(CallSession.class);

                                if (session != null) {
                                    incoming.add(session);
                                }
                            }
                        } catch (Exception e) {
                            listener.onError(e);
                            return;
                        }
                    }

                    listener.onChanged(incoming);
                });
    }
}
