\# Agora Token Server - ChatApp GROUP2



\## 1. Introduction



Agora Token Server provides RTC tokens for the

voice and video call features of ChatApp GROUP2.



\## 2. Features



\- Firebase ID Token authentication.

\- Agora RTC Token generation.

\- Voice call (1-to-1).

\- Video call (1-to-1).

\- Firebase Firestore integration.

\- Call participant authorization.



\## 3. Requirements



\- Node.js

\- npm

\- Firebase project

\- Firebase Admin SDK credentials

\- Agora App ID

\- Agora App Certificate



\## 4. Installation



Open a terminal in the repository root:



&#x20;   cd agora-token-server

&#x20;   npm ci



\## 5. Environment configuration



Create a local .env file from .env.example:



&#x20;   Copy-Item .env.example .env



Configure the following environment variables:



&#x20;   AGORA\_APP\_ID=

&#x20;   AGORA\_APP\_CERTIFICATE=

&#x20;   PORT=3000

&#x20;   GOOGLE\_APPLICATION\_CREDENTIALS=



GOOGLE\_APPLICATION\_CREDENTIALS must point to

a valid Firebase service account JSON file.



Keep all credentials outside the Git repository.



\## 6. Start the server



&#x20;   node server.js



\## 7. Health check



Open the following URL:



&#x20;   http://localhost:3000/health



Expected response:



&#x20;   {

&#x20;       "success": true,

&#x20;       "message": "Agora Token Server is running"

&#x20;   }



\## 8. Android Emulator



The Android Emulator accesses the local server

using:



&#x20;   http://10.0.2.2:3000



Keep the token server running while testing

voice and video calls.



\## 9. API endpoints



GET /health



\- Check server availability.



POST /rtc/token



\- Authenticate Firebase users.

\- Validate call access.

\- Generate Agora RTC tokens.



\## 10. Security



Never commit:



\- .env

\- Firebase service account private keys

\- Agora App Certificate

\- Temporary RTC tokens

\- node\_modules



\## 11. Current limitations



\- Local development and testing environment.

\- Voice and video calls are tested in foreground.

\- Production HTTPS deployment is not implemented.

\- Automatic RTC token renewal is not implemented.



\## 12. Developer



ChatApp GROUP2 - TV5



Features:



\- Vietnamese and English language switching.

\- Voice calling.

\- Video calling.

\- Agora RTC integration.

\- Agora Token Server.
