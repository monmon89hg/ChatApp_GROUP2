<p align="center">
  <a href="https://hcmute.edu.vn/gioi-thieu/bo-nhan-dien">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/images/hcm-ute-dark.png">
      <img src="docs/images/hcm-ute.png" width="84" alt="Trường Đại học Công nghệ Kỹ thuật Thành phố Hồ Chí Minh">
    </picture>
  </a>
</p>

<h1 align="center">ChatApp · Nhóm 02</h1>

<p align="center">
  Nhắn tin riêng và theo nhóm, chia sẻ đa phương tiện và gọi 1–1 trên Android.<br>
  <strong>Đồ án Lập trình di động · HCM-UTE · Năm học 2026–2027</strong><br>
  Trường Đại học Công nghệ Kỹ thuật Thành phố Hồ Chí Minh<br>Giảng viên hướng dẫn · Thầy Bang Nguyen
</p>

<p align="center">
  <a href="https://github.com/monmon89hg/ChatApp_GROUP2/actions/workflows/ci.yml?query=branch%3Adevelop"><img alt="CI trên develop" src="https://github.com/monmon89hg/ChatApp_GROUP2/actions/workflows/ci.yml/badge.svg?branch=develop"></a>
  <img alt="Android 8.0 trở lên" src="https://img.shields.io/badge/Android-8.0%2B-18845A?logo=android&amp;logoColor=white">
  <img alt="Java 11" src="https://img.shields.io/badge/Java-11-B72453">
  <img alt="Giao diện tiếng Việt và tiếng Anh" src="https://img.shields.io/badge/Ng%C3%B4n_ng%E1%BB%AF-VI_%C2%B7_EN-475569">
</p>

<p align="center">
  <a href="#4-chạy-ứng-dụng">Chạy nhanh</a> ·
  <a href="#2-tính-năng">Tính năng</a> ·
  <a href="#3-kiến-trúc">Kiến trúc</a> ·
  <a href="#5-kiểm-thử">Kiểm thử</a> ·
  <a href="#1-thành-viên-và-phân-công">Thành viên</a>
</p>

<p align="center">
  <a href="docs/screenshots/chatapp/contacts.png"><img src="docs/screenshots/chatapp/contacts.png" width="29%" alt="Danh bạ với tìm kiếm và mã QR"></a>
  <a href="docs/screenshots/chatapp/conversation.png"><img src="docs/screenshots/chatapp/conversation.png" width="29%" alt="Hội thoại có ảnh và trình phát ghi âm trong tin nhắn"></a>
  <a href="docs/screenshots/chatapp/message-actions.png"><img src="docs/screenshots/chatapp/message-actions.png" width="29%" alt="Nhấn giữ tin nhắn để chọn cảm xúc hoặc trả lời"></a>
</p>

<p align="center"><em>ChatApp Local trên máy ảo Android · Ảnh minh họa từ bản giao diện của PR #34</em></p>

## 1. Thành viên và phân công

| Thành viên phụ trách | MSSV | Phạm vi công việc | Review chính | Issue |
| :--- | :---: | :--- | :--- | :---: |
| **TV1 · Nhóm trưởng**<br>Trần Phạm Đình Hoàng · [@Hoangzno1](https://github.com/Hoangzno1) | `24162036` | Danh sách hội thoại, nhắn tin 1–1 realtime, tìm hội thoại và tin nhắn. Phụ trách màn chat dùng chung và giữ trạng thái như nháp, từ khóa và vị trí cuộn khi xoay màn hình. | Nguyễn Anh Minh · [@monmon89hg](https://github.com/monmon89hg) | [#2](https://github.com/monmon89hg/ChatApp_GROUP2/issues/2) |
| **TV2**<br>Nguyễn Anh Minh · [@monmon89hg](https://github.com/monmon89hg) | `24162074` | Khởi tạo dự án Android, Gradle, giao diện và điều hướng dùng chung. Phụ trách đăng nhập OTP bằng số test, khôi phục phiên, hồ sơ và tìm/thêm người bằng số điện thoại. | Nguyễn Quốc An · [@NguyenAn220206](https://github.com/NguyenAn220206) | [#3](https://github.com/monmon89hg/ChatApp_GROUP2/issues/3) |
| **TV3**<br>Nguyễn Quốc An · [@NguyenAn220206](https://github.com/NguyenAn220206) | `24110152` | Phụ trách cấu hình backend Firebase và Supabase, thống nhất cấu trúc dữ liệu, truy vấn và index. Thiết kế Security Rules, kiểm thử phân quyền và kiểm soát truy cập ảnh đại diện, ảnh, video, ghi âm và tệp. Thiết lập GitHub Actions CI, xử lý lỗi và điều phối tích hợp. Phối hợp kiểm thử toàn bộ ứng dụng, xuất APK. | Kiều Anh Quỳnh · [@anhquynhxnc-coder](https://github.com/anhquynhxnc-coder) | [#4](https://github.com/monmon89hg/ChatApp_GROUP2/issues/4) |
| **TV4**<br>Trác Quốc Khang · [@qk236](https://github.com/qk236) | `24162057` | Tạo nhóm, đổi tên, quản lý quyền thành viên và tích hợp chat nhóm. Phụ trách gửi, mở và xử lý lỗi khi đính kèm ảnh, video, ghi âm và tệp. | Trần Phạm Đình Hoàng · [@Hoangzno1](https://github.com/Hoangzno1) | [#5](https://github.com/monmon89hg/ChatApp_GROUP2/issues/5) |
| **TV5**<br>Kiều Anh Quỳnh · [@anhquynhxnc-coder](https://github.com/anhquynhxnc-coder) | `24162104` | Tích hợp giao diện Việt–Anh, gọi thoại và video 1–1 qua Agora. Tổng hợp báo cáo Word và ảnh chức năng từ cả nhóm, điều phối diễn tập và xác nhận APK demo. | Trác Quốc Khang · [@qk236](https://github.com/qk236) | [#6](https://github.com/monmon89hg/ChatApp_GROUP2/issues/6) |

Mỗi thành viên kiểm thử phân hệ của mình, đính kèm kết quả vào PR và tự demo phần đã triển khai. Người review chính kiểm tra phạm vi, kết quả kiểm thử và khả năng tích hợp.

## 2. Tính năng

| Phân hệ | Thao tác trên Android |
| --- | --- |
| Tài khoản | Đăng nhập OTP bằng số thử nghiệm, khôi phục phiên, cập nhật tên và ảnh đại diện. Đổi tiếng Việt hoặc tiếng Anh trong **Cá nhân**. |
| Bạn bè | Tìm người bằng số điện thoại hoặc mã QR. Gửi và hủy lời mời, chấp nhận hoặc từ chối trong **Thông báo kết bạn**. Khi chấp nhận, cả hai danh bạ cùng được cập nhật. |
| Hộp thư | Hội thoại nhóm và bạn bè nằm trong **Tin nhắn**. Chat riêng đã có tin với người ngoài danh bạ nằm trong **Tin nhắn từ người lạ**. Hủy kết bạn giữ lại lịch sử trò chuyện. |
| Hội thoại | Nhắn tin thời gian thực, tìm kiếm trong dữ liệu đã tải, giữ bản nháp khi xoay màn hình. Ghim hội thoại và chọn hình nền riêng trên thiết bị. |
| Tương tác | Nhấn giữ tin để thả cảm xúc, trả lời hoặc thu hồi tin của mình. Theo dõi trạng thái hoạt động, đang nhập và đã xem. |
| Nhóm | Tìm và chọn thành viên, tạo nhóm tối đa 20 người, gợi ý tên theo danh sách đã chọn. Chủ nhóm có thể đổi tên, thêm hoặc xóa thành viên và đóng nhóm khi chỉ còn mình. |
| Đa phương tiện | Chọn ảnh, xem video, nghe ghi âm ngay trong chat, đọc PDF và mở thư viện từ **ⓘ → Ảnh, video và tệp**. Hàng đợi giữ thứ tự gửi theo hội thoại và hỗ trợ thử lại khi có mạng. |
| Cuộc gọi | Gọi thoại hoặc video 1–1, xem ảnh đại diện, bật hoặc tắt mic, loa và camera, đổi camera trước hoặc sau. Mở lịch sử để gọi lại. |
| Thông báo | Đăng ký nhận thông báo tin nhắn cho tài khoản trên thiết bị từ menu **Tin nhắn**. |

### Mã đã tích hợp và cấu hình đang chạy

Ba thay đổi gần nhất trên `develop` gồm [quản lý nhóm và tệp #35](https://github.com/monmon89hg/ChatApp_GROUP2/pull/35), [giao diện cuộc gọi #37](https://github.com/monmon89hg/ChatApp_GROUP2/pull/37) và [kết bạn, hộp thư người lạ #39](https://github.com/monmon89hg/ChatApp_GROUP2/pull/39).

**Đối chiếu Firebase dev ngày 23/12/2026**

| Hạng mục | Kết quả đối chiếu |
| --- | --- |
| Truy vấn và trạng thái | Bốn chỉ mục tổng hợp cho danh sách hội thoại, thư viện, cuộc gọi đến và cuộc gọi đi đều `READY`. Đã có quy tắc cho `friendRequests`, `presence` và `signals`. |
| Ghi dữ liệu | [Rules trong repo](firebase/firestore.rules) đã hỗ trợ cảm xúc, trả lời, thu hồi và đóng nhóm. Cần đồng bộ những quyền này lên dev trước khi demo trực tuyến. |
| Thông báo đẩy | Dev còn cần quyền ghi `pushDevices` và [chỉ mục nhóm bộ sưu tập](firebase/firestore.indexes.json) cho `messages.createdAt`. Bật `CHAT_PUSH_ENABLED=true` trên một tiến trình máy chủ có quyền gửi FCM và thử nhận trên thiết bị thứ hai. |
| Gọi thoại và video | Cần máy chủ cấp token kết nối được với cả Firebase và Agora. Kiểm thử mô phỏng chỉ xác nhận logic cấp token. Cần thử gọi thực tế giữa hai thiết bị để xác nhận âm thanh và hình ảnh. |

<details>
<summary>Định dạng và giới hạn tệp</summary>

| Nội dung | Định dạng | Giới hạn |
| --- | --- | --- |
| Ảnh đại diện | JPEG, PNG, WebP | 2 MiB |
| Ảnh trong chat | JPEG, PNG, WebP | 5 MiB và 32 triệu điểm ảnh |
| Video | MP4 | 20 MiB |
| Ghi âm | M4A/AAC | 5 MiB và 60 giây |
| Tệp | PDF, TXT, ZIP | 10 MiB |

Thu hồi tin xóa nội dung khỏi bản ghi hội thoại. Các bản đã tải xuống và tệp gốc trong Storage có thể vẫn tồn tại. Xem [quy ước tương tác](docs/SOCIAL_FEATURES.md) và [phạm vi kiểm thử tệp](docs/TV4_MEDIA_TESTS.md).

</details>

## 3. Kiến trúc

```mermaid
flowchart TB
    UI["Android · Java, XML, ViewBinding"] --> VM["ViewModel"]
    VM --> Repo["Repository"]
    Repo <--> Room["Room · hàng đợi gửi"]
    Repo <--> Auth["Firebase Authentication"]
    Repo <--> DB["Cloud Firestore"]
    Repo --> Media["Supabase · media-access"]
    Media --> Files["Storage riêng tư"]
    UI --> RTC["Node.js · cấp token"]
    RTC --> DB
    UI <--> Agora["Agora RTC · âm thanh và video"]
    DB --> Worker["Node.js · thông báo"]
    Worker --> FCM["FCM"]
    FCM --> UI
```

- [`android/`](android/) chứa ứng dụng Java 11, giao diện XML, Navigation, ViewBinding và Room. Tin đang chờ gửi được lưu cục bộ theo tài khoản.
- [`firebase/`](firebase/) chứa [quy tắc truy cập](firebase/firestore.rules), [chỉ mục](firebase/firestore.indexes.json), cấu hình Emulator và bài kiểm thử. Firestore lưu hội thoại, thông tin tệp và trạng thái cuộc gọi.
- [`supabase/functions/media-access/`](supabase/functions/media-access/README.md) xác minh Firebase ID token và cấp URL có thời hạn cho ảnh đại diện và tệp chat. Bản dev sử dụng hai bucket riêng `avatars-private` và `chat-media`. Bản Local không kết nối các bucket này.
- [`agora-token-server/`](agora-token-server/README.md) kiểm tra quyền tham gia cuộc gọi trước khi cấp token. Máy chủ cũng có thể chạy dịch vụ gửi thông báo qua Firebase Cloud Messaging.

## 4. Chạy ứng dụng

Dùng nhánh [`develop`](https://github.com/monmon89hg/ChatApp_GROUP2/tree/develop) để chạy bản tích hợp. Sau khi clone, mở **thư mục `android/`** trong Android Studio.

```powershell
git clone --branch develop https://github.com/monmon89hg/ChatApp_GROUP2.git
cd ChatApp_GROUP2
```

Dùng **JDK 21** cho Gradle, **Android SDK 37**, thiết bị API 26 trở lên và **Node.js 24.12+** kèm npm để chạy Firebase Emulator và các bài kiểm thử. Dự án đã có Gradle Wrapper. Mỗi phần hướng dẫn dùng PowerShell và bắt đầu ở thư mục gốc của repo, trừ khi có ghi chú khác. Trên macOS và Linux, thay `.\gradlew.bat` bằng `./gradlew`.

### ChatApp Local · Chạy trên máy ảo

Bản Local dùng Firebase Emulator trên máy tính và có dữ liệu riêng. Có thể thử đăng nhập, tạo hồ sơ, kết bạn, nhắn tin và tương tác trong hội thoại mà không cần `google-services.json`.

**Terminal 1** · Chạy Auth và Firestore bằng bộ Rules của ứng dụng. Giữ cửa sổ này mở.

```powershell
cd firebase
npx --yes firebase-tools@15.38.1 emulators:start --project demo-chatapp-group2 --only "auth,firestore" --config firebase.tv2-flow.json
```

**Terminal 2** · Mở một Android Emulator, sau đó cài ứng dụng.

```powershell
cd android
.\gradlew.bat -PchatappEmulator=true :app:installDebug
```

Mở **ChatApp Local**, cho phép truy cập mạng cục bộ nếu Android hỏi. Nhập số giả như `+16505550101` và lấy OTP do Auth Emulator in ở terminal 1. Có thể dùng `+16505550102` cho tài khoản thứ hai. Máy ảo kết nối tới máy tính qua `10.0.2.2`, cổng `19099` cho Auth và `18080` cho Firestore.

### ChatApp · Kết nối Firebase dev

1. Tải cấu hình Android từ dự án `chatapp-group-2-dev` cho package `vn.edu.hcmute.group2.chatapp`. Đặt tệp tại `android/app/google-services.json`, cạnh `build.gradle.kts`.
2. Dùng số giả đã đăng ký trong Firebase Authentication. Trong Firestore, tài liệu `testPhoneAllowlist/{số E.164}` phải có `enabled` kiểu Boolean bằng `true`. Ứng dụng đọc danh sách từ máy chủ trước mỗi lần xin mã.
3. Từ thư mục gốc, cài bản dev rồi mở **ChatApp**. Nhập OTP thử nghiệm nhóm đã cấp riêng.

```powershell
cd android
.\gradlew.bat -PchatappEmulator=false :app:installDebug
```

> [!IMPORTANT]
> Chỉ dùng số thử nghiệm. Không lưu OTP trong Firestore hoặc Git. Giữ `google-services.json`, `.env`, thông tin Firebase Admin, khóa Supabase, chứng thư Agora và khóa ký APK ngoài repo. Bản Local và bản dev có thể cài song song.

### Khởi động máy chủ token Agora

Khi cuộc gọi được chấp nhận, ứng dụng tự gửi Firebase ID token và mã cuộc gọi đến `POST /rtc/token`. Máy chủ xác minh người tham gia và phòng chat 1–1 trước khi cấp token Agora có thời hạn. Người dùng không cần tải token về điện thoại.

1. Mở terminal tại thư mục gốc của repo. Cài các gói theo `package-lock.json` và tạo tệp cấu hình nếu chưa có.

   ```powershell
   cd agora-token-server
   npm ci
   if (!(Test-Path .env)) { Copy-Item .env.example .env }
   ```

2. Trong `.env`, điền `AGORA_APP_ID` và `AGORA_APP_CERTIFICATE` của cùng dự án Agora. Cấu hình Firebase Admin bằng Application Default Credentials cho `chatapp-group-2-dev`. Nếu dùng `GOOGLE_APPLICATION_CREDENTIALS`, giá trị là đường dẫn tới tệp xác thực trên máy chủ. Tệp `google-services.json` chỉ dành cho ứng dụng Android.
3. Chạy `npm start` trong thư mục `agora-token-server/` và giữ terminal mở. Kiểm tra bằng `Invoke-RestMethod http://127.0.0.1:3000/health` ở một cửa sổ PowerShell khác. Kết quả `success = true` xác nhận máy chủ đang chạy.
4. Trên Android Emulator, bản debug mặc định gọi `http://10.0.2.2:3000/rtc/token`. Dùng bản Firebase dev để thử với hai tài khoản. Cấp quyền mạng cục bộ, micro và camera khi Android yêu cầu. Với điện thoại thật hoặc bản release, cấu hình `chatappRtcTokenUrl` bằng [địa chỉ HTTPS của nhóm](agora-token-server/README.md).

## 5. Kiểm thử

[GitHub Actions](.github/workflows/ci.yml) chạy bốn nhóm kiểm tra trên pull request và khi cập nhật `develop` hoặc `main`. Các bước này không tự triển khai Firebase hoặc thực hiện cuộc gọi thật. Chạy lần lượt từ thư mục gốc.

```powershell
# Android
cd android
.\gradlew.bat -PchatappEmulator=true :app:assembleDebug :app:testDebugUnitTest :app:lintDebug

# Firestore Rules trên Emulator riêng, cổng 18081
cd ../firebase
npm ci
npx --yes firebase-tools@15.38.1 emulators:exec --only firestore --project demo-chatapp-tv1-rules --config firebase.json "node --test --test-concurrency=1 test/*.test.js"

# Quyền truy cập tệp, cấp token và thông báo
cd ..
node --test supabase/functions/media-access/*.test.mjs
cd agora-token-server
npm test
```

<details>
<summary>Kiểm tra trên máy ảo với Firebase dev</summary>

Dùng một máy ảo có phiên đăng nhập của tài khoản thử, đã có avatar, một cuộc trò chuyện riêng có tin nhắn và một nhóm gần đây. Thêm số thử của tài khoản vào `android/chatapp-test-phones.local` theo định dạng E.164. Nếu dùng nhiều số, phân cách bằng dấu phẩy. Danh sách này phục vụ bài kiểm thử `DevReadinessTest`. Màn đăng nhập dùng `testPhoneAllowlist` trên Firestore.

Chạy hai lệnh sau từ thư mục `android/` khi ADB chỉ kết nối với một thiết bị.

```powershell
.\gradlew.bat -PchatappEmulator=false :app:installDebug :app:installDebugAndroidTest
adb shell am instrument -w -r -e checkDev true -e class vn.edu.hcmute.group2.chatapp.DevReadinessTest vn.edu.hcmute.group2.chatapp.test/androidx.test.runner.AndroidJUnitRunner
```

Kiểm tra kết quả của từng bài để nhận biết trường hợp bị bỏ qua. Bộ này không gửi tin nhắn hay gọi đến người dùng khác. Xem [kịch bản kiểm tra trên hai thiết bị](docs/SOCIAL_FEATURES.md) và [demo tệp trên Firebase dev](docs/TV4_CLOUD_DEMO.md).

</details>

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

Nhóm sử dụng Codex để hỗ trợ đối chiếu rubric, lập issue, biên tập README, lập trình và kiểm thử. Các phần có hỗ trợ gồm nền Android, OTP, hồ sơ, danh bạ, điều hướng, đồng bộ ảnh đại diện, nhóm, tệp, ghi âm, tương tác trong chat, Firestore Rules, FCM và xử lý token cuộc gọi.

- [Hợp đồng dữ liệu](docs/DATA_CONTRACTS.md) · [Quy ước giao diện](docs/UI_GUIDELINES.md) · [Tương tác trong chat](docs/SOCIAL_FEATURES.md)
- [Kịch bản và ảnh TV2](docs/screenshots/tv2/README.md) · [Ảnh nhóm và đa phương tiện](docs/screenshots/tv4/README.md) · [Kiểm thử tích hợp](docs/TV4_INTEGRATION.md)
- [Tiến độ TV4](docs/TV4_PROGRESS.md) · [Bàn giao nhóm và tệp](docs/TV4_HANDOFF.md) · [Hướng dẫn máy chủ Agora](agora-token-server/README.md)

Các báo cáo kiểm thử theo từng giai đoạn ghi kết quả của phiên bản tại thời điểm thử. Nhóm cam kết không sao chép mã nguồn, cấu trúc dữ liệu hoặc thiết kế API của nhóm khác. Mỗi thành viên chịu trách nhiệm kiểm tra, khai báo và giải thích phần mình thực hiện khi vấn đáp.

[Logo HCM-UTE · Bộ nhận diện của trường](https://hcmute.edu.vn/gioi-thieu/bo-nhan-dien)
