# TV4 — Tích hợp develop/TV5 trước khi tạo PR

Nhánh làm việc: `feat/tv4-group-management`. Bản TV4 trước tích hợp: `cf450e2`. Snapshot develop nhận vào: **`81bae07`** (PR TV5 #22).

Người dùng đã chọn xử lý xung đột trước khi tạo PR. Chỉ gộp develop **vào TV4**, không merge TV4 vào develop, không rebase/force-push, không triển khai cloud trong bước tích hợp này.

## 1. Bốn xung đột đã xử lý

| File | Cách giữ cả hai phân hệ |
| --- | --- |
| `AndroidManifest.xml` | Giữ private media viewer/FileProvider và quyền mạng TV4; thêm quyền camera/audio/Wi-Fi và AppLocalesMetadataHolderService từ TV5. MainActivity chỉ khai báo một lần. |
| `ChatApplication.java` | Giữ media storage, outbox và validated-network wakeup; đồng thời khởi tạo và cung cấp call repository TV5. |
| `ChatFragment.java` | Giữ group-info/title/menu và media controller; voice/video chỉ hiện/bật trong DIRECT có peer hợp lệ, không hiện trong GROUP. |
| `firebase/firestore.rules` | Giữ source TV4 đã publish có media; xác nhận block call signaling và group security khớp develop. Không nới quyền hoặc publish lại. |

Rules vẫn có SHA-256 **`006f2f62ae33695a6ecd0619134279595dd20d97dc5be1a15b8385ff3a5a2eb7`**, giống bản dev đã kiểm chứng trước. Token server, ngôn ngữ, Agora và các file TV5 không xung đột được giữ từ develop, không nhận là đóng góp mới của TV4.

## 2. Sửa tối thiểu để lint bản ghép đạt

Lint lần đầu phát hiện 3 errors từ resource TV5:

- `dialog_active_call.xml`: đổi `android:tint` sang `app:tint`, khai báo namespace app.
- Khóa `call_Witing_peer` trong bản Việt lệch với `call_Waiting_peer` trong bản Anh: sửa tên Việt cho khớp, không thay logic gọi.
- Chuẩn hóa một dòng trắng dư ở EOF `values/strings.xml` để `git diff --check` đạt.

Không tắt lint, không dùng suppression/baseline để che lỗi.

## 3. Kết quả chạy lại trên working tree đã ghép

| Kiểm tra | Kết quả |
| --- | --- |
| `assembleDebug`, `assembleDebugAndroidTest` | Thành công |
| `testDebugUnitTest` | **88/88 pass**, 0 failures/errors/skips |
| `lintDebug` | Thành công, **0 errors / 58 warnings** |
| Android instrumentation | **25 pass / 1 skip / 0 fail**, tổng 26 ca |
| UI opt-in GROUP: preview/cancel, 4 tin cloud, group info, ẩn call actions | **1/1 pass** |
| Backend avatar/media mock | **76/76 pass** |
| Rules media Emulator | **72/72 pass** |
| Rules nhóm + flow Emulator | **12/12 + 6/6 pass** |
| Rules TV5 compatibility Emulator | **19/19 pass** |
| Suite nền chat 1–1 | **38 pass / 1 fail** ở ca gửi đồng thời, giữ nguyên lỗi đã biết |

Hai instrumentation guards mới xác nhận application có cả media/outbox và call repository, manifest giữ viewer/provider private, quyền và service locale. UI test xác nhận GROUP vẫn có menu quản lý nhóm và không có voice/video actions. Không mở camera/mic, không bắt đầu cuộc gọi.

58 warnings bao gồm resource/UI/dependency nền và phần TV5; không tuyên bố zero-warning hay toàn repo xanh. Các suite chạy tuần tự, không dùng tác vụ AI song song.

## 4. Cloud và giới hạn bằng chứng

- Cloud media tạo mới/resume, download đúng byte và kiểm tra membership là bằng chứng của **`cf450e2`**, ghi tại [bàn giao trước tích hợp](TV4_HANDOFF.md) và [checkpoint](screenshots/tv4/media-cloud-result.txt).
- **Không chạy lại cloud upload/remove/rejoin sau tích hợp.** Test UI mới chỉ đọc/render 4 tin của nhóm demo có sẵn `group_f0040f6e-faa3-4395-81d2-f77d873fb7ca` và chuẩn bị/hủy một ảnh local, không enqueue/send.
- Không thay Firebase/Supabase Rules, bucket, secret, IAM hoặc billing. Không xóa dữ liệu có sẵn hoặc wipe/uninstall/clear app data.
- Chưa chạy Agora token server, gọi thoại/video thật, camera/mic thật hoặc hai thiết bị. Việc build SDK/guard signaling không chứng minh những ca đó hoạt động end-to-end.
- Lỗi chat 1–1 nền cần TV1/TV3 review riêng; không sửa test nền để làm xanh.

## 5. APK bản tích hợp

- Source output: `android/app/build/outputs/apk/debug/app-debug.apk`.
- SHA-256: **`6b22f17fcbb6c3b6ab7050f2863efee1d60088f9a114f237a78a4ed0f3bc3674`**.
- Kích thước: **258.022.813 byte (~246 MiB)**, tăng do giữ full Agora SDK của develop.
- Debug dev build, không phải bản release production; không có cấu hình số test trong APK.
- APK/ZIP 14 MB đã bàn giao trước là snapshot TV4 **trước tích hợp**, không đại diện cho bản có TV5 này. Không ghi đè hoặc xóa gói cũ.

## 6. Review PR

Base phải là `develop`, head phải là `feat/tv4-group-management`. Giữ lịch sử bằng merge commit. PR cần ghi rõ 4 resolutions, hai lint fixes, bảng kết quả, lỗi nền và giới hạn cloud/Agora.

Không tự merge hoặc bật auto-merge. Nhóm cần review, đặc biệt TV1 về Rules và TV5 về call/menu/language. Không yêu cầu Copilot hoặc tác vụ AI review song song.
