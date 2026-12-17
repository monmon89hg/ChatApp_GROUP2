import { createClient } from "npm:@supabase/supabase-js@2";
import { createRemoteJWKSet, jwtVerify } from "npm:jose@6";
import { createHandler } from "./core.mjs";

const project = Deno.env.get("FIREBASE_PROJECT_ID");
const supabaseUrl = Deno.env.get("SUPABASE_URL");
const serviceRole = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
if (!project || !supabaseUrl || !serviceRole) throw new Error("Missing required server configuration");

const keys = createRemoteJWKSet(new URL(
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com",
));
const storage = createClient(supabaseUrl, serviceRole, {
  auth: { persistSession: false, autoRefreshToken: false },
}).storage.from("avatars-private");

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
  createId: () => crypto.randomUUID(),
});

Deno.serve(handler);
