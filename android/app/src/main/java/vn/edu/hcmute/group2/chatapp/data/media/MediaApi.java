package vn.edu.hcmute.group2.chatapp.data.media;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONException;
import org.json.JSONObject;
import vn.edu.hcmute.group2.chatapp.domain.ChatInput;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Function authorization and credential-free signed storage IO. Errors never contain response bodies/URLs. */
final class MediaApi {
    static final String ORIGIN = "https://noqbhunqqfjoqfoztitj.supabase.co";
    static final URI FUNCTION = URI.create(ORIGIN + "/functions/v1/media-access");
    private static final int MAX_JSON = 32 * 1024;
    private static final ScheduledExecutorService DEADLINES = Executors.newSingleThreadScheduledExecutor();
    interface Session {
        String uid();
        String token(boolean refresh) throws AppException;
        void check() throws AppException;
    }
    interface Transport {
        byte[] request(URI endpoint, String method, String bearer, String mime, byte[] json,
                       File file, Session session) throws AppException, IOException;
    }
    private final Transport transport;
    MediaApi(Transport transport) { this.transport = transport; }

    Attachment upload(Session session, String cid, String mid, MessageType type,
                      File file, Attachment expected) throws AppException {
        try {
            // Existing object after a crash or lost ACK: do not allocate/re-upload another file.
            try { return confirm(session, cid, mid, type, expected); }
            catch (AppException e) { if (e.getError().getCode() != ErrorCode.NOT_FOUND) throw e; }
            JSONObject response;
            try { response = authorize(session, payload("upload_chat_attachment", cid, mid, type, expected)); }
            catch (AppException e) {
                if (e.getError().getCode() != ErrorCode.CONFLICT) throw e;
                try { return confirm(session, cid, mid, type, expected); }
                catch (Exception ignored) { throw e; }
            }
            if (!MediaInput.BUCKET.equals(response.getString("bucket"))
                    || !expected.getObjectPath().equals(response.getString("objectPath"))) throw invalid();
            URI url = signedUrl(response.getString("uploadUrl"), cid, mid, session.uid(), true);
            if (!queryToken(url).equals(response.getString("token"))) throw invalid();
            session.check();
            if (file.length() != expected.getSizeBytes()) throw invalid();
            try {
                transport.request(url, "PUT", null, expected.getMimeType(), null, file, session);
            } catch (AppException e) {
                if (e.getError().getCode() != ErrorCode.CONFLICT && e.getError().getCode() != ErrorCode.NETWORK) throw e;
                try { return confirm(session, cid, mid, type, expected); }
                catch (Exception ignored) { throw e; } // keep the original upload failure
            } catch (IOException e) {
                try { return confirm(session, cid, mid, type, expected); }
                catch (Exception ignored) { throw new AppException(ErrorCode.NETWORK); }
            }
            session.check();
            return confirm(session, cid, mid, type, expected);
        } catch (IOException e) { throw new AppException(ErrorCode.NETWORK); }
        catch (JSONException e) { throw new AppException(ErrorCode.UNKNOWN); }
    }

    String download(Session session, String cid, String mid) throws AppException {
        if (!MediaInput.validSegment(cid) || !ChatInput.isValidUuidV4(mid)) throw invalid();
        try {
            JSONObject response = authorize(session, new JSONObject().put("action", "download_chat_attachment")
                    .put("conversationId", cid).put("messageId", mid));
            long expires = response.getLong("expiresIn");
            if (expires <= 0 || expires > 300) throw invalid();
            URI url = downloadUrl(response.getString("downloadUrl"), cid, mid);
            session.check();
            return url.toASCIIString();
        } catch (IOException e) { throw new AppException(ErrorCode.NETWORK); }
        catch (JSONException e) { throw new AppException(ErrorCode.UNKNOWN); }
    }

    private Attachment confirm(Session session, String cid, String mid, MessageType type,
                               Attachment expected) throws AppException, IOException, JSONException {
        JSONObject obj = authorize(session, payload("confirm_chat_attachment", cid, mid, type, expected))
                .getJSONObject("attachment");
        Attachment confirmed = new Attachment(obj.getString("provider"), obj.getString("bucket"),
                obj.getString("objectPath"), obj.getString("fileName"), obj.getString("mimeType"),
                obj.getLong("sizeBytes"), optionalLong(obj, "durationMs"), optionalLong(obj, "width"), optionalLong(obj, "height"));
        if (!MediaInput.validAttachment(cid, mid, session.uid(), type, confirmed)
                || !MediaInput.attachmentsEqual(expected, confirmed)) throw invalid();
        session.check();
        return confirmed;
    }

    private static Long optionalLong(JSONObject obj, String key) throws JSONException {
        return !obj.has(key) || obj.isNull(key) ? null : obj.getLong(key);
    }

    private static JSONObject payload(String action, String cid, String mid, MessageType type, Attachment a)
            throws JSONException {
        return new JSONObject().put("action", action).put("conversationId", cid).put("messageId", mid)
                .put("fileId", mid).put("messageType", type.name()).put("fileName", a.getFileName())
                .put("mimeType", a.getMimeType()).put("sizeBytes", a.getSizeBytes())
                .put("durationMs", a.getDurationMs() == null ? JSONObject.NULL : a.getDurationMs())
                .put("width", a.getWidth() == null ? JSONObject.NULL : a.getWidth())
                .put("height", a.getHeight() == null ? JSONObject.NULL : a.getHeight());
    }

    private JSONObject authorize(Session session, JSONObject payload) throws AppException, IOException, JSONException {
        byte[] body = payload.toString().getBytes(StandardCharsets.UTF_8);
        for (int attempt = 0; attempt < 2; attempt++) {
            session.check();
            String bearer = session.token(attempt == 1);
            session.check();
            try {
                byte[] result = transport.request(FUNCTION, "POST", bearer, "application/json", body, null, session);
                session.check();
                return new JSONObject(new String(result, StandardCharsets.UTF_8));
            } catch (AppException e) {
                if (attempt != 0 || e.getError().getCode() != ErrorCode.UNAUTHENTICATED) throw e;
            }
        }
        throw new AppException(ErrorCode.UNAUTHENTICATED);
    }

    static URI signedUrl(String value, String cid, String mid, String uid, boolean upload) throws AppException {
        if (!MediaInput.validIds(cid, mid, uid)) throw invalid();
        URI uri = secureUri(value);
        String path = "/storage/v1/object/" + (upload ? "upload/" : "") + "sign/"
                + MediaInput.BUCKET + "/" + MediaInput.objectPath(cid, mid, uid);
        if (!path.equals(uri.getRawPath())) throw invalid();
        queryToken(uri);
        return uri;
    }

    static URI downloadUrl(String value, String cid, String mid) throws AppException {
        if (!MediaInput.validSegment(cid) || !ChatInput.isValidUuidV4(mid)) throw invalid();
        URI uri = secureUri(value);
        String prefix = "/storage/v1/object/sign/" + MediaInput.BUCKET + "/" + cid + "/" + mid + "/";
        String path = uri.getRawPath();
        if (!path.startsWith(prefix)) throw invalid();
        String[] rest = path.substring(prefix.length()).split("/", -1);
        if (rest.length != 2 || !MediaInput.validSegment(rest[0]) || !mid.equals(rest[1])) throw invalid();
        return signedUrl(value, cid, mid, rest[0], false);
    }

    private static URI secureUri(String value) throws AppException {
        try {
            if (value == null || value.length() > 16 * 1024) throw invalid();
            URI uri = URI.create(value);
            if (!value.startsWith(ORIGIN + "/") || !"https".equals(uri.getScheme())
                    || !"noqbhunqqfjoqfoztitj.supabase.co".equals(uri.getRawAuthority())
                    || uri.getRawFragment() != null || uri.getRawPath() == null) throw invalid();
            return uri;
        } catch (IllegalArgumentException e) { throw invalid(); }
    }

    private static String queryToken(URI uri) throws AppException {
        String query = uri.getRawQuery(), token = null;
        if (query == null || query.isEmpty()) throw invalid();
        for (String item : query.split("&", -1)) {
            if (item.startsWith("token=")) {
                if (token != null || item.length() == 6) throw invalid();
                token = item.substring(6);
            }
        }
        if (token == null) throw invalid();
        return token;
    }

    static byte[] https(URI endpoint, String method, String bearer, String mime, byte[] json,
                        File file, Session session) throws IOException, AppException {
        HttpsURLConnection connection = (HttpsURLConnection) endpoint.toURL().openConnection();
        // HttpURLConnection has no write-timeout setter. Disconnect bounds a stalled streaming PUT too.
        ScheduledFuture<?> deadline = DEADLINES.schedule(connection::disconnect, 60, TimeUnit.SECONDS);
        try {
            session.check();
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(20_000);
            connection.setRequestMethod(method);
            if (bearer != null && FUNCTION.equals(endpoint)) connection.setRequestProperty("Authorization", "Bearer " + bearer);
            if (file != null || json != null) {
                long size = file == null ? json.length : file.length();
                if (size <= 0 || size > (file == null ? MAX_JSON : MediaInput.VIDEO_LIMIT_BYTES)) throw invalid();
                connection.setRequestProperty("Content-Type", mime);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(size);
                try (OutputStream out = connection.getOutputStream()) {
                    if (file == null) out.write(json);
                    else try (InputStream in = new FileInputStream(file)) {
                        byte[] buffer = new byte[8192];
                        long total = 0;
                        int n;
                        while ((n = in.read(buffer)) != -1) {
                            session.check();
                            total += n;
                            if (total > size) throw invalid();
                            out.write(buffer, 0, n);
                        }
                        if (total != size) throw invalid();
                    }
                }
            }
            int status = connection.getResponseCode();
            if (status == 401) throw new AppException(ErrorCode.UNAUTHENTICATED);
            if (status == 403) throw new AppException(ErrorCode.PERMISSION_DENIED);
            if (status == 404) throw new AppException(ErrorCode.NOT_FOUND);
            if (status == 409) throw new AppException(ErrorCode.CONFLICT);
            if (status == 400 || status == 413 || status == 415 || status == 422) throw invalid();
            if (status == 429) throw new AppException(ErrorCode.QUOTA);
            if (status >= 500) throw new AppException(ErrorCode.NETWORK);
            if (status != 200 && !("PUT".equals(method) && (status == 201 || status == 204)))
                throw new AppException(ErrorCode.UNKNOWN);
            session.check();
            if ("PUT".equals(method)) return new byte[0];
            if (connection.getContentLengthLong() > MAX_JSON) throw invalid();
            try (InputStream in = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                MediaFiles.copyBounded(in, out, MAX_JSON);
                session.check();
                return out.toByteArray();
            }
        } finally { deadline.cancel(false); connection.disconnect(); }
    }
    private static AppException invalid() { return new AppException(ErrorCode.VALIDATION); }
}
