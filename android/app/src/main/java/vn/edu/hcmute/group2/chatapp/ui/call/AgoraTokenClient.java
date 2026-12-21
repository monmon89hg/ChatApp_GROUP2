package vn.edu.hcmute.group2.chatapp.ui.call;

import android.os.Handler;
import android.os.Looper;

import com.google.firebase.auth.FirebaseUser;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import vn.edu.hcmute.group2.chatapp.BuildConfig;

public final class AgoraTokenClient {

    static boolean usesEmulatorHost() {
        return BuildConfig.DEBUG && "http://10.0.2.2:3000/rtc/token".equals(BuildConfig.RTC_TOKEN_URL);
    }

    public static boolean isConfigured() {
        return usesEmulatorHost() || BuildConfig.RTC_TOKEN_URL.startsWith("https://");
    }

    private static final Handler MAIN =
            new Handler(Looper.getMainLooper());

    public interface Callback {
        void onSuccess(TokenResult result);
        void onError(String message);
    }

    public static final class TokenResult {

        public final String appId;
        public final String channelName;
        public final String token;
        public final int uid;
        public final int expiresIn;

        public TokenResult(
                String appId,
                String channelName,
                String token,
                int uid,
                int expiresIn
        ) {
            this.appId = appId;
            this.channelName = channelName;
            this.token = token;
            this.uid = uid;
            this.expiresIn = expiresIn;
        }
    }

    public void requestToken(
            FirebaseUser user,
            String callId,
            Callback callback
    ) {

        if (!isConfigured()) {
            reportError(callback,
                    "RTC token service is not configured");
            return;
        }

        if (user == null) {
            reportError(callback,
                    "User is not signed in");
            return;
        }

        if (callId == null || callId.trim().isEmpty()) {
            reportError(callback, "Invalid call ID");
            return;
        }

        user.getIdToken(false)
                .addOnSuccessListener(result -> {

                    String firebaseToken = result.getToken();

                    if (firebaseToken == null) {
                        reportError(callback,
                                "Firebase ID Token is missing");
                        return;
                    }

                    new Thread(() ->
                            executeRequest(
                                    firebaseToken,
                                    callId,
                                    callback
                            )
                    ).start();
                })
                .addOnFailureListener(error ->
                        reportError(callback,
                                "Could not authenticate user"));
    }

    private void executeRequest(
            String firebaseToken,
            String callId,
            Callback callback
    ) {

        HttpURLConnection connection = null;

        try {

            URL url = new URL(BuildConfig.RTC_TOKEN_URL);

            connection =
                    (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("POST");
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            connection.setDoOutput(true);

            connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
            );

            connection.setRequestProperty(
                    "Authorization",
                    "Bearer " + firebaseToken
            );

            JSONObject body = new JSONObject();
            body.put("callId", callId);

            try (OutputStream output =
                         connection.getOutputStream()) {

                output.write(
                        body.toString().getBytes(
                                StandardCharsets.UTF_8
                        )
                );
            }

            int statusCode = connection.getResponseCode();

            if (statusCode != 200) {

                reportError(
                        callback,
                        "Token Server error: " + statusCode
                );

                return;
            }

            StringBuilder response = new StringBuilder();

            try (BufferedReader reader =
                         new BufferedReader(
                                 new InputStreamReader(
                                         connection.getInputStream(),
                                         StandardCharsets.UTF_8
                                 )
                         )) {

                String line;

                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }

            JSONObject json =
                    new JSONObject(response.toString());

            if (!json.optBoolean("success", false)) {
                reportError(callback,
                        "Token request failed");
                return;
            }

            TokenResult result = new TokenResult(
                    json.getString("appId"),
                    json.getString("channelName"),
                    json.getString("token"),
                    json.getInt("uid"),
                    json.getInt("expiresIn")
            );

            if (!("call_" + callId).equals(result.channelName) || result.appId.trim().isEmpty()
                    || result.token.trim().isEmpty() || result.expiresIn <= 0
                    || (result.uid != 1001 && result.uid != 1002)) {
                reportError(callback, "Invalid RTC session");
                return;
            }
            MAIN.post(() -> callback.onSuccess(result));

        } catch (Exception error) {

            reportError(
                    callback,
                    "Could not connect to Token Server"
            );

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void reportError(
            Callback callback,
            String message
    ) {
        MAIN.post(() -> callback.onError(message));
    }
}
