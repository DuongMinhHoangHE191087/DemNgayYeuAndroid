# Hướng dẫn Setup & Deploy iOS (XcodeGen + TestFlight + App Store)

---

## 1. Yêu cầu môi trường macOS

- Mac chạy Xcode 16+ (khuyên dùng Xcode 26 SDK theo mốc Apple từ 28/4/2026).
- Cài XcodeGen:
  ```bash
  brew install xcodegen
  ```

---

## 2. Cấu hình `Secrets.xcconfig` (Không commit vào Git)

Tạo file `iosApp/Config/Secrets.xcconfig` (đã nằm trong `.gitignore`):
```xcconfig
DEVELOPMENT_TEAM = <APPLE_TEAM_ID>
PRODUCT_BUNDLE_IDENTIFIER = com.aistudio.inlove.kmrv
LEGAL_BASE_URL = https://<ten-domain-vercel>
INLOVE_API_BASE_URL = https://<ten-domain-vercel>
ENTITLEMENT_VERIFY_PUBLIC_KEY = <PUBLIC_KEY_BASE64_TU_GEN_KEYS>
```

---

## 3. Sinh Xcode Project & Chạy Test Core

```bash
# 1. Test pure Swift core package
swift test --package-path iosApp/Packages/InLoveIosCore

# 2. Sinh InLoveIos.xcodeproj từ iosApp/project.yml
cd iosApp && xcodegen generate
```
Mở `iosApp/InLoveIos.xcodeproj` bằng Xcode, kiểm tra 2 target:
- `InLoveIos` (App chính, tích hợp `StoreKit/InLove.storekit`)
- `InLoveWidget` (WidgetKit Extension)

---

## 4. Kết nối App Store Connect, StoreKit 2 & APNs Push

1. **In-App Purchases**: Tạo đúng 3 sản phẩm khớp `InLove.storekit`:
   - `vip_monthly`
   - `vip_yearly` (Introductory Offer: 3-day free trial)
   - `vip_lifetime` (Non-consumable)
2. **App Store Server Notifications (ASSN V2)**:
   - Trong App Store Connect → App Information → **App Store Server Notifications**, điền URL Production & Sandbox:
     `https://<ten-domain-vercel>/api/webhooks/apple-assn`
   - Tạo In-App Purchase `.p8` key và đặt `APPLE_IAP_KEY_ID`, `APPLE_IAP_ISSUER_ID`, `APPLE_IAP_PRIVATE_KEY_P8` trên Vercel.
3. **Push Notifications (FCM trên iOS)**:
   - Tạo **APNs Auth Key (.p8)** trong Apple Developer → Keys → upload lên **Firebase Console → Project Settings → Cloud Messaging → Apple app configuration**.
4. **Archive & Upload lên TestFlight / App Store**:
   - Điền `TEAM_ID` vào bản sao local của `iosApp/ExportOptions.plist`, rồi chạy:
     ```bash
     xcodebuild -project iosApp/InLoveIos.xcodeproj -scheme InLoveIos -configuration Release archive -archivePath build/InLoveIos.xcarchive
     xcodebuild -exportArchive -archivePath build/InLoveIos.xcarchive -exportPath build/ipa -exportOptionsPlist iosApp/ExportOptions.plist
     ```
   - Dùng bộ copy VI & EN trong `docs/release/APP_INTRODUCTION_AND_STORE_COPY.md` để hoàn tất App Store Connect listing.
