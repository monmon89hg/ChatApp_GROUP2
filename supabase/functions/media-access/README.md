# media-access: user avatars and chat attachments

This source handles user-avatar and private chat-attachment authorization. Group
avatars are outside these handlers. Chat-attachment actions are implemented and
covered by local adapter/Rules tests; they are not proof of a live deployed media
service. Deploy only through the group's authorized review process after verifying
Firebase token validation, Firestore access, the private bucket and Storage.

The function requires server-only `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`
and `FIREBASE_PROJECT_ID`. Never put service role keys, Firebase tokens, or
database passwords in the Android app, Git, or test fixtures.

Supabase gateway JWT verification is disabled for this function in
`supabase/config.toml` because the caller supplies a Firebase token. The
handler must verify the token's signature against Google keys, algorithm,
issuer, audience and timestamps before using it. Firestore REST is called with
that same user token so the project's rules apply. Do not treat the Node tests
as proof of JWT verification. Verification does not check revoked sessions;
signed upload URLs can remain usable until expiry.

Send POST requests with `Authorization: Bearer <Firebase ID token>`:

- `{"action":"upload_user_avatar"}` returns bucket, objectPath, uploadUrl and
  upload token for a fresh UUID path owned by the caller. The client uploads
  without overwriting and only then saves the returned reference in Firestore.
- `{"action":"download_user_avatar","userId":"...","fileId":"..."}`
  returns a 300-second download URL only if Firestore allows reading the user
  profile and its current avatar exactly matches the requested path.

Supabase signed upload URLs can remain usable for two hours. Bucket MIME and
size restrictions are required; they do not prove file contents or validate the
shorter per-type limits for chat media. Uploads not subsequently referenced by
a profile become orphan objects. Download URLs remain valid until expiration.

Run dependency-free authorization unit tests from the repository root:

```text
node --test supabase/functions/media-access/core.test.mjs
```

These tests use mocks and do not start Deno, validate real Firebase JWTs, or
connect to Supabase or Firestore. Local Supabase runtime integration needs
Supabase CLI and Docker (or a compatible runtime).

The Android integration test is opt-in via instrumentation argument
`avatarLocalCloudTest=true`. It uses an existing test-phone session from
project `chatapp-group-2-dev`, uploads only to local Storage and temporarily
updates the cloud test profile before attempting to restore its original
avatar. This changes `updatedAt`; a crash or network failure can prevent
restoration, so run only with explicit approval and check the test profile
afterwards. It skips by default during ordinary Android tests.

The instrumentation argument `avatarRemoteCloudTest=true` explicitly selects
the team's Supabase dev project instead. It uploads a small PNG there, changes
the Firebase dev profile temporarily and restores it. The test PNG remains an
unreferenced object after restoration and must be cleaned up separately.
