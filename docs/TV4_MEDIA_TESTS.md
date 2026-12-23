# TV4 — Media chat: thiết kế và bằng chứng dev đã kiểm chứng

## Ghi âm sau khi tích hợp điều hướng #27

- Bấm **Mic** để thu. Bấm **Dừng** hoặc xoay màn hình để kết thúc bản ghi và giữ bản xem trước. **Nghe thử** chỉ phát bản riêng trong ứng dụng. **Ghi lại** cần xác nhận trước khi bỏ bản cũ. Chỉ **Gửi tệp** mới đưa bản ghi vào hàng đợi.
- Rời màn chat hoặc đưa app về nền trong khi thu sẽ hủy ghi âm. Khi hủy lựa chọn hoặc gửi thành công, app dọn tệp riêng của đúng tài khoản, phòng và tin nhắn. Tệp đang chờ gửi hoặc bị lỗi vẫn được giữ để thử lại.
- Dùng Firebase Emulator và một máy ảo riêng có âm thanh đầu vào giả lập. Từ thư mục `android`, bật riêng bài kiểm tra thu âm bằng lệnh sau.

```powershell
.\gradlew.bat -PchatappEmulator=true "-Pandroid.testInstrumentationRunnerArguments.tv4Record=true" "-Pandroid.testInstrumentationRunnerArguments.class=vn.edu.hcmute.group2.chatapp.VoiceRecordingFlowTest" :app:connectedDebugAndroidTest
```

Bài thử kiểm tra giữ tệp khi xoay, phát thử, xác nhận thu lại, hủy, bảo toàn tệp chờ gửi khi không có kho cloud và dọn tệp sau khi hủy. Cần kiểm tra chất lượng tiếng nói bằng thiết bị thật và tài khoản nhận ở cả phòng riêng và nhóm.

## Bằng chứng từ nhánh TV4 trước đó

Cập nhật: **18/12/2026**. Phụ trách: Trác Quốc Khang (`qk236`). Nhánh: `feat/tv4-group-management`.

Phạm vi: ảnh, video, AAC/M4A và tệp trong chat DIRECT/GROUP. Các kết quả cloud bên dưới thuộc bản TV4 `cf450e2` trước tích hợp. Xem [bàn giao snapshot](TV4_HANDOFF.md), [cách chạy cloud demo](TV4_CLOUD_DEMO.md) và [kết quả ghép develop/TV5 `81bae07`](TV4_INTEGRATION.md).

## Đồng bộ nền và thay đổi mới

Đã merge `develop` tại `25daa0b`, giữ avatar TV2 và Rules nhóm TV1. Commit nền trước lần tiếp tục này là `f690556`; mã và bằng chứng của lần hoàn thiện được bàn giao trên nhánh `feat/tv4-group-management` để review, không rewrite lịch sử đã công bố.

- Tên nhóm: đồng bộ snapshot khi chưa sửa; giữ bản nháp, kể cả xóa hết tên, khi đang sửa; chỉ bật Save khi có thay đổi hợp lệ. ACK đổi tên dùng tên đã chuẩn hóa.
- Outbox: thêm `ACCESS_NETWORK_STATE` và callback mạng validated để đánh thức hàng đợi của tài khoản đang hoạt động.
- Preview/viewer dùng `MediaImages`: decode nền có giới hạn pixel, áp dụng cả 8 EXIF orientations, không thay đổi byte upload.
- Viewer chỉ nhận URI FileProvider thuộc cache của đúng UID; theo dõi Auth để đóng và release media khi đổi phiên. Callback ảnh cũ bị loại; video không tự phát, vị trí video được giữ khi pause/save-state.
- Smoke test cloud dùng hai FirebaseApp có tên riêng, không mở MainActivity và không đổi phiên Auth mặc định.

## Hợp đồng media

- Firebase Auth/Firestore giữ danh tính, membership, metadata, tin nhắn và preview; byte tệp ở private Supabase bucket `chat-media`.
- `messageId` sinh trước khi chuẩn bị tệp; `fileId = messageId`. Object path cố định: `{conversationId}/{messageId}/{FirebaseUid}/{messageId}`.
- Client kiểm tra định dạng/kích thước và sao chép tệp vào vùng riêng bền của app trước khi enqueue. Không dùng URI tạm làm nguồn retry.
- `MediaStorage.upload` chỉ thành công sau `confirm_chat_attachment`; metadata xác nhận được ghi Room trước transaction gửi tin. Retry cùng ID/path, không ghi đè object.
- Hủy/đổi phiên có fence trước và sau upload, trước gửi. Không thể thu hồi transaction đã commit.
- Signed URL là capability tạm, không lưu Firestore. Firebase token chỉ gửi tới Function, không gửi tới URL Storage hoặc ghi vào lỗi/log.

| Loại | Định dạng | Giới hạn app |
| --- | --- | --- |
| IMAGE | JPEG/PNG/WebP | 5 MiB; 32 triệu pixel |
| VIDEO | MP4 H.264 + AAC | 20 MiB |
| AUDIO | M4A/AAC (`audio/mp4`) | 5 MiB; 60 giây |
| FILE | PDF/TXT/ZIP | 10 MiB |

Filename/path/MIME/size được kiểm tra ở client, handler và Rules. Storage metadata không phải kết quả quét mã độc hoặc sniff codec.

## Edge Function và dev đang hoạt động

Giữ hai action avatar và thêm:

- `upload_chat_attachment`: xác minh Firebase JWT, membership và payload/path; `upsert:false`; object/message đã có trả conflict.
- `confirm_chat_attachment`: kiểm tra object, stored size/content-type và membership; trả attachment thực đã xác nhận.
- `download_chat_attachment`: đọc message bằng token caller để Firestore Rules áp dụng; kiểm tra exact attachment/path/object/membership; cấp URL 300 giây.

Đã đọc code đang deploy trên project Supabase `noqbhunqqfjoqfoztitj` và đối chiếu checksum sau chuẩn hóa CRLF: **`index.ts` và `core.mjs` đều khớp repo**. Không deploy lại Function khi không cần.

Bucket `chat-media` đã có sẵn: **Public=false**, giới hạn 20 MB, MIME whitelist đúng các định dạng trên, 0 client policies. Không mở public bucket, không chạy lại SQL setup, không thay secret/IAM/billing.

Firebase Rules đã publish **chỉ `firestore:rules`** lên `chatapp-group-2-dev`, giữ nguyên logic signaling TV5 đã có trên dev. Đọc lại source đang hoạt động khớp chính xác repo:

- Ruleset: `01b6fa50-67e9-4fa2-afd9-dff354a6aa46`.
- Release UTC: `2026-12-18T14:56:03.608458Z`.
- SHA-256: `006f2f62ae33695a6ecd0619134279595dd20d97dc5be1a15b8385ff3a5a2eb7`.

## Kết quả lần tiếp tục này

| Bộ kiểm tra | Kết quả và phạm vi |
| --- | --- |
| Android assembleDebug, assembleDebugAndroidTest | Thành công |
| Android JUnit | **88/88**, 0 failures/errors/skips; thêm 7 ca GroupTitleDraft |
| Android lint | Thành công; 0 errors, **28 warnings**, không tuyên bố zero-warning |
| Instrumentation trên APK dev cuối | **23 pass, 1 skip**, 0 fail; cloud test mặc định bị skip có chủ đích |
| UI preview/cancel và danh sách 4 tin cloud | **1/1 pass**, chạy opt-in riêng, không enqueue/send |
| Cloud media SDK | **1/1 pass ở cả lần tạo mới và lần resume cùng checkpoint** |
| Handler avatar + media | **76/76** (7 avatar nền, 69 media); adapter mock |
| Rules media | **72/72**, Firestore Emulator |
| Rules nhóm TV1 + flow TV4 | **12/12 + 6/6**, Firestore Emulator |
| Guard tương thích call signaling TV5 | **19/19**, Firestore Emulator; không phải demo gọi thoại |
| Suite 1–1 nền `firestore.rules.test.js` | **38 pass, 1 fail** ở ca hai người gửi đồng thời; lỗi đã có trước, không sửa/nới Rules để né |

Instrumentation cuối gồm API transport mock, file validation, fixture AAC không dùng mic, DAO, EXIF/bounded decoder, URI account scope, fixture AVC+AAC và viewer ảnh local. Ca EXIF kiểm tra 8 orientations trong **một** test, không tính thành 8 test.

Kết quả cũ 81 JUnit/17 instrumentation tại commit nền là lịch sử, không đại diện cho working tree mới. Không nhận test/avatar/Rules đồng bộ từ thành viên khác là đóng góp mới TV4.

## Media cloud end-to-end

Nhóm mới duy nhất của smoke test:

- `group_f0040f6e-faa3-4395-81d2-f77d873fb7ca`.
- Tên: `DEMO TV4 MEDIA f0040f6e-faa3-4395-81d2-f77d873fb7ca`.
- 2 thành viên; **4 tin** IMAGE/VIDEO/AUDIO/FILE, sequence 1–4; `nextSequence=5`.

Tài khoản A upload/confirm/send; B đọc metadata bằng SDK và tải qua signed URL không có Bearer header. **Byte tải về khớp byte fixture ở cả 4 loại**. Retry upload không PUT lại; retry send giữ message ID/sequence. Lần resume giữ group ID, message IDs, fixture hashes và vẫn đúng 4 tin.

Token giả bị từ chối. Khi B bị gỡ khỏi **đúng nhóm demo mới**, Firestore và việc cấp URL media mới đều bị từ chối. B được thêm lại trong `finally`; kiểm tra cuối xác nhận 2 thành viên. Phiên Auth mặc định không đổi.

Không xóa nhóm/tin/object có sẵn. Nhóm demo và 4 object được giữ để review. Một preflight dừng vì số fixture chưa có profile; chưa tạo nhóm/media ở lần đó, sau đó dùng cặp fixture có hồ sơ trong báo cáo TV4 cũ.

Bằng chứng:

- [Checkpoint đã che thông tin nhạy cảm](screenshots/tv4/media-cloud-result.txt).
- [Snapshot read-only từ server](screenshots/tv4/media-cloud-state.json).
- [Ảnh UI có 4 tin cloud](screenshots/tv4/media-chat-cloud.png): panel ảnh hồng là một lựa chọn local chưa gửi, **không phải tin thứ 5**.
- [Ảnh preview local trên bản cuối](screenshots/tv4/media-ui-preview-final.png).

## Giới hạn còn phải phân biệt

- Cloud smoke này là **GROUP trên một emulator với hai phiên Auth**, không phải hai thiết bị hoặc tất cả thao tác quản lý nhóm bằng UI; DIRECT có bằng chứng mock/Rules, chưa có live media smoke riêng.
- AUDIO/video được encoder tạo tổng hợp, không mở camera/microphone. Chưa dùng kết quả này để khẳng định mic thật, playback video/audio và ứng dụng mở PDF/ZIP ngoài đã được demo đầy đủ.
- Handler production xác minh chữ ký/issuer/audience/expiry; không kiểm tra token đã bị revoke. Signed URL cũ có thể dùng đến hết hạn 300 giây.
- Server đối chiếu size/content-type, không sniff byte/codec/duration/dimensions hoặc quét mã độc. Rules không gọi Supabase để chứng minh upload.
- Outbox chỉ cam kết trong app đang hoạt động; chưa hứa gửi sau force-stop/đóng app. Retention/dọn cache và object mồ côi là quy trình riêng, không tự dọn dữ liệu trong lần này.
- Regression 1–1 nêu trên vẫn cần TV1/TV3 review. **Không tuyên bố toàn repo đã xanh.**

## Lệnh kiểm thử cục bộ

Từ root:

```powershell
bun test supabase/functions/media-access/core.test.mjs supabase/functions/media-access/media.server.test.mjs
```

Từ `firebase/`, dùng CLI đã kiểm chứng với JDK 21 và chạy từng suite tuần tự:

```powershell
bun x --bun firebase-tools@14.22.0 emulators:exec --only firestore --project demo-chatapp-tv4-media --config firebase.json "bun test --timeout 60000 test/media.rules.test.js && bun test --timeout 60000 test/group.rules.test.js && bun test --timeout 60000 test/group.flow.rules.test.js && bun test --timeout 60000 test/calls.compat.rules.test.js && bun test --timeout 60000 test/firestore.rules.test.js"
```

Lệnh cuối trả nonzero vì regression 1–1 được giữ nguyên. Firebase CLI 16 dùng để deploy Rules nhưng yêu cầu Java 25 khi chạy Emulator; không cài JDK hay bật billing để né giới hạn môi trường.

## Khai báo AI

Có Cherry Assistant/AI hỗ trợ hoàn thiện client/outbox/viewer, test, deploy dev theo cho phép và tổng hợp bằng chứng. Mọi công việc chạy tuần tự, không dùng tác vụ AI song song. Trác Quốc Khang cần hiểu/giải thích mã; giữ credit TV1–TV3 và quy trình review PR của nhóm.
