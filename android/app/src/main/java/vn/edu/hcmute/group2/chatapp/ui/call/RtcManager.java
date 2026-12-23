package vn.edu.hcmute.group2.chatapp.ui.call;

import android.content.Context;
import android.view.SurfaceView;
import io.agora.rtc2.ChannelMediaOptions;
import io.agora.rtc2.Constants;
import io.agora.rtc2.IRtcEngineEventHandler;
import io.agora.rtc2.RtcEngine;
import io.agora.rtc2.RtcEngineConfig;
import io.agora.rtc2.video.VideoCanvas;

public final class RtcManager {
    private RtcEngine rtcEngine;

    public boolean renewToken(String token) {
        return rtcEngine != null && rtcEngine.renewToken(token) == 0;
    }

    public void initialize(Context context, String appId,
                           IRtcEngineEventHandler eventHandler) throws Exception {
        if (rtcEngine != null) return;
        if (appId == null || appId.trim().isEmpty()) {
            throw new IllegalArgumentException("Agora App ID is missing");
        }
        RtcEngineConfig config = new RtcEngineConfig();
        config.mContext = context.getApplicationContext();
        config.mAppId = appId;
        config.mEventHandler = eventHandler;
        rtcEngine = RtcEngine.create(config);
        rtcEngine.enableAudio();
    }

    public int joinVoiceCall(String token, String channelName, int uid) {
        return joinCall(token, channelName, uid, false);
    }

    public int joinVideoCall(String token, String channelName, int uid) {
        return joinCall(token, channelName, uid, true);
    }

    private int joinCall(String token, String channelName, int uid, boolean camera) {
        if (rtcEngine == null) return -1;
        int result = rtcEngine.enableVideo();
        if (result != 0) return result;
        // Allow incoming video even in a voice call, without opening the local camera.
        result = rtcEngine.enableLocalVideo(camera);
        if (result != 0) return result;
        ChannelMediaOptions options = new ChannelMediaOptions();
        options.channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION;
        options.clientRoleType = Constants.CLIENT_ROLE_BROADCASTER;
        options.publishMicrophoneTrack = true;
        options.publishCameraTrack = camera;
        options.autoSubscribeAudio = true;
        options.autoSubscribeVideo = true;
        if (camera) rtcEngine.setDefaultAudioRoutetoSpeakerphone(true);
        return rtcEngine.joinChannel(token, channelName, uid, options);
    }

    public int setupLocalVideo(SurfaceView surfaceView) {
        if (rtcEngine == null) return -1;
        return rtcEngine.setupLocalVideo(new VideoCanvas(
                surfaceView, VideoCanvas.RENDER_MODE_HIDDEN, 0));
    }

    public int setupRemoteVideo(SurfaceView surfaceView, int remoteUid) {
        if (rtcEngine == null) return -1;
        return rtcEngine.setupRemoteVideo(new VideoCanvas(
                surfaceView, VideoCanvas.RENDER_MODE_HIDDEN, remoteUid));
    }

    public int setCameraEnabled(boolean enabled) {
        if (rtcEngine == null) return -1;
        ChannelMediaOptions options = new ChannelMediaOptions();
        options.publishCameraTrack = enabled;
        if (enabled) {
            int result = rtcEngine.enableLocalVideo(true);
            if (result != 0) return result;
            result = rtcEngine.updateChannelMediaOptions(options);
            if (result != 0) {
                rtcEngine.stopPreview();
                rtcEngine.enableLocalVideo(false);
            }
            return result;
        }
        // Disable capture even if a channel update fails.
        int publishResult = rtcEngine.updateChannelMediaOptions(options);
        int captureResult = rtcEngine.enableLocalVideo(false);
        rtcEngine.stopPreview();
        if (publishResult != 0) android.util.Log.w("RtcManager", "Camera track update: " + publishResult);
        return captureResult;
    }

    public int switchCamera() {
        return rtcEngine == null ? -1 : rtcEngine.switchCamera();
    }
    public int startPreview() {
        return rtcEngine == null ? -1 : rtcEngine.startPreview();
    }
    public int stopPreview() {
        return rtcEngine == null ? -1 : rtcEngine.stopPreview();
    }
    public int muteMicrophone(boolean muted) {
        return rtcEngine == null ? -1 : rtcEngine.muteLocalAudioStream(muted);
    }
    public int setSpeakerEnabled(boolean enabled) {
        return rtcEngine == null ? -1 : rtcEngine.setEnableSpeakerphone(enabled);
    }
    public int leaveCall() {
        return rtcEngine == null ? -1 : rtcEngine.leaveChannel();
    }
    public void destroy() {
        if (rtcEngine != null) {
            rtcEngine.stopPreview();
            rtcEngine.leaveChannel();
            RtcEngine.destroy();
            rtcEngine = null;
        }
    }
}
