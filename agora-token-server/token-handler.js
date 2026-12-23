// Dependencies are supplied by server.js. Tests exercise this same handler without real credentials.
function createTokenHandler({ auth, db, appId, issueToken }) {
    return async function rtcToken(req, res) {
        res.set("Cache-Control", "no-store");

        const authorization = req.headers.authorization || "";

        if (!authorization.startsWith("Bearer ")) {
            return res.status(401).json({
                error: "Missing Firebase ID Token"
            });
        }

        const firebaseToken = authorization.substring(7);

        let decoded;

        try {
            decoded = await auth.verifyIdToken(firebaseToken);
        } catch (error) {
            return res.status(401).json({
                error: "Invalid Firebase ID Token"
            });
        }

        try {

            const { callId } = req.body || {};

            if (
                typeof callId !== "string" ||
                !/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(callId)
            ) {
                return res.status(400).json({
                    error: "Invalid call ID"
                });
            }

            // Read call information from Firestore
            const snapshot = await db
                .collection("calls")
                .doc(callId)
                .get();

            if (!snapshot.exists) {
                return res.status(404).json({
                    error: "Call not found"
                });
            }

            const call = snapshot.data();

            const isCaller = decoded.uid === call.callerUid;
            const isCallee = decoded.uid === call.calleeUid;

            // Only call participants can receive tokens
            if (!isCaller && !isCallee) {
                return res.status(403).json({
                    error: "Access denied"
                });
            }

            if (call.status !== "ACCEPTED") {
                return res.status(409).json({
                    error: "Call is not accepted"
                });
            }

            if (call.channelName !== "call_" + callId) {
                return res.status(400).json({
                    error: "Invalid channel"
                });
            }

            // Verify conversation membership
            const conversation = await db
                .collection("conversations")
                .doc(call.conversationId)
                .get();

            const data = conversation.data();

            if (
                !conversation.exists ||
                data.type !== "DIRECT" ||
                !Array.isArray(data.memberIds) ||
                data.memberIds.length !== 2 ||
                !data.memberIds.includes(call.callerUid) ||
                !data.memberIds.includes(call.calleeUid) ||
                call.callerUid === call.calleeUid
            ) {
                return res.status(403).json({
                    error: "Invalid conversation membership"
                });
            }

            const channelName = call.channelName;

            // Different RTC UID for each participant
            const uid = isCaller ? 1001 : 1002;

            const tokenExpiration = 3600;
            const token = issueToken(channelName, uid, tokenExpiration);

            if (!token) {
                throw new Error("Token generation failed");
            }

            return res.json({
                success: true,
                appId,
                channelName,
                uid,
                token,
                expiresIn: tokenExpiration
            });

        } catch (error) {

            // Keep Firebase and token service error details out of responses and logs.

            return res.status(500).json({
                error: "Could not generate RTC Token"
            });
        }
    };
}

module.exports = { createTokenHandler };
