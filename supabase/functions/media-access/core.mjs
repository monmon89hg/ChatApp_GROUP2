const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const UID = /^[^/\s]{1,128}$/;

export function avatarPath(uid, fileId) {
  if (typeof uid !== "string" || !UID.test(uid) || uid === "." || uid === ".." ||
      typeof fileId !== "string" || !UUID.test(fileId)) return null;
  return `users/${uid}/${fileId}`;
}

export const CHAT_BUCKET = "chat-media";
export const DOWNLOAD_TTL = 300;
const SEGMENT = /^[A-Za-z0-9_-]{1,128}$/;
const CONVERSATION = /^(?:dm_[0-9a-f]{64}|group_[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12})$/;
const ATTACHMENT_KEYS = ["provider", "bucket", "objectPath", "fileName", "mimeType", "sizeBytes", "durationMs", "width", "height"];
const UPLOAD_KEYS = ["action", "conversationId", "messageId", "fileId", "messageType", "fileName", "mimeType", "sizeBytes", "durationMs", "width", "height"];
const LIMITS = {
  IMAGE: { size: 5 * 1024 * 1024, mimes: ["image/jpeg", "image/png", "image/webp"] },
  VIDEO: { size: 20 * 1024 * 1024, mimes: ["video/mp4"] },
  AUDIO: { size: 5 * 1024 * 1024, mimes: ["audio/mp4"] },
  FILE: { size: 10 * 1024 * 1024, mimes: ["application/pdf", "text/plain", "application/zip"] },
};
const positive = n => Number.isSafeInteger(n) && n > 0;
const exactKeys = (value, keys) => value && typeof value === "object" && !Array.isArray(value)
  && Object.keys(value).length === keys.length && keys.every(k => Object.hasOwn(value, k));

export function chatPath(conversationId, messageId, uid) {
  if (typeof conversationId !== "string" || !CONVERSATION.test(conversationId) ||
      typeof messageId !== "string" || !UUID.test(messageId) ||
      typeof uid !== "string" || !SEGMENT.test(uid)) return null;
  return `${conversationId}/${messageId}/${uid}/${messageId}`;
}

// Dimensions/duration describe client-inspected media, NOT a server byte/codec scan.
export function validAttachment(a, type, conversationId, messageId, senderId) {
  const path = chatPath(conversationId, messageId, senderId);
  const limit = Object.hasOwn(LIMITS, type || "") ? LIMITS[type] : null;
  if (!path || !limit || !exactKeys(a, ATTACHMENT_KEYS) ||
      a.provider !== "SUPABASE" || a.bucket !== CHAT_BUCKET || a.objectPath !== path ||
      typeof a.fileName !== "string" || a.fileName.length > 120 ||
      !/^[A-Za-z0-9][A-Za-z0-9._-]*$/.test(a.fileName) || a.fileName.includes("..") ||
      !limit.mimes.includes(a.mimeType) || !positive(a.sizeBytes) || a.sizeBytes > limit.size) return false;
  if (type === "IMAGE") return a.durationMs === null && positive(a.width) && positive(a.height)
    && a.width <= 32000000 / a.height;
  if (type === "VIDEO") return positive(a.durationMs) && positive(a.width) && positive(a.height);
  if (type === "AUDIO") return positive(a.durationMs) && a.durationMs <= 60000 && a.width === null && a.height === null;
  return a.durationMs === null && a.width === null && a.height === null;
}

// Strict REST document decoding for media adapters. Avatar keeps its original REST profile shape.
export function firestoreData(document) {
  if (!document) return null;
  const decode = v => {
    if (Object.hasOwn(v, "stringValue")) return v.stringValue;
    if (Object.hasOwn(v, "integerValue")) {
      const n = Number(v.integerValue);
      if (!Number.isSafeInteger(n)) throw new Error("Unsafe Firestore integer");
      return n;
    }
    if (Object.hasOwn(v, "doubleValue")) return v.doubleValue;
    if (Object.hasOwn(v, "booleanValue")) return v.booleanValue;
    if (Object.hasOwn(v, "nullValue")) return null;
    if (v.arrayValue) return (v.arrayValue.values || []).map(decode);
    if (v.mapValue) return map(v.mapValue.fields || {});
    if (Object.hasOwn(v, "timestampValue")) return v.timestampValue;
    throw new Error("Unsupported Firestore value");
  };
  const map = fields => Object.fromEntries(Object.entries(fields).map(([key, value]) => [key, decode(value)]));
  return map(document.fields || {});
}

function mediaError(status, code) { return Object.assign(new Error(code), { status, publicCode: code }); }

// Adapters throw on infrastructure failure; no access is granted on failure.
// Media reads return decoded Firestore maps (or null for denied/missing documents).
// readObject returns {sizeBytes, mimeType} from Storage's actual object info, never userMetadata.
export function createHandler({ verifyToken, readProfile, signUpload, signDownload, createId,
  readConversation, readMessage, readObject, signChatUpload, signChatDownload }) {
  return async function handler(request) {
    const json = (body, status) => Response.json(body, { status, headers: { "Cache-Control": "no-store" } });
    if (request.method !== "POST") return json({ error: "method_not_allowed" }, 405);
    const header = request.headers.get("authorization") || "";
    const match = /^Bearer ([^\s]+)$/.exec(header);
    if (!match) return json({ error: "unauthenticated" }, 401);
    let uid;
    try { uid = await verifyToken(match[1]); } catch { return json({ error: "unauthenticated" }, 401); }
    if (!UID.test(uid || "")) return json({ error: "unauthenticated" }, 401);
    let data;
    try { data = await request.json(); } catch { return json({ error: "invalid_request" }, 400); }
    if (!data || typeof data !== "object" || Array.isArray(data)) return json({ error: "invalid_request" }, 400);
    try {
      if (data.action === "upload_user_avatar") {
        const path = avatarPath(uid, createId());
        if (!path) throw new Error("invalid path");
        const result = await signUpload(path);
        return json({ bucket: "avatars-private", objectPath: path, uploadUrl: result.signedUrl, token: result.token }, 200);
      }
      if (data.action === "download_user_avatar") {
        const path = avatarPath(data.userId, data.fileId);
        if (!path) return json({ error: "invalid_request" }, 400);
        const profile = await readProfile(data.userId, match[1]);
        const avatar = profile?.fields?.avatar?.mapValue?.fields;
        if (avatar?.provider?.stringValue !== "SUPABASE" ||
            avatar?.bucket?.stringValue !== "avatars-private" ||
            avatar?.objectPath?.stringValue !== path) return json({ error: "not_found" }, 404);
        return json({ downloadUrl: await signDownload(path, 300), expiresIn: 300 }, 200);
      }
      if (["upload_chat_attachment", "confirm_chat_attachment", "download_chat_attachment"].includes(data.action)) {
        const { conversationId: cid, messageId: mid } = data;
        if (!chatPath(cid, mid, uid)) return json({ error: "invalid_request" }, 400);
        const isDownload = data.action === "download_chat_attachment";
        if (!exactKeys(data, isDownload ? ["action", "conversationId", "messageId"] : UPLOAD_KEYS)) {
          return json({ error: "invalid_request" }, 400);
        }
        const member = async () => {
          const conversation = await readConversation(cid, match[1]);
          if (!conversation || !["DIRECT", "GROUP"].includes(conversation.type) ||
              !Array.isArray(conversation.memberIds) || !conversation.memberIds.includes(uid)) {
            throw mediaError(403, "permission_denied");
          }
          return conversation;
        };
        await member();
        if (isDownload) {
          const message = await readMessage(cid, mid, match[1]);
          if (!message) return json({ error: "not_found" }, 404);
          if (message.text !== null || !validAttachment(message.attachment, message.type, cid, mid, message.senderId)) {
            return json({ error: "invalid_attachment" }, 422);
          }
          // Even syntactically valid Firestore metadata is not proof of a stored/confirmed object.
          const object = await readObject(message.attachment.objectPath);
          if (!object) return json({ error: "not_found" }, 404);
          if (!positive(object.sizeBytes) || object.sizeBytes !== message.attachment.sizeBytes ||
              object.mimeType !== message.attachment.mimeType) return json({ error: "object_metadata_mismatch" }, 422);
          // Do not derive a requested path from client metadata: only the current readable message.
          await member();
          return json({ downloadUrl: await signChatDownload(message.attachment.objectPath, DOWNLOAD_TTL),
            expiresIn: DOWNLOAD_TTL }, 200);
        }
        const attachment = {
          provider: "SUPABASE", bucket: CHAT_BUCKET, objectPath: chatPath(cid, mid, uid),
          fileName: data.fileName, mimeType: data.mimeType, sizeBytes: data.sizeBytes,
          durationMs: data.durationMs, width: data.width, height: data.height,
        };
        if (data.fileId !== mid || !validAttachment(attachment, data.messageType, cid, mid, uid)) {
          return json({ error: "invalid_request" }, 400);
        }
        const message = await readMessage(cid, mid, match[1]);
        if (message && (data.action === "upload_chat_attachment" || message.senderId !== uid ||
            message.type !== data.messageType || message.text !== null ||
            !validAttachment(message.attachment, message.type, cid, mid, uid) ||
            !ATTACHMENT_KEYS.every(key => message.attachment[key] === attachment[key]))) {
          return json({ error: "message_conflict" }, 409);
        }
        const object = await readObject(attachment.objectPath);
        if (data.action === "confirm_chat_attachment") {
          if (!object) return json({ error: "not_found" }, 404);
          if (!positive(object.sizeBytes) || object.sizeBytes !== attachment.sizeBytes ||
              object.mimeType !== attachment.mimeType) return json({ error: "object_metadata_mismatch" }, 422);
          await member();
          return json({ attachment }, 200);
        }
        // A deterministic existing object is never replaced, including retries after a lost ACK.
        if (object) return json({ error: "object_exists" }, 409);
        await member();
        let result;
        try { result = await signChatUpload(attachment.objectPath, { upsert: false }); }
        catch (error) {
          if (Number(error?.statusCode ?? error?.status) === 409) throw mediaError(409, "object_exists");
          throw error;
        }
        if (!result?.signedUrl || !result.token) throw new Error("Signing failed");
        return json({ bucket: CHAT_BUCKET, objectPath: attachment.objectPath, uploadUrl: result.signedUrl,
          token: result.token }, 200);
      }
      return json({ error: "invalid_request" }, 400);
    } catch (error) {
      if (error?.publicCode) return json({ error: error.publicCode }, error.status);
      return json({ error: "service_unavailable" }, 503);
    }
  };
}
