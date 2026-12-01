# Tiệc ảnh đôi và thông báo bản mới: spec thiết kế
Trạng thái: THAY THẾ bởi docs/superpowers/specs/2026-11-21-update-notice-rename-design.md (owner chọn A ngày 2026-11-21). Giữ để tham khảo.

- Ngày: 2026-11-21
- Trạng thái: chờ owner duyệt (gate). Chưa có code sản phẩm.
- Mốc code: `main` @ `adedd84`. Cây làm việc đang có thay đổi chưa commit của công việc khác (mục 15.2).
- Nhãn: **[R]** đã đọc trong repo, kèm đường dẫn:dòng. **[WF]** lấy từ CLAUDE.md, AGENTS.md hoặc skill. **[U]** chưa xác minh, phải kiểm tra trước khi build hoặc phát hành. **[Q]** quyết định của owner, có mặc định trong mục 12.

---

## 1. Tóm tắt và phạm vi

Hai việc:

1. **Tiệc ảnh đôi**: người dùng chụp đúng 3 tấm bằng máy ảnh, app ghép thành một khung ảnh đôi 1536×1536 px ngay trên máy, rồi người dùng chọn chia sẻ qua màn chia sẻ của hệ điều hành.
2. **Thông báo bản mới**: khi store đã có bản chứa tiệc ảnh đôi, app hiện một thẻ ở màn Home để báo. Nút "Cập nhật" chỉ mở trang app trong store. App không tải, không cài, không đổi bản.

Nguyên tắc: **cập nhật chỉ qua store**. App không có luồng cập nhật trong app. App chỉ thông báo.

Hai bản phát hành:

- **M1**, bản 1.0.1: chỉ có thông báo (bản "bridge"). Mục đích là để người đang dùng 1.0.0 có mã thông báo. Phụ thuộc Q1.
- **M2**, bản 1.1.0: có tiệc ảnh đôi và thông báo.

**Bỏ qua (skipped), thêm khi có yêu cầu cụ thể:**

- Cập nhật trong app (luồng tải trong app của Play, flexible hoặc immediate): loại. Owner đã chốt "cập nhật qua store thôi".
- Buộc cập nhật (force update qua Remote Config): chặn người dùng dùng app, trái với "chỉ thông báo". Thêm khi owner đổi yêu cầu.
- Thông báo ngoài app (email, push, Zalo): cần consent và dịch vụ mới. Thêm khi owner muốn và đã có kế hoạch consent.
- Upload ảnh, đồng bộ ảnh cặp đôi qua Firestore hoặc R2, Cloud Functions: ghép và chia sẻ không cần. Thêm khi có tính năng lưu ảnh chung.
- Lưu khung vào Thư viện ảnh từ trong app: không cần, người dùng lưu qua màn chia sẻ. Thêm khi owner yêu cầu, kèm quyền và khai báo tương ứng.
- Chụp nhiều tấm, đếm ngược, bộ lọc, khung mẫu, in: không thuộc thiết kế này (mục 3).
- CameraX riêng (preview trong app) trên Android: không cần khi dùng app máy ảnh của điện thoại. Thêm khi cần preview trong app.

---

## 2. Trả lời năm câu hỏi ban đầu

### 2.1 Cơ chế cập nhật hiện tại

- Chưa có mã kiểm tra phiên bản hay cập nhật trong app trên cả hai nền tảng. Manifest không có quyền CAMERA và không có `<queries>` [R] `app/src/main/AndroidManifest.xml:5–16`. Thư viện `androidx-camera` đã khai báo nhưng không có code dùng [R] `gradle/libs.versions.toml:99–102`. Không có thư viện App Update trong danh sách phụ thuộc [R] `gradle/libs.versions.toml`.
- Android: `versionCode 1`, `versionName "1.0.0"` [R] `app/build.gradle.kts:37–38`. `buildConfig` bật [R] `app/build.gradle.kts:110`. Người dùng nhận bản mới qua Google Play.
- iOS: `MARKETING_VERSION = 1.0.0`, `CURRENT_PROJECT_VERSION = 1` [R] `iosApp/Config/Base.xcconfig:4–5`. Info.plist lấy hai giá trị này qua `$(MARKETING_VERSION)` và `$(CURRENT_PROJECT_VERSION)` [R] `iosApp/InLoveIos/Info.plist:24–25, 39–40`. Người dùng nhận bản mới qua App Store.
- Kết luận: việc cập nhật do store thực hiện hoàn toàn. App không biết có bản mới hay không.

### 2.2 Tự động cập nhật

- Tự động cập nhật do người dùng bật trong Google Play hoặc App Store. App không điều khiển được [U] (kiến thức nền tảng, không có trong repo).
- Spec không giả định tỷ lệ người dùng đang bật tự động cập nhật.
- Hệ quả: thông báo trong app là cách duy nhất để báo người dùng biết có bản mới, vì app không thể buộc họ cập nhật.

### 2.3 Tiêu chí bảo mật hiện có và điều chỉnh

| Tiêu chí | Hiện trạng | Quyết định cho thiết kế này |
|---|---|---|
| Quyền | Android: INTERNET, ACCESS_NETWORK_STATE, POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, VIBRATE, RECEIVE_BOOT_COMPLETED, BILLING [R] `AndroidManifest.xml:5–16`. iOS: NSCameraUsageDescription và NSPhotoLibraryUsageDescription [R] `Info.plist:45, 47` | Không thêm quyền. Android không xin CAMERA (mở app máy ảnh qua intent). iOS dùng chuỗi camera đã có. |
| Chia sẻ file | `file_paths.xml` chỉ có `cache-path camera` [R] `app/src/main/res/xml/file_paths.xml:3` | Thêm đúng một `cache-path photo_party`. Không mở thư mục files/ hay external. |
| Component xuất ra ngoài | Không đổi | Không thêm activity, receiver hay provider exported. |
| Backend | Firebase Auth, Firestore, Functions, App Check | Không đổi. Tiệc không gọi backend. Không đổi App Check. |
| Mạng | Chưa có mã gọi store trong app [R, tìm kiếm trong `app/` và `iosApp/`; kiểm lại trước khi build] | Hai lời gọi mới, đều HTTPS: Play In-App Updates (client của Play, app không gửi dữ liệu) và iTunes Lookup (chỉ gửi bundle id và mã vùng). |
| Dữ liệu cá nhân | Kỷ niệm là LOCAL_ONLY [R] `app/src/main/java/com/example/domain/DataResidencyPolicy.kt:8` | Ảnh chỉ là file tạm trên máy, không gửi đi. Khóa thông báo chỉ chứa phiên bản và thời điểm. Không log. |
| Mở liên kết store | Chưa có | Chỉ mở URL cố định. Không mở URL lấy từ mạng. |
| Đọc chuỗi phiên bản | Chưa có | Chuỗi sai định dạng là "không biết", không hiện thẻ. |
| EXIF và vị trí trong ảnh | Chưa có | Khung vẽ lại từ pixel, không chép EXIF sang khung. [U] kiểm tra trên thiết bị. |
| Sao lưu | `allowBackup="true"` và `tools:replace` có `fullBackupContent` [R] `AndroidManifest.xml:20, 28` | Ảnh nằm trong cache, không nằm trong phạm vi sao lưu. [U] xác minh bằng quy tắc sao lưu hiện có. |

### 2.4 Deployment cần gì

- Android: AAB ký theo Play App Signing [U trạng thái, owner xác nhận]. Phát hành qua Play Console, bật staged rollout (Q7). Owner upload.
- iOS: archive và upload qua App Store Connect (cần macOS và Xcode, owner làm). Khuyến nghị bật phased release [U]. Cần App Store numeric id (Q15).
- Thứ tự: M1 lên store trước, chờ đủ người dùng chuyển sang bản có mã thông báo, rồi mới đưa M2 lên store. Thông báo không hiện cho ai cho đến khi store có bản có tiệc.
- Không commit, không push trong giai đoạn này [WF].
- Kiểm chứng theo mục "Mandatory Verification Gates" trong AGENTS.md (mục 9).

### 2.5 Quản lý phiên bản

- Quy tắc [WF/U]: Android `versionCode` tăng mỗi lần upload, không dùng lại. iOS build number là duy nhất trong cùng marketing version. Upload bị hủy vẫn có thể đốt một versionCode [U].
- M1: Android `versionCode 2`, `versionName 1.0.1`. iOS `MARKETING_VERSION 1.0.1`, `CURRENT_PROJECT_VERSION 2`.
- M2: Android `versionCode 3`, `versionName 1.1.0`. iOS `MARKETING_VERSION 1.1.0`, `CURRENT_PROJECT_VERSION 3`.
- `NOTICE_MIN` luôn bằng phiên bản đầu tiên có tiệc: Android code 3, iOS `1.1.0`. Nếu Q1 = không, phiên bản có tiệc là 1.0.1 (code 2), `NOTICE_MIN` cũng đổi theo.

---

## 3. Vì sao tiệc ảnh đôi không phải app photobooth

### 3.1 Phạm vi so sánh

"Photobooth" ở đây nói về một nhóm app: app tự điều khiển máy ảnh, chụp nhiều tấm trong một lượt và xử lý ảnh trong app. Đây là mô tả nhóm, không phải một app cụ thể. Spec chưa biết app cụ thể owner đang nghĩ tới. Nếu owner gửi tên app, hoặc APK của app do owner sở hữu, tôi sẽ so sánh cụ thể từng mục bằng skill `apk-product-review`.

### 3.2 Bảng so sánh theo hạng mục

| Hạng mục | App photobooth (mô tả chung, không nêu app cụ thể) | Tiệc ảnh đôi (thiết kế này) |
|---|---|---|
| Ai điều khiển máy ảnh | App tự mở camera và thường tự vẽ preview | Android: mở app máy ảnh của điện thoại qua intent, app không có camera API. iOS: màn chụp của hệ thống (`UIImagePickerController`) hiện lên trong app. App không tự vẽ preview. |
| Số tấm mỗi lượt | Thường nhiều tấm, chụp liên tiếp | Đúng 3 tấm, mỗi tấm một lần chụp do người dùng bấm |
| Đếm ngược, hiệu ứng | Thường có | Không |
| Bộ lọc, khung, mẫu | Thường có nhiều lựa chọn | Không. Một khung cố định 1536×1536 px |
| Quyền | Thường xin quyền camera, và trên Android thường xin quyền ghi hoặc đọc ảnh | Android không xin CAMERA. iOS không xin thêm quyền, chỉ dùng chuỗi camera đã có [R] `Info.plist:45` |
| Lưu ảnh | Thường tự lưu vào thư viện ảnh | App không ghi vào thư viện ảnh. Ảnh chỉ là file tạm trong cache. Khung chỉ rời máy khi người dùng chọn chia sẻ |
| Gửi lên mạng | Có thể có (upload, chia sẻ cloud) | Không. Không gọi backend, không ghi Firestore, không gọi Cloud Functions |
| Đầu ra | Thường có nhiều định dạng hoặc in ấn | Một file JPEG 1536×1536 px để chia sẻ |
| Tài khoản | Có thể yêu cầu | Tiệc không gọi backend. Thiết kế không thêm yêu cầu tài khoản mới |

**Điều cần nói rõ:** trên Android, app máy ảnh của điện thoại có thể tự lưu ảnh gốc vào thư viện theo cài đặt của máy. App InLove không kiểm soát việc đó [U]. Copy trong app và trên store không hứa gì về điều này.

### 3.3 Ba điểm khác biệt cốt lõi

1. **Ai điều khiển máy ảnh.** Android: app không mở API camera, chỉ gọi app máy ảnh và nhận đúng một ảnh cho mỗi lượt. iOS: màn chụp hệ thống. Không có preview riêng, không có đếm ngược, không chụp liên tục.
2. **Ảnh đi đâu.** Ảnh chỉ là file tạm trong cache. Khung được ghép trên máy. Khung chỉ rời máy khi người dùng bấm chia sẻ. App không ghi vào thư viện, không upload.
3. **Quyền và dữ liệu.** Không thêm quyền. Không có tài khoản mới, backend mới, analytics mới.

### 3.4 Bản nháp trước đó và lý do bỏ

- Bản nháp đầu: app tự mở camera bằng CameraX, chụp 3 tấm liên tiếp có đếm ngược, có preview trực tiếp, ghép dải nhiều tấm và tự lưu vào thư viện.
- Bỏ vì:
  - Cần quyền CAMERA và mã CameraX. Thư viện CameraX đã khai báo trong `gradle/libs.versions.toml:99–102` nhưng chưa có code nào dùng [R].
  - Lưu vào thư viện trên iOS cần key `NSPhotoLibraryAddUsageDescription`. `scripts/ios/check-platform-config.mjs:14` cấm key này [R].
  - Thiết kế lưu trữ và xóa ảnh phải làm thêm nhiều quyết định, trong khi yêu cầu chỉ là ghép 3 tấm và chia sẻ.

---

## 4. Thiết kế tiệc ảnh đôi

### 4.1 Trạng thái và chuyển trạng thái

Các trạng thái: `Intro`, `Waiting(k)`, `Capturing(k)`, `Reviewing(k)`, `Composing`, `Ready`, `Failed(kind, k)`. `k` là vị trí tấm, từ 1 đến 3.

| Từ | Sự kiện | Đến | Ghi chú |
|---|---|---|---|
| Intro | Bắt đầu | Waiting(1) | Xóa toàn bộ `photo_party/` |
| Waiting(k) | Mở máy ảnh | Capturing(k) | Tạo đường dẫn file mới (số lần thử tăng 1). Không mở được camera thì Failed(camera, k) |
| Capturing(k) | Có ảnh và file tồn tại | Reviewing(k) | |
| Capturing(k) | Người dùng hủy | Waiting(k) | Không báo lỗi |
| Capturing(k) | Có kết quả nhưng không có file | Waiting(k) + `err.capture` | |
| Reviewing(k) | Tiếp tục, k < 3 | Waiting(k+1) | |
| Reviewing(k) | Tiếp tục, k = 3 | Composing | |
| Reviewing(k) | Chụp lại | Waiting(k) | File cũ của tấm k được xóa sau khi file mới đã ghi xong |
| Composing | Ghép xong | Ready | Ghi `frame.jpg` trước, rồi mới xóa các tấm gốc (Q8) |
| Composing | Không decode hoặc không ghép được | Failed(compose) | Giữ các tấm gốc |
| Failed(compose) | Thử lại | Composing | Thiếu file tấm nào thì về Waiting(tấm đó) |
| Failed(camera, k) | Thử lại | Waiting(k) | |
| Ready | Chia sẻ | Ready | Lỗi mở màn chia sẻ hiện `err.share` ngay trên Ready, không đổi trạng thái |
| Ready | Làm tiệc mới | Intro | Xóa toàn bộ `photo_party/` |

**Khôi phục sau khi app bị đóng:**

- Android: trạng thái (k, số lần thử, tên file) lưu trong `SavedStateHandle` dưới dạng giá trị nguyên thủy. Khi phục hồi, nếu file thiếu thì đưa về `Waiting(k)` và hiện `err.capture`. `Composing` giữ nguyên và không phát effect nào. ViewModel mới là nơi khởi động ghép, đúng một lần (mục 4.5). `Ready` mà thiếu `frame.jpg` thì về `Intro`, vì không còn gì để chia sẻ. Phục hồi không bao giờ xóa thư mục cache và không bao giờ phát `Compose`.
- Kiểm tra lại (`recheck`) chạy mỗi lần vào màn tiệc, không chỉ lúc tạo ViewModel. Hộp thoại trên Home có thể dùng lại ViewModel còn sống, nên `frame.jpg` có thể đã bị xóa từ lần trước. `recheck` không bao giờ phát `Compose`: nếu `Ready` thiếu `frame.jpg` thì về `Intro`, nếu thiếu file ảnh thì về `Waiting(k)` với `err.capture`.
- iOS: trạng thái ở bộ nhớ. Khi app bị đóng, mở lại sẽ về Intro. File còn sót sẽ được xóa ở lần "Bắt đầu" tiếp theo.

### 4.2 Chụp

- **Android.** Dùng `ActivityResultContracts.TakePicture` với một Uri từ FileProvider trỏ tới `cacheDir/photo_party/shot_<k>_<attempt>.jpg`. Không xin CAMERA. Không thêm `<queries>`: precedent `TakePicture` đang chạy trên cùng targetSdk [R] `app/src/main/java/com/example/ui/screens/EditMyProfileDialog.kt:188`, `ui/dialogs/CoupleProfileEditDialog.kt:192`. Nếu không có app máy ảnh, lỗi `ActivityNotFoundException` được bắt và đưa về `Failed(camera, k)` với `err.camera`.
- **iOS.** Dùng `UIImagePickerController` với `sourceType = .camera`, bọc trong `UIViewControllerRepresentable`. Kiểm tra `isSourceTypeAvailable(.camera)` trước. Không có camera (Simulator) thì `Failed(camera, k)`. Ảnh trả về được ghi JPEG chất lượng 90 vào `Caches/photo_party/shot_<k>_<attempt>.jpg`.
- **[U] quan trọng:** `UIImagePickerController` có tự lưu ảnh vào Thư viện ảnh hay không. Nếu có, không được thêm key nào mà `check-platform-config.mjs:14` cấm. Đây là cổng **G-PICK**: chủ app kiểm tra trên iPhone thật trước khi bất kỳ việc nào của W5 (M2) bắt đầu. Nếu ảnh bị lưu vào Thư viện, dừng lại và hỏi chủ app. Không thêm key bị cấm để giải quyết.

### 4.3 Ghép khung

- Khung: 1536×1536 px. Ảnh 1 và ảnh 2 là hình vuông ở hai ô 768×768 phía trên. Ảnh 3 là dải 2:1 (1536×768) ở phía dưới.
- Giải mã:
  - Android: `BitmapFactory` đọc kích thước trước. Không dùng `AvatarSizing.inSampleSize` cho việc này: nó chọn luỹ thừa 2 lớn nhất sao cho cạnh dài / s vẫn ≥ maxSide [R] `AvatarSizing.kt:31–38`, nên ảnh 4032 px ra s = 1 (bitmap khoảng 48 MB). Dùng hàm mới `decodeSampleSize` (hàm thuần, không gọi `AvatarSizing`): luỹ thừa 2 nhỏ nhất `s` sao cho cạnh dài ≤ 2048 · s; trả về 1 khi cả hai cạnh bằng 0. Vector: (4032, 3024) → 2; (2048, 1536) → 1; (4096, 3072) → 2; (8000, 6000) → 4; (16384, 1) → 8; (4097, 1) → 4; (0, 0) → 1. Xoay theo EXIF. Tái dùng hàm EXIF của `AvatarSizing` (mục 8). Hàm EXIF và `orient` đang là `private`, sẽ đổi sang `internal` chỉ để đổi phạm vi truy cập, không đổi hành vi avatar [R] `app/src/main/java/com/example/data/media/AvatarSizing.kt:23, 32, 45, 78, 84`.
  - iOS: `CGImageSourceCreateThumbnailAtIndex` với `kCGImageSourceThumbnailMaxPixelSize = 2048` và `kCGImageSourceCreateThumbnailWithTransform = true`.
- Hình học xác định (mục 4.4). Kích thước đã xoay là kích thước dùng để tính.
- Ảnh có cạnh nhỏ hơn 2 px, không decode được, hoặc hình học trả về "không hợp lệ" thì `err.compose`.
- Vẽ: nền trắng 1536×1536, vẽ từng vùng cắt vào ô đích. Android dùng `Paint(FILTER_BITMAP_FLAG)`; iOS dùng `CGInterpolationQuality.medium`, không phải `.high`. Việc hai mức này cho kết quả tương đương bilinear là [U], kiểm tra trên macOS. Lưu JPEG chất lượng 90. Kiểm tra pixel dùng dung sai ±8 mỗi kênh tại các điểm kiểm tra của từng ô, không so sánh byte. Tấm test là ảnh bốn góc, mỗi góc một màu, biên đặt lệch ở 7/25 kích thước nguồn theo cả hai chiều, đo bằng pixel của file gốc (tấm 1 300×400: x = 84, y = 112; tấm 2 400×300: x = 112, y = 84; tấm 3 200×300: x = 56, y = 84). Tấm 3 không dùng 200×100 vì ở đó dải 2:1 là cả ảnh, không điểm kiểm nào phân biệt cắt với kéo giãn. Với biên 1/3 và 2/5 cũ, tấm 1 và 2 không có điểm nào phân biệt; với biên mới mỗi tấm có 3 trong 9 điểm cho kết quả khác. Điểm kiểm tra là tâm và các điểm ở 25% và 75% của từng ô. Kỳ vọng tính từ hình học cắt và tỉ lệ, nên ảnh bị kéo giãn hoặc cắt lệch sẽ không khớp. Test EXIF: ảnh iOS thô 400×300 gắn orientation 6 (hiển thị 300×400, biên tại x = 84, y = 112); tắt `kCGImageSourceCreateThumbnailWithTransform` thì test phải đỏ. Bỏ bước cắt (kéo giãn cả ảnh vào ô) cũng phải làm test đỏ, trong cả bộ kiểm thử Android và iOS.
- Ghi an toàn: ghi vào `frame.jpg.tmp`, rồi đổi tên thành `frame.jpg`. Nếu đổi tên lỗi thì xóa `.tmp` và báo `err.compose`. Không để lại file khung hỏng hay file `.tmp`.

### 4.4 Hình học (logic thuần, dùng chung)

Với số nguyên không âm, `/` là chia lấy phần nguyên (floor).

- `square(w, h)`: `s = min(w, h)`, `x = (w − s) / 2`, `y = (h − s) / 2`. Kết quả `(x, y, s, s)`.
- `band(w, h)`:
  - Nếu `w ≤ 2h`: `hb = w / 2`, kết quả `((w − 2·hb) / 2, (h − hb) / 2, 2·hb, hb)`.
  - Ngược lại: kết quả `((w − 2h) / 2, 0, 2h, h)`.
  - Nếu `hb < 1` (tức là `w < 2`) thì không hợp lệ.
- Vùng đích:
  - Tấm 1: `(0, 0, 768, 768)`.
  - Tấm 2: `(768, 0, 768, 768)`.
  - Tấm 3: `(0, 768, 1536, 768)`.
- Vector kiểm thử (w×h → square | band). Kiểm lại bằng tay trước khi viết spec:

| w×h | square | band | Ghi chú |
|---|---|---|---|
| 3000×4000 | (0, 500, 3000, 3000) | (0, 1250, 3000, 1500) | ảnh dọc 3:4 |
| 4000×3000 | (500, 0, 3000, 3000) | (0, 500, 4000, 2000) | ảnh ngang 4:3 |
| 3001×4000 | (0, 499, 3001, 3001) | (0, 1250, 3000, 1500) | lẻ, floor |
| 1000×3000 | (0, 1000, 1000, 1000) | (0, 1250, 1000, 500) | ảnh rất dọc |
| 3000×1000 | (1000, 0, 1000, 1000) | (500, 0, 2000, 1000) | ảnh rất ngang |
| 2000×1000 | (500, 0, 1000, 1000) | (0, 0, 2000, 1000) | đúng tỷ lệ 2:1 |
| 200×300 | (0, 50, 200, 200) | (0, 100, 200, 100) | tấm 3 của fixture ghép (mục 4.3, 9.1) |
| 1×1 | (0, 0, 1, 1) | không hợp lệ | band bị từ chối |

- Lý do chọn 2+1 (Q4): với ảnh dọc 3:4, ô vuông giữ 75% chiều cao, dải 2:1 giữ 37,5%. Ba dải 3:1 xếp dọc chỉ giữ mỗi dải 25% chiều cao, dễ cắt mất người.

### 4.5 Lưu tạm và dọn dẹp

- Thư mục: Android `cacheDir/photo_party/`, iOS `Caches/photo_party/`.
- Xóa toàn bộ thư mục khi: bấm "Bắt đầu" ở Intro, hoặc bấm "Làm tiệc mới". Không xóa khi phục hồi trạng thái.
- Sau khi `frame.jpg` ghi xong, xóa các tấm gốc (Q8). Nếu xóa lỗi thì bỏ qua, file nằm trong cache.
- Job ghép có số thế hệ (generation). Mỗi tiệc chỉ có một job ghép chạy tại một thời điểm. Trên iOS, `@MainActor PhotoPartyJob` sở hữu Task, còn việc nặng chạy trong `composeParty` không thuộc MainActor (không dùng `Task.detached`). Khi bấm "Bắt đầu", "Làm tiệc mới", hoặc ViewModel bị hủy, job đang chạy bị hủy và được chờ kết thúc trước khi xóa thư mục. Kết quả của job cũ bị bỏ, không ghi vào tiệc mới.
- Không xóa `frame.jpg` khi màn chia sẻ mở. Người nhận có thể đọc file sau khi màn chia sẻ đóng.
- `frame.jpg` nằm trong cache đến khi bắt đầu tiệc mới hoặc khi hệ điều hành dọn cache. Đây là rủi ro đã chấp nhận, ghi ở mục 13.

### 4.6 Chia sẻ

- **Android:** `Intent.ACTION_SEND`, `type = image/jpeg`, `EXTRA_STREAM` là Uri FileProvider của `frame.jpg`, cờ `FLAG_GRANT_READ_URI_PERMISSION`. Mở qua `Intent.createChooser`. Lỗi thì `err.share`.
- **iOS:** `ShareLink(item:)` với URL của `frame.jpg`. Có tiền lệ `ShareLink` trong `iosApp/InLoveIos/Views/CouplePairingSheet.swift:158` và `GiftConciergeView.swift:231, 284` [R]. [U] kiểm tra trên iPad (vị trí popover).

### 4.7 Vị trí trong app

- Thẻ "Tiệc ảnh đôi" trên màn Home.
  - Android: `ui/screens/home/PhotoPartyEntryCard.kt`, gọi từ `LoveHomeScreen.kt` bằng đúng một dòng gọi. `LoveHomeScreen.kt` hiện khoảng 409 dòng, trần 550 [R] `scripts/qa/check-architecture.mjs`.
  - iOS: `iosApp/InLoveIos/Views/LoveHomeView.swift` (328 dòng).
- Màn tiệc là một màn riêng. Không thêm logic vào `InLoveViewModel.kt` (ratchet 1550) hay `MainActivity.kt` (ratchet 665).
- Miễn phí (Q6).
- Vùng chạm tối thiểu: mọi nút trên màn tiệc và thẻ cập nhật có vùng chạm ít nhất bằng `MinTouchBox` trên Android (`ui/theme/Theme.kt:105–114`), và 48 pt trên iOS.
- Sacred zone: gọi enter và exit `SacredZone.MEMORY_CAPTURE_FLOW` quanh màn tiệc, giống iOS đã làm ở `MemoriesGridView.swift:230–231` [R]. Trên Android, `AdsManagerImpl.enterSacredZone` và `exitSacredZone` tồn tại tại `AdsManagerImpl.kt:94, 98` [R]. Hiện không có tác dụng vì quảng cáo xen kẽ và mở app đang tắt [R] `AdsManagerImpl.kt:333–334`. Giữ để không quên khi bật lại.

### 4.8 Logic dùng chung và bản sao iOS

- Kotlin `commonMain`: `PhotoPartyGeometry` (mục 4.4) và `PhotoPartyFlow` (mục 4.1, hàm chuyển trạng thái thuần). Test ở `commonTest`.
- Swift `InLoveIosCore` (gói Swift, không phải target app): bản sao `PhotoPartyGeometry.swift` và `PhotoPartyFlow.swift`, cùng bảng vector ở mục 4.4 và cùng chuỗi sự kiện ở mục 4.1. Cũng nằm trong gói: `PhotoPartyCompose.swift` (CoreGraphics, có test pixel; `composeParty` không thuộc MainActor, `@MainActor PhotoPartyJob` sở hữu Task và cancel-and-join), `PartyGeneration` (số thế hệ cho job ghép) và `UpdateNoticeService.swift` (mục 5). Chỉ bộ chọn ảnh máy ảnh nằm trong app target, vì API camera của UIKit không có trên macOS. Test chạy trên macOS hoặc CI. CI chỉ chạy test của gói [R] `.github/workflows/ci.yml:77–82`, nên logic không đặt ngoài gói.
- Không đưa qua bridge `iosMain`. Lý do: bridge có ràng buộc riêng (`scripts/kmp/check-ios-bridge.sh`), và tính năng này không cần bridge. Rủi ro lệch hai bản được giảm bằng cùng bảng vector ở cả hai bên.
- Không đặt tên interface trong `commonMain` kết thúc bằng `Gateway`, `Api`, `Invoker`, `Storage`, `Store`, `Clock`, `Engine` (AGENTS.md rule 6). Thời gian được truyền vào như tham số.

---

## 5. Thông báo bản mới

### 5.1 Quy tắc hiển thị

Thẻ hiện khi **cả bốn** điều kiện đúng:

1. `installed < NOTICE_MIN`
2. `store` không rỗng (đã biết phiên bản trên store)
3. `store ≥ NOTICE_MIN`
4. `dismissed_for ≠ NOTICE_MIN`

Ý nghĩa: điều kiện 1 và 3 nghĩa là người dùng đang ở bản cũ và store đã có bản có tiệc. Người đã ở bản có tiệc không thấy gì.

Hệ quả: M1 (1.0.1) chỉ hiện thẻ khi store đã có 1.1.0. Trước đó không hiện.

Hàm thuần `shouldShowNotice(installed, store, minVersion, dismissedFor)`:
- Kotlin: generic trên `Comparable<T>`, dùng ở `commonMain`, `Int` cho Android.
- Swift: cùng quy tắc, so sánh chuỗi phiên bản (mục 5.3), đặt trong `InLoveIosCore`.

### 5.2 Nguồn phiên bản trên store

**Android.** Thư viện Play In-App Updates, chỉ đọc (Q11):
- `AppUpdateManager.appUpdateInfo`, sau đó kiểm tra `updateAvailability() == UPDATE_AVAILABLE`.
- Nếu đúng: `store = availableVersionCode()`. Nếu không: `store = null`.
- Không gọi `startUpdateFlow`.
- Thư viện `com.google.android.play:app-update`: phiên bản [U], chưa có trong `gradle/libs.versions.toml`.
- [U] `availableVersionCode()` chỉ có nghĩa khi `UPDATE_AVAILABLE`. Hành vi với internal test track và staged rollout cần kiểm tra trước khi tin.

**iOS.** iTunes Lookup (Q12):
- `GET https://itunes.apple.com/lookup?bundleId=<bundle-id>&country=<alpha-2>`.
- `results[0].version` là `store`. `resultCount = 0` thì `store = null`.
- `country` là mã vùng hai chữ của thiết bị (`Locale.current.region`). Không dùng `countryCode` của StoreKit vì đó là mã ba chữ [U].
- Không có mã vùng thì bỏ qua kiểm tra.
- Chưa có App Store numeric id (Q15) thì không gọi lookup và không hiện thẻ trên iOS.
- Id là tham số khởi tạo `appStoreId` của dịch vụ, mặc định `productionAppStoreId = nil`. Test tiêm một id thử để chạy đủ nhánh: lookup thành công, lỗi, bị hủy, và nhánh nil (bảng hành vi (a) đến (f) của T7 trong plan). Mã sản xuất không cần sửa để kiểm thử.
- Thời gian chờ 10 giây [quyết định, không phải yêu cầu store].

**Bản sideload (Android không cài từ Play):** Play không trả thông tin, `updateAvailability` không phải `UPDATE_AVAILABLE`, nên `store = null`. Không hiện thẻ.

### 5.3 So sánh phiên bản

- Android: số nguyên `versionCode`. `installed = BuildConfig.VERSION_CODE`. `store = availableVersionCode()`.
- iOS: chuỗi `a.b.c`, tối đa 4 đoạn số. Đoạn thiếu tính bằng 0 (`1.1` bằng `1.1.0`). Có ký tự không phải số, rỗng, hoặc hơn 4 đoạn thì là "không biết", không hiện thẻ. `installed = CFBundleShortVersionString`.
- "Không biết" ở bất kỳ vế nào thì không hiện thẻ.

### 5.4 Chu kỳ kiểm tra và lưu trạng thái

- Thời điểm kiểm tra: khi app vào foreground. Android: `LifecycleResumeEffect` trên thẻ Home. iOS: `scenePhase == .active` đọc trong thẻ `iosApp/InLoveIos/Views/UpdateNoticeCard.swift`. Không sửa `InLoveIosApp.swift` (có `scenePhase` ở `:20–25` [R]) để giữ phạm vi nhỏ (mục 8.4).
- Mỗi lần vào foreground:
  1. Đọc trạng thái đã lưu, tính quy tắc hiển thị ngay. Không cần mạng.
  2. Nếu đến hạn (`isDue`) thì gọi store.
- `isDue(last, now)`: đúng nếu `last` là rỗng, hoặc `now − last ≥ 24 giờ`, hoặc `last > now` (đồng hồ bị lùi). Chu kỳ 24 giờ là Q3.
- Tại một thời điểm chỉ có một lần kiểm tra. Foreground mới khi đang kiểm tra thì không gọi store thêm.
- Thành công: ghi `notice_store_version`, hoặc xóa nếu `store = null` (store không trả về thông tin). Sau đó ghi `notice_last_check_ms = now`.
- Lỗi (mạng, HTTP, hết giờ, dữ liệu không đọc được): giữ nguyên `notice_store_version` cũ. Sau đó ghi `notice_last_check_ms = now`, nên không kiểm tra lại trước 24 giờ.
- Bị hủy: không ghi gì cả.
- Kết quả của lần kiểm tra cũ đến muộn không ghi đè kết quả mới.

| Khóa | Android (SharedPreferences, file `update_notice`) | iOS (UserDefaults) | Ý nghĩa |
|---|---|---|---|
| `notice_last_check_ms` | Long | Int64, số mili giây (kiểu số, không phải chuỗi) | lần kiểm tra store gần nhất |
| `notice_store_version` | Int (versionCode) | String | phiên bản store đã biết. Không có khóa nghĩa là không biết |
| `notice_dismissed_for` | Int | String | đã bấm "Đóng" cho phiên bản này |

- Tên khóa giống nhau trên hai nền tảng. Kiểu dữ liệu khác nhau theo nền tảng. Test vòng đi-về (round trip) kiểm tra đúng các kiểu này trên cả hai nền tảng.
- `PrivacyInfo.xcprivacy` đã khai báo UserDefaults [R] `iosApp/InLoveIos/PrivacyInfo.xcprivacy:15`. [U] lý do khai báo còn đúng cho khóa mới.

### 5.5 Nút và hành động

- Thẻ gồm nội dung `notice.body`, nút `notice.open` ("Cập nhật") và nút `notice.close` ("Đóng").
- **Cập nhật:**
  - Android: mở `market://details?id=<applicationId>`. Nếu không có app Play thì mở `https://play.google.com/store/apps/details?id=<applicationId>`.
  - iOS: mở `https://apps.apple.com/app/id<app-id>`.
  - Không đổi trạng thái thẻ.
- **Đóng:** ghi `notice_dismissed_for = NOTICE_MIN`. Thẻ biến mất ngay và không hiện lại cho đến khi có mục tiêu mới (`NOTICE_MIN` mới).
- Không có nút "Để sau" (đã bỏ so với bản nháp).
- Vùng chạm tối thiểu 48 dp/pt [WF AGENTS.md, DESIGN.md].

### 5.6 Giới hạn tiếp cận và các lựa chọn

**Giới hạn.** Bản cũ không có mã thông báo sẽ không bao giờ hiện thẻ. Người đang dùng 1.0.0 phải cài 1.0.1 (M1) trước. Không có cách nào khác để báo họ trong phạm vi "chỉ thông báo trong app".

**Các lựa chọn** (nhãn đặt lại trong spec này, nhãn cũ trong chat không còn):

- **A. Không làm thông báo.** Không rủi ro, nhưng không ai biết có tiệc.
- **B. M1 bản 1.0.1 chỉ có thông báo, rồi M2 1.1.0.** Khuyến nghị nếu Q1 = có.
- **C. Buộc cập nhật qua Remote Config.** Loại: chặn người dùng dùng app, trái "chỉ thông báo".
- **D. Luồng cập nhật trong app (Play In-App Updates).** Loại: owner đã chốt cập nhật qua store.
- **E. Thông báo ngoài app (email, push, Zalo).** Ngoài phạm vi: cần consent và dịch vụ mới.

Khuyến nghị: B nếu Q1 = có. Nếu Q1 = không thì chỉ cần M2, vì không có người dùng 1.0.0 để báo.

### 5.7 Rủi ro của thông báo

- **iOS phased release:** lookup báo bản mới ngay, nhưng máy được tải dần. Thẻ có thể hiện khi App Store chưa cho máy đó cập nhật. Giảm rủi ro: nút mở trang app trong store, nơi store hiển thị đúng trạng thái [U].
- **Android staged rollout:** `UPDATE_AVAILABLE` có thể chỉ đúng với người trong đợt phát hành. Nếu vậy thì thẻ hiện đúng người có thể cập nhật. [U] cần kiểm tra.
- **Track:** người trong internal testing có thể thấy bản khác production [U].
- **Sideload và máy không có Play:** không hiện thẻ (đúng thiết kế).
- **Độ trễ lookup:** sau khi bản mới lên store, lookup có thể chậm vài giờ [U].
- Thẻ có thể hiện ngay cả khi app vừa tự cập nhật xong. Chấp nhận, thẻ sẽ biến mất ở lần vào foreground sau.

### 5.8 Dữ liệu gửi đi

- Play In-App Updates: client của Play trên máy tự xử lý. App không gửi thêm.
- iTunes Lookup: bundle id và mã vùng hai chữ trong URL. Không có ID người dùng, không có dữ liệu kỷ niệm. Không dùng App Check, vì đây không phải backend của app.
- Không có analytics mới.

---

## 6. Thứ tự phát hành và phiên bản

| Bước | Nội dung | Android | iOS | Điều kiện |
|---|---|---|---|---|
| M1 | Bản bridge: chỉ thông báo, chưa có tiệc | versionCode 2, 1.0.1 | 1.0.1, build 2 | Q1 = có |
| M1 lên store | Play: production, staged (Q7). App Store: phased release [U] | | | owner upload |
| (chờ) | Người dùng 1.0.0 chuyển sang 1.0.1 | | | owner quyết thời điểm, khuyến nghị đủ thời gian |
| M2 | Tiệc ảnh đôi và thông báo | versionCode 3, 1.1.0 | 1.1.0, build 3 | M1 đã lên store |
| M2 lên store | Thông báo bắt đầu hiện cho bản cũ có mã thông báo | | | owner upload |

Nếu Q1 = không: bỏ M1, phát hành M2 với versionCode 2 và 1.0.1, `NOTICE_MIN` theo đó. Lúc đó chưa có ai cần thông báo.

---

## 7. Copy (chuỗi giao diện và store)

Quy ước: key có hậu tố `.vi` và `.en` khi có hai ngôn ngữ. Store chỉ có một bản để đối chiếu. Nội dung giữa các khối ```text là danh sách `key: giá trị`, script đếm ký tự đọc đúng các dòng này.

Quy tắc viết copy:
- Không dùng từ "store" trong bản tiếng Việt (Q14). Dùng "cửa hàng ứng dụng".
- Không có thuật ngữ cơ sở dữ liệu hay lưu trữ trong copy giao diện (ARCH-05).
- Không hứa về ảnh gốc hay thư viện ảnh.

### 7.1 Thông báo bản mới

```text
notice.body.vi: Có bản InLove mới có tiệc ảnh đôi. Cập nhật trong cửa hàng ứng dụng để dùng tính năng này.
notice.body.en: A newer InLove has the Couple Photo Party. Update it from the app store to try it.
notice.open.vi: Cập nhật
notice.open.en: Update
notice.close.vi: Đóng
notice.close.en: Close
```

### 7.2 Tiệc ảnh đôi

```text
party.title.vi: Tiệc ảnh đôi
party.title.en: Couple Photo Party
party.entry.vi: Ghép 3 tấm ảnh thành một khung ảnh đôi
party.entry.en: Make one couple frame from 3 photos
party.intro.vi: Ghép 3 tấm thành một khung ảnh đôi ngay trên máy này. Khung chỉ được chia sẻ khi bạn chọn chia sẻ.
party.intro.en: Take 3 photos and combine them into one couple frame on this device. The frame is shared only when you choose to share it.
party.start.vi: Bắt đầu
party.start.en: Start
party.step.vi: Ảnh {n} trên 3
party.step.en: Photo {n} of 3
party.hint.vi: Đặt hai bạn ở giữa khung hình để ảnh không bị cắt mất.
party.hint.en: Place you both in the middle of the frame so nothing gets cut off.
party.shoot.vi: Mở máy ảnh
party.shoot.en: Open camera
party.next.vi: Tiếp tục
party.next.en: Continue
party.retake.vi: Chụp lại
party.retake.en: Retake
party.share.vi: Chia sẻ khung ảnh
party.share.en: Share frame
party.restart.vi: Làm tiệc mới
party.restart.en: Start a new party
party.composing.vi: Đang ghép khung...
party.composing.en: Making your frame...
```

### 7.3 Lỗi

```text
err.camera.vi: Thiết bị này không mở được máy ảnh để chụp. Thử lại trên thiết bị khác nhé.
err.camera.en: This device could not open the camera to take photos. Try another device.
err.capture.vi: Chưa nhận được ảnh vừa chụp. Thử chụp lại nhé.
err.capture.en: No photo came back from the camera. Try again.
err.compose.vi: Chưa ghép được khung ảnh. Thử làm lại nhé.
err.compose.en: Could not make the frame. Try again.
err.share.vi: Chưa mở được màn hình chia sẻ. Thử lại nhé.
err.share.en: Could not open the share screen. Try again.
```

### 7.4 Store (chỉ để đưa vào store, chưa áp dụng)

```text
store.name.a: InLove: Tiệc Ảnh Đôi
store.name.b: InLove: Kỷ Niệm Đôi
store.name.c: Đôi Mình: Tiệc Ảnh
store.party.vi: Tiệc ảnh đôi: chụp đúng 3 tấm bằng máy ảnh của điện thoại, rồi ghép thành một khung ảnh đôi ngay trên máy. Khung chỉ được chia sẻ khi bạn chọn. Ảnh không được tải lên máy chủ.
store.party.en: Couple Photo Party: take exactly 3 photos with your phone's camera and combine them into one couple frame on this device. The frame is shared only when you choose to share it. Photos are not uploaded to any server.
store.keywords.vi: hẹn hò,quà tặng,sinh nhật,khung ảnh,couple,lưu niệm,yêu nhau
```

Giới hạn: `store.name.*` ≤ 30 ký tự. `store.party.*` ≤ 500 ký tự. `store.keywords.vi` ≤ 100 byte UTF-8 (chỉ App Store có trường này). Mục đích đếm: scratchpad `copy-counts-spec.tsv`.

---

## 8. Thay đổi file (dự kiến, plan sẽ chốt)

Các file có thay đổi chưa commit của công việc khác: xem mục 15.2. Không revert. Trước khi sửa file nào trong danh sách đó, xem `git diff` của file đó.

### 8.1 Android: file mới

- `shared/src/commonMain/kotlin/com/example/shared/party/PhotoPartyGeometry.kt`
- `shared/src/commonMain/kotlin/com/example/shared/party/PhotoPartyFlow.kt`
- `shared/src/commonMain/kotlin/com/example/shared/update/UpdateNoticeRules.kt`
- `shared/src/commonTest/kotlin/com/example/shared/party/` và `.../update/` (test)
- `app/src/main/java/com/example/party/`: `PhotoPartyFiles.kt` (thư mục cache, Uri FileProvider, intent chia sẻ), `PhotoPartyCompositor.kt` (`decodeSampleSize`, giải mã, ghép, ghi). Không có file capture hay share riêng: launcher `TakePicture` nằm trong `PhotoPartyScreen.kt`.
- `app/src/main/java/com/example/ui/viewmodel/controllers/PhotoPartyViewModel.kt` (StateFlow, SavedStateHandle)
- `app/src/main/java/com/example/ui/screens/party/PhotoPartyScreen.kt`
- `app/src/main/java/com/example/ui/screens/home/PhotoPartyEntryCard.kt`
- `app/src/main/java/com/example/ui/screens/home/UpdateNoticeCard.kt`, `app/src/main/java/com/example/ui/screens/home/HomeReleaseCards.kt` (gom các thẻ phát hành trên Home, một dòng gọi trong `LoveHomeScreen.kt`)
- `app/src/main/java/com/example/update/`: `UpdateNoticeStore.kt` (SharedPreferences), `UpdateNoticeChecker.kt` (Play, chỉ đọc), `UpdateNoticeViewModel.kt`
- Test: `app/src/test/java/com/example/party/`, `.../update/`, `.../ui/viewmodel/controllers/PhotoPartyViewModelTest.kt`, `app/src/test/java/com/example/ui/screens/PhotoPartyScreenTest.kt` (Robolectric Compose, T20). Robolectric khi cần

### 8.2 Android: file sửa

- `app/build.gradle.kts`: dòng 37–38 (version), thêm một dependency `app-update`. Không đọc toàn bộ file. Không đọc hay in dòng 42.
- `gradle/libs.versions.toml`: thêm `app-update`.
- `app/src/main/AndroidManifest.xml`: không đổi (không thêm `<queries>`, không thêm CAMERA).
- `app/src/main/res/xml/file_paths.xml`: thêm `cache-path photo_party`.
- `strings.xml`: không sửa. Chữ trên thẻ và màn tiệc viết trực tiếp theo kiểu `if (isEnglish)` như các thẻ Home đang có (D4).
- `app/src/main/java/com/example/data/media/AvatarSizing.kt`: đổi `private` thành `internal` cho `exifOrientation` và `orient`. Không đổi hành vi.
- `app/src/main/java/com/example/ui/screens/LoveHomeScreen.kt`: thêm đúng một dòng `com.example.ui.screens.home.HomeReleaseCards(isEnglish = isEnglish)` sau khối thẻ sẵn sàng (`:331–339`). Viết đủ tên gói, không thêm import. File đang có 409 dòng, thêm một dòng thành 410, dưới trần 550 của ARCH-02 (ratchet tăng đúng +1, như plan T8).
- Không sửa `MainActivity.kt` (ratchet 665) và `InLoveViewModel.kt` (ratchet 1550).

### 8.3 iOS: file mới

- `iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Party/PhotoPartyGeometry.swift`
- `iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Party/PhotoPartyFlow.swift`
- `iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Party/PhotoPartyCompose.swift` (CoreGraphics và ImageIO, có `PartyGeneration`, `composeParty` không thuộc MainActor, và `@MainActor PhotoPartyJob` sở hữu Task, cancel-and-join)
- `iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Update/UpdateNoticeRules.swift`
- `iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Update/VersionText.swift`
- `iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Update/UpdateNoticeService.swift` (file mới, đặt trong gói ngay từ đầu, không đặt trong `Services/` của app, để CI chạy test)
- `iosApp/Packages/InLoveIosCore/Tests/InLoveIosCoreTests/`: `PhotoPartyTests.swift`, `PhotoPartyComposeTests.swift`, `UpdateNoticeTests.swift`, `UpdateNoticeServiceTests.swift`
- `iosApp/InLoveIos/Views/PhotoPartyView.swift`, `PhotoPartyCameraPicker.swift`, `UpdateNoticeCard.swift`
- Không có file mới trong `iosApp/InLoveIos/Services/`: bộ ghép và service nằm trong gói (D8).
- [U] Thành viên target Xcode của các file mới (`project.pbxproj` hoặc folder reference).

### 8.4 iOS: file sửa

- `iosApp/Config/Base.xcconfig`: dòng 4–5 (version). Không sao chép dòng 2 (bundle id).
- `iosApp/InLoveIos/InLoveIosApp.swift`: không sửa. Thẻ cập nhật tự đọc `scenePhase` (D5, mục 5.4).
- `iosApp/InLoveIos/Views/LoveHomeView.swift`: thêm `UpdateNoticeCard()` sau khối thẻ sẵn sàng, và một `NavigationLink` tới `PhotoPartyView` ngay sau thẻ cập nhật.
- Không sửa `Info.plist` (không có key mới), không sửa `PrivacyInfo.xcprivacy` (chỉ rà lý do).

---

## 9. Kiểm chứng

### 9.1 Test trước (TDD cho logic, [WF] superpowers:test-driven-development)

- `PhotoPartyGeometry`: mọi vector ở mục 4.4, kèm trường hợp 1×1 band bị từ chối.
- `PhotoPartyFlow`: chuỗi thành công đầy đủ; hủy camera giữ `Waiting(k)`; file thiếu về `Waiting(k)` với `err.capture`; compose lỗi giữ tấm gốc và `Retry` quay lại `Composing`; "Chụp lại" tăng số lần thử và giữ file cũ đến khi file mới xong; "Bắt đầu" và "Làm tiệc mới" xóa thư mục; phục hồi không xóa thư mục; `Ready` thiếu `frame.jpg` về `Intro` (G2); mỗi lần vào màn đều chạy kiểm tra lại; kết quả của job ghép cũ (số thế hệ) bị bỏ, không ghi vào tiệc mới. Tích hợp `PhotoPartyJob` (iOS): ghi file có trễ, đóng rồi mở lại, Bắt đầu; hủy và chờ phải thật sự chạy, nên bỏ bước hủy hoặc bước chờ thì test phải đỏ.
- `shouldShowNotice`: installed bằng hoặc hơn `NOTICE_MIN` thì không hiện; store `null` thì không hiện; store nhỏ hơn `NOTICE_MIN` thì không hiện; `dismissed_for == NOTICE_MIN` thì không hiện; cả bốn điều kiện đúng thì hiện.
- `isDue`: `last` rỗng; đúng 24 giờ; ít hơn 24 giờ; `last > now`.
- `VersionText` (Swift): `1.1.0` > `1.0.1`; `1.1` = `1.1.0`; `1.1.0.0` hợp lệ; `1.a` và chuỗi rỗng là không biết; 5 đoạn là không biết. `UpdateNoticeServiceTests`: bảng hành vi (a)–(f) của T7 trong plan, chạy với `appStoreId` được tiêm (id thử), không chỉ nhánh nil. `PhotoPartyComposeTests`: ảnh bốn góc với điểm kiểm tra lệch tâm (25% và 75%), dung sai ±8, không so byte, biên tại 7/25 kích thước nguồn, tấm 3 200×300, bỏ cắt (kéo giãn) phải làm test đỏ; ảnh iOS thô 400×300 gắn orientation 6 phải thất bại nếu tắt `kCGImageSourceCreateThumbnailWithTransform`; chạy trên macOS hoặc CI.
- Android: `UpdateNoticeStore` (round trip SharedPreferences), `PhotoPartyFiles` (xóa thư mục), `PhotoPartyCompositor`: `decodeSampleSize` theo bảng vector ở mục 4.3; khung 1536×1536 ghép từ ảnh bốn góc, kiểm tra từng ô bằng pixel ±8 tại điểm lệch tâm (không so byte), biên tại 7/25 kích thước nguồn, bỏ cắt (kéo giãn) phải làm test đỏ; test EXIF orientation 6; lỗi đổi tên xóa `.tmp` và báo `err.compose`. `UpdateNoticeChecker` và `UpdateNoticeViewModel`: một lần kiểm tra tại một thời điểm; kết quả muộn không ghi đè; hủy thì không ghi gì. `PhotoPartyViewModel`: `onEnter()` chạy mỗi lần vào; test xóa `frame.jpg`, mở lại, mong đợi Intro và không xóa thư mục; `onEnter()` vào lại khi đang ghép chỉ gọi ghép đúng một lần. `PhotoPartyScreenTest` (Robolectric Compose) kiểm tra cùng tình huống qua hộp thoại.

### 9.2 Gate (AGENTS.md, theo thứ tự)

1. `node scripts/qa/run-all-gates.mjs`
2. `bash scripts/kmp/schema-check.sh` (phải không đổi baseline Room)
3. `bash scripts/kmp/check-ios-bridge.sh`
4. `./gradlew :shared:compileCommonMainKotlinMetadata :shared:testAndroidHostTest :app:testDebugUnitTest :app:lintDebug` (chạy tuần tự, trên Windows chạy qua Start-Process có chuyển hướng output, theo memory `gradle-powershell-launch-pipe-hang`)
5. iOS, chỉ trên macOS hoặc CI: `swift test --package-path iosApp/Packages/InLoveIosCore` và `./gradlew :shared:iosSimulatorArm64Test`

Lint: baseline cuối cùng được ghi là 131 cảnh báo, 0 lỗi, không còn chỗ trống. Phải đo lại trước khi bắt đầu. Không được thêm cảnh báo mới.

### 9.3 Kiểm tra trên thiết bị (cần owner đồng ý, Q9)

- Android (LDPlayer hoặc máy thật): chụp đủ 3 tấm bằng app máy ảnh, khung hiện đúng, màn chia sẻ mở, file chia sẻ có kích thước 1536×1536, thoát giữa chừng rồi mở lại không mất trạng thái. Tuân theo memory `ldplayer-testing`: không chạy `svc` hoặc bật tắt mạng, mọi lệnh adb có timeout.
- Thẻ thông báo với store thật chỉ kiểm được sau khi bản có tiệc lên store. Trước đó dùng fake trong test đơn vị.
- iPhone thật (owner): picker, khung, chia sẻ, và xem có tự lưu vào Thư viện không [U].

### 9.4 Tiêu chí chấp nhận

- AC1: manifest Android không có CAMERA. Không có quyền mới trên iOS. `grep` không thấy mã gọi Firestore, Functions hay mạng trong `party/` và `PhotoParty*`.
- AC2: mọi vector mục 4.4 và mọi test mục 9.1 đều xanh trên cả Kotlin và Swift.
- AC3: gate mục 9.2 (1–4) xanh trên Windows. Lint không tăng cảnh báo so với lần đo đầu.
- AC4: không đổi `scripts/kmp/schema-baseline.sha256`, không thêm API vào bridge.
- AC5: copy mục 7 đạt giới hạn ký tự (script mục 9.5).
- AC6: M1 và M2 có số phiên bản đúng mục 2.5 và mục 6.
- AC7: không commit, không push, không chạm sáu file bị loại trừ (mục 15.1).
- AC8: thử trên thiết bị (mục 9.3) có kết quả hoặc ghi rõ là chưa làm.

### 9.5 Đếm ký tự copy

- Script `count-spec-copy.ps1` trong scratchpad đọc các khối ```text của spec này. Dòng khớp `^([a-z0-9_.]+): (.*)$` được đếm theo ba cách: số code point, đơn vị UTF-16, và text element. Giới hạn áp dụng theo giá trị lớn nhất. Riêng `store.keywords.vi` đếm theo byte UTF-8.
- Kết quả ghi vào `copy-counts-spec.tsv` trong scratchpad.

---

## 10. Việc chỉ owner làm được

- Trả lời Q1 đến Q15 hoặc chấp nhận mặc định.
- Play Console: upload AAB, chọn staged rollout (Q7), rà Data safety [U] (dự kiến không đổi vì không thu thập dữ liệu mới).
- App Store Connect: upload build, rà App Privacy [U], bật phased release [U], cung cấp App Store numeric id (Q15).
- Ký phát hành và giữ keystore hoặc Play App Signing [U].
- Ảnh chụp màn tiệc cho store (store guide mục 7 và 8).
- Thiết bị iPhone thật để kiểm tra picker, khung, chia sẻ. Máy phát triển này chạy Windows, không chạy được Simulator iOS.
- Đồng ý dùng LDPlayer hoặc emulator (Q9). Emulator có thể đang dùng bởi phiên khác.

---

## 11. Tài liệu store cần đối chiếu (không sửa trong giai đoạn này)

File: `docs/release/STORE_LISTING_AND_MEDIA_GUIDE.md` (227 dòng, chỉ đọc).

| Dòng | Nội dung | Vấn đề | Đề xuất (owner quyết, Q10) |
|---|---|---|---|
| 15–16, 67, 119–126, 157, 168, 178–179, 193, 209 | "album đồng bộ đám mây", "ghép đôi thời gian thực" | Kỷ niệm là LOCAL_ONLY [R] `DataResidencyPolicy.kt:8`. Cần đối chiếu với đồng bộ hồ sơ và ghép đôi thực tế | Đổi cách diễn đạt cho đúng với hành vi hiện tại |
| 55 (EN), 107 (VI) | Nhắc "7 ngày" | `alerts()` nhắc 3 ngày trước lúc 09:00, 1 ngày trước lúc 09:00, và đúng ngày lúc 08:30 [R] `app/src/main/java/com/example/alarm/plan/LoveMilestoneRules.kt:71–98` | Đổi sang đúng `alerts()` (mặc định) |
| 197 | "Mục 3" | Không tồn tại | Sửa tham chiếu |
| 3–4, 50–51, 57, 63, 77–79, 82, 85, 134, 137, 183 | Chưa xác minh | Chưa đối chiếu với code | Đối chiếu trước khi đưa lên store |

---

## 12. Câu hỏi quyết định (Q1–Q15)

| # | Câu hỏi | Mặc định | Nếu khác |
|---|---|---|---|
| Q1 | Bản 1.0.0 đã public trên Play hoặc App Store chưa? | Có, làm M1 bridge | Bỏ M1, phát hành M2 với 1.0.1 (mục 6) |
| Q2 | Tên app trên store: A, B hoặc C (mục 7.4) | A, "InLove: Tiệc Ảnh Đôi" | Đổi tên trong store và copy |
| Q3 | Chu kỳ kiểm tra store | 24 giờ | Đổi hằng số `isDue` và test |
| Q4 | Bố cục khung: 2+1 hay ba dải | 2+1 | Đổi hình học và toàn bộ vector mục 4.4 |
| Q5 | "Đóng" có vĩnh viễn cho mục tiêu phiên bản | Có | Nếu không, thẻ hiện lại mỗi 24 giờ |
| Q6 | Tiệc ảnh đôi có miễn phí | Miễn phí | Cần thiết kế gate Pro (ProFeature) riêng |
| Q7 | Tỷ lệ staged rollout trên Play lúc đầu | 20%, chỉnh trong Console | Owner chỉnh |
| Q8 | Xóa tấm gốc sau khi ghép xong | Có | Nếu không, giữ tấm gốc đến khi bắt đầu tiệc mới |
| Q9 | Được phép chạy LDPlayer hoặc emulator và cài debug để test | Chỉ khi owner đồng ý trong phiên | Không test trên thiết bị, chỉ có test đơn vị |
| Q10 | Sửa tài liệu store (mục 11) | Đổi theo `alerts()`, sửa "Mục 3", đối chiếu cloud | Giữ nguyên |
| Q11 | Thêm thư viện Play In-App Updates (chỉ đọc) | Có | Không có cách đọc phiên bản trên Android, bỏ thẻ Android |
| Q12 | Gọi iTunes Lookup từ iOS | Có, chỉ gửi bundle id và mã vùng | Bỏ thẻ iOS |
| Q13 | Dùng lại chuỗi camera hiện có | Đã chốt trước đó | Không cần duyệt lại |
| Q14 | Bản tiếng Việt không dùng từ "store" | Có (dùng "cửa hàng ứng dụng") | Đổi copy mục 7 |
| Q15 | App Store numeric id | Owner cung cấp. Chưa có thì `productionAppStoreId = nil` và thẻ iOS tắt. Test tiêm id thử qua tham số `appStoreId`, nên không cần sửa mã sản xuất để kiểm thử | Có id thì đặt `productionAppStoreId` và bật lại thẻ iOS |

---

## 13. Rủi ro và danh sách [U]

**Rủi ro:**

- Thẻ thông báo trên iOS có thể hiện trước khi máy được tải bản mới (phased release).
- `frame.jpg` nằm trong cache đến khi bắt đầu tiệc mới hoặc khi hệ điều hành dọn cache.
- Lệch giữa hai bản Kotlin và Swift của hình học và trạng thái. Giảm bằng cùng bảng vector.
- Lint không có chỗ trống. Thư viện mới hoặc code mới có thể sinh cảnh báo.
- Thêm dòng vào `LoveHomeScreen.kt` và thẻ Home có thể làm `MainTabsScrollTest` lệch. File này đang có thay đổi chưa commit và nằm trong danh sách loại trừ. Nếu test bị ảnh hưởng thì dừng và hỏi owner.
- Không thể build iOS trên máy Windows này. Kiểm tra iOS là đọc code và chạy trên macOS hoặc CI. CI cần push, mà giai đoạn này không được push.

**[U] phải xác minh trước khi build hoặc phát hành:**

1. Thư viện `app-update` phiên bản nào, và hành vi `availableVersionCode()` với internal track và staged rollout.
2. `UIImagePickerController` có tự lưu ảnh vào Thư viện ảnh không.
3. Camera app của Android có tự lưu ảnh gốc vào thư viện không (phụ thuộc máy).
4. Máy không có app máy ảnh: `ActivityNotFoundException` có được bắt và hiện `err.camera` đúng không (kiểm tra trên thiết bị, mục 4.2).
5. Thư mục cache có bị đưa vào sao lưu không (quy tắc sao lưu hiện có).
6. Các file Swift mới có được đưa vào target Xcode không (`project.pbxproj`).
7. `PrivacyInfo` có lý do khai báo đúng cho khóa UserDefaults mới không.
8. `check-platform-config.mjs` có chạy trong CI không (có trong script và test, không thấy trong `.github`).
9. Trạng thái Play App Signing.
10. Đường gọi sacred zone trên Android cho `MEMORY_CAPTURE_FLOW` (hiện chưa có).
11. `lookup` có báo bản mới cho máy ngoài đợt phased release không.
12. `ShareLink` với file URL trên iPad.
13. EXIF không còn trong khung đã vẽ lại (kiểm tra trên thiết bị).
14. Cấu trúc resource `strings.xml` và `values-vi`.
15. Lý do khai báo UserDefaults trong `PrivacyInfo.xcprivacy:15`.

---

## 14. Thay đổi so với bản nháp trước

- Bỏ luồng cập nhật trong app. Chỉ thông báo, cập nhật qua store.
- Quy tắc thông báo đổi từ "mọi người có phiên bản cũ" sang bốn điều kiện mục 5.1. Trước đây quy tắc ngụ ý người đã ở bản mới cũng thấy thẻ, điều này sai.
- Copy thông báo nêu rõ tên tính năng ("tiệc ảnh đôi"), không chỉ nói "bản mới".
- Bỏ các câu hứa không kiểm chứng: "lưu ngay lập tức", "ảnh chỉ rời máy khi chia sẻ" (đã sửa thành "khung chỉ được chia sẻ khi bạn chọn"), "xóa sau 24 giờ".
- Nút "Để sau" đổi thành "Đóng" và vĩnh viễn cho mục tiêu phiên bản.
- Android dùng ViewModel, SavedStateHandle và StateFlow thay cho `rememberSaveable`, để khôi phục đường dẫn tấm chụp sau khi app bị đóng.
- Mã quốc gia: dùng mã vùng hai chữ của thiết bị, không dùng `countryCode` ba chữ của StoreKit.
- Play `availableVersionCode()` chỉ được tin khi `updateAvailability() == UPDATE_AVAILABLE`.
- Chia 3 dải 3:1 thành 2+1 (Q4).
- Bỏ bản nháp kiểu photobooth (mục 3.4).
- Số file loại trừ là sáu file, không phải năm (mục 15.1).
- Phiên bản `MemoriesGridScreen.kt` được tính là ở baseline 1551, không tăng.
- Vòng 1 của Codex (review plan): FAIL với 5 MAJOR, 3 MINOR và 3 bước thiếu. Đã chấp nhận cả 11 mục, log ở `docs/superpowers/reviews/2026-11-21-photo-party-store-release-log.md`.
- D1: không dùng `AvatarSizing.inSampleSize` để giải mã. Thêm `decodeSampleSize` riêng, có vector (mục 4.3).
- D2: không thêm `<queries>`; `AndroidManifest.xml` không đổi (mục 4.2, 8.2).
- D3, D4, D6: gộp file capture/share vào `PhotoPartyFiles.kt` và `PhotoPartyScreen.kt`; không sửa `strings.xml`; bản debug không gọi Play (`store = null`).
- D5: iOS đọc `scenePhase` trong thẻ cập nhật, không sửa `InLoveIosApp.swift` (mục 5.4, 8.4).
- D7: quy định render. Android `Paint(FILTER_BITMAP_FLAG)`, iOS `CGInterpolationQuality.medium` [U], dung sai ±8 (mục 4.3).
- D8: service cập nhật iOS và bộ ghép khung nằm trong gói `InLoveIosCore`, để CI chạy test. Hủy kiểm tra store thì không ghi gì (mục 4.8, 5.4).
- D9: vùng chạm tối thiểu, `MinTouchBox` trên Android và 48 pt trên iOS (mục 4.7).
- G1: nút thử lại dùng lại `party.next`. G2: `Ready` mà thiếu `frame.jpg` thì về `Intro`, kiểm tra lại mỗi lần vào màn (mục 4.1).
- Cổng G-PICK trước W5: chủ app kiểm tra `UIImagePickerController` có lưu vào Thư viện ảnh không (mục 4.2).
- Job ghép có số thế hệ và được hủy và chờ trước khi xóa thư mục (mục 4.5). Kiểm tra store không chạy chồng (mục 5.4).
- Vòng 2 của Codex: FAIL với 4 MAJOR, 2 MINOR và 2 bước thiếu; 3 mục close-out chưa đạt (T7 testability, T17/T19 compositor, D1 wording). Đã chấp nhận cả 6 mục và 2 bước; log ở `docs/superpowers/reviews/2026-11-21-photo-party-store-release-log.md`.
- T14/T18: restore và recheck không bao giờ phát `Compose`; ViewModel là nơi duy nhất khởi động ghép, một writer cho mỗi tiệc (`ensureComposeRunning()`, mục 4.1, 4.5).
- T7: `appStoreId` là tham số khởi tạo (mặc định `productionAppStoreId = nil`), để test chạy cả nhánh bật lại lẫn nhánh nil (mục 5.2, 9.1). Khóa `notice_last_check_ms` là Int64 trên iOS (mục 5.4).
- T17/T19: kiểm thử ghép dùng ảnh bốn góc và điểm lệch tâm, không dùng màu đặc; thêm fixture EXIF orientation 6 (mục 4.3, 9.1).
- T19/T21: `composeParty` không thuộc MainActor; `@MainActor PhotoPartyJob` sở hữu Task, không dùng `Task.detached` (mục 4.5, 4.8, 8.3).
- T20: thêm file test UI riêng `PhotoPartyScreenTest.kt` (mục 8.1, 9.1).
- Vòng 3 của Codex (vòng cuối): FAIL với 1 MAJOR, không có bước thiếu. Đã kiểm lại bằng tay và bằng tính toán: với biên 1/3 và 2/5, tấm 1 và 2 không có điểm nào phân biệt cắt với kéo giãn; tấm 3 200×100 là cả ảnh. Đã chấp nhận: biên 7/25, tấm 3 200×300, thêm vector 200×300 (mục 4.4), bước bỏ cắt phải làm test đỏ (mục 4.3, 9.1). Không chạy vòng Codex thứ tư vì đã đạt MAX_ROUNDS = 3; bản sửa này chưa được Codex xem lại.

---

## 15. Ràng buộc và ghi chú

### 15.1 Sáu file bị loại trừ hoàn toàn

- `AGENTS.md`
- `app/src/main/java/com/example/ui/screens/SettingsScreen.kt`
- `app/src/main/java/com/example/ui/screens/guide/InLoveUserGuideDialog.kt`
- `app/src/test/java/com/example/ui/screens/MainTabsScrollTest.kt`
- `iosApp/InLoveIos/Views/InLoveGuideSheet.swift`
- `iosApp/InLoveIos/Views/SettingsView.swift`

Không đọc để sửa, không đưa vào build này.

### 15.2 Cây làm việc đang có thay đổi chưa commit

`git status` cho thấy nhiều file đã sửa và file mới thuộc công việc khác (catalog, BYOK Gemini, gift). Trong đó có `InLoveViewModel.kt`, `AppServiceLocator.kt`, `AppEnvironment.swift`. Quy tắc:

- Không revert, không stash, không checkout các thay đổi này.
- Trước khi sửa file đang có thay đổi, xem `git diff` của file đó và giữ nguyên phần không liên quan.
- Ưu tiên không sửa các file đó. Thẻ và màn mới nằm ở file mới.

### 15.3 Cách làm

- Một gate duy nhất cho spec, plan và phương pháp (CLAUDE.md), không commit (theo chỉ dẫn người dùng).
- Codex chỉ đọc, không `--write`. Claude áp dụng mọi thay đổi.
- Trên Windows, Gradle chạy qua Start-Process với output chuyển hướng ra file, rồi WaitForExit.
- Không đọc toàn bộ `app/build.gradle.kts`. Không đọc hay in dòng 42.
- Không đưa tên owner, email, tên git, đường dẫn Windows, tên thư mục dự án vào yêu cầu gửi ra ngoài (Codex). Spec và plan chỉ dùng đường dẫn tương đối trong repo và các placeholder `<bundle-id>`, `<applicationId>`, `<app-id>`. Namespace `com.example` được phép.
- Không assert bất kỳ quy định nào của Apple hay Google về thông báo cập nhật trong tài liệu này.
