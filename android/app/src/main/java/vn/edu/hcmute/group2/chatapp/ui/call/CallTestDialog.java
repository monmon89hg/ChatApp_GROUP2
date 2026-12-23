package vn.edu.hcmute.group2.chatapp.ui.call;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;

import io.agora.rtc2.IRtcEngineEventHandler;

import vn.edu.hcmute.group2.chatapp.BuildConfig;
import vn.edu.hcmute.group2.chatapp.R;

public final class CallTestDialog extends DialogFragment {

    private final RtcManager rtcManager = new RtcManager();

    private EditText channelInput;
    private EditText uidInput;
    private EditText tokenInput;
    private TextView callStatus;

    private Button joinButton;
    private Button muteButton;
    private Button speakerButton;
    private Button endButton;

    private boolean active = false;
    private boolean muted = false;
    private boolean speakerEnabled = false;

    private final ActivityResultLauncher<String> microphonePermission =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (granted && getView() != null) {
                            startCall();
                        } else {
                            updateStatus(getString(
                                    R.string.call_microphone_permission));
                        }
                    });

    public CallTestDialog() {
        super(R.layout.fragment_call_test);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        channelInput = view.findViewById(R.id.channelInput);
        uidInput = view.findViewById(R.id.uidInput);
        tokenInput = view.findViewById(R.id.tokenInput);
        callStatus = view.findViewById(R.id.callStatus);

        joinButton = view.findViewById(R.id.joinButton);
        muteButton = view.findViewById(R.id.muteButton);
        speakerButton = view.findViewById(R.id.speakerButton);
        endButton = view.findViewById(R.id.endButton);

        joinButton.setOnClickListener(v -> checkPermission());

        muteButton.setOnClickListener(v -> {
            if (rtcManager.muteMicrophone(!muted) == 0) {
                muted = !muted;

                muteButton.setText(muted
                        ? R.string.call_unmute
                        : R.string.call_mute);
            }
        });

        speakerButton.setOnClickListener(v -> {
            if (rtcManager.setSpeakerEnabled(!speakerEnabled) == 0) {
                speakerEnabled = !speakerEnabled;

                speakerButton.setText(
                        speakerEnabled ? "Speaker ON" : "Speaker OFF");
            }
        });

        endButton.setOnClickListener(v -> endCall());
    }

    @Override
    public void onStart() {
        super.onStart();

        if (getDialog() != null
                && getDialog().getWindow() != null) {

            getDialog().getWindow().setLayout(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void checkPermission() {

        if (active) {
            return;
        }

        if (ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {

            startCall();

        } else {
            microphonePermission.launch(
                    Manifest.permission.RECORD_AUDIO);
        }
    }

    private void startCall() {

        if (active) {
            return;
        }

        String channel =
                channelInput.getText().toString().trim();

        String token =
                tokenInput.getText().toString().trim();

        int uid;

        try {
            uid = Integer.parseInt(
                    uidInput.getText().toString().trim());

        } catch (NumberFormatException e) {
            updateStatus("Invalid RTC UID");
            return;
        }

        if (channel.isEmpty() || token.isEmpty() || uid <= 0) {
            updateStatus("Check channel, UID and token");
            return;
        }

        try {
            rtcManager.initialize(
                    requireContext(),
                    BuildConfig.AGORA_APP_ID,
                    rtcEventHandler);

            active = true;
            joinButton.setEnabled(false);
            endButton.setEnabled(true);

            updateStatus(getString(R.string.call_connecting));

            int result = rtcManager.joinVoiceCall(
                    token, channel, uid);

            if (result != 0) {
                endCall();
                updateStatus("Join error: " + result);
            } else {
                tokenInput.setText("");
            }

        } catch (Exception e) {
            endCall();
            updateStatus("Could not initialize RTC");
        }
    }

    private final IRtcEngineEventHandler rtcEventHandler =
            new IRtcEngineEventHandler() {

                @Override
                public void onJoinChannelSuccess(
                        String channel, int uid, int elapsed) {

                    runOnUi(() -> {
                        if (!active) return;

                        callStatus.setText(
                                "Joined channel - UID: " + uid);

                        muteButton.setEnabled(true);
                        speakerButton.setEnabled(true);
                    });
                }

                @Override
                public void onUserJoined(int uid, int elapsed) {
                    runOnUi(() -> {
                        if (!active) return;

                        callStatus.setText(
                                "Connected to UID: " + uid);
                    });
                }

                @Override
                public void onUserOffline(int uid, int reason) {
                    runOnUi(() -> {
                        if (!active) return;

                        callStatus.setText(
                                "User left: " + uid);
                    });
                }

                @Override
                public void onError(int err) {
                    runOnUi(() -> {
                        if (!active) return;

                        endCall();
                        updateStatus("Agora error: " + err);
                    });
                }

                @Override
                public void onTokenPrivilegeWillExpire(String token) {
                    runOnUi(() -> {
                        if (!active) return;

                        endCall();
                        updateStatus("Token expiring. Generate a new token.");
                    });
                }
            };

    private void updateStatus(String message) {
        runOnUi(() -> callStatus.setText(message));
    }

    private void runOnUi(Runnable action) {
        if (getActivity() != null) {
            requireActivity().runOnUiThread(() -> {
                if (getView() != null && callStatus != null) {
                    action.run();
                }
            });
        }
    }

    private void endCall() {
        active = false;

        rtcManager.destroy();

        muted = false;
        speakerEnabled = false;

        if (joinButton != null) {
            joinButton.setEnabled(true);
            muteButton.setEnabled(false);
            speakerButton.setEnabled(false);
            endButton.setEnabled(false);

            muteButton.setText(R.string.call_mute);
            speakerButton.setText(R.string.call_speaker);
        }

        updateStatus(getString(R.string.call_ended));
    }

    @Override
    public void onStop() {
        endCall();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        active = false;
        rtcManager.destroy();
        callStatus = null;
        super.onDestroyView();
    }
}
