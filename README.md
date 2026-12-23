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
  <img src="https://img.shields.io/badge/Language-Java-ED8B00?style=flat-square" alt="Java">
  <img src="https://img.shields.io/badge/Backend-Firebase-FFCA28?style=flat-square&logo=firebase&logoColor=black" alt="Firebase">
</p>

<p align="center">
  <a href="#1-thành-viên-và-phân-công">Phân công</a> ·
  <a href="https://github.com/monmon89hg/ChatApp_GROUP2/issues">Issues</a> ·
  <a href="https://github.com/monmon89hg/ChatApp_GROUP2/pulls">Pull requests</a>
</p>

---

Ứng dụng nhắn tin **Android**, phát triển trong **Android Studio** bằng **Java**, giao diện **XML** và **ViewBinding**, bám theo bài giảng của môn học. Nhóm chọn **Firebase** làm nền tảng backend và chỉ sử dụng dịch vụ miễn phí, **không liên kết tài khoản thanh toán**.

> [!NOTE]
> Nhánh `develop` đã tích hợp tài khoản, chat, nhóm, tệp, Việt–Anh và mã gọi điện. Cần kiểm tra trên hai thiết bị trước khi chốt bản demo.
> Giảng viên đã xác nhận được sử dụng dịch vụ backend có sẵn như Firebase và chỉ chấm ứng dụng mobile. Nhóm dùng Firebase, không cần tự xây API/server riêng để đáp ứng yêu cầu đồ án. Nhóm dùng thêm dịch vụ cấp token cho phần gọi điện.

## 1. Thành viên và phân công

| Thành viên phụ trách | MSSV | Phạm vi công việc | Review chính | Issue |
| :--- | :---: | :--- | :--- | :---: |
| **TV1 · Nhóm trưởng**<br>Trần Phạm Đình Hoàng · [@Hoangzno1](https://github.com/Hoangzno1) | `24162036` | Danh sách hội thoại, nhắn tin 1–1 realtime, tìm hội thoại và tin nhắn. Phụ trách màn chat dùng chung và giữ trạng thái như nháp, từ khóa và vị trí cuộn khi xoay màn hình. | Nguyễn Anh Minh · [@monmon89hg](https://github.com/monmon89hg) | [#2](https://github.com/monmon89hg/ChatApp_GROUP2/issues/2) |
| **TV2**<br>Nguyễn Anh Minh · [@monmon89hg](https://github.com/monmon89hg) | `24162074` | Khởi tạo dự án Android, Gradle, giao diện và điều hướng dùng chung. Phụ trách đăng nhập OTP bằng số test, khôi phục phiên, hồ sơ và tìm/thêm người bằng số điện thoại. | Nguyễn Quốc An · [@NguyenAn220206](https://github.com/NguyenAn220206) | [#3](https://github.com/monmon89hg/ChatApp_GROUP2/issues/3) |
| **TV3**<br>Nguyễn Quốc An · [@NguyenAn220206](https://github.com/NguyenAn220206) | `24110152` | **Phụ trách backend, bảo mật và tích hợp dự án:** Cấu hình Firebase Authentication, Cloud Firestore và Supabase Storage; thống nhất cấu trúc dữ liệu, các truy vấn và index với các thành viên. Thiết kế, triển khai Security Rules và kiểm thử quyền truy cập cho tài khoản. Cấu hình lưu trữ và kiểm soát quyền truy cập; phối hợp các thành viên tích hợp vào ứng dụng. Thiết lập GitHub Actions CI để tự động build và kiểm thử, xử lý lỗi và điều phối tích hợp. Phối hợp kiểm thử toàn bộ ứng dụng, xuất APK và đóng gói ZIP nộp bài cuối kỳ. | Kiều Anh Quỳnh · [@anhquynhxnc-coder](https://github.com/anhquynhxnc-coder) | [#4](https://github.com/monmon89hg/ChatApp_GROUP2/issues/4) |
| **TV4**<br>Trác Quốc Khang · [@qk236](https://github.com/qk236) | _24162057_ | Tạo nhóm, đổi tên, quản lý quyền thành viên và tích hợp chat nhóm. Phụ trách gửi, mở và xử lý lỗi khi đính kèm ảnh, video, ghi âm và tệp. | Trần Phạm Đình Hoàng · [@Hoangzno1](https://github.com/Hoangzno1) | [#5](https://github.com/monmon89hg/ChatApp_GROUP2/issues/5) |
| **TV5**<br>Kiều Anh Quỳnh · [@anhquynhxnc-coder](https://github.com/anhquynhxnc-coder) | `24162104` | Tích hợp giao diện Việt–Anh, gọi thoại và video 1–1 qua Agora. Tổng hợp báo cáo Word và ảnh chức năng từ cả nhóm, điều phối diễn tập và xác nhận APK demo. | Trác Quốc Khang · [@qk236](https://github.com/qk236) | [#6](https://github.com/monmon89hg/ChatApp_GROUP2/issues/6) |

Mỗi thành viên kiểm thử phân hệ của mình, đính kèm kết quả vào PR và tự demo phần đã triển khai. Người review chính kiểm tra phạm vi, kết quả kiểm thử và khả năng tích hợp.

## 2. Các phân hệ chính

- **Tài khoản và tìm người.** Đăng nhập bằng OTP với số test, cập nhật hồ sơ và thêm liên hệ theo số điện thoại đã chuẩn hóa.
- **Chat 1–1 và chat nhóm.** Danh sách hội thoại, nhắn tin realtime, tìm kiếm, quản lý thành viên và gửi ảnh, video, ghi âm hoặc tệp.
- **Trải nghiệm Android.** Giao diện Việt–Anh, hỗ trợ xoay màn hình và lưu trạng thái đang thao tác.
- **Gọi thoại và video 1–1.** Mở cuộc gọi từ phòng trực tiếp. Xem [cách chạy máy chủ và cấu hình Android](agora-token-server/README.md) trước khi thử.

### Tương tác trong hội thoại

- Nhấn giữ tin đã gửi để thả cảm xúc, trả lời hoặc thu hồi tin của mình. Menu hội thoại có thư viện tệp, lịch sử gọi trực tiếp, ghim và đổi hình nền.
- Danh bạ hỗ trợ QR. Người dùng có thể đăng ký thông báo từ menu Tin nhắn.
- Xem [cách kiểm thử và cấu hình đồng bộ](docs/SOCIAL_FEATURES.md) trước khi dùng trên Firebase dev. Đồng bộ cần quy tắc và chỉ mục mới. Thông báo cần bật tiến trình gửi trên máy chủ.

## 3. Kiến trúc và công nghệ

### Các lựa chọn đã chốt

| Thành phần | Lựa chọn |
| :--- | :--- |
| Nền tảng và công cụ | Android native, phát triển bằng Android Studio. |
| Ngôn ngữ ứng dụng | Java, thay Kotlin để bám theo bài giảng. |
| Giao diện | XML và ViewBinding. |
| Nền tảng backend | Firebase, đã được giảng viên cho phép; tập trung phát triển và kiểm thử ứng dụng mobile. |
| Chi phí | Chỉ dùng dịch vụ miễn phí, không liên kết tài khoản thanh toán. |

File cấu hình `build.gradle.kts` vẫn có thể dùng Kotlin DSL; điều này không có nghĩa mã nguồn ứng dụng viết bằng Kotlin.

Sơ đồ dưới đây chỉ thể hiện các thành phần đã chọn; chưa xác định dịch vụ Firebase cụ thể cho từng chức năng.

```mermaid
flowchart LR
    subgraph Android["Ứng dụng Android · Java"]
        UI["Giao diện XML + ViewBinding"] <--> Logic["Xử lý bằng Java"]
    end
    Logic <--> Firebase["Firebase"]
```

### Trạng thái tích hợp

| Thành phần | Trạng thái |
| :--- | :--- |
| Kiến trúc và điều hướng | ViewModel, Repository, Navigation và Room cho dữ liệu cục bộ. |
| Xác thực | Firebase Phone Auth dùng số điện thoại test theo hợp đồng v1. |
| Database | Cloud Firestore theo [hợp đồng dữ liệu v1](docs/DATA_CONTRACTS.md). |
| Ảnh đại diện người dùng | Supabase Storage với bucket riêng `avatars-private`. Edge Function `media-access` kiểm tra Firebase ID token và cấp URL có thời hạn. Ảnh nhóm và tệp đính kèm thuộc phần TV4. |
| Cuộc gọi | Firestore lưu trạng thái, Node.js cấp token, Agora truyền âm thanh và video. Release cần cấu hình URL HTTPS riêng. |
| Giao diện chung | Đã có [bản đề xuất quy ước giao diện](docs/UI_GUIDELINES.md) về theme, màu sắc, thành phần và từng màn; cần cả nhóm review trước khi áp dụng. |
| Môi trường và quy ước | JDK 21 cho Gradle, SDK 37, minSdk 26 và Gradle Wrapper của dự án. |

Đối chiếu mã đang dùng khi đọc issue cũ. Kiểm thử trên hai thiết bị trước khi bàn giao APK.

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

Dùng Android Studio, Gradle Wrapper trong project và JDK 21. Xem cách dùng Firebase project dev hoặc Firebase Emulator ở phần TV2 dưới đây.

1. Clone repository.

   ```bash
   git clone https://github.com/monmon89hg/ChatApp_GROUP2.git
   ```

2. Mở thư mục `android/` trong Android Studio.
3. Chọn Firebase Emulator hoặc đặt `google-services.json` của Firebase project dev vào `android/app/` theo hướng dẫn TV2 bên dưới.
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

### Kiểm tra tự động trên GitHub

Workflow `CI` chạy khi tạo hoặc cập nhật pull request, khi push lên `develop`/`main`, và có thể chạy thủ công từ tab Actions. CI kiểm tra Android debug, unit test, lint, Firestore Rules, hàm media và bộ xử lý token Agora. Android dùng cấu hình Firebase Emulator, không cần `google-services.json` hoặc khóa cloud.

Test Rules cho hai người gửi đồng thời dùng cơ chế thử lại có giới hạn tương tự Android; test vẫn kiểm tra tính duy nhất của sequence, nội dung hai tin và preview. Workflow chưa chạy Android instrumentation, kiểm thử trên hai thiết bị hay triển khai dịch vụ.

### Chạy phần TV2

Phần Android của TV2 dùng Java, XML/ViewBinding, Firebase Phone Auth với **số test**, và schema Firestore v1 theo [hợp đồng dữ liệu](docs/DATA_CONTRACTS.md). Dùng JDK 21 cho Gradle daemon và giữ SDK của starter (compile/target 37, min 26). Mở thư mục `android/` trong Android Studio.

**Firebase Emulator trên máy phát triển.** Khởi động Auth và Firestore từ thư mục `android/`. Dùng JDK 21 và Firebase CLI đã cài đặt.

```bash
firebase emulators:start --project demo-chatapp-group2 --only auth,firestore --config testing/tv2/firebase.json
```

Build và cài **ChatApp Local** vào máy ảo Android. Bản này có mã ứng dụng `vn.edu.hcmute.group2.chatapp.local`, tách riêng phiên đăng nhập và bộ nhớ với **ChatApp** dùng Firebase dev. Ứng dụng debug gọi Auth tại `10.0.2.2:19099` và Firestore tại `10.0.2.2:18080`. Trên Android 17 trở lên, chọn **Cho phép mạng cục bộ** khi mở bản này lần đầu. Nếu đã từ chối nhiều lần, mở quyền **Thiết bị ở gần** của ChatApp trong cài đặt Android. Nhập số giả như `+16505550101`, rồi lấy mã do Auth Emulator in trong terminal. Khi cần tài khoản thứ hai, dùng `+16505550102`. Rules ở `testing/tv2/` chỉ dùng kiểm thử cục bộ.

```powershell
.\gradlew.bat -PchatappEmulator=true :app:installDebug
.\gradlew.bat -PchatappEmulator=true :app:testDebugUnitTest :app:lintDebug :app:connectedDebugAndroidTest
```

Trên macOS/Linux dùng `./gradlew` với cùng các đối số.

**Firebase project dev của nhóm.** TV1 cung cấp `android/app/google-services.json` đúng package `vn.edu.hcmute.group2.chatapp`, bật Phone Auth, cấu hình số giả và OTP, đăng ký dấu vân tay SHA của bản build và triển khai Rules của nhóm. Mỗi số test được phép còn cần một document trong Firestore: collection `testPhoneAllowlist`, document ID là số E.164 (ví dụ `+16505550101`), field `enabled` kiểu Boolean bằng `true`. Chỉ người quản trị thêm/sửa document qua Firebase Console; không lưu mã OTP trong document hoặc Git. App đọc trực tiếp từ server trước mỗi yêu cầu mã, không dùng dữ liệu cache; nếu mất mạng hoặc thiếu cấu hình thì không gửi yêu cầu OTP. Giữ SMS thật tắt trên Firebase project demo.

Khi thêm số test mới, thêm số và mã tương ứng trong Authentication và tạo document Firestore như trên; không cần build lại app đã hỗ trợ danh sách này. Một số bài instrumentation cũ vẫn dùng `-PchatappTestPhones` để chọn tài khoản kiểm thử. Danh sách này là dữ liệu công khai theo từng số đoán được, không phải mật khẩu; chỉ đưa số giả vào. Việc kiểm tra trong ứng dụng không ngăn được client sửa đổi trực tiếp gọi Firebase Auth, nên không dựa vào nó để bảo đảm không phát sinh phí SMS nếu bật billing.

**Chạy bản dev trên máy ảo.** Không đưa mã OTP, file cấu hình và khóa ký vào Git.

```powershell
.\gradlew.bat "-PchatappEmulator=false" :app:installDebug
```

**Điểm nối bàn giao.** `ChatApplication.accounts()` cung cấp thao tác hồ sơ và danh bạ. Màn chi tiết chuyển `peerUid` sang `openDirect` của TV3 rồi mở chat theo `conversationId`. Khi chỉ sửa tên, ứng dụng giữ nguyên ảnh đã lưu.

**Đổi ảnh trên ChatApp dev.** Vào **Cá nhân → Sửa hồ sơ → Chọn ảnh**, chọn JPEG, PNG hoặc WebP tối đa 2 MiB, xem trước rồi nhấn **Lưu thay đổi**. Nếu tải lên thất bại, chọn lưu lại hoặc bỏ ảnh đang chọn. Khi tải ảnh về thất bại, màn Cá nhân hiển thị chữ cái thay thế và nút thử lại.

Với Firebase `chatapp-group-2-dev`, ứng dụng dùng [hợp đồng media-access](supabase/functions/media-access/README.md) của TV1. Sau khi tải ảnh thành công, Firestore lưu `avatar` gồm `provider`, `bucket` và `objectPath`. Để hiển thị ảnh, ứng dụng gửi UID chủ hồ sơ và mã tệp để nhận URL tạm. Bộ nhớ đệm ảnh được xóa khi đổi tài khoản. **ChatApp Local** dùng Firebase Emulator, chỉ xem trước ảnh và lưu tên khi chạy thông thường.

Xem [ảnh chụp, kịch bản demo và hướng dẫn kiểm thử TV2](docs/screenshots/tv2/README.md).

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

- Codex hỗ trợ xây dựng và kiểm thử các [tính năng tương tác mới](docs/SOCIAL_FEATURES.md), bao gồm giao diện Android, Room, Firestore Rules và xử lý FCM trên máy chủ.

- **Rà soát tích hợp.** Codex hỗ trợ kiểm tra việc khôi phục phiên, vòng đời ghi âm, cấu hình máy chủ cuộc gọi, gia hạn token và các bài kiểm thử liên quan. Nhóm cần tự đối chiếu kết quả với các PR đã gộp.

Nhóm cam kết không sao chép mã nguồn, cấu trúc dữ liệu hoặc thiết kế API của nhóm khác. Thành viên merge mã nguồn có sử dụng AI cần giải thích được phần đó khi vấn đáp.

- **TV2 · Ảnh đại diện.** Codex hỗ trợ tích hợp `media-access`, xử lý ảnh trên Android, viết và chạy kiểm thử. Xem [cách kiểm tra trên máy ảo và môi trường dev](docs/screenshots/tv2/README.md#kiểm-thử-lại).
- **Phần đã dùng AI.** Đối chiếu rubric, lập 5 issue, biên tập README và hỗ trợ triển khai, kiểm thử phần TV2 gồm nền Android, OTP test, phiên, hồ sơ và danh bạ. Thành viên cập nhật khai báo tương ứng trong README hoặc báo cáo khi sử dụng AI cho công việc của mình.
- **TV4 — kết quả tạo và chat nhóm đã kiểm chứng.** Có AI hỗ trợ module nhóm, điều hướng, test validation/coordinator/membership, build/lint và kiểm thử Firebase. Build/lint thành công, 55 unit test đạt, Rules nhóm 12/12 và flow test 6/6; smoke test SDK trên Firebase dev xác nhận nhóm 2 người, 2 tin TEXT và retry không trùng. Xem [báo cáo và phạm vi kiểm thử](docs/TV4_PROGRESS.md), [ảnh/kết quả test TV4](docs/screenshots/tv4/README.md). Smoke test dùng hai phiên Auth trên một máy ảo; regression 1–1 theo dõi riêng. Trác Quốc Khang cần hiểu và giải thích được mã khi review/vấn đáp.
- **TV4 · Nhóm/media — cập nhật dev 18/12/2026.** Có AI hỗ trợ hoàn thiện bản nháp tên nhóm, outbox khi có mạng, EXIF/viewer, test và deploy dev theo cho phép; làm tuần tự, không dùng tác vụ AI song song. Build/lint thành công (0 lint errors, 28 warnings), 88 JUnit đạt; instrumentation cuối 23 pass/1 skip có chủ đích và UI preview/danh sách cloud 1/1 đạt. Handler 76/76, Rules media 72/72, nhóm 12/12 + 6/6 và guard TV5 19/19 đạt. Firestore Rules đã publish, giữ signaling TV5; mã Function dev khớp repo, bucket vẫn private. Smoke test hai phiên SDK trên một emulator gửi–nhận đủ IMAGE/VIDEO/AUDIO/FILE, đối chiếu byte và chạy resume không trùng (4 tin, nextSequence=5). Không xóa dữ liệu có sẵn hoặc bật billing. Regression 1–1 nền vẫn còn 1 lỗi; chưa tuyên bố toàn repo xanh, mic thật/hai thiết bị/full UI cần diễn tập riêng. Mã và bằng chứng được bàn giao trên nhánh `feat/tv4-group-management` để review; không merge vào `develop`. Xem [bàn giao và APK trước tích hợp](docs/TV4_HANDOFF.md), [phạm vi media](docs/TV4_MEDIA_TESTS.md), [cloud demo](docs/TV4_CLOUD_DEMO.md). Bản ghép develop/TV5 `81bae07` đã xử lý 4 xung đột, giữ media/nhóm và gọi/ngôn ngữ; 88 JUnit, 25 instrumentation pass/1 skip và UI menu GROUP đạt, lint 0 errors/58 warnings. Cloud upload smoke phía trên chưa chạy lại sau tích hợp. Xem [bằng chứng tích hợp và giới hạn](docs/TV4_INTEGRATION.md).
- **Nguồn logo.** [Bộ nhận diện thương hiệu chính thức của HCM-UTE](https://hcmute.edu.vn/gioi-thieu/bo-nhan-dien).
