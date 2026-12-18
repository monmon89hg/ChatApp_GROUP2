// TV4 deployment guard: preserve the live TV5 call-signaling contract unchanged.
// Emulator only; never uses the team's dev project or deletes real cloud data.
const fs = require('node:fs');
const { before, beforeEach, after, test } = require('node:test');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { doc, setDoc, getDoc, updateDoc, deleteDoc, serverTimestamp, Timestamp,
  collection, query, where, getDocs } = require('firebase/firestore');
let env;
const cid = `dm_${'a'.repeat(64)}`;
const id = '12345678-1234-4123-8123-123456789abc';
const db = uid => uid ? env.authenticatedContext(uid).firestore() : env.unauthenticatedContext().firestore();
const ref = uid => doc(db(uid), 'calls', id);
const call = () => ({ callId: id, conversationId: cid, callerUid: 'alice', calleeUid: 'bob',
  channelName: 'call_' + id, type: 'VOICE', status: 'RINGING', createdAt: serverTimestamp(),
  answeredAt: null, endedAt: null });
async function seedConversation(type = 'DIRECT', members = ['alice', 'bob']) {
  await env.withSecurityRulesDisabled(c => setDoc(doc(c.firestore(), 'conversations', cid),
    { type, memberIds: members }));
}
async function create() { await seedConversation(); await assertSucceeds(setDoc(ref('alice'), call())); }
before(async () => {
  const [host, port] = (process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:18081').split(':');
  env = await initializeTestEnvironment({ projectId: 'demo-chatapp-tv4-calls', firestore: {
    host, port: Number(port), rules: fs.readFileSync('firestore.rules', 'utf8') } });
});
beforeEach(async () => { await env.clearFirestore(); });
after(async () => { if (env) await env.cleanup(); });
for (const type of ['VOICE', 'VIDEO']) test(`allows caller to create ${type} signaling for a direct pair`, async () => {
  await seedConversation(); await assertSucceeds(setDoc(ref('alice'), { ...call(), type }));
  await assertSucceeds(getDoc(ref('alice'))); await assertSucceeds(getDoc(ref('bob')));
  await assertFails(getDoc(ref('mallory'))); await assertFails(getDoc(ref(null)));
});
test('only participant-filtered call queries are allowed', async () => {
  await create();
  await assertSucceeds(getDocs(query(collection(db('bob'), 'calls'), where('calleeUid', '==', 'bob'))));
  await assertFails(getDocs(collection(db('bob'), 'calls')));
});
for (const [label, patch] of [
  ['spoof caller', { callerUid: 'bob' }], ['self call', { calleeUid: 'alice' }],
  ['outsider peer', { calleeUid: 'mallory' }], ['channel mismatch', { channelName: 'other' }],
  ['initial status', { status: 'ACCEPTED' }], ['client time', { createdAt: Timestamp.fromMillis(1) }],
  ['extra fields', { token: 'not-allowed' }], ['wrong document identity', { callId: 'other' }],
  ['invalid type', { type: 'GROUP' }], ['invalid conversation id', { conversationId: 'group_' + id }],
]) test(`rejects call creation: ${label}`, async () => {
  await seedConversation(); await assertFails(setDoc(ref('alice'), { ...call(), ...patch }));
});
test('rejects noncaller/anonymous creation and missing required fields', async () => {
  await seedConversation(); await assertFails(setDoc(ref('bob'), call())); await assertFails(setDoc(ref(null), call()));
  const value = call(); delete value.endedAt; await assertFails(setDoc(ref('alice'), value));
});
test('rejects group or missing conversation', async () => {
  await assertFails(setDoc(ref('alice'), call()));
  await seedConversation('GROUP'); await assertFails(setDoc(ref('alice'), call()));
});
test('only callee can accept; either participant can end an accepted call', async () => {
  await create(); const accept = { status: 'ACCEPTED', answeredAt: serverTimestamp() };
  await assertFails(updateDoc(ref('alice'), accept)); await assertFails(updateDoc(ref('mallory'), accept));
  await assertSucceeds(updateDoc(ref('bob'), accept));
  await assertSucceeds(updateDoc(ref('alice'), { status: 'ENDED', endedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref('bob'), { status: 'ACCEPTED', endedAt: null }));
});
test('callee declines and caller cancels; wrong roles cannot do either', async () => {
  await create();
  await assertFails(updateDoc(ref('alice'), { status: 'DECLINED', endedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref('bob'), { status: 'CANCELLED', endedAt: serverTimestamp() }));
  await assertSucceeds(updateDoc(ref('bob'), { status: 'DECLINED', endedAt: serverTimestamp() }));
});
test('caller can cancel ringing and callee can end accepted signaling', async () => {
  await create(); await assertSucceeds(updateDoc(ref('alice'), { status: 'CANCELLED', endedAt: serverTimestamp() }));
  await env.clearFirestore(); await create();
  await assertSucceeds(updateDoc(ref('bob'), { status: 'ACCEPTED', answeredAt: serverTimestamp() }));
  await assertSucceeds(updateDoc(ref('bob'), { status: 'ENDED', endedAt: serverTimestamp() }));
});
test('identity fields, terminal transitions, forged timestamps and deletion are denied', async () => {
  await create();
  await assertFails(updateDoc(ref('bob'), { status: 'ACCEPTED', answeredAt: Timestamp.fromMillis(1) }));
  await assertFails(updateDoc(ref('bob'), { status: 'ACCEPTED', answeredAt: serverTimestamp(), calleeUid: 'mallory' }));
  await assertFails(updateDoc(ref('bob'), { status: 'ENDED', endedAt: serverTimestamp() }));
  await assertFails(deleteDoc(ref('alice'))); await assertFails(deleteDoc(ref('bob')));
});
