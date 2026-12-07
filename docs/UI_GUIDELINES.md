# Quy ước giao diện ChatApp nhóm 02

Phiên bản: 0.2 — 08/12/2026.

**Trạng thái: bản đề xuất để cả nhóm review.** Hướng thiết kế dựa trên ảnh màn Messages do thành viên cung cấp: nền sáng, avatar tròn, danh sách hội thoại thoáng và màu nhấn hồng. Mã màu, kích thước và các thay đổi bố cục dưới đây chưa phải quyết định đã được toàn nhóm duyệt. Tài liệu này chưa áp dụng thay đổi vào code.

**Phạm vi đã xác nhận:** chỉ gọi thoại 1–1, không làm gọi video. Gửi và xem video trong tin nhắn vẫn nằm trong chức năng multimedia. Các mục 10–20 quy định cụ thể màn hình, điều hướng và trạng thái; không tự chọn phương thức đăng nhập hay nhà cung cấp dịch vụ.

## 1. Mục tiêu và phạm vi

- Tạo giao diện đồng nhất cho app Android viết bằng Java + XML/ViewBinding.
- Ưu tiên việc đọc, tìm và mở cuộc trò chuyện; hỗ trợ chat cá nhân và chat nhóm ngay từ thiết kế.
- Giữ phong cách tham khảo, điều chỉnh theo thói quen Android; không sao chép thanh trạng thái hoặc thanh điều hướng hệ thống của iOS trong ảnh.
- Quy định diện mạo và hành vi hiển thị. Không quyết định database, phương thức đăng nhập, SDK gọi điện hoặc dịch vụ lưu file.
- Bản mẫu có thể dùng dữ liệu giả nhưng phải được nhận diện là demo; không coi chấm online, số chưa đọc hoặc nút gọi là tính năng đã hoạt động.

## 2. Bố cục màn danh sách hội thoại

```text
Tin nhắn                            [Tạo mới]
[Tìm cuộc trò chuyện...                    ]

Liên hệ
[Avatar] [Avatar] [Avatar] [Avatar] ...
   An      Bình     Chi      Dũng

[Avatar] Tên người hoặc nhóm           09:41
         Tin nhắn gần nhất…               2
         ─────────────────────────────────
[Avatar] Nhóm đồ án                   Hôm qua
         An: Mai họp nhóm nhé

───────────────────────────────────────────
   Tin nhắn          Danh bạ         Cá nhân
```

- Tiêu đề trái, nút tạo mới phải; màn gốc không có nút Back. Màn con có nút quay lại theo điều hướng Android.
- Ô tìm kiếm nằm dưới tiêu đề, có thao tác xóa từ khóa. Phạm vi gợi ý ban đầu là hội thoại; không hứa tìm người hoặc toàn bộ lịch sử nếu chưa triển khai.
- Dải avatar mang tên **Liên hệ**, không ghi Online users khi chưa có dữ liệu trạng thái kết nối. Bấm một avatar sẽ mở hoặc bắt đầu hội thoại với người đó.
- Dải Liên hệ là thành phần tùy chọn. Chỉ hiển thị khi có hành vi mở chat thật và dữ liệu phù hợp; không để một dải trang trí chiếm diện tích danh sách.
- Điều hướng dưới gồm ba mục **Tin nhắn · Danh bạ · Cá nhân**; mục đang chọn có cả màu nhấn và hình thức icon/nhãn khác biệt. Không bổ sung Home, Stream hay Notifications chỉ để giống ảnh.
- Thanh điều hướng dưới chỉ hiện ở các màn gốc; ẩn tại màn chat chi tiết để dành chỗ cho ô nhập tin.

## 3. Bảng màu theo vai trò

Màu nhấn đề xuất là hồng san hô đậm, thay cho bảng xanh dương đã được gợi ý trước đó. Màu dưới đây là giá trị khởi đầu; chỉ điều chỉnh tại tài nguyên chung sau review.

| Tên tài nguyên đề xuất | Vai trò | Nền sáng | Nền tối |
| --- | --- | --- | --- |
| `chat_primary` | Nút chính, tab được chọn, liên kết | `#C92A58` | `#FF8FB1` |
| `chat_on_primary` | Chữ/icon trên màu chính | `#FFFFFF` | `#3B071A` |
| `chat_background` | Nền màn hình | `#F8FAFC` | `#0F172A` |
| `chat_surface` | Thanh tiêu đề, thẻ, danh sách, vùng nhập | `#FFFFFF` | `#1E293B` |
| `chat_text_primary` | Tên, tiêu đề, nội dung tin nhắn | `#0F172A` | `#F8FAFC` |
| `chat_text_secondary` | Tin xem trước, mô tả, nhãn phụ | `#475569` | `#CBD5E1` |
| `chat_text_tertiary` | Thời gian, metadata ít nổi bật | `#64748B` | `#94A3B8` |
| `chat_divider` | Phân cách trang trí | `#E2E8F0` | `#334155` |
| `chat_bubble_sent` | Bong bóng tin mình gửi | `#FCE7EF` | `#4A1D32` |
| `chat_bubble_received` | Bong bóng tin nhận | `#F1F5F9` | `#334155` |
| `chat_error` | Chữ/icon báo lỗi | `#B91C1C` | `#FCA5A5` |
| `chat_on_error` | Chữ/icon trên nút lỗi hoặc kết thúc cuộc gọi | `#FFFFFF` | `#450A0A` |
| `chat_success` | Dấu hiệu thành công hoặc online khi có dữ liệu thật | `#15803D` | `#86EFAC` |

Quy tắc sử dụng:

- Dùng hồng có chọn lọc, không tô toàn bộ màn hình hoặc mọi dòng chữ bằng màu chính.
- Nội dung trong cả hai loại bong bóng dùng `chat_text_primary`; không dùng chữ trắng trên nền hồng nhạt.
- Badge chưa đọc dùng `chat_primary` và `chat_on_primary`. Màu lỗi không thay cho màu trang trí.
- Các đường phân cách nhạt chỉ có vai trò trang trí. Viền cần để nhận diện ô nhập/focus phải đủ rõ, không mặc định dùng `chat_divider` cho mọi trạng thái tương tác.
- Không chỉ dựa vào màu để thể hiện lỗi, đã chọn hoặc chưa đọc; bổ sung chữ, icon hoặc độ đậm phù hợp.
- Không tự bật màu động theo hình nền ở bản đầu để mỗi thiết bị không hiển thị một bảng màu khác nhau.

## 4. Chữ và ngôn ngữ

| Vai trò | Cỡ chữ ban đầu | Độ đậm |
| --- | --- | --- |
| Tiêu đề màn | `22sp` | Bold |
| Tên hội thoại | `16sp` | Medium; Bold khi chưa đọc |
| Tin nhắn trong màn chat | `16sp` | Regular |
| Tin nhắn xem trước | `14sp` | Regular; Medium khi chưa đọc |
| Tiêu đề nhóm nội dung | `14sp` | Medium |
| Thời gian và metadata | `12sp` | Regular |
| Nhãn nút chính | `14sp` | Medium |

- Dùng font hệ thống Android, không thêm font tải ngoài cho khung đầu.
- Toàn bộ chữ hiển thị, lỗi, placeholder và mô tả icon nằm trong string resources. Đặt tên có tiền tố feature, ví dụ `chat_search_hint`, `people_title`, `profile_edit`.
- Quy ước đề xuất: `values/` có bộ tiếng Việt đầy đủ; `values-en/` có bản tiếng Anh tương ứng. Cùng key, cùng placeholder; không nối chuỗi bằng code khi cần dịch.
- Chỉ dịch giao diện, không dịch tên người, tên nhóm hoặc nội dung tin người dùng nhập.
- Dùng kiểu viết câu: “Tin nhắn”, “Tạo nhóm”; tránh toàn bộ chữ hoa như ONLINE USERS trong ảnh.
- Ngày giờ theo locale và cài đặt giờ của người dùng; không hardcode múi giờ hoặc chữ AM/PM. Thông tin hôm nay/hôm qua/ngày cũ phải phân biệt được, đặc biệt tại kết quả tìm kiếm.

## 5. Kích thước và khoảng cách

| Thành phần | Quy cách ban đầu |
| --- | --- |
| Thang khoảng cách | `4 / 8 / 12 / 16 / 24 / 32dp` |
| Lề ngang nội dung | `16dp` |
| Khoảng avatar và nội dung | `12dp` |
| Avatar hàng hội thoại | `52dp`, hình tròn |
| Avatar dải Liên hệ | `56dp`, tên bên dưới |
| Avatar hồ sơ | `88dp`, hình tròn |
| Icon thường | `24dp`, đặt trong vùng bấm tối thiểu `48 × 48dp` |
| Nút và ô nhập một dòng | Chiều cao tối thiểu `48dp`; mở rộng khi chữ cần thêm chỗ |
| Hàng hội thoại | Chiều cao tối thiểu `84dp`; không cố định khi font lớn |
| Bo góc ô nhập/thẻ | `12dp` |
| Bo góc bong bóng | `16dp` |
| Chiều rộng bong bóng | Tối đa khoảng 80% vùng chat; tin ngắn ôm nội dung |

- Dùng `dp` cho kích thước và `sp` cho chữ; không định vị theo pixel ảnh tham khảo.
- Tôn trọng system bars, phần khuyết màn hình và bàn phím; không tự vẽ thanh trạng thái hoặc đặt chiều cao giả cho chúng.
- Khi xoay hoặc tăng font, nội dung phải co giãn, cuộn được; không khóa hướng màn hình để né lỗi bố cục.

## 6. Thành phần dùng chung

### Thanh tiêu đề và điều hướng

- Dùng cùng chiều cao/style, lề và cỡ icon giữa các màn. Nút icon có nhãn cho trình đọc màn hình.
- Tại màn chat: nút quay lại, avatar/tên hội thoại, menu; chỉ hiện nút gọi khi chức năng phù hợp đã được tích hợp.
- Thanh dưới dùng thành phần điều hướng Android với icon và nhãn luôn nhận diện được; không tự chèn chiều cao cố định bỏ qua system inset.

### Hàng hội thoại

- Avatar trái; tên và preview giữa; thời gian trên phải, badge chưa đọc bên dưới. Badge không chồng lên mặt trong avatar như ảnh tham khảo.
- Preview tối đa hai dòng, quá dài dùng dấu ba chấm. Tên dài không đẩy thời gian ra ngoài màn hình.
- Tin nhóm có tiền tố người gửi: “An: Mai họp nhé”. Tin của chính mình dùng nhãn dịch được “Bạn: …”.
- Badge ẩn khi số bằng 0; từ 100 trở lên hiển thị `99+`. Không tạo số ngẫu nhiên khi chạy với dữ liệu thật.
- Tin ảnh/video/ghi âm/file có nhãn hoặc icon đúng loại, không để preview rỗng hoặc hiện đường dẫn object.
- Avatar thiếu/lỗi có nền và chữ viết tắt, ảnh nhóm có biểu tượng nhóm; không tự chọn một ảnh người khác làm avatar dự phòng.

### Màn chat và ô nhập

- Tin mình gửi bên phải, tin nhận bên trái. Nhóm có tên người gửi khi cần phân biệt, không chỉ dựa vào màu avatar.
- Phân ngày bằng nhãn; thời gian/trạng thái tin không chen vào nội dung làm khó đọc.
- Phân biệt rõ đang gửi, gửi thất bại và đã ghi thành công. Không gắn nhãn “Đã đọc” nếu chưa có dữ liệu xác nhận.
- Ô nhập gồm đính kèm, nội dung và Gửi. Nội dung nhiều dòng tăng chiều cao đến giới hạn rồi cuộn trong ô nhập; nút Gửi không trượt khỏi màn hình.
- Tin văn bản rỗng hoặc chỉ khoảng trắng không gửi được. Không xóa bản nháp khi gửi thất bại hoặc chỉ vì xoay màn hình.
- Lỗi có thao tác thử lại rõ ràng; không tạo thêm một tin trùng chỉ để biểu diễn retry.

### Nút, biểu mẫu và phản hồi

- Mỗi màn có một hành động chính nổi bật; hành động phụ dùng kiểu nhẹ hơn. Hành động nguy hiểm như xóa thành viên dùng nhãn rõ và xác nhận khi cần.
- Có phản hồi nhấn/focus/disabled/loading. Khi đang xử lý, ngăn bấm lặp nhưng không khóa toàn bộ giao diện vô lý.
- Ô nhập có nhãn hoặc ngữ cảnh rõ, không chỉ dựa vào placeholder biến mất khi gõ. Lỗi xuất hiện gần trường sai và bằng ngôn ngữ đang chọn.
- Lỗi ngắn có thể dùng Snackbar; lỗi ngăn thao tác hoặc cần quyết định dùng hộp thoại. Không hiển thị stack trace, mã nội bộ hoặc raw exception cho người dùng.

## 7. Các trạng thái bắt buộc thiết kế

| Trạng thái | Cách thể hiện |
| --- | --- |
| Đang tải lần đầu | Chỉ báo tải và nội dung giải thích ngắn khi cần; không giả lập danh sách hội thoại thật |
| Chưa có hội thoại/liên hệ | Thông báo trống kèm hành động bắt đầu phù hợp |
| Tìm kiếm không có kết quả | Giữ từ khóa, thông báo rõ, cho xóa/tìm lại |
| Đang làm mới khi có dữ liệu | Giữ danh sách cũ và chỉ báo tải nhẹ |
| Mất mạng hoặc tải lỗi | Giữ dữ liệu đã có, thông báo trạng thái và nút thử lại; chưa có dữ liệu thì có màn lỗi |
| Media đang tải lên | Tiến độ, hủy nếu được hỗ trợ; lỗi có retry |
| Quyền mic/camera bị từ chối | Giải thích và cho dùng các phần không cần quyền; không liên tục bật hộp xin quyền |
| Bị xóa khỏi nhóm/mất quyền | Thông báo và rời màn dữ liệu không còn truy cập được |

Không dùng dải Liên hệ như danh sách online mặc định. Chấm xanh chỉ hiện khi đã có nguồn dữ liệu kết nối và ý nghĩa được nhóm thống nhất; không suy ra online từ việc tài khoản tồn tại.

## 8. Cách tổ chức tài nguyên khi triển khai

- `res/values/colors.xml`: bảng màu nền sáng và tên tài nguyên theo vai trò ở trên.
- `res/values-night/colors.xml`: ghi đè cùng tên cho nền tối; không tạo bộ tên riêng buộc từng màn tự chọn.
- `res/values/dimens.xml`: khoảng cách, avatar, kích thước dùng chung.
- `res/values/themes.xml` và bản night khi cần: ánh xạ màu vào theme, áp dụng cho toàn app.
- `res/values/styles.xml`: style nút, ô nhập, tiêu đề và chữ dùng chung.
- `res/values/strings.xml`, `res/values-en/strings.xml`: chữ Việt–Anh.
- `res/drawable/`: icon vector và nền shape; dùng một bộ icon có phong cách thống nhất.
- Khi code, ưu tiên theme attributes và tài nguyên chung; không hardcode màu/kích thước lặp lại trong layout hoặc Java.

Không bắt buộc mọi tài nguyên nêu trên đã có trong project hiện tại. Đây là quy cách cho các PR triển khai sau khi review, không phải bằng chứng app đã hỗ trợ theme tối hoặc đa ngôn ngữ.

## 9. Review và bàn giao giao diện

- TV2 điều phối theme/components chung; TV3 phụ trách đề xuất màn danh sách/chat mẫu. TV4 góp ý nhóm/media, TV5 kiểm tra Việt–Anh và giao diện gọi; mỗi người vẫn chịu trách nhiệm màn mình.
- PR thay đổi màu/style dùng chung phải nêu lý do và có ảnh màn liên quan; không tự đổi bảng màu chỉ trong một feature.
- Làm màn danh sách mẫu có cả DM và nhóm, một tên dài, preview hai dòng, chưa đọc và trạng thái trống/lỗi trước khi áp dụng rộng.
- Kiểm tra nền sáng/tối, tiếng Việt/Anh, xoay dọc/ngang, bàn phím và font hệ thống lớn; không dùng chiều cao cố định khiến chữ bị cắt.
- Vùng bấm tối thiểu `48dp`; chữ thường hướng đến tương phản tối thiểu 4.5:1, chữ lớn 3:1; kiểm tra cả disabled, focus và icon tương tác. Không giảm alpha tùy ý làm mất độ rõ.
- Tên icon có mô tả phù hợp TalkBack; ảnh trang trí không đọc lặp nội dung. Trạng thái chưa đọc/lỗi phải nhận biết được khi không phân biệt màu.
- Bản 0.2 chỉ trở thành chuẩn nhóm sau khi review. Các phần xác thực, dữ liệu online/chưa đọc, dịch vụ file và cuộc gọi phải được xác nhận riêng trước khi UI thể hiện như chức năng thật.

## 10. Danh sách màn hình và điều hướng

Tên layout dưới đây là tên đề xuất thống nhất khi bắt đầu triển khai. Nếu project đã có tên khác, thống nhất qua PR trước khi đổi; không tạo hai màn cùng chức năng.

| Mã | Màn hình | Layout đề xuất | Điểm vào và hành động chính |
| --- | --- | --- | --- |
| UI-01 | Chờ khôi phục phiên | `fragment_session.xml` | Khi mở app; tự chuyển tới đăng nhập hoặc danh sách chat |
| UI-02 | Đăng nhập | `fragment_auth_login.xml` | Khi chưa có phiên; đăng nhập theo phương thức được chốt sau |
| UI-03 | Danh sách hội thoại | `fragment_chat_list.xml` | Tab Tin nhắn; mở chat, tìm hội thoại, tạo mới |
| UI-04 | Danh bạ | `fragment_people_list.xml` | Tab Danh bạ; mở liên hệ hoặc tìm/thêm người |
| UI-05 | Tìm người bằng số điện thoại | `fragment_people_search.xml` | Nút thêm liên hệ; tìm chính xác số đã nhập |
| UI-06 | Thông tin người dùng | `fragment_people_detail.xml` | Từ kết quả tìm hoặc liên hệ; thêm liên hệ, nhắn tin |
| UI-07 | Chat cá nhân/nhóm | `fragment_chat.xml` | Nhận `conversationId`; dùng chung màn và renderer tin nhắn |
| UI-08 | Tìm trong hội thoại | `fragment_chat_search.xml` | Từ menu màn chat; chọn kết quả để trở về đúng tin |
| UI-09 | Tạo nhóm | `fragment_group_create.xml` | Từ Tạo mới; nhập tên, chọn người, tạo nhóm |
| UI-10 | Thông tin nhóm | `fragment_group_detail.xml` | Từ tiêu đề/menu chat nhóm; xem thành viên và hành động theo quyền |
| UI-11 | Chọn/thêm thành viên | `fragment_group_members.xml` | Từ tạo nhóm hoặc thông tin nhóm; xác nhận các người đã chọn |
| UI-12 | Xem media | `fragment_media_viewer.xml` | Từ tin ảnh/video; xem hoặc phát nội dung |
| UI-13 | Gọi thoại | `activity_voice_call.xml` | Cuộc gọi đến/đi từ DM; nhận/từ chối/kết thúc |
| UI-14 | Cá nhân | `fragment_profile.xml` | Tab Cá nhân; sửa hồ sơ, ngôn ngữ, đăng xuất |
| UI-15 | Sửa hồ sơ | `fragment_profile_edit.xml` | Từ Cá nhân; sửa tên/avatar và lưu |
| UI-16 | Chọn ngôn ngữ | `fragment_settings_language.xml` | Từ Cá nhân; chọn Việt/Anh và áp dụng |

- Điều hướng dưới chỉ hiện tại UI-03, UI-04, UI-14. Chuyển tab giữ trạng thái cuộn/tìm của tab; không khởi tạo một Activity mới mỗi lần bấm tab.
- Back ưu tiên đóng bàn phím hoặc sheet/dialog đang mở, sau đó quay về màn trước. Màn gốc giao hành vi Back cho Android; không tự thêm hộp xác nhận thoát ở mọi màn.
- Quay lại màn trước phải giữ từ khóa, lựa chọn và vị trí cuộn khi dữ liệu còn hợp lệ. Chỉ mở chat sau khi đã nhận được ID hội thoại hợp lệ; có loading/lỗi nếu đang tạo DM.
- Từ DM, tiêu đề mở thông tin người đối thoại; từ nhóm, tiêu đề mở thông tin nhóm. Nút Tạo mới mở sheet có “Tin nhắn mới” và “Tạo nhóm”.
- Gửi file và ghi âm dùng sheet/panel của màn chat; không phải thêm tab. Viewer media và cuộc gọi có thể dùng màn chuyên biệt nhưng phải giữ cùng theme/tài nguyên.
- Trạng thái UI-01 và UI-02 không cho Back vào màn dữ liệu của tài khoản cũ. Không coi màn dữ liệu giả là đăng nhập thật.

## 11. Khôi phục phiên và đăng nhập

### UI-01 — Chờ khôi phục phiên

- Nền `chat_background`, biểu tượng/tên ChatApp ở giữa, chỉ báo tải bên dưới; không vẽ thêm trang quảng cáo hoặc màn chờ cố định nhiều giây.
- Khi có phiên hợp lệ, chuyển UI-03. Khi chưa đăng nhập, chuyển UI-02. Khi kiểm tra phiên thất bại và chưa thể quyết định, hiển thị thông báo + “Thử lại”; không xoay vô hạn không có lối ra.
- Không hiển thị dữ liệu của người trước trong thời gian đổi/khôi phục phiên.

### UI-02 — Đăng nhập

- Bố cục một cột: logo/tên app, tiêu đề “Đăng nhập”, mô tả ngắn, khu vực nhập theo phương thức xác thực, nút chính và hỗ trợ/lỗi. Nội dung cuộn được khi bàn phím mở.
- Chưa dựng form OTP như lựa chọn mặc định. Khi phương thức được chốt, chỉ hiển thị luồng tương ứng, không tạo các nút đăng nhập chưa hoạt động.
- Nếu dùng mật khẩu: trường được che, có nút hiện/ẩn với mô tả truy cập; không giữ mật khẩu trong saved state hoặc log.
- Nếu dùng OTP: UI nhập số và xác nhận mã được đặc tả bổ sung sau; chỉ hiện đếm ngược/gửi lại theo thời hạn thực tế từ dịch vụ, không tự giả bộ đã gửi SMS.
- Trạng thái: chưa nhập, nhập không hợp lệ, đang gửi yêu cầu, thất bại, thành công. Lỗi trường nằm dưới trường; lỗi dịch vụ hiển thị ở khu vực thông báo, giữ thông tin không nhạy cảm để sửa lại.
- Khi đang xử lý, nút chính có chỉ báo tải và chặn yêu cầu lặp. Bàn phím không che nút; không tự điều hướng vào app khi dịch vụ chưa xác thực thành công.
- Chỉ thêm Đăng ký/Quên mật khẩu nếu phương thức đã chọn có hỗ trợ và nhóm đã làm luồng đó.

## 12. Danh bạ và tìm/thêm người

### UI-04 — Danh bạ

- Tiêu đề “Danh bạ”, nút thêm người ở phải; ô tìm theo tên liên hệ đã tải bên dưới, khác với tìm số điện thoại trên hệ thống.
- Hàng liên hệ: avatar `48dp`, tên `16sp`, thông tin phụ được phép hiển thị `14sp`; toàn hàng bấm được, chiều cao tối thiểu `72dp` và tăng theo font.
- Chọn một liên hệ mở UI-06; tại đó chọn Nhắn tin để tạo/mở DM. Dùng cùng luồng mở DM như dải Liên hệ, không tạo hai cách sinh hội thoại khác nhau.
- Danh sách trống có “Chưa có liên hệ” + nút “Thêm người”. Tìm cục bộ không khớp có thông báo riêng, không đánh đồng với chưa có danh bạ.

### UI-05 — Tìm bằng số điện thoại

- App bar có Back và tiêu đề “Thêm người”; trường mã quốc gia + số điện thoại, hướng dẫn định dạng và nút “Tìm”. Dùng bàn phím số điện thoại.
- Nếu nhóm chỉ hỗ trợ một quốc gia ở mốc đầu, hiển thị mã quốc gia rõ thay vì giả vờ có bộ chọn quốc gia. Không âm thầm đổi quốc gia của số người dùng nhập.
- Người dùng bấm Tìm mới thực hiện tra cứu; không truy vấn liên tục theo từng chữ số để lộ/đoán danh bạ.
- Trạng thái phải khác nhau: sai định dạng, đang tìm, không tìm thấy, tìm thấy, chính mình, lỗi mạng. Chỉ hiện dữ liệu tối thiểu được dịch vụ cho phép.
- Kết quả gồm avatar, tên, trạng thái đã thêm và nút mở thông tin. Không hiển thị email, toàn bộ số hoặc thông tin riêng chỉ vì tìm thấy UID.

### UI-06 — Thông tin người dùng

- Avatar `88dp`, tên, thông tin công khai được phép hiển thị. Hành động chính “Nhắn tin”, phụ “Thêm liên hệ” nếu chưa thêm.
- Bấm Thêm liên hệ: nút chuyển loading, thành công đổi thành “Đã thêm” và không tạo trùng khi bấm lại. Thất bại giữ nguyên khả năng thử lại.
- Không có nút thêm liên hệ/gọi chính mình. Trạng thái hồ sơ không tồn tại hoặc không còn quyền truy cập có thông báo và Back.
- Không bổ sung lời mời kết bạn, chặn hoặc xóa liên hệ khi nghiệp vụ chưa nằm trong phạm vi đã thống nhất.

## 13. Cá nhân và sửa hồ sơ

### UI-14 — Cá nhân

- Trên cùng là avatar `88dp`, tên; bên dưới là các hàng có icon, nhãn, giá trị hiện tại và dấu mở màn con khi phù hợp.
- Các mục của bản đầu: “Sửa hồ sơ”, “Ngôn ngữ” và “Đăng xuất”. Hiển thị phiên bản app bằng chữ phụ nếu có dữ liệu; không thêm các mục giả như Thanh toán hoặc Gói Premium.
- Đăng xuất dùng chữ/icon `chat_error`; xác nhận bằng dialog “Đăng xuất khỏi tài khoản này?” với “Hủy” và “Đăng xuất”. Sau thành công xóa back stack để Back không mở lại tài khoản cũ.

### UI-15 — Sửa hồ sơ

- App bar: Back, “Sửa hồ sơ”, hành động Lưu. Nội dung gồm avatar với “Đổi ảnh” và ô tên có nhãn rõ.
- Email/số điện thoại nếu được hiển thị là trường chỉ đọc khi chưa có nghiệp vụ thay đổi/xác thực lại; không biến thành trường sửa tự do.
- Lưu tắt khi không có thay đổi hoặc dữ liệu không hợp lệ; khi lưu có loading và chặn gửi lặp. Tên rỗng/chỉ khoảng trắng có lỗi ngay dưới ô. Giới hạn độ dài lấy từ hợp đồng dữ liệu dùng chung.
- Chọn avatar xong có preview cục bộ. Phân biệt “Ảnh mới chưa lưu” với ảnh đã cập nhật; upload/lưu thất bại không báo thành công và không thay vĩnh viễn avatar cũ trên toàn app.
- Back khi có thay đổi chưa lưu: dialog “Bỏ thay đổi?” với “Tiếp tục sửa” và “Bỏ thay đổi”. Trong lúc lưu, xử lý Back theo khả năng hủy thực tế; không tạo thêm một lần lưu.

## 14. Tạo và quản lý nhóm

### UI-09/UI-11 — Tạo nhóm và chọn thành viên

- UI-09 có avatar nhóm mặc định, ô tên nhóm, danh sách người đã chọn và nút “Chọn thành viên”; nút chính “Tạo nhóm” đặt dưới nội dung, vẫn truy cập được khi bàn phím mở.
- UI-11 có tiêu đề, số người được chọn, ô lọc liên hệ và danh sách checkbox. Tìm rồi xóa từ khóa không mất lựa chọn trước đó; mỗi UID xuất hiện một lần.
- Creator được tính là thành viên và không phải checkbox có thể bỏ. Số tối thiểu/tối đa lấy từ hợp đồng nghiệp vụ; UI thông báo rõ khi chưa đủ hoặc đã đạt giới hạn.
- Tên rỗng báo tại trường; chưa có người để chọn thì có nút quay về thêm liên hệ. Không tạo nhóm rỗng chỉ để vượt màn.
- Khi tạo đang chạy, nút có loading; chỉ chuyển vào chat nhóm khi tạo thành công. Lỗi giữ tên và lựa chọn, bấm lại không sinh nhiều nhóm do cùng một thao tác.

### UI-10 — Thông tin nhóm

- Đầu màn: avatar nhóm, tên và số thành viên. Bên dưới là danh sách thành viên, nhãn “Chủ nhóm” trên người có quyền; đánh dấu “Bạn” theo UID hiện tại.
- Owner có các thao tác đã có nghiệp vụ: đổi tên, thêm/xóa thành viên, chuyển chủ nhóm. Thành viên thường chỉ thấy thông tin và Rời nhóm; không bày nút quản trị rồi chờ backend từ chối.
- Xóa người có dialog ghi đúng tên người; Rời nhóm có xác nhận. Owner muốn rời phải chuyển quyền trước theo hợp đồng, UI giải thích và đưa tới chọn người nhận quyền thay vì cho rời lỗi âm thầm.
- Cập nhật quyền sau khi dịch vụ thành công; nếu quyền bị thay đổi trong lúc đang mở màn, làm mới UI và xử lý lỗi mất quyền. UI ẩn nút không thay thế kiểm tra quyền phía dịch vụ.
- Người bị xóa/rời được đưa về UI-03, thông báo ngắn và đóng màn chat không còn truy cập. Không hứa xóa từ xa các file họ đã tải trước đó.
- Không thêm nút xóa/giải tán nhóm nếu nghiệp vụ chưa có.

## 15. Tin nhắn và thao tác media

### Kiểu hiển thị trong UI-07

| Loại tin | Cách hiển thị | Hành động |
| --- | --- | --- |
| Văn bản | Chữ `16sp`, giữ xuống dòng, bong bóng tối đa 80% vùng chat | Chọn/copy nếu nhóm triển khai; không mặc định có thu hồi/sửa |
| Ảnh | Thumbnail giữ tỷ lệ, khung giới hạn chiều cao khoảng `240dp`, không kéo méo | Bấm mở viewer ảnh |
| Video | Thumbnail hoặc placeholder đúng loại, icon Play và thời lượng khi có | Bấm mở viewer video; không tự phát trong danh sách |
| Audio | Nút Play/Pause, tiến độ và thời gian hiện tại/tổng; tên người gửi khi cần | Phát/tạm dừng; tại một thời điểm chỉ một audio hoạt động |
| File | Icon loại file, tên tối đa hai dòng, dung lượng và trạng thái tải | Tải rồi mở bằng ứng dụng phù hợp hoặc báo không có ứng dụng mở |

- Tin lỗi hiển thị nhãn/icon và “Thử lại”; tin đang upload có tiến độ thực, không cho thumbnail trông như đã gửi thành công.
- Không thể tải ảnh/thumbnail phải có placeholder và retry phù hợp; không để ô trống hoặc spinner vô hạn. Không hiện storage path/URL/token như tên file.
- Tin mới khi người dùng đang xem cuối danh sách thì cuộn phù hợp; khi đang đọc tin cũ thì giữ vị trí và hiện nút “Tin mới”, không giật người dùng về cuối.

### Sheet đính kèm và preview

- Nút đính kèm mở bottom sheet với ba mục: “Ảnh”, “Video”, “Tệp”. Ghi âm có nút riêng ở ô nhập; không thêm chọn vị trí/camera tùy chỉnh vào mốc này.
- Chọn từ hệ thống xong mở preview: thumbnail hoặc icon + tên/dung lượng; nút “Gửi” và “Hủy”. Bản đầu gửi một tệp mỗi thao tác, không hiển thị bộ chọn gửi hàng loạt nếu chưa có contract tương ứng.
- File quá dung lượng/không đúng định dạng: báo giới hạn đã cấu hình và không bắt đầu upload. Giới hạn phải thống nhất với nơi lưu file, không chỉ viết trên UI.
- Đang upload có tiến độ, “Hủy” nếu dịch vụ hỗ trợ; mất mạng có lỗi + retry. Nếu không hủy được upload thật, không đặt nút hủy giả.
- Hủy picker/preview trở về đúng chat và giữ nháp văn bản. Không tự gửi ngay khi người dùng chỉ mới chọn file.

### Ghi âm

- Bấm nút mic để bắt đầu quy trình cấp quyền rồi ghi; panel có nhãn “Đang ghi âm”, đồng hồ thực và các nút “Dừng”, “Hủy”. Không yêu cầu giữ ngón tay hoặc gesture vuốt trong bản đầu.
- Dừng ghi mở trạng thái nghe lại với Play/Pause, thời lượng, “Gửi” và “Hủy”; chỉ gửi sau xác nhận.
- Thời lượng tối đa lấy từ cấu hình chung; khi đạt giới hạn thì dừng và cho nghe lại, không lặng lẽ xóa bản ghi.
- Bản ghi quá ngắn hoặc lỗi mic báo rõ và cho thử lại. Back, đổi màn hoặc app mất khả năng ghi phải dừng/giải phóng mic; không ghi âm ẩn.

### UI-12 — Viewer

- Ảnh có Back/Đóng, vùng xem giữ tỷ lệ; không cần zoom nâng cao để hoàn thành mốc đầu.
- Video có Play/Pause, thanh tiến độ và thời lượng; không tự phát khi mở nếu người dùng chưa chọn phát. Xoay không khởi tạo hai player; rời viewer dừng và giải phóng theo vòng đời.
- File không được app hỗ trợ xem trực tiếp thì dùng thao tác Mở bằng ứng dụng khác; báo lỗi nếu không có ứng dụng xử lý. Không thêm nút Lưu về máy/Chia sẻ khi luồng cấp quyền và nghiệp vụ chưa được triển khai.

## 16. Tìm hội thoại và tìm tin nhắn

- Tìm ở UI-03 chỉ lọc danh sách hội thoại đã tải; có nút xóa từ khóa và thông báo rỗng. Không dùng cùng nhãn để người dùng tưởng đang tìm toàn hệ thống.
- UI-08 có Back, ô tìm, nút xóa, số kết quả nếu xác định được và dòng mô tả phạm vi. Khi chỉ tìm tin đã tải phải ghi “Tìm trong tin nhắn đã tải”; không ghi tìm toàn bộ lịch sử.
- Kết quả gồm người gửi, đoạn nội dung có từ khớp và ngày giờ; dùng highlight nền nhẹ/đậm chữ, không chỉ đổi chữ thành hồng trên nền có tương phản thấp.
- Chờ khoảng `300ms` sau khi dừng gõ trước khi lọc/truy vấn; kết quả từ truy vấn cũ không được ghi đè từ khóa mới. Từ khóa rỗng hiện hướng dẫn thay vì toàn bộ lịch sử giả dạng kết quả.
- Bấm kết quả đóng màn tìm, trở về cùng conversationId và cuộn tới đúng messageId. Tin được nhấn có highlight tạm thời khoảng hai giây; sau đó trở về kiểu bình thường.
- Nếu tin không còn truy cập được hoặc chưa tải được: giữ điều hướng nhất quán, báo lỗi và cho thử lại; không cuộn tới một tin khác rồi coi là đúng.
- Khi Back về kết quả, giữ từ khóa và vị trí danh sách nếu phiên/quyền chưa thay đổi. Không tìm nội dung trong PDF, ảnh hoặc lời nói khi chưa có chức năng đó.

## 17. Gọi thoại 1–1 — không gọi video

Chỉ đặt nút gọi tại DM hợp lệ, không đặt nút gọi trong chat nhóm hoặc hồ sơ chính mình. Không có nút camera, chuyển video, xin CAMERA hay màn preview camera cho chức năng cuộc gọi.

### Bố cục UI-13

- Toàn màn dùng `chat_background`; Back/Thu nhỏ chỉ xuất hiện nếu app thật sự duy trì cuộc gọi và cung cấp cách quay lại. Nếu chưa hỗ trợ, không hiển thị thao tác đó.
- Avatar `96dp`, tên người đối thoại `22sp`, trạng thái `16sp`, bộ đếm thời gian sau khi kết nối.
- Vùng thao tác nằm trên navigation inset: nút tròn nhìn thấy khoảng `56dp`, vùng bấm tối thiểu bằng kích thước nút; nhãn `12–14sp` bên dưới. Màn ngang/font lớn cuộn hoặc đổi bố cục để nút kết thúc luôn truy cập được.
- Nhận cuộc gọi dùng `chat_success` làm dấu hiệu, nhưng màu chữ/icon phải được kiểm tra tương phản trước khi dùng làm nền. Từ chối/kết thúc dùng `chat_error` + `chat_on_error` và nhãn rõ; không chỉ có màu.

| Trạng thái | Nội dung | Thao tác khả dụng |
| --- | --- | --- |
| Chuẩn bị | Đang kiểm tra quyền/kết nối dịch vụ | Hủy; xin mic khi cần |
| Gọi đi | Avatar, tên, “Đang gọi…” hoặc “Đang đổ chuông…” theo sự kiện thật | Hủy cuộc gọi |
| Gọi đến | Avatar, tên, “Cuộc gọi thoại đến” | Nhận, Từ chối |
| Đang kết nối | “Đang kết nối…” sau khi nhận | Kết thúc |
| Đang nói chuyện | Thời gian tính từ lúc kết nối | Tắt/bật mic, chọn loa nếu SDK hỗ trợ, Kết thúc |
| Bận/từ chối/không trả lời | Lý do đúng sự kiện, không quay mãi | Đóng, Gọi lại khi phù hợp |
| Gián đoạn | “Kết nối bị gián đoạn” khi SDK báo | Kết thúc; chỉ hiện reconnect nếu có hỗ trợ thật |
| Đã kết thúc | Thông báo kết thúc và thời lượng nếu có | Trở lại chat |

- Hành động mic/loa phản ánh trạng thái thực tế, có nhãn khi đang tắt mic. Không hiển thị Loa ngoài đang bật nếu âm thanh đang chuyển tới tai nghe và SDK không cho đổi.
- Bấm Nhận/Kết thúc nhiều lần chỉ thực hiện một thao tác; hai bên kết thúc thì UI phải cập nhật, đồng hồ dừng. Không gọi lại tự động sau timeout.
- Từ chối quyền mic: giải thích và có cách quay lại/thiết lập theo tình trạng quyền; không vào màn “Đang nói chuyện” khi không có kết nối thật.
- Xoay màn hình không tạo thêm cuộc gọi hoặc làm đồng hồ bắt đầu lại. Vòng đời mic/phiên gọi phải được điều phối với SDK, không xử lý bằng khóa xoay.
- Chỉ cam kết cuộc gọi đến trong những trạng thái app đã kiểm thử. Nếu mốc đầu yêu cầu cả hai đang mở app, mô tả rõ trong hướng dẫn demo; không hiển thị như đã hỗ trợ nhận cuộc gọi khi app bị kill.
- Lưu lịch sử gọi hoặc tạo tin hệ thống cho cuộc gọi là nghiệp vụ riêng; chưa bổ sung chỉ vì có màn gọi.

## 18. Chọn ngôn ngữ và phục hồi trạng thái

### UI-16 — Ngôn ngữ

- Tiêu đề “Ngôn ngữ”, hai radio lựa chọn “Tiếng Việt” và “English”, nút “Áp dụng”. Màn Cá nhân hiển thị ngôn ngữ hiện tại.
- Khi chưa thay đổi lựa chọn, nút Áp dụng không cần hoạt động. Chọn rồi Back khi chưa áp dụng giữ ngôn ngữ cũ, không đổi âm thầm.
- Áp dụng cập nhật nhãn toàn app và lưu lựa chọn; khi giao diện được tạo lại vẫn ở cùng luồng màn, không đăng xuất hoặc xóa nháp.
- Nội dung người dùng, tên file và tên riêng không bị dịch. Format ngày, số và thông báo chọn đúng locale; chuỗi lỗi dài không tràn ra ngoài nút/thẻ.

### Ma trận trạng thái cần giữ

| Tình huống | Trạng thái giữ lại | Không được xảy ra |
| --- | --- | --- |
| Xoay danh sách | Tab, từ khóa, mốc cuộn theo ID | Tự nhảy tab hoặc tải trùng không kiểm soát |
| Xoay chat | conversationId, nháp ngắn, mốc cuộn, trạng thái gửi | Gửi lại tin vì recreate |
| Xoay khi tìm | Từ khóa, phạm vi và kết quả còn hợp lệ | Hiện kết quả cũ của từ khóa khác |
| Xoay/chuyển qua chọn người | Các UID đã chọn | Mất lựa chọn hoặc trùng thành viên |
| Xoay sửa hồ sơ | Tên đang sửa, tham chiếu ảnh còn hợp lệ | Tự lưu hoặc bỏ thay đổi không báo |
| Đang gọi | ID và trạng thái phiên, mốc thời gian | Tạo phiên thứ hai hoặc bật mic sai trạng thái |
| Đổi tài khoản | Chỉ dữ liệu tài khoản mới sau xác thực | Giữ chat/nháp riêng của tài khoản cũ |

Không đưa bitmap, file hoặc toàn bộ lịch sử vào saved state. Nếu tiến trình bị hệ điều hành đóng, chỉ phục hồi dữ liệu thật sự được lưu và URI còn quyền truy cập; không cam kết thao tác upload/ghi âm/cuộc gọi vẫn tiếp tục nếu chưa hỗ trợ.

## 19. Tên tài nguyên và thành phần dùng lại

| Nhóm | Ví dụ thống nhất |
| --- | --- |
| Chữ dùng chung | `common_cancel`, `common_retry`, `common_save`, `common_close` |
| Đăng nhập | `auth_title`, `auth_submit`, `auth_error_network` |
| Danh bạ | `people_title`, `people_search_phone`, `people_added`, `people_not_found` |
| Chat | `chat_title`, `chat_search_hint`, `chat_search_loaded_only`, `chat_send`, `chat_send_failed` |
| Nhóm | `group_create`, `group_members`, `group_owner`, `group_leave`, `group_remove_member` |
| Media | `media_attach_image`, `media_attach_video`, `media_attach_file`, `media_record`, `media_upload_failed` |
| Gọi thoại | `call_incoming_voice`, `call_accept`, `call_decline`, `call_end`, `call_mute`, `call_speaker` |
| Cá nhân/cài đặt | `profile_edit`, `profile_logout`, `settings_language`, `settings_apply` |
| Chiều và khoảng cách | `spacing_small`, `spacing_medium`, `spacing_large`, `avatar_conversation_size`, `touch_target_min` |
| Style | `Widget.ChatApp.Button.Primary`, `Widget.ChatApp.Input`, `TextAppearance.ChatApp.Title` |

- Tài nguyên chung do người điều phối theme quản lý; không tạo thêm `chat_primary_2` hay `pink_for_my_screen` để tránh trao đổi với nhóm.
- Layout con tái sử dụng đề xuất: `view_loading.xml`, `view_empty_state.xml`, `view_error_state.xml`, `item_people.xml`, `item_group_member.xml`, `item_chat_search_result.xml`; layout tin có thể tách theo loại khi cần.
- Một key biểu diễn cùng một nghĩa. Nếu tiếng Việt trùng nhưng ngữ cảnh tiếng Anh khác, dùng key riêng; nút kết thúc cuộc gọi không dùng chung key đóng dialog.
- Ví dụ là quy ước đặt tên cho tài nguyên khi triển khai, không yêu cầu tạo sẵn hàng loạt layout trống.

## 20. Tiêu chí nghiệm thu giao diện theo phân hệ

| Phụ trách | Màn/luồng | Bằng chứng cần có |
| --- | --- | --- |
| TV2 | Phiên, đăng nhập, danh bạ, tìm người, hồ sơ | Loading/lỗi/không tìm thấy/đã thêm, mở được DM, đăng xuất không Back lại dữ liệu cũ |
| TV3 | Hội thoại, chat chung, tìm tin và phục hồi UI | DM + nhóm trong danh sách, tên dài, tin mới khi đang cuộn cũ, nhảy tới kết quả đúng, xoay giữ nháp |
| TV4 | Tạo/quản lý nhóm, media | Owner/thành viên hiển thị khác quyền, rời/bị xóa, chọn/hủy/upload lỗi/retry, mở ảnh/video/audio/file |
| TV5 | Ngôn ngữ và gọi thoại | Việt–Anh, đổi locale không mất luồng; nhận/từ chối/bận/timeout, mic/loa, cuộc gọi thật hai chiều |
| TV1 và người review | Đồng bộ UI với quyền/dữ liệu | Lỗi quyền có thông báo phù hợp, không giả trạng thái dịch vụ và không lộ thông tin nhạy cảm |

- Mỗi PR UI có ảnh màn chính và ít nhất trạng thái lỗi/trống liên quan; media/cuộc gọi có video ngắn khi ảnh không chứng minh được hành vi.
- Kiểm tra trên API 36 theo môi trường slide, nền sáng/tối, tiếng Việt/Anh, dọc/ngang và font lớn. Bàn phím không che thao tác chính, icon có mô tả và không chỉ phân biệt trạng thái bằng màu.
- Chức năng đang để fake/placeholder phải ghi trong mô tả PR và demo. Chỉ nghiệm thu UI tích hợp khi thao tác nhận phản hồi đúng từ tầng dữ liệu/dịch vụ.
- Không triển khai gọi video. Không nhầm thumbnail/player cho video gửi trong chat với chức năng cuộc gọi video.
