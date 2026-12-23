import { test } from "node:test";
import assert from "node:assert/strict";
import { createHandler, avatarPath } from "./core.mjs";
const id = "12345678-1234-4123-8123-123456789abc";
function setup(profile) {
  const calls = [];
  const handler = createHandler({
    verifyToken: async token => { if (token !== "valid") throw Error(); return "alice"; },
    readProfile: async (uid, token) => { calls.push(["profile", uid, token]); return profile; },
    signUpload: async path => { calls.push(["upload", path]); return { signedUrl: "upload-url", token: "upload-token" }; },
    signDownload: async (path, duration) => { calls.push(["download", path, duration]); return "download-url"; },
    createId: () => id,
  });
  const request = (body, token = "valid") => handler(new Request("http://localhost", {
    method: "POST", headers: { authorization: `Bearer ${token}`, "content-type": "application/json" },
    body: JSON.stringify(body),
  }));
  return { request, calls };
}
test("rejects unauthenticated requests before signing", async () => {
  const { request, calls } = setup();
  assert.equal((await request({ action: "upload_user_avatar" }, "bad")).status, 401);
  assert.deepEqual(calls, []);
});
test("upload path is bound to authenticated user, ignoring supplied uid", async () => {
  const { request, calls } = setup();
  const response = await request({ action: "upload_user_avatar", userId: "bob" });
  assert.equal(response.status, 200);
  assert.equal((await response.json()).objectPath, `users/alice/${id}`);
  assert.deepEqual(calls, [["upload", `users/alice/${id}`]]);
});
test("only the exact avatar in a readable profile can be downloaded", async () => {
  const path = `users/bob/${id}`;
  const profile = { fields: { avatar: { mapValue: { fields: {
    provider: { stringValue: "SUPABASE" }, bucket: { stringValue: "avatars-private" },
    objectPath: { stringValue: path },
  } } } } };
  const { request, calls } = setup(profile);
  const response = await request({ action: "download_user_avatar", userId: "bob", fileId: id });
  assert.equal(response.status, 200);
  assert.deepEqual(calls, [["profile", "bob", "valid"], ["download", path, 300]]);
});
test("does not sign missing or mismatched profile avatars", async () => {
  const { request, calls } = setup({ fields: {} });
  assert.equal((await request({ action: "download_user_avatar", userId: "bob", fileId: id })).status, 404);
  assert.equal(calls.length, 1);
});
test("rejects malformed paths and unknown actions", async () => {
  const { request, calls } = setup();
  assert.equal((await request({ action: "download_user_avatar", userId: "../bob", fileId: id })).status, 400);
  assert.equal((await request({ action: "download_user_avatar", userId: "bob", fileId: "bad" })).status, 400);
  assert.equal((await request({ action: "other" })).status, 400);
  assert.equal(avatarPath("bob/other", id), null);
  assert.equal(avatarPath("..", id), null);
  assert.equal(avatarPath("bob", { toString: () => id }), null);
  assert.deepEqual(calls, []);
});
test("Firestore errors never result in download URLs", async () => {
  let signed = false;
  const handler = createHandler({
    verifyToken: async () => "alice",
    readProfile: async () => { throw Error("unavailable"); },
    signDownload: async () => { signed = true; },
  });
  const response = await handler(new Request("http://localhost", {method: "POST",
    headers: {authorization: "Bearer valid"},
    body: JSON.stringify({action: "download_user_avatar", userId: "bob", fileId: id})}));
  assert.equal(response.status, 503);
  assert.equal(signed, false);
});
test("signing failure does not return a URL", async () => {
  const handler = createHandler({ verifyToken: async () => "alice", createId: () => id,
    signUpload: async () => { throw Error("secret failure"); } });
  const response = await handler(new Request("http://localhost", {method: "POST",
    headers: {authorization: "Bearer valid"}, body: JSON.stringify({action: "upload_user_avatar"})}));
  assert.equal(response.status, 503);
  assert.deepEqual(await response.json(), {error: "service_unavailable"});
});
