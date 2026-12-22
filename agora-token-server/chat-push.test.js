"use strict";
const assert = require("node:assert/strict");
const { test } = require("node:test");
const { recipients, deliver } = require("./chat-push");

test("only current members except sender receive push", () => {
    const room = { memberIds: ["a", "b", "b", "c"] };
    assert.deepEqual(recipients(room, "a"), ["b", "c"]);
    assert.deepEqual(recipients(room, "outsider"), []);
    assert.deepEqual(recipients(null, "a"), []);
});

test("push excludes body and identifiers for other users and prunes invalid tokens", async () => {
    let sent, deleted;
    const device = {
        updateTime: 12, get: () => "T".repeat(64),
        ref: { delete: async condition => { deleted = condition; } },
    };
    const devices = { get: async () => ({ docs: [device, device] }) };
    const db = { collection: () => ({ doc: uid => {
        assert.equal(uid, "bob");
        return { collection: () => devices };
    } }) };
    const messaging = { sendEachForMulticast: async payload => {
        sent = payload;
        return { responses: [{ success:false, error:{code:"messaging/registration-token-not-registered"} }] };
    } };
    const room = { parent: {path:"conversations"}, get: async () => ({
        data: () => ({ memberIds: ["alice", "bob"] })
    }) };
    const message = { id:"msg1", ref:{parent:{parent:room}},
        data: () => ({ senderId:"alice", text:"private" }) };
    await deliver(db, messaging, message);
    assert.deepEqual(sent.data,{event:"chat",recipient:"bob",messageId:"msg1"});
    assert.equal(sent.tokens.length,1);
    assert.deepEqual(deleted, {lastUpdateTime:12});
    sent = null;
    await deliver(db,messaging,{ ...message, data: () => ({senderId:"alice",recalled:true}) });
    assert.equal(sent,null);
});
