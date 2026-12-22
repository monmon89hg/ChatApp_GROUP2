# TV2 · Tài khoản và danh bạ

Ảnh chụp bằng ứng dụng **ChatApp Local** trên Android 17 (API 37). Tất cả tài khoản trong ảnh chỉ dùng để kiểm thử với Firebase Auth và Firestore Emulator. Màn xác minh được chụp khi ô OTP còn trống.

| Đăng nhập | Xác minh | Sửa tên |
| --- | --- | --- |
| ![Đăng nhập](01-login.png) | ![Xác minh số thử nghiệm](02-verify.png) | ![Sửa tên hiển thị](03-edit.png) |

| Hồ sơ | Số chưa đăng ký | Tìm thấy người dùng |
| --- | --- | --- |
| ![Hồ sơ](04-profile.png) | ![Không tìm thấy](05-not-found.png) | ![Kết quả tra cứu](06-search.png) |

| Đã thêm | Danh bạ | Mở chat 1–1 |
| --- | --- | --- |
| ![Đã thêm liên hệ](07-added.png) | ![Danh bạ](08-contacts.png) | ![Mở hội thoại](09-direct.png) |

## Ảnh đại diện trên hai tài khoản

| Chủ tài khoản sau khi lưu | Tài khoản khác mở chi tiết liên hệ |
| --- | --- |
| <img src="10-avatar.png" width="280" alt="Ảnh mẫu trên hồ sơ của chủ tài khoản"> | <img src="11-peer-avatar.png" width="280" alt="Ảnh mẫu trên màn chi tiết của người xem"> |

Hai ảnh trên dùng giao diện tiếng Anh. Bài thử cục bộ mô phỏng dịch vụ lưu ảnh để chủ động tạo lỗi tải lên và tải về. Cách kiểm tra trực tuyến với Supabase dev nằm ở cuối trang.

## Demo khoảng hai phút

1. Đăng nhập bằng một số thử nghiệm. Cho thấy lỗi định dạng, thời gian chờ gửi lại và màn danh sách sau xác minh. Tránh để mã xuất hiện trong ảnh hoặc bản ghi.
2. Mở **Cá nhân → Sửa hồ sơ**. Thử tên trống, sửa tên hợp lệ, xoay máy và lưu. Trên **ChatApp dev**, chọn ảnh mẫu JPEG, PNG hoặc WebP tối đa 2 MiB rồi nhấn **Lưu thay đổi**. Mở lại hồ sơ để xem kết quả. Trên **ChatApp Local**, nút **Chỉ lưu tên** giữ nguyên ảnh đã lưu.
3. Trong **Danh bạ → Thêm người**, thử số của mình, số chưa có tài khoản rồi số thử nghiệm thứ hai. Mở chi tiết, thêm liên hệ và quay lại. Kiểm tra trạng thái đã thêm và tìm lại theo tên không dấu.
4. Chọn **Nhắn tin** để mở hội thoại riêng. Quay lại và mở lần nữa để kiểm tra ứng dụng dùng lại hội thoại. Không cần gửi tin trong lúc demo TV2.
5. Mở lại ứng dụng để kiểm tra khôi phục phiên. Đăng xuất, nhấn Back và đăng nhập tài khoản thứ hai. Xác nhận danh bạ một chiều và nội dung của tài khoản trước không hiện lại.

## Điểm cần giải thích khi vấn đáp

- **Xác thực và hồ sơ**. Firebase Phone Auth cung cấp UID. Khi khởi tạo phiên, một giao dịch Firestore kiểm tra và bổ sung hồ sơ công khai, bản ghi riêng và ánh xạ số nếu còn thiếu. Xoay máy không tạo tài khoản mới.
- **Tìm và thêm người**. Chuẩn hóa số về E.164 trước khi đọc đúng một tài liệu `phoneLookup`. Đường dẫn `users/{uid}/contacts/{peerUid}` giữ mỗi người một lần. Giao dịch thêm lại không đổi `addedAt`. Rules kiểm tra chủ sở hữu.
- **Điều hướng**. Từ liên hệ, TV2 chuyển `peerUid` vào `openDirect`. TV3 trả về `conversationId` để mở màn chat. Khi đăng xuất, ứng dụng chuyển sang đồ thị điều hướng đăng nhập.
- **Ảnh đại diện**. Ứng dụng gửi Firebase ID token đến `media-access` để xin URL tải lên. Sau khi Supabase nhận tệp, ứng dụng lưu tham chiếu `SUPABASE`, `avatars-private`, `users/{uid}/{fileId}` vào Firestore. Khi tải về, ứng dụng xin URL mới bằng `userId` và `fileId`. URL tạm và token không được ghi vào hồ sơ.

## Kiểm thử lại

Khởi động Firebase Emulator theo [README của dự án](../../../README.md#chạy-phần-tv2). Chạy từ thư mục `android` khi máy ảo đã sẵn sàng.

```powershell
.\gradlew.bat -PchatappEmulator=true :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat -PchatappEmulator=true :app:connectedDebugAndroidTest
```

Các bài thử giao diện dùng số giả riêng trên môi trường cục bộ. `AvatarProfileTest.localRetryAndOtherViewer` kiểm tra chọn ảnh, tạo lại màn hình, thử lại sau lỗi và đổi người xem trên API 29 trở lên. Chỉ khi truyền thêm `-Pandroid.testInstrumentationRunnerArguments.tv2Screens=true` mới ghi ảnh PNG vào thư mục nội bộ của ChatApp Local. Kiểm tra ảnh trước khi đưa vào báo cáo.

### Xoay màn hình và đổi phiên

`Tv2EmulatorFlowTest.chatAndSearchRestoreAcrossRotationAndClearOnSignOut` mở phòng từ danh sách, nhập nháp, xoay ngang và dọc rồi tìm một tin nhắn bằng từ khóa không dấu. Bài thử kiểm tra đúng phòng, nháp, truy vấn, kết quả và thao tác xóa nháp trước khi tạo lại màn hình.

Khi Android tạo lại Activity, ứng dụng chỉ khôi phục màn hình đã lưu nếu đồ thị điều hướng và UID còn khớp với Firebase Auth. Thử đưa app về nền, kết thúc phiên, mở lại và nhấn Back. Không được thấy phòng chat hay nội dung của tài khoản cũ. Sau khi đăng nhập bằng tài khoản khác, kiểm tra lại danh bạ, hồ sơ và tab đang chọn.

### Kiểm tra với Firebase và Supabase dev

Để demo thủ công, đăng nhập hai tài khoản thử nghiệm trên hai máy. Máy A đổi ảnh trong **Cá nhân**. Mở lại ứng dụng trên A, sau đó dùng máy B tìm số A trong **Danh bạ**, mở chi tiết, kiểm tra ảnh và đối chiếu với máy A. Chỉ dùng ảnh mẫu được phép chia sẻ.

Bài tự động `devProfileRoundTrip` trên API 29 trở lên cần một tài khoản test đã đăng nhập và được phép tạm đổi ảnh. Bài thử dùng PNG tự tạo, mô phỏng kết quả bộ chọn ảnh của hệ thống, kiểm tra dữ liệu trên máy chủ và mở lại màn hình hồ sơ. Khi kết thúc, bài thử khôi phục tham chiếu cũ nếu ảnh trên máy chủ vẫn là ảnh vừa tải lên. **Thời điểm `updatedAt` thay đổi và tệp PNG vẫn còn trong bucket dev**. Tránh sửa hồ sơ trong lúc chạy.

Tại thư mục `android`, dùng đúng cấu hình Firebase dev của nhóm trong [README](../../../README.md#chạy-phần-tv2). Ví dụ PowerShell dưới đây giả định `adb` có trong PATH và chỉ một máy ảo đang kết nối. Cài bằng `-r` để giữ phiên, mở ChatApp và đăng nhập trước khi chạy lệnh cuối.

```powershell
.\gradlew.bat "-PchatappEmulator=false" "-PchatappTestPhones=+16505550101,+16505550102" :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e tv2DevAvatar true -e class "vn.edu.hcmute.group2.chatapp.AvatarProfileTest#devProfileRoundTrip" vn.edu.hcmute.group2.chatapp.test/androidx.test.runner.AndroidJUnitRunner
```
