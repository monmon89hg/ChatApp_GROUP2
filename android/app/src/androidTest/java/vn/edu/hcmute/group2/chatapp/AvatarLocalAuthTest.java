package vn.edu.hcmute.group2.chatapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assume.assumeFalse;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import android.util.Base64;
import java.util.concurrent.TimeUnit;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Opt-in integration smoke test using a dev Firebase session and local or dev Storage. */
@RunWith(AndroidJUnit4.class)
public final class AvatarLocalAuthTest {
    private boolean remote;
    @Test public void authenticatedUserCanRequestLocalAvatarUpload() throws Exception {
        remote = "true".equals(InstrumentationRegistry.getArguments().getString("avatarRemoteCloudTest"));
        assumeTrue("Cloud integration test requires explicit opt-in",
                remote || "true".equals(InstrumentationRegistry.getArguments().getString("avatarLocalCloudTest")));
        assumeFalse("Requires the cloud debug build", BuildConfig.USE_LOCAL_EMULATORS);
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ChatApplication application = (ChatApplication) context.getApplicationContext();
        FirebaseAuth auth = application.auth();
        assertNotNull("Firebase Auth is unavailable", auth);
        FirebaseUser user = auth.getCurrentUser();
        assertNotNull("Sign in with a fictional Firebase test number first", user);
        assertEquals("Wrong Firebase project", "chatapp-group-2-dev",
                auth.getApp().getOptions().getProjectId());
        assertNotNull("The test account must have a phone number", user.getPhoneNumber());
        assertTrueTestPhone(user.getPhoneNumber());
        String token = Tasks.await(user.getIdToken(true), 30, TimeUnit.SECONDS).getToken();
        assertNotNull("Firebase did not return an ID token", token);
        byte[] body = "{\"action\":\"upload_user_avatar\"}".getBytes(StandardCharsets.UTF_8);
        int signature = token.lastIndexOf('.') + 1;
        String forged = token.substring(0, signature)
                + (token.charAt(signature) == 'A' ? 'B' : 'A') + token.substring(signature + 1);
        String invalid = request("POST", "/functions/v1/media-access",
                "Authorization: Bearer " + forged + "\r\nContent-Type: application/json\r\n", body);
        assertEquals("A token with a modified signature must be rejected", true,
                invalid.startsWith("HTTP/1.1 401 "));
        String response = request("POST", "/functions/v1/media-access",
                "Authorization: Bearer " + token + "\r\nContent-Type: application/json\r\n", body);
        assertEquals("Local function rejected authenticated test user", true,
                response.startsWith("HTTP/1.1 200 "));
        int start = response.indexOf('{');
        int end = response.lastIndexOf('}');
        JSONObject json = new JSONObject(response.substring(start, end + 1));
        URI upload = URI.create(json.getString("uploadUrl"));
        byte[] png = Base64.decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/aXcAAAAASUVORK5CYII=", Base64.DEFAULT);
        String target = upload.getRawPath() + (upload.getRawQuery() == null ? "" : "?" + upload.getRawQuery());
        String uploaded = request("PUT", target, "Content-Type: image/png\r\n", png);
        assertEquals("Local signed upload failed", true,
                uploaded.startsWith("HTTP/1.1 200 ") || uploaded.startsWith("HTTP/1.1 201 "));
        String objectPath = json.getString("objectPath");
        String fileId = objectPath.substring(objectPath.lastIndexOf('/') + 1);
        JSONObject downloadRequest = new JSONObject().put("action", "download_user_avatar")
                .put("userId", user.getUid()).put("fileId", fileId);
        String denied = request("POST", "/functions/v1/media-access",
                "Authorization: Bearer " + token + "\r\nContent-Type: application/json\r\n",
                downloadRequest.toString().getBytes(StandardCharsets.UTF_8));
        assertEquals("An avatar absent from the profile must not be signed", true,
                denied.startsWith("HTTP/1.1 404 "));

        DocumentReference profile = FirebaseFirestore.getInstance(auth.getApp())
                .collection("users").document(user.getUid());
        Object originalAvatar = Tasks.await(profile.get(), 30, TimeUnit.SECONDS).get("avatar");
        Map<String, Object> temporaryAvatar = new HashMap<>();
        temporaryAvatar.put("provider", "SUPABASE");
        temporaryAvatar.put("bucket", "avatars-private");
        temporaryAvatar.put("objectPath", objectPath);
        boolean changed = false;
        try {
            Tasks.await(profile.update("avatar", temporaryAvatar, "updatedAt", FieldValue.serverTimestamp()),
                    30, TimeUnit.SECONDS);
            changed = true;
            String signed = request("POST", "/functions/v1/media-access",
                    "Authorization: Bearer " + token + "\r\nContent-Type: application/json\r\n",
                    downloadRequest.toString().getBytes(StandardCharsets.UTF_8));
            assertEquals("An avatar referenced by the profile should be signed", true,
                    signed.startsWith("HTTP/1.1 200 "));
            JSONObject signedJson = new JSONObject(signed.substring(signed.indexOf('{'), signed.lastIndexOf('}') + 1));
            URI download = URI.create(signedJson.getString("downloadUrl"));
            String downloadTarget = download.getRawPath()
                    + (download.getRawQuery() == null ? "" : "?" + download.getRawQuery());
            String downloaded = request("GET", downloadTarget, "", new byte[0]);
            assertEquals("Signed avatar download failed", true, downloaded.startsWith("HTTP/1.1 200 "));
        } finally {
            if (changed) {
                Tasks.await(FirebaseFirestore.getInstance(auth.getApp()).runTransaction(tx -> {
                    Object current = tx.get(profile).get("avatar");
                    if (!temporaryAvatar.equals(current)) {
                        throw new com.google.firebase.firestore.FirebaseFirestoreException(
                                "Avatar changed during test; manual review required",
                                com.google.firebase.firestore.FirebaseFirestoreException.Code.ABORTED);
                    }
                    tx.update(profile, "avatar", originalAvatar, "updatedAt", FieldValue.serverTimestamp());
                    return null;
                }), 30, TimeUnit.SECONDS);
            }
        }
    }

    private void assertTrueTestPhone(String phone) {
        boolean allowed = false;
        for (String candidate : BuildConfig.CLOUD_TEST_PHONES.split(",")) {
            if (phone.equals(candidate)) allowed = true;
        }
        assertEquals("Account must be in the debug test phone list", true, allowed);
    }

    private String request(String method, String target, String extraHeaders, byte[] body) throws Exception {
        if (remote) {
            HttpsURLConnection connection = (HttpsURLConnection) new URL(
                    "https://noqbhunqqfjoqfoztitj.supabase.co" + target).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(30000);
            for (String header : extraHeaders.split("\r\n")) {
                int separator = header.indexOf(": ");
                if (separator > 0) connection.setRequestProperty(
                        header.substring(0, separator), header.substring(separator + 2));
            }
            if (body.length > 0) {
                connection.setDoOutput(true);
                try (OutputStream output = connection.getOutputStream()) { output.write(body); }
            }
            int status = connection.getResponseCode();
            InputStream input = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            if (input != null) {
                try (InputStream closeable = input) {
                    byte[] buffer = new byte[4096];
                    for (int n; (n = closeable.read(buffer)) != -1; ) bytes.write(buffer, 0, n);
                }
            }
            connection.disconnect();
            return "HTTP/1.1 " + status + " \r\n\r\n" + bytes.toString("UTF-8");
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("10.0.2.2", 54321), 10000);
            socket.setSoTimeout(30000);
            OutputStream out = socket.getOutputStream();
            String headers = method + " " + target + " HTTP/1.1\r\n"
                    + "Host: 10.0.2.2:54321\r\n"
                    + extraHeaders
                    + "Content-Length: " + body.length + "\r\n"
                    + "Connection: close\r\n\r\n";
            out.write(headers.getBytes(StandardCharsets.UTF_8));
            out.write(body);
            out.flush();
            InputStream in = socket.getInputStream();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int n; (n = in.read(buffer)) != -1; ) bytes.write(buffer, 0, n);
            // Never print response: it may contain a signed upload token.
            return bytes.toString("UTF-8");
        }
    }
}
