
package vn.edu.hcmute.group2.chatapp.ui.call;

import android.content.Context;
import io.agora.rtc2.ChannelMediaOptions;
import io.agora.rtc2.Constants;
import io.agora.rtc2.IRtcEngineEventHandler;
import io.agora.rtc2.RtcEngine;
import io.agora.rtc2.RtcEngineConfig;
import android.view.SurfaceView;
import io.agora.rtc2.video.VideoCanvas;

public final class RtcManager {

    private RtcEngine rtcEngine;

    public boolean renewToken(String token) {
        return rtcEngine != null && rtcEngine.renewToken(token) == 0;
    }

    // Initialize Agora RTC
    public void initialize(
            Context context,
            String appId,
            IRtcEngineEventHandler eventHandler
    ) throws Exception {

        if (rtcEngine != null) {
            return;
        }

        if (appId == null || appId.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Agora App ID is missing"
            );
        }

        RtcEngineConfig config = new RtcEngineConfig();

        config.mContext = context.getApplicationContext();
        config.mAppId = appId;
        config.mEventHandler = eventHandler;

        rtcEngine = RtcEngine.create(config);
        rtcEngine.enableAudio();
    }

    // Join voice call
    public int joinVoiceCall(
            String token,
            String channelName,
            int uid
    ) {
        if (rtcEngine == null) {
            return -1;
        }

        rtcEngine.disableVideo();

        ChannelMediaOptions options =
                new ChannelMediaOptions();

        options.channelProfile =
                Constants.CHANNEL_PROFILE_COMMUNICATION;

        options.clientRoleType =
                Constants.CLIENT_ROLE_BROADCASTER;

        options.publishMicrophoneTrack = true;
        options.publishCameraTrack = false;
        options.autoSubscribeAudio = true;
        options.autoSubscribeVideo = false;

        return rtcEngine.joinChannel(
                token,
                channelName,
                uid,
                options
        );
    }
    public int joinVideoCall(
            String token,
            String channelName,
            int uid
    ) {
        if (rtcEngine == null) {
            return -1;
        }
        rtcEngine.enableAudio();
        rtcEngine.enableVideo();
        ChannelMediaOptions options =
                new ChannelMediaOptions();
        options.channelProfile =
                Constants.CHANNEL_PROFILE_COMMUNICATION;
        options.clientRoleType =
                Constants.CLIENT_ROLE_BROADCASTER;
        options.publishMicrophoneTrack = true;
        options.publishCameraTrack = true;
        options.autoSubscribeAudio = true;
        options.autoSubscribeVideo = true;
        rtcEngine.setDefaultAudioRoutetoSpeakerphone(true);
        return rtcEngine.joinChannel(
                token,
                channelName,
                uid,
                options
        );
    }
    public int setupLocalVideo(SurfaceView surfaceView) {
        if (rtcEngine == null) {
            return -1;
        }
        return rtcEngine.setupLocalVideo(
                new VideoCanvas(
                        surfaceView,
                        VideoCanvas.RENDER_MODE_HIDDEN,
                        0
                )
        );
    }
    public int setCameraEnabled(boolean enabled) {
        if (rtcEngine == null) {
            return -1;
        }
        return rtcEngine.enableLocalVideo(enabled);
    }
    public int switchCamera() {
        if (rtcEngine == null) {
            return -1;
        }
        return rtcEngine.switchCamera();
    }
    public int startPreview() {

        if (rtcEngine == null) {
            return -1;
        }
        return rtcEngine.startPreview();
    }
    public int stopPreview() {

        if (rtcEngine == null) {
            return -1;
        }
        return rtcEngine.stopPreview();
    }
    public int setupRemoteVideo(
            SurfaceView surfaceView,
            int remoteUid
    ) {
        if (rtcEngine == null) {
            return -1;
        }
        return rtcEngine.setupRemoteVideo(
                new VideoCanvas(
                        surfaceView,
                        VideoCanvas.RENDER_MODE_HIDDEN,
                        remoteUid
                )
        );
    }

    // Mute or unmute microphone
    public int muteMicrophone(boolean muted) {
        if (rtcEngine == null) {
            return -1;
        }

        return rtcEngine.muteLocalAudioStream(muted);
    }

    // Enable or disable speaker
    public int setSpeakerEnabled(boolean enabled) {
        if (rtcEngine == null) {
            return -1;
        }

        return rtcEngine.setEnableSpeakerphone(enabled);
    }

    // Leave voice call
    public int leaveCall() {
        if (rtcEngine == null) {
            return -1;
        }

        return rtcEngine.leaveChannel();
    }

    // Release Agora resources
    public void destroy() {
        if (rtcEngine != null) {
            rtcEngine.stopPreview();
            rtcEngine.leaveChannel();
            RtcEngine.destroy();
            rtcEngine = null;
        }
    }
}
