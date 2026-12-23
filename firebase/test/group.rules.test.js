const fs = require("node:fs");
const { before, beforeEach, after, test } = require("node:test");
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, getDoc, setDoc, updateDoc, serverTimestamp, writeBatch } = require("firebase/firestore");
let env;
const id = "group_12345678-1234-4123-8123-123456789abc";
const msgId = "12345678-1234-4123-8123-123456789abc";
const ref = db => doc(db, "conversations", id);
const user = name => env.authenticatedContext(name).firestore();
const group = members => ({
  type: "GROUP", memberIds: members, ownerId: "alice", title: "Nhóm",
  avatar: null, createdBy: "alice", createdAt: serverTimestamp(),
  updatedAt: serverTimestamp(), nextSequence: 1, lastMessage: null,
  lastMessageAt: serverTimestamp(), schemaVersion: 1
});
before(async () => {
  env = await initializeTestEnvironment({ projectId: "demo-chatapp-tv1-rules",
    firestore: { host: "127.0.0.1", port: 18081, rules: fs.readFileSync("firestore.rules", "utf8") } });
});
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async c => {
    const db = c.firestore();
    for (const name of ["alice", "bob", "charlie"]) await setDoc(doc(db, "users", name), {displayName: name});
  });
});
after(async () => { if (env) await env.cleanup(); });
async function seed(members = ["alice", "bob"]) {
  await env.withSecurityRulesDisabled(async c => setDoc(ref(c.firestore()), group(members)));
}
test("chủ nhóm tạo nhóm hợp lệ", async () => {
  await assertSucceeds(setDoc(ref(user("alice")), group(["alice", "bob"])));
});
test("chặn nhóm trùng thành viên hoặc thiếu chủ nhóm", async () => {
  await assertFails(setDoc(ref(user("alice")), group(["alice", "alice"])));
  await assertFails(setDoc(ref(user("bob")), group(["bob", "charlie"])));
});
test("chặn thành viên có kiểu dữ liệu không hợp lệ", async () => {
  await assertFails(setDoc(ref(user("alice")), group(["alice", 42])));
});
test("tạo nhóm cần đúng 2 hồ sơ hiện có", async () => {
  await assertFails(setDoc(ref(user("alice")), group(["alice"])));
  await assertFails(setDoc(ref(user("alice")), group(["alice", "bob", "charlie"])));
  await assertFails(setDoc(ref(user("alice")), group(["alice", "missing"])));
  await assertSucceeds(setDoc(ref(user("alice")), group(["alice", "bob"])));
});
test("chủ thêm thành viên đến giới hạn 20", async () => {
  const members = Array.from({ length: 18 }, (_, i) => "member" + i);
  await env.withSecurityRulesDisabled(async c => {
    for (const name of members) await setDoc(doc(c.firestore(), "users", name), { displayName: name });
  });
  await seed();
  const all = ["alice", "bob"];
  for (const name of members) {
    all.push(name);
    await assertSucceeds(updateDoc(ref(user("alice")), {memberIds: [...all], updatedAt: serverTimestamp()}));
  }
  await assertFails(updateDoc(ref(user("alice")), {memberIds: [...all, "charlie"], updatedAt: serverTimestamp()}));
});
test("chủ đổi tên và chuyển quyền cho thành viên", async () => {
  await seed();
  await assertSucceeds(updateDoc(ref(user("alice")), {title: "Tên mới", updatedAt: serverTimestamp()}));
  await assertSucceeds(updateDoc(ref(user("alice")), {ownerId: "bob", updatedAt: serverTimestamp()}));
});
test("thành viên thường không đổi tên hoặc tự chuyển chủ", async () => {
  await seed();
  await assertFails(updateDoc(ref(user("bob")), {title: "Tên mới", updatedAt: serverTimestamp()}));
  await assertFails(updateDoc(ref(user("bob")), {ownerId: "bob", updatedAt: serverTimestamp()}));
});
test("chủ thêm và xóa thành viên, không xóa chính mình", async () => {
  await seed();
  await assertSucceeds(updateDoc(ref(user("alice")), {memberIds: ["alice", "bob", "charlie"], updatedAt: serverTimestamp()}));
  await assertSucceeds(updateDoc(ref(user("alice")), {memberIds: ["alice", "charlie"], updatedAt: serverTimestamp()}));
  await assertFails(updateDoc(ref(user("alice")), {memberIds: ["charlie"], updatedAt: serverTimestamp()}));
});
test("không thêm thành viên không tồn tại hoặc nhiều người cùng lúc", async () => {
  await seed();
  await assertFails(updateDoc(ref(user("alice")), {memberIds: ["alice", "bob", "missing"], updatedAt: serverTimestamp()}));
  await assertFails(updateDoc(ref(user("alice")), {memberIds: ["alice", "bob", "charlie", "other"], updatedAt: serverTimestamp()}));
});
test("thành viên được rời, người ngoài và người đã rời bị chặn", async () => {
  await seed();
  await assertFails(getDoc(ref(user("charlie"))));
  await assertSucceeds(updateDoc(ref(user("bob")), {memberIds: ["alice"], updatedAt: serverTimestamp()}));
  await assertFails(getDoc(ref(user("bob"))));
  await assertFails(updateDoc(ref(user("alice")), {memberIds: [], updatedAt: serverTimestamp()}));
});
test("thành viên không thể thêm mình hoặc sửa thông tin tin nhắn", async () => {
  await seed();
  await assertFails(updateDoc(ref(user("charlie")), {memberIds: ["alice", "bob", "charlie"], updatedAt: serverTimestamp()}));
  await assertFails(updateDoc(ref(user("bob")), {nextSequence: 9, updatedAt: serverTimestamp()}));
});
test("thành viên gửi tin nhóm với preview và sequence hợp lệ", async () => {
  await seed();
  const db = user("bob");
  const message = {senderId: "bob", type: "TEXT", text: "hello", attachment: null,
    sequence: 1, createdAt: serverTimestamp(), schemaVersion: 1};
  const preview = {messageId: msgId, sequence: 1, senderId: "bob", type: "TEXT",
    text: "hello", createdAt: serverTimestamp()};
  const batch = writeBatch(db);
  batch.set(doc(db, "conversations", id, "messages", msgId), message);
  batch.update(ref(db), {nextSequence: 2, lastMessage: preview,
    lastMessageAt: serverTimestamp(), updatedAt: serverTimestamp()});
  await assertSucceeds(batch.commit());
  await assertFails(getDoc(doc(user("charlie"), "conversations", id, "messages", msgId)));
});

test("only last owner can close, preserving history and preventing re-entry", async () => {
  await seed();
  const owner = ref(user("alice"));
  const close = { memberIds: [], ownerId: null, updatedAt: serverTimestamp() };
  await assertFails(updateDoc(owner, close));
  await assertSucceeds(updateDoc(owner, { memberIds: ["alice"], updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref(user("bob")), close));
  await assertFails(updateDoc(owner, { ...close, title: "replaced" }));
  await assertSucceeds(updateDoc(owner, close));
  await assertFails(getDoc(owner));
  await assertFails(updateDoc(owner, { memberIds: ["alice"], ownerId: "alice", updatedAt: serverTimestamp() }));
});
