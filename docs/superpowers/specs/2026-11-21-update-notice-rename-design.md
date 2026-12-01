# Thông báo bản mới và đổi tên "InLove: Kỷ Niệm Đôi": spec thiết kế

- Ngày: 2026-11-21
- Trạng thái: **v2, đổi phạm vi 2026-11-21** (owner thêm 5 việc, mục 1.1). Chờ review Codex, rồi owner duyệt (gate). Chưa có code sản phẩm.
- Thay thế: `docs/superpowers/specs/2026-11-21-photo-party-store-release-design.md` (owner chọn phương án A ngày 2026-11-21: bỏ hẳn tiệc ảnh đôi). Bản cũ giữ để tham khảo, không dùng lại copy hay ý tưởng của tiệc ảnh.
- Mốc code: `main` @ `adedd84`. Cây làm việc đang có thay đổi chưa commit của công việc khác (mục 14.2).
- Nhãn: **[R]** đã đọc trong repo, kèm đường dẫn:dòng. **[WF]** lấy từ CLAUDE.md, AGENTS.md hoặc skill. **[U]** chưa xác minh, phải kiểm tra trước khi build hoặc phát hành. **[Q]** câu hỏi cho owner (mục 12).

---

## 1. Tóm tắt và phạm vi

Ba việc, theo quyết định của owner:

1. **Bỏ tiệc ảnh đôi.** Không có code, test, copy hay tài liệu nào của tiệc trong thiết kế này.
2. **Thông báo bản mới.** Khi store đã có bản mới (M2), app hiện một thẻ ở màn Home. Nút "Cập nhật" chỉ mở trang app trong store. App không tải, không cài, không đổi bản.
3. **Đổi tên hiển thị** thành **"InLove: Kỷ Niệm Đôi"** và viết lại phần store giúp thu hút người dùng (tên, mô tả, từ khóa). Mọi câu trong store phải đúng với code.

Nguyên tắc: **cập nhật chỉ qua store**. App chỉ thông báo. Không luồng cập nhật trong app, không buộc cập nhật, không backend mới, không Firestore hay R2, không đổi schema Room, không đổi `shared/src/iosMain`. **Quyền mới (sửa ở v2):** chỉ những quyền mà mục 1.1 cần và owner duyệt: Android `USE_BIOMETRIC` / `USE_FINGERPRINT` (quyền thường, do `androidx.biometric` gộp vào manifest), iOS `NSFaceIDUsageDescription`. Không quyền nào khác.

### 1.1 Phạm vi thêm ở v2 (yêu cầu owner 2026-11-21)

Lời owner: "Đổi chữ trong app thu hút người dùng văn phong tự nhiên và có làm widget cho iphone và android, cột mốc thì có mỗi năm nữa cho tôi và có nhắc in và play hỗ trợ mở khoá app bằng faceid và theo bảo mật của thiết thị".

Mỗi ý dưới đây là **cách hiểu của planner**, ghi thành quyết định để owner sửa nếu sai. Tất cả ra trong **M2 = 1.1.0**. M1 (1.0.1) không đổi.

| # | Ý của owner | Quyết định (D-V2-x) |
|---|---|---|
| 1 | Đổi chữ trong app, văn phong tự nhiên | **D-V2-1.** Chỉ sửa: chữ chào mừng / onboarding Android (11 khóa trong 2 `strings.xml` + bản cứng trong `Localization.kt`), dòng phụ nhắc kỷ niệm ở Cài đặt (`settings_notif_anniversary_sub`, chỉ đổi giá trị chuỗi), 2 câu ở hero Home iOS (`LoveHomeView.swift:171`, `:174`), và chữ của tính năng mới (widget, khóa máy). Tối đa 5 file. Câu sai sự thật phải sửa: onboarding đang hứa nhắc "7 ngày" và "đồng bộ đám mây", trong khi code nhắc 3 ngày / 1 ngày / đúng ngày và kỷ niệm chỉ lưu trên máy. iOS không có onboarding. Màn khác: **bỏ qua, thêm khi owner liệt kê màn**. Chữ trong Hướng dẫn: **bỏ qua, owner quyết** (file bị loại trừ, mục 14.1). |
| 2 | Widget iPhone và Android | **D-V2-2.** iOS đã có widget: chỉ đổi tên và mô tả widget sang 2 thứ tiếng (`InLoveWidget.swift:214–215`, hiện chỉ có tiếng Việt). Android: widget mới tối giản, `AppWidgetProvider` + `RemoteViews` + `res/xml/couple_widget_info.xml`, không Glance, không thư viện mới. Chỉ hiện số ngày yêu + nhãn "ngày bên nhau", **không hiện tên**, nên không cần chọn ẩn tên. Số ngày tính lúc vẽ từ ngày bắt đầu (Day 1 = ngày bắt đầu). Làm mới: khi app đồng bộ quan hệ và một alarm không chính xác lúc nửa đêm; nhãn dùng `@string` nên tự theo ngôn ngữ; đổi giờ / múi giờ tay thì số ngày đúng lại ở lần làm mới kế tiếp (không thêm broadcast, mục 8.1). `updatePeriodMillis="0"`. |
| 3 | Cột mốc mỗi năm | **D-V2-3.** Android đã có kỷ niệm tròn năm. iOS thêm vòng lặp năm vào `LoveDaysCalculator.upcomingMilestones` (5 năm tới, 29/2 lùi về 28/2 như mốc tháng). Danh sách mốc ngày trong store giữ phần giao hai nền tảng (30, 50, 100, 200, 300, 365, 500, 730, 1000, 2000) và thêm một câu "mỗi năm có ngày kỷ niệm tròn năm". |
| 4 | Nhắc trên iOS (và Play) | **D-V2-4.** Android đã nhắc: không đổi logic. iOS: bộ lập lịch thuần trong `InLoveIosCore` (protocol + fake bọc `UNUserNotificationCenter`), cùng giờ với Android: trước 3 ngày lúc 9:00, trước 1 ngày lúc 9:00, đúng ngày lúc 8:30; chỉ mốc ngày + tròn năm; tối đa 60 lịch chờ (giới hạn iOS là 64). Xin quyền **không** nằm trong lập lịch thường xuyên: chỉ xin (một lần) khi người dùng bật công tắc "Thông báo" sẵn có từ tắt sang bật, hoặc lần đầu mở tab Cài đặt khi trạng thái chưa quyết định (câu hỏi 7); lập lịch thường xuyên chỉ chạy khi đã được cấp quyền. Một bộ điều phối (`ReminderSyncCoordinator`) với bộ đếm `generation` chặn các lần đồng bộ cũ ghi đè lần mới, và hàng đợi nối tiếp `tail` (mỗi lần đồng bộ chụp `previous` TRƯỚC khi gán `tail` mới, chờ `previous` xong rồi mới kiểm `generation` đã chụp và ghi; không bao giờ đọc lại `self.tail` trong closure; hộp xin quyền chạy trong hàng đợi nên yêu cầu sau chờ nó xong) để một lệnh `add` đã phát đi không thể hoàn tất sau lần dọn của một lần đồng bộ "tắt" mới hơn; `InLoveLifecycleHooks` giữ đúng MỘT bộ điều phối, ngoài nhánh điều kiện của màn khóa, và mọi lần đồng bộ đều đi qua nó. Lập lại lịch khi đổi cài đặt / ngày bắt đầu / ngôn ngữ và khi app trở lại `.active`. Công tắc Pro iOS (`early14d30dEnabled`, `monthiversaryEnabled`) **ngoài phạm vi**, để 1.2.0; trong 1.1.0 chúng không có tác dụng nhắc. |
| 5 | Mở khóa bằng Face ID / bảo mật của máy | **D-V2-5.** Android: thêm `androidx.biometric` 1.1.0; `MainActivity` đổi lớp cha sang `FragmentActivity` (bắt buộc cho `BiometricPrompt`); kiểu xác thực `BIOMETRIC_WEAK or DEVICE_CREDENTIAL` (chạy từ API 24, có vân tay, khuôn mặt, mã máy). Là tùy chọn **thêm** trên màn khóa PIN; PIN luôn dùng được. Cờ bật/tắt lưu trong SharedPreferences, không Room. iOS: `LAContext` với `.deviceOwnerAuthentication` (Face ID / Touch ID, rơi về mật mã máy) sau một protocol có fake; không làm PIN trong app; khóa khi app vào `.background` (không khóa ở `.inactive`, vì chính hộp Face ID làm cảnh thành `.inactive`); khi khóa, màn khóa **thay** nội dung được bảo vệ (không phủ lớp lên trên, vì lớp phủ không che được sheet đang mở); trạng thái khóa khởi tạo là `enabled` ngay từ lúc khởi động nguội; protocol trả `DeviceAuthAvailability` (`available` / `passcodeNotSet` / `unavailable`): chỉ khi xác nhận `passcodeNotSet` mới tự tắt cờ và mở khóa, các lỗi khác (`unavailable`) giữ cờ và giữ khóa, cho thử lại, và chỉ bật được khi `available`; một `AppLockState` duy nhất do `InLoveLifecycleHooks` sở hữu, đưa xuống qua `environmentObject`; công tắc trong Cài đặt; thêm `NSFaceIDUsageDescription`. |

Chữ trong store (mục 7) chỉ nói về những tính năng trên **sau khi code có thật** (bằng chứng mục 7.3). Nếu tính năng trễ: xem lựa chọn 1.2.0 ở câu hỏi 6, mục 12.

Hai bản phát hành:

- **M1**, bản 1.0.1: chỉ có mã thông báo (bản "bridge"), để người đang dùng 1.0.0 có mã thông báo. Phụ thuộc Q1 (mặc định: có, mục 5.2).
- **M2**, bản 1.1.0: đổi tên hiển thị, kèm mã thông báo, và 5 việc ở mục 1.1 (v2). Đây là bản mà thẻ thông báo trỏ tới. `NOTICE_MIN` vẫn là 3 / "1.1.0".

**Bỏ qua (skipped), thêm khi có yêu cầu cụ thể:**

- Luồng cập nhật trong app của Play (flexible hoặc immediate): loại, owner đã chốt "cập nhật qua store thôi".
- Buộc cập nhật (Remote Config): chặn người dùng, trái "chỉ thông báo".
- Thông báo ngoài app (email, push, Zalo): cần consent và dịch vụ mới.
- Đổi `applicationId`, package, bundle id, cấu hình Firebase, danh tính store: không đổi (D-A).
- Đổi copy trong app ngoài phạm vi D-V2-1 (Home hero Android, các màn khác, Hướng dẫn): thêm khi owner liệt kê màn.
- iOS: PIN trong app, công tắc Pro nhắc sớm 14/30 ngày và nhắc tròn tháng, che ảnh chụp màn hình trong bộ chuyển app: để 1.2.0.
- Widget Android: tên hai bạn, dịp sắp tới, màn cấu hình widget: thêm khi owner cần (cần ảnh chụp dữ liệu KMP).
- Sửa `docs/release/STORE_LISTING_AND_MEDIA_GUIDE.md`: không sửa, chỉ ghi là đã có bản thay thế (mục 11).

---

## 2. Hiện trạng

### 2.1 Cơ chế cập nhật

- Chưa có mã kiểm tra phiên bản hay cập nhật trong app trên cả hai nền tảng. Không có thư viện App Update [R] `gradle/libs.versions.toml`.
- Android: `versionCode = 1`, `versionName = "1.0.0"` [R] `app/build.gradle.kts:37–38` (chỉ grep). `buildConfig = true` [R] `app/build.gradle.kts:110`.
- iOS: `MARKETING_VERSION = 1.0.0`, `CURRENT_PROJECT_VERSION = 1` [R] `iosApp/Config/Base.xcconfig:4–5`.
- Tự động cập nhật do người dùng bật trong store; app không điều khiển được [U]. Thẻ trong app là cách duy nhất để báo có bản mới.

### 2.2 Tên hiển thị hiện tại

| Nơi | Giá trị | Nguồn |
|---|---|---|
| Android, tiếng Anh | `<string name="app_name">InLove</string>` | [R] `app/src/main/res/values/strings.xml:3` |
| Android, tiếng Việt | như trên | [R] `app/src/main/res/values-vi/strings.xml:3` |
| Android, nơi dùng | `android:label="@string/app_name"` (không sửa) | [R] `app/src/main/AndroidManifest.xml:24, 43` |
| iOS app | `CFBundleDisplayName` = `InLove` | [R] `iosApp/InLoveIos/Info.plist:7–8` |
| iOS app, bản dịch | `"CFBundleDisplayName" = "InLove";` | [R] `iosApp/InLoveIos/en.lproj/InfoPlist.strings:1`, `iosApp/InLoveIos/vi.lproj/InfoPlist.strings:1` |
| iOS widget | `CFBundleDisplayName` = `InLove` | [R] `iosApp/InLoveWidget/Info.plist:5–6` |
| Test Android | `assertEquals("InLove", appName)` | [R] `app/src/test/java/com/example/ExampleRobolectricTest.kt:57–58` |

- `CFBundleName` là `$(PRODUCT_NAME)` [R] `iosApp/InLoveIos/Info.plist:20–21`: không đổi.
- `InfoPlist.strings` dòng 2–3 là chuỗi xin quyền camera và thư viện ảnh: không đổi.
- `scripts/ios/check-platform-config.mjs:205–216` đòi khóa `CFBundleDisplayName` có trong cả hai `InfoPlist.strings`, nhưng hằng `APP` ở `:23` trỏ tới `iosApp/iosApp`, không khớp thư mục thật `iosApp/InLoveIos` [R]. Chỉ báo cáo, không sửa.
- Không có file nào trong danh sách trên đang có thay đổi chưa commit [R] `git status --porcelain`, 2026-11-21.

---

## 3. Đổi tên (D-A, D-B)

- Tên mới: **`InLove: Kỷ Niệm Đôi`** (19 ký tự, 25 byte UTF-8), giống nhau ở cả tiếng Việt và tiếng Anh.
- Sửa đúng 7 dòng, trong một task:
  1. `app/src/main/res/values/strings.xml:3`
  2. `app/src/main/res/values-vi/strings.xml:3`
  3. `iosApp/InLoveIos/Info.plist:8` (giá trị của `CFBundleDisplayName`)
  4. `iosApp/InLoveIos/en.lproj/InfoPlist.strings:1`
  5. `iosApp/InLoveIos/vi.lproj/InfoPlist.strings:1`
  6. `iosApp/InLoveWidget/Info.plist:6` (câu hỏi 2, mặc định: có)
  7. `app/src/test/java/com/example/ExampleRobolectricTest.kt:58` (giá trị mong đợi)
- Vì sao có dòng 4 và 5: trên iOS, `InfoPlist.strings` của ngôn ngữ đang dùng ghi đè `CFBundleDisplayName` trong `Info.plist` [U, kiến thức nền tảng; kiểm trên macOS hoặc iPhone]. Chỉ sửa `Info.plist` thì tên dưới icon iOS không đổi.
- Vì sao có dòng 7: test đang khẳng định tên cũ. Không sửa thì test đỏ.
- Không đổi: `applicationId`, namespace, package, bundle id, cấu hình Firebase (`google-services.json`, `GoogleService-Info.plist`), id sản phẩm trên store, SKU, icon.
- Đổi tên ra mắt ở **M2 (1.1.0)** (D-B). M1 giữ tên "InLove".
- Dấu `:` hợp lệ trong `strings.xml` và plist. Không có dấu nháy, không cần escape.
- Tên dài 19 ký tự có thể bị cắt dưới icon trên launcher Android và màn Home iOS [U]. Cách hiển thị do hệ điều hành quyết định. Kiểm tra bằng mắt ở T13 nếu có thiết bị; nếu không thì ghi là chưa kiểm.

---

## 4. Thông báo bản mới (giữ thiết kế mục 5 của spec cũ)

### 4.1 Quy tắc hiển thị

Thẻ hiện khi **cả bốn** điều kiện đúng:

1. `installed < NOTICE_MIN`
2. `store` không rỗng (đã biết phiên bản trên store)
3. `store ≥ NOTICE_MIN`
4. `dismissed_for ≠ NOTICE_MIN`

`NOTICE_MIN` là bản M2: Android `3`, iOS `"1.1.0"`. Người đang ở M2 trở lên không thấy gì. M1 chỉ hiện thẻ khi store đã có M2.

Hàm thuần `shouldShowNotice(installed, store, minVersion, dismissedFor)`:
- Kotlin: generic trên `Comparable<T>`, ở `commonMain`, `Int` cho Android.
- Swift: cùng quy tắc trên chuỗi phiên bản đã đọc (mục 4.3), trong `InLoveIosCore`.

### 4.2 Nguồn phiên bản trên store

**Android.** Play In-App Updates, chỉ đọc:
- `AppUpdateManager.appUpdateInfo`, rồi kiểm tra `updateAvailability() == UPDATE_AVAILABLE`.
- Đúng thì `store = availableVersionCode()`, không thì `store = null`.
- Không bao giờ gọi `startUpdateFlow`.
- Thư viện `com.google.android.play:app-update:2.1.0` (plan A3).
- Bản debug không gọi Play, `store = null` (plan D6).
- Bản sideload hoặc máy không có Play: không có thông tin, không hiện thẻ.

**iOS.** iTunes Lookup:
- `GET https://itunes.apple.com/lookup?bundleId=<bundle-id>&country=<alpha-2>`, thời gian chờ 10 giây.
- `results[0].version` là `store`. `resultCount = 0` thì `store = null`.
- `country` là mã vùng hai chữ của thiết bị (`Locale.current.region`). Không có mã vùng thì bỏ qua.
- Chưa có App Store numeric id (câu hỏi 3) thì không gọi lookup và không hiện thẻ. Id là tham số khởi tạo `appStoreId`, mặc định `productionAppStoreId = nil`. Test tiêm id thử để chạy đủ các nhánh.

### 4.3 So sánh phiên bản

- Android: số nguyên. `installed = BuildConfig.VERSION_CODE`.
- iOS: chuỗi `a.b.c`, tối đa 4 đoạn số, đoạn thiếu tính là 0 (`1.1` = `1.1.0`). Có chữ, rỗng, hoặc hơn 4 đoạn là "không biết". `installed = CFBundleShortVersionString`.
- "Không biết" ở bất kỳ vế nào thì không hiện thẻ.

### 4.4 Chu kỳ kiểm tra và lưu trạng thái

- Kiểm tra khi app vào foreground. Android: `LifecycleResumeEffect` trong thẻ Home. iOS: thẻ tự đọc `scenePhase == .active`, không sửa `InLoveIosApp.swift`.
- Mỗi lần vào foreground: (1) đọc trạng thái đã lưu và tính quy tắc ngay, không cần mạng; (2) nếu `isDue` thì gọi store.
- `isDue(last, now)`: đúng nếu `last` rỗng, hoặc `now − last ≥ 24 giờ`, hoặc `last > now` (đồng hồ bị lùi).
- Chỉ một lần kiểm tra tại một thời điểm, có số thế hệ. Kết quả cũ đến muộn không ghi đè kết quả mới.
- Thành công: ghi `notice_store_version` (hoặc xóa nếu `store = null`), rồi ghi `notice_last_check_ms = now`.
- Lỗi (mạng, HTTP, hết giờ, dữ liệu sai): giữ `notice_store_version` cũ, ghi `notice_last_check_ms = now`.
- Bị hủy: không ghi gì.

| Khóa | Android (SharedPreferences, file `update_notice`, `apply()`) | iOS (UserDefaults) | Ý nghĩa |
|---|---|---|---|
| `notice_last_check_ms` | Long | Int64 (số, không phải chuỗi) | lần kiểm tra store gần nhất |
| `notice_store_version` | Int | String | phiên bản store đã biết; không có khóa là không biết |
| `notice_dismissed_for` | Int | String | đã bấm "Đóng" cho mục tiêu này |

- `PrivacyInfo.xcprivacy` đã khai báo UserDefaults [R] `iosApp/InLoveIos/PrivacyInfo.xcprivacy:15`. [U] lý do CA92.1 còn đúng cho khóa mới (owner kiểm trước khi upload iOS).

### 4.5 Nút và hành động

- Thẻ có nội dung `notice.body`, nút `notice.open` và nút `notice.close` (copy mục 6).
- **Cập nhật:** Android mở `market://details?id=<applicationId>`, không có app Play thì mở `https://play.google.com/store/apps/details?id=<applicationId>`. iOS mở `https://apps.apple.com/app/id<app-id>`. Không đổi trạng thái thẻ.
- **Đóng:** ghi `notice_dismissed_for = NOTICE_MIN`. Thẻ ẩn ngay và không hiện lại cho đến khi có `NOTICE_MIN` mới.
- Không có nút "Để sau".
- Vùng chạm tối thiểu 48 dp (Android, `MinTouchBox`) và 48 pt (iOS) [WF AGENTS.md, DESIGN.md].

### 4.6 Dữ liệu gửi đi

- Play In-App Updates: client Play trên máy tự xử lý. App không gửi thêm gì.
- iTunes Lookup: chỉ bundle id và mã vùng hai chữ trong URL. Không có id người dùng, không có dữ liệu kỷ niệm, không App Check.
- Không có analytics mới. Không log.
- Chỉ mở URL cố định, không mở URL lấy từ mạng.

### 4.7 Giới hạn

Bản 1.0.0 không có mã thông báo nên không bao giờ hiện thẻ. Vì vậy cần M1 trước, nếu 1.0.0 đã lên store (Q1).

---

## 5. Thứ tự phát hành và phiên bản

### 5.1 Các bước

| Bước | Nội dung | Android | iOS | Điều kiện |
|---|---|---|---|---|
| M1 | Chỉ mã thông báo, tên giữ "InLove" | versionCode 2, 1.0.1 | 1.0.1, build 2 | Q1 = có |
| M1 lên store | Play: staged rollout. App Store: phased release [U] | | | owner upload |
| (chờ) | Người dùng 1.0.0 chuyển sang 1.0.1 | | | owner quyết thời điểm |
| M2 | Đổi tên hiển thị, kèm mã thông báo | versionCode 3, 1.1.0 | 1.1.0, build 3 | M1 đã được build từ cây ở thời điểm đó |
| M2 lên store | Owner dán copy store mục 7 vào Play Console và App Store Connect cùng lúc. Thẻ bắt đầu hiện trên M1 | | | owner upload |

- `NOTICE_MIN`: Android `3`, iOS `"1.1.0"`. Đặt một lần, không đổi giữa M1 và M2.
- Không có điểm commit giữa M1 và M2 (không commit khi owner chưa yêu cầu). Sau M1, dừng cho đến khi owner đã build, ký và upload M1 (hoặc tự commit hoặc gắn tag). Không làm M2 trước đó, nếu không bản M1 sẽ chứa tên mới.

### 5.2 Mặc định đã chốt (không cần owner trả lời lại)

- Q1: 1.0.0 đã public, nên làm M1. Nếu không: bỏ M1, M2 ra với versionCode 2, 1.0.1, `NOTICE_MIN` = 2 và `"1.0.1"`.
- Chu kỳ kiểm tra 24 giờ. "Đóng" là vĩnh viễn cho mục tiêu phiên bản.
- Thêm `app-update` 2.1.0 (chỉ đọc). Gọi iTunes Lookup trên iOS.
- Bản tiếng Việt không dùng từ "store".

---

## 6. Copy thông báo trong app (D-F)

Copy viết trực tiếp theo kiểu `if (isEnglish)` như các thẻ Home hiện có, không sửa `strings.xml` cho thẻ [R] `ui/screens/home/NextOccasionReadinessCard.kt:61–66`. Không có từ lưu trữ hay cơ sở dữ liệu (ARCH-05). Không dùng lại copy của spec cũ.

```text
notice.body.vi: Đã có bản mới của InLove: Kỷ Niệm Đôi. Cập nhật để dùng bản mới nhất.
notice.body.en: A new version of InLove: Kỷ Niệm Đôi is out. Update to get the latest version.
notice.open.vi: Cập nhật
notice.open.en: Update
notice.close.vi: Đóng
notice.close.en: Close
```

Số ký tự: `notice.body.vi` 69, `notice.body.en` 78 (đo bằng script trong scratchpad, mục 9.3).

---

## 7. Copy store (D-C, bản nháp để owner duyệt)

Task T14 chép nguyên văn mục này vào **một file mới** `docs/release/STORE_LISTING_INLOVE_KY_NIEM_DOI.md`. Owner tự dán vào Play Console và App Store Connect. Giới hạn ký tự là giới hạn của từng ô trong console [U, owner xem lại khi dán].

### 7.1 Tên, mô tả ngắn, phụ đề, quảng bá, từ khóa

```text
store.title: InLove: Kỷ Niệm Đôi
play.short.vi: Đếm ngày yêu, nhắc trước mỗi cột mốc, gợi ý quà theo dịp cho hai bạn.
play.short.en: Count your days together, get milestone reminders and gift ideas for two.
appstore.subtitle.vi: Đếm ngày yêu, cột mốc
appstore.subtitle.en: Love day counter & milestones
appstore.promo.vi: Đếm ngày yêu từ ngày đầu tiên, theo dõi từng cột mốc, cùng gợi ý quà hợp dịp, hợp ngân sách.
appstore.promo.en: Count every day from your first, follow each milestone, plus gift ideas that fit the occasion and your budget.
appstore.keywords.vi: đếm ngày yêu,cặp đôi,quà tặng,hẹn hò,valentine,thất tịch,sinh nhật,love days
appstore.keywords.en: couple,love days,anniversary,day counter,gift ideas,valentine,dating
```

| Key | Giới hạn | Đo được |
|---|---|---|
| `store.title` | 30 ký tự | 19 |
| `play.short.vi` / `.en` | 80 ký tự | 69 / 73 |
| `appstore.subtitle.vi` / `.en` | 30 ký tự | 21 / 29 |
| `appstore.promo.vi` / `.en` | 170 ký tự | 93 / 110 |
| `appstore.keywords.vi` / `.en` | 100 byte UTF-8 | 97 / 68 |

v2 giữ nguyên các ô trên: "nhắc trước mỗi cột mốc" nay có bằng chứng cả hai nền tảng (mục 7.3). Không thêm "widget" vào từ khóa VI (97 + 7 byte vượt 100); muốn thêm thì owner đổi chỗ một từ, rồi đo lại bằng script (mục 9.3).

Từ khóa không lặp lại chữ trong tên app. Chữ "sinh nhật" chỉ là từ khóa tìm kiếm; app có ngày sinh nhật trong hồ sơ [U, kiểm trước khi dán: nếu app không nhắc sinh nhật thì bỏ từ này, còn 83 byte].

### 7.2 Mô tả đầy đủ trên Play (App Store dùng lại, trừ hai chỗ: bỏ dòng "Khóa app bằng mã PIN" / "Lock the app with a PIN", và thay dòng mở khóa bằng bản iOS ngay dưới khối)

```text
InLove: Kỷ Niệm Đôi giúp hai bạn đếm từng ngày bên nhau và không bỏ lỡ ngày quan trọng nào.

ĐẾM NGÀY YÊU
• Ngày bắt đầu yêu là ngày 1, app đếm từng ngày từ đó.
• Cột mốc 30, 50, 100, 200, 300, 365, 500, 730, 1000 và 2000 ngày.
• Mỗi năm có một ngày kỷ niệm tròn năm.

NHẮC TRƯỚC ĐỂ KỊP CHUẨN BỊ
• Nhắc trước 3 ngày và trước 1 ngày lúc 9:00, nhắc đúng ngày lúc 8:30.
• Bạn có thể tắt lời nhắc.

WIDGET
• Widget ngoài màn hình chính hiện số ngày yêu.

NGÀY LỄ CỦA HAI NGƯỜI
• Valentine 14/2, Valentine Trắng 14/3, 8/3, 20/10 và Thất Tịch 7/7 âm lịch.

GỢI Ý QUÀ
• Gợi ý quà theo dịp và theo ngân sách.
• Danh sách việc cần chuẩn bị và danh sách quà muốn tặng.
• Ghi chú về người ấy: ngôn ngữ yêu thương, màu và mùi hương yêu thích, món ăn yêu thích, dị ứng.

KẾT NỐI HAI NGƯỜI
• Ghép đôi bằng mã mời.

RIÊNG TƯ
• Khóa app bằng mã PIN.
• Mở khóa nhanh bằng vân tay, khuôn mặt hoặc khóa màn hình của máy.
• Kỷ niệm của hai bạn được lưu trên điện thoại.

KHÁC
• Tiếng Việt và tiếng Anh.
• Gói trả phí theo tháng, theo năm hoặc trọn đời. Khi dùng gói, app không hiện quảng cáo.
```

```text
InLove: Kỷ Niệm Đôi helps the two of you count every day together and never miss a day that matters.

COUNT YOUR DAYS
• The day you started is day 1, and the app counts every day from there.
• Milestones at 30, 50, 100, 200, 300, 365, 500, 730, 1000 and 2000 days.
• An anniversary to celebrate every year.

REMINDERS IN TIME TO PREPARE
• Reminders 3 days and 1 day before at 9:00, and on the day at 8:30.
• You can turn reminders off.

WIDGET
• A home screen widget shows your day count.

OCCASIONS FOR TWO
• Valentine's Day (Feb 14), White Day (Mar 14), Women's Day (Mar 8), Vietnamese Women's Day (Oct 20) and Qixi, the 7th day of the 7th lunar month.

GIFT IDEAS
• Gift ideas that fit the occasion and your budget.
• A prep checklist and a wishlist of gifts to give.
• Notes about your partner: love languages, favourite colours and scents, favourite foods, allergies.

CONNECT AS A COUPLE
• Pair up with an invite code.

PRIVATE
• Lock the app with a PIN.
• Unlock quickly with your fingerprint, face or screen lock.
• Your memories are kept on your phone.

ALSO
• Vietnamese and English.
• Monthly, yearly or lifetime plans. With a plan, the app shows no ads.
```

Dòng mở khóa cho App Store (thay dòng mở khóa của Play; dòng PIN bỏ):

```text
appstore.unlock.vi: • Mở khóa bằng Face ID, Touch ID hoặc mật mã của iPhone.
appstore.unlock.en: • Unlock with Face ID, Touch ID or your iPhone passcode.
```

Độ dài v2 (đo lại bằng script trong scratchpad, NFC, xuống dòng tính 1 ký tự, mục 9.3): Play bản Việt 1 072, bản Anh 1 165; App Store bản Việt 1 037, bản Anh 1 134. Giới hạn của cả hai store là 4 000. Từ khóa VI vẫn 97 byte.

### 7.3 Bằng chứng cho từng câu

| Câu trong store | Bằng chứng [R] |
|---|---|
| Ngày bắt đầu là ngày 1 | `app/src/main/java/com/example/alarm/plan/LoveMilestoneRules.kt:25–38`; AGENTS.md (`AnniversaryBehaviorEngine`, Day 1 = `startDate`) |
| Cột mốc 30, 50, 100, 200, 300, 365, 500, 730, 1000, 2000 ngày | `LoveDaysCalculator.swift:4–7`; `AnniversaryBehaviorEngine.kt:98–101`; `LoveMilestoneRules.kt:25–38`. Giao của ba nguồn; 150 và 1500 chỉ có ở Android nên bỏ |
| Mỗi năm có ngày kỷ niệm tròn năm | Android `LoveMilestoneRules.kt:57–63`; KMP `AnniversaryBehaviorEngine.kt:285–287`; iOS **sau T17**: vòng năm trong `iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Services/LoveDaysCalculator.swift` + test `LoveDaysAndOccasionTests.swift` |
| Nhắc trước 3 ngày, 1 ngày lúc 9:00, đúng ngày lúc 8:30 | Android `LoveMilestoneRules.kt:70–98`; iOS **sau T18**: `InLoveIosCore/Reminders/ReminderPlanner.swift` + `ReminderPlannerTests.swift`, gọi từ `iosApp/InLoveIos/InLoveLifecycleHooks.swift` (T21) |
| Có thể tắt lời nhắc | Android `LoveMilestoneRules.kt:43` (`anniversaryNotificationsEnabled`); iOS công tắc `notificationsEnabled` [R] `AppEnvironment.swift:61`, `SettingsView.swift:222`; tắt thì T21 xóa hết lịch `inlove.rem.*` (test T18) |
| Widget màn hình chính hiện số ngày yêu | Android **sau T26**: `app/src/main/java/com/example/widget/CoupleWidgetProvider.kt`, `res/xml/couple_widget_info.xml`, receiver trong `AndroidManifest.xml`, test `CoupleWidgetProviderTest`; iOS [R] `iosApp/InLoveWidget/InLoveWidget.swift:206–222` (đã có; owner smoke trên macOS trước khi dán) |
| Mở khóa bằng vân tay, khuôn mặt, khóa màn hình (Play) | **sau T24 + T25 + T28**: `MainActivity` là `FragmentActivity`, `ui/screens/lock/DeviceUnlockButton.kt` (`BIOMETRIC_WEAK or DEVICE_CREDENTIAL`), `AuthRepository.unlockWithDeviceAuth`, công tắc `DeviceUnlockSettingRow.kt` |
| Mở khóa bằng Face ID, Touch ID, mật mã (App Store) | **sau T19 + T20 + T21 + T22 + T28**: `InLoveIosCore/Lock/AppLock.swift` (`.deviceOwnerAuthentication`), `NSFaceIDUsageDescription` trong `Info.plist`, lớp khóa trong `InLoveLifecycleHooks.swift`, công tắc `AppLockSettingsSection.swift` |
| Valentine, Valentine Trắng, 8/3, 20/10, Thất Tịch | `shared/src/commonMain/kotlin/com/example/shared/calendar/OccasionProfilesCatalog.kt:41–45, 55, 69, 83–84, 139`; ngày âm lịch từ `LunarCalendar2025To2040` (dùng ở `AnniversaryReadinessController.kt:70`) |
| Gợi ý quà theo dịp và ngân sách | `shared/src/commonMain/kotlin/com/example/shared/ai/SmartRuleGiftAdvisor.kt:14, 62, 169–171` |
| Danh sách chuẩn bị và danh sách quà muốn tặng | `app/src/main/java/com/example/ui/screens/GiftScreen.kt:59, 70, 86, 108` |
| Ghi chú về người ấy | `app/src/main/java/com/example/ui/screens/gift/PartnerDossierSheet.kt:27, 31, 56–67` |
| Ghép đôi bằng mã mời | `ui/screens/PairingScreen.kt`, `ui/util/CoupleCodeShare.kt`, `VerifyInviteDialog.kt`, `Localization.kt:688` |
| Khóa bằng PIN | `app/src/main/java/com/example/ui/screens/AppPinLockScreen.kt` |
| Kỷ niệm lưu trên điện thoại | `app/src/main/java/com/example/domain/DataResidencyPolicy.kt:8` (`LOCAL_ONLY`) |
| Tiếng Việt và tiếng Anh | `app/src/main/res/values-vi/`, `isEnglish` trong UI |
| Gói tháng, năm, trọn đời | `shared/src/commonMain/kotlin/com/example/shared/monetization/MonetizationPolicy.kt:44–79` (SKU `vip_monthly`, `vip_yearly`, `vip_lifetime`) |
| Dùng gói thì không quảng cáo | `MonetizationPolicy.kt:237` (`AdPlacementPolicy.evaluate`, người dùng VIP) |

**Không được viết trong store:** album đồng bộ đám mây; ghép đôi thời gian thực; nhắc "7 ngày" hay nhắc sớm 14/30 ngày; nhắc tròn tháng trên iOS; gợi ý quà bằng AI và catalog (đang là thay đổi chưa commit của công việc khác); tên hai bạn hay dịp sắp tới trên widget Android (widget chỉ hiện số ngày); "Face ID" trong bản Play.

**Quy tắc v2 (thay quy tắc cũ "App Store không có nhắc / PIN"):** một câu chỉ được có trong store khi bảng trên trỏ tới code có thật **sau khi build xong**. Dòng có chữ "sau Tx": T14 kiểm file đó tồn tại và test của nó xanh trước khi chép; thiếu thì bỏ câu đó khỏi cả bản Việt và bản Anh của store tương ứng. Dòng PIN chỉ có ở Play (iOS không có PIN trong app). Nếu owner chọn lựa chọn 1.2.0 (câu hỏi 6, mục 12), T14 bỏ khỏi App Store dòng tròn năm và khối NHẮC; bỏ khỏi cả hai store khối WIDGET và dòng mở khóa (Play giữ dòng tròn năm và khối NHẮC vì Android đã có); rồi đo lại độ dài.

---

## 8. Thay đổi file

Quy tắc chung: trước khi sửa file nào, chạy `git diff --stat -- <file>`. Không revert phần không thuộc task.

### 8.1 Android

- Mới: `shared/src/commonMain/kotlin/com/example/shared/update/UpdateNoticeRules.kt` và test trong `shared/src/commonTest/.../update/`.
- Mới: `app/src/main/java/com/example/update/UpdateNoticeStore.kt`, `UpdateNoticeChecker.kt`, `UpdateNoticeViewModel.kt`, và test trong `app/src/test/java/com/example/update/`.
- Mới: `app/src/main/java/com/example/ui/screens/home/UpdateNoticeCard.kt`, `HomeReleaseCards.kt`.
- Sửa: `LoveHomeScreen.kt` thêm đúng một dòng `com.example.ui.screens.home.HomeReleaseCards(isEnglish = isEnglish)` sau khối thẻ sẵn sàng (sau `:339`, trước `Spacer` ở `:341`). Viết đủ tên gói, không thêm import. 409 thành 410 dòng (trần 550).
- Sửa: `gradle/libs.versions.toml` (thêm `app-update`), `app/build.gradle.kts` (một dòng dependency, và dòng `:37–38` ở M1 và M2). Không đọc toàn bộ file. Không đọc hay in dòng 42.
- Sửa (M2): `values/strings.xml:3`, `values-vi/strings.xml:3`, `ExampleRobolectricTest.kt:58`.
- **v2, sửa (M2):**
  - Copy (D-V2-1): 11 khóa `onboarding_*` + `settings_notif_anniversary_sub` + 2 khóa widget mới trong cả hai `strings.xml`; bản cứng trùng trong `Localization.kt` (VI `:361`, `:425–435`; EN `:573`, `:637–647`). `Localization.kt` 728 dòng (đo bằng `ReadAllLines`, khớp `check-architecture.mjs`), trần 728: số dòng không tăng, đổi chữ tại chỗ.
  - Widget (D-V2-2): mới `app/src/main/java/com/example/widget/CoupleWidgetProvider.kt`, `res/layout/widget_couple.xml`, `res/xml/couple_widget_info.xml`; `AndroidManifest.xml` thêm một `<receiver android:exported="false" android:label="@string/app_name">` chỉ với filter `APPWIDGET_UPDATE` + `<meta-data android.appwidget.provider>` (hệ thống gửi update theo component tường minh; nếu widget không nhận được trên máy thật thì đổi `exported="true"` và đo lại lint [U]). Không thêm filter `TIME_SET` / `TIMEZONE_CHANGED` / `LOCALE_CHANGED` / `DATE_CHANGED`: `DATE_CHANGED` khai trong manifest có thể không tới trên API 26+ [U], còn alarm nửa đêm (intent tường minh tới chính provider, `FLAG_IMMUTABLE`, `AlarmManager.set(RTC, …)` không chính xác, không cần quyền) đủ cho ngày đổi; nhãn "ngày bên nhau" đặt bằng `@string` trong layout nên launcher tự đổi theo ngôn ngữ; `alarm/LoveAnniversaryMilestoneScheduler.kt` thêm 2 dòng (lưu ngày bắt đầu sau `:206` bằng `saveFrom(context, millis, text)` nhận cả dạng số lẫn dạng chữ như hàm phân tích của scheduler, xóa sau `:300`; tắt nhắc không xóa widget). Widget có prefs riêng `couple_widget`, **không đọc** bản sao lúc khởi động `love_milestone_boot` (bản này bị xóa khi tắt nhắc [R] `AndroidReminderScheduler.kt:76, 85`).
  - Mở khóa (D-V2-5): `gradle/libs.versions.toml` + `app/build.gradle.kts` thêm `androidx.biometric` 1.1.0 (chỉ grep file gradle); `MainActivity.kt` đổi import `:5` thành `androidx.fragment.app.FragmentActivity` (thay tại chỗ) và `:81` `ComponentActivity()` thành `FragmentActivity()` (net 0 dòng, 640, trần 665); mới `ui/screens/lock/DeviceUnlockPrefs.kt`, `DeviceUnlockButton.kt`, `DeviceUnlockSettingRow.kt`; `AuthRepository.kt` thay dòng trống `:876` bằng một hàm một dòng `unlockWithDeviceAuth()` (net 0, ratchet 1171); `AppPinLockScreen.kt` thêm 1 dòng sau khối nút Facebook (`:337`); `SettingsScreen.kt` thêm 1 dòng (ngoại lệ mục 14.1).
- Không sửa: `InLoveViewModel.kt`, `AppServiceLocator.kt`. (v1 ghi thêm `MainActivity.kt`, `AndroidManifest.xml`: v2 sửa chúng như trên.)

### 8.2 iOS

- Mới trong gói: `iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Update/UpdateNoticeRules.swift`, `VersionText.swift`, `UpdateNoticeService.swift`; test `Tests/InLoveIosCoreTests/UpdateNoticeTests.swift`, `UpdateNoticeServiceTests.swift`. `Package.swift` không sửa (không liệt kê nguồn).
- Mới trong app: `iosApp/InLoveIos/Views/UpdateNoticeCard.swift`.
- Sửa: `LoveHomeView.swift` thêm `UpdateNoticeCard()` sau `nextOccasionReadinessCard` (`:39–41`).
- Sửa: `iosApp/Config/Base.xcconfig:4–5` (M1, M2). Không chép dòng 2 (bundle id) vào văn bản nào.
- Sửa (M2): `Info.plist:8`, `en.lproj/InfoPlist.strings:1`, `vi.lproj/InfoPlist.strings:1`, `InLoveWidget/Info.plist:6`.
- **v2, sửa (M2):**
  - Mốc năm (D-V2-3): `InLoveIosCore/Services/LoveDaysCalculator.swift` (vòng năm trong `upcomingMilestones`, `:79–130`, dùng lại `clampedMonthlyDate`), `Models/OccasionModels.swift` (`LoveMilestoneInfo.isAnnual: Bool = false`, `:185–208`). Không sửa bridge.
  - Nhắc (D-V2-4): mới `InLoveIosCore/Reminders/ReminderPlanner.swift` (planner thuần + protocol `LocalNotificationScheduling` + lớp bọc `UNUserNotificationCenter`).
  - Khóa (D-V2-5): mới `InLoveIosCore/Lock/AppLock.swift` (protocol `DeviceAuthenticating` + lớp bọc `LAContext` + `AppLockState`, cờ UserDefaults `app_lock_enabled`); `Info.plist` + hai `InfoPlist.strings` thêm `NSFaceIDUsageDescription`; `scripts/ios/check-platform-config.mjs:14` bỏ regex cấm khóa này + test.
  - Móc vòng đời: mới `iosApp/InLoveIos/InLoveLifecycleHooks.swift` (đồng bộ nhắc + lớp khóa); `InLoveIosApp.swift` thêm đúng 1 dòng `.modifier(InLoveLifecycleHooks())` giữa `MainTabRootView()` (`:11`) và `.environmentObject(env)` (`:12`).
  - Cài đặt: mới `iosApp/InLoveIos/Views/AppLockSettingsSection.swift`; `SettingsView.swift` thêm 1 dòng (ngoại lệ mục 14.1).
  - Copy: `LoveHomeView.swift:171`, `:174` (chỉ đổi chuỗi); `InLoveWidget/InLoveWidget.swift:214–215` (tên + mô tả widget hai thứ tiếng).
- Không sửa: `AppEnvironment.swift` (đang có thay đổi của công việc khác; mọi thứ cần đọc từ nó đi qua `@EnvironmentObject`), `PrivacyInfo.xcprivacy` (UserDefaults đã khai, owner rà [U]). (v1 ghi thêm `InLoveIosApp.swift`: v2 thêm 1 dòng như trên.)

### 8.3 Tài liệu

- Mới: `docs/release/STORE_LISTING_INLOVE_KY_NIEM_DOI.md` (mục 7).

---

## 9. Kiểm chứng

### 9.1 Test trước (TDD cho logic)

- `shouldShowNotice`: installed ≥ `NOTICE_MIN` thì không hiện; store `null` thì không; store < `NOTICE_MIN` thì không; `dismissed_for == NOTICE_MIN` thì không; đủ bốn điều kiện thì hiện.
- `isDue`: `last` rỗng; đúng 24 giờ; dưới 24 giờ; `last > now`.
- `VersionText`: `1.1.0` > `1.0.1`; `1.1` = `1.1.0`; `1.1.0.0` hợp lệ; `1.a` và `""` là không biết; 5 đoạn là không biết.
- Android: round trip `UpdateNoticeStore`; `UpdateNoticeChecker` với `FakeAppUpdateManager`; `UpdateNoticeViewModel`: một lần kiểm tra tại một thời điểm, kết quả muộn không ghi đè, lỗi giữ bản cũ, hủy không ghi gì, Đóng ẩn và lưu.
- iOS: `UpdateNoticeServiceTests` chạy bảng hành vi (a)–(f) của plan T7 với `appStoreId` tiêm vào.
- Đổi tên: sửa giá trị mong đợi trong `ExampleRobolectricTest` trước (đỏ vì còn "InLove"), rồi sửa `strings.xml` (xanh).
- **v2:**
  - Mốc năm iOS (T17): năm 1..5 khi chưa tới năm 1; ngày bắt đầu 29/2 cho mốc 28/2 năm thường; không trùng mốc tròn tháng `m % 12 == 0`; `isAnnual == true`; kết quả vẫn sắp theo ngày.
  - Nhắc iOS (T18): ba lời nhắc mỗi mốc ở 9:00 / 9:00 / 8:30; bỏ thời điểm đã qua; cắt còn 60 sớm nhất; id có tiền tố `inlove.rem.`; tắt thông báo thì xóa hết id `inlove.rem.*` và không xóa id khác; đổi ngày bắt đầu thì lập lại (fake `LocalNotificationScheduling` ghi lại lệnh).
  - Khóa iOS (T19): bật cờ thì `.background` → khóa; `.inactive` không khóa; xác thực thành công → mở; lỗi / hủy → vẫn khóa; tắt cờ → không bao giờ khóa; máy không có mật mã (`.passcodeNotSet`) → không cho bật (fake `DeviceAuthenticating` trả `DeviceAuthAvailability`); khởi động nguội với cờ bật → khóa ngay; cờ bật + `.passcodeNotSet` → tự tắt cờ và mở khóa; cờ bật + `.unavailable` → giữ khóa, thử lại được, không bao giờ tự tắt cờ.
  - Script cấu hình iOS (T20): `NSFaceIDUsageDescription` được chấp nhận; thiếu bản dịch trong một `InfoPlist.strings` thì lỗi.
  - Mở khóa Android (T25): hàm thuần `shouldOfferDeviceUnlock(enabled, canAuthenticate)` đủ 4 ô; round trip `DeviceUnlockPrefs` (`apply()`); `AuthRepository.unlockWithDeviceAuth()` ghi nhật ký `UNLOCK_DEVICE` và mở khóa, không có phiên thì `NoSession` (test cùng kiểu với test mở khóa Facebook sẵn có).
  - Widget Android (T26): Robolectric: chưa có ngày bắt đầu → chữ "Mở InLove để bắt đầu"; ngày bắt đầu hôm nay → 1; `save` rồi `clear` → về chữ chưa bắt đầu; alarm nửa đêm được đặt.
  - Copy (T27): `NoAiClaimStringsTest` và test onboarding sẵn có xanh; grep không còn "7 ngày", "7d", "đồng bộ đám mây", "synced across devices" trong 2 `strings.xml` và `Localization.kt`.

### 9.2 Gate (AGENTS.md, theo thứ tự)

1. `node scripts/qa/run-all-gates.mjs`
2. `bash scripts/kmp/schema-check.sh`
3. `bash scripts/kmp/check-ios-bridge.sh`
4. `./gradlew :shared:compileCommonMainKotlinMetadata :shared:testAndroidHostTest :app:testDebugUnitTest :app:lintDebug` (tuần tự; trên Windows dùng Start-Process có chuyển output ra file rồi WaitForExit)
5. Chỉ macOS hoặc CI: `swift test --package-path iosApp/Packages/InLoveIosCore` và `./gradlew :shared:iosSimulatorArm64Test`
6. v2: `node --test scripts/ios/check-platform-config.test.mjs` (script này không nằm trong `run-all-gates`)

Lint: lần ghi cuối là 131 cảnh báo, 0 lỗi, không còn chỗ trống. Đo lại trước task Android đầu tiên. Không được thêm cảnh báo. Đổi tên phải thêm 0 cảnh báo.

### 9.3 Đếm ký tự

Script PowerShell trong scratchpad đọc các dòng `key: giá trị` trong khối ```text, đếm code point, đơn vị UTF-16, text element và byte UTF-8. Giới hạn áp theo số lớn nhất; từ khóa App Store theo byte.

### 9.4 Tiêu chí chấp nhận

- AC1: quyền mới chỉ có `USE_BIOMETRIC` / `USE_FINGERPRINT` (gộp từ `androidx.biometric`) và `NSFaceIDUsageDescription`; không `<queries>`, không quyền thông báo mới trên Android, không gọi Firestore, Functions hay R2 trong mã mới. Kiểm bằng `git diff` manifest + manifest đã gộp của bản debug.
- AC9 (v2): mỗi ý của mục 1.1 có task đã xong và test xanh (Swift ghi "chờ macOS"), hoặc owner chọn lựa chọn 1.2.0 và copy store đã bỏ câu tương ứng.
- AC10 (v2): `SettingsScreen.kt` và `SettingsView.swift` mỗi file tăng đúng 1 dòng, không có dòng xóa nào, **đo so với bản chụp làm trước khi sửa** (`git diff --no-index --numstat <bản chụp> <file>` = `1 0`; hai file đã có thay đổi chưa commit của phiên khác nên `numstat` so với HEAD không dùng được), các thay đổi có sẵn còn nguyên; `AuthRepository.kt` 1171 dòng; `MainActivity.kt` 640 dòng; `LoveAnniversaryMilestoneScheduler.kt` tăng đúng 2 dòng; `AppPinLockScreen.kt` tăng đúng 1 dòng; `InLoveIosApp.swift` tăng đúng 1 dòng.
- AC2: mọi test mục 9.1 xanh (Kotlin trên Windows; Swift ghi "chờ macOS").
- AC3: gate 1–4 xanh trên Windows; lint không tăng so với lần đo đầu.
- AC4: không đổi `scripts/kmp/schema-baseline.sha256`, không đổi `shared/src/iosMain`.
- AC5: copy mục 6 và 7 trong giới hạn (mục 9.3); mọi câu store có dòng trong bảng 7.3.
- AC6: M1 và M2 có số phiên bản đúng mục 5.1; tên mới chỉ có ở M2.
- AC7: không commit, không push; bốn file loại trừ hoàn toàn không đổi; hai file Settings chỉ có đúng một dòng thêm (mục 14.1).
- AC8: `applicationId`, bundle id và cấu hình Firebase không đổi (`git diff` không có dòng nào của chúng).

---

## 10. Việc chỉ owner làm được

- Trả lời mục 12 hoặc chấp nhận mặc định.
- Build, ký, upload M1 rồi M2 (Play Console, App Store Connect). Staged rollout trên Play, phased release trên App Store [U].
- Ở M2: dán copy mục 7 vào cả hai console, đổi tên trên store cùng lúc với bản 1.1.0.
- Rà Data safety (Play) và App Privacy (App Store) cho v2: sinh trắc học xử lý trong hệ điều hành, app không nhận dữ liệu sinh trắc; widget và lời nhắc chạy trên máy. Dự kiến không khai thêm loại dữ liệu nào [U]. Rà lý do UserDefaults trong `PrivacyInfo.xcprivacy` [U].
- Cung cấp App Store numeric id (câu hỏi 3).
- Thêm `UpdateNoticeCard.swift`, `InLoveLifecycleHooks.swift`, `AppLockSettingsSection.swift` vào target app trong Xcode (repo chưa có project Xcode); file mới trong `InLoveIosCore` vào gói tự động.
- Xem tên dưới icon trên máy thật (Android và iPhone).
- **Smoke trên máy thật (v2)**, vì LDPlayer không có hộp sinh trắc thật và không thử được bộ chọn widget:
  - Android: bật "Mở khóa bằng khóa máy" ở Cài đặt, khóa app, mở bằng vân tay / khuôn mặt và bằng mã khóa màn hình; PIN vẫn dùng được; thêm widget ra màn hình chính, thấy số ngày, đổi ngày bắt đầu thì widget đổi, qua nửa đêm số tăng 1.
  - iPhone: bật khóa, đưa app ra nền, quay lại thấy Face ID rồi mật mã; hủy thì vẫn khóa; bật thông báo, cho quyền, thấy lời nhắc trong lịch (đặt ngày bắt đầu để mốc rơi vào ngày mai); widget có tên và mô tả đúng ngôn ngữ.

---

## 11. Tài liệu store cũ

`docs/release/STORE_LISTING_AND_MEDIA_GUIDE.md` (227 dòng) có câu sai so với code. Không sửa file này. File mới ở mục 7 thay thế phần nội dung store của nó.

| Dòng | Nội dung sai | Thực tế [R] |
|---|---|---|
| 15–17, 66–75, 118–127, 156–157, 192–193, 209 | album đồng bộ đám mây, ghép đôi thời gian thực | kỷ niệm `LOCAL_ONLY` (`DataResidencyPolicy.kt:8`); ghép đôi bằng mã mời |
| 55–56 (EN), 106–108 (VI) | nhắc "7 ngày" | nhắc 3 ngày, 1 ngày và đúng ngày (`LoveMilestoneRules.kt:70–98`) |
| 197 | tham chiếu "Section 3" | không tồn tại |
| tên cũ | "InLove - Love Day Counter", "InLove - Đếm Ngày Yêu" | tên mới mục 3 |

---

## 12. Câu hỏi cho owner

| # | Câu hỏi | Mặc định | Nếu khác |
|---|---|---|---|
| 1 | Đổi chữ trong app: phạm vi D-V2-1 (onboarding Android, dòng nhắc ở Cài đặt, 2 câu hero iOS, chữ tính năng mới) có đủ không? | Có, đúng phạm vi đó (owner đã yêu cầu 2026-11-21) | Owner liệt kê thêm màn; mỗi màn thêm là task riêng, kiểm ARCH-05 và lint |
| 2 | Widget iOS có đổi tên hiển thị thành tên mới không? Tên đầy đủ dưới icon có chấp nhận việc bị cắt không? | Có, dùng tên đầy đủ ở cả app và widget | Giữ "InLove" cho widget (bỏ dòng 6 ở mục 3), hoặc chọn tên ngắn dưới icon |
| 3 | App Store numeric id (Q15 cũ) | Chưa có: `productionAppStoreId = nil`, thẻ iOS tắt; test tiêm id thử | Có id thì đặt `productionAppStoreId`, thẻ iOS bật |
| 4 | Cách hiểu 5 ý ở mục 1.1 (D-V2-1..5) có đúng không? Đặc biệt: Android mở khóa bằng khóa máy là tùy chọn **thêm**, PIN vẫn là khóa chính; iOS chỉ có khóa máy, không PIN | Đúng như mục 1.1 | Owner sửa dòng nào thì planner sửa task đó |
| 5 | Cho phép các thay đổi nhạy cảm: (a) `MainActivity` đổi lớp cha sang `FragmentActivity`; (b) thư viện mới `androidx.biometric` 1.1.0 (kéo theo `androidx.fragment`) và quyền `USE_BIOMETRIC`; (c) `AuthRepository.kt` thêm một hàm viết trên một dòng dài để không vượt ratchet 1171; (d) mỗi file `SettingsScreen.kt` / `SettingsView.swift` thêm đúng 1 dòng ở wave cuối, **khi phiên khác không sửa hai file này**; (e) `InLoveIosApp.swift`, `AppPinLockScreen.kt`, scheduler Android thêm 1–2 dòng | Đồng ý cả năm | Từ chối (a) hoặc (b): bỏ mở khóa Android, store Play bỏ dòng mở khóa. Từ chối (d): công tắc nằm trong màn mới, owner tự nối vào Cài đặt sau |
| 6 | Nếu tính năng mới trễ, có tách ra không? | Không tách: cả 5 ý ra trong 1.1.0 | **Lựa chọn 1.2.0:** 1.1.0 chỉ có đổi tên + copy trong app (T27, T23) + thẻ thông báo; T17–T22, T24–T26, T28 dời sang 1.2.0; copy store bỏ các câu theo mục 7.3 (quy tắc v2) |

---

## 13. Rủi ro và [U]

**Rủi ro:**

- iOS phased release: lookup báo bản mới khi máy chưa được tải. Nút mở trang store, nơi store hiện đúng trạng thái.
- Android staged rollout, internal track, độ trễ lookup [U].
- Lint không còn chỗ trống. Thư viện mới hoặc code mới có thể thêm cảnh báo.
- `MainTabsScrollTest` render Home. Thẻ ẩn khi chưa biết phiên bản store và bản debug không gọi Play, nên Home không đổi. Nếu test đỏ: dừng và hỏi owner (file thuộc danh sách loại trừ).
- Không build iOS được trên Windows. Mọi việc iOS là đọc lại code, chạy trên macOS hoặc CI. CI cần push, giai đoạn này không push.
- Tên dài bị cắt dưới icon (câu hỏi 2).
- Bản M1 vô tình chứa tên mới nếu M2 bắt đầu trước khi M1 được build (mục 5.1).
- v2: lint 131 / 0 không còn chỗ: `androidx.biometric` gộp manifest, layout widget (cảnh báo hardcoded text, `ContentDescription`), cờ `PendingIntent`. Builder đo lint ngay sau T24 và T26; thêm cảnh báo là đỏ.
- v2: `MainActivity` đổi lớp cha và `AuthRepository` đang ở đúng ratchet: sai một dòng là gate kiến trúc đỏ; không có test nào khởi chạy `MainActivity`, nên chỉ compile + smoke bắt được lỗi.
- v2: iOS không build được ở đây. Bốn file Swift mới + 1 dòng `InLoveIosApp.swift` chỉ được đọc lại; `swift test` chỉ phủ `InLoveIosCore`; phần SwiftUI chờ owner smoke trên macOS. Các ca owner smoke thêm: mở sheet sửa hồ sơ → ra Home → quay lại → hủy xác thực (không thấy sheet hay nội dung); mở nguội khi khóa bật; bật khóa rồi ra Home ngay không khởi động lại; cài mới không có hộp xin quyền thông báo cho tới khi vào tab Cài đặt hoặc bật công tắc.
- v2: hai dòng chèn vào `SettingsScreen.kt` / `SettingsView.swift` có thể đụng phiên khác. Chỉ làm ở wave cuối, đọc lại file ngay trước khi sửa, neo Edit phải duy nhất.

**[U] cần xác minh:**

1. `availableVersionCode()` với internal track và staged rollout.
2. `InfoPlist.strings` ghi đè `CFBundleDisplayName` (kiểm trên iPhone hoặc Simulator).
3. Tên hiển thị dưới icon có bị cắt không.
4. Lý do UserDefaults trong `PrivacyInfo.xcprivacy`.
5. `check-platform-config.mjs` có chạy trong CI không, và đường dẫn `APP` sai ở `:23`.
6. Giới hạn ô trong console tại thời điểm dán.
7. App có ngày sinh nhật để giữ từ khóa "sinh nhật".
8. Widget Android `exported="false"` vẫn nhận `APPWIDGET_UPDATE` từ hệ thống (smoke máy thật).
9. iOS ảnh chụp trong bộ chuyển app có thể lộ nội dung khi đã bật khóa (che ảnh để 1.2.0).
10. `ACTION_DATE_CHANGED` khai trong manifest không tới trên API 26+ (lý do plan dùng alarm nửa đêm).

---

## 14. Ràng buộc

### 14.1 Sáu file bị loại trừ hoàn toàn

- `AGENTS.md`
- `app/src/main/java/com/example/ui/screens/SettingsScreen.kt`
- `app/src/main/java/com/example/ui/screens/guide/InLoveUserGuideDialog.kt`
- `app/src/test/java/com/example/ui/screens/MainTabsScrollTest.kt`
- `iosApp/InLoveIos/Views/InLoveGuideSheet.swift`
- `iosApp/InLoveIos/Views/SettingsView.swift`

**Ngoại lệ v2, chỉ cho `SettingsScreen.kt` và `SettingsView.swift` (owner quyết, câu hỏi 5d mục 12):** mỗi file thêm **tối đa một dòng**, là lời gọi vào file mới, và chỉ khi:

- ở wave tính năng **cuối cùng** (plan T28);
- đọc lại file ngay trước khi sửa, kiểm `git diff --stat` của file đó;
- neo Edit chính xác và duy nhất trong file (plan T28 ghi neo);
- phiên khác không sửa hai file này lúc đó (owner xác nhận);
- không viết lại, không định dạng lại, không xóa dòng nào;
- chụp bản sao file vào thư mục tạm TRƯỚC khi sửa; sau khi sửa, `git diff --no-index --numstat <bản chụp> <file>` phải ra `1 0` và `git diff --stat` cho thấy các thay đổi có sẵn của phiên khác còn nguyên (so HEAD không dùng được vì hai file đã có thay đổi chưa commit).

Neo dự kiến (đọc lại lúc build, dòng có thể lệch):

- `SettingsScreen.kt`: sau khối nút "Đổi PIN" (`:538–545`, kết thúc `onClick = { showSetPinDialog = true }` / `)` / `}`), trước `if (currentAccount != null) {` (`:547`), thêm `if (isPinActive) com.example.ui.screens.lock.DeviceUnlockSettingRow(isEnglish)`.
- `SettingsView.swift`: giữa `notificationsCard` (`:21`) và `ByokGeminiSettingsSection()` (`:22`), thêm `AppLockSettingsSection()`.

Bốn file còn lại (`AGENTS.md`, `InLoveUserGuideDialog.kt`, `MainTabsScrollTest.kt`, `InLoveGuideSheet.swift`) **không chạm**. Chữ trong Hướng dẫn: bỏ qua, owner quyết.

### 14.2 Cây làm việc chưa commit

Nhiều file đã sửa và file mới thuộc công việc khác (catalog, BYOK Gemini, gift). Không revert, stash, checkout hay reset. Ưu tiên đặt code mới ở file mới.

### 14.3 Cách làm

- Không commit, không push, không stage.
- Codex chỉ đọc. Claude áp dụng mọi thay đổi.
- Gradle trên Windows: Start-Process, output ra file, WaitForExit; không chạy hai lần Gradle song song.
- Không đưa tên owner, email, đường dẫn máy hay tên thư mục dự án vào yêu cầu gửi ra ngoài. Dùng placeholder `<bundle-id>`, `<applicationId>`, `<app-id>`.
- Folder Camera_Photo_Platform là sản phẩm khác. Không lấy ý tưởng từ đó.
