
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

// One opt-in worker per project. No unauthenticated HTTP endpoint can trigger a push.
if (process.env.CHAT_PUSH_ENABLED === "true") {
    const { getMessaging } = require("firebase-admin/messaging");
    const { watchMessages } = require("./chat-push");
    watchMessages(db, getMessaging());
}

// Health check
app.get("/health", (req, res) => {
    res.json({
        success: true,
        message: "Agora Token Server is running"
    });
});

const { createTokenHandler } = require("./token-handler");
app.post("/rtc/token", createTokenHandler({
    auth,
    db,
    appId: APP_ID,
    issueToken(channel, uid, lifetime) {
        return RtcTokenBuilder.buildTokenWithUid(
            APP_ID, APP_CERTIFICATE, channel, uid, RtcRole.PUBLISHER, lifetime, lifetime
        );
    }
}));

// Local development server
app.listen(PORT, "127.0.0.1", () => {
    console.log("--------------------------------");
    console.log("Agora Token Server is running");
    console.log(`Port: ${PORT}`);
    console.log(`Firebase project: ${PROJECT_ID}`);
    console.log(`Health: http://localhost:${PORT}/health`);
    console.log("--------------------------------");
});
