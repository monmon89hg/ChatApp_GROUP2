# Kiểm tra kết bạn và tin nhắn từ người lạ

Phần được AI hỗ trợ gồm lọc hội thoại theo danh bạ, thông báo và thao tác kết bạn, giao diện Việt–Anh, bản vá Rules và các bài kiểm tra. Khi nộp bài, nhóm cần ghi phạm vi này vào README hoặc báo cáo.

## Đồng bộ với thư mục firebase

Chạy một lần từ thư mục android trên nhánh có thay đổi này. Nếu Rules đã có friendRequests, kiểm tra diff trước để tránh áp dụng hai lần.

```powershell
git -C .. apply --check android/testing/friend-requests.patch
git -C .. apply android/testing/friend-requests.patch
git -C .. diff -- firebase/firestore.rules firebase/test/firestore.rules.test.js
```

Kiểm tra Rules trên emulator như CI. Cần Java và Node phù hợp với cấu hình của nhóm.

```powershell
Set-Location ..\firebase
npm ci
npx --yes firebase-tools@15.38.1 emulators:exec --only firestore --project demo-chatapp-tv1-rules --config firebase.json "node --test --test-concurrency=1 test/*.test.js"
```

Nếu test đạt, đối chiếu Rules của nhóm trên dev với file vừa sửa để tránh ghi đè thay đổi khác. Người có quyền triển khai chạy trong thư mục firebase.

```powershell
npx --yes firebase-tools@15.38.1 deploy --only firestore:rules --project chatapp-group-2-dev
```

Đưa cả file Rules và test đã áp dụng vào commit. File testing/tv2/firestore.rules chỉ dành cho emulator TV2, không triển khai lên dev.

## Kiểm tra bằng hai tài khoản thử A và B

1. Chọn hai tài khoản chưa có nhau trong danh bạ. A mở hồ sơ B mà chưa nhắn. B không thấy phòng trống trong mục người lạ.
2. A gửi một tin. B thấy một dòng Tin nhắn từ người lạ. Mở dòng này để đọc, trả lời, sau đó quay lại. Cả hai vẫn ở mục người lạ. Chat nhóm luôn ở danh sách chính.
3. A gửi lời mời từ hồ sơ B. B mở Danh bạ → Thông báo kết bạn. Thử từ chối, sau đó thử gửi lại và hủy từ phía A. Danh bạ hai bên chưa thay đổi.
4. A gửi lại, B bấm Kết bạn ngay trong danh sách lời mời. Kiểm tra cả hai danh bạ, hội thoại chuyển về màn hình chính và giữ nguyên nội dung.
5. Đổi ngôn ngữ, xoay màn hình, đăng xuất rồi đổi tài khoản. Kiểm tra tên người gửi, số lời mời và danh sách tin nhắn theo đúng tài khoản. Số trên dòng người lạ là số hội thoại đang hiển thị sau lọc, không phải số tin chưa đọc.

Dữ liệu cũ vẫn dùng contacts riêng từng tài khoản. Nếu một bên đã lưu bên kia từ trước, hãy gửi lời mời từ phía chưa lưu. Lời mời nằm ở users/{recipient}/friendRequests/{sender}. Chấp nhận tạo liên hệ còn thiếu ở máy nhận, ghi liên hệ cho người gửi và xóa lời mời trong cùng giao dịch. Chỉ gửi tin nhắn không tạo lời mời.

## Hủy kết bạn hai chiều

Sau khi đã áp dụng friend-requests.patch, đồng bộ bốn dòng Rules và test bổ sung từ thư mục android bằng các lệnh sau. Bản dev đã được cập nhật qua Console. Tránh triển khai toàn bộ file local khi chưa đối chiếu các phần khác.

```powershell
git -C .. apply --check android/testing/unfriend.patch
git -C .. apply android/testing/unfriend.patch
```

Kiểm tra bằng hai tài khoản thử trên emulator. Chọn Danh bạ → tên liên hệ → Hủy kết bạn. Bấm Giữ liên hệ để kiểm tra không có thay đổi, rồi mở lại hộp thoại và xác nhận bằng tài khoản thử. Kiểm tra hai danh bạ, mục Tin nhắn từ người lạ, lịch sử chat, nhóm chung và khả năng gửi lại lời mời. Giao dịch chỉ xóa hai bản ghi liên hệ và lời mời giữa hai UID. Mã, giao diện, Rules và kiểm thử hủy kết bạn có AI hỗ trợ.
