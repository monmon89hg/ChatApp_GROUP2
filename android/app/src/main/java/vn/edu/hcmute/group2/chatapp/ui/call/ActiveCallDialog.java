package vn.edu.hcmute.group2.chatapp.ui.call;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.agora.rtc2.Constants;
import io.agora.rtc2.IRtcEngineEventHandler;

import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.DialogActiveCallBinding;
import vn.edu.hcmute.group2.chatapp.domain.call.CallSession;
import vn.edu.hcmute.group2.chatapp.domain.call.CallStatus;
import android.view.SurfaceView;
import android.widget.FrameLayout;

public final class ActiveCallDialog extends DialogFragment {

    private static final String TAG = "ActiveCall";
    private static final String ARG_CALL_ID = "callId";
    private static final String ARG_PEER_NAME = "peerName";

    private DialogActiveCallBinding binding;
    private CallViewModel model;

    private RtcManager rtcManager;
    private final AgoraTokenClient tokenClient =
            new AgoraTokenClient();

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private String callId;

    private boolean connectingStarted = false;
    private boolean localJoined = false;
    private boolean remoteJoined = false;
    private boolean muted = false;
    private boolean speakerEnabled = false;
    private boolean terminal = false;
    // TV5 - Video call
    private boolean videoCall = false;
    private boolean cameraEnabled = true;

    private SurfaceView localVideoView;
    private SurfaceView remoteVideoView;

    private int remoteVideoUid = 0;

    private boolean tokenPending;
    private String rtcAppId;
    private int generation = 0;
    private long connectedAt = 0L;

    private final ActivityResultLauncher<String[]>
            permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(),
            result -> {

                if (!isCallActive()) {
                    return;
                }

                if (hasRequiredPermissions()) {
                    requestAgoraToken();
                } else {
                    connectingStarted = false;

                    binding.callStatus.setText(
                            R.string.call_permission_denied);
                }
            });

    public ActiveCallDialog() {
        super(R.layout.dialog_active_call);
    }

    public static ActiveCallDialog newInstance(
            String callId,
            String peerName
    ) {
        ActiveCallDialog dialog = new ActiveCallDialog();

        Bundle args = new Bundle();
        args.putString(ARG_CALL_ID, callId);
        args.putString(ARG_PEER_NAME, peerName);

        dialog.setArguments(args);
        return dialog;
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState
    ) {
        super.onViewCreated(view, savedInstanceState);

        binding = DialogActiveCallBinding.bind(view);

        model = new ViewModelProvider(requireActivity())
                .get(CallViewModel.class);

        callId = requireArguments()
                .getString(ARG_CALL_ID);

        String peerName = requireArguments()
                .getString(ARG_PEER_NAME);

        terminal = false;
        connectingStarted = false;
        localJoined = false;
        remoteJoined = false;
        muted = false;
        speakerEnabled = false;
        connectedAt = 0L;
        videoCall = false;
        cameraEnabled = true;
        remoteVideoUid = 0;
        localVideoView = null;
        remoteVideoView = null;
        binding.videoContainer.setVisibility(View.GONE);
        binding.videoControls.setVisibility(View.GONE);
        binding.voiceCallIcon.setVisibility(View.VISIBLE);
        binding.cameraButton.setEnabled(false);
        binding.switchCameraButton.setEnabled(false);

        setCancelable(false);

        if (peerName == null || peerName.isEmpty()) {
            binding.peerName.setText(
                    R.string.call_unknown_user);
        } else {
            binding.peerName.setText(peerName);
        }

        binding.callStatus.setText(
                R.string.call_waiting_media);

        binding.callTimer.setText(R.string.call_initial_time);

        binding.muteButton.setEnabled(false);
        binding.speakerButton.setEnabled(false);
        binding.endCallButton.setEnabled(false);

        binding.endCallButton.setOnClickListener(v -> {

            if (!isCallActive()) {
                return;
            }

            binding.endCallButton.setEnabled(false);

            model.clearError();
            model.endCall(callId);
        });

        binding.muteButton.setOnClickListener(v ->
                toggleMicrophone());

        binding.speakerButton.setOnClickListener(v ->
                toggleSpeaker());
        binding.cameraButton.setOnClickListener(v ->
                toggleCamera());
        binding.switchCameraButton.setOnClickListener(v ->
                switchCamera());
        // Observe Firestore call status
        model.activeCall().observe(
                getViewLifecycleOwner(), session -> {

                    if (session == null
                            || !session.getCallId().equals(callId)) {

                        closeCall();
                        return;
                    }

                    CallStatus status;

                    try {
                        status = CallStatus.valueOf(
                                session.getStatus());
                    } catch (Exception error) {

                        binding.callStatus.setText(
                                R.string.call_error);

                        return;
                    }

                    if (status.isTerminal()) {
                        closeCall();
                        return;
                    }


                    if (status == CallStatus.ACCEPTED) {
                        updateEndButton();
                        if (!connectingStarted) {
                            connectingStarted = true;
                            videoCall = "VIDEO".equals(
                                    session.getType());
                            binding.videoContainer.setVisibility(
                                    videoCall ? View.VISIBLE : View.GONE);
                            binding.videoControls.setVisibility(
                                    videoCall ? View.VISIBLE : View.GONE);
                            binding.voiceCallIcon.setVisibility(
                                    videoCall ? View.GONE : View.VISIBLE);
                            checkPermissions();
                        }
                    }

                });

        model.loading().observe(
                getViewLifecycleOwner(),
                loading -> updateEndButton());

        model.error().observe(
                getViewLifecycleOwner(), error -> {

                    if (error != null && binding != null) {

                        binding.callStatus.setText(
                                R.string.call_error);
                    }
                });
    }

    // Check whether this call is still active
    private boolean isCallActive() {

        if (binding == null
                || terminal
                || model == null
                || callId == null) {
            return false;
        }

        CallSession session =
                model.activeCall().getValue();

        return session != null
                && callId.equals(session.getCallId())
                && CallStatus.ACCEPTED.name().equals(
                session.getStatus());
    }

    private void updateEndButton() {

        if (binding == null) {
            return;
        }

        binding.endCallButton.setEnabled(
                isCallActive()
                        && !Boolean.TRUE.equals(
                        model.loading().getValue()));
    }

    // Runtime permissions

    private List<String> requiredPermissions() {
        List<String> permissions = new ArrayList<>();
        permissions.add(
                Manifest.permission.RECORD_AUDIO);
        if (videoCall) {
            permissions.add(
                    Manifest.permission.CAMERA);
        }
        if (AgoraTokenClient.usesEmulatorHost()
                && Build.VERSION.SDK_INT >= 37) {
            permissions.add(
                    Manifest.permission.ACCESS_LOCAL_NETWORK);
        }
        return permissions;
    }

    private boolean hasRequiredPermissions() {

        if (!isAdded()) {
            return false;
        }

        for (String permission : requiredPermissions()) {

            if (ContextCompat.checkSelfPermission(
                    requireContext(), permission)
                    != PackageManager.PERMISSION_GRANTED) {

                return false;
            }
        }

        return true;
    }

    private void checkPermissions() {

        if (hasRequiredPermissions()) {

            requestAgoraToken();

        } else {

            List<String> missing = new ArrayList<>();

            for (String permission : requiredPermissions()) {

                if (ContextCompat.checkSelfPermission(
                        requireContext(), permission)
                        != PackageManager.PERMISSION_GRANTED) {

                    missing.add(permission);
                }
            }

            permissionLauncher.launch(
                    missing.toArray(new String[0]));
        }
    }

    // Use the same Firebase app and account as the Firestore call, including named emulator apps.
    private FirebaseUser participant() {
        if (!isCallActive() || !isAdded()) return null;
        FirebaseAuth auth = ((ChatApplication) requireActivity().getApplication()).auth();
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        CallSession call = model.activeCall().getValue();
        if (user == null || call == null) return null;
        return user.getUid().equals(call.getCallerUid()) || user.getUid().equals(call.getCalleeUid())
                ? user : null;
    }

    private void requestAgoraToken() {
        requestAgoraToken(false);
    }

    private void requestAgoraToken(boolean renewal) {
        if (!isCallActive() || tokenPending || (renewal && rtcManager == null)) return;
        FirebaseUser user = participant();
        if (user == null) {
            binding.callStatus.setText(R.string.call_token_failed);
            return;
        }
        if (!renewal) binding.callStatus.setText(R.string.call_connecting);
        final int requestGeneration = renewal ? generation : ++generation;
        tokenPending = true;
        tokenClient.requestToken(user, callId, new AgoraTokenClient.Callback() {
            @Override public void onSuccess(AgoraTokenClient.TokenResult result) {
                if (!isCallActive() || requestGeneration != generation) return;
                tokenPending = false;
                FirebaseUser current = participant();
                CallSession call = model.activeCall().getValue();
                if (current == null || !user.getUid().equals(current.getUid()) || call == null
                        || result.uid != (current.getUid().equals(call.getCallerUid()) ? 1001 : 1002)
                        || !("call_" + callId).equals(result.channelName)) {
                    binding.callStatus.setText(R.string.call_token_failed);
                    return;
                }
                if (renewal) {
                    if (!result.appId.equals(rtcAppId) || rtcManager == null
                            || !rtcManager.renewToken(result.token)) {
                        binding.callStatus.setText(R.string.call_token_failed);
                    }
                } else {
                    rtcAppId = result.appId;
                    connectAgora(result);
                }
            }

            @Override public void onError(String message) {
                if (!isCallActive() || requestGeneration != generation) return;
                tokenPending = false;
                binding.callStatus.setText(R.string.call_token_failed);
            }
        });
    }

    private void connectAgora(
            AgoraTokenClient.TokenResult result
    ) {

        if (!isCallActive()) {
            return;
        }

        try {

            rtcManager = new RtcManager();

            final int rtcGeneration = generation;

            rtcManager.initialize(
                    requireContext(),
                    result.appId,
                    createRtcEventHandler(rtcGeneration)
            );

            int joinResult;
            if (videoCall) {
                binding.callStatus.setText(
                        R.string.call_Video_connecting);
                joinResult = rtcManager.joinVideoCall(
                        result.token,
                        result.channelName,
                        result.uid
                );
                if (joinResult == 0) {
                    setupLocalCamera();
                    int speakerResult =
                            rtcManager.setSpeakerEnabled(true);
                    if (speakerResult == 0) {
                        speakerEnabled = true;
                        updateAction(binding.speakerButton, speakerEnabled ? R.drawable.ic_speaker : R.drawable.ic_quiet,
                                R.string.call_speaker_off);
                    }
                }
            } else {
                joinResult = rtcManager.joinVoiceCall(
                        result.token,
                        result.channelName,
                        result.uid
                );
            }


            Log.d(TAG, "joinChannel result: " + joinResult);

            if (joinResult != 0) {

                releaseRtc();

                binding.callStatus.setText(
                        R.string.call_rtc_failed);
                if (binding != null) {

                    binding.localVideoContainer.removeAllViews();
                    binding.remoteVideoContainer.removeAllViews();

                    binding.cameraButton.setEnabled(false);
                    binding.switchCameraButton.setEnabled(false);
                }

                localVideoView = null;
                remoteVideoView = null;
                remoteVideoUid = 0;
            }

        } catch (Exception error) {

            Log.e(TAG, "RTC initialization failed");

            releaseRtc();

            if (binding != null) {

                binding.callStatus.setText(
                        R.string.call_rtc_failed);
            }
        }
    }

    private IRtcEngineEventHandler createRtcEventHandler(
            int rtcGeneration
    ) {

        return new IRtcEngineEventHandler() {
            @Override public void onTokenPrivilegeWillExpire(String token) {
                runRtcUi(rtcGeneration, () -> requestAgoraToken(true));
            }

            @Override public void onRequestToken() {
                runRtcUi(rtcGeneration, () -> requestAgoraToken(true));
            }


            @Override
            public void onJoinChannelSuccess(
                    String channel,
                    int uid,
                    int elapsed
            ) {

                runRtcUi(rtcGeneration, () -> {

                    localJoined = true;

                    Log.d(TAG, "Joined RTC channel");

                    binding.muteButton.setEnabled(true);
                    binding.speakerButton.setEnabled(true);
                    if (videoCall) {

                        binding.cameraButton.setEnabled(true);
                        binding.switchCameraButton.setEnabled(true);
                    }
                    updateConnectionStatus();
                });
            }

            @Override
            public void onUserJoined(int uid, int elapsed) {

                runRtcUi(rtcGeneration, () -> {

                    remoteJoined = true;

                    Log.d(TAG, "Remote user joined, UID: " + uid);

                    if (videoCall) {
                        setupRemoteCamera(uid);
                    }

                    updateConnectionStatus();
                });
            }


            @Override
            public void onRemoteVideoStateChanged(
                    int uid,
                    int state,
                    int reason,
                    int elapsed
            ) {
                Log.d(TAG, "Remote video UID: " + uid
                        + ", state: " + state
                        + ", reason: " + reason);
            }

            @Override
            public void onFirstRemoteVideoDecoded(
                    int uid,
                    int width,
                    int height,
                    int elapsed
            ) {
                Log.d(TAG, "Remote video decoded: "
                        + uid + " - " + width + "x" + height);
            }

            @Override
            public void onUserOffline(
                    int uid,
                    int reason
            ) {

                runRtcUi(rtcGeneration, () -> {

                    remoteJoined = false;
                    if (videoCall) {

                        binding.remoteVideoContainer.removeAllViews();

                        remoteVideoView = null;
                        remoteVideoUid = 0;
                    }
                    stopTimer();

                    binding.callStatus.setText(
                            R.string.call_peer_offline);
                });
            }

            @Override
            public void onConnectionStateChanged(
                    int state,
                    int reason
            ) {

                runRtcUi(rtcGeneration, () -> {

                    if (state ==
                            Constants.CONNECTION_STATE_RECONNECTING) {

                        localJoined = false;
                        stopTimer();

                        binding.callStatus.setText(
                                R.string.call_reconnecting);

                    } else if (state ==
                            Constants.CONNECTION_STATE_CONNECTED) {

                        localJoined = true;
                        updateConnectionStatus();

                    } else if (state ==
                            Constants.CONNECTION_STATE_FAILED) {

                        localJoined = false;
                        stopTimer();

                        binding.muteButton.setEnabled(false);
                        binding.speakerButton.setEnabled(false);

                        binding.callStatus.setText(
                                R.string.call_rtc_failed);
                    }
                });
            }

            @Override
            public void onError(int errorCode) {

                runRtcUi(rtcGeneration, () -> {

                    Log.e(TAG, "Agora error: " + errorCode);

                    binding.callStatus.setText(
                            R.string.call_rtc_failed);
                });
            }
        };
    }

    // Update UI safely from Agora callbacks
    private void runRtcUi(
            int rtcGeneration,
            Runnable action
    ) {

        handler.post(() -> {

            if (isCallActive()
                    && rtcGeneration == generation) {

                action.run();
            }
        });
    }

    private void updateConnectionStatus() {

        if (binding == null) {
            return;
        }

        if (localJoined && remoteJoined) {

            binding.callStatus.setText(
                    R.string.call_connected);

            startTimer();

        } else if (localJoined) {

            binding.callStatus.setText(
                    R.string.call_waiting_peer);

        } else {

            binding.callStatus.setText(
                    R.string.call_connecting);
        }
    }

    private void setupLocalCamera() {

        if (binding == null || rtcManager == null
                || !videoCall) {
            return;
        }

        binding.localVideoContainer.removeAllViews();

        localVideoView = new SurfaceView(
                requireContext());

        localVideoView.setZOrderMediaOverlay(true);

        binding.localVideoContainer.addView(
                localVideoView,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );

        int result = rtcManager.setupLocalVideo(
                localVideoView);

        if (result == 0) {

            rtcManager.startPreview();

        } else {

            Log.e(TAG, "Local video error: " + result);
        }
    }

    private void setupRemoteCamera(int uid) {

        if (binding == null || rtcManager == null
                || !videoCall) {
            return;
        }

        remoteVideoUid = uid;

        binding.remoteVideoContainer.removeAllViews();

        remoteVideoView = new SurfaceView(
                requireContext());

        remoteVideoView.setZOrderMediaOverlay(false);

        binding.remoteVideoContainer.addView(
                remoteVideoView,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );

        int result = rtcManager.setupRemoteVideo(
                remoteVideoView,
                uid
        );

        if (result != 0) {

            Log.e(TAG, "Remote video error: " + result);
        }
    }

    private void toggleCamera() {

        if (rtcManager == null
                || !localJoined
                || !videoCall) {
            return;
        }

        boolean nextEnabled = !cameraEnabled;

        int result = rtcManager.setCameraEnabled(
                nextEnabled);

        if (result == 0) {

            cameraEnabled = nextEnabled;

            updateAction(binding.cameraButton, cameraEnabled ? R.drawable.ic_video_call : R.drawable.ic_camera_off,
                    cameraEnabled ? R.string.call_camera_off : R.string.call_camera_on);

            binding.localVideoContainer.setVisibility(
                    cameraEnabled
                            ? View.VISIBLE
                            : View.INVISIBLE
            );

            binding.switchCameraButton.setEnabled(
                    cameraEnabled);
        }
    }

    private void switchCamera() {

        if (rtcManager == null
                || !localJoined
                || !videoCall
                || !cameraEnabled) {
            return;
        }

        int result = rtcManager.switchCamera();

        Log.d(TAG, "Switch camera result: " + result);
    }

    // Mute or unmute microphone
    private void toggleMicrophone() {

        if (rtcManager == null || !localJoined) {
            return;
        }

        boolean nextMuted = !muted;

        int result = rtcManager.muteMicrophone(
                nextMuted);

        if (result == 0) {

            muted = nextMuted;

            updateAction(binding.muteButton, muted ? R.drawable.ic_mic_off : R.drawable.ic_mic,
                    muted ? R.string.call_unmute : R.string.call_mute);
        }
    }

    // Enable or disable speaker
    private void toggleSpeaker() {

        if (rtcManager == null || !localJoined) {
            return;
        }

        boolean nextSpeaker = !speakerEnabled;

        int result = rtcManager.setSpeakerEnabled(
                nextSpeaker);

        if (result == 0) {

            speakerEnabled = nextSpeaker;

            updateAction(binding.speakerButton, speakerEnabled ? R.drawable.ic_speaker : R.drawable.ic_quiet,
                    speakerEnabled ? R.string.call_speaker_off : R.string.call_speaker);
        }
    }

    // Call duration timer
    private final Runnable timerTask = new Runnable() {

        @Override
        public void run() {

            if (!isCallActive()
                    || !localJoined
                    || !remoteJoined) {

                return;
            }

            long seconds =
                    (SystemClock.elapsedRealtime()
                            - connectedAt) / 1000;

            long hours = seconds / 3600;
            long minutes = (seconds % 3600) / 60;
            long remainingSeconds = seconds % 60;

            String time;

            if (hours > 0) {

                time = String.format(
                        Locale.US,
                        "%02d:%02d:%02d",
                        hours,
                        minutes,
                        remainingSeconds
                );

            } else {

                time = String.format(
                        Locale.US,
                        "%02d:%02d",
                        minutes,
                        remainingSeconds
                );
            }

            binding.callTimer.setText(time);

            handler.postDelayed(this, 1000);
        }
    };

    private void startTimer() {

        if (connectedAt == 0L) {

            connectedAt =
                    SystemClock.elapsedRealtime();
        }

        handler.removeCallbacks(timerTask);
        handler.post(timerTask);
    }

    private void stopTimer() {

        handler.removeCallbacks(timerTask);
    }

    // Release Agora resources
    private void releaseRtc() {

        generation++;
        tokenPending = false;
        rtcAppId = null;

        stopTimer();

        localJoined = false;
        remoteJoined = false;

        if (rtcManager != null) {

            RtcManager manager = rtcManager;
            rtcManager = null;

            manager.destroy();
        }
    }

    private void closeCall() {

        terminal = true;

        releaseRtc();

        dismissAllowingStateLoss();
    }

    @Override
    public void onStart() {

        super.onStart();

        if (getDialog() != null) {

            Window window = getDialog().getWindow();

            if (window != null) {

                int width = (int) (
                        getResources()
                                .getDisplayMetrics()
                                .widthPixels * 0.90
                );

                window.setLayout(
                        width,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
            }
        }
    }

    @Override
    public void onDestroyView() {

        terminal = true;

        releaseRtc();

        handler.removeCallbacksAndMessages(null);

        binding = null;

        super.onDestroyView();
    }

    private void updateAction(com.google.android.material.button.MaterialButton button, int icon, int text) {
        button.setIconResource(icon);
        button.setContentDescription(getString(text));
        button.setTooltipText(getString(text));
    }
}
