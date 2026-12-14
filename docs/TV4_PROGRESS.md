# TV4 — Tiến độ tạo và quản lý nhóm (WIP)

Phụ trách: Trác Quốc Khang (`qk236`). Nhánh: `feat/tv4-group-management`.

**Đây là bản đang triển khai để nhóm review, không phải xác nhận hoàn thành toàn bộ TV4. Không merge vào `develop` trước khi kiểm thử quyền nhóm.**

## Phần đã triển khai

- `GroupInput`, `GroupMembership` và `GroupRepository`: kiểm tra tên nhóm, UID, giới hạn 2–20 thành viên khi tạo, quy tắc chủ nhóm và chuyển quyền.
- `FirestoreGroupRepository`: tạo nhóm, đổi tên, thêm/xóa một thành viên, rời nhóm, chuyển quyền và theo dõi nhóm. Ghi bằng transaction, giữ nguyên counter/preview/metadata tin nhắn; không thay đổi DIRECT.
- `GroupViewModel` / `GroupFragment`: chọn từ danh bạ để tạo nhóm; thông tin nhóm và thao tác theo vai trò; xác nhận thao tác nhạy cảm, trạng thái tiến độ/lỗi và xử lý đổi phiên.
- Điều hướng tạo nhóm từ danh sách chat và mở thông tin nhóm từ màn chat dùng chung.
- Tài nguyên giao diện tiếng Việt/Anh.
- Sáu unit test mới trong `GroupInputTest`.

## Bằng chứng kiểm tra

Đã chuyển thay đổi lên bản `develop` tại commit nền `0e211cf` (gồm TV2 mới nhất tại thời điểm chuẩn bị nhánh). Không ghi đè thay đổi TV2.

Từ `android/`, đã chạy thành công:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon --no-configuration-cache --no-watch-fs --max-workers=2 --console=plain
```

- Build: `BUILD SUCCESSFUL`.
- Bộ unit test: **30 tests, 0 failures, 0 errors, 0 skipped**; trong đó **6 test mới của TV4**. Không nhận các test có sẵn là đóng góp mới của TV4.
- Bản trước khi ghép TV2 mới đã cài và mở được trên máy ảo; dừng ở màn thông báo thiếu cấu hình Firebase. Bản nhánh Git này mới kiểm tra build/unit test, chưa kiểm thử thiết bị end-to-end.

## Các điểm chưa hoàn thành / phối hợp TV1

- Cần `android/app/google-services.json` đúng Firebase dev của nhóm để đăng nhập cloud. Không đưa file cấu hình hoặc thông tin xác thực vào commit này.
- Rules dùng chung hiện chưa cho phép ghi nhóm / gửi tin GROUP. Không hạ quyền bảo mật hoặc deploy Rules trong nhánh này. Kiểm tra quyền ở client **không thay thế** Firebase Security Rules.
- Chưa có Emulator test phân quyền nhóm, test transaction đồng thời, chuyển chủ/rời nhóm, mất quyền, xoay màn hình, đổi tài khoản và chat nhóm trên hai thiết bị.
- Chưa bổ sung unit test đầy đủ cho các chuyển trạng thái `GroupMembership`; sáu test hiện tại chỉ là validation đầu vào.
- Supabase Storage / Edge Function `media-access`, upload/download ảnh, video, ghi âm, tệp và avatar nhóm **chưa triển khai / chưa nghiệm thu**.
- Chưa có ảnh demo nhóm thành công, chưa xác nhận đủ điều kiện merge.

## Khai báo AI và trách nhiệm review

Có sử dụng Cherry Assistant / AI để hỗ trợ triển khai mã nhóm, tích hợp điều hướng, tạo test validation, kiểm tra build và biên soạn ghi chú. Trác Quốc Khang cần đọc, hiểu và giải thích được mã trước khi đề nghị merge hoặc vấn đáp. Nhóm cần review hợp đồng dữ liệu, quyền, vòng đời listener và kết quả kiểm thử; không đánh dấu hoàn thành chỉ dựa vào mã do AI sinh.
