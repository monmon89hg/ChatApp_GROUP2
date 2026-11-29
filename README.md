<p align="center">
  <img src="docs/images/ute_logo.png" alt="Logo HCMUTE" width="78">
</p>

<h1 align="center">Chat App</h1>

<p align="center">
  Đồ án cuối kỳ môn <strong>Lập trình di động Android</strong><br>
  <strong>Nhóm 02</strong> · Năm học 2026–2027<br>
  Giảng viên hướng dẫn: <strong>Thầy Bang Nguyen</strong> - Senior Solution Architect, FPT Software
</p>

Ứng dụng di động nhắn tin tức thời phát triển trên nền tảng Android Kotlin theo kiến trúc MVVM, kết nối với máy chủ Backend RESTful API và WebSocket. Hệ thống hỗ trợ nhắn tin trực tiếp 1-1, chat nhóm, tìm kiếm và kết bạn bằng số điện thoại, gửi tệp tin đa phương tiện, đa ngôn ngữ, xử lý xoay màn hình và cuộc gọi thoại hoặc video.

> **Trạng thái hiện tại:** Đang khởi tạo repository, thiết lập cấu trúc Monorepo và phân chia module phát triển cho 5 thành viên.

- **Repository:** https://github.com/monmon89hg/ChatApp_GROUP2
- **Backend API:** Đang cập nhật
- **Bản phát hành APK:** Lưu tại thư mục `release` khi hoàn thành

## 1. Thành viên và phân công

| Thành viên | MSSV | Họ và tên | GitHub | Nhiệm vụ phụ trách |
| --- | :---: | --- | --- | --- |
| TV1 - Nhóm trưởng | 24162036 | Trần Phạm Đình Hoàng | [@Hoangzno1](https://github.com/Hoangzno1) | Backend REST API, WebSocket Server, Database, quản lý Git, review Pull Request, Unit Test Backend và đóng gói nộp bài |
| TV2 | 24162074 | Nguyễn Anh Minh | [@monmon89hg](https://github.com/monmon89hg) | Khởi tạo Android Core, Base UI, quản lý tài khoản, tìm kiếm và thêm người dùng bằng số điện thoại, Unit Test Auth và User |
| TV3 | 24110152 | Nguyễn Quốc An | [@NguyenAn220206](https://github.com/NguyenAn220206) | Danh sách hội thoại, tìm kiếm tin nhắn, chat trực tiếp 1-1 realtime, xử lý xoay màn hình và Unit Test Chat |
| TV4 | Đang cập nhật | Trác Quốc Khang | [@qk236](https://github.com/qk236) | Chat nhóm, gửi tin nhắn multimedia ảnh, video, ghi âm và tệp tin đính kèm, Unit Test Group và Media |
| TV5 | Đang cập nhật | Kiều Anh Quỳnh | [@anhquynhxnc-coder](https://github.com/anhquynhxnc-coder) | Hỗ trợ đa ngôn ngữ Việt và Anh, chức năng sáng tạo gọi điện, tổng hợp Unit Test, xuất APK, chụp ảnh chức năng và báo cáo Word |

## 2. Các phân hệ chính

- **Quản lý tài khoản và kết nối qua số điện thoại:** đăng ký, đăng nhập, đăng xuất, cập nhật hồ sơ cá nhân, ảnh đại diện; tìm kiếm và thêm người dùng bằng số điện thoại.
- **Chat trực tiếp 1-1 và tìm kiếm:** nhắn tin văn bản thời gian thực qua WebSocket, hiển thị trạng thái tin nhắn và tìm kiếm hội thoại hoặc tin nhắn.
- **Chat nhóm:** tạo nhóm, quản lý thành viên, đổi tên nhóm và trao đổi tin nhắn nhóm thời gian thực.
- **Chức năng nâng cao:** hỗ trợ đa ngôn ngữ Tiếng Việt và Tiếng Anh, gửi tin nhắn đa phương tiện và tệp tin đính kèm, giữ nguyên trạng thái dữ liệu và giao diện khi xoay màn hình.
- **Chức năng sáng tạo:** gọi điện trực tiếp giữa các người dùng.
- **Chất lượng và kiểm thử:** giao diện rõ ràng, đồng nhất; Unit Test cho từng phân hệ chạy đạt toàn bộ.

## 3. Công nghệ dự kiến sử dụng

| Thành phần | Công nghệ | Vai trò trong hệ thống |
| --- | --- | --- |
| Ngôn ngữ | Kotlin | Phát triển ứng dụng di động trên Android Studio |
| Kiến trúc Android | MVVM, ViewModel, LiveData hoặc StateFlow | Tách biệt giao diện và logic, giữ trạng thái khi xoay màn hình, dễ viết Unit Test |
| Giao tiếp mạng | Retrofit, OkHttp, Socket.io Client hoặc WebSocket | Gọi REST API và truyền tin nhắn thời gian thực |
| Lưu trữ và hiển thị ảnh | Glide hoặc Coil | Tải và hiển thị ảnh đại diện, ảnh đính kèm |
| Backend và CSDL | Đang cập nhật | Xử lý API, Socket Server, lưu dữ liệu người dùng và tin nhắn |
| Chức năng gọi điện | Đang cập nhật | Truyền tải âm thanh hoặc hình ảnh thời gian thực |
| Kiểm thử | JUnit, Mockk hoặc Mockito | Viết và chạy Unit Test trên toàn bộ phân hệ |

## 4. Cấu trúc thư mục

```text
ChatApp_GROUP2/
├── .gitignore                     # Loại trừ build, node_modules, keystore và keystore.properties
├── README.md                      # Tài liệu giới thiệu và phân công dự án
├── android/                       # Mã nguồn ứng dụng Android Studio và Unit Test
├── backend/                       # Mã nguồn máy chủ Backend
├── docs/
│   ├── images/                    # Ảnh minh họa và logo HCMUTE
│   ├── screenshots/               # Ảnh chụp màn hình các chức năng
│   └── Bao_Cao_Nhom02.docx        # Báo cáo Word nộp bài
└── release/                       # Chứa tệp APK phát hành
```

## 5. Hướng dẫn cài đặt và chạy thử

### Backend
Đang cập nhật theo công nghệ nhóm lựa chọn.

### Android Studio
1. Mở Android Studio, chọn **Open** và trỏ tới thư mục `android`.
2. Chờ Gradle đồng bộ hoàn tất và cấu hình địa chỉ kết nối Backend.
3. Chọn máy ảo hoặc thiết bị Android thật và nhấn **Run**.

### Chạy Unit Test
Mở Terminal tại thư mục `android` và chạy lệnh:

```powershell
.\gradlew test
```

## 6. Liêm chính học thuật và khai báo sử dụng AI

Nhóm cam kết không sao chép mã nguồn, database schema hay thiết kế API của các nhóm khác.

Nếu sử dụng công cụ AI để hỗ trợ học tập trong quá trình làm đồ án, nhóm sẽ ghi rõ từng phần đã sử dụng tại mục này và trong báo cáo Word. Thành viên merge mã nguồn chịu trách nhiệm nắm vững logic và giải thích chi tiết trong buổi vấn đáp.

- Các phần có sử dụng AI hỗ trợ: Đang cập nhật trong quá trình phát triển.

## 7. Quy trình làm việc nhóm trên GitHub

Mỗi thành viên sử dụng tài khoản GitHub cá nhân để đảm bảo minh bạch lịch sử commit và Pull Request:

- `main`: nhánh ổn định để đóng gói và nộp bài.
- `develop`: nhánh tích hợp code chung của cả nhóm.
- `feat/*`: nhánh phát triển riêng theo từng phân công bên trên.

### Quy tắc phối hợp
1. Không push trực tiếp vào `main` hoặc `develop`.
2. Tạo nhánh mới từ `develop`, hoàn thành chức năng kèm Unit Test rồi tạo Pull Request vào `develop`.
3. Nhóm trưởng hoặc thành viên khác kiểm tra và duyệt trước khi merge.
4. Trước khi nén nộp bài theo định dạng `Group02_MSSV1_MSSV2_MSSV3_MSSV4_MSSV5.zip`, kiểm tra giữ lại thư mục `.git` và xóa sạch `build`, `node_modules`, `keystore`, `keystore.properties`.

## 8. Tài liệu và sản phẩm bàn giao

- Ảnh chụp màn hình chức năng: `docs/screenshots` - Đang cập nhật
- Báo cáo Word: `docs/Bao_Cao_Nhom02.docx` - Đang cập nhật
- Tệp APK cài đặt: `release` - Đang cập nhật
