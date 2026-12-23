# TV4 — Minh chứng kiểm thử nhóm và media

Trác Quốc Khang (`qk236`)

## Gửi và mở media trên hai Android emulator

Minh Demo gửi bốn tệp vào nhóm **TV4 • Nhóm thử nghiệm**. Lan Demo mở từng tệp trên máy thứ hai. Cả bốn tệp nhận được có mã SHA-256 khớp với tệp gửi.

![Hai màn hình chat và bốn màn hình mở tệp trên máy nhận](group-media-overview.png)

| Màn hình chat | Mở tệp trên máy nhận |
| --- | --- |
| [Máy gửi · Minh Demo](group-media-sender.png) | [Xem ảnh PNG](group-media-png.png) · [Phát video MP4](group-media-mp4.png) |
| [Máy nhận · Lan Demo](group-media-receiver.png) | [Nghe ghi âm M4A](group-media-m4a.png) · [Đọc PDF](group-media-pdf.png) |

Ảnh minh chứng ghi lại bản thử nghiệm cũ. Bản tích hợp dùng chức năng xem trước và phát media trong chat của Minh từ [PR #32](https://github.com/monmon89hg/ChatApp_GROUP2/pull/32) và [PR #34](https://github.com/monmon89hg/ChatApp_GROUP2/pull/34).

**Phạm vi kiểm thử** — Sáu ảnh chụp và một ảnh tổng hợp ghi lại bản TV4 trước khi tích hợp `develop` trong PR #35. Hai máy dùng tài khoản giả, Firebase Emulator và bộ lưu trữ mô phỏng cục bộ. Cần kiểm tra riêng bản tích hợp với dịch vụ thật.

## Kiểm thử nhóm trên Firebase dev trước đó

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

## Media: bằng chứng dev mới — 18/12/2026

![Bốn tin media cloud, kèm một lựa chọn ảnh local chưa gửi](media-chat-cloud.png)

Ảnh có 4 tin IMAGE/VIDEO/AUDIO/FILE đã đọc từ cloud. Panel ảnh hồng bên dưới là một lựa chọn fixture local **chưa enqueue/send**, không phải tin thứ 5. UI test xác nhận danh sách 4 tin và preview/cancel, không tự gửi từ UI.

- Nhóm mới: `group_f0040f6e-faa3-4395-81d2-f77d873fb7ca`; 2 thành viên, 4 tin, `nextSequence=5`.
- Hai phiên Firebase SDK trên một emulator: A upload/confirm/send; B download đúng byte ở cả 4 loại. Tạo mới và resume cùng checkpoint đều `OK (1 test)`.
- Token giả/mất membership bị từ chối; peer đã thêm lại; default Auth không đổi. Không xóa dữ liệu có sẵn/bật billing.
- [Checkpoint PASS đã che thông tin nhạy cảm](media-cloud-result.txt) và [snapshot server read-only](media-cloud-state.json).
- [Preview trên APK cuối](media-ui-preview-final.png).
- Build/lint thành công, 88 JUnit pass; instrumentation 23 pass/1 skip có chủ đích; UI opt-in 1/1 pass; handler 76/76, media Rules 72/72, nhóm 12/12+6/6, guard TV5 19/19.
- Regression 1–1 nền 38 pass/1 fail vẫn được giữ. Mic thật, playback/external viewer và hai thiết bị chưa được chứng minh bởi các fixture này.
- Xem [bàn giao/giới hạn](../../TV4_HANDOFF.md), [media](../../TV4_MEDIA_TESTS.md) và [chạy lại cloud demo](../../TV4_CLOUD_DEMO.md).

## Media: bằng chứng cục bộ lịch sử tại commit nền

![Xem trước ảnh local trong màn chat, trước khi gửi](media-ui-preview.png)

Ảnh này được chụp trong instrumentation test: chuẩn bị ảnh fixture local, xác nhận nút Send/Cancel và hủy chọn. Nó không phải bằng chứng đã upload ảnh lên Supabase hoặc đã gửi tin IMAGE lên Firebase.

- Build/lint thành công, 81 unit tests đạt.
- 17 instrumentation tests media đạt ở lần chạy tại commit nền, gồm API mock, tệp, DAO, fixture AAC không dùng mic, preview/cancel và private image viewer.
- Handler tests 76/76; Rules media trên Emulator 72/72; các test nhóm 12/12 và 6/6 giữ đạt.
- Xem [kết quả media](media-test-result.txt) và [phạm vi triển khai/kiểm thử](../../TV4_MEDIA_TESTS.md).

## Phạm vi bằng chứng

- Kiểm thử bằng Android SDK instrumentation với hai phiên Firebase Auth trên cùng một máy ảo; ảnh là màn danh sách hội thoại thực tế sau test.
- Ảnh không thay thế kiểm thử mọi thao tác UI, demo hai thiết bị hoặc các ca multimedia/nhóm nhiều người trên Firebase dev.
- Không sửa/xóa nhóm có sẵn; nhóm demo và hai tin thử được giữ để review.
- Regression gửi đồng thời 1–1 được theo dõi riêng; xem [báo cáo kiểm thử TV4](../../TV4_PROGRESS.md).

Có AI hỗ trợ triển khai/kiểm thử và tổng hợp bằng chứng; khai báo chi tiết nằm trong báo cáo và README gốc.
