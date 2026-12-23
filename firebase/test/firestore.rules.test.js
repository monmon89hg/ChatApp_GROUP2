const fs = require("node:fs");
const { after, before, beforeEach, test } = require("node:test");
const {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} = require("@firebase/rules-unit-testing");
const { doc, getDoc, setDoc } = require("firebase/firestore");

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-chatapp-tv1-rules",
    firestore: {
      host: "127.0.0.1",
      port: 18081,
      rules: fs.readFileSync("firestore.rules", "utf8"),
    },
  });
});

beforeEach(async () => {
  await env.clearFirestore();
});

after(async () => {
  if (env) await env.cleanup();
});

test("chưa đăng nhập không đọc được hồ sơ", async () => {
  const db = env.unauthenticatedContext().firestore();
  await assertFails(getDoc(doc(db, "users", "alice")));
});

test("chỉ đọc chính xác số test; client không liệt kê hay thay đổi danh sách", async () => {
  const { collection, getDocs, deleteDoc } = require("firebase/firestore");
  const phone = "+16505550101";
  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "testPhoneAllowlist", phone), { enabled: true });
  });
  for (const db of [env.unauthenticatedContext().firestore(), env.authenticatedContext("alice").firestore()]) {
    await assertSucceeds(getDoc(doc(db, "testPhoneAllowlist", phone)));
    await assertSucceeds(getDoc(doc(db, "testPhoneAllowlist", "+16505550102")));
    await assertFails(getDoc(doc(db, "testPhoneAllowlist", "invalid")));
    await assertFails(getDocs(collection(db, "testPhoneAllowlist")));
    await assertFails(setDoc(doc(db, "testPhoneAllowlist", phone), { enabled: false }));
    await assertFails(deleteDoc(doc(db, "testPhoneAllowlist", phone)));
  }
});

test("đã đăng nhập đọc được hồ sơ theo UID", async () => {
  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "users", "alice"), {
      displayName: "Alice",
    });
  });

  const db = env.authenticatedContext("bob").firestore();
  await assertSucceeds(getDoc(doc(db, "users", "alice")));
});

test("không được liệt kê toàn bộ hồ sơ", async () => {
  const { collection, getDocs } = require("firebase/firestore");
  const db = env.authenticatedContext("alice").firestore();

  await assertFails(getDocs(collection(db, "users")));
});

test("không được đọc thông tin riêng của người khác", async () => {
  const db = env.authenticatedContext("bob").firestore();

  await assertFails(getDoc(doc(db, "userPrivate", "alice")));
});

test("chủ tài khoản được tạo hồ sơ hợp lệ", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("alice").firestore();

  await assertSucceeds(
    setDoc(doc(db, "users", "alice"), {
      displayName: "Alice",
      avatar: null,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("không được tạo hồ sơ cho người khác", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("bob").firestore();

  await assertFails(
    setDoc(doc(db, "users", "alice"), {
      displayName: "Alice",
      avatar: null,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("không được sửa hồ sơ của người khác", async () => {
  const { serverTimestamp, Timestamp, updateDoc } =
    require("firebase/firestore");

  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "users", "alice"), {
      displayName: "Alice",
      avatar: null,
      createdAt: Timestamp.now(),
      updatedAt: Timestamp.now(),
      schemaVersion: 1,
    });
  });

  const db = env.authenticatedContext("bob").firestore();

  await assertFails(
    updateDoc(doc(db, "users", "alice"), {
      displayName: "Tên bị đổi",
      updatedAt: serverTimestamp(),
    })
  );
});

test("không được tạo hồ sơ có tên rỗng", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("alice").firestore();

  await assertFails(
    setDoc(doc(db, "users", "alice"), {
      displayName: "",
      avatar: null,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("không được thêm trường ngoài schema hồ sơ", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("alice").firestore();

  await assertFails(
    setDoc(doc(db, "users", "alice"), {
      displayName: "Alice",
      avatar: null,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      schemaVersion: 1,
      extraField: "không hợp lệ",
    })
  );
});

test("được tạo thông tin riêng với số điện thoại khớp Auth", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("alice", {
    phone_number: "+16505550101",
  }).firestore();

  await assertSucceeds(
    setDoc(doc(db, "userPrivate", "alice"), {
      phoneE164: "+16505550101",
      locale: "vi",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("không được tạo thông tin riêng với số khác Auth", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("alice", {
    phone_number: "+16505550101",
  }).firestore();

  await assertFails(
    setDoc(doc(db, "userPrivate", "alice"), {
      phoneE164: "+16505550102",
      locale: "vi",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("được tạo phoneLookup cho số của chính mình", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("alice", {
    phone_number: "+16505550101",
  }).firestore();

  await assertSucceeds(
    setDoc(doc(db, "phoneLookup", "+16505550101"), {
      uid: "alice",
      createdAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("không được tạo phoneLookup cho số của người khác", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("alice", {
    phone_number: "+16505550101",
  }).firestore();

  await assertFails(
    setDoc(doc(db, "phoneLookup", "+16505550102"), {
      uid: "alice",
      createdAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("chủ danh bạ được thêm liên hệ đã có hồ sơ", async () => {
  const { serverTimestamp } = require("firebase/firestore");

  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "users", "bob"), {
      displayName: "Bob",
    });
  });

  const db = env.authenticatedContext("alice").firestore();

  await assertSucceeds(
    setDoc(doc(db, "users", "alice", "contacts", "bob"), {
      addedAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("không được thêm liên hệ vào danh bạ của người khác", async () => {
  const { serverTimestamp } = require("firebase/firestore");

  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "users", "bob"), {
      displayName: "Bob",
    });
  });

  const db = env.authenticatedContext("mallory").firestore();

  await assertFails(
    setDoc(doc(db, "users", "alice", "contacts", "bob"), {
      addedAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("không được tự thêm mình vào danh bạ", async () => {
  const { serverTimestamp } = require("firebase/firestore");

  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "users", "alice"), {
      displayName: "Alice",
    });
  });

  const db = env.authenticatedContext("alice").firestore();

  await assertFails(
    setDoc(doc(db, "users", "alice", "contacts", "alice"), {
      addedAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("không được thêm liên hệ chưa có hồ sơ", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("alice").firestore();

  await assertFails(
    setDoc(doc(db, "users", "alice", "contacts", "bob"), {
      addedAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("transaction tạo hồ sơ TV2 hoạt động và chạy lại an toàn", async () => {
  const { runTransaction, serverTimestamp } = require("firebase/firestore");
  const phone = "+16505550101";
  const db = env.authenticatedContext("alice", { phone_number: phone }).firestore();
  const refs = [doc(db, "users", "alice"), doc(db, "userPrivate", "alice"), doc(db, "phoneLookup", phone)];
  const create = () => runTransaction(db, async (tx) => {
    const snapshots = await Promise.all(refs.map((ref) => tx.get(ref)));
    if (!snapshots[0].exists()) tx.set(refs[0], { displayName: "Alice", avatar: null, createdAt: serverTimestamp(), updatedAt: serverTimestamp(), schemaVersion: 1 });
    if (!snapshots[1].exists()) tx.set(refs[1], { phoneE164: phone, locale: "vi", createdAt: serverTimestamp(), updatedAt: serverTimestamp(), schemaVersion: 1 });
    if (!snapshots[2].exists()) tx.set(refs[2], { uid: "alice", createdAt: serverTimestamp(), schemaVersion: 1 });
  });
  await assertSucceeds(create());
  await assertSucceeds(create());
});

test("không thể sửa hoặc xóa phoneLookup", async () => {
  const { deleteDoc, serverTimestamp, updateDoc } = require("firebase/firestore");
  const db = env.authenticatedContext("alice", { phone_number: "+16505550101" }).firestore();
  const ref = doc(db, "phoneLookup", "+16505550101");
  await setDoc(ref, { uid: "alice", createdAt: serverTimestamp(), schemaVersion: 1 });
  await assertFails(updateDoc(ref, { uid: "bob" }));
  await assertFails(deleteDoc(ref));
});

test("chặn tên chỉ gồm khoảng trắng theo hợp đồng", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("alice").firestore();
  await assertFails(setDoc(doc(db, "users", "alice"), {
    displayName: "   ", avatar: null, createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(), schemaVersion: 1,
  }));
});

test("tên hồ sơ không có khoảng trắng ở đầu hoặc cuối", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("alice").firestore();
  for (const displayName of [" Alice", "Alice ", "\tAlice", "Alice\n"]) {
    await assertFails(setDoc(doc(db, "users", "alice"), {
      displayName, avatar: null, createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(), schemaVersion: 1,
    }));
  }
  await assertSucceeds(setDoc(doc(db, "users", "alice"), {
    displayName: "Nguyễn Anh", avatar: null, createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(), schemaVersion: 1,
  }));
});

test("chủ hồ sơ được cập nhật tên nhưng không đổi thời điểm tạo", async () => {
  const { serverTimestamp, updateDoc } = require("firebase/firestore");
  const db = env.authenticatedContext("alice").firestore();
  const ref = doc(db, "users", "alice");
  await assertSucceeds(setDoc(ref, { displayName: "Alice", avatar: null, createdAt: serverTimestamp(), updatedAt: serverTimestamp(), schemaVersion: 1 }));
  await assertSucceeds(updateDoc(ref, { displayName: "Alice Nguyen", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { unexpected: true, updatedAt: serverTimestamp() }));
});

test("thông tin riêng chỉ chính chủ được đọc và cập nhật", async () => {
  const { serverTimestamp, updateDoc } = require("firebase/firestore");
  const alice = env.authenticatedContext("alice", { phone_number: "+16505550101" }).firestore();
  const bob = env.authenticatedContext("bob", { phone_number: "+16505550102" }).firestore();
  const ref = doc(alice, "userPrivate", "alice");
  await assertSucceeds(setDoc(ref, { phoneE164: "+16505550101", locale: "vi", createdAt: serverTimestamp(), updatedAt: serverTimestamp(), schemaVersion: 1 }));
  await assertSucceeds(getDoc(ref));
  await assertSucceeds(updateDoc(ref, { locale: "en", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { locale: "fr", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(bob, "userPrivate", "alice"), { locale: "vi", updatedAt: serverTimestamp() }));
});

test("tra cứu số chỉ cho get khi đăng nhập, không cho list hoặc giả UID", async () => {
  const { collection, getDocs, serverTimestamp } = require("firebase/firestore");
  const alice = env.authenticatedContext("alice", { phone_number: "+16505550101" }).firestore();
  const anonymous = env.unauthenticatedContext().firestore();
  const ref = doc(alice, "phoneLookup", "+16505550101");
  await assertFails(setDoc(ref, { uid: "bob", createdAt: serverTimestamp(), schemaVersion: 1 }));
  await assertSucceeds(setDoc(ref, { uid: "alice", createdAt: serverTimestamp(), schemaVersion: 1 }));
  await assertSucceeds(getDoc(ref));
  await assertFails(getDoc(doc(anonymous, "phoneLookup", "+16505550101")));
  await assertFails(getDocs(collection(alice, "phoneLookup")));
});

test("danh bạ chỉ chủ sở hữu được đọc, liệt kê và xóa", async () => {
  const { collection, deleteDoc, getDocs, serverTimestamp } = require("firebase/firestore");
  await env.withSecurityRulesDisabled(async (ctx) => setDoc(doc(ctx.firestore(), "users", "bob"), { displayName: "Bob" }));
  const alice = env.authenticatedContext("alice").firestore();
  const bob = env.authenticatedContext("bob").firestore();
  const ref = doc(alice, "users", "alice", "contacts", "bob");
  await assertSucceeds(setDoc(ref, { addedAt: serverTimestamp(), schemaVersion: 1 }));
  await assertSucceeds(getDocs(collection(alice, "users", "alice", "contacts")));
  await assertFails(getDoc(doc(bob, "users", "alice", "contacts", "bob")));
  await assertFails(getDocs(collection(bob, "users", "alice", "contacts")));
  await assertFails(deleteDoc(doc(bob, "users", "alice", "contacts", "bob")));
  await assertSucceeds(deleteDoc(ref));
});

test("avatar hồ sơ chỉ nhận đường dẫn UUID v4 hợp lệ của chủ tài khoản", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const db = env.authenticatedContext("alice").firestore();
  const ref = doc(db, "users", "alice");
  const profile = (path) => ({ displayName: "Alice", avatar: { provider: "SUPABASE", bucket: "avatars-private", objectPath: path }, createdAt: serverTimestamp(), updatedAt: serverTimestamp(), schemaVersion: 1 });
  await assertFails(setDoc(ref, profile("users/alice/------------------------------------")));
  await assertFails(setDoc(ref, profile("users/bob/123e4567-e89b-42d3-a456-426614174000")));
  await assertSucceeds(setDoc(ref, profile("users/alice/123e4567-e89b-42d3-a456-426614174000")));
});

test("người đã đăng nhập đọc được hội thoại chưa tồn tại", async () => {
  const db = env.authenticatedContext("alice").firestore();

  await assertSucceeds(
    getDoc(doc(db, "conversations", "dm_chua_ton_tai"))
  );
});

test("người chưa đăng nhập không đọc được hội thoại chưa tồn tại", async () => {
  const db = env.unauthenticatedContext().firestore();

  await assertFails(
    getDoc(doc(db, "conversations", "dm_chua_ton_tai"))
  );
});

test("người ngoài không đọc được hội thoại đã tồn tại", async () => {
  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "conversations", "dm_test"), {
      type: "DIRECT",
      memberIds: ["alice", "bob"],
    });
  });

  const db = env.authenticatedContext("mallory").firestore();

  await assertFails(
    getDoc(doc(db, "conversations", "dm_test"))
  );
});

test("thành viên được tạo hội thoại 1-1 hợp lệ", async () => {
  const { serverTimestamp } = require("firebase/firestore");

  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, "users", "alice"), { displayName: "Alice" });
    await setDoc(doc(db, "users", "bob"), { displayName: "Bob" });
  });

  const db = env.authenticatedContext("alice").firestore();
  const conversationId = "dm_" + "a".repeat(64);

  await assertSucceeds(
    setDoc(doc(db, "conversations", conversationId), {
      type: "DIRECT",
      memberIds: ["alice", "bob"],
      ownerId: null,
      title: null,
      avatar: null,
      createdBy: "alice",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      nextSequence: 1,
      lastMessage: null,
      lastMessageAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("người ngoài không được tạo hội thoại cho hai người khác", async () => {
  const { serverTimestamp } = require("firebase/firestore");

  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, "users", "alice"), { displayName: "Alice" });
    await setDoc(doc(db, "users", "bob"), { displayName: "Bob" });
  });

  const db = env.authenticatedContext("mallory").firestore();
  const conversationId = "dm_" + "a".repeat(64);

  await assertFails(
    setDoc(doc(db, "conversations", conversationId), {
      type: "DIRECT",
      memberIds: ["alice", "bob"],
      ownerId: null,
      title: null,
      avatar: null,
      createdBy: "mallory",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      nextSequence: 1,
      lastMessage: null,
      lastMessageAt: serverTimestamp(),
      schemaVersion: 1,
    })
  );
});

test("được tải danh sách hội thoại có điều kiện thành viên", async () => {
  const assert = require("node:assert/strict");
  const {
    collection,
    getDocs,
    orderBy,
    query,
    Timestamp,
    where,
  } = require("firebase/firestore");

  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();

    await setDoc(doc(db, "conversations", "dm_alice_bob"), {
      memberIds: ["alice", "bob"],
      lastMessageAt: Timestamp.now(),
    });

    await setDoc(doc(db, "conversations", "dm_bob_carol"), {
      memberIds: ["bob", "carol"],
      lastMessageAt: Timestamp.now(),
    });
  });

  const db = env.authenticatedContext("alice").firestore();
  const q = query(
    collection(db, "conversations"),
    where("memberIds", "array-contains", "alice"),
    orderBy("lastMessageAt", "desc")
  );

  const result = await assertSucceeds(getDocs(q));
  assert.equal(result.size, 1);
  assert.equal(result.docs[0].id, "dm_alice_bob");
});

test("không được liệt kê mọi hội thoại không lọc thành viên", async () => {
  const { collection, getDocs } = require("firebase/firestore");
  const db = env.authenticatedContext("alice").firestore();

  await assertFails(getDocs(collection(db, "conversations")));
});

const CHAT_ID = "dm_" + "a".repeat(64);
const MSG_ID = "123e4567-e89b-42d3-a456-426614174000";

async function seedDirect() {
  const { Timestamp } = require("firebase/firestore");
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "conversations", CHAT_ID), {
      type: "DIRECT", memberIds: ["alice", "bob"], ownerId: null,
      title: null, avatar: null, createdBy: "alice", createdAt: Timestamp.now(),
      updatedAt: Timestamp.now(), nextSequence: 1, lastMessage: null,
      lastMessageAt: Timestamp.now(), schemaVersion: 1,
    });
  });
}

function sendBatch(db, { uid = "alice", text = "Xin chào", seq = 1, previewText = text, mutate = {} } = {}) {
  const { writeBatch, serverTimestamp } = require("firebase/firestore");
  const batch = writeBatch(db);
  const conv = doc(db, "conversations", CHAT_ID);
  const msg = doc(db, "conversations", CHAT_ID, "messages", MSG_ID);
  batch.set(msg, { senderId: uid, type: "TEXT", text, attachment: null,
    sequence: seq, createdAt: serverTimestamp(), schemaVersion: 1 });
  batch.update(conv, { nextSequence: seq + 1,
    lastMessage: { messageId: MSG_ID, sequence: seq, senderId: uid,
      type: "TEXT", text: previewText, createdAt: serverTimestamp() },
    lastMessageAt: serverTimestamp(), updatedAt: serverTimestamp(), ...mutate });
  return batch.commit();
}

test("thành viên đọc tin hiện có và tin chưa tồn tại; người ngoài bị chặn", async () => {
  await seedDirect();
  const alice = env.authenticatedContext("alice").firestore();
  const mallory = env.authenticatedContext("mallory").firestore();
  const path = ["conversations", CHAT_ID, "messages", MSG_ID];
  await assertSucceeds(getDoc(doc(alice, ...path)));
  await assertFails(getDoc(doc(mallory, ...path)));
  await assertSucceeds(sendBatch(alice));
  await assertSucceeds(getDoc(doc(alice, ...path)));
  await assertFails(getDoc(doc(mallory, ...path)));
});

test("gửi tin và cập nhật preview phải đi cùng nhau", async () => {
  const { serverTimestamp, updateDoc } = require("firebase/firestore");
  await seedDirect();
  const db = env.authenticatedContext("alice").firestore();
  await assertFails(setDoc(doc(db, "conversations", CHAT_ID, "messages", MSG_ID), {
    senderId: "alice", type: "TEXT", text: "Xin chào", attachment: null,
    sequence: 1, createdAt: serverTimestamp(), schemaVersion: 1,
  }));
  await assertFails(updateDoc(doc(db, "conversations", CHAT_ID), {
    nextSequence: 2, lastMessage: { messageId: MSG_ID, sequence: 1, senderId: "alice",
      type: "TEXT", text: "Xin chào", createdAt: serverTimestamp() },
    lastMessageAt: serverTimestamp(), updatedAt: serverTimestamp(),
  }));
  await assertSucceeds(sendBatch(db));
});

test("từ chối gửi giả người, sai preview, thay thành viên và sai thứ tự", async () => {
  await seedDirect();
  const alice = env.authenticatedContext("alice").firestore();
  const mallory = env.authenticatedContext("mallory").firestore();
  await assertFails(sendBatch(mallory, { uid: "alice" }));
  await assertFails(sendBatch(alice, { uid: "bob" }));
  await assertFails(sendBatch(alice, { previewText: "giả mạo" }));
  await assertFails(sendBatch(alice, { seq: 9 }));
  await assertFails(sendBatch(alice, { mutate: { memberIds: ["alice", "mallory"] } }));
  await assertFails(sendBatch(alice, { text: "   " }));
  await assertSucceeds(sendBatch(alice));
});

test("tin đã gửi không thể sửa xóa hoặc dùng lại để tăng bộ đếm", async () => {
  const { deleteDoc, serverTimestamp, updateDoc } = require("firebase/firestore");
  await seedDirect();
  const db = env.authenticatedContext("alice").firestore();
  await assertSucceeds(sendBatch(db));
  const msg = doc(db, "conversations", CHAT_ID, "messages", MSG_ID);
  await assertFails(updateDoc(msg, { text: "đã sửa" }));
  await assertFails(deleteDoc(msg));
  await assertFails(updateDoc(doc(db, "conversations", CHAT_ID), {
    nextSequence: 3, lastMessageAt: serverTimestamp(), updatedAt: serverTimestamp(),
    "lastMessage.sequence": 2,
  }));
});

test("hai người mở cùng một hội thoại và gửi đồng thời với sequence duy nhất", { timeout: 30000 }, async () => {
  const assert = require("node:assert/strict");
  const { getDocFromServer, runTransaction, serverTimestamp } = require("firebase/firestore");
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), "users", "alice"), { displayName: "Alice" });
    await setDoc(doc(ctx.firestore(), "users", "bob"), { displayName: "Bob" });
  });
  const alice = env.authenticatedContext("alice").firestore();
  const bob = env.authenticatedContext("bob").firestore();
  async function open(db, uid) {
    const ref = doc(db, "conversations", CHAT_ID);
    let attemptedCreate = false;
    try {
      await runTransaction(db, async (tx) => {
        const existing = await tx.get(ref);
        if (!existing.exists()) {
          attemptedCreate = true;
          tx.set(ref, {
            type: "DIRECT", memberIds: ["alice", "bob"], ownerId: null, title: null,
            avatar: null, createdBy: uid, createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
            nextSequence: 1, lastMessage: null, lastMessageAt: serverTimestamp(), schemaVersion: 1,
          });
        }
      });
    } catch (error) {
      if (!attemptedCreate || !["permission-denied", "aborted"].includes(error.code)) throw error;
      const current = await getDocFromServer(ref);
      const data = current.data();
      if (!current.exists() || data.type !== "DIRECT" || !Array.isArray(data.memberIds) ||
          data.memberIds.length !== 2 || !data.memberIds.includes("alice") ||
          !data.memberIds.includes("bob")) throw error;
    }
  }
  await Promise.all([open(alice, "alice"), open(bob, "bob")]);
  // Force both clients to read the same initial sequence before either attempts its write.
  let arrivals = 0;
  let release;
  const bothHaveRead = new Promise(resolve => { release = resolve; });
  async function send(db, uid, id, text, forceCollision = true) {
    const conv = doc(db, "conversations", CHAT_ID);
    const msg = doc(db, "conversations", CHAT_ID, "messages", id);
    let firstRead = forceCollision;
    for (let attempt = 0; ; attempt++) {
      let attemptedSequence = 0;
      try {
        return await runTransaction(db, async (tx) => {
          const snapshot = await tx.get(conv);
          const existing = await tx.get(msg);
          if (existing.exists()) {
            const saved = existing.data();
            if (saved.senderId !== uid || saved.type !== "TEXT" || saved.text !== text)
              throw new Error("Message ID already belongs to another payload");
            return saved.sequence;
          }
          const seq = snapshot.data().nextSequence;
          attemptedSequence = seq;
          if (firstRead) {
            firstRead = false;
            assert.equal(seq, 1);
            if (++arrivals === 2) release();
            await bothHaveRead;
          }
          tx.set(msg, { senderId: uid, type: "TEXT", text, attachment: null,
            sequence: seq, createdAt: serverTimestamp(), schemaVersion: 1 });
          tx.update(conv, { nextSequence: seq + 1,
            lastMessage: { messageId: id, sequence: seq, senderId: uid, type: "TEXT", text, createdAt: serverTimestamp() },
            lastMessageAt: serverTimestamp(), updatedAt: serverTimestamp() });
          return seq;
        });
      } catch (error) {
        if (attempt >= 6 || attemptedSequence <= 0 ||
            !["permission-denied", "aborted"].includes(error.code)) throw error;
        let latest;
        try { latest = await getDocFromServer(conv); } catch { throw error; }
        const data = latest.data();
        if (!latest.exists() || !Array.isArray(data.memberIds) || !data.memberIds.includes(uid) ||
            !Number.isInteger(data.nextSequence) || data.nextSequence <= attemptedSequence) throw error;
        await new Promise(resolve => setTimeout(resolve, 25 * (attempt + 1)));
      }
    }
  }
  const id2 = "123e4567-e89b-42d3-a456-426614174001";
  const seqs = await Promise.all([send(alice, "alice", MSG_ID, "Một"), send(bob, "bob", id2, "Hai")]);
  assert.deepEqual([...seqs].sort(), [1, 2]);
  const repeat = await send(alice, "alice", MSG_ID, "Một");
  assert.equal(repeat, seqs[0]);
  const conv = await getDoc(doc(alice, "conversations", CHAT_ID));
  assert.equal(conv.data().nextSequence, 3);
  const first = await getDoc(doc(alice, "conversations", CHAT_ID, "messages", MSG_ID));
  const second = await getDoc(doc(alice, "conversations", CHAT_ID, "messages", id2));
  assert.equal(first.data().senderId, "alice");
  assert.equal(first.data().text, "Một");
  assert.equal(first.data().sequence, seqs[0]);
  assert.equal(second.data().senderId, "bob");
  assert.equal(second.data().text, "Hai");
  assert.equal(second.data().sequence, seqs[1]);
  const preview = conv.data().lastMessage;
  assert.equal(preview.sequence, 2);
  assert.equal(preview.messageId, seqs[0] === 2 ? MSG_ID : id2);
  assert.equal(preview.senderId, seqs[0] === 2 ? "alice" : "bob");
  assert.equal(preview.text, seqs[0] === 2 ? "Một" : "Hai");
  const outsider = env.authenticatedContext("charlie").firestore();
  const deniedId = "123e4567-e89b-42d3-a456-426614174002";
  await assert.rejects(send(outsider, "charlie", deniedId, "Not a member", false),
    error => error.code === "permission-denied");
  await assert.rejects(send(alice, "alice", deniedId, "", false),
    error => error.code === "permission-denied");
  const afterDenied = await getDoc(doc(alice, "conversations", CHAT_ID));
  assert.equal(afterDenied.data().nextSequence, 3);
});

test("không cho tạo hội thoại tự chat hoặc giả trạng thái ban đầu", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), "users", "alice"), { displayName: "Alice" });
    await setDoc(doc(ctx.firestore(), "users", "bob"), { displayName: "Bob" });
  });
  const db = env.authenticatedContext("alice").firestore();
  const ref = doc(db, "conversations", CHAT_ID);
  const valid = () => ({ type: "DIRECT", memberIds: ["alice", "bob"], ownerId: null,
    title: null, avatar: null, createdBy: "alice", createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(), nextSequence: 1, lastMessage: null,
    lastMessageAt: serverTimestamp(), schemaVersion: 1 });
  await assertFails(setDoc(ref, { ...valid(), memberIds: ["alice", "alice"] }));
  await assertFails(setDoc(ref, { ...valid(), createdBy: "bob" }));
  await assertFails(setDoc(ref, { ...valid(), nextSequence: 9 }));
  await assertFails(setDoc(ref, { ...valid(), ownerId: "alice" }));
  await assertFails(setDoc(ref, { ...valid(), extra: true }));
  await assertFails(setDoc(ref, { ...valid(), memberIds: ["alice", "nonexistent"] }));
  await assertSucceeds(setDoc(ref, valid()));
});

test("reactions, replies and recall respect membership, author and atomic preview", async () => {
  const {updateDoc, writeBatch, deleteField, serverTimestamp} = require("firebase/firestore");
  await seedDirect();
  const alice = env.authenticatedContext("alice").firestore();
  const bob = env.authenticatedContext("bob").firestore();
  const outsider = env.authenticatedContext("mallory").firestore();
  const msg = db => doc(db, "conversations", CHAT_ID, "messages", MSG_ID);
  await assertSucceeds(sendBatch(alice));
  await assertSucceeds(updateDoc(msg(bob), {"reactions.bob":"❤️"}));
  await assertFails(updateDoc(msg(alice), {"reactions.bob":"😂"}));
  await assertFails(updateDoc(msg(outsider), {"reactions.mallory":"😂"}));
  await assertFails(updateDoc(msg(bob), {"reactions.bob":"spam"}));
  await assertSucceeds(updateDoc(msg(bob), {"reactions.bob":deleteField()}));
  const tombstone = {type:"TEXT", text:null, attachment:null, recalled:true,
    reactions:deleteField(), replyTo:deleteField()};
  await assertFails(updateDoc(msg(alice), tombstone));
  const recall = db => {
    const batch = writeBatch(db);
    batch.update(msg(db), tombstone);
    batch.update(doc(db,"conversations",CHAT_ID),{"lastMessage.text":null,"lastMessage.type":"TEXT"});
    return batch.commit();
  };
  await assertFails(recall(bob));
  await assertSucceeds(recall(alice));
  await assertFails(updateDoc(msg(alice), {text:"restore"}));
  await assertFails(updateDoc(msg(bob), {"reactions.bob":"👍"}));
  const reply = replyTo => {
    const id = MSG_ID.slice(0,-1)+"2";
    const batch = writeBatch(bob);
    const preview = {senderId:"bob", type:"TEXT", text:"ok", sequence:2, createdAt:serverTimestamp()};
    batch.set(doc(bob,"conversations",CHAT_ID,"messages",id),{...preview, attachment:null,schemaVersion:1,replyTo});
    batch.update(doc(bob,"conversations",CHAT_ID),{lastMessage:{...preview,messageId:id},
      nextSequence:3,lastMessageAt:serverTimestamp(),updatedAt:serverTimestamp()});
    return batch.commit();
  };
  await assertFails(reply(MSG_ID.slice(0,-1)+"1"));
  await assertSucceeds(reply(MSG_ID));
});

test("read sequence cannot decrease, typing and presence use server time, push tokens are private",async()=>{
  const {updateDoc,serverTimestamp,Timestamp,deleteDoc} = require("firebase/firestore");
  await seedDirect();
  const a=env.authenticatedContext("alice").firestore();
  const b=env.authenticatedContext("bob").firestore();
  const other=env.authenticatedContext("eve").firestore();
  const signal=(db,uid)=>doc(db,"conversations",CHAT_ID,"signals",uid);
  await assertSucceeds(sendBatch(a));
  await assertSucceeds(setDoc(signal(b,"bob"),{typingAt:serverTimestamp()}));
  await assertSucceeds(updateDoc(signal(b,"bob"),{readSequence:1}));
  await assertSucceeds(updateDoc(signal(b,"bob"),{typingAt:null}));
  await assertFails(updateDoc(signal(b,"bob"),{readSequence:0}));
  await assertFails(updateDoc(signal(b,"bob"),{readSequence:2}));
  await assertFails(updateDoc(signal(b,"bob"),{typingAt:Timestamp.now()}));
  await assertFails(updateDoc(signal(a,"bob"),{typingAt:null}));
  await assertFails(getDoc(signal(other,"bob")));
  await assertFails(setDoc(signal(other,"eve"),{readSequence:1}));
  const active={active:true,lastSeen:serverTimestamp()};
  await assertSucceeds(setDoc(doc(a,"presence","alice"),active));
  await assertFails(setDoc(doc(b,"presence","alice"),active));
  const device=db=>doc(db,"users","alice","pushDevices",MSG_ID);
  const token={token:"f".repeat(48),updatedAt:serverTimestamp()};
  await assertSucceeds(setDoc(device(a),token));
  await assertFails(getDoc(device(b)));
  await assertFails(setDoc(device(b),token));
  await assertSucceeds(deleteDoc(device(a)));
});

test("friend requests require sender consent and atomic acceptance", async () => {
  const { collection, getDocs, deleteDoc, serverTimestamp, writeBatch } = require("firebase/firestore");
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    for (const uid of ["alice", "bob", "carol"]) {
      await setDoc(doc(db, "users", uid), { displayName: uid });
    }
  });
  const alice = env.authenticatedContext("alice").firestore();
  const bob = env.authenticatedContext("bob").firestore();
  const carol = env.authenticatedContext("carol").firestore();
  const request = (db) => doc(db, "users/bob/friendRequests/alice");
  const invite = { sentAt: serverTimestamp() };
  const contact = { addedAt: serverTimestamp(), schemaVersion: 1 };
  const mine = doc(bob, "users/bob/contacts/alice");
  const theirs = doc(bob, "users/alice/contacts/bob");
  await assertFails(setDoc(request(carol), invite));
  await assertFails(setDoc(doc(alice, "users/alice/friendRequests/alice"), invite));
  await assertFails(setDoc(theirs, contact));
  await assertSucceeds(setDoc(request(alice), invite));
  await assertFails(setDoc(request(alice), invite));
  await assertFails(setDoc(doc(bob, "users/alice/friendRequests/bob"), invite));
  await assertFails(getDoc(request(carol)));
  await assertFails(deleteDoc(request(carol)));
  await assertFails(getDocs(collection(alice, "users/bob/friendRequests")));
  await assertSucceeds(getDocs(collection(bob, "users/bob/friendRequests")));
  await assertSucceeds(deleteDoc(request(alice)));
  await assertSucceeds(setDoc(request(alice), invite));
  await assertSucceeds(deleteDoc(request(bob)));
  await assertSucceeds(setDoc(request(alice), invite));
  await assertFails(setDoc(theirs, contact));
  const partial = writeBatch(bob);
  partial.set(theirs, contact);
  partial.delete(request(bob));
  await assertFails(partial.commit());
  const accept = writeBatch(bob);
  accept.set(mine, contact);
  accept.set(theirs, contact);
  accept.delete(request(bob));
  await assertSucceeds(accept.commit());
  const assert = require("node:assert/strict");
  assert.equal((await getDoc(request(alice))).exists(), false);
  assert.equal((await getDoc(mine)).exists(), true);
  assert.equal((await getDoc(doc(alice, "users/alice/contacts/bob"))).exists(), true);
  await assertFails(setDoc(theirs, contact));

  // A third party, or a peer acting on only the other address book, cannot unfriend.
  await assertFails(deleteDoc(doc(carol, "users/alice/contacts/bob")));
  await assertFails(deleteDoc(theirs));
  const remove = writeBatch(bob);
  remove.delete(mine);
  remove.delete(theirs);
  remove.delete(request(bob));
  remove.delete(doc(bob, "users/alice/friendRequests/bob"));
  await assertSucceeds(remove.commit());
  assert.equal((await getDoc(mine)).exists(), false);
  assert.equal((await getDoc(doc(alice, "users/alice/contacts/bob"))).exists(), false);
  await assertSucceeds(setDoc(request(alice), invite));
});
