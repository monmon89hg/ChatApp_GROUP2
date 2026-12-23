# ChatApp · Tương tác trong hội thoại

Nhánh `feat/chat-social-upgrades` phát triển từ `develop` sau PR #33. Các tính năng dùng ứng dụng Android Java hiện tại, Firebase Auth, Firestore và dịch vụ media của nhóm.

## Thao tác trên Android

- Nhấn giữ bong bóng tin nhắn đã gửi để thả cảm xúc. Chọn lại cùng biểu tượng để bỏ. Chọn **Trả lời**, nhập văn bản rồi gửi. Chạm vào trích dẫn để tìm tin gốc. Bấm dấu × bên phải phần trích dẫn để hủy.
- Chỉ người gửi có thể **Thu hồi** sau khi xác nhận. Firestore xóa nội dung, tệp đính kèm khỏi bản ghi, cảm xúc và liên kết trả lời của tin đó. Nếu là tin cuối, phần xem trước được cập nhật cùng giao dịch. Thao tác này không xóa bản sao đã tải về, bản lưu trong bộ nhớ đệm hoặc tệp gốc trong Supabase Storage.
- Trong menu **ⓘ** trên thanh tiêu đề của cuộc trò chuyện, **Ảnh, video và tệp** tải theo trang 30 mục, gồm cả ghi âm. Chọn một mục để mở bằng bộ xem sẵn có. Hội thoại trực tiếp có **Lịch sử cuộc gọi** với tối đa 30 cuộc gần nhất. Chọn cuộc gọi và xác nhận gọi lại cùng loại. Cần cấu hình Agora hợp lệ để kết nối.
- **Ghim** đưa cuộc trò chuyện lên đầu danh sách đang tải. **Hình nền trò chuyện** có 5 lựa chọn màu theo chế độ sáng và tối. Hai lựa chọn này lưu riêng theo UID trên thiết bị.
- Trong **Danh bạ**, chạm biểu tượng QR. Người khác quét để mở hồ sơ rồi xác nhận thêm bạn. Mã chỉ chứa UID với tiền tố `chatapp:contact:v1:`. Không tự mở đường dẫn, tự thêm bạn hoặc đưa số điện thoại vào mã.
- Trong **Tin nhắn → ⋮ → Thông báo tin nhắn**, từng tài khoản chủ động bật hoặc tắt đăng ký trên thiết bị. Android 13 trở lên cần cấp quyền. Bản Local không dùng FCM.

## Hợp đồng đồng bộ

- `conversations/{cid}/messages/{mid}` hỗ trợ `replyTo` là ID tin cùng phòng, `reactions` là bản đồ UID → biểu tượng và `recalled` là cờ thu hồi. Tin được thu hồi giữ nguyên thứ tự và người gửi, có kiểu TEXT, text và attachment bằng null. Không lưu bản sao nội dung trích dẫn. Hàng đợi Room nâng từ 1 lên 2 bằng ALTER TABLE, bổ sung replyTo không bắt buộc.
- `conversations/{cid}/signals/{uid}` lưu readSequence tăng dần và typingAt theo thời gian máy chủ. Chỉ thành viên hiện tại được đọc. Mỗi người chỉ ghi bản của mình. Khi ngừng gõ, trạng thái bị xóa sau 3 giây, bên kia bỏ qua trạng thái quá 6 giây. Đã xem dựa trên vị trí hiển thị khi màn hình hội thoại hoạt động.
- `presence/{uid}` lưu active và lastSeen. Ứng dụng đang mở cập nhật mỗi phút. Sau 2 phút thiếu cập nhật, bên xem chuyển sang lần hoạt động cuối. Trạng thái mang tính ước lượng, phụ thuộc mạng, đồng hồ và thiết bị cập nhật gần nhất. Người dùng đã xác thực biết UID có thể đọc từng bản ghi. Không lưu tọa độ, số điện thoại hoặc nội dung đang gõ.
- `users/{uid}/pushDevices/{installation}` lưu token FCM riêng cho thiết bị. Ứng dụng chỉ ghi hoặc xóa đăng ký của chính tài khoản đang đăng nhập. Dịch vụ máy chủ đọc bằng Firebase Admin.

## Trước khi chạy trực tuyến

1. TV1 rà soát thay đổi trong `firebase/firestore.rules` và `firebase/firestore.indexes.json`. Từ thư mục firebase, quản trị viên chọn đúng dự án dev, kiểm tra các index hiện có và triển khai rules cùng indexes. Giữ các index đang được nhóm dùng. Chờ index báo Ready rồi mới thử thư viện, lịch sử gọi và thông báo. Bản Android mới có thể bị từ chối quyền đồng bộ nếu máy chủ còn dùng rules cũ.
2. Máy chủ Node đang cấp token Agora có thể dùng Firebase Admin đã cấu hình. Kiểm tra quyền đọc Firestore và gửi FCM. Đặt `CHAT_PUSH_ENABLED=true` trong môi trường của **một** tiến trình máy chủ và khởi động lại. Để tắt, bỏ biến môi trường rồi khởi động lại. Không đưa thông tin xác thực máy chủ vào Android hay Git.
3. Bộ lắng nghe truy vấn collection group messages theo createdAt. Nó chỉ xử lý tin mới khi tiến trình đang chạy, loại người gửi và đối chiếu lại thành viên. FCM gửi dữ liệu chung để Android xác nhận UID, không kèm nội dung tin. Chạm thông báo mở ứng dụng. Tiến trình ngủ hoặc mất kết nối lâu có thể bỏ lỡ thông báo. Firestore vẫn lưu lịch sử. Theo dõi số lượt đọc và ghi trên dự án dev.
4. Dùng hai máy đăng nhập tài khoản thử khác nhau. Bật thông báo trên máy nhận, đưa app xuống nền, gửi từ máy còn lại. Kiểm tra máy nhận, tắt thông báo, đổi tài khoản và kiểm tra lại. Kiểm tra thu hồi khi có trích dẫn, ghim sau mở lại, xoay màn hình khi đang trả lời, lịch sử và gọi lại cả hai chiều. Xác nhận QR trên hai máy có camera và âm thanh thực tế qua Agora.

## Kiểm thử cục bộ

- Android từ thư mục android chạy `gradlew.bat -PchatappEmulator=true :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.
- Firebase từ thư mục firebase chạy `firebase emulators:exec --only firestore --project demo-chatapp-tv1-rules "node --test --test-concurrency=1 test/*.test.js"`. Cần cài phụ thuộc Node trước khi chạy.
- Android instrumentation dùng cấu hình `firebase/firebase.tv2-flow.json` với dự án `demo-chatapp-group2`, Auth 19099 và Firestore 18080. Dùng bản .local và bộ kiểm thử tương ứng. Chạy ChatConcurrentSendEmulatorTest và SocialFlowTest.
- Máy chủ từ thư mục agora-token-server chạy `npm test`. Kiểm thử thông báo dùng FCM mô phỏng.

## Kiểm tra Firebase dev trên Android

Chạy khi đã có phiên đăng nhập của tài khoản thử thuộc danh sách cục bộ trên máy. Để kiểm tra đủ các mục, dùng tài khoản có avatar, một phòng trực tiếp có tin và một nhóm trong 20 hội thoại gần nhất. Bộ kiểm tra không nhập OTP, không gửi tin và không yêu cầu khóa quản trị. Chỉ bật với dự án `chatapp-group-2-dev`. Trong thư mục `android`, chọn một thiết bị chạy thử và dùng bản debug trực tuyến.

```cmd
gradlew.bat :app:installDebug :app:installDebugAndroidTest
adb shell am instrument -w -r -e checkDev true -e class vn.edu.hcmute.group2.chatapp.DevReadinessTest vn.edu.hcmute.group2.chatapp.test/androidx.test.runner.AndroidJUnitRunner
```

| Dấu hiệu khi kiểm tra | Việc cần đối chiếu |
| --- | --- |
| `PERMISSION_DENIED` trong `presencePermission` hoặc `typingAndReadReceiptsPermission` | TV1 đối chiếu quy tắc của `presence/{uid}` và `conversations/{cid}/signals/{uid}` với nhánh này. |
| `FAILED_PRECONDITION` yêu cầu chỉ mục trong `sharedMediaIndex` | Kiểm tra chỉ mục `messages` theo `type ASC, sequence DESC`. |
| Cùng lỗi ở `incomingCallIndex` hoặc `outgoingCallIndex` | Kiểm tra hai chỉ mục `calls` theo `calleeUid` hoặc `callerUid` tăng dần, `conversationId ASC, createdAt DESC`. |
| Bài avatar hoặc nhóm bị bỏ qua | Kiểm tra dữ liệu mẫu của tài khoản. Mã kết quả `-4` là bỏ qua do thiếu điều kiện. |

Sau khi TV1 triển khai và các chỉ mục sẵn sàng, chạy lại bộ trên. Kiểm tra truy vấn đọc không thay cho thử gửi, gọi và nhận thông báo giữa hai thiết bị. Dùng Firebase Emulator để thử ghi, sửa và thu hồi trước khi thử trên tài khoản dev của nhóm.
