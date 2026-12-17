
require("dotenv").config();

const express = require("express");

const {
    RtcTokenBuilder,
    RtcRole
} = require("agora-token");

const {
    initializeApp,
    applicationDefault
} = require("firebase-admin/app");

const { getAuth } = require("firebase-admin/auth");
const { getFirestore } = require("firebase-admin/firestore");

const app = express();

app.use(express.json({ limit: "8kb" }));

const APP_ID = process.env.AGORA_APP_ID;
const APP_CERTIFICATE = process.env.AGORA_APP_CERTIFICATE;
const PORT = Number(process.env.PORT || 3000);
const PROJECT_ID = "chatapp-group-2-dev";

if (!APP_ID || !APP_CERTIFICATE) {
    console.error("Missing Agora configuration");
    process.exit(1);
}

// Initialize Firebase Admin
initializeApp({
    credential: applicationDefault(),
    projectId: PROJECT_ID
});

const auth = getAuth();
const db = getFirestore();

// Health check
app.get("/health", (req, res) => {
    res.json({
        success: true,
        message: "Agora Token Server is running"
    });
});

// Generate Agora RTC Token
app.post("/rtc/token", async (req, res) => {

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

        const role = RtcRole.PUBLISHER;

        // Token validity: 60 minutes
        const tokenExpiration = 3600;
        const privilegeExpiration = 3600;

        const token = RtcTokenBuilder.buildTokenWithUid(
            APP_ID,
            APP_CERTIFICATE,
            channelName,
            uid,
            role,
            tokenExpiration,
            privilegeExpiration
        );

        if (!token) {
            throw new Error("Token generation failed");
        }

        console.log("RTC token issued for call:", callId);

        return res.json({
            success: true,
            appId: APP_ID,
            channelName: channelName,
            uid: uid,
            token: token,
            expiresIn: tokenExpiration
        });

    } catch (error) {

        console.error("RTC request failed:", error.code || error.name);

        return res.status(500).json({
            error: "Could not generate RTC Token"
        });
    }
});

// Local development server
app.listen(PORT, "127.0.0.1", () => {
    console.log("--------------------------------");
    console.log("Agora Token Server is running");
    console.log(`Port: ${PORT}`);
    console.log(`Firebase project: ${PROJECT_ID}`);
    console.log(`Health: http://localhost:${PORT}/health`);
    console.log("--------------------------------");
});
