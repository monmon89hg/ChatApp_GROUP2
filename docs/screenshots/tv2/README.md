# TV2 · Tài khoản và danh bạ

Ảnh chụp bằng ứng dụng **ChatApp Local** trên Android 17 (API 37), giao diện tiếng Việt. Hai tài khoản trong ảnh chỉ dùng để kiểm thử với Firebase Auth và Firestore Emulator. Màn xác minh được chụp khi ô OTP còn trống.

| Đăng nhập | Xác minh | Sửa tên |
| --- | --- | --- |
| ![Đăng nhập](01-login.png) | ![Xác minh số thử nghiệm](02-verify.png) | ![Sửa tên hiển thị](03-edit.png) |

| Hồ sơ | Số chưa đăng ký | Tìm thấy người dùng |
| --- | --- | --- |
| ![Hồ sơ](04-profile.png) | ![Không tìm thấy](05-not-found.png) | ![Kết quả tra cứu](06-search.png) |

| Đã thêm | Danh bạ | Mở chat 1–1 |
| --- | --- | --- |
| ![Đã thêm liên hệ](07-added.png) | ![Danh bạ](08-contacts.png) | ![Mở hội thoại](09-direct.png) |

## Demo khoảng hai phút

1. Đăng nhập bằng một số thử nghiệm. Cho thấy lỗi định dạng, thời gian chờ gửi lại và màn danh sách sau xác minh. Tránh để mã xuất hiện trong ảnh hoặc bản ghi.
2. Mở **Cá nhân → Sửa hồ sơ**. Thử tên trống, sửa tên hợp lệ, xoay máy và lưu. Khi chỉ xem thử ảnh, nút **Chỉ lưu tên** cập nhật tên mà không ghi ảnh lên mạng.
3. Trong **Danh bạ → Thêm người**, thử số của mình, số chưa có tài khoản rồi số thử nghiệm thứ hai. Mở chi tiết, thêm liên hệ và quay lại. Kiểm tra trạng thái đã thêm và tìm lại theo tên không dấu.
4. Chọn **Nhắn tin** để mở hội thoại riêng. Quay lại và mở lần nữa để kiểm tra ứng dụng dùng lại hội thoại. Không cần gửi tin trong lúc demo TV2.
5. Mở lại ứng dụng để kiểm tra khôi phục phiên. Đăng xuất, nhấn Back và đăng nhập tài khoản thứ hai. Xác nhận danh bạ một chiều và nội dung của tài khoản trước không hiện lại.

## Điểm cần giải thích khi vấn đáp

- **Xác thực và hồ sơ**. Firebase Phone Auth cung cấp UID. Khi khởi tạo phiên, một giao dịch Firestore kiểm tra và bổ sung hồ sơ công khai, bản ghi riêng và ánh xạ số nếu còn thiếu. Xoay máy không tạo tài khoản mới.
- **Tìm và thêm người**. Chuẩn hóa số về E.164 trước khi đọc đúng một tài liệu `phoneLookup`. Đường dẫn `users/{uid}/contacts/{peerUid}` giữ mỗi người một lần. Giao dịch thêm lại không đổi `addedAt`. Rules kiểm tra chủ sở hữu.
- **Điều hướng**. Từ liên hệ, TV2 chuyển `peerUid` vào `openDirect`. TV3 trả về `conversationId` để mở màn chat. Khi đăng xuất, ứng dụng chuyển sang đồ thị điều hướng đăng nhập.
- **Ảnh đại diện**. TV2 kiểm tra loại và dung lượng ảnh, hiển thị bản xem trước. Việc đồng bộ cần TV1 và TV4 cung cấp dịch vụ lưu trữ riêng tư và quyền đọc ảnh.

## Kiểm thử lại

Khởi động Firebase Emulator theo [README của dự án](../../../README.md#chạy-phần-tv2). Chạy từ thư mục `android` khi máy ảo đã sẵn sàng.

```powershell
.\gradlew.bat -PchatappEmulator=true :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat -PchatappEmulator=true "-Pandroid.testInstrumentationRunnerArguments.class=vn.edu.hcmute.group2.chatapp.Tv2EmulatorFlowTest" :app:connectedDebugAndroidTest
```

Bài test Android dùng hai số giả riêng trên môi trường cục bộ. Chỉ khi truyền thêm `-Pandroid.testInstrumentationRunnerArguments.tv2Screens=true` mới ghi ảnh PNG vào thư mục nội bộ của ChatApp Local. Kiểm tra ảnh trước khi đưa vào báo cáo.
