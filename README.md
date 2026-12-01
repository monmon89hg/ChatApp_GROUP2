<p align="center">
  <img src="docs/images/ute_logo.png" alt="Logo HCMUTE" width="100">
</p>

<h1 align="center">Chat App</h1>

<p align="center">
  Đồ án cuối kỳ môn <strong>Lập trình di động Android</strong><br>
  <strong>Nhóm 02</strong> · Năm học 2026–2027<br>
  Giảng viên hướng dẫn: <strong>Thầy Bang Nguyen</strong> — Senior Solution Architect, FPT Software
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android">
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Architecture-MVVM-02569B?style=flat-square" alt="MVVM">
  <img src="https://img.shields.io/badge/Backend-Firebase-FFCA28?style=flat-square&logo=firebase&logoColor=black" alt="Firebase">
  <img src="https://img.shields.io/badge/Status-In%20Progress-F59E0B?style=flat-square" alt="Status">
</p>

---

Ứng dụng di động nhắn tin tức thời phát triển trên nền tảng **Android Kotlin** theo kiến trúc **MVVM**, sử dụng **Firebase** (Firebase Authentication và Cloud Firestore) làm nền tảng xác thực và đồng bộ dữ liệu thời gian thực (không xây dựng máy chủ Backend riêng). Hệ thống hỗ trợ nhắn tin trực tiếp 1-1, chat nhóm, tìm kiếm và kết bạn bằng số điện thoại, gửi tệp tin đa phương tiện, đa ngôn ngữ, xử lý xoay màn hình và cuộc gọi thoại/video.

> [!NOTE]
> **Trạng thái hiện tại:** Đang khởi tạo repository, cấu hình Firebase, thiết lập cấu trúc dự án Android và phân chia module phát triển cho 5 thành viên.

- **Repository:** [monmon89hg/ChatApp_GROUP2](https://github.com/monmon89hg/ChatApp_GROUP2)
- **Nền tảng dữ liệu:** Firebase (Authentication & Cloud Firestore)
- **Bản phát hành APK:** Lưu tại thư mục [`release/`](release) khi hoàn thành

### Mục lục

1. [Thành viên và phân công](#1-thành-viên-và-phân-công)
2. [Các phân hệ chính](#2-các-phân-hệ-chính)
3. [Kiến trúc và công nghệ sử dụng](#3-kiến-trúc-và-công-nghệ-sử-dụng)
4. [Cấu trúc thư mục](#4-cấu-trúc-thư-mục)
5. [Hướng dẫn cài đặt và chạy thử](#5-hướng-dẫn-cài-đặt-và-chạy-thử)
6. [Liêm chính học thuật và khai báo sử dụng AI](#6-liêm-chính-học-thuật-và-khai-báo-sử-dụng-ai)
7. [Quy trình làm việc nhóm trên GitHub](#7-quy-trình-làm-việc-nhóm-trên-github)
8. [Tài liệu và sản phẩm bàn giao](#8-tài-liệu-và-sản-phẩm-bàn-giao)

---

## 1. Thành viên và phân công

| Thành viên | MSSV | Họ và tên | GitHub | Nhiệm vụ phụ trách |
| :--- | :---: | :--- | :--- | :--- |
| **TV1 - Nhóm trưởng** | `24162036` | Trần Phạm Đình Hoàng | [@Hoangzno1](https://github.com/Hoangzno1) | Cấu hình Firebase, thiết kế cấu trúc Cloud Firestore & Security Rules, quản lý Git, review Pull Request, hỗ trợ Unit Test và đóng gói nộp bài |
| **TV2** | `24162074` | Nguyễn Anh Minh | [@monmon89hg](https://github.com/monmon89hg) | Khởi tạo Android Core, Base UI, quản lý tài khoản, tìm kiếm và thêm người dùng bằng số điện thoại, Unit Test Auth và User |
| **TV3** | `24110152` | Nguyễn Quốc An | [@NguyenAn220206](https://github.com/NguyenAn220206) | Danh sách hội thoại, tìm kiếm tin nhắn, chat trực tiếp 1-1 realtime, xử lý xoay màn hình và Unit Test Chat |
| **TV4** | _Đang cập nhật_ | Trác Quốc Khang | [@qk236](https://github.com/qk236) | Chat nhóm, gửi tin nhắn multimedia ảnh, video, ghi âm và tệp tin đính kèm, Unit Test Group và Media |
| **TV5** | _Đang cập nhật_ | Kiều Anh Quỳnh | [@anhquynhxnc-coder](https://github.com/anhquynhxnc-coder) | Hỗ trợ đa ngôn ngữ Việt và Anh, chức năng sáng tạo gọi điện, tổng hợp Unit Test, xuất APK, chụp ảnh chức năng và báo cáo Word |

---

## 2. Các phân hệ chính

- **Quản lý tài khoản và kết nối qua số điện thoại:** Đăng ký, đăng nhập, đăng xuất qua Firebase Authentication; cập nhật hồ sơ cá nhân, ảnh đại diện; tìm kiếm và thêm người dùng bằng số điện thoại.
- **Chat trực tiếp 1-1 và tìm kiếm:** Nhắn tin văn bản thời gian thực qua Cloud Firestore, hiển thị trạng thái tin nhắn và tìm kiếm hội thoại hoặc tin nhắn.
- **Chat nhóm:** Tạo nhóm, quản lý thành viên, đổi tên nhóm và trao đổi tin nhắn nhóm thời gian thực.
- **Chức năng nâng cao:** Hỗ trợ đa ngôn ngữ Tiếng Việt và Tiếng Anh, gửi tin nhắn đa phương tiện và tệp tin đính kèm, giữ nguyên trạng thái dữ liệu và giao diện khi xoay màn hình.
- **Chức năng sáng tạo:** Gọi điện thoại/video trực tiếp giữa các người dùng.
- **Chất lượng và kiểm thử:** Giao diện rõ ràng, đồng nhất; Unit Test cho từng phân hệ chạy đạt toàn bộ.

---

## 3. Kiến trúc và công nghệ sử dụng

### Sơ đồ kiến trúc tổng quan

```mermaid
flowchart LR
    subgraph Android["Android Client (Kotlin · MVVM)"]
        UI["UI Layer (Activity / Fragment)"]
        VM["ViewModel (StateFlow / LiveData)"]
        Repo["Repository"]
        UI <--> VM <--> Repo
    end

    subgraph Cloud["Firebase & Cloud Services"]
        Auth["Firebase Authentication"]
        FS[("Cloud Firestore (Realtime)")]
        Storage[("Media Storage (Cloudinary / Storage)")]
    end

    Repo <--> Auth
    Repo <-- "Snapshot Listener" --> FS
    Repo <--> Storage
```

### Công nghệ dự kiến sử dụng

| Thành phần | Công nghệ | Vai trò trong hệ thống |
| :--- | :--- | :--- |
| Ngôn ngữ | Kotlin | Phát triển ứng dụng di động trên Android Studio |
| Kiến trúc Android | MVVM, ViewModel, LiveData / StateFlow | Tách biệt giao diện và logic, giữ trạng thái khi xoay màn hình, dễ viết Unit Test |
| Xác thực người dùng | Firebase Authentication | Đăng ký, đăng nhập, quản lý phiên người dùng |
| Cơ sở dữ liệu Realtime | Cloud Firestore | Lưu trữ người dùng, hội thoại, tin nhắn và đồng bộ thời gian thực |
| Lưu trữ đa phương tiện | Cloudinary / Firebase Storage | Lưu trữ ảnh đại diện, ảnh, video, ghi âm và tệp tin đính kèm |
| Hiển thị ảnh | Glide / Coil | Tải và hiển thị ảnh đại diện, ảnh đính kèm |
| Chức năng gọi điện | _Đang cập nhật_ | Truyền tải âm thanh hoặc hình ảnh thời gian thực (VD: WebRTC / ZegoCloud / Agora) |
| Kiểm thử | JUnit, MockK / Mockito | Viết và chạy Unit Test trên toàn bộ phân hệ |

---

## 4. Cấu trúc thư mục

```text
ChatApp_GROUP2/
├── .gitignore                     # Loại trừ build, keystore và keystore.properties
├── README.md                      # Tài liệu giới thiệu và phân công dự án
├── android/                       # Mã nguồn ứng dụng Android Studio và Unit Test
├── docs/
│   ├── images/                    # Ảnh minh họa và logo HCMUTE
│   ├── screenshots/               # Ảnh chụp màn hình các chức năng
│   └── Bao_Cao_Nhom02.docx        # Báo cáo Word nộp bài
└── release/                       # Chứa tệp APK phát hành
```

---

## 5. Hướng dẫn cài đặt và chạy thử

### Yêu cầu môi trường
- **Android Studio:** Phiên bản mới nhất (hỗ trợ Kotlin & Gradle)
- **JDK:** 17 trở lên
- **Thiết bị:** Android Emulator hoặc thiết bị Android thật (bật USB Debugging)

### Cấu hình và chạy trên Android Studio
1. Clone repository về máy:
   ```bash
   git clone https://github.com/monmon89hg/ChatApp_GROUP2.git
   ```
2. Mở **Android Studio**, chọn **Open** và trỏ tới thư mục `android/`.
3. Tải tệp cấu hình `google-services.json` từ **Firebase Console** và đặt vào thư mục `android/app/` (nếu chưa có sẵn trong dự án).
4. Chờ Gradle đồng bộ hoàn tất, chọn máy ảo hoặc thiết bị Android thật và nhấn **Run**.

### Chạy Unit Test
Mở Terminal tại thư mục `android/` và chạy lệnh:

- **Windows (PowerShell):**
  ```powershell
  .\gradlew test
  ```
- **macOS / Linux:**
  ```bash
  ./gradlew test
  ```

---

## 6. Liêm chính học thuật và khai báo sử dụng AI

Nhóm cam kết không sao chép mã nguồn, cấu trúc dữ liệu Firestore hay thiết kế giao diện của các nhóm khác.

Nếu sử dụng công cụ AI để hỗ trợ học tập trong quá trình làm đồ án, nhóm sẽ ghi rõ từng phần đã sử dụng tại mục này và trong báo cáo Word. Thành viên merge mã nguồn chịu trách nhiệm nắm vững logic và giải thích chi tiết trong buổi vấn đáp.

- **Các phần có sử dụng AI hỗ trợ:** _Đang cập nhật trong quá trình phát triển._

---

## 7. Quy trình làm việc nhóm trên GitHub

Mỗi thành viên sử dụng tài khoản GitHub cá nhân để đảm bảo minh bạch lịch sử commit và Pull Request:

- `main`: nhánh ổn định để đóng gói và nộp bài.
- `develop`: nhánh tích hợp code chung của cả nhóm.
- `feat/*`: nhánh phát triển riêng theo từng phân công bên trên.

### Quy tắc phối hợp
1. Không push trực tiếp vào `main` hoặc `develop`.
2. Tạo nhánh mới từ `develop`, hoàn thành chức năng kèm Unit Test rồi tạo Pull Request vào `develop`.
3. Nhóm trưởng hoặc thành viên khác kiểm tra và duyệt trước khi merge.
4. Trước khi nén nộp bài theo định dạng `Group02_MSSV1_MSSV2_MSSV3_MSSV4_MSSV5.zip`, kiểm tra giữ lại thư mục `.git` và xóa sạch `build`, `keystore`, `keystore.properties`.

---

## 8. Tài liệu và sản phẩm bàn giao

| Hạng mục | Đường dẫn | Trạng thái |
| :--- | :--- | :---: |
| Ảnh chụp màn hình chức năng | `docs/screenshots/` | Đang cập nhật |
| Báo cáo Word | `docs/Bao_Cao_Nhom02.docx` | Đang cập nhật |
| Tệp APK cài đặt | `release/` | Đang cập nhật |
