import { createClient } from "npm:@supabase/supabase-js@2";
import { createRemoteJWKSet, jwtVerify } from "npm:jose@6";
import { CHAT_BUCKET, createHandler, firestoreData } from "./core.mjs";

const project = Deno.env.get("FIREBASE_PROJECT_ID");
const supabaseUrl = Deno.env.get("SUPABASE_URL");
const serviceRole = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
if (!project || !supabaseUrl || !serviceRole) throw new Error("Missing required server configuration");

const keys = createRemoteJWKSet(new URL(
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com",
));
// Service role is server-only; no Storage credentials are returned to clients.
const storageClient = createClient(supabaseUrl, serviceRole, {
  auth: { persistSession: false, autoRefreshToken: false },
}).storage;
const storage = storageClient.from("avatars-private");
const chatStorage = storageClient.from(CHAT_BUCKET);

async function readChatDocument(segments: string[], token: string) {
  const path = segments.map(encodeURIComponent).join("/");
  const url = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(project!)}/databases/(default)/documents/${path}`;
  // Exactly the caller's Firebase ID token (not Admin credentials): deployed Firestore Rules apply.
  const response = await fetch(url, { headers: { authorization: `Bearer ${token}` } });
  if (response.status === 401 || response.status === 403 || response.status === 404) return null;
  if (!response.ok) throw new Error("Firestore read failed");
  return firestoreData(await response.json());
}

const handler = createHandler({
  async verifyToken(token: string) {
    const { payload } = await jwtVerify(token, keys, {
      algorithms: ["RS256"], issuer: `https://securetoken.google.com/${project}`,
      audience: project,
    });
    const now = Math.floor(Date.now() / 1000);
    if (typeof payload.sub !== "string" || !payload.sub ||
        typeof payload.exp !== "number" || typeof payload.iat !== "number" ||
        payload.iat > now || typeof payload.auth_time !== "number" || payload.auth_time > now) {
      throw new Error("Invalid Firebase token");
    }
    return payload.sub;
  },
  async readProfile(uid: string, token: string) {
    const url = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(project!)}/databases/(default)/documents/users/${encodeURIComponent(uid)}`;
    const response = await fetch(url, { headers: { authorization: `Bearer ${token}` } });
    if (response.status === 403 || response.status === 404) return null;
    if (!response.ok) throw new Error("Firestore read failed");
    return await response.json();
  },
  async signUpload(path: string) {
    const { data, error } = await storage.createSignedUploadUrl(path, { upsert: false });
    if (error || !data?.signedUrl || !data.token) throw error || new Error("Signing failed");
    return data;
  },
  async signDownload(path: string, seconds: number) {
    const { data, error } = await storage.createSignedUrl(path, seconds);
    if (error || !data?.signedUrl) throw error || new Error("Signing failed");
    return data.signedUrl;
  },
  async readConversation(cid: string, token: string) {
    return await readChatDocument(["conversations", cid], token);
  },
  async readMessage(cid: string, mid: string, token: string) {
    return await readChatDocument(["conversations", cid, "messages", mid], token);
  },
  async readObject(path: string) {
    // Storage info is authoritative for stored length/content-type; userMetadata is not trusted.
    // This is metadata validation, NOT magic-byte, antivirus, image, duration or codec inspection.
    const { data, error } = await chatStorage.info(path);
    if (error) {
      if (Number((error as { statusCode?: string; status?: number }).statusCode ??
          (error as { status?: number }).status) === 404) return null;
      throw error;
    }
    if (!data) throw new Error("Missing object info");
    return { sizeBytes: data.size, mimeType: data.contentType };
  },
  async signChatUpload(path: string, options: { upsert: boolean }) {
    if (options.upsert !== false) throw new Error("Overwrite forbidden");
    const { data, error } = await chatStorage.createSignedUploadUrl(path, { upsert: false });
    if (error || !data?.signedUrl || !data.token) {
      // Storage versions may wrap HTTP 400 Duplicate with an underlying 409/code.
      if (error && (Number(error.statusCode) === 409 || error.message === "The resource already exists")) {
        throw Object.assign(new Error("Object exists"), { status: 409 });
      }
      throw error || new Error("Signing failed");
    }
    return data;
  },
  async signChatDownload(path: string, seconds: number) {
    if (seconds !== 300) throw new Error("Invalid expiry");
    const { data, error } = await chatStorage.createSignedUrl(path, seconds);
    if (error || !data?.signedUrl) throw error || new Error("Signing failed");
    return data.signedUrl;
  },
  createId: () => crypto.randomUUID(),
});

Deno.serve(handler);
