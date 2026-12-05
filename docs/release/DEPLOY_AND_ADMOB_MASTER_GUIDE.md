# InLove — Cẩm Nang Deploy, AdMob ID, Package Name, Kiểm Tra Sẵn Sàng & Hệ Sinh Thái Skills/Media

Tài liệu tổng hợp toàn bộ quy trình kiểm tra điều kiện phát hành (**Android Google Play** + **iOS App Store** + **Vercel/Supabase/Firebase**), cách đặt & đổi **Package Name / Bundle ID**, hướng dẫn lấy đầy đủ **ID Quảng cáo AdMob**, và bộ công cụ **GitHub Skills + `EditVideo`** để chụp ảnh & dựng video chuyển động giới thiệu app.

> [!IMPORTANT]
> Không bao giờ commit giá trị bí mật thật (keystore password, Ed25519 private key, service role key, license token, AdMob ID thật) vào Git. Xem chi tiết bảo mật tại [SECRETS_AND_CONFIG.md](file:///f:/Github_Project/DemNgayYeuAndroid/docs/release/SECRETS_AND_CONFIG.md).

---

## Phần 1 — Kiểm Tra Phần Mềm Đã Đủ Điều Kiện Deploy Chưa?

Chạy lệnh kiểm tra tự động bất cứ lúc nào:

```powershell
node scripts/release/check-deploy-readiness.mjs
# Kèm chạy toàn bộ 7 QA & Architecture gates:
node scripts/release/check-deploy-readiness.mjs --run-gates
```

Script audit tại [check-deploy-readiness.mjs](file:///f:/Github_Project/DemNgayYeuAndroid/scripts/release/check-deploy-readiness.mjs) kiểm tra 6 nhóm:

| Nhóm kiểm tra | Trạng thái kỹ thuật trong Code | Việc Owner cần hoàn tất trước khi bấm Submit |
|---|---|---|
| **1. QA & Architecture Gates** | `run-all-gates.mjs` đạt chuẩn (ARCH-01..05, Fakes, Server Isolation, Functions tests) | Chạy lại `node scripts/qa/run-all-gates.mjs` trước mỗi bản build |
| **2. Identity (Package / Bundle ID)** | Đã đồng bộ chuẩn SEO **`com.inlove.lovedays.couple`** giữa Android, `google-services.json`, iOS, Widget, App Group & Server | Tải lại `google-services.json` chính thức từ Firebase Console & tạo App ID mới trên Apple Developer cho `com.inlove.lovedays.couple` |
| **3. Android Signing & Build** | Release guard trong [app/build.gradle.kts](file:///f:/Github_Project/DemNgayYeuAndroid/app/build.gradle.kts#L297-L313) đã sẵn sàng; `minSdk=24`, `targetSdk=36` | Tạo `my-upload-key.jks`, đặt `STORE_PASSWORD` & `KEY_PASSWORD`, xin `APPPLUGIN_LICENSE` khớp chữ ký Play App Signing |
| **4. AdMob Release IDs** | Debug dùng test IDs; code đã bảo vệ `SacredZone`, VIP không quảng cáo, UMP consent (`AdsManagerImpl`) | Tạo App & 3 Ad Units trên AdMob Console, truyền qua `-PADMOB_*_RELEASE` khi `bundleRelease` |
| **5. Backend & Pháp lý (`/privacy`, `/terms`, `/delete-account`)** | Server code nằm ở `server/` & `firebase/functions/`; `.env` đọc `LEGAL_BASE_URL` | Deploy Vercel + Supabase + Firebase Blaze (`functions` + `firestore:rules` + App Check), trỏ `LEGAL_BASE_URL` tới domain live |
| **6. iOS App Store** | `InLoveIos`, `InLoveWidget`, `StoreKit/InLove.storekit`, `PrivacyInfo.xcprivacy` đã sẵn sàng | Cần **macOS + Xcode 16/26 + Apple Developer (99$/năm)**, điền `Secrets.xcconfig`, thêm `GADApplicationIdentifier` + Sign in with Apple (Guideline 4.8 nếu giữ Facebook Login), chạy P8 sign-off |

Xem thêm checklist chi tiết từng nền tảng:
- [PLAY_RELEASE_CHECKLIST.md](file:///f:/Github_Project/DemNgayYeuAndroid/docs/release/PLAY_RELEASE_CHECKLIST.md)
- [IOS_RELEASE_PREP.md](file:///f:/Github_Project/DemNgayYeuAndroid/docs/release/IOS_RELEASE_PREP.md)

---

## Phần 2 — Hướng Dẫn Đặt & Đổi Package Name (Android) / Bundle ID (iOS)

### 2.1 Nguyên tắc đặt tên chuẩn Store
1. Định dạng **reverse-DNS** gồm tối thiểu 3 đoạn, chữ thường, không dấu, không gạch ngang (`-`):
   `com.<ten-thuong-hieu-hoac-studio>.<ten-app>`
2. **Không dùng `com.example.*`** (Google Play từ chối nộp).
3. Chỉ đổi **`applicationId`** (Android) và **`PRODUCT_BUNDLE_IDENTIFIER`** (iOS). **Không cần đổi `namespace = "com.example"`** hay tên package thư mục Kotlin bên trong `app/src/main/java/com/example/` — Google Play & App Store chỉ nhận diện ứng dụng theo `applicationId` / Bundle ID.
4. Package Name / Bundle ID **không thể đổi sau khi đã phát hành bản đầu tiên lên Store**.

### 2.2 Gợi ý Package Name đẹp cho InLove
- `com.inlove.coupledays` (ngắn gọn, chuẩn quốc tế)
- `com.<tenshop_hoac_studio>.inlove` (khuyên dùng nếu bạn phát hành nhiều app chung 1 brand studio, ví dụ `com.dmhoang.inlove` hoặc `com.aistudio.inlove`)
- `app.inlove.kyniemdoi` (nếu tập trung thị trường Việt Nam)
- `com.inloveapp.couple`

### 2.3 Lệnh đổi tự động toàn bộ Android + iOS + Widget + App Group
Chạy kiểm tra trước (`--dry-run`), sau đó áp dụng (`--apply`):

```powershell
# 1. Xem trước các file sẽ đổi (chưa ghi file)
node scripts/release/rename-package-id.mjs --to com.tenshop.inlove --dry-run

# 2. Áp dụng đổi thật
node scripts/release/rename-package-id.mjs --to com.tenshop.inlove --apply
```

Script tự động cập nhật đồng bộ 6 file:
- [app/build.gradle.kts](file:///f:/Github_Project/DemNgayYeuAndroid/app/build.gradle.kts) (`applicationId`)
- [iosApp/Config/Base.xcconfig](file:///f:/Github_Project/DemNgayYeuAndroid/iosApp/Config/Base.xcconfig) (`PRODUCT_BUNDLE_IDENTIFIER`, `APP_GROUP_IDENTIFIER`)
- [iosApp/project.yml](file:///f:/Github_Project/DemNgayYeuAndroid/iosApp/project.yml) (`bundleIdPrefix`, widget bundle ID)
- [iosApp/InLoveIos/Info.plist](file:///f:/Github_Project/DemNgayYeuAndroid/iosApp/InLoveIos/Info.plist) (`CFBundleURLName`, `BGTaskSchedulerPermittedIdentifiers`)
- [iosApp/InLoveIos/InLoveIos.entitlements](file:///f:/Github_Project/DemNgayYeuAndroid/iosApp/InLoveIos/InLoveIos.entitlements) (`group.<id>`)
- [iosApp/InLoveWidget/InLoveWidget.entitlements](file:///f:/Github_Project/DemNgayYeuAndroid/iosApp/InLoveWidget/InLoveWidget.entitlements) (`group.<id>`)

**6 việc bắt buộc trên Console sau khi đổi Package Name:**
1. **Firebase Console → Project Settings → Add Android app** với `package_name` mới → tải file `google-services.json` mới ghi đè vào `app/google-services.json`.
2. **Firebase Console → Add iOS app** với Bundle ID mới (nếu bật Firebase iOS).
3. **Google Cloud Console → Credentials → API Keys**: cập nhật Android app restriction sang Package Name mới + SHA-1 upload & Play App Signing.
4. **Apple Developer Portal → Identifiers**: tạo App ID chính (`<id>`), Widget Extension (`<id>.widget`), và App Group (`group.<id>`).
5. **Google AdMob Console**: tạo App Android & iOS tương ứng Package/Bundle ID mới.
6. **`:appplugin` License**: xin cấp `APPPLUGIN_LICENSE` mới khớp với `applicationId` + chứng chỉ ký phát hành.

---

## Phần 3 — Hướng Dẫn Lấy Đầy Đủ ID Quảng Cáo (Google AdMob + UMP + SKAdNetwork + `app-ads.txt`)

Mã nguồn InLove ([app/build.gradle.kts](file:///f:/Github_Project/DemNgayYeuAndroid/app/build.gradle.kts#L86-L95) và [AdsManagerImpl.kt](file:///f:/Github_Project/DemNgayYeuAndroid/app/src/main/java/com/example/ads/AdsManagerImpl.kt)) đang dùng **4 ID cho Android Release** (lưu ý: dấu `~` cho App ID, dấu `/` cho Ad Unit ID):

| Biến Gradle (`-P`) | Định dạng | Vai trò trong InLove |
|---|---|---|
| `ADMOB_APP_ID_RELEASE` | `ca-app-pub-XXXXXXXXXXXXXXXX~NNNNNNNNNN` | Gắn vào `AndroidManifest.xml` (`com.google.android.gms.ads.APPLICATION_ID`) |
| `ADMOB_BANNER_ID_RELEASE` | `ca-app-pub-XXXXXXXXXXXXXXXX/NNNNNNNNNN` | Banner ở cuối các màn không thuộc `SacredZone` (ẩn hoàn toàn với VIP) |
| `ADMOB_INTERSTITIAL_ID_RELEASE` | `ca-app-pub-XXXXXXXXXXXXXXXX/NNNNNNNNNN` | Quảng cáo xen kẽ (warmup 60s, cooldown 120s, tối đa 3 lần/phiên theo `AdPlacementPolicy`) |
| `ADMOB_AOA_ID_RELEASE` | `ca-app-pub-XXXXXXXXXXXXXXXX/NNNNNNNNNN` | App Open Ad khi mở lại app từ nền (bị tắt khi VIP hoặc ngày kỷ niệm) |

### 3.1 Các bước lấy ID trên Google AdMob Console (`admob.google.com`)
1. **Tạo tài khoản & khai báo thanh toán** (AdSense/AdMob Payment Profile + xác minh danh tính/thuế).
2. **Thêm ứng dụng Android**:
   - Vào **Apps → Add app → Platform: Android**.
   - Nếu chưa lên Play Store: chọn **"No"** (*Is the app listed on a supported app store?*), đặt tên `InLove - Đếm Ngày Yêu`. (Sau khi lên CH Play, quay lại **App settings → Link to Google Play** để AdMob duyệt hiển thị quảng cáo thật).
   - Copy **App ID** (dạng `ca-app-pub-...~...`) → dùng làm `ADMOB_APP_ID_RELEASE`.
3. **Tạo 3 Ad Units cho Android** (**Apps → InLove Android → Ad units → Add ad unit**):
   - Chọn **Banner** → đặt tên `inlove_android_banner` → copy Unit ID → `ADMOB_BANNER_ID_RELEASE`.
   - Chọn **Interstitial** → đặt tên `inlove_android_interstitial` → copy Unit ID → `ADMOB_INTERSTITIAL_ID_RELEASE`.
   - Chọn **App Open** → đặt tên `inlove_android_aoa` → copy Unit ID → `ADMOB_AOA_ID_RELEASE`.
4. **Thêm ứng dụng iOS & tạo 3 Ad Units tương tự** (**Apps → Add app → Platform: iOS**):
   - Copy iOS **App ID** (`ca-app-pub-...~...`) → thêm vào [iosApp/InLoveIos/Info.plist](file:///f:/Github_Project/DemNgayYeuAndroid/iosApp/InLoveIos/Info.plist) dưới khóa `GADApplicationIdentifier` và thêm danh sách `SKAdNetworkItems` chính thức từ tài liệu Google Mobile Ads iOS (kèm `NSUserTrackingUsageDescription` nếu bật ATT).
5. **Cấu hình UMP Consent (bắt buộc cho EEA/UK/US)**:
   - Vào **AdMob → Privacy & messaging → European regulations (GDPR)** → tạo thông báo consent cho cả App Android & App iOS. `ConsentManager` / `AppPrivacyCoordinator` của InLove sẽ tự động hiển thị popup xin quyền này trước khi khởi tạo Ads SDK.
6. **Cấu hình `app-ads.txt` (tránh bị AdMob hạn chế phân phối)**:
   - Vào **AdMob → Apps → View all apps → app-ads.txt → How to set up**, copy dòng `google.com, pub-XXXXXXXXXXXXXXXX, DIRECT, f08c47fec0942fa0`.
   - Đặt file `app-ads.txt` tại thư mục `server/public/app-ads.txt` (hoặc root website domain `LEGAL_BASE_URL` của bạn) để truy cập được qua `https://<domain-cua-ban>/app-ads.txt` và điền **Developer Website** trong Google Play Console & App Store Connect khớp đúng domain này.

### 3.2 Cách truyền AdMob ID khi build Android Release (An toàn, không lưu Git)
Bạn có thể đặt vào `C:\Users\<TenBan>\.gradle\gradle.properties` (nằm ngoài repo) hoặc truyền trực tiếp qua dòng lệnh `-P`:

```powershell
./gradlew :app:bundleRelease `
  -PADMOB_APP_ID_RELEASE="ca-app-pub-XXXXXXXXXXXXXXXX~NNNNNNNNNN" `
  -PADMOB_BANNER_ID_RELEASE="ca-app-pub-XXXXXXXXXXXXXXXX/NNNNNNNNNN" `
  -PADMOB_INTERSTITIAL_ID_RELEASE="ca-app-pub-XXXXXXXXXXXXXXXX/NNNNNNNNNN" `
  -PADMOB_AOA_ID_RELEASE="ca-app-pub-XXXXXXXXXXXXXXXX/NNNNNNNNNN" `
  -PAPPPLUGIN_LICENSE="<LICENSE_TOKEN>"
```

---

## Phần 4 — Quy Trình Deploy Chuẩn 4 Giai Đoạn (A → Z)

1. **Giai đoạn 1 — Deploy Backend & Pháp lý (Vercel + Supabase)**:
   - Xem hướng dẫn chi tiết tại [VERCEL_SUPABASE_DEPLOY_GUIDE.md](file:///f:/Github_Project/DemNgayYeuAndroid/docs/release/VERCEL_SUPABASE_DEPLOY_GUIDE.md).
   - Chạy `001_inlove_schema.sql` & `002_admin_analytics_and_user_controls.sql` trên Supabase.
   - Sinh cặp khóa Ed25519 (`cd server && npm run gen-keys`), đặt Private Key lên Vercel, chỉ đặt Public Key vào `.env` / `Secrets.xcconfig`.
   - Xác minh mở được `/api/v1/health`, `/privacy`, `/terms`, `/delete-account`, và `/app-ads.txt` qua HTTPS.
2. **Giai đoạn 2 — Deploy Firebase (Functions + Rules + App Check)**:
   - Nâng cấp project Firebase lên gói **Blaze**.
   - Cấu hình secrets (`R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`) bằng `npx firebase-tools functions:secrets:set`.
   - Deploy đúng thứ tự: `npx firebase-tools deploy --only functions` → `npx firebase-tools deploy --only firestore:rules`.
   - Bật **Firebase App Check** (Play Integrity cho Android, App Attest/DeviceCheck cho iOS) rồi mới chuyển sang **Enforced**.
3. **Giai đoạn 3 — Deploy Android lên Google Play**:
   - Xem chi tiết tại [ANDROID_DEPLOY_GUIDE.md](file:///f:/Github_Project/DemNgayYeuAndroid/docs/release/ANDROID_DEPLOY_GUIDE.md).
   - Tạo `my-upload-key.jks`, xuất `app-release.aab`, upload lên **Internal Testing** trước.
   - Copy **SHA-1 / SHA-256** từ **Play Console → App Integrity → Play App Signing** vào Firebase Console & Google Cloud API Key restriction.
   - Tạo 3 gói IAP khớp [VipProductIds.kt](file:///f:/Github_Project/DemNgayYeuAndroid/app/src/main/java/com/example/billing/VipProductIds.kt): `vip_monthly`, `vip_yearly` (3-day free trial), `vip_lifetime`, kèm Pub/Sub RTDN.
   - Lưu ý: Tài khoản Google Play cá nhân mới tạo sau 11/2023 cần **Closed Testing tối thiểu 12 testers liên tục 14 ngày** trước khi được mở khóa Production.
4. **Giai đoạn 4 — Deploy iOS lên TestFlight & App Store**:
   - Xem chi tiết tại [IOS_DEPLOY_GUIDE.md](file:///f:/Github_Project/DemNgayYeuAndroid/docs/release/IOS_DEPLOY_GUIDE.md).
   - Trên Mac: chạy `swift test --package-path iosApp/Packages/InLoveIosCore`, `cd iosApp && xcodegen generate`, cấu hình `Secrets.xcconfig` & `ExportOptions.plist`.
   - Tạo 3 sản phẩm IAP khớp [InLove.storekit](file:///f:/Github_Project/DemNgayYeuAndroid/iosApp/StoreKit/InLove.storekit), cấu hình ASSN V2 & APNs `.p8`.
   - Archive & upload lên TestFlight, hoàn tất `docs/qa/release-signoff.json` rồi gửi App Review.

---

## Phần 5 — Hệ Sinh Thái GitHub Skills, Template Video & Bộ Dựng Ảnh/Video Cho InLove

### 5.1 Các GitHub Skills & Công Cụ Tốt Nhất Đã Xác Minh (Cho Screenshot & Video App)

| Công cụ / Skill trên GitHub | Chức năng chính | Lệnh cài / Sử dụng |
|---|---|---|
| **[remotion-dev/skills](https://github.com/remotion-dev/skills)** | Bộ Agent Skills chính thức của Remotion dạy AI coding agent dựng video promo, timeline, typography & render MP4 | `npx remotion skills add` hoặc `npx create-video@latest --skills` |
| **[trunghaiy/appshot](https://github.com/trunghaiy/appshot)** | Agent skill + thư viện Remotion + React + Tailwind chuyên sinh ảnh App Store / Google Play và App Preview MP4 từ source app | Clone / cài skill vào dự án Remotion |
| **[ParthJadhav/app-store-screenshots](https://github.com/ParthJadhav/app-store-screenshots)** | AI skill tạo trình biên tập Next.js connected-canvas thiết kế hàng loạt ảnh chụp App Store / Google Play đa ngôn ngữ | `npx skills add ParthJadhav/app-store-screenshots` |
| **[albertnahas/appshots](https://github.com/albertnahas/appshots)** | CLI đóng khung thiết bị (26 preset iPhone, iPad, Android) & kiểm chuẩn kích thước Store | `npm install -g appshots` |
| **[Dev101911/AppPreviewGenerator](https://github.com/Dev101911/AppPreviewGenerator)** | CLI Python + MCP server kiểm tra & xuất screenshot/preview video đạt chuẩn Apple & Google | `pipx install app-preview` |
| **[saizul/remotion-promo-templates](https://github.com/saizul/remotion-promo-templates)** | Kho template Remotion 4 dạng JSON props (`ProductPromo`, `ServiceAd`) có sẵn schema Zod | Clone về ghép ảnh UI InLove |
| **[ali-abassi/remotion-templates](https://github.com/ali-abassi/remotion-templates)** & **[reactvideoeditor/remotion-templates](https://github.com/reactvideoeditor/remotion-templates)** | Thư viện component React/Remotion miễn phí (device frame, stat counter, slide text, transition) | Clone / copy component vào Remotion Studio |

### 5.2 Bộ Dựng Ảnh & Video Có Sẵn Trong `F:\Github_Project\EditVideo` Cho InLove

Dự án đã được tích hợp sẵn pipeline tự động **100% nội bộ (không cần API trả phí, không watermark, bản quyền sạch)**:

1. **Chụp lại màn hình UI sạch song ngữ (VI & EN) từ code Compose thật**:
   ```powershell
   ./gradlew :app:recordRoborazziDebug --tests "com.example.screenshots.StoreMarketingScreenshotTest"
   ```
   Xuất 12 ảnh gốc tại `app/src/test/screenshots/store_raw/`.

2. **Đóng khung iPhone / Android & Xuất toàn bộ ảnh App Store + Google Play + Feature Graphic**:
   ```powershell
   python -X utf8 F:\Github_Project\EditVideo\projects\inlove_promo\build_store_assets.py
   ```
   Sản phẩm xuất tại `F:\Github_Project\EditVideo\output\inlove_store\`:
   - `ios_6_9/{vi,en}/01..06.png` (`1320×2868`)
   - `ios_6_5/{vi,en}/01..06.png` (`1284×2778`)
   - `android_play/{vi,en}/01..06.png` (`1080×1920`)
   - `android_play/{vi,en}/feature_graphic_1024x500.png` (`1024×500`)

3. **Dựng Video Chuyển Động Giới Thiệu App (`9:16`, `16:9` & `886×1920` App Store Preview)**:
   ```powershell
   python -X utf8 F:\Github_Project\EditVideo\projects\inlove_promo\build_inlove_motion.py
   ```
   Sản phẩm xuất tại `F:\Github_Project\EditVideo\output\`:
   - `inlove_promo_vi_9x16.mp4` & `inlove_promo_en_9x16.mp4` (`1080×1920`, Reels/TikTok/Shorts)
   - `inlove_promo_vi_16x9.mp4` & `inlove_promo_en_16x9.mp4` (`1920×1080`, Google Play YouTube Promo / Web)
   - `inlove_appstore_preview_vi_886x1920.mp4` & `inlove_appstore_preview_en_886x1920.mp4` (`886×1920`, Apple App Preview)

4. **Nếu muốn thêm giọng đọc AI (OmniVoice) hoặc cài thêm 28 kho skills trong `EditVideo`**:
   - Cài đặt skills dựng video mở rộng: `powershell -ExecutionPolicy Bypass -File F:\Github_Project\EditVideo\setup.ps1 -Skills`
   - Dùng `spec_vi.json` / `spec_en.json` trong `F:\Github_Project\EditVideo\projects\inlove_promo\` qua `EditVideo Studio` (`studio\chay_studio.bat`) hoặc `build_video.py`.
