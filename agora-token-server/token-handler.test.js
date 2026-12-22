const assert = require("node:assert/strict");
const { test } = require("node:test");
const { createTokenHandler } = require("./token-handler");

const callId = "11111111-2222-4333-8444-555555555555";
const channelName = "call_" + callId;

async function run(options = {}) {
    const docs = {
        calls: { callerUid: "a", calleeUid: "b", conversationId: "room",
            channelName, status: "ACCEPTED", ...options.call },
        conversations: { type: "DIRECT", memberIds: ["a", "b"], ...options.room }
    };
    const issued = [];
    const handler = createTokenHandler({
        auth: {
            async verifyIdToken(value) {
                assert.equal(value, "fixture");
                if (options.expired) throw new Error("expired");
                return { uid: options.user || "a" };
            }
        },
        db: {
            collection(name) {
                return { doc(id) {
                    assert.equal(id, name === "calls" ? callId : "room");
                    return { async get() {
                        const exists = options.missing !== name;
                        return { exists, data: () => exists ? docs[name] : undefined };
                    }};
                }};
            }
        },
        appId: "test-app",
        issueToken(channel, uid, ttl) {
            issued.push({ channel, uid, ttl });
            if (options.unavailable) throw new Error("private error detail");
            return "test-response";
        }
    });
    const result = { status: 200, issued };
    await handler({
        headers: options.noHeader ? {} : { authorization: "Bearer fixture" },
        body: { callId: options.id || callId }
    }, {
        set(key, value) { result[key] = value; },
        status(code) { result.status = code; return this; },
        json(body) { result.body = body; }
    });
    assert.equal(result["Cache-Control"], "no-store");
    return result;
}

for (const [user, uid] of [["a", 1001], ["b", 1002]]) {
    test("issue a token for participant " + user, async () => {
        const actual = await run({ user });
        assert.equal(actual.status, 200);
        assert.deepEqual(actual.issued, [{ channel: channelName, uid, ttl: 3600 }]);
        assert.deepEqual(actual.body, {
            success: true, appId: "test-app", channelName, uid, token: "test-response", expiresIn: 3600
        });
    });
}

for (const [name, options, code] of [
    ["no session", { noHeader: true }, 401],
    ["expired session", { expired: true }, 401],
    ["invalid id", { id: "not-a-call" }, 400],
    ["missing call", { missing: "calls" }, 404],
    ["other user", { user: "c" }, 403],
    ["before pickup", { call: { status: "RINGING" } }, 409],
    ["after hangup", { call: { status: "ENDED" } }, 409],
    ["mismatched channel", { call: { channelName: "other" } }, 400],
    ["missing conversation", { missing: "conversations" }, 403],
    ["group conversation", { room: { type: "GROUP" } }, 403],
    ["membership changed", { room: { memberIds: ["a", "c"] } }, 403],
    ["same account", { call: { calleeUid: "a" } }, 403]
]) {
    test("do not issue a token for " + name, async () => {
        const actual = await run(options);
        assert.equal(actual.status, code);
        assert.deepEqual(actual.issued, []);
        assert.equal(actual.body.token, undefined);
    });
}

test("token service failure returns no private error data", async () => {
    const actual = await run({ unavailable: true });
    assert.equal(actual.status, 500);
    assert.deepEqual(actual.body, { error: "Could not generate RTC Token" });
});
