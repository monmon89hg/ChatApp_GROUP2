// Independent TV4 media suite. No changes to existing TEXT/group/concurrency suites.
// Run from firebase/: node --test --test-concurrency=1 test/media.rules.test.js
// Uses the already-running local emulator only; never the production project.
const fs = require("node:fs");
const { before, beforeEach, after, test } = require("node:test");
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, getDoc, setDoc, updateDoc, deleteDoc, serverTimestamp, writeBatch } = require("firebase/firestore");
let env;
const mid = "12345678-1234-4123-8123-123456789abc";
const ids = { DIRECT: `dm_${"b".repeat(64)}`, GROUP: `group_${mid}` };
const user = uid => env.authenticatedContext(uid).firestore();
const conversationRef = (db, kind) => doc(db, "conversations", ids[kind]);
const messageRef = (db, kind, id = mid) => doc(db, "conversations", ids[kind], "messages", id);
const metadata = {
  IMAGE: { fileName: "photo.jpg", mimeType: "image/jpeg", sizeBytes: 5242880, durationMs: null, width: 800, height: 600 },
  VIDEO: { fileName: "video.mp4", mimeType: "video/mp4", sizeBytes: 20971520, durationMs: 10000, width: 1920, height: 1080 },
  AUDIO: { fileName: "audio.m4a", mimeType: "audio/mp4", sizeBytes: 5242880, durationMs: 60000, width: null, height: null },
  FILE: { fileName: "document.pdf", mimeType: "application/pdf", sizeBytes: 10485760, durationMs: null, width: null, height: null },
};
const attachment = (kind, type, sender = "alice", id = mid) => type === "TEXT" ? null : ({
  provider: "SUPABASE", bucket: "chat-media", objectPath: `${ids[kind]}/${id}/${sender}/${id}`, ...metadata[type],
});
const message = (kind, type, sender = "alice", id = mid) => ({
  senderId: sender, type, text: type === "TEXT" ? "hello" : null,
  attachment: attachment(kind, type, sender, id), sequence: 1, createdAt: serverTimestamp(), schemaVersion: 1,
});
async function seed(kind = "GROUP", members = ["alice", "bob"]) {
  await env.withSecurityRulesDisabled(async context => {
    await setDoc(conversationRef(context.firestore(), kind), {
      type: kind, memberIds: members, ownerId: kind === "GROUP" ? "alice" : null,
      title: kind === "GROUP" ? "Media group" : null, avatar: null, createdBy: "alice",
      createdAt: serverTimestamp(), updatedAt: serverTimestamp(), nextSequence: 1,
      lastMessage: null, lastMessageAt: serverTimestamp(), schemaVersion: 1,
    });
  });
}
function send(kind = "GROUP", type = "IMAGE", options = {}) {
  const db = user(options.uid || "alice");
  const id = options.id || mid;
  const msg = { ...message(kind, type, options.sender || "alice", id), ...options.msg };
  const preview = { messageId: id, sequence: msg.sequence, senderId: msg.senderId, type: msg.type,
    text: msg.text, createdAt: serverTimestamp(), ...options.preview };
  const batch = writeBatch(db);
  if (!options.omitMessage) batch.set(messageRef(db, kind, id), msg);
  if (!options.omitConversation) batch.update(conversationRef(db, kind), {
    nextSequence: 2, lastMessage: preview, lastMessageAt: serverTimestamp(), updatedAt: serverTimestamp(), ...options.conversation,
  });
  if (options.mediaPreview) batch.set(doc(conversationRef(db, kind), "mediaPreviews", id), options.mediaPreview);
  if (options.poster) batch.set(doc(conversationRef(db, kind), "videoPosters", id), options.poster);
  return batch.commit();
}
before(async () => {
  const [host, port] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:18081").split(":");
  env = await initializeTestEnvironment({ projectId: "demo-chatapp-tv4-media", firestore: {
    host, port: Number(port), rules: fs.readFileSync("firestore.rules", "utf8"),
  } });
});
beforeEach(async () => { await env.clearFirestore(); });
after(async () => { if (env) await env.cleanup(); });

for (const kind of Object.keys(ids)) for (const type of ["TEXT", "IMAGE", "VIDEO", "AUDIO", "FILE"]) {
  test(`${kind}: allows valid ${type} message and matching preview transaction`, async () => {
    await seed(kind);
    await assertSucceeds(send(kind, type));
    await assertSucceeds(getDoc(messageRef(user("bob"), kind)));
    await assertFails(getDoc(messageRef(user("outsider"), kind)));
    const data = (await getDoc(conversationRef(user("alice"), kind))).data();
    if (data.nextSequence !== 2 || data.lastMessage.type !== type) throw Error("Incorrect sequence/preview");
  });
}

for (const [type, mimes] of [["IMAGE", ["image/png", "image/webp"]], ["FILE", ["text/plain", "application/zip"]]]) {
  for (const mimeType of mimes) test(`allows whitelisted ${type} MIME ${mimeType}`, async () => {
    await seed();
    await assertSucceeds(send("GROUP", type, { msg: { attachment: { ...attachment("GROUP", type), mimeType } } }));
  });
}

const invalidAttachment = [
  ["forged provider", { provider: "FIREBASE" }], ["public bucket", { bucket: "public" }],
  ["other conversation", { objectPath: `other/${mid}/alice/${mid}` }],
  ["peer sender path", { objectPath: `${ids.GROUP}/${mid}/bob/${mid}` }],
  ["other message path", { objectPath: `${ids.GROUP}/${mid}/alice/87654321-1234-4123-8123-123456789abc` }],
  ["url path", { objectPath: "https://example.com/file" }],
  ["traversal", { objectPath: `${ids.GROUP}/${mid}/../${mid}` }],
  ["percent encoded path", { objectPath: `${ids.GROUP}/${mid}/%61lice/${mid}` }],
  ["extra signed URL", { downloadUrl: "https://example.com" }], ["extra token", { token: "secret" }],
  ["string size", { sizeBytes: "100" }], ["fraction size", { sizeBytes: 1.5 }],
  ["zero size", { sizeBytes: 0 }], ["negative size", { sizeBytes: -1 }],
  ["oversized image", { sizeBytes: 5242881 }], ["wrong MIME", { mimeType: "video/mp4" }],
  ["GIF", { mimeType: "image/gif" }], ["parameter MIME", { mimeType: "image/jpeg; charset=utf-8" }],
  ["filename traversal", { fileName: "../photo.jpg" }], ["filename double dots", { fileName: "a..jpg" }],
  ["filename newline", { fileName: "a\nb.jpg" }], ["filename empty", { fileName: "" }],
  ["filename too long", { fileName: "a".repeat(121) }], ["filename not string", { fileName: 10 }],
  ["image duration", { durationMs: 1 }], ["missing width value", { width: null }],
  ["fraction height", { height: 1.5 }], ["zero height", { height: 0 }], ["excess pixels", { width: 32000001, height: 1 }],
];
for (const [label, patch] of invalidAttachment) test(`GROUP: rejects ${label} in BOTH message/preview atomic write`, async () => {
  await seed();
  await assertFails(send("GROUP", "IMAGE", { msg: { attachment: { ...attachment("GROUP", "IMAGE"), ...patch } } }));
});

for (const kind of Object.keys(ids)) {
  test(`${kind}: rejects forged provider/bucket/path even with otherwise valid metadata`, async () => {
    await seed(kind);
    for (const patch of [{ provider: "FIREBASE" }, { bucket: "avatars-private" },
      { objectPath: `${ids[kind]}/${mid}/bob/${mid}` }, { objectPath: `wrong/${mid}/alice/${mid}` }]) {
      await assertFails(send(kind, "FILE", { msg: { attachment: { ...attachment(kind, "FILE"), ...patch } } }));
    }
  });
  test(`${kind}: rejects spoofed sender despite membership`, async () => {
    await seed(kind);
    await assertFails(send(kind, "IMAGE", { uid: "bob" }));
    await assertFails(send(kind, "TEXT", { uid: "bob" }));
  });
  test(`${kind}: outsider cannot send even if attachment sender/path matches its UID`, async () => {
    await seed(kind);
    await assertFails(send(kind, "FILE", { uid: "outsider", sender: "outsider" }));
  });
  test(`${kind}: rejects fake media/null attachment/caption and whitelist additions`, async () => {
    await seed(kind);
    for (const msg of [{ attachment: null }, { text: "caption" }, { extra: true }, { type: "UNKNOWN" }, { schemaVersion: 2 }]) {
      await assertFails(send(kind, "IMAGE", { msg }));
    }
    const missing = { ...attachment(kind, "IMAGE") }; delete missing.durationMs;
    await assertFails(send(kind, "IMAGE", { msg: { attachment: missing } }));
  });
  test(`${kind}: rejects invalid TEXT and TEXT carrying media metadata`, async () => {
    await seed(kind);
    for (const msg of [{ text: " " }, { text: " hello" }, { text: null }, { attachment: attachment(kind, "IMAGE") }]) {
      await assertFails(send(kind, "TEXT", { msg }));
    }
  });
  test(`${kind}: requires sequence getAfter, matching preview, and both transaction writes`, async () => {
    await seed(kind);
    for (const options of [
      { omitConversation: true }, { omitMessage: true }, { msg: { sequence: 2 } },
      { conversation: { nextSequence: 3 } }, { preview: { sequence: 2 } }, { preview: { type: "TEXT" } },
      { preview: { text: "fake caption" } }, { preview: { senderId: "bob" } },
      { preview: { attachment: attachment(kind, "IMAGE") } }, { preview: { messageId: "87654321-1234-4123-8123-123456789abc" } },
      { conversation: { title: "also mutate group" } }, { id: "not-uuid" },
    ]) await assertFails(send(kind, "IMAGE", options));
  });
  test(`${kind}: messages are immutable and cannot re-use an existing message ID`, async () => {
    await seed(kind);
    await assertSucceeds(send(kind, "IMAGE"));
    await assertFails(updateDoc(messageRef(user("alice"), kind), { attachment: attachment(kind, "FILE") }));
    await assertFails(deleteDoc(messageRef(user("alice"), kind)));
    await assertFails(send(kind, "IMAGE", { msg: { sequence: 2 }, conversation: { nextSequence: 3 } }));
  });
}

for (const [type, patch] of [
  ["VIDEO", { sizeBytes: 20971521 }], ["VIDEO", { mimeType: "video/webm" }], ["VIDEO", { durationMs: null }],
  ["AUDIO", { sizeBytes: 5242881 }], ["AUDIO", { mimeType: "audio/mpeg" }], ["AUDIO", { durationMs: 60001 }],
  ["AUDIO", { durationMs: 0 }], ["AUDIO", { durationMs: 1.5 }], ["AUDIO", { width: 1 }],
  ["FILE", { sizeBytes: 10485761 }], ["FILE", { mimeType: "application/octet-stream" }],
  ["FILE", { durationMs: 1 }], ["FILE", { height: 1 }],
]) test(`rejects ${type} type-specific constraint ${JSON.stringify(patch)}`, async () => {
  await seed();
  await assertFails(send("GROUP", type, { msg: { attachment: { ...attachment("GROUP", type), ...patch } } }));
});

test("revoked GROUP member and ownerId without membership cannot send or read media", async () => {
  await seed("GROUP", ["bob"]); // ownerId intentionally still alice: ownership alone is not authorization.
  await assertFails(send("GROUP", "IMAGE"));
  await assertFails(getDoc(conversationRef(user("alice"), "GROUP")));
  await env.withSecurityRulesDisabled(async context => setDoc(messageRef(context.firestore(), "GROUP"), message("GROUP", "IMAGE", "bob")));
  await assertFails(getDoc(messageRef(user("alice"), "GROUP")));
});

test("anonymous media read/create is denied", async () => {
  await seed();
  const db = env.unauthenticatedContext().firestore();
  await assertFails(getDoc(conversationRef(db, "GROUP")));
  await assertFails(setDoc(messageRef(db, "GROUP"), message("GROUP", "IMAGE")));
});

for (const kind of Object.keys(ids)) {
  for (const [type, size] of [["IMAGE", 16384], ["AUDIO", 44]]) {
    test(kind + ": atomic private " + type + " preview", async () => {
      const { Bytes } = require("firebase/firestore");
      const ref = uid => doc(conversationRef(user(uid), kind), "mediaPreviews", mid);
      const data = n => ({ preview: Bytes.fromUint8Array(new Uint8Array(n)) });
      await seed(kind);
      await assertFails(setDoc(ref("alice"), data(size)));
      await assertFails(send(kind, "FILE", { mediaPreview: data(size) }));
      await assertFails(send(kind, type, { mediaPreview: data(size + 1) }));
      await assertFails(send(kind, type, { mediaPreview: data(0) }));
      await assertSucceeds(send(kind, type, { mediaPreview: data(size) }));
      await assertSucceeds(getDoc(ref("bob")));
      await assertFails(getDoc(ref("outsider")));
      await assertFails(updateDoc(ref("alice"), data(size)));
      await assertFails(deleteDoc(ref("alice")));
      await seed(kind, ["alice"]);
      await assertFails(getDoc(ref("bob")));
    });
  }

  test(kind + ": private atomic video poster, immutable and limited to 16 KiB", async () => {
    const { Bytes } = require("firebase/firestore");
    const ref = uid => doc(conversationRef(user(uid), kind), "videoPosters", mid);
    const poster = { jpeg: Bytes.fromUint8Array(new Uint8Array(16384)) };
    await seed(kind);
    await assertFails(setDoc(ref("alice"), poster));
    await assertFails(send(kind, "IMAGE", { poster }));
    await assertFails(send(kind, "VIDEO", { poster: { jpeg: "not bytes" } }));
    await assertFails(send(kind, "VIDEO", { poster: { jpeg: Bytes.fromUint8Array(new Uint8Array(16385)) } }));
    await assertSucceeds(send(kind, "VIDEO", { poster }));
    await assertSucceeds(getDoc(ref("bob")));
    await assertFails(getDoc(ref("outsider")));
    await assertFails(updateDoc(ref("alice"), poster));
    await assertFails(deleteDoc(ref("alice")));
    await seed(kind, ["alice"]);
    await assertFails(getDoc(ref("bob")));
  });
}
