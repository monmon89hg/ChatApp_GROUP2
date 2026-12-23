# TV4 — Bàn giao bản dev đã kiểm chứng (18/12/2026)

> [Xem 7 ảnh minh chứng gửi và mở media trên hai emulator](screenshots/tv4/README.md) — kiểm thử cục bộ trước khi tích hợp PR #35.

Repo: `D:\ltdidong\ChatApp_GROUP2-git` · Nhánh: `feat/tv4-group-management` · Commit nền: `f690556`.

> Đây là bằng chứng/APK **trước tích hợp**, tương ứng bản TV4 `cf450e2`. Kết quả sau khi nhận develop/TV5 `81bae07` nằm ở [TV4_INTEGRATION.md](TV4_INTEGRATION.md): 88 JUnit, 25 instrumentation pass/1 skip, UI menu GROUP đạt, lint 0 errors/58 warnings. Không lấy APK/hash cũ dưới đây làm đại diện cho bản đã ghép.

**Đã hoàn thiện mã nhóm/media, publish Firestore Rules dev và kiểm thử media cloud thành công.** Mã và bằng chứng được bàn giao trên nhánh `feat/tv4-group-management` để review; trạng thái xuất bản tham chiếu lịch sử Git của nhánh. Chưa tạo PR/merge `develop`. Kết quả dưới đây không phải chứng nhận toàn repo hoặc bản release production.

## 1. Đã hoàn thiện

- Giữ các thay đổi đang dở sau khi kiểm tra `git diff`; không reset/clean hay bỏ file người dùng.
- Bản nháp tên nhóm không bị snapshot ghi đè; Save phụ thuộc thay đổi/hợp lệ; ACK dùng tên chuẩn hóa. Thêm 7 unit tests cho reconciliation.
- Outbox được đánh thức khi có mạng validated, chỉ cho tài khoản đang hoạt động; không hứa gửi khi app đã đóng.
- Preview/viewer dùng bounded background decoder, xử lý đủ 8 EXIF orientations mà không sửa byte gốc.
- Viewer kiểm tra UID trong URI cache, theo dõi Auth, release player/bitmap khi mất phiên; giữ vị trí video khi pause/save-state. Preview callback cũ/khác tài khoản bị loại.
- Có fixture tổng hợp IMAGE, MP4 AVC+AAC, AAC/M4A và TXT; checkpoint cloud giữ ID/hash để resume không tạo trùng. Không dùng camera/mic thật.

## 2. Kiểm thử thực tế

| Kiểm tra | Kết quả |
| --- | --- |
| Android debug APK + test APK | Build thành công |
| JUnit | **88/88 pass**, không fail/error/skip |
| Lint | Thành công; **0 errors, 28 warnings** |
| Instrumentation cuối, không bật cloud write | **23 pass, 1 skip, 0 fail**; skip là cloud test opt-in |
| UI preview/cancel + 4 tin cloud | **1/1 pass** riêng; không gửi tệp từ UI test |
| Cloud SDK tạo mới | **1/1 pass**, khoảng 39,5 giây |
| Cloud SDK resume cùng checkpoint | **1/1 pass**, khoảng 25,9 giây; vẫn 1 nhóm/4 tin |
| Backend avatar + media mock | **76/76 pass** |
| Rules media Emulator | **72/72 pass** |
| Rules nhóm + flow Emulator | **12/12 + 6/6 pass** |
| Guard TV5 call Rules Emulator | **19/19 pass** |
| Regression 1–1 nền | **38 pass, 1 fail** ở ca gửi đồng thời; đã có trước, vẫn giữ nguyên |

28 lint warnings thuộc GradleDependency, PluralsCandidate, Overdraw, UnusedResources, HardcodedText và Typos; không có warning ở các file main vừa sửa. Không cộng các lần chạy test trùng nhau thành số test mới.

## 3. Firebase/Supabase dev

### Firestore Rules

Chỉ deploy `firestore:rules` vào **`chatapp-group-2-dev`**, không deploy indexes/Functions Firebase, không sửa IAM/billing. Trước deploy đã đọc/backup Rules đang hoạt động và xác nhận không có thay đổi mới từ lúc review. Phần call signaling TV5 giữ nguyên logic.

- Ruleset hiện hành: `01b6fa50-67e9-4fa2-afd9-dff354a6aa46`.
- Release UTC: `2026-12-18T14:56:03.608458Z`.
- SHA-256 source: `006f2f62ae33695a6ecd0619134279595dd20d97dc5be1a15b8385ff3a5a2eb7`.
- Đọc lại source sau deploy và khi bàn giao: khớp chính xác repo.

Bản Rules cũ được giữ trong gói bàn giao để review/khôi phục có chủ đích; **chưa rollback**.

### Supabase

Project `noqbhunqqfjoqfoztitj`: `media-access` đã có đúng mã, checksum LF khớp repo; không deploy lại hay đổi secret. Bucket `chat-media` có sẵn, private, 20 MB, whitelist JPEG/PNG/WebP/MP4/AAC/PDF/TXT/ZIP; không thêm client policy hoặc public access, không chạy lại SQL setup.

### Nhóm demo đã giữ lại

`group_f0040f6e-faa3-4395-81d2-f77d873fb7ca`

Tên: **DEMO TV4 MEDIA f0040f6e-faa3-4395-81d2-f77d873fb7ca**.

| Tin | Sequence | MIME | Byte |
| --- | --- | --- | --- |
| IMAGE / attachment.png | 1 | image/png | 278 |
| VIDEO / attachment.mp4 | 2 | video/mp4 | 15.499 |
| AUDIO / attachment.m4a | 3 | audio/mp4 | 11.776 |
| FILE / attachment.txt | 4 | text/plain | 63 |

2 thành viên, 4 tin, `nextSequence=5`. A upload/confirm/send; B đọc bằng SDK và tải lại đúng byte ở cả 4 loại. Upload retry không PUT lại; message retry giữ ID/sequence. Token giả bị từ chối. B bị gỡ tạm khỏi **chính nhóm demo mới** để kiểm tra mất quyền, rồi được thêm lại trong `finally`; state cuối xác nhận 2 thành viên. Phiên Auth mặc định không đổi.

Không xóa nhóm/tin/object có sẵn. Nhóm và 4 object demo được giữ để review. Các số/mã test lấy từ cấu hình Firebase; mã không vào source, APK bàn giao hoặc báo cáo. Preflight đầu từng dừng vì fixture chưa có profile, trước khi tạo nhóm/media; lần thành công dùng cặp fixture đã được ghi nhận ở báo cáo TV4 trước.

## 4. APK bàn giao

- File: **ChatApp-TV4-dev-debug.apk**.
- Source output: `android/app/build/outputs/apk/debug/app-debug.apk`.
- Application ID: `vn.edu.hcmute.group2.chatapp`.
- `USE_LOCAL_EMULATORS=false`; **`CLOUD_TEST_PHONES=""`**. Bản bàn giao không giữ cấu hình bypass kiểm thử số điện thoại của APK smoke test.
- SHA-256: `4d60ffacef4b2e518b3151c3abdc30cbff9be55fca7a4f75b524749a77f15cf4`.
- Đây là **APK debug cho dev**, không phải bản release ký production.

Cài cập nhật, giữ app data:

```powershell
adb install -r .\ChatApp-TV4-dev-debug.apk
```

Không dùng `adb uninstall`, `pm clear` hoặc emulator `-wipe-data` để chạy demo.

## 5. Bằng chứng và cách chạy lại

Gói `TV4-dev-handoff.zip` gồm APK debug, tài liệu, ảnh/checkpoint/snapshot, bảng kết quả, Rules trước/sau và `working-tree.patch` của toàn bộ thay đổi chưa commit (kể cả file mới). Patch là bản sao để review/khôi phục trên nền `f690556`; **không apply lại lên working tree đang chứa chính các thay đổi này**. Không đóng gói token, mã test, `google-services.json`, cấu hình máy hoặc log thô.


- [Thiết kế, kết quả và giới hạn media](TV4_MEDIA_TESTS.md).
- [Hướng dẫn cloud demo có opt-in/checkpoint](TV4_CLOUD_DEMO.md).
- [Checkpoint PASS không có token/OTP](screenshots/tv4/media-cloud-result.txt).
- [Snapshot server chỉ đọc của đúng nhóm demo](screenshots/tv4/media-cloud-state.json).
- [Ảnh 4 tin cloud + lựa chọn ảnh local](screenshots/tv4/media-chat-cloud.png). Panel preview hồng là tệp local chưa gửi, không phải tin thứ 5.
- [Ảnh preview bản cuối](screenshots/tv4/media-ui-preview-final.png).

Build dev thông thường từ `android/`:

```powershell
.\gradlew.bat "-PchatappEmulator=false" :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug --no-daemon --no-configuration-cache --no-watch-fs --max-workers=2 --console=plain
```

Rules tests chạy tuần tự bằng Firebase CLI `14.22.0` trên JDK 21; CLI 16 dùng để deploy nhưng đòi Java 25 khi chạy Emulator. Không cài JDK/global CLI hoặc bật billing trong lần này.

## 6. Phần cần review/demonstration riêng

- Lỗi race sequence của suite 1–1 nền cần TV1/TV3 xử lý; không nới Rules hoặc sửa test nền để làm xanh.
- Full matrix quản lý nhóm bằng UI, hai thiết bị thật, mic thật và playback/external file viewer cần diễn tập trực tiếp. Cloud smoke hiện là GROUP với hai phiên SDK trên một emulator; DIRECT media có mock/Rules, chưa có live smoke riêng.
- Signed URL đã cấp có thể còn dùng trong 300 giây; không hứa revoke ngay byte/capability cũ. Chưa có antivirus/codec sniff phía server.
- Không cam kết outbox sau force-stop; retention/dọn cache/object mồ côi là quy trình khác, không tự xóa ở đây.
- Cần review các commit trên nhánh TV4 và tạo PR theo quy trình nhóm. Không sửa hoặc merge `develop` trong lần này.

Không còn thiếu đăng nhập/quyền/mã test để đạt phạm vi kiểm thử dev nêu trên. Có Cherry Assistant/AI hỗ trợ, làm tuần tự và không dùng tác vụ AI song song. Trác Quốc Khang cần hiểu và giải thích mã; giữ credit phần nền TV1–TV3.
