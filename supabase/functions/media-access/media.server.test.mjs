import { test } from "node:test";
import assert from "node:assert/strict";
import { createHandler, chatPath, validAttachment, firestoreData, CHAT_BUCKET } from "./core.mjs";

const mid = "12345678-1234-4123-8123-123456789abc";
const groupId = `group_${mid}`;
const directId = `dm_${"a".repeat(64)}`;
const metadata = {
  IMAGE: { fileName: "photo.jpg", mimeType: "image/jpeg", sizeBytes: 5242880, durationMs: null, width: 800, height: 600 },
  VIDEO: { fileName: "video.mp4", mimeType: "video/mp4", sizeBytes: 20971520, durationMs: 90000, width: 1920, height: 1080 },
  AUDIO: { fileName: "recording.m4a", mimeType: "audio/mp4", sizeBytes: 5242880, durationMs: 60000, width: null, height: null },
  FILE: { fileName: "report.pdf", mimeType: "application/pdf", sizeBytes: 10485760, durationMs: null, width: null, height: null },
};
function payload(action = "upload_chat_attachment", type = "IMAGE", cid = groupId) {
  return { action, conversationId: cid, messageId: mid, fileId: mid, messageType: type, ...metadata[type] };
}
function attachment(type = "IMAGE", cid = groupId, uid = "alice") {
  return { provider: "SUPABASE", bucket: CHAT_BUCKET, objectPath: chatPath(cid, mid, uid), ...metadata[type] };
}
function setup(options = {}) {
  const calls = [];
  let conversation = options.conversation === undefined ? { type: "GROUP", memberIds: ["alice", "bob"] } : options.conversation;
  let object = options.object || null;
  let message = options.message || null;
  const handler = createHandler({
    verifyToken: async token => { calls.push(["verify", token]); if (token !== "firebase-id-token") throw Error("expired/forged JWT"); return options.uid || "alice"; },
    readConversation: async (cid, token) => { calls.push(["conversation", cid, token]); if (options.readFailure) throw Error("secret outage"); return conversation; },
    readMessage: async (cid, id, token) => { calls.push(["message", cid, id, token]); return message; },
    readObject: async path => { calls.push(["object", path]); if (options.revokeDuringObjectRead) conversation = { type: "GROUP", memberIds: ["bob"] }; return object; },
    signChatUpload: async (path, opts) => { calls.push(["upload", path, opts]); if (options.signError) throw options.signError;
      return { signedUrl: "signed-upload", token: "signed-upload-token" }; },
    signChatDownload: async (path, ttl) => { calls.push(["download", path, ttl]); if (options.signError) throw options.signError; return "signed-download"; },
  });
  const request = (body, token = "firebase-id-token") => handler(new Request("http://localhost/media-access", {
    method: "POST", headers: { authorization: `Bearer ${token}`, "content-type": "application/json" }, body: JSON.stringify(body),
  }));
  return { request, handler, calls, setObject: value => { object = value; }, setMessage: value => { message = value; } };
}
const signed = calls => calls.filter(call => ["upload", "download"].includes(call[0]));

for (const cid of [directId, groupId]) for (const type of Object.keys(metadata)) {
  test(`allows member ${type} upload/confirmation in ${cid.startsWith("dm_") ? "DIRECT" : "GROUP"}`, async () => {
    const env = setup({ conversation: { type: cid.startsWith("dm_") ? "DIRECT" : "GROUP", memberIds: ["alice", "bob"] } });
    const body = payload("upload_chat_attachment", type, cid);
    const response = await env.request(body);
    assert.equal(response.status, 200);
    assert.deepEqual(await response.json(), { bucket: CHAT_BUCKET, objectPath: chatPath(cid, mid, "alice"), uploadUrl: "signed-upload", token: "signed-upload-token" });
    assert.deepEqual(signed(env.calls), [["upload", chatPath(cid, mid, "alice"), { upsert: false }]]);
    assert.ok(env.calls.filter(c => ["conversation", "message"].includes(c[0])).every(c => c.at(-1) === "firebase-id-token"));
    env.setObject({ sizeBytes: body.sizeBytes, mimeType: body.mimeType });
    const confirmed = await env.request({ ...body, action: "confirm_chat_attachment" });
    assert.equal(confirmed.status, 200);
    assert.deepEqual(await confirmed.json(), { attachment: attachment(type, cid) });
  });
}

test("peer downloads exact current message with a fixed 300-second signed capability", async () => {
  const env = setup({ uid: "bob", object: { sizeBytes: 5242880, mimeType: "image/jpeg" },
    message: { senderId: "alice", type: "IMAGE", text: null, attachment: attachment() } });
  const response = await env.request({ action: "download_chat_attachment", conversationId: groupId, messageId: mid });
  assert.equal(response.status, 200);
  assert.deepEqual(await response.json(), { downloadUrl: "signed-download", expiresIn: 300 });
  assert.deepEqual(signed(env.calls), [["download", attachment().objectPath, 300]]);
});

for (const action of ["upload_chat_attachment", "confirm_chat_attachment", "download_chat_attachment"]) {
  test(`${action}: rejects expired/forged token before any read/sign`, async () => {
    const env = setup();
    const body = action.startsWith("download") ? { action, conversationId: groupId, messageId: mid } : payload(action);
    assert.equal((await env.request(body, "expired")).status, 401);
    assert.deepEqual(env.calls, [["verify", "expired"]]);
  });
  for (const scenario of ["outsider", "revoked_member", "owner_not_member", "missing", "invalid_type"]) {
    test(`${action}: denies ${scenario} even with fake ownership or a stored object`, async () => {
      const conversation = scenario === "missing" ? null : {
        type: scenario === "invalid_type" ? "UNKNOWN" : "GROUP",
        memberIds: ["bob"], ownerId: scenario === "owner_not_member" ? "alice" : "bob",
      };
      const env = setup({ conversation, object: { sizeBytes: 5242880, mimeType: "image/jpeg" },
        message: { senderId: "alice", type: "IMAGE", text: null, attachment: attachment() } });
      const body = action.startsWith("download") ? { action, conversationId: groupId, messageId: mid } : payload(action);
      assert.equal((await env.request(body)).status, 403);
      assert.deepEqual(signed(env.calls), []);
      assert.equal(env.calls.some(c => ["message", "object"].includes(c[0])), false);
    });
  }
}

test("membership is checked again immediately before signing and confirmation", async () => {
  for (const action of ["upload_chat_attachment", "confirm_chat_attachment"]) {
    const env = setup({ revokeDuringObjectRead: true, object: action.startsWith("confirm") ? { sizeBytes: 5242880, mimeType: "image/jpeg" } : null });
    assert.equal((await env.request(payload(action))).status, 403);
    assert.deepEqual(signed(env.calls), []);
  }
});

test("download rechecks membership after reading the current message", async () => {
  let reads = 0, signedDownload = false;
  const handler = createHandler({ verifyToken: async () => "bob",
    readConversation: async () => ({ type: "GROUP", memberIds: ++reads === 1 ? ["alice", "bob"] : ["alice"] }),
    readMessage: async () => ({ senderId: "alice", type: "IMAGE", text: null, attachment: attachment() }),
    readObject: async () => ({ sizeBytes: 5242880, mimeType: "image/jpeg" }),
    signChatDownload: async () => { signedDownload = true; return "forbidden"; },
  });
  const result = await handler(new Request("http://localhost", { method: "POST", headers: { authorization: "Bearer valid" },
    body: JSON.stringify({ action: "download_chat_attachment", conversationId: groupId, messageId: mid }) }));
  assert.equal(result.status, 403);
  assert.equal(signedDownload, false);
});

for (const object of [null, { sizeBytes: 1, mimeType: "image/jpeg" }, { sizeBytes: 5242880, mimeType: "image/png" },
  { sizeBytes: "5242880", mimeType: "image/jpeg" }, { sizeBytes: 0, mimeType: "image/jpeg" }, { userMetadata: metadata.IMAGE }]) {
  test(`confirmation inspects stored size/MIME and rejects ${JSON.stringify(object)}`, async () => {
    const env = setup({ object });
    const response = await env.request(payload("confirm_chat_attachment"));
    assert.equal(response.status, object === null ? 404 : 422);
    assert.deepEqual(signed(env.calls), []);
  });
}

test("existing object returns 409 without overwrite, exact-object confirmation recovers a lost ACK", async () => {
  const env = setup({ object: { sizeBytes: 5242880, mimeType: "image/jpeg" } });
  assert.equal((await env.request(payload())).status, 409);
  assert.deepEqual(signed(env.calls), []);
  assert.equal((await env.request(payload("confirm_chat_attachment"))).status, 200);
  assert.equal((await env.request({ ...payload("confirm_chat_attachment"), sizeBytes: 10 })).status, 422);
});

test("Storage race 409 is surfaced without retrying/overwriting or leaking adapter errors", async () => {
  const env = setup({ signError: Object.assign(Error("private service detail"), { statusCode: "409" }) });
  const response = await env.request(payload());
  assert.equal(response.status, 409);
  assert.deepEqual(await response.json(), { error: "object_exists" });
  assert.deepEqual(signed(env.calls), [["upload", attachment().objectPath, { upsert: false }]]);
});

test("committed exact own message can confirm, but cannot allocate another upload", async () => {
  const env = setup({ object: { sizeBytes: 5242880, mimeType: "image/jpeg" },
    message: { senderId: "alice", type: "IMAGE", text: null, attachment: attachment() } });
  assert.equal((await env.request(payload("confirm_chat_attachment"))).status, 200);
  assert.equal((await env.request(payload())).status, 409);
  env.setMessage({ senderId: "bob", type: "IMAGE", text: null, attachment: attachment("IMAGE", groupId, "bob") });
  assert.equal((await env.request(payload("confirm_chat_attachment"))).status, 409);
  assert.deepEqual(signed(env.calls), []);
});

for (const change of [
  { objectPath: `${groupId}/${mid}/bob/${mid}` }, { bucket: "public" }, { provider: "FIREBASE" },
  { objectPath: `other/${mid}/alice/${mid}` }, { objectPath: `${groupId}/${mid}/alice/other` },
  { downloadUrl: "https://evil.example" }, { sizeBytes: 5242881 }, { mimeType: "video/mp4" },
]) {
  test(`never signs forged current message attachment ${JSON.stringify(change)}`, async () => {
    const env = setup({ message: { senderId: "alice", type: "IMAGE", text: null, attachment: { ...attachment(), ...change } } });
    const response = await env.request({ action: "download_chat_attachment", conversationId: groupId, messageId: mid });
    assert.equal(response.status, 422);
    assert.deepEqual(signed(env.calls), []);
  });
}

test("syntactically valid but missing/mismatched stored objects never authorize downloads", async () => {
  for (const object of [null, { sizeBytes: 10, mimeType: "image/jpeg" }, { sizeBytes: 5242880, mimeType: "text/plain" }]) {
    const env = setup({ object, message: { senderId: "alice", type: "IMAGE", text: null, attachment: attachment() } });
    assert.equal((await env.request({ action: "download_chat_attachment", conversationId: groupId, messageId: mid })).status, object ? 422 : 404);
    assert.deepEqual(signed(env.calls), []);
  }
});

test("missing and TEXT messages never authorize downloads", async () => {
  for (const message of [null, { senderId: "alice", type: "TEXT", text: "hello", attachment: null }]) {
    const env = setup({ message });
    assert.equal((await env.request({ action: "download_chat_attachment", conversationId: groupId, messageId: mid })).status, message ? 422 : 404);
    assert.deepEqual(signed(env.calls), []);
  }
});

for (const change of [
  { fileId: "87654321-1234-4123-8123-123456789abc" }, { conversationId: "../group" }, { messageId: "bad" },
  { userId: "bob" }, { objectPath: "forged" }, { sizeBytes: 5242881 }, { sizeBytes: "10" }, { sizeBytes: 0 },
  { mimeType: "image/gif" }, { durationMs: 1 }, { width: null }, { height: 0 }, { width: 32000001, height: 1 },
  { fileName: "../photo.jpg" }, { fileName: "a..jpg" }, { fileName: "a".repeat(121) }, { messageType: "TEXT" },
]) {
  test(`rejects upload metadata/path forgery ${JSON.stringify(change)}`, async () => {
    const env = setup();
    assert.equal((await env.request({ ...payload(), ...change })).status, 400);
    assert.deepEqual(signed(env.calls), []);
  });
}

test("rejects non-integer/over-limit audio duration, fake FILE dimensions and mismatched MIME", async () => {
  for (const body of [
    { ...payload("upload_chat_attachment", "AUDIO"), durationMs: 60001 },
    { ...payload("upload_chat_attachment", "AUDIO"), durationMs: 1.5 },
    { ...payload("upload_chat_attachment", "AUDIO"), mimeType: "audio/mpeg" },
    { ...payload("upload_chat_attachment", "FILE"), width: 1 },
    { ...payload("upload_chat_attachment", "VIDEO"), durationMs: null },
  ]) assert.equal((await setup().request(body)).status, 400);
});

test("download ignores no caller overrides: expiresIn, UID, and path fields are rejected", async () => {
  for (const change of [{ expiresIn: 999999 }, { objectPath: "forged" }, { userId: "bob" }]) {
    const env = setup();
    assert.equal((await env.request({ action: "download_chat_attachment", conversationId: groupId, messageId: mid, ...change })).status, 400);
    assert.deepEqual(signed(env.calls), []);
  }
});

test("infrastructure and signing failures fail closed with redacted errors", async () => {
  for (const options of [{ readFailure: true }, { signError: Error("secret-key signed-url") }]) {
    const response = await setup(options).request(payload());
    assert.equal(response.status, 503);
    assert.deepEqual(await response.json(), { error: "service_unavailable" });
    assert.equal(response.headers.get("cache-control"), "no-store");
  }
});

test("strict path and REST decoding helpers preserve nested attachment types", () => {
  assert.equal(chatPath(groupId, mid, "alice/other"), null);
  assert.equal(chatPath(groupId, mid, ".."), null);
  assert.equal(chatPath({}, mid, "alice"), null);
  const decoded = firestoreData({ fields: {
    type: { stringValue: "GROUP" }, memberIds: { arrayValue: { values: [{ stringValue: "alice" }] } },
    attachment: { mapValue: { fields: { sizeBytes: { integerValue: "5242880" }, width: { nullValue: null } } } },
  } });
  assert.deepEqual(decoded, { type: "GROUP", memberIds: ["alice"], attachment: { sizeBytes: 5242880, width: null } });
  assert.throws(() => firestoreData({ fields: { bad: { integerValue: "9007199254740992" } } }));
  assert.equal(validAttachment(attachment(), "IMAGE", groupId, mid, "alice"), true);
  assert.equal(validAttachment(attachment(), "constructor", groupId, mid, "alice"), false);
});
