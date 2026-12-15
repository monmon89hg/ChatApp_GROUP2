package vn.edu.hcmute.group2.chatapp.data.avatar;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONException;
import org.json.JSONObject;
import vn.edu.hcmute.group2.chatapp.domain.AccountInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;

/** The Firebase token belongs only on the function request. Signed storage requests stand alone. */
final class AvatarApi {
    static final String ORIGIN = "https://noqbhunqqfjoqfoztitj.supabase.co";
    static final URI FUNCTION = URI.create(ORIGIN + "/functions/v1/media-access");
    private static final int MAX_JSON = 32 * 1024;

    interface Session {
        String uid();
        String token(boolean refresh) throws AppException;
        void check() throws AppException;
    }

    interface Transport {
        byte[] request(URI endpoint, String method, String token, String type, byte[] body)
                throws AppException, IOException;
    }

    private final Transport transport;

    AvatarApi(Transport transport) { this.transport = transport; }

    AvatarRef upload(Session session, AvatarImages.Picture image) throws AppException {
        try {
            JSONObject response = authorize(session, new JSONObject().put("action", "upload_user_avatar"));
            AvatarRef ref = new AvatarRef("SUPABASE", response.getString("bucket"), response.getString("objectPath"));
            if (!ref.belongsToUser(session.uid())) throw new AppException(ErrorCode.VALIDATION);
            URI url = signedUrl(response.getString("uploadUrl"), ref, true);
            session.check();
            transport.request(url, "PUT", null, image.mimeType, image.bytes);
            session.check();
            return ref;
        } catch (IOException e) {
            throw new AppException(ErrorCode.NETWORK);
        } catch (JSONException e) {
            throw new AppException(ErrorCode.UNKNOWN);
        }
    }

    byte[] download(Session session, String userId, AvatarRef ref) throws AppException {
        if (!ref.belongsToUser(userId)) throw new AppException(ErrorCode.VALIDATION);
        String path = ref.getObjectPath();
        try {
            JSONObject response = authorize(session, new JSONObject().put("action", "download_user_avatar")
                    .put("userId", userId).put("fileId", path.substring(path.lastIndexOf('/') + 1)));
            URI url = signedUrl(response.getString("downloadUrl"), ref, false);
            session.check();
            byte[] result = transport.request(url, "GET", null, null, null);
            session.check();
            return result;
        } catch (IOException e) {
            throw new AppException(ErrorCode.NETWORK);
        } catch (JSONException e) {
            throw new AppException(ErrorCode.UNKNOWN);
        }
    }

    private JSONObject authorize(Session session, JSONObject data) throws AppException, IOException, JSONException {
        byte[] body = data.toString().getBytes(StandardCharsets.UTF_8);
        for (int attempt = 0; ; attempt++) {
            session.check();
            String token = session.token(attempt > 0);
            session.check();
            try {
                byte[] result = transport.request(FUNCTION, "POST", token, "application/json", body);
                return new JSONObject(new String(result, StandardCharsets.UTF_8));
            } catch (AppException e) {
                if (attempt != 0 || e.getError().getCode() != ErrorCode.UNAUTHENTICATED) throw e;
            }
        }
    }

    static URI signedUrl(String value, AvatarRef ref, boolean upload) throws AppException {
        String path = "/storage/v1/object/" + (upload ? "upload/" : "") + "sign/"
                + ref.getBucket() + "/" + ref.getObjectPath();
        try {
            URI uri = URI.create(value);
            if (value.startsWith(ORIGIN + "/") && path.equals(uri.getRawPath())
                    && uri.getRawFragment() == null && uri.getRawQuery() != null
                    && uri.getRawQuery().matches("(?:[^&]+&)*token=[^&]+(?:&.*)?")) return uri;
        } catch (IllegalArgumentException ignored) {
            // Never propagate a signed URL inside an exception.
        }
        throw new AppException(ErrorCode.VALIDATION);
    }

    static byte[] https(URI endpoint, String method, String token, String type, byte[] body)
            throws AppException, IOException {
        HttpsURLConnection connection = (HttpsURLConnection) endpoint.toURL().openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(20000);
            connection.setRequestMethod(method);
            if (token != null && FUNCTION.equals(endpoint)) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (body != null) {
                connection.setRequestProperty("Content-Type", type);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(body.length);
                try (OutputStream out = connection.getOutputStream()) { out.write(body); }
            }
            int status = connection.getResponseCode();
            if (status == 401) throw new AppException(ErrorCode.UNAUTHENTICATED);
            if (status == 403) throw new AppException(ErrorCode.PERMISSION_DENIED);
            if (status == 404) throw new AppException(ErrorCode.NOT_FOUND);
            if (status == 429) throw new AppException(ErrorCode.QUOTA);
            if (status >= 500) throw new AppException(ErrorCode.NETWORK);
            if (status != 200 && !(status == 201 && "PUT".equals(method))) {
                throw new AppException(ErrorCode.UNKNOWN);
            }
            if ("PUT".equals(method)) return new byte[0];
            int limit = "GET".equals(method) ? AccountInput.AVATAR_LIMIT_BYTES : MAX_JSON;
            if (connection.getContentLengthLong() > limit) throw new AppException(ErrorCode.VALIDATION);
            try (InputStream in = connection.getInputStream()) { return AvatarImages.bounded(in, limit); }
        } finally {
            connection.disconnect();
        }
    }
}
