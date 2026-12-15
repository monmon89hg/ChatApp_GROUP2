// TV4 transaction/Rules integration tests. Android coordinator is tested separately in JUnit.
const fs = require('node:fs');
const assert = require('node:assert/strict');
const { before, beforeEach, after, test } = require('node:test');
const { initializeTestEnvironment, assertFails } = require('@firebase/rules-unit-testing');
const { doc, collection, getDoc, getDocFromServer, getDocs, query, where, setDoc, runTransaction,
  serverTimestamp } = require('firebase/firestore');
let env;
const cid = 'group_12345678-1234-4123-8123-123456789abc';
const groupRef = db => doc(db, 'conversations', cid);
const ownerDb = () => env.authenticatedContext('alice').firestore();
before(async () => {
  env = await initializeTestEnvironment({ projectId: 'demo-chatapp-tv1-rules',
    firestore: { host: '127.0.0.1', port: 18081,
      rules: fs.readFileSync('firestore.rules', 'utf8') } });
});
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async context => {
    for (const uid of ['alice', 'bob', 'charlie', 'david']) {
      await setDoc(doc(context.firestore(), 'users', uid), { displayName: uid });
    }
  });
});
after(async () => { if (env) await env.cleanup(); });

// Same wire operations used by TV4: stable ID, read before write, only two initial members.
async function createInitial(db) {
  return runTransaction(db, async tx => {
    const ref = groupRef(db);
    const old = await tx.get(ref);
    if (old.exists()) {
      assert.equal(old.data().type, 'GROUP');
      assert.equal(old.data().createdBy, 'alice');
      return cid; // retry must not overwrite timestamps, members, sequence or preview
    }
    for (const uid of ['alice', 'bob']) {
      assert.equal((await tx.get(doc(db, 'users', uid))).exists(), true);
    }
    tx.set(ref, { type: 'GROUP', memberIds: ['alice', 'bob'], ownerId: 'alice',
      title: 'Nhóm TV4', avatar: null, createdBy: 'alice',
      createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
      nextSequence: 1, lastMessage: null, lastMessageAt: serverTimestamp(), schemaVersion: 1 });
    return cid;
  });
}
async function addOne(db, uid) {
  // Strict Rules can reject a stale concurrent membership write as permission-denied.
  // Never retry genuine denial: require server-confirmed membership change and ownership.
  for (let attempt = 0; ; attempt++) {
    let attemptedMembers;
    try {
      return await runTransaction(db, async tx => {
        const ref = groupRef(db);
        const old = await tx.get(ref);
        assert.equal(old.exists(), true);
        if (old.data().memberIds.includes(uid)) return;
        attemptedMembers = [...old.data().memberIds];
        // Deliberately let Rules reject a nonexistent peer to exercise partial failure.
        await tx.get(doc(db, 'users', uid));
        tx.update(ref, { memberIds: [...attemptedMembers, uid], updatedAt: serverTimestamp() });
      });
    } catch (error) {
      if (attempt >= 6 || !attemptedMembers ||
          !['permission-denied', 'aborted'].includes(error.code)) throw error;
      const latest = await getDocFromServer(groupRef(db));
      if (!latest.exists() || latest.data().type !== 'GROUP' ||
          latest.data().ownerId !== 'alice' || !latest.data().memberIds.includes('alice')) throw error;
      const members = latest.data().memberIds;
      if (members.includes(uid)) return; // Server verified this exact member already exists.
      if (members.length >= 20 || JSON.stringify(members) === JSON.stringify(attemptedMembers)) throw error;
      await new Promise(resolve => setTimeout(resolve, 25 * (attempt + 1)));
    }
  }
}
async function ownedGroupCount(db) {
  return (await getDocs(query(collection(db, 'conversations'),
    where('memberIds', 'array-contains', 'alice')))).size;
}

test('TV4: tạo đúng hai người rồi thêm từng người theo thứ tự', async () => {
  const db = ownerDb();
  assert.equal(await createInitial(db), cid);
  assert.deepEqual((await getDoc(groupRef(db))).data().memberIds, ['alice', 'bob']);
  await addOne(db, 'charlie');
  assert.deepEqual((await getDoc(groupRef(db))).data().memberIds, ['alice', 'bob', 'charlie']);
  await addOne(db, 'david');
  assert.deepEqual((await getDoc(groupRef(db))).data().memberIds, ['alice', 'bob', 'charlie', 'david']);
  assert.equal(await ownedGroupCount(db), 1);
});

test('TV4: thêm lỗi giữa chừng giữ nhóm, retry phần còn lại không tạo trùng', async () => {
  const db = ownerDb();
  await createInitial(db);
  await addOne(db, 'charlie');
  await assertFails(addOne(db, 'missing'));
  const retained = (await getDoc(groupRef(db))).data();
  assert.deepEqual(retained.memberIds, ['alice', 'bob', 'charlie']);
  assert.equal(await ownedGroupCount(db), 1);
  await env.withSecurityRulesDisabled(context =>
    setDoc(doc(context.firestore(), 'users', 'missing'), { displayName: 'missing' }));
  await addOne(db, 'missing');
  await addOne(db, 'david');
  assert.deepEqual((await getDoc(groupRef(db))).data().memberIds,
    ['alice', 'bob', 'charlie', 'missing', 'david']);
  assert.equal(await ownedGroupCount(db), 1);
});

test('TV4: mất phản hồi tạo nhóm, retry cùng ID giữ nguyên trạng thái server', async () => {
  const db = ownerDb();
  await createInitial(db); // server committed; simulate client not receiving the result
  await addOne(db, 'charlie');
  const before = (await getDoc(groupRef(db))).data();
  assert.equal(await createInitial(db), cid);
  const after = (await getDoc(groupRef(db))).data();
  assert.deepEqual(after.memberIds, before.memberIds);
  assert.equal(after.createdAt.isEqual(before.createdAt), true);
  assert.equal(after.updatedAt.isEqual(before.updatedAt), true);
  assert.equal(after.nextSequence, before.nextSequence);
  assert.equal(await ownedGroupCount(db), 1);
});

test('TV4: retry thành viên đã thêm là no-op, không ghi đè metadata', async () => {
  const db = ownerDb();
  await createInitial(db);
  await addOne(db, 'charlie');
  const before = (await getDoc(groupRef(db))).data();
  await addOne(db, 'charlie');
  const after = (await getDoc(groupRef(db))).data();
  assert.deepEqual(after.memberIds, before.memberIds);
  assert.equal(after.updatedAt.isEqual(before.updatedAt), true);
});

test('TV4: thêm đồng thời với retry xác nhận contention không làm mất thành viên', async () => {
  const db = ownerDb();
  await createInitial(db);
  await Promise.all([addOne(db, 'charlie'), addOne(db, 'david')]);
  const members = (await getDoc(groupRef(db))).data().memberIds;
  assert.deepEqual([...members].sort(), ['alice', 'bob', 'charlie', 'david']);
  assert.equal(members.length, new Set(members).size);
});

test('TV4: mất quyền chủ khi còn người chờ thêm bị Rules chặn, nhóm vẫn tồn tại', async () => {
  const db = ownerDb();
  await createInitial(db);
  await runTransaction(db, async tx => {
    const ref = groupRef(db);
    await tx.get(ref);
    tx.update(ref, { ownerId: 'bob', updatedAt: serverTimestamp() });
  });
  await assertFails(addOne(db, 'charlie'));
  const retained = (await getDoc(groupRef(db))).data();
  assert.equal(retained.ownerId, 'bob');
  assert.deepEqual(retained.memberIds, ['alice', 'bob']);
  assert.equal(await ownedGroupCount(db), 1);
});
