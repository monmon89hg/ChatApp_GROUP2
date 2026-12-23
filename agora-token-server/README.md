# Máy chủ cấp token Agora của ChatApp

Ứng dụng Android dùng Firestore để lưu trạng thái cuộc gọi 1–1. Máy chủ Node.js cấp token Agora sau khi kiểm tra phiên Firebase, hai người tham gia và phòng DIRECT. Âm thanh và hình ảnh truyền qua Agora.

## Chạy máy chủ trên máy phát triển

1. Cài Node.js tương thích các phụ thuộc, chạy `npm ci` trong `agora-token-server`.
2. Sao chép `.env.example` thành `.env` cục bộ, điền `AGORA_APP_ID` và `AGORA_APP_CERTIFICATE` cho cùng dự án. Cấu hình Firebase Admin bằng Application Default Credentials cho `chatapp-group-2-dev`. Lưu thông tin xác thực ở máy chủ. Không đưa tệp môi trường hay chứng thư vào Git, APK hoặc báo cáo.
3. Chạy `npm start`. Mặc định máy chủ nghe tại `127.0.0.1:3000`. Kiểm tra `GET /health`. Phản hồi thành công xác nhận tiến trình đang chạy. Để xác nhận cuộc gọi cần thử cả hai đầu.
4. Mở hai máy ảo trên cùng máy tính. Cài bản debug với cấu hình Firebase **dev** và danh sách số test của nhóm. Nếu không truyền URL riêng, debug dùng `http://10.0.2.2:3000/rtc/token`. Cho phép truy cập mạng cục bộ nếu Android yêu cầu. Âm thanh cần quyền micro, video cần thêm quyền camera.

## Cấu hình HTTPS cho điện thoại hoặc APK release

Đặt máy chủ sau proxy HTTPS do nhóm quản lý, chuyển tiếp `POST /rtc/token` cùng tiêu đề Authorization. Tắt ghi nhật ký token, thông tin xác thực và nội dung phản hồi. Cấu hình `chatappRtcTokenUrl` cho Gradle bằng URL thực tế của nhóm. Chỉ dùng máy chủ đáng tin cậy vì app sẽ gửi Firebase ID token đến đó.

Ví dụ dưới đây dùng URL mẫu không hoạt động. Thay URL trước khi chạy từ thư mục `android` và thiết lập `chatappTestPhones` theo hướng dẫn của nhóm.

```powershell
.\gradlew.bat "-PchatappRtcTokenUrl=https://rtc.example.invalid/rtc/token" :app:assembleRelease
```

- Địa chỉ cần có HTTPS, tên máy chủ và đường dẫn chính xác `/rtc/token`. Không chèn mật khẩu, tham số truy vấn, token hoặc phần sau dấu #. Cấu hình áp dụng cho cả debug và release.
- Release thiếu URL sẽ thông báo khi bấm gọi và không tạo cuộc gọi đi. Các chức năng chat vẫn dùng được. Việc ký APK là bước riêng của nhóm.
- Máy chủ cấp UID 1001 cho bên gọi, 1002 cho bên nhận và token 3.600 giây. Ứng dụng xin token mới khi SDK yêu cầu, kiểm tra tài khoản, kênh và phiên còn hoạt động trước khi gia hạn.
- Cuộc gọi chưa được trả lời quá 60 giây sẽ ẩn ở bên nhận. Nếu app bên gọi còn hoạt động, giao dịch hủy chỉ được phép khi trạng thái vẫn là RINGING. Nếu cả hai app đóng đột ngột, bản ghi cũ có thể còn trên Firestore. Không có tác vụ dọn dữ liệu trên máy chủ.

## Kiểm thử không dùng tài khoản thật

`npm test` chạy kiểm thử bộ xử lý token với Firebase Admin và Agora được mô phỏng. Không cần khóa để chạy kiểm thử này.

Để thử hai máy khách trên một máy ảo, chạy Firebase Auth và Firestore Emulator như README gốc. Từ thư mục `android` chạy lệnh sau. Tùy chọn `tv5Timeout` bật bài thử chờ hết chuông trong một phút.

```powershell
.\gradlew.bat -PchatappEmulator=true "-Pandroid.testInstrumentationRunnerArguments.class=vn.edu.hcmute.group2.chatapp.CallLifecycleEmulatorTest" "-Pandroid.testInstrumentationRunnerArguments.tv5Timeout=true" :app:connectedDebugAndroidTest
```

Trước khi demo, dùng hai tài khoản dev trên hai thiết bị để gọi thoại, video, từ chối, hủy, kết thúc và gọi lại. Kiểm tra nghe và nhìn được cả hai chiều, từ chối quyền, mất mạng, tắt máy chủ và khôi phục. Để xác nhận gia hạn thật cần theo dõi cuộc gọi qua thời điểm token hết hạn.
