package vn.edu.hcmute.group2.chatapp.ui.call;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.domain.call.CallSession;
import vn.edu.hcmute.group2.chatapp.domain.call.CallRinging;
import vn.edu.hcmute.group2.chatapp.domain.call.CallStatus;
import vn.edu.hcmute.group2.chatapp.domain.call.CallType;
import vn.edu.hcmute.group2.chatapp.domain.repository.CallRepository;

public final class CallViewModel extends AndroidViewModel {

    private final CallRepository repository;

    private final MutableLiveData<CallSession> activeCall =
            new MutableLiveData<>();

    private final MutableLiveData<List<CallSession>> incomingCalls =
            new MutableLiveData<>(new ArrayList<>());

    private final MutableLiveData<Boolean> loading =
            new MutableLiveData<>(false);

    private final MutableLiveData<Boolean> incomingUnavailable = new MutableLiveData<>(false);
    public LiveData<Boolean> incomingUnavailable() { return incomingUnavailable; }

    private final MutableLiveData<String> error =
            new MutableLiveData<>();

    private ListenerRegistration activeCallListener;
    private ListenerRegistration incomingCallListener;

    private String activeCallId;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable expireIncoming = () -> publishIncoming(incomingCalls.getValue());
    private final Runnable expireOutgoing = this::cancelUnanswered;
    private int generation = 0;
    private boolean cleared = false;

    public CallViewModel(@NonNull Application application) {
        super(application);

        ChatApplication app = (ChatApplication) application;
        repository = app.calls();
    }

    public LiveData<CallSession> activeCall() {
        return activeCall;
    }

    public LiveData<List<CallSession>> incomingCalls() {
        return incomingCalls;
    }

    public LiveData<Boolean> loading() {
        return loading;
    }

    public LiveData<String> error() {
        return error;
    }

    // Create an outgoing call
    public void startCall(
            String conversationId,
            String calleeUid,
            CallType type
    ) {

        if (!repositoryReady()) {
            return;
        }

        if (Boolean.TRUE.equals(loading.getValue())
                || activeCallId != null) {
            return;
        }

        loading.setValue(true);

        int request = generation;

        repository.createCall(
                conversationId,
                calleeUid,
                type
        ).addOnSuccessListener(callId -> {

            if (cleared || request != generation) {
                return;
            }

            loading.setValue(false);
            observeCall(callId);

        }).addOnFailureListener(e -> {

            if (cleared || request != generation) {
                return;
            }

            loading.setValue(false);
            reportError(e);
        });
    }

    // Observe incoming calls
    public void startIncomingListener() {

        if (!repositoryReady()
                || incomingCallListener != null) {
            return;
        }

        int request = generation;
        incomingCallListener =
                repository.observeIncomingCalls(
                        new CallRepository.IncomingCallsListener() {

                            @Override
                            public void onChanged(
                                    List<CallSession> calls) {

                                if (!cleared && request == generation) {
                                    incomingUnavailable.setValue(false);
                                    publishIncoming(calls);
                                }
                            }

                            @Override
                            public void onError(Exception e) {
                                if (!cleared && request == generation) {
                                    incomingUnavailable.setValue(true);
                                }
                            }
                        });
    }

    // Recheck even when a disconnected caller no longer writes to Firestore.
    private void publishIncoming(List<CallSession> calls) {
        handler.removeCallbacks(expireIncoming);
        List<CallSession> fresh = new ArrayList<>();
        long now = System.currentTimeMillis();
        long next = CallRinging.TIMEOUT_MS;
        if (calls != null) {
            for (CallSession call : calls) {
                long left = CallRinging.remainingMillis(call, now);
                if (left > 0) {
                    fresh.add(call);
                    next = Math.min(next, left);
                }
            }
        }
        incomingCalls.setValue(fresh);
        if (!fresh.isEmpty()) handler.postDelayed(expireIncoming, next);
    }

    private void cancelUnanswered() {
        CallSession call = activeCall.getValue();
        if (cleared || call == null || activeCallId == null || !activeCallId.equals(call.getCallId())
                || !CallStatus.RINGING.name().equals(call.getStatus())) return;
        // The transaction checks the caller and current state, so an accepted call wins the race.
        cancelCall(activeCallId);
    }

    public void observeCall(String callId) {

        if (!repositoryReady()) {
            return;
        }

        removeActiveListener();

        activeCallId = callId;
        activeCall.setValue(null);

        activeCallListener = repository.observeCall(
                callId,
                new CallRepository.CallListener() {

                    @Override
                    public void onChanged(CallSession session) {

                        if (cleared
                                || !callId.equals(activeCallId)) {
                            return;
                        }

                        handler.removeCallbacks(expireOutgoing);
                        activeCall.setValue(session);

                        try {
                            CallStatus status = CallStatus.valueOf(
                                    session.getStatus());

                            if (status == CallStatus.RINGING && session.getCreatedAt() != null) {
                                handler.postDelayed(expireOutgoing,
                                        CallRinging.remainingMillis(session, System.currentTimeMillis()));
                            } else if (status.isTerminal()) {
                                removeActiveListener();
                                activeCallId = null;
                            }

                        } catch (Exception e) {
                            reportError(e);
                        }
                    }

                    @Override
                    public void onError(Exception e) {
                        if (callId.equals(activeCallId)) {
                            removeActiveListener();
                            activeCallId = null;
                            reportError(e);
                        }
                    }
                });
    }

    // Accept an incoming call
    public void acceptCall(String callId) {

        if (!repositoryReady()
                || Boolean.TRUE.equals(loading.getValue())
                || activeCallId != null) {
            return;
        }

        execute(
                repository.acceptCall(callId),
                () -> observeCall(callId)
        );
    }

    // Decline an incoming call
    public void declineCall(String callId) {

        if (!repositoryReady()
                || Boolean.TRUE.equals(loading.getValue())) {
            return;
        }

        execute(repository.declineCall(callId), null);
    }

    // Cancel an outgoing call
    public void cancelCall(String callId) {

        if (!repositoryReady()
                || Boolean.TRUE.equals(loading.getValue())) {
            return;
        }

        execute(repository.cancelCall(callId), null);
    }

    // End an accepted call
    public void endCall(String callId) {

        if (!repositoryReady()
                || Boolean.TRUE.equals(loading.getValue())) {
            return;
        }

        execute(repository.endCall(callId), null);
    }

    private void execute(
            Task<Void> task,
            Runnable onSuccess
    ) {

        loading.setValue(true);

        int request = generation;

        task.addOnSuccessListener(unused -> {

            if (cleared || request != generation) {
                return;
            }

            loading.setValue(false);

            if (onSuccess != null) {
                onSuccess.run();
            }

        }).addOnFailureListener(e -> {

            if (cleared || request != generation) {
                return;
            }

            loading.setValue(false);
            reportError(e);
        });
    }

    private boolean repositoryReady() {

        if (cleared) {
            return false;
        }

        if (repository == null) {
            error.setValue("Call repository unavailable");
            return false;
        }

        return true;
    }

    private void reportError(Exception e) {

        if (!cleared) {
            error.setValue(
                    e.getMessage() == null
                            ? "Call operation failed"
                            : e.getMessage()
            );
        }
    }

    public void clearError() {
        error.setValue(null);
    }

    private void removeActiveListener() {
        handler.removeCallbacks(expireOutgoing);

        if (activeCallListener != null) {
            activeCallListener.remove();
            activeCallListener = null;
        }
    }

    public void stopIncomingListener() {
        handler.removeCallbacks(expireIncoming);

        if (incomingCallListener != null) {
            incomingCallListener.remove();
            incomingCallListener = null;
        }

        incomingCalls.setValue(new ArrayList<>());
    }

    // Reset when the user signs out
    public void resetSession() {
        incomingUnavailable.setValue(false);

        generation++;

        removeActiveListener();
        stopIncomingListener();

        activeCallId = null;

        activeCall.setValue(null);
        loading.setValue(false);
        error.setValue(null);
    }

    @Override
    protected void onCleared() {

        cleared = true;
        resetSession();

        super.onCleared();
    }
}
