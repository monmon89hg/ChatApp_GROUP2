"use strict";

// No message text, file URLs, names or phone numbers in the FCM payload.
function recipients(room, sender) {
    if (!Array.isArray(room?.memberIds) || !room.memberIds.includes(sender)) return [];
    return [...new Set(room.memberIds)].filter(uid => uid !== sender && typeof uid === "string");
}

async function deliver(db, messaging, message) {
    const room = message.ref.parent.parent;
    if (!room || room.parent.path !== "conversations") return;
    const { senderId, recalled } = message.data();
    if (!senderId || recalled) return;
    const snapshot = await room.get();
    const members = recipients(snapshot.data(), senderId);
    for (const uid of members) {
        const devices = await db.collection("users").doc(uid).collection("pushDevices").get();
        const tokens = new Map();
        for (const device of devices.docs) {
            const token = device.get("token");
            if (typeof token === "string" && token.length >= 32) tokens.set(token, device);
        }
        const list = [...tokens.keys()];
        for (let i = 0; i < list.length; i += 500) {
            const batch = list.slice(i, i + 500);
            const results = await messaging.sendEachForMulticast({
                tokens: batch,
                data: { event: "chat", recipient: uid, messageId: message.id },
                android: { priority: "high", ttl: 5 * 60 * 1000 },
            });
            for (const [index, result] of results.responses.entries()) {
                if (result.success) continue;
                const code = result.error?.code;
                if (code === "messaging/registration-token-not-registered"
                        || code === "messaging/invalid-registration-token") {
                    const old = tokens.get(batch[index]);
                    // A token may have rotated since the read. Never delete its replacement.
                    await old.ref.delete({ lastUpdateTime: old.updateTime }).catch(() => {});
                } else console.warn("FCM delivery failed", code);
            }
        }
    }
}

function watchMessages(db, messaging) {
    // Keep the query bounded. Restart periodically with a short overlap and deduplicate reconnects.
    let since = Date.now();
    const sent = new Map();
    let unsubscribe;
    let timer;
    function listen() {
        if (unsubscribe) unsubscribe();
        const now = Date.now();
        for (const [id, when] of sent) if (now - when > 360000) sent.delete(id);
        since = Math.max(since, now - 300000);
        const query = db.collectionGroup("messages").where("createdAt", ">=", new Date(since));
        unsubscribe = query.onSnapshot(snapshot => {
            for (const change of snapshot.docChanges()) {
                const key = change.doc.ref.path;
                if (change.type !== "added" || sent.has(key)) continue;
                sent.set(key, Date.now());
                deliver(db, messaging, change.doc).catch(error => {
                    sent.delete(key);
                    console.warn("Chat push failed", error.code || "delivery-error");
                });
            }
        }, error => {
            console.warn("Chat push listener stopped", error.code);
            clearTimeout(timer);
            timer = setTimeout(listen, 60000);
        });
        timer = setTimeout(listen, 300000);
    }
    listen();
    return () => { clearTimeout(timer); if (unsubscribe) unsubscribe(); };
}

module.exports = { recipients, deliver, watchMessages };
