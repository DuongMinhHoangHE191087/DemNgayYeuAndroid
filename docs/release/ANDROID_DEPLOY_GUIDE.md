# Hướng dẫn Build & Deploy Android (Google Play)

---

## 1. Cấu hình `.env` gốc (chỉ chứa biến phía Client)

Tạo file `.env` ở thư mục gốc từ `.env.example`:
```env
LEGAL_BASE_URL=https://<ten-domain-vercel>
INLOVE_API_BASE_URL=https://<ten-domain-vercel>
ENTITLEMENT_VERIFY_PUBLIC_KEY=<PUBLIC_KEY_BASE64_TU_GEN_KEYS>
```
> **Bảo mật:** Không bao giờ đặt `SUPABASE_SERVICE_ROLE_KEY`, `FIREBASE_PRIVATE_KEY`, hay `CRON_SECRET` vào `.env` gốc. Hệ thống `app/build.gradle.kts` (`secrets.ignoreList`) và gate `check-server-isolation.mjs` sẽ chặn mọi biến server rò rỉ vào APK/AAB.

---

## 2. Chuẩn bị Keystore & Biến Ký Phát Hành

1. Nếu chưa có upload keystore:
   ```powershell
   keytool -genkeypair -v -keystore my-upload-key.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Đặt biến môi trường trước khi build release:
   ```powershell
   $env:KEYSTORE_PATH="F:\Github_Project\DemNgayYeuAndroid\my-upload-key.jks"
   $env:STORE_PASSWORD="<mat-khau-keystore>"
   $env:KEY_PASSWORD="<mat-khau-key>"
   ```

---

## 3. Build Release App Bundle (`.aab`)

```powershell
./gradlew :app:bundleRelease `
  -PADMOB_APP_ID_RELEASE="ca-app-pub-xxxxxxxxxxxxxxxx~yyyyyyyyyy" `
  -PADMOB_BANNER_ID_RELEASE="ca-app-pub-xxxxxxxxxxxxxxxx/zzzzzzzzzz" `
  -PADMOB_INTERSTITIAL_ID_RELEASE="ca-app-pub-xxxxxxxxxxxxxxxx/aaaaaaaaaa" `
  -PADMOB_AOA_ID_RELEASE="ca-app-pub-xxxxxxxxxxxxxxxx/bbbbbbbbbb" `
  -PAPPPLUGIN_LICENSE="<LICENSE_TOKEN>"
```
File xuất ra nằm tại `app/build/outputs/bundle/release/app-release.aab`.

---

## 4. Kết nối Google Play Billing, RTDN & Firebase

1. **Google Play Console → App Integrity → Play App Signing**: Copy **SHA-1** và **SHA-256** thêm vào **Firebase Console → Project Settings → Android App** và bật **Firebase App Check (Play Integrity)**.
2. **Subscriptions / In-app products**: Tạo đúng 3 SKU khớp `ProTierCatalog`:
   - `vip_monthly` (Subscription)
   - `vip_yearly` (Subscription, kèm 3 ngày dùng thử miễn phí)
   - `vip_lifetime` (One-time product)
3. **Real-time Developer Notifications (RTDN)**:
   - Tạo Pub/Sub topic `play-rtdn` và tạo **Push Subscription** trỏ thẳng về:
     `https://<ten-domain-vercel>/api/webhooks/google-play?token=<GOOGLE_RTDN_VERIFICATION_TOKEN>`
   - Cấp quyền `androidpublisher` cho Service Account trong Play Console và đặt JSON vào `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` trên Vercel.
4. **Store Listing & Legal URLs**: Sử dụng bộ nội dung tại `docs/release/APP_INTRODUCTION_AND_STORE_COPY.md`, và nhập `https://<ten-domain-vercel>/privacy` + `/delete-account` vào Play Console.
