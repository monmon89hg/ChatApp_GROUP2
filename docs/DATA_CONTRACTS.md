# Hợp đồng dữ liệu và phạm vi ChatApp nhóm 02

Phiên bản: 1.0 — 08/12/2026.

**Trạng thái: chuẩn triển khai v1.** Các tên trường, kiểu dữ liệu, giới hạn, model và interface trong tài liệu này là chuẩn chung để các thành viên bắt đầu code. Không cần mở thêm bước chốt lại thiết kế trước khi thực hiện. Việc review PR kiểm tra code có tuân thủ chuẩn và hoạt động đúng hay không.

Chốt thiết kế không đồng nghĩa code đã hoàn thành: Firebase, Rules, lưu cục bộ và tích hợp media vẫn phải được triển khai và kiểm thử. Các checklist cuối tài liệu là việc nghiệm thu, không phải danh sách quyết định giao lại cho nhóm.

README hiện còn một số thông tin trước khi chốt công nghệ. Tài liệu này ghi nhận các quyết định mới trong buổi trao đổi; việc cập nhật README và issue thực hiện riêng.

## 1. Công nghệ và phạm vi đã thống nhất

| Phần | Lựa chọn |
| --- | --- |
| App | Android Studio, Java, XML, ViewBinding |
| Backend | Firebase; giảng viên đã cho phép dùng backend có sẵn |
| Đăng nhập | Firebase Authentication Phone Auth với số điện thoại giả lập được cấu hình để test; không gửi SMS thật |
| Database | Cloud Firestore |
| File đính kèm | Supabase Storage gói Free; phải hoàn thiện cách phân quyền với tài khoản Firebase trước khi tích hợp |
| Chi phí | Chỉ sử dụng trong hạn mức miễn phí, không liên kết thanh toán |
| Gọi điện | Gọi 1–1 trong phòng DIRECT. [Máy chủ Node.js](../agora-token-server/README.md) cấp token Agora cho hai thành viên khi cuộc gọi đã được nhận. |
| Video | Hỗ trợ tệp video và cuộc gọi video 1–1. |

Các hành vi đã thống nhất:

- Danh bạ một chiều: A thêm B không cần B duyệt, cũng không tự thêm A vào danh bạ của B.
- Mỗi cặp người dùng có một hội thoại riêng duy nhất.
- Nhóm có một chủ nhóm. Chủ nhóm đổi tên, thêm và xóa thành viên; thành viên thường được gửi tin và rời nhóm.
- Thành viên mới xem được lịch sử nhóm. Người rời hoặc bị xóa khỏi nhóm mất quyền đọc mới trên server; dữ liệu đã tải về không thể thu hồi hoàn toàn.
- Làm tin nhắn văn bản trước, sau đó tích hợp ảnh, video, ghi âm và tệp.
- Có trạng thái đang gửi, đã gửi, gửi lỗi và gửi lại bằng cùng ID để tránh trùng tin.
- Tìm kiếm trong dữ liệu đã tải; giao diện phải thông báo phạm vi này.
- Chưa triển khai online, đang nhập, đã đọc, sửa hoặc thu hồi tin nhắn trong đợt làm phần nhắn tin chính.

## 2. Cách sử dụng tài liệu

Tên collection, trường, kiểu tin và giao diện Repository bên dưới là **hợp đồng v1 áp dụng chung**. Không tự đổi tên trường trong một phân hệ mà bỏ qua những phân hệ đang dùng nó. Nếu triển khai phát hiện vấn đề cụ thể, sửa tài liệu và các thành phần liên quan trong cùng PR; không yêu cầu mỗi người tự thiết kế lại.

Các giới hạn dung lượng, độ dài, số thành viên và kích thước trang là giới hạn của app v1, không phải hạn mức của nhà cung cấp. Áp dụng cùng giá trị trong UI, validation và Rules/dịch vụ cấp quyền.

Phân biệt ba lớp dữ liệu:

| Lớp | Ví dụ | Nơi lưu |
| --- | --- | --- |
| Dữ liệu dùng chung | Hồ sơ, hội thoại, tin nhắn, liên hệ | Firestore |
| Nội dung nhị phân | Ảnh, video, ghi âm, tệp | Supabase Storage |
| Trạng thái trên máy | Nháp, vị trí cuộn, từ khóa, tin đang chờ gửi | ViewModel/SavedStateHandle; Room cho nháp và hàng đợi gửi bền |

Không lưu mật khẩu hoặc mã OTP trong Firestore. Không đưa khóa quản trị Firebase/Supabase vào app hoặc repository.

## 3. Cấu trúc Firestore

```text
users/{uid}
  contacts/{peerUid}
userPrivate/{uid}
phoneLookup/{phoneE164}
conversations/{conversationId}
  messages/{messageId}
```

- `uid` lấy từ Firebase Authentication, không tự sinh một mã người dùng khác.
- Document ID đóng vai trò định danh; mapper Java bổ sung `id` vào model khi đọc nếu cần.
- Tham chiếu như `senderId`, `ownerId`, `memberIds` chứa UID. Firestore không tự kiểm tra khóa ngoại như database quan hệ; code và Rules phải bảo vệ tính hợp lệ.
- `memberIds` trong hội thoại là nguồn xác định thành viên. Không lưu thêm một danh sách nhóm trên hồ sơ rồi dùng nó làm nguồn phân quyền độc lập.
- `calls/{callId}` lưu trạng thái cuộc gọi. Từ `RINGING`, bên gọi có thể chuyển sang `CANCELLED`, bên nhận có thể chọn `DECLINED` hoặc `ACCEPTED`. Hai bên có thể kết thúc cuộc gọi đã nhận bằng `ENDED`. Ứng dụng ẩn yêu cầu quá 60 giây theo `createdAt`.

## 4. Quy ước chung

| Nội dung | Quy ước |
| --- | --- |
| Collection | Theo đúng đường dẫn trong mục 3 |
| Trường dữ liệu | `camelCase`, tiếng Anh: `displayName`, `createdAt` |
| Giá trị enum | Chữ hoa: `DIRECT`, `GROUP`, `TEXT` |
| Thời gian trên server | Firestore `Timestamp`; ghi bằng server timestamp |
| Thời gian hiển thị | Chuyển sang múi giờ/ngôn ngữ trên UI; không lưu chuỗi `08/12/2026` làm thời gian gốc |
| Số điện thoại | Chuẩn E.164; dùng đúng số test được cấu hình, không tự nhận một số bất kỳ |
| Phiên bản schema | `schemaVersion: 1` trong document dữ liệu của app |
| Trường không áp dụng | Ghi `null` cho các trường nullable trong bảng để mapper thống nhất |
| Nội dung người dùng | Kiểm tra độ dài, kiểu và khoảng trắng trước khi ghi; Rules kiểm tra lại |

Không lưu chuỗi tiếng Việt như `Đang gửi` làm trạng thái dữ liệu. UI ánh xạ mã trạng thái sang tài nguyên Việt/Anh theo [quy ước giao diện](UI_GUIDELINES.md).

## 5. Hồ sơ và danh bạ

### 5.1. `users/{uid}` — hồ sơ có thể chia sẻ

| Trường | Kiểu | Quy định v1 |
| --- | --- | --- |
| `displayName` | String | Bắt buộc, trim, 1–50 ký tự |
| `avatar` | Map hoặc null | Tham chiếu file; null dùng avatar mặc định |
| `createdAt` | Timestamp | Ghi lần đầu, không đổi |
| `updatedAt` | Timestamp | Thời gian cập nhật từ server |
| `schemaVersion` | Integer | `1` |

Không đặt số điện thoại ở đây vì người được đọc document sẽ đọc được toàn bộ các trường. Chỉ cho tài khoản đã đăng nhập đọc hồ sơ bằng UID cụ thể, không cho liệt kê toàn bộ `users`.

### 5.2. `userPrivate/{uid}` — thông tin cá nhân

| Trường | Kiểu | Quy định v1 |
| --- | --- | --- |
| `phoneE164` | String | Khớp số điện thoại trong danh tính Firebase Auth |
| `locale` | String | `vi` hoặc `en` |
| `createdAt` | Timestamp | Không đổi sau khi tạo |
| `updatedAt` | Timestamp | Thời gian server |
| `schemaVersion` | Integer | `1` |

Chỉ chính chủ được đọc và cập nhật. Đăng nhập bằng số test phục vụ demo, không chứng minh quyền sở hữu số điện thoại thật. Đổi số điện thoại chưa thuộc phạm vi v1.

### 5.3. `phoneLookup/{phoneE164}` — tìm người bằng số chính xác

| Trường | Kiểu | Quy định v1 |
| --- | --- | --- |
| `uid` | String | UID tài khoản sở hữu số trong Auth |
| `createdAt` | Timestamp | Thời gian server |
| `schemaVersion` | Integer | `1` |

Chỉ cho tìm đúng một số bằng document ID; không mở quyền list collection. Khi tạo, Rules phải kiểm tra UID và claim `phone_number` của Firebase Auth khớp đường dẫn. Không tin số người dùng tự nhập vào profile. V1 không cho sửa hoặc xóa ánh xạ từ app.

Đây là cơ chế tìm số chính xác cho bản demo; việc cấm list không loại bỏ khả năng dò nhiều số bằng nhiều lần get. Nếu phát hành thật, cần bổ sung biện pháp chống dò tìm và chính sách riêng tư.

### 5.4. `users/{uid}/contacts/{peerUid}` — liên hệ một chiều

| Trường | Kiểu | Quy định v1 |
| --- | --- | --- |
| `addedAt` | Timestamp | Thời gian server lúc thêm lần đầu |
| `schemaVersion` | Integer | `1` |

Chỉ chủ danh bạ được đọc/thêm/xóa. `peerUid` phải tồn tại và khác UID chính chủ. Thêm lại liên hệ có sẵn trả thành công, giữ nguyên `addedAt`. Tên và avatar lấy từ hồ sơ, không sao chép vào từng liên hệ.

## 6. Hội thoại: `conversations/{conversationId}`

| Trường | Kiểu | Quy định v1 |
| --- | --- | --- |
| `type` | String | `DIRECT` hoặc `GROUP`, không đổi |
| `memberIds` | Array<String> | UID duy nhất, không trùng; DIRECT có đúng 2 người |
| `ownerId` | String hoặc null | GROUP: một thành viên; DIRECT: null |
| `title` | String hoặc null | GROUP: trim, 1–60 ký tự; DIRECT: null |
| `avatar` | Map hoặc null | Ảnh nhóm; DIRECT: null, lấy avatar người đối diện |
| `createdBy` | String | UID người tạo, không đổi |
| `createdAt` | Timestamp | Thời gian server, không đổi |
| `updatedAt` | Timestamp | Thời gian server khi thay đổi |
| `nextSequence` | Integer | Khởi tạo `1`; tăng một khi ghi thành công tin mới |
| `lastMessage` | Map hoặc null | Bản tóm tắt tin mới nhất; null nếu chưa có tin |
| `lastMessageAt` | Timestamp | Ban đầu bằng `createdAt`, sau đó bằng thời gian tin mới nhất |
| `schemaVersion` | Integer | `1` |

`lastMessage` chứa đúng các trường `messageId`, `sequence`, `senderId`, `type`, `text`, `createdAt`. Với tin media, `text` là null; UI tự tạo nhãn “Ảnh”, “Video”, “Ghi âm”, “Tệp” theo ngôn ngữ hiện tại. Không đưa URL tải file vào preview.

### 6.1. Hội thoại riêng

- `memberIds` không được thay đổi sau khi tạo; không cho tự chat trong v1.
- Không lấy tên người đối diện làm ID hoặc tên cố định của hội thoại.
- ID: `dm_` + SHA-256 dạng hex chữ thường của mảng JSON hai UID sắp xếp bằng Java `String.compareTo`, mã hóa UTF-8, không thêm khoảng trắng. Chuỗi UID được escape bằng bộ mã hóa JSON, không nối JSON thủ công.
- Hai máy phải dùng cùng một hàm tạo ID. Mở chat bằng transaction đọc ID này: có thì dùng lại, chưa có mới tạo.
- Cần kiểm thử A và B cùng mở chat một lúc.

**Mức bảo đảm v1:** tất cả client của app bắt buộc dùng thuật toán này, bảo đảm A/B mở chat cùng lúc dùng cùng document. Không tuyên bố chống được client cố tình tạo một ID khác chỉ nhờ thuật toán phía app; Rules vẫn bắt buộc kiểm tra đúng hai thành viên, người tạo và quyền truy cập. Test chuẩn v1 kiểm tra tính duy nhất qua Repository của app và kiểm tra độc lập việc không đọc/gửi vào hội thoại không thuộc quyền mình.

### 6.2. Hội thoại nhóm

- ID `group_` + UUID v4 dạng chữ thường; nhóm có tối đa 20 người. Ghi tạo ban đầu gồm đúng 2 người, tính cả chủ nhóm; thêm những người đã chọn còn lại lần lượt sau đó.
- Tạo nhiều bước không phải một transaction duy nhất: nếu thêm người thất bại, giữ nhóm đã tạo, báo rõ người chưa thêm và cho phép thử lại mà không tạo nhóm trùng.
- Chủ nhóm nằm trong `memberIds`. Mỗi lần thêm/xóa xử lý một thành viên để đơn giản hóa kiểm tra quyền và giới hạn đọc trong Rules.
- Chủ nhóm được đổi tên/ảnh, thêm/xóa người khác và chuyển quyền cho thành viên hiện có.
- Thành viên thường chỉ được tự rời nhóm; không được tự thêm mình vào nhóm khác.
- Chủ nhóm muốn rời phải chuyển quyền trong cùng thao tác hợp lệ hoặc trước đó. Nếu chỉ còn một mình, v1 chưa cho rời; xóa/giải tán nhóm làm sau.
- Thay đổi thành viên dùng transaction để tránh ghi đè cập nhật đồng thời.
- Quyền đọc toàn bộ lịch sử dựa trên tư cách thành viên hiện tại.

## 7. Tin nhắn: `conversations/{conversationId}/messages/{messageId}`

| Trường | Kiểu | Quy định v1 |
| --- | --- | --- |
| `senderId` | String | Bằng UID người gửi đã đăng nhập |
| `type` | String | `TEXT`, `IMAGE`, `VIDEO`, `AUDIO`, `FILE` |
| `text` | String hoặc null | TEXT: trim, 1–2.000 ký tự; media: null |
| `attachment` | Map hoặc null | TEXT: null; media: đúng một file trong v1 |
| `sequence` | Integer | Thứ tự trong hội thoại, bắt đầu từ 1 |
| `createdAt` | Timestamp | Thời gian server khi ghi thành công |
| `schemaVersion` | Integer | `1` |

`messageId` sinh một lần bằng UUID v4 dạng chữ thường trước khi gửi và được giữ nguyên khi retry. Không dùng nội dung hay thời gian máy làm ID. Tin đã ghi thành công không được sửa/xóa từ client trong v1.

`sequence` quyết định thứ tự; `createdAt` dùng hiển thị. Cách này tránh phụ thuộc đồng hồ máy và thứ tự các tin có cùng timestamp. Thiết kế cập nhật document hội thoại mỗi lần gửi, áp dụng cho quy mô demo nhóm nhỏ.

### 7.1. Gửi tin và cập nhật preview

Một transaction thực hiện:

1. Đọc hội thoại và document của `messageId` trước mọi thao tác ghi.
2. Kiểm tra người gửi vẫn là thành viên.
3. Nếu tin đã tồn tại và khớp người gửi/nội dung, trả lại tin đã có; không tăng số thứ tự hoặc cập nhật preview lần nữa. Nếu khác nội dung, báo `CONFLICT`.
4. Nếu chưa có, lấy `n = nextSequence`, tạo tin với `sequence = n` và thời gian server.
5. Cập nhật `nextSequence = n + 1`, `lastMessage`, `lastMessageAt`, `updatedAt` trong cùng transaction.

Không upload file hoặc thay đổi UI trực tiếp trong callback transaction vì callback có thể chạy lại. Firestore transaction cần kết nối mạng; cache Firestore không tự cung cấp hàng đợi cho luồng transaction này. Tham khảo [transaction Firestore](https://firebase.google.com/docs/firestore/manage-data/transactions).

Rules phải kiểm tra cả hai chiều: tin mới có cập nhật hội thoại tương ứng và preview/counter mới có tin hợp lệ tương ứng. Dùng kiểm tra trạng thái sau ghi như `getAfter`, giới hạn trường được đổi, không cho sửa thành viên kèm thao tác gửi. Chỉ xem là hoàn tất sau test Emulator cho cả ghi hợp lệ và ghi giả mạo.

### 7.2. Trạng thái gửi trên máy

| Trạng thái | Ý nghĩa |
| --- | --- |
| `QUEUED` | Chờ kết nối/thao tác gửi |
| `SENDING` | Đang upload hoặc chờ transaction |
| `SENT` | Server đã xác nhận lưu tin; không đồng nghĩa người nhận đã đọc |
| `FAILED` | Gửi lỗi, có thể thử lại tùy lỗi |
| `CANCELLED` | Đã hủy tin chờ gửi |

Các trạng thái này nằm trong model cục bộ, không phải trường để người gửi tự khai trên tin Firestore. Gộp tin chờ và tin server theo `messageId` để không hiện hai bong bóng.

Lưu hàng đợi trong Room trước khi gửi. Khóa chính ghép `(uid, conversationId, messageId)`; các cột gồm `type`, `text`, `attachmentJson`, `localFilePath`, `state`, `localCreatedAtMs`, `attemptCount`, `lastErrorCode`. Trường không áp dụng nhận null; `attachmentJson` chứa metadata object đã upload để dùng lại. File chờ gửi được sao chép vào vùng riêng của app, không phụ thuộc URI tạm.

V1 gửi khi app đang hoạt động và có kết nối. Khi mở lại app, đối chiếu Auth UID rồi tiếp tục hàng đợi của UID đó; tin SENDING bị gián đoạn chuyển về QUEUED, kiểm tra cùng messageId trước khi gửi lại. Lỗi NETWORK tạm thời về QUEUED; lỗi quyền/validation thành FAILED, không tự retry vô hạn. Không cam kết gửi nền khi app đã đóng và không thêm WorkManager trong v1.

Đổi tài khoản phải hủy listener và dừng xử lý hàng đợi của UID cũ. Không gửi tin đang chờ dưới tài khoản mới.

## 8. File đính kèm và Supabase Storage

### 8.1. Metadata

`attachment` có cấu trúc:

| Trường | Kiểu | Ý nghĩa |
| --- | --- | --- |
| `provider` | String | `SUPABASE` |
| `bucket` | String | `chat-media`, bucket riêng tư |
| `objectPath` | String | `{conversationId}/{messageId}/{senderId}/{fileId}`; fileId là UUID v4 chữ thường |
| `fileName` | String | Tên hiển thị đã làm sạch; không dùng trực tiếp làm đường dẫn |
| `mimeType` | String | Loại nội dung đã kiểm tra |
| `sizeBytes` | Integer | Dung lượng dương |
| `durationMs` | Integer hoặc null | Thời lượng AUDIO/VIDEO khi có |
| `width` | Integer hoặc null | Chiều rộng IMAGE/VIDEO khi có |
| `height` | Integer hoặc null | Chiều cao IMAGE/VIDEO khi có |

`avatar` dùng các trường `provider`, `bucket`, `objectPath`. Avatar người dùng đặt trong bucket riêng tư `avatars-private`, đường dẫn `users/{uid}/{fileId}`; chỉ chính chủ upload, tài khoản đăng nhập được xin quyền đọc theo quyền hồ sơ. Ảnh nhóm nằm cùng bucket với đường dẫn `groups/{conversationId}/{fileId}`; chỉ chủ nhóm upload, thành viên hiện tại được đọc. Mỗi lần đổi ảnh tạo object mới; không ghi đè object đã được tham chiếu.

Giới hạn đầu vào v1:

| Loại | Dung lượng tối đa | Ghi chú |
| --- | --- | --- |
| Avatar | 2 MiB | JPEG/PNG/WebP |
| Ảnh chat | 5 MiB | JPEG/PNG/WebP |
| Video | 20 MiB | MP4, H.264 + AAC; từ chối định dạng không hỗ trợ trong v1 |
| Ghi âm | 5 MiB và 60 giây | M4A, AAC; ghi và phát cùng định dạng |
| Tệp | 10 MiB | PDF/TXT/ZIP trong v1; không tự chạy nội dung tải về |

Không chỉ tin phần mở rộng. Kiểm tra loại file, kích thước và khả năng mở; các giá trị này đặt trong cấu hình chung, không khai báo lại khác nhau ở từng màn.

### 8.2. Luồng upload và tải xuống

1. Sinh và giữ `messageId`; xác nhận phiên, quyền thành viên và file hợp lệ.
2. Xin quyền upload vào đúng object path rồi upload file.
3. Khi upload thành công, ghi tin media bằng transaction như tin text.
4. Nếu ghi tin lỗi, giữ tham chiếu object đã upload để retry cùng ID; không upload lại vô hạn.
5. Khi mở file, xin URL tải có hạn sau khi kiểm tra quyền hiện tại. Không lưu URL ký có hạn làm địa chỉ vĩnh viễn trong Firestore.
6. Object upload thành công nhưng chưa có tin là file mồ côi; bản demo cần quy trình kiểm tra/dọn thủ công, chưa coi tác vụ dọn tự động là đã có.

**Thiết kế tích hợp:** dùng Supabase Edge Function `media-access` để kiểm tra danh tính Firebase và cấp quyền file. Firebase vẫn lưu toàn bộ dữ liệu nghiệp vụ; không tạo bản sao thành viên trên Supabase và không thêm Supabase Auth cho người dùng.

- App gửi Firebase ID token trong `Authorization: Bearer ...`. Function dùng xác thực Firebase trong handler, không dựa vào việc giải mã JWT mà bỏ qua chữ ký. Nếu tắt gateway verify JWT của Supabase để nhận token ngoài, handler vẫn bắt buộc xác minh chữ ký, issuer, audience, thời hạn và UID; lỗi xác thực dừng ngay.
- Function đọc Firestore bằng REST với chính Firebase ID token của người gọi để Rules được áp dụng, không dùng Firebase Admin để bỏ qua quyền. Request không đọc được document bảo vệ tương ứng thì không cấp quyền file.
- Upload chat: kiểm tra membership, người gửi và path thuộc UID đang đăng nhập; tạo quyền upload object mới, không cho ghi đè. Giới hạn kích thước/MIME được kiểm tra cả ở cấu hình bucket và luồng xác nhận metadata.
- Download chat: đọc document message, kiểm tra attachment trỏ đúng bucket/path và membership hiện tại; sau đó cấp signed download URL hạn 300 giây.
- Avatar: kiểm tra quyền hồ sơ hoặc nhóm như mục 8.1 trước khi cấp quyền. Quyền upload avatar nhóm chỉ dành cho chủ nhóm.
- Khóa quản trị Supabase chỉ đặt trong secret của Function. App không được truy cập bucket qua chính sách public hoặc quyền ghi trực tiếp bỏ qua Function.

Đây là lựa chọn kiến trúc, chưa phải dịch vụ đã được deploy/test. TV1 và TV4 triển khai ở giai đoạn media, kiểm tra dịch vụ sử dụng được trong gói Free không liên kết thanh toán; nếu có yêu cầu nâng gói thì dừng tích hợp media, giữ text chat hoạt động và báo đúng trở ngại, không tự bật thanh toán. Tham khảo [xác thực Edge Functions](https://supabase.com/docs/guides/functions/auth) và [Firestore REST với Firebase ID token](https://firebase.google.com/docs/firestore/use-rest-api).

Không đặt `service_role`/khóa bí mật trong APK. Không mở public bucket hoặc bỏ kiểm tra quyền để giải quyết lỗi tích hợp. Trước khi hoàn thiện cơ chế này, tiếp tục làm text chat, dùng dữ liệu giả cho UI media và không upload dữ liệu riêng tư thật.

URL đã cấp có thể còn dùng được đến khi hết hạn dù thành viên bị xóa. Dùng thời hạn ngắn và kiểm tra lại khi cấp URL mới; không cam kết thu hồi file đã tải. Tham khảo [bucket và quyền truy cập Supabase](https://supabase.com/docs/guides/storage/buckets/fundamentals).

## 9. Query, phân trang và realtime

Kích thước trang: 30 document.

| Mục đích | Query |
| --- | --- |
| Danh sách hội thoại | `conversations` lọc `memberIds array-contains uid`, sắp `lastMessageAt DESC`, limit 30 |
| Tin gần nhất | Subcollection `messages`, `sequence DESC`, limit 30 |
| Tin cũ hơn | Query tin với `startAfter` snapshot cuối trang trước |
| Bù tin sau gián đoạn | `sequence > lastSyncedSequence`, sắp ASC, tải từng trang đến khi hết |
| Danh bạ | Contacts của chính chủ, `addedAt DESC`, limit 30; đọc hồ sơ theo UID |
| Tìm người bằng số | Get đúng `phoneLookup/{phoneE164}` sau chuẩn hóa |

- Composite index bắt buộc: collection `conversations`, `memberIds` dạng ARRAY_CONTAINS và `lastMessageAt` DESC. TV1 tạo và lưu cấu hình index vào Git, kiểm thử với query đã quy định.
- Danh sách tin tải DESC nhưng hiển thị ASC. Cursor lấy từ snapshot thật, không từ chuỗi ngày hiển thị.
- Mỗi màn có một nguồn dữ liệu và một vòng đời listener rõ ràng. Xoay màn hình không tạo listener chồng hoặc gửi lại sự kiện đã xử lý.
- Tin rời khỏi cửa sổ listener có limit không đồng nghĩa bị xóa khỏi database. Gộp các trang và cập nhật theo ID.
- Khi ngắt kết nối lâu hoặc có nhiều tin hơn cửa sổ gần nhất, phải bù khoảng trống trước khi nâng mốc đồng bộ; chỉ nghe 30 tin mới nhất là chưa đủ.
- Rules không lọc hộ dữ liệu: query hội thoại phải có điều kiện thành viên phù hợp. Xem [quy tắc bảo mật query Firestore](https://firebase.google.com/docs/firestore/security/rules-query).

## 10. Tìm kiếm và trạng thái Android

- Tìm hội thoại theo tên người/nhóm trong tập hội thoại đã tải.
- Tìm nội dung TEXT trong các tin đã tải của hội thoại đang mở.
- Chuẩn hóa khoảng trắng, chữ hoa/thường và tiếng Việt có/không dấu theo cùng một hàm; không thay đổi nội dung gốc đã lưu.
- Debounce 300 ms; bỏ kết quả truy vấn cũ nếu từ khóa đã thay đổi.
- Khi chọn kết quả, mở đúng `conversationId` và cuộn tới `messageId`.
- Hiển thị “Tìm trong dữ liệu đã tải”; không gọi đây là tìm toàn bộ lịch sử trên server.
- Giữ conversationId, từ khóa và mốc cuộn theo ID qua ViewModel/SavedStateHandle. Nháp lưu Room với khóa `(uid, conversationId)` và các cột `text`, `updatedAtMs`; lưu sau 300 ms không nhập thêm và trước khi rời màn. Chỉ xóa nháp khi nội dung tương ứng đã vào hàng đợi gửi hoặc người dùng xóa nháp.
- Không đưa danh sách tin lớn, file nhị phân hoặc token vào saved state.

## 11. Ma trận phân quyền bắt buộc

Tất cả yêu cầu chưa được cho phép rõ ràng đều bị từ chối.

| Dữ liệu/thao tác | Người được phép | Điều kiện chính |
| --- | --- | --- |
| Get hồ sơ theo UID | Tài khoản đăng nhập | Chỉ trường hồ sơ chia sẻ; không mở list toàn bộ |
| Tạo/sửa hồ sơ | Chính chủ | Kiểu/độ dài đúng, không đổi createdAt |
| Đọc/sửa thông tin riêng | Chính chủ | Số điện thoại khớp Auth, locale hợp lệ |
| Get số điện thoại chính xác | Tài khoản đăng nhập | Không list; chỉ trả ánh xạ UID |
| Tạo ánh xạ số | Chính chủ sở hữu claim | UID và phone_number khớp; không tự chiếm số |
| Danh bạ | Chủ danh bạ | Không sửa danh bạ người khác |
| Tạo DIRECT | Một trong hai người | Hai UID khác nhau, hồ sơ tồn tại; Repository bắt buộc dùng thuật toán ID mục 6.1 |
| Tạo GROUP | Người tạo/chủ nhóm | Chủ nhóm nằm trong danh sách, số lượng hợp lệ |
| Đọc hội thoại/tin | Thành viên hiện tại | Kiểm tra membership trên server |
| Gửi tin | Thành viên hiện tại | senderId khớp Auth, transaction và preview hợp lệ |
| Đổi tên/ảnh, thêm/xóa người, chuyển chủ nhóm | Chủ nhóm | Không tạo trạng thái thiếu chủ hoặc UID trùng |
| Rời nhóm | Chính thành viên | Chỉ xóa UID mình; chủ nhóm phải xử lý chuyển quyền |
| Sửa/xóa tin đã gửi | Không cho trong v1 | Chưa làm tính năng này |
| Đọc/upload file | Người được cơ chế lưu file cấp quyền | Kiểm tra phiên, membership, đường dẫn và giới hạn file |

Không dùng Rules `allow read, write: if true` cho môi trường dùng chung. TV1 và người viết tính năng phải kiểm thử cả request hợp lệ lẫn request bị cấm; UI ẩn nút không thay thế phân quyền.

## 12. Hợp đồng bàn giao giữa các thành viên

Các hàm dưới đây là API nội bộ Java dùng chung. Tác vụ một lần trả `com.google.android.gms.tasks.Task<T>`. Theo dõi realtime nhận `DataObserver<T>` và trả `Subscription`; gọi `close()` để hủy. Repository nhận UID từ phiên Auth, không nhận UID người gửi do UI tự truyền.

| Phụ trách | Hợp đồng bàn giao |
| --- | --- |
| TV1 | Schema v1, Rules, index, cấu hình test và kết quả test quyền |
| TV2 | UID phiên hiện tại; `getProfile(uid)`, `findUserByPhone(phoneE164)`, `addContact(peerUid)`; điều hướng bàn giao peerUid |
| TV3 | `openDirect(peerUid)` trả conversationId; `observeConversations()`, `observeMessages(conversationId)`, `loadOlder(conversationId, cursor)`, `sendText(conversationId, messageId, text)` |
| TV4 | `createGroup(title, memberIds)`, `addMember(conversationId, peerUid)`, `removeMember(conversationId, peerUid)`, `leaveGroup(conversationId)`, `transferOwnership(conversationId, newOwnerUid)`; upload và `sendMedia(conversationId, messageId, type, attachment)` |
| TV5 | Chuỗi Việt–Anh, gọi thoại và video qua conversationId, kịch bản demo và báo cáo. |

Quy định chung:

- Fragment/Activity không tự ghi Firestore song song với Repository của cùng phân hệ.
- Màn chat nhận `conversationId`, đọc `type` để dùng chung cho DIRECT/GROUP; không tạo hai hệ lưu tin riêng.
- Model dùng chung tối thiểu: `UserProfile`, `Conversation`, `Message`, `Attachment`, `SendState`, `AppError`.
- Observer phát callback trên main thread; close có thể gọi nhiều lần an toàn và chặn callback phát về sau khi hủy. ViewModel sở hữu Subscription, hủy khi đổi hội thoại, đổi phiên hoặc onCleared.
- Lỗi có mã: `UNAUTHENTICATED`, `PERMISSION_DENIED`, `NOT_FOUND`, `VALIDATION`, `CONFLICT`, `NETWORK`, `QUOTA`, `UNKNOWN`; UI ánh xạ sang chuỗi tài nguyên.
- Khi đổi schema, PR phải ghi người bị ảnh hưởng, query/index/Rules cần đổi và cách xử lý dữ liệu demo cũ.

### 12.1. Model Java dùng chung

Model nghiệp vụ bất biến, khai báo bằng Java class với constructor/getter; không dùng Kotlin data class. DTO Firestore và Room entity là lớp riêng, mapper chuyển sang các model này. `String`/`Long`/tham chiếu được ghi nullable bên dưới mới được null; các trường khác bắt buộc có. Danh sách rỗng dùng list rỗng, không dùng null.

| Model | Các thuộc tính |
| --- | --- |
| `UserProfile` | `String uid`, `String displayName`, nullable `AvatarRef avatar`, `long createdAtMs`, `long updatedAtMs` |
| `AvatarRef` | `String provider`, `String bucket`, `String objectPath` |
| `Conversation` | `String id`, `ConversationType type`, `List<String> memberIds`, nullable `String ownerId`, nullable `String title`, nullable `AvatarRef avatar`, `String createdBy`, `long createdAtMs`, `long updatedAtMs`, `long nextSequence`, nullable `MessagePreview lastMessage`, `long lastMessageAtMs` |
| `MessagePreview` | `String messageId`, `long sequence`, `String senderId`, `MessageType type`, nullable `String text`, `long createdAtMs` |
| `Message` | `String id`, `String conversationId`, `String senderId`, `MessageType type`, nullable `String text`, nullable `Attachment attachment`, `long sequence`, `long createdAtMs` |
| `Attachment` | `String provider`, `String bucket`, `String objectPath`, `String fileName`, `String mimeType`, `long sizeBytes`, nullable `Long durationMs`, nullable `Long width`, nullable `Long height` |
| `PendingMessage` | `String uid`, `String conversationId`, `String messageId`, `MessageType type`, nullable `String text`, nullable `Attachment attachment`, nullable `String localFilePath`, `SendState state`, `long localCreatedAtMs`, `int attemptCount`, nullable `ErrorCode lastErrorCode` |
| `MessageCursor` | `String conversationId`, `long beforeSequence` |
| `MessagePage` | `List<Message> items`, nullable `MessageCursor nextCursor`, `boolean hasMore` |
| `AppError` | `ErrorCode code`, nullable `Throwable cause`; không chứa chuỗi thông báo đã dịch |

`Message` chỉ biểu diễn tin đã xác nhận trên server. Tin chờ nằm trong `PendingMessage`; UI ghép hai loại theo messageId. Nhờ vậy tin chờ không cần giả sequence hoặc timestamp server. Timestamp Firestore chuyển sang epoch milliseconds trong mapper; không ghi các trường `...Ms` trở lại document Firestore thay cho Timestamp.

Enum dùng đúng giá trị: `ConversationType { DIRECT, GROUP }`, `MessageType { TEXT, IMAGE, VIDEO, AUDIO, FILE }`, `SendState` theo mục 7.2, `ErrorCode` theo mục 12. Lỗi Task được bọc trong `AppException extends Exception` chứa `AppError`.

### 12.2. Chữ ký interface Java

```java
public interface Subscription {
    void close();
}

public interface DataObserver<T> {
    void onData(T data);
    void onError(AppError error);
}

public interface UserRepository {
    Task<UserProfile> getProfile(String uid);
    Task<UserProfile> findUserByPhone(String phoneE164);
    Task<Void> addContact(String peerUid);
    Task<Void> removeContact(String peerUid);
}

public interface ChatRepository {
    Task<String> openDirect(String peerUid);
    Subscription observeConversations(DataObserver<List<Conversation>> observer);
    Subscription observeMessages(
        String conversationId, DataObserver<List<Message>> observer);
    Task<MessagePage> loadOlder(
        String conversationId, MessageCursor cursor);
    Task<Message> sendText(
        String conversationId, String messageId, String text);
    Task<Message> sendMedia(
        String conversationId, String messageId,
        MessageType type, Attachment attachment);
}

public interface GroupRepository {
    Task<String> createGroup(String title, List<String> memberIds);
    Task<Void> renameGroup(String conversationId, String title);
    Task<Void> addMember(String conversationId, String peerUid);
    Task<Void> removeMember(String conversationId, String peerUid);
    Task<Void> leaveGroup(String conversationId);
    Task<Void> transferOwnership(String conversationId, String newOwnerUid);
}
```

Mỗi public interface nằm trong file Java cùng tên. Cả app đặt model và interface tại `vn.edu.hcmute.group2.chatapp.domain.model` và `vn.edu.hcmute.group2.chatapp.domain.repository`; implementation Firebase tại `data.repository`, mapper tại `data.mapper`, Room tại `data.local`. Đây là đường dẫn package tính từ package gốc `vn.edu.hcmute.group2.chatapp`.

- `findUserByPhone` không tìm thấy trả Task lỗi `NOT_FOUND`, không trả UserProfile null.
- `createGroup` tạo ban đầu với đúng hai UID gồm cả chủ nhóm; loại UID trùng và kiểm tra hồ sơ tồn tại. Để tạo nhóm có nhiều hơn hai người, client lần lượt gọi `addMember` cho các UID còn lại và xử lý kết quả từng bước.
- `observeConversations` phát cửa sổ 30 hội thoại mới nhất, sắp `lastMessageAt DESC`; không quảng cáo đã tải hết danh sách. `observeMessages` phát cửa sổ 30 tin mới nhất, đã sắp ASC cho UI. Mỗi callback là snapshot cửa sổ hiện tại, không phải delta; ViewModel gộp theo ID với lịch sử đã tải.
- `loadOlder` nhận cursor của tin cũ nhất đã có. Query lọc `sequence < beforeSequence`, sắp DESC, limit 30 rồi đảo ASC. Cursor không được dùng chéo conversationId. Trả trang rỗng, nextCursor null và hasMore false khi hết; khi nhận đủ 30 tin có thể cần thêm một request để xác định hết dữ liệu.
- `sendText`/`sendMedia` trả Task thành công khi server xác nhận; mất mạng không được trả thành công giả. Lớp hàng đợi Room gọi Repository và cập nhật trạng thái tương ứng.
- `sendMedia` chỉ nhận loại IMAGE/VIDEO/AUDIO/FILE và metadata sau khi upload thành công. Gửi TEXT qua hàm này là `VALIDATION`.
- Các hàm kiểm tra chuỗi/enum/quyền trước khi ghi, không tự đổi UID phiên hoặc sinh lại messageId do UI đã cấp.
- UI dùng fake implementation cùng interface để làm trước; thay bằng Firebase implementation không đổi chữ ký hàm.

## 13. Thứ tự triển khai

1. TV1 và TV2 tạo môi trường Firebase test, đăng nhập số test, hồ sơ và kiểm tra phiên.
2. TV1/TV2/TV3 triển khai schema, thuật toán ID DIRECT và Rules theo tài liệu; tạo danh bạ, mở một DM chung.
3. TV3 làm gửi text realtime trên hai thiết bị và cập nhật danh sách hội thoại.
4. Bổ sung retry cùng ID, phân trang, bù tin sau mất mạng, giữ trạng thái khi xoay.
5. TV4 tích hợp nhóm trên cùng màn chat và cùng schema messages.
6. Kiểm chứng tích hợp quyền Supabase rồi lần lượt thêm ảnh, video, ghi âm, tệp.
7. Hoàn thiện tìm kiếm dữ liệu đã tải, Việt/Anh, lỗi và demo toàn luồng.
8. Kiểm tra cuộc gọi Agora bằng hai tài khoản, bao gồm hủy, từ chối và kết thúc.

## 14. Checklist triển khai và nghiệm thu

### Nền tảng cần triển khai

- [ ] Tạo model/mapper theo đúng tên trường, kiểu dữ liệu, enum, giá trị null và giới hạn v1.
- [ ] Viết hàm tạo ID DIRECT dùng chung theo mục 6.1, có test cùng đầu vào đảo thứ tự.
- [ ] Tạo interface Java theo mục 12 và Room cho tin chờ/nháp theo mục 7 và 10.
- [ ] Kiểm thử gửi transaction cùng Rules trước khi xây nhiều màn phụ thuộc.
- [ ] Giai đoạn media: triển khai và kiểm chứng Edge Function, quyền Firebase → Supabase, avatar và file chat theo mục 8.

### Trước khi ghép tính năng

- [ ] A/B cùng mở DM vẫn thấy cùng một hội thoại.
- [ ] Hai người gửi đồng thời không trùng sequence, không mất tin, preview đúng.
- [ ] Gửi lại sau lỗi dùng cùng ID, không tạo tin thứ hai hoặc kéo preview về tin cũ.
- [ ] Không giả senderId, tự tăng counter, tự sửa preview hoặc tự thêm mình vào nhóm được.
- [ ] Người ngoài nhóm không đọc/gửi được; query thiếu điều kiện membership bị từ chối.
- [ ] Thành viên mới xem lịch sử; người rời/bị xóa bị chặn request mới.
- [ ] Chỉ chủ nhóm đổi thành viên/chuyển chủ; chủ nhóm không rời làm nhóm mất chủ.
- [ ] Bù đủ tin khi có hơn 30 tin mới trong lúc gián đoạn; tải lịch sử không trùng tin.
- [ ] Xoay lúc nhập/gửi/tìm không mất trạng thái đã cam kết, không nhân listener hoặc gửi lại tin.
- [ ] Đăng xuất/đổi tài khoản không hiện dữ liệu hoặc gửi hàng đợi của tài khoản trước.
- [ ] File quá giới hạn bị chặn; lỗi upload/ghi tin có retry và cách dọn object mồ côi.
- [ ] File chat riêng tư không mở được qua đường dẫn công khai; cấp URL mới kiểm tra membership.
- [ ] Tìm kiếm ghi đúng phạm vi dữ liệu đã tải, xử lý tiếng Việt và kết quả rỗng.
- [ ] Demo trên hai thiết bị với tài khoản test; không phát sinh SMS thật hoặc yêu cầu bật thanh toán.

Tài liệu này chưa triển khai các checklist. Mỗi PR phải cung cấp bằng chứng kiểm thử cho phần mình thay đổi; không đánh dấu hoàn thành chỉ vì AI đã sinh code.
