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
  <strong>Nhắn tin, chia sẻ tệp, gọi thoại và video trên Android</strong><br>
  Đồ án cuối kỳ môn Lập trình di động · Năm học 2026–2027<br>
  Trường Đại học Công nghệ Kỹ thuật Thành phố Hồ Chí Minh<br>
  Giảng viên hướng dẫn · Thầy Bang Nguyen
</p>

<p align="center">
  <a href="https://github.com/monmon89hg/ChatApp_GROUP2/actions/workflows/ci.yml?query=branch%3Adevelop"><img alt="CI trên develop" src="https://github.com/monmon89hg/ChatApp_GROUP2/actions/workflows/ci.yml/badge.svg?branch=develop"></a>
  <img alt="Android 8.0 trở lên" src="https://img.shields.io/badge/Android-8.0%2B-18845A?logo=android&amp;logoColor=white">
  <img alt="Java 11" src="https://img.shields.io/badge/Java-11-B72453">
  <img alt="Giao diện tiếng Việt và tiếng Anh" src="https://img.shields.io/badge/Ng%C3%B4n_ng%E1%BB%AF-VI_%C2%B7_EN-475569">
</p>

<p align="center">
  <a href="#4-chạy-ứng-dụng">Chạy nhanh</a> ·
  <a href="#máy-chủ-agora">Cài đặt Agora</a> ·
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

<p align="center"><em>Danh bạ, hội thoại và thao tác khi nhấn giữ tin nhắn · ChatApp Local, <a href="https://github.com/monmon89hg/ChatApp_GROUP2/pull/34">PR #34</a></em></p>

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

ChatApp tách tin nhắn của bạn bè và nhóm khỏi **Tin nhắn từ người lạ**. Khi hai người kết bạn, cuộc trò chuyện riêng chuyển sang hộp thư chính. Hủy kết bạn vẫn giữ lịch sử trò chuyện.

| Màn hình | Thao tác |
| --- | --- |
| Đăng nhập và hồ sơ | Xác thực số thử nghiệm bằng OTP, khôi phục phiên khi mở lại, sửa tên và ảnh đại diện, chuyển giữa tiếng Việt và tiếng Anh. |
| Danh bạ | Tìm theo số điện thoại hoặc quét mã QR. Gửi, hủy, chấp nhận hoặc từ chối lời mời. Khi chấp nhận, cả hai danh bạ cùng cập nhật. |
| Tin nhắn | Ghim cuộc trò chuyện, tìm trong dữ liệu đã tải, đặt hình nền riêng. Bản nháp được giữ khi xoay màn hình. |
| Hội thoại | Nhấn giữ để thả cảm xúc, trả lời hoặc thu hồi tin của mình. Chạm vào trích dẫn để tìm tin gốc. Xem trạng thái hoạt động, đang nhập và đã xem. |
| Nhóm | Tạo nhóm tối đa 20 người. Chủ nhóm đổi tên, thêm hoặc xóa thành viên và đóng nhóm khi chỉ còn mình. |
| Ảnh, video và tệp | Xem ảnh, phát video và nghe ghi âm ngay trong chat. Mở **ⓘ → Ảnh, video và tệp** để tìm lại nội dung đã gửi hoặc đọc PDF. |
| Cuộc gọi 1–1 | Gọi thoại hoặc video, bật tắt mic, loa và camera, chuyển camera trước và sau. Gọi lại từ **ⓘ → Lịch sử cuộc gọi**. |
| Thông báo | Bật hoặc tắt thông báo cho tài khoản trên thiết bị tại **Tin nhắn → ⋮ → Thông báo tin nhắn**. |

<details>
<summary>Định dạng và giới hạn tệp</summary>

| Nội dung | Định dạng | Giới hạn |
| --- | --- | --- |
| Ảnh đại diện | JPEG, PNG, WebP | 2 MiB |
| Ảnh trong chat | JPEG, PNG, WebP | 5 MiB và 32 triệu điểm ảnh |
| Video | MP4 | 20 MiB |
| Ghi âm | M4A/AAC | 5 MiB và 60 giây |
| Tệp | PDF, TXT, ZIP | 10 MiB |

Thu hồi tin nhắn sẽ gỡ nội dung khỏi hội thoại. Bản đã tải xuống và tệp gốc trên Supabase Storage có thể vẫn còn. Xem [quy ước tương tác](docs/SOCIAL_FEATURES.md) và [phạm vi kiểm thử tệp](docs/TV4_MEDIA_TESTS.md).

</details>

## 3. Kiến trúc

| Thành phần | Vai trò |
| --- | --- |
| [Android](android/) | Java 11, XML, ViewBinding và Navigation. ViewModel quản lý trạng thái màn hình. Room lưu hàng đợi gửi theo tài khoản và hội thoại để thử lại khi có mạng. |
| [Firebase](firebase/) | Authentication xác minh số điện thoại. Firestore đồng bộ hồ sơ, quan hệ bạn bè, tin nhắn và trạng thái cuộc gọi. FCM chuyển thông báo đến thiết bị đã đăng ký. |
| [Supabase](supabase/functions/media-access/README.md) | Hàm `media-access` xác minh Firebase ID token, kiểm tra quyền rồi cấp URL có thời hạn cho hai bucket riêng `avatars-private` và `chat-media`. |
| [Node.js và Agora](agora-token-server/README.md) | Máy chủ Express xác minh người tham gia và cấp token. Agora RTC truyền âm thanh và video. Cùng tiến trình Node.js có thể chạy tác vụ gửi thông báo qua FCM. |

[Hợp đồng dữ liệu](docs/DATA_CONTRACTS.md) · [Quy ước giao diện](docs/UI_GUIDELINES.md) · [Firestore Rules](firebase/firestore.rules) · [Chỉ mục](firebase/firestore.indexes.json)

## 4. Chạy ứng dụng

Chọn **ChatApp Local** để thử nhắn tin với dữ liệu riêng trên máy ảo. Chọn **ChatApp** để dùng tài khoản Firebase dev của nhóm, tải tệp lên Supabase và thử cuộc gọi. Hai bản có thể cài song song.

Cài Android Studio, JDK 21 cho Gradle, Android SDK 37 và một máy ảo chạy Android 8.0 (API 26) trở lên. Các lệnh dưới đây dùng PowerShell và Node.js 24.12+ kèm npm.

```powershell
git clone --branch develop https://github.com/monmon89hg/ChatApp_GROUP2.git
cd ChatApp_GROUP2
```

Mở thư mục **`android/`** trong Android Studio và khởi động máy ảo. Mỗi cửa sổ PowerShell mới bên dưới bắt đầu từ thư mục gốc `ChatApp_GROUP2/`.

### ChatApp Local

**Cửa sổ 1** · Khởi động Auth và Firestore Emulator. Giữ cửa sổ này mở để xem OTP.

```powershell
cd firebase
npx --yes firebase-tools@15.38.1 emulators:start --project demo-chatapp-group2 --only "auth,firestore" --config firebase.tv2-flow.json
```

**Cửa sổ 2** · Cài bản Local. Bản này chạy được khi chưa có `google-services.json`.

```powershell
cd android
.\gradlew.bat -PchatappEmulator=true :app:installDebug
```

Mở **ChatApp Local**, nhập số giả như `+16505550101` và lấy OTP ở cửa sổ 1. Dùng `+16505550102` nếu cần tài khoản thứ hai. Nếu ứng dụng không kết nối, kiểm tra quyền mạng cục bộ và hai cổng trên máy tính. Máy ảo truy cập Auth qua `10.0.2.2:19099` và Firestore qua `10.0.2.2:18080`.

### ChatApp với Firebase dev

1. Từ Firebase Console của `chatapp-group-2-dev`, tải `google-services.json` cho ứng dụng `vn.edu.hcmute.group2.chatapp`. Đặt tệp trong `android/app/`, cạnh `build.gradle.kts`.
2. Chọn số thử đã đăng ký trong Firebase Authentication. Ứng dụng kiểm tra tài liệu `testPhoneAllowlist/{số E.164}` trên Firestore trước khi xin mã. Trường `enabled` phải có giá trị Boolean `true`.
3. Cài ứng dụng từ cửa sổ mới, mở **ChatApp** và nhập mã thử nghiệm nhóm đã cấp riêng.

```powershell
cd android
.\gradlew.bat -PchatappEmulator=false :app:installDebug
```

### Máy chủ Agora

Sau khi người nhận chấp nhận cuộc gọi, ứng dụng gửi Firebase ID token và mã cuộc gọi tới `POST /rtc/token`. Máy chủ kiểm tra phiên đăng nhập, phòng chat 1–1 và hai người tham gia rồi cấp token có hiệu lực một giờ. Ứng dụng tự xin và gia hạn token.

**Cài đặt lần đầu** · Chạy trong cửa sổ mới trên máy tính chạy Android Emulator.

```powershell
cd agora-token-server
npm install
if (!(Test-Path .env)) { Copy-Item .env.example .env }
```

Điền `AGORA_APP_ID` và `AGORA_APP_CERTIFICATE` của cùng dự án Agora vào `.env`. Cấu hình Firebase Admin bằng Application Default Credentials cho `chatapp-group-2-dev`. Nếu dùng `GOOGLE_APPLICATION_CREDENTIALS`, đặt giá trị là đường dẫn đến tệp xác thực máy chủ.

**Khởi động** · Chạy trong thư mục `agora-token-server/` sau khi lưu cấu hình. Giữ cửa sổ này mở trong lúc gọi.

```powershell
npm start
```

| Khi kiểm tra | Cách xử lý |
| --- | --- |
| Báo `Missing Agora configuration` | Kiểm tra tên tệp `.env` và hai biến Agora có giá trị, sau đó chạy lại `npm start`. |
| Kiểm tra máy chủ | Trong cửa sổ khác, chạy `Invoke-RestMethod http://127.0.0.1:3000/health`. Kết quả `success = true` chỉ xác nhận tiến trình đang chạy. |
| Gọi giữa hai máy ảo | Trên cùng máy tính, cài bản debug kết nối Firebase dev cho cả hai máy ảo và đăng nhập bằng hai tài khoản khác nhau. Địa chỉ mặc định là `http://10.0.2.2:3000/rtc/token`. Cấp quyền mạng cục bộ, micro và camera khi được hỏi. |
| Dùng điện thoại thật hoặc bản release | Đặt `chatappRtcTokenUrl` theo [hướng dẫn HTTPS](agora-token-server/README.md) với máy chủ của nhóm. |

> [!IMPORTANT]
> Chỉ dùng số thử nghiệm. Giữ OTP, `google-services.json`, `.env`, tệp xác thực Firebase Admin, khóa Supabase, chứng thư Agora và khóa ký APK ngoài Git. `google-services.json` chỉ dùng cho ứng dụng Android.

## 5. Kiểm thử

[GitHub Actions](.github/workflows/ci.yml) kiểm tra Android, Firestore Rules, quyền truy cập tệp và máy chủ token trên mỗi pull request. Các bài thử Agora và FCM dùng dịch vụ mô phỏng.

<details>
<summary>Chạy bốn bộ kiểm thử như trên CI</summary>

Chạy lần lượt trong một cửa sổ PowerShell mới từ thư mục gốc.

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

</details>

<details>
<summary>Kiểm tra kết nối Firebase dev trên máy ảo</summary>

Đăng nhập bằng tài khoản thử có ảnh đại diện, tin nhắn riêng và một nhóm gần đây. Ghi số thử dạng E.164 vào `android/chatapp-test-phones.local`. Tệp này dùng cho [DevReadinessTest](android/app/src/androidTest/java/vn/edu/hcmute/group2/chatapp/DevReadinessTest.java). Màn đăng nhập vẫn kiểm tra danh sách trên Firestore.

Kết nối một máy ảo với ADB rồi chạy từ thư mục gốc. Kiểm tra riêng các trường hợp bị bỏ qua nếu tài khoản thiếu dữ liệu mẫu.

```powershell
cd android
.\gradlew.bat -PchatappEmulator=false :app:installDebug :app:installDebugAndroidTest
adb shell am instrument -w -r -e checkDev true -e class vn.edu.hcmute.group2.chatapp.DevReadinessTest vn.edu.hcmute.group2.chatapp.test/androidx.test.runner.AndroidJUnitRunner
```

</details>

### Trước khi demo trên hai thiết bị

**Firebase dev ngày 23/12/2026** đã có quy tắc cho lời mời kết bạn, trạng thái hoạt động và tín hiệu trong hội thoại. Bốn chỉ mục tổng hợp cho hộp thư, thư viện, cuộc gọi đến và cuộc gọi đi đều ở trạng thái `READY`.

| Tình huống | Điều kiện và kết quả cần kiểm tra |
| --- | --- |
| [Kết bạn](android/testing/FRIEND_REQUESTS.md#kiểm-tra-bằng-hai-tài-khoản-thử-a-và-b) | Gửi tin trước khi kết bạn, chấp nhận lời mời rồi hủy kết bạn. Kiểm tra vị trí cuộc trò chuyện và lịch sử trên cả hai máy. |
| [Tương tác](docs/SOCIAL_FEATURES.md) | Dev còn thiếu một số quy tắc trong [firestore.rules](firebase/firestore.rules) cho cảm xúc, trả lời, thu hồi và đóng nhóm. Cần đồng bộ trước khi thử trực tuyến. |
| [Tệp đính kèm](docs/TV4_CLOUD_DEMO.md) | Gửi ảnh, video, ghi âm và tệp. Mở lại từ máy nhận, thử ngắt mạng khi gửi rồi kết nối lại để kiểm tra mỗi tin chỉ xuất hiện một lần. |
| [Thông báo đẩy](docs/SOCIAL_FEATURES.md) | Dev còn thiếu quyền ghi `pushDevices` và chỉ mục `COLLECTION_GROUP` cho `messages.createdAt`. Sau khi đồng bộ, bật `CHAT_PUSH_ENABLED=true` trên một tiến trình máy chủ và thử nhận tin khi ứng dụng chạy nền. |
| [Gọi thoại và video](agora-token-server/README.md) | Dùng hai tài khoản, kiểm tra âm thanh và hình ảnh cả hai chiều, chuyển camera, kết thúc rồi gọi lại từ lịch sử. |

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

Nhóm dùng Codex để đối chiếu rubric, lập issue, biên tập README, hỗ trợ lập trình và kiểm thử. Phạm vi gồm nền Android, đăng nhập, hồ sơ và ảnh đại diện, kết bạn và lọc hộp thư, giao diện Việt–Anh, tương tác trong chat, nhóm và tệp, Firestore Rules, thông báo và cấp token cuộc gọi.

Nhóm cam kết không sao chép mã nguồn, cấu trúc dữ liệu hoặc thiết kế API của nhóm khác. Mỗi thành viên chịu trách nhiệm kiểm tra, khai báo và giải thích phần mình thực hiện khi vấn đáp.

- [Hồ sơ và ảnh đại diện](docs/screenshots/tv2/README.md) · [Nhóm và đa phương tiện](docs/screenshots/tv4/README.md) · [Kiểm thử tích hợp](docs/TV4_INTEGRATION.md)
- [Tiến độ TV4](docs/TV4_PROGRESS.md) · [Bàn giao nhóm và tệp](docs/TV4_HANDOFF.md) · [Bộ nhận diện HCM-UTE](https://hcmute.edu.vn/gioi-thieu/bo-nhan-dien)
