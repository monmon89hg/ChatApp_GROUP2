# TV4 — Bằng chứng kiểm thử nhóm trên Firebase dev

Phụ trách: Trác Quốc Khang (`qk236`).

## Ảnh đã chụp từ ứng dụng

Ảnh dưới đây là danh sách hội thoại trong ChatApp chạy trên Android Emulator. Nhóm demo TV4 xuất hiện ở dòng đầu cùng preview của tin nhắn từ tài khoản thành viên.

![Nhóm demo TV4 hiển thị trong ChatApp](firebase-demo-conversation-list.png)

## Kết quả đã xác nhận

| Nội dung | Kết quả |
| --- | --- |
| Firebase project | `chatapp-group-2-dev` |
| Nhóm demo | `DEMO TV4 Khang 1215-170429` |
| Document ID | `group_043d3501-40c6-4325-ae48-c8a8c2970891` |
| Thành viên | 2 tài khoản test có hồ sơ sẵn |
| Tin nhắn TEXT | 2 tin, sequence 1 và 2 |
| `nextSequence` | 3 |
| Retry tạo nhóm cùng ID | PASS — giữ nguyên nhóm |
| Retry gửi cùng message ID | PASS — không tạo tin trùng |
| Smoke test Android SDK | `OK (1 test)` |

[Kết quả xuất từ bộ kiểm thử](firebase-demo-result.txt) không chứa OTP, Firebase ID token hoặc khóa API.

## Media: bằng chứng kiểm thử cục bộ

![Xem trước ảnh local trong màn chat, trước khi gửi](media-ui-preview.png)

Ảnh này được chụp trong instrumentation test: chuẩn bị ảnh fixture local, xác nhận nút Send/Cancel và hủy chọn. Nó không phải bằng chứng đã upload ảnh lên Supabase hoặc đã gửi tin IMAGE lên Firebase.

- Build/lint thành công, 81 unit tests đạt.
- 17 instrumentation tests media đạt ở lần chạy cuối, gồm API mock, tệp, DAO, fixture AAC không dùng mic, preview/cancel và private image viewer.
- Handler tests 76/76; Rules media trên Emulator 72/72; các test nhóm 12/12 và 6/6 giữ đạt.
- Xem [kết quả media](media-test-result.txt) và [phạm vi triển khai/kiểm thử](../../TV4_MEDIA_TESTS.md).

## Phạm vi bằng chứng

- Kiểm thử bằng Android SDK instrumentation với hai phiên Firebase Auth trên cùng một máy ảo; ảnh là màn danh sách hội thoại thực tế sau test.
- Ảnh không thay thế kiểm thử mọi thao tác UI, demo hai thiết bị hoặc các ca multimedia/nhóm nhiều người trên Firebase dev.
- Không sửa/xóa nhóm có sẵn; nhóm demo và hai tin thử được giữ để review.
- Regression gửi đồng thời 1–1 được theo dõi riêng; xem [báo cáo kiểm thử TV4](../../TV4_PROGRESS.md).

Có AI hỗ trợ triển khai/kiểm thử và tổng hợp bằng chứng; khai báo chi tiết nằm trong báo cáo và README gốc.
