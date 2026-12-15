# TV4 — Tạo và quản lý nhóm (WIP)

Phụ trách: Trác Quốc Khang (`qk236`). Nhánh: `feat/tv4-group-management`.

**Bản đang làm để review; không tuyên bố đã hoàn thành TV4 hoặc sẵn sàng merge.**

## Đồng bộ nhánh và hợp đồng

- Đã lấy `develop` đến `3c201e0`, gồm phần avatar/media-access mới của TV1.
- Đã merge `feat/tv1-group-security-rules` tại `67efe6e` vào nhánh TV4. Không có xung đột; giữ lịch sử commit đã push, không rebase/force-push và không sửa `main`/`develop`.
- Rules và hợp đồng dữ liệu của TV1 quy định: tạo document GROUP với đúng hai UID (chủ + một người), rồi thêm từng người bằng thao tác riêng; tối đa 20 thành viên.
- Không deploy Rules, sửa IAM, bật billing hoặc ghi dữ liệu trên Firebase dev trong quá trình này.

## Code nhóm

- Repository nhóm, model membership, UI tạo/quản lý nhóm và điều hướng dùng chung đã có từ commit `2f2c2b0`.
- Đã điều chỉnh luồng tạo nhóm: `GroupCreationState` giữ ID trước request; `GroupCreationCoordinator` tạo đúng hai người rồi thêm những người còn lại tuần tự; checkpoint số người đã xác nhận và danh sách chưa thêm.
- Lỗi giữa chừng giữ nhóm đã tạo; nút thử lại chỉ tiếp tục danh sách chưa xác nhận, không tạo nhóm mới. Có nút mở nhóm đang tồn tại, danh sách người chưa thêm và tiến độ; checkpoint lưu bằng `SavedStateHandle` qua xoay/khôi phục saved state. Không cam kết hàng đợi bền qua mọi trường hợp force-stop.
- Repository có overload `createGroup(id, title, members)` để retry cùng ID. Khi nhóm đã tồn tại, kiểm tra đúng type/người tạo/chủ/tên và thành viên khởi tạo, không ghi đè timestamp, preview hoặc danh sách hiện tại.
- `addMember` dùng transaction với snapshot membership bất biến. Retry tối đa 2 lượt (3 lần thử tổng cộng), khớp code Android và helper test JavaScript, chỉ khi có bằng chứng trạng thái thành viên trên server đã thay đổi, actor vẫn là chủ/thành viên và thao tác còn hợp lệ. Không lặp vô hạn hoặc né lỗi quyền thật.
- Callback cũ/đổi phiên bị vô hiệu hóa; không chạy upload/UI bên trong callback transaction.
- Client kiểm tra quyền không thay thế Firebase Security Rules.

## Kiểm thử Emulator đã chạy

Các test sử dụng Firestore Emulator `127.0.0.1:18081` với project demo, không kết nối Firebase dev.

- `firebase/test/group.rules.test.js` (của TV1): **12/12 đạt**.
- `firebase/test/group.flow.rules.test.js` (TV4): **6/6 đạt** ở lần chạy cuối. Bao gồm tạo đúng hai người/thêm tuần tự; lỗi giữa chừng và tiếp tục; mất phản hồi tạo/retry cùng ID; thêm lại idempotent; thêm đồng thời có guarded contention retry; mất quyền chủ bị chặn.
- Ghi nhận lần chạy đầu helper dùng transaction SDK thuần có **5 đạt, 1 lỗi** ở thêm đồng thời (`PERMISSION_DENIED`). Sau khi bổ sung re-read server và bounded retry cho membership contention, suite đạt 6/6; Rules không thay đổi. Đây là kiểm thử wire operation và policy bằng JavaScript, **không phải instrumentation test trực tiếp Repository/UI Android**. Logic coordinator/membership/guard Java có JUnit riêng.
- `firebase/test/firestore.rules.test.js` (suite có sẵn): **38 đạt, 1 lỗi**, tại ca hai người mở/gửi đồng thời với sequence duy nhất. Giữ nguyên ca regression và ghi rõ kết quả; không nhận là đã sửa lỗi cũ.

Lệnh chạy riêng từng suite để tránh các test environment đồng thời xóa dữ liệu của nhau:

```powershell
cd firebase
bun install --no-save
bun x --bun firebase-tools emulators:exec --only firestore --project demo-chatapp-tv1-rules --config firebase.json "bun test test/group.rules.test.js"
bun x --bun firebase-tools emulators:exec --only firestore --project demo-chatapp-tv1-rules --config firebase.json "bun test test/group.flow.rules.test.js"
bun x --bun firebase-tools emulators:exec --only firestore --project demo-chatapp-tv1-rules --config firebase.json "bun test test/firestore.rules.test.js"
```

Các dòng `PERMISSION_DENIED` ở test cố tình gửi request không hợp lệ là bình thường nếu test đó đạt. Không được dùng chúng để bỏ qua một test thực sự fail.

## Kiểm tra Android và phần đồng bộ

Đã chạy bản sau điều chỉnh từ `android/`:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --no-daemon --no-configuration-cache --no-watch-fs --max-workers=2 --console=plain
```

- Kết quả: **BUILD SUCCESSFUL**, APK debug được tạo; lint task thành công (không tuyên bố không còn warning).
- **55 unit test đạt, 0 failure/error/skipped**: `GroupInputTest` 8, `GroupCreationCoordinatorTest` 14, `GroupMembershipTest` 9; các suite có sẵn 24. TV4 có 31 group test ở bản này, tăng 25 so với 6 group test ở commit trước.
- Coordinator tests kiểm tra exact-two + thứ tự thêm, lỗi giữa chừng/retry chỉ pending, mất ACK tạo/thêm, khôi phục checkpoint, callback cũ/đổi phiên, giới hạn 20 người và checkpoint bất hợp lệ. Membership tests kiểm tra role/capacity/idempotence/owner-transfer và retry guard.
- `supabase/functions/media-access/core.test.mjs` của TV1 đồng bộ vào nhánh: **7/7 đạt**; không nhận là test mới của TV4.
- Chưa chạy instrumentation/UI trên thiết bị hoặc test Firebase dev thực tế cho bản sau sửa.

## Việc còn lại

- Chạy instrumentation/kiểm thử UI thật trên hai thiết bị, xoay/đổi tài khoản và khôi phục tiến độ; chưa có bằng chứng end-to-end cho phần này.
- Phối hợp TV1/TV3 về test gửi đồng thời cũ còn lỗi; kiểm chứng guarded add recovery bằng Android SDK trên Emulator/dev, không chỉ JUnit và JavaScript. Không hạ quyền Rules để né lỗi.
- Cần `android/app/google-services.json` đúng Firebase dev của nhóm để đăng nhập cloud. Không commit file cấu hình hoặc thông tin xác thực.
- Supabase/Edge Function đã có phần avatar trong nhánh đồng bộ; phần chat media (ảnh/video/ghi âm/tệp), quyền upload/download và avatar nhóm chưa hoàn thành.
- Chưa mở PR hoặc merge vào `develop` trong bước này.

## Khai báo AI

Có sử dụng Cherry Assistant / AI hỗ trợ triển khai code nhóm, tích hợp điều hướng, kiểm thử validation/điều phối tạo nhóm, kiểm tra build, chạy Emulator và ghi chú. Trác Quốc Khang cần hiểu và giải thích được mã trước khi review/merge/vấn đáp. Không nhận các test hoặc code TV1/TV2/TV3 đồng bộ vào nhánh là đóng góp mới của TV4.
