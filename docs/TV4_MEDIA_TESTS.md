# TV4 — Media chat: thiết kế tích hợp và bằng chứng cục bộ

Phụ trách: Trác Quốc Khang (`qk236`). Phạm vi tài liệu là ảnh, video, ghi âm AAC/M4A và tệp PDF/TXT/ZIP trong chat DIRECT/GROUP.

## Đồng bộ nền

Đã merge `develop` tại `25daa0b` vào nhánh TV4, giữ phần avatar của TV2 và Rules nhóm TV1. Các lần đồng bộ không có xung đột và không rewrite lịch sử đã push.

## Hợp đồng media

- Firebase Auth/Firestore giữ danh tính, membership, tin nhắn và preview; byte tệp nằm trong private Supabase bucket `chat-media`.
- `messageId` sinh một lần trước khi chuẩn bị tệp; `fileId = messageId`. Đường dẫn cố định: `{conversationId}/{messageId}/{FirebaseUid}/{messageId}`.
- Client kiểm tra định dạng/kích thước, sao chép tệp vào vùng riêng bền của app trước khi đưa vào outbox. Không dùng URI tạm làm nguồn gửi lại.
- `MediaStorage.upload` chỉ thành công sau `confirm_chat_attachment`; metadata đã xác nhận được ghi Room trước transaction gửi tin. Retry cùng mid và object path, không ghi đè tệp đã có.
- Hủy tin và đổi phiên có fence trước/sau upload và trước gửi; không thể thu hồi một transaction đã được server commit.
- Signed URL chỉ dùng tạm, không lưu vào Firestore. Firebase token chỉ gửi cho Edge Function, không gửi tới signed storage URL hoặc ghi trong lỗi/log.

### Giới hạn

| Loại | Định dạng | Giới hạn app |
| --- | --- | --- |
| IMAGE | JPEG/PNG/WebP | 5 MiB, tối đa 32 triệu pixel |
| VIDEO | MP4 H.264 + AAC | 20 MiB |
| AUDIO | M4A/AAC (`audio/mp4`) | 5 MiB, 60 giây |
| FILE | PDF/TXT/ZIP | 10 MiB |

Các giới hạn và filename/path validation được dùng trong client, handler và Firestore Rules. MIME/size phía Storage là metadata lưu trữ; không phải kết quả quét mã độc hoặc xác minh codec phía server.

## Edge Function

Giữ nguyên hai action avatar có sẵn và thêm:

- `upload_chat_attachment`: kiểm tra Firebase JWT, membership hiện tại và payload/path, chỉ cấp upload mới `upsert:false`; object/message đã có trả 409.
- `confirm_chat_attachment`: kiểm tra object tồn tại, stored size/content-type khớp payload và membership; trả attachment, không giả upload thành công.
- `download_chat_attachment`: đọc message bằng token của caller để Rules áp dụng, xác minh exact attachment/path/object và membership, cấp signed URL 300 giây.

`supabase/chat-media-setup.sql` là cấu hình bucket/policy để TV1 review; không được chạy trong lần triển khai code này. Khóa quản trị chỉ nằm ở secret phía Function. Không bật public bucket hay nới Rules.

## Bằng chứng đã chạy

| Bộ kiểm tra | Kết quả |
| --- | --- |
| Handler avatar + media: `core.test.mjs`, `media.server.test.mjs` | 76/76 đạt (7 avatar có sẵn, 69 media) |
| Firestore media Rules: `firebase/test/media.rules.test.js` | 72/72 đạt |
| Rules nhóm TV1 | 12/12 đạt |
| Luồng tạo/thử lại nhóm TV4 | 6/6 đạt |
| Android build + lint | Thành công |
| Android JUnit | 81/81 đạt, 0 failure/error/skipped |
| Android instrumentation media | 17/17 đạt ở lần chạy cuối |

Handler tests dùng adapter giả; không chứng minh JWT thật/Supabase deployment. Rules tests dùng Firestore Emulator, không đọc/ghi Firebase dev. Các test reject metadata giả, người ngoài/mất quyền, sender spoofing, preview/sequence sai, thiếu object, metadata mismatch, TTL override và upload ghi đè.

Android đã có nút chọn ảnh/video/tệp, panel xem trước và xác nhận Send/Cancel, nút ghi âm xin quyền runtime, cùng viewer riêng cho ảnh/video/audio và FileProvider cho tệp. Text draft không bị xóa khi chọn media. Microphone dừng/release khi rời màn; video không tự phát; audio player được release khi pause. ViewModel giữ tệp đã chuẩn bị để xác nhận/queue qua recreation; không đánh dấu queue acceptance là SENT.

Đã chạy build/lint và lấy 81 test từ Gradle XML reports. 17 instrumentation tests gồm 7 API/mock transport, 4 kiểm tra tệp, 1 fixture AAC/M4A tạo bằng encoder (không mở microphone), 3 DAO/hàng đợi và 2 UI preview/cancel + private image viewer. Lần chạy cuối có `OK (17 tests)`. Test UI chờ main navigation graph sau session restoration; ghi nhận từng gặp timeout 30 giây, đã sửa ID graph trong test và giới hạn chờ thành 90 giây kèm diagnostic, không thay đổi SessionViewModel của TV2.

Ảnh xem trước nằm ở [media-ui-preview.png](screenshots/tv4/media-ui-preview.png); đây là ảnh fixture local chưa enqueue/upload. [Tóm tắt kết quả media](screenshots/tv4/media-test-result.txt).

## Phạm vi vận hành cần xác minh riêng

- Private bucket và ba action media mới phải được cấu hình/deploy theo quy trình TV1 rồi kiểm thử live. Không tự deploy/bật billing/sửa cloud trong quá trình này.
- Chưa có bằng chứng upload/download chat media end-to-end trên Supabase dev. Nếu endpoint còn avatar-only, app phải hiển thị lỗi thay vì đánh dấu SENT.
- Server xác minh chữ ký/issuer/audience/expiry của JWT bằng handler production; test pure dùng mock. Cơ chế hiện tại không xác minh token đã bị revoke.
- Server đối chiếu stored size/content-type, không sniff byte/codec/duration/dimensions hoặc quét mã độc. Firestore Rules không gọi Supabase để chứng minh upload; download handler kiểm tra object độc lập.
- Signed download URL có thể còn dùng được tới khi hết 300 giây; signed upload dùng thời hạn của Supabase SDK. Không hứa thu hồi byte đã tải hoặc URL đã cấp ngay lập tức.
- Hàng đợi gửi trong phạm vi app đang hoạt động, không cam kết gửi nền sau đóng app. Tệp local và object mồ côi cần quy trình lưu giữ/dọn riêng.
- Regression gửi đồng thời 1–1 có sẵn tiếp tục được theo dõi với TV1/TV3; thay đổi media không tự chứng minh đã sửa lỗi đó.

## Lệnh kiểm thử cục bộ

Từ root repo:

```powershell
bun test supabase/functions/media-access/core.test.mjs supabase/functions/media-access/media.server.test.mjs
```

Từ `firebase/` (chạy suite lần lượt để các test environment không xóa dữ liệu của nhau):

```powershell
bun x --bun firebase-tools emulators:exec --only firestore --project demo-chatapp-tv4-media --config firebase.json "bun test test/media.rules.test.js && bun test test/group.rules.test.js && bun test test/group.flow.rules.test.js"
```

## Khai báo AI

Có AI hỗ trợ media client/outbox, UI, server/Rules, test và biên soạn tài liệu. Trác Quốc Khang cần hiểu và giải thích được các thay đổi; giữ nguyên credit của phần avatar/nhóm và các test nền được đồng bộ từ thành viên khác.
