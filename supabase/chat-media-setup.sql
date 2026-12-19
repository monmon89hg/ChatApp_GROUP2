-- REVIEW / APPLY MANUALLY ONLY. This file has NOT been run against any project.
-- Private TV4 media storage; leaves avatars-private and its policies untouched.
-- Run as a database administrator in the existing Supabase project, after auditing
-- existing Storage policies and ensuring no credentials are in the Android app.
-- This is infrastructure setup, not a deployment or billing authorization.

begin;
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('chat-media', 'chat-media', false, 20971520,
  array['image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'audio/mp4',
        'application/pdf', 'text/plain', 'application/zip'])
on conflict (id) do update set
  public = false,
  file_size_limit = excluded.file_size_limit,
  allowed_mime_types = excluded.allowed_mime_types;

-- Defense against existing broad PERMISSIVE policies: an additional permissive
-- policy would not protect this bucket. This restrictive gate denies all ordinary
-- anon/authenticated reads, lists, inserts, updates, deletes on chat-media objects.
-- Service-role Storage operations and server-created signed capabilities remain
-- usable. Do not create client write or public read policies for this bucket.
drop policy if exists chat_media_server_only on storage.objects;
create policy chat_media_server_only on storage.objects as restrictive
for all to anon, authenticated
using (bucket_id <> 'chat-media')
with check (bucket_id <> 'chat-media');
commit;

-- Service readiness / manual operator checklist:
-- 1. Confirm Storage RLS is enabled; review other roles/custom Storage access and
--    test anonymous/authenticated upload, overwrite, list and public download fail.
-- 2. Deploy Firestore Rules separately, and explicitly deploy media-access with
--    gateway JWT verification disabled (supabase/config.toml already has it).
--    The function verifies Firebase RS256 issuer/audience/time via Google JWKs.
--    FIREBASE_PROJECT_ID, SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY must be set
--    ONLY in function environment. Never put service-role/Admin keys in clients.
-- 3. Exercise upload_chat_attachment -> signed PUT -> confirm_chat_attachment;
--    download_chat_attachment reads the current message with the same caller
--    Firebase ID token, then signs exactly its attachment path for 300 seconds.
--    All authorization reads are Firestore REST with that token, NOT Admin reads.
-- 4. Clients confirm FIRST; 404 permits requesting a new upload. Existing objects
--    and Storage signing conflicts return 409; recover only by confirming the
--    exact deterministic object cid/mid/verifiedFirebaseUid/mid. Never upsert.
--    Signed uploads use Supabase SDK upsert:false (SDK expiry is about 2 hours,
--    not configurable here). Signed downloads expire in 300 seconds. Membership
--    is checked on every issuance/confirmation, including just before signing;
--    already issued capabilities cannot be revoked immediately on member removal.
-- 5. Bucket max is 20 MiB / allowed MIME union. Function confirmation enforces
--    actual stored length and content-type against type-specific 5/20/5/10 MiB
--    metadata and refuses mismatches. Storage content-type is uploader-declared;
--    server DOES NOT sniff bytes, verify H264/AAC, measure duration/dimensions,
--    detect malware, decode media or prove a PDF/ZIP is safe. Client sniffing and
--    codec inspection are the current checks; AUDIO duration <=60000ms and image
--    pixels <=32000000 are metadata constraints, not server measurements.
--    Unconfirmed files can occupy space until an operator-approved cleanup job.
-- 6. Firestore whitelist Rules reject malformed/forged attachment metadata, but
--    cannot query Supabase or prove server confirmation. A member can still write
--    syntactically valid metadata for a missing object; download re-reads Storage
--    info and rejects a missing object or mismatched actual size/content-type.
--    No byte/codec/antivirus/confirmation guarantee exists.
--    Add a trusted confirmation registry/attestation and real scanning pipeline
--    before claiming stronger guarantees. Current function does no Firestore writes.
-- 7. Do not log Firebase tokens, signed URLs, Storage tokens or credentials. Verify
--    real Storage info fields size/contentType and HTTP missing/duplicate behavior
--    in a staging project before release; adapter tests do not replace integration.
