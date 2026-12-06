<p align="center">
  <a href="https://hcmute.edu.vn/gioi-thieu/bo-nhan-dien">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/images/hcm-ute-dark.png">
      <img src="docs/images/hcm-ute.png" alt="Logo Trường Đại học Công nghệ Kỹ thuật Thành phố Hồ Chí Minh (HCM-UTE)" width="128">
    </picture>
  </a>
</p>

<h1 align="center">Chat App · Nhóm 02</h1>

<p align="center">
  Đồ án cuối kỳ môn <strong>Lập trình di động Android</strong><br>
  Trường Đại học Công nghệ Kỹ thuật Thành phố Hồ Chí Minh<br>
  Năm học 2026–2027 · Giảng viên hướng dẫn <strong>Thầy Bang Nguyen</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android">
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Architecture-MVVM-02569B?style=flat-square" alt="MVVM">
  <img src="https://img.shields.io/badge/Backend-Firebase-FFCA28?style=flat-square&logo=firebase&logoColor=black" alt="Firebase">
</p>

<p align="center">
  <a href="#1-thành-viên-và-phân-công">Phân công</a> ·
  <a href="https://github.com/monmon89hg/ChatApp_GROUP2/issues">Issues</a> ·
  <a href="https://github.com/monmon89hg/ChatApp_GROUP2/pulls">Pull requests</a>
</p>

---

Ứng dụng nhắn tin Android viết bằng **Kotlin**, tổ chức theo **MVVM** và dùng **Firebase** để xác thực và đồng bộ dữ liệu thời gian thực.

> [!NOTE]
> Dự án đang ở giai đoạn khởi tạo Android và Firebase. Checklist, phụ thuộc và tiêu chí nghiệm thu được theo dõi trong từng issue.

## 1. Thành viên và phân công

| Thành viên phụ trách | MSSV | Phạm vi công việc | Review chính | Issue |
| :--- | :---: | :--- | :--- | :---: |
| **TV1 · Nhóm trưởng**<br>Trần Phạm Đình Hoàng · [@Hoangzno1](https://github.com/Hoangzno1) | `24162036` | Cấu hình Firebase, chốt cấu trúc dữ liệu, query và index. Viết Security Rules và test phân quyền. Điều phối tích hợp, CI, xuất APK và đóng gói ZIP cuối. | Nguyễn Anh Minh · [@monmon89hg](https://github.com/monmon89hg) | [#2](https://github.com/monmon89hg/ChatApp_GROUP2/issues/2) |
| **TV2**<br>Nguyễn Anh Minh · [@monmon89hg](https://github.com/monmon89hg) | `24162074` | Khởi tạo dự án Android, Gradle, giao diện và điều hướng dùng chung. Phụ trách đăng nhập OTP, phiên, hồ sơ và tìm/thêm người bằng số điện thoại. | Nguyễn Quốc An · [@NguyenAn220206](https://github.com/NguyenAn220206) | [#3](https://github.com/monmon89hg/ChatApp_GROUP2/issues/3) |
| **TV3**<br>Nguyễn Quốc An · [@NguyenAn220206](https://github.com/NguyenAn220206) | `24110152` | Danh sách hội thoại, nhắn tin 1–1 realtime, tìm hội thoại và tin nhắn. Phụ trách màn chat dùng chung và giữ trạng thái như nháp, từ khóa và vị trí cuộn khi xoay màn hình. | Kiều Anh Quỳnh · [@anhquynhxnc-coder](https://github.com/anhquynhxnc-coder) | [#4](https://github.com/monmon89hg/ChatApp_GROUP2/issues/4) |
| **TV4**<br>Trác Quốc Khang · [@qk236](https://github.com/qk236) | _Đang cập nhật_ | Tạo nhóm, đổi tên, quản lý quyền thành viên và tích hợp chat nhóm. Phụ trách gửi, mở và xử lý lỗi khi đính kèm ảnh, video, ghi âm và tệp. | Trần Phạm Đình Hoàng · [@Hoangzno1](https://github.com/Hoangzno1) | [#5](https://github.com/monmon89hg/ChatApp_GROUP2/issues/5) |
| **TV5**<br>Kiều Anh Quỳnh · [@anhquynhxnc-coder](https://github.com/anhquynhxnc-coder) | _Đang cập nhật_ | Tích hợp giao diện Việt–Anh và gọi 1–1 theo thứ tự thoại rồi video. Tổng hợp báo cáo Word và ảnh chức năng từ cả nhóm, điều phối diễn tập và xác nhận APK demo. | Trác Quốc Khang · [@qk236](https://github.com/qk236) | [#6](https://github.com/monmon89hg/ChatApp_GROUP2/issues/6) |

Mỗi thành viên kiểm thử phân hệ của mình, đính kèm kết quả vào PR và tự demo phần đã triển khai. Người review chính kiểm tra phạm vi, kết quả kiểm thử và khả năng tích hợp.

## 2. Các phân hệ chính

- **Tài khoản và tìm người.** Xác thực OTP, cập nhật hồ sơ và thêm liên hệ theo số điện thoại đã chuẩn hóa.
- **Chat 1–1 và chat nhóm.** Danh sách hội thoại, nhắn tin realtime, tìm kiếm, quản lý thành viên và gửi ảnh, video, ghi âm hoặc tệp.
- **Trải nghiệm Android.** Giao diện Việt–Anh, hỗ trợ xoay màn hình và lưu trạng thái đang thao tác.
- **Cuộc gọi 1–1.** Hoàn thiện thoại hai chiều cho mốc demo đầu, sau đó tích hợp video theo issue [#6](https://github.com/monmon89hg/ChatApp_GROUP2/issues/6).

## 3. Kiến trúc và công nghệ

```mermaid
flowchart LR
    subgraph Android["Ứng dụng Android · Kotlin"]
        UI["Activity / Fragment + XML"] --> VM["ViewModel"]
        VM --> Repo["Repository"]
    end
    subgraph Cloud["Firebase và dịch vụ tích hợp"]
        Auth["Firebase Authentication"]
        DB[("Cloud Firestore")]
        Media[("Lưu trữ đa phương tiện")]
    end
    Repo --> Auth
    Repo --> DB
    Repo --> Media
```

| Thành phần | Thiết kế |
| :--- | :--- |
| Màn hình | Activity/Fragment, XML, ViewBinding và Navigation. ViewModel quản lý trạng thái để hỗ trợ thay đổi cấu hình. |
| Dữ liệu | Firebase Phone Auth cho phiên xác thực. Cloud Firestore đồng bộ hội thoại, tin nhắn và metadata, thực thi quyền truy cập qua Security Rules. |
| Tệp và cuộc gọi | Dịch vụ lưu trữ được chốt trong [#2](https://github.com/monmon89hg/ChatApp_GROUP2/issues/2) và [#5](https://github.com/monmon89hg/ChatApp_GROUP2/issues/5). Giải pháp realtime cho cuộc gọi được chốt trong [#6](https://github.com/monmon89hg/ChatApp_GROUP2/issues/6). |
| Kiểm thử | Unit test theo phân hệ bằng repository giả lập. Kiểm thử quyền Firebase bằng Emulator. Kiểm thử các luồng chat và gọi trên ít nhất hai thiết bị. |

TV2 bàn giao UID của người đã chọn để TV3 mở chat. TV3 bàn giao `conversationId` và màn chat dùng chung để TV4 tích hợp nhóm/media và TV5 gắn cuộc gọi. TV1 điều phối việc chốt cấu trúc dữ liệu và bảng phân quyền với các phân hệ trước khi ghép PR.

## 4. Cấu trúc thư mục

Cấu trúc dự kiến sau khi tích hợp các phân hệ.

```text
ChatApp_GROUP2/
├── .github/workflows/             # Build, unit test và lint
├── .gitignore
├── README.md
├── android/                       # Project Android Studio và Gradle Wrapper
│   └── app/src/                   # Mã nguồn và test của ứng dụng
├── docs/
│   ├── architecture.md            # Kiến trúc, hợp đồng dữ liệu và phân quyền
│   ├── images/                    # Logo HCM-UTE cho nền sáng và nền tối
│   ├── screenshots/               # Ảnh chức năng
│   └── Bao_Cao_Nhom02.docx        # Báo cáo Word
├── firebase/                      # Cấu hình, Security Rules, indexes và test Emulator
└── release/                       # APK bàn giao
```

## 5. Cài đặt và kiểm thử

Hướng dẫn này áp dụng sau khi project Android trong [#3](https://github.com/monmon89hg/ChatApp_GROUP2/issues/3) được tích hợp. Dùng Android Studio và JDK tương thích với Gradle Wrapper của nhóm.

1. Clone repository.

   ```bash
   git clone https://github.com/monmon89hg/ChatApp_GROUP2.git
   ```

2. Mở thư mục `android/` trong Android Studio.
3. Đặt `google-services.json` của Firebase project dev vào `android/app/`. Dùng cấu hình khớp với `applicationId` theo hướng dẫn ở [#2](https://github.com/monmon89hg/ChatApp_GROUP2/issues/2).
4. Đồng bộ Gradle và chọn thiết bị thật hoặc emulator để chạy.

Chạy build, unit test và lint từ thư mục `android/` trước khi mở PR.

**Windows (PowerShell)**

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

**macOS / Linux**

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

## 6. Quy trình làm việc trên GitHub

1. Minh và Hoàng phối hợp thiết lập nhánh tích hợp `develop` và quy tắc bảo vệ nhánh trong [#2](https://github.com/monmon89hg/ChatApp_GROUP2/issues/2). `main` là nhánh ổn định để phát hành.
2. Mỗi thành viên dùng tài khoản cá nhân, tách nhánh `feat/tvN-ten-viec` từ `develop` và mở PR vào `develop`. Gắn số issue, kết quả test và các bước kiểm tra tay vào mô tả PR.
3. Người review trong bảng kiểm tra PR. Yêu cầu ít nhất một approval từ người khác và chạy các kiểm tra đã thiết lập. Thay đổi trên `main` và `develop` đi qua PR.
4. Khi đóng bản nộp, TV1 chốt PR từ `develop` vào `main` và kiểm tra APK demo cùng TV5.

## 7. Sản phẩm bàn giao

| Hạng mục | Đường dẫn dự kiến | Phụ trách |
| :--- | :--- | :--- |
| Mã nguồn Android và cấu hình backend Firebase | `android/` và `firebase/` | Cả nhóm triển khai · TV1 kiểm tra bản tích hợp |
| Ảnh chụp chức năng | `docs/screenshots/` | Mỗi thành viên chụp phần mình · TV5 tổng hợp |
| Báo cáo Word và kịch bản demo | `docs/Bao_Cao_Nhom02.docx` | TV5 tổng hợp · cả nhóm chuẩn bị phần vấn đáp |
| APK và ZIP bản nộp | `release/` và tệp ZIP bàn giao | TV1 đóng gói · TV5 kiểm tra APK demo |

Đặt tên ZIP theo mẫu `Group02_MSSV1_MSSV2_MSSV3_MSSV4_MSSV5.zip`. Giữ thư mục `.git` và loại trừ `build/`, `node_modules/`, tệp keystore và `keystore.properties`. Theo dõi hạn nộp và lịch thuyết trình trên LMS.

## 8. Liêm chính học thuật và khai báo AI

Nhóm cam kết không sao chép mã nguồn, cấu trúc dữ liệu hoặc thiết kế API của nhóm khác. Thành viên merge mã nguồn có sử dụng AI cần giải thích được phần đó khi vấn đáp.

- **Phần đã dùng AI.** Đối chiếu rubric, lập 5 issue và biên tập README. Thành viên cập nhật khai báo tương ứng trong README hoặc báo cáo khi sử dụng AI cho công việc của mình.
- **Nguồn logo.** [Bộ nhận diện thương hiệu chính thức của HCM-UTE](https://hcmute.edu.vn/gioi-thieu/bo-nhan-dien).
