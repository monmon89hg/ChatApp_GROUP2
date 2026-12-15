const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const UID = /^[^/\s]{1,128}$/;

export function avatarPath(uid, fileId) {
  if (typeof uid !== "string" || !UID.test(uid) || uid === "." || uid === ".." ||
      typeof fileId !== "string" || !UUID.test(fileId)) return null;
  return `users/${uid}/${fileId}`;
}

// Adapters throw on infrastructure failure; no access is granted on failure.
export function createHandler({ verifyToken, readProfile, signUpload, signDownload, createId }) {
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
      return json({ error: "invalid_request" }, 400);
    } catch {
      return json({ error: "service_unavailable" }, 503);
    }
  };
}
