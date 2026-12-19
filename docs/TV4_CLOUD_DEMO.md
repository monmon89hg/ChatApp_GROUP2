# TV4 — Chạy lại smoke test media cloud có kiểm soát

**Test này ghi dữ liệu mới lên dev thật. Mặc định bị skip.** Không chạy với project production, số điện thoại thật hoặc conversation ID tự nhập. Kết quả đã chạy nằm trong [bàn giao](TV4_HANDOFF.md).

## Điều kiện trước khi opt-in

1. Firebase project của `google-services.json` phải là `chatapp-group-2-dev`, package `vn.edu.hcmute.group2.chatapp`; file máy-local được Git bỏ qua.
2. Hai số test hư cấu phải được cấu hình trong Firebase Authentication, có mã 6 chữ số và đã có document `users/{uid}`. Cặp fixture của các smoke test TV4 trước đã được dùng cho lần kiểm chứng này.
3. Rules media đã publish và kiểm tra giữ TV5; Supabase `media-access` có ba action chat media và private bucket `chat-media` được cấu hình đúng.
4. Android Emulator đã chạy và có kết nối mạng. Không wipe/uninstall/clear app data. Chỉ update APK bằng `adb install -r`.
5. Người chạy cho phép tạo một nhóm **DEMO TV4 MEDIA** mới, bốn tin/object tổng hợp và gỡ/thêm lại peer **chỉ trong nhóm demo đó**. Không chạy khi đang có người khác thao tác nhóm demo của checkpoint.

Test dùng hai named FirebaseApps, không mở MainActivity, không đổi default Auth, không tạo/update profile/contact/phone lookup. App verification bị disable **chỉ cho số test đã cấu hình**. Không có Activity/reCAPTCHA hoặc SMS thật trong fixture này. Test xác nhận default UID không đổi ở cuối.

## Build APK smoke test

Từ `android/`, dùng hai số test thực tế đã cấu hình. Ví dụ dưới đây là cặp hư cấu đã dùng ở báo cáo TV4 trước, **không phải số điện thoại cá nhân**:

```powershell
.\gradlew.bat "-PchatappEmulator=false" "-PchatappTestPhones=+16505550101,+16505550102" :app:assembleDebug :app:assembleDebugAndroidTest --no-daemon --no-configuration-cache --no-watch-fs --max-workers=2 --console=plain
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
adb install -r .\app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
```

Nếu `adb` không ở PATH, dùng `platform-tools/adb.exe` của Android SDK. Nếu Bun không ở PATH, dùng executable Bun đã có trên máy; không cần cài global CLI.

## Chạy tạo mới

Nhập số/mã bằng biến môi trường cục bộ theo quy trình test của nhóm; **không ghi mã vào source, screenshot, báo cáo hoặc lịch sử lệnh dùng chung**. Không dùng mã OTP thật.

```powershell
adb shell am instrument -w -r `
  -e class vn.edu.hcmute.group2.chatapp.data.media.Tv4MediaCloudDemoTest `
  -e tv4MediaCloudDemo true `
  -e phoneA $env:TV4_TEST_PHONE_A -e codeA $env:TV4_TEST_CODE_A `
  -e phoneB $env:TV4_TEST_PHONE_B -e codeB $env:TV4_TEST_CODE_B `
  vn.edu.hcmute.group2.chatapp.test/androidx.test.runner.AndroidJUnitRunner
```

Test tự sinh group ID, bốn message IDs và checkpoint **trước** khi ghi nhóm/media. Nó không nhận group ID từ tham số, không chọn nhóm từ danh sách cloud. Fixtures dùng encoder tổng hợp PNG/AVC+AAC/AAC/TXT, không mở camera/microphone.

Kết quả cần có `OK (1 test)` và checkpoint `RESULT=PASS`, `STAGE=COMPLETE`, `MESSAGE_COUNT=4`, `NEXT_SEQUENCE=5`. Không coi `INSTRUMENTATION_CODE: -1` riêng lẻ là thất bại: đây là mã hoàn tất thường thấy; kiểm tra kết quả JUnit và checkpoint.

## Resume, tránh nhóm/tin trùng

Khi cần chạy lại **chính demo của checkpoint trên cùng app data**, thêm:

```powershell
-e resumeTv4MediaCloudDemo true
```

vào lệnh instrumentation. Phải dùng đúng cặp số test cũ. Test kiểm tra project/UID hashes/title/timestamp/IDs/hashes và nhóm chỉ có các thành viên/tin đã ghi nhận. Không cho resume vào một nhóm tùy ý. Nếu checkpoint hoặc nhóm không còn phù hợp, dừng để review; không tự reset hoặc xóa dữ liệu.

Lần kiểm chứng ngày 18/12/2026 chạy tạo mới rồi resume; vẫn đúng một nhóm và bốn tin.

## Đọc checkpoint an toàn

```powershell
adb exec-out run-as vn.edu.hcmute.group2.chatapp cat files/tv4-media-cloud-demo-result.txt
```

Checkpoint chỉ chứa ID, hash, assertion state; không có mã test, Firebase token, signed URL hay Storage admin key. Nếu preflight thất bại trước khi tạo checkpoint, `cat` có thể báo file chưa tồn tại; không xem đó là kết quả PASS.

Test lỗi chỉ trả stage/code đã che chi tiết. Không đính kèm raw SDK exception, `adb logcat` toàn bộ hoặc URL/token vào PR. Khi chạy media UI riêng, dùng opt-in `tv4MediaUi=true`, group ID của **demo đã xác nhận**, và `expectedMessages=4`; test UI không enqueue/send.

## Sau khi kiểm thử

- Giữ nhóm/tin/object demo để review. Không tự delete account, profile, group, message hoặc object; không chạy setup SQL/empty bucket/bật billing.
- Nếu test bị ngắt khi đang gỡ peer, xem checkpoint và chạy resume để khôi phục **chính peer trong demo đó**, không thao tác nhóm khác.
- Build lại APK bàn giao **không có `chatappTestPhones`** để `CLOUD_TEST_PHONES=""`:

```powershell
.\gradlew.bat "-PchatappEmulator=false" :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --no-daemon --no-configuration-cache --no-watch-fs --max-workers=2 --console=plain
```

- Không nhận smoke test GROUP SDK này là bằng chứng hai thiết bị, mic thật, mọi thao tác UI hoặc DIRECT live media. Giới hạn URL TTL, token revocation, outbox nền và regression 1–1 vẫn áp dụng.
