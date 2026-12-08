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
