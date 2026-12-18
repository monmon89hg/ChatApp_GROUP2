# TV4 — Kết quả kiểm thử tạo và chat nhóm

Phụ trách: Trác Quốc Khang (`qk236`). Nhánh: `feat/tv4-group-management`.

Báo cáo này giữ **bằng chứng lịch sử của phần nhóm và tin nhắn TEXT**. Mỗi kết quả bên dưới nêu rõ môi trường và phạm vi bằng chứng.

> **Cập nhật 18/12/2026:** Đã hoàn thiện working tree nhóm/media, build/lint và 88 unit tests đạt; publish Rules dev giữ TV5; smoke test media GROUP trên cloud tạo mới và resume đều đạt, 4 tin/nextSequence=5. Không xóa dữ liệu có sẵn/bật billing. Các giới hạn và regression 1–1 vẫn được ghi rõ. Xem [bàn giao hiện tại](TV4_HANDOFF.md) và [bằng chứng media mới](TV4_MEDIA_TESTS.md). Các số 55 test/lệnh không-deploy bên dưới mô tả lần kiểm thử TEXT trước, không phải trạng thái mới.

## 1. Đồng bộ theo lưu ý TV1

- Đã đồng bộ `develop` đến `3c201e0`, gồm phần avatar/media-access của TV1.
- Đã merge nhánh `feat/tv1-group-security-rules` tại `67efe6e`; các lần merge không có xung đột.
- Kiểm tra lại commit remote và trạng thái xung đột trước khi push; giữ lịch sử đã công bố, không force-push.
- Tạo document GROUP với đúng **hai UID: chủ nhóm và một thành viên**, cả hai có hồ sơ `users`.
- Thêm các thành viên còn lại lần lượt bằng `addMember`, tối đa 20 người tính cả chủ nhóm.
- Nếu thêm lỗi giữa chừng, giữ nhóm và danh sách chưa xác nhận; thử lại phần chờ với cùng ID, tránh tạo nhóm trùng.
- Quyền chủ/thành viên tuân theo Rules TV1: chủ quản lý tên/thành viên/chuyển quyền; thành viên thường được tự rời; chủ cần chuyển quyền trước khi rời.

## 2. Phần triển khai và mức kiểm chứng

| Nội dung | Bằng chứng |
| --- | --- |
| Tạo nhóm hai người, đọc nhóm từ tài khoản thành viên | Android SDK trên Firebase dev |
| Hai tài khoản gửi tin TEXT, sequence 1 và 2 | Android SDK trên Firebase dev |
| Retry tạo nhóm giữ ID, retry gửi tin không trùng | Android SDK trên Firebase dev |
| Tạo nhóm nhiều bước, thêm tuần tự và giữ phần chờ khi lỗi | JUnit coordinator và transaction/Rules test trên Emulator |
| Checkpoint qua saved state, callback cũ/đổi phiên, giới hạn 20 người | JUnit coordinator/validation |
| Vai trò, idempotence, rời nhóm và chuyển quyền | JUnit membership và Rules Emulator |
| Giao diện tạo/quản lý nhóm, mở nhóm từ màn chat dùng chung | Build/lint; ảnh danh sách hội thoại trên máy ảo |

`GroupCreationState` giữ ID, yêu cầu khởi tạo và danh sách chờ trước request. `GroupCreationCoordinator` đợi xác nhận từng bước; lỗi dừng tại bước đó. Màn hình có tiến độ, người chưa thêm, thử lại và mở nhóm hiện có.

Repository `createGroup(id, title, memberIds)` nhận ID ổn định; nhóm đã tồn tại chỉ được dùng lại khi phù hợp yêu cầu tạo, không ghi đè timestamp/preview/thành viên hiện tại. `addMember` có tối đa **2 lần retry / 3 lần thử tổng cộng** khi server xác nhận membership đã thay đổi và actor vẫn có quyền; không retry vô hạn lỗi quyền thật. Client validation không thay thế Security Rules.

## 3. Kết quả kiểm thử

| Kiểm tra | Kết quả đã chạy |
| --- | --- |
| Android build `:app:assembleDebug` | `BUILD SUCCESSFUL` |
| Android lint `:app:lintDebug` | Task thành công |
| Android unit tests | **55/55 đạt**, 0 failures/errors/skipped |
| Rules nhóm TV1 `group.rules.test.js` | **12/12 đạt** |
| Luồng nhóm TV4 `group.flow.rules.test.js` | **6/6 đạt** |
| Smoke test Android SDK trên Firebase dev | **1/1 đạt** |
| Test core avatar/media-access của TV1 đồng bộ vào nhánh | **7/7 đạt** |

Trong 55 unit test, TV4 có `GroupInputTest` 8, `GroupCreationCoordinatorTest` 14 và `GroupMembershipTest` 9; 24 test còn lại là các suite nền của nhóm. Không nhận code/test TV1–TV3 đồng bộ vào nhánh là đóng góp mới của TV4.

### Theo dõi regression riêng theo lưu ý TV1

Suite có sẵn `firebase/test/firestore.rules.test.js` chạy trên Emulator có **38 đạt, 1 lỗi**, tại ca hai người mở/gửi đồng thời với sequence duy nhất. Ca này được giữ nguyên và theo dõi riêng với TV1/TV3; kết quả test nhóm ở trên không chứng minh regression 1–1 này đã được giải quyết.

## 4. Bằng chứng Firebase dev

- Project: `chatapp-group-2-dev`.
- Nhóm: **DEMO TV4 Khang 1215-170429**.
- Document ID: `group_043d3501-40c6-4325-ae48-c8a8c2970891`.
- Thành viên: **2**; tin nhắn: **2**; `nextSequence`: **3**.
- Retry tạo nhóm và gửi lại cùng message ID: **PASS**, không tăng số nhóm/tin nhắn.
- Hai phiên Firebase Auth trên **cùng một Android Emulator**. Đây là smoke test SDK, không phải demo hai thiết bị vật lý hoặc kiểm thử đầy đủ mọi thao tác UI.
- Phạm vi smoke test: nhóm hai người và TEXT. Kết quả này không đại diện cho các ca multimedia hoặc nhóm nhiều người trên Firebase dev.

Xem [ảnh và kết quả test TV4](screenshots/tv4/README.md).

## 5. Lệnh kiểm tra và bảo vệ cấu hình

Từ `android/`:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --no-daemon --no-configuration-cache --no-watch-fs --max-workers=2 --console=plain
.\gradlew.bat "-PchatappEmulator=false" "-PchatappTestPhones=+16505550101,+16505550102" :app:assembleDebug :app:testDebugUnitTest --no-daemon --no-configuration-cache --no-watch-fs --max-workers=2 --console=plain
```

Từ `firebase/`, chạy từng suite riêng để tránh các test environment đồng thời xóa dữ liệu thử của nhau:

```powershell
bun install --no-save
bun x --bun firebase-tools emulators:exec --only firestore --project demo-chatapp-tv1-rules --config firebase.json "bun test test/group.rules.test.js"
bun x --bun firebase-tools emulators:exec --only firestore --project demo-chatapp-tv1-rules --config firebase.json "bun test test/group.flow.rules.test.js"
bun x --bun firebase-tools emulators:exec --only firestore --project demo-chatapp-tv1-rules --config firebase.json "bun test test/firestore.rules.test.js"
```

Smoke test cloud được opt-in ở máy kiểm thử; OTP truyền bằng tham số chạy, không ghi vào source/repo. `google-services.json` đã được kiểm tra đúng project/package và đặt ở `android/app/`, được Git bỏ qua. Không đưa token, khóa quản trị, cấu hình máy, APK hoặc log thô vào commit bằng chứng. Không deploy Rules, sửa IAM, bật billing hay sửa/xóa nhóm có sẵn trong lần test; chỉ tạo nhóm demo nêu trên và hai tin thử.

## 6. Khai báo AI và review

Có sử dụng Cherry Assistant / AI hỗ trợ code nhóm, điều hướng, test validation/coordinator/membership, kiểm tra build/lint, chạy Emulator, smoke test SDK và biên soạn bằng chứng. Trác Quốc Khang cần hiểu và giải thích được mã khi review/vấn đáp. Nhánh TV4 được cập nhật để nhóm review; việc đưa vào `develop` theo quy trình PR của nhóm.
