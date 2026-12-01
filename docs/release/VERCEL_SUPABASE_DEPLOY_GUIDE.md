# Hướng dẫn Deploy Server InLove lên Vercel + Supabase Free

Tài liệu từng bước cho chủ dự án. Không dán key thật vào repo Git; mọi giá trị bí mật chỉ điền trực tiếp vào **Vercel Environment Variables** (hoặc `server/.env.local` khi chạy local).

---

## 1. Chuẩn bị Database Supabase Free

1. Tạo project miễn phí tại [supabase.com](https://supabase.com) (khuyên chọn region **Singapore** cho độ trễ thấp tại Việt Nam/SEA).
2. Vào **SQL Editor → New Query**, lần lượt dán và nhấn **Run** cho 2 file migration:
   1. `server/supabase/migrations/001_inlove_schema.sql` (18 bảng/RPC cốt lõi, RLS, seeded ngày lễ & mẫu nhắc nhở Duolingo).
   2. `server/supabase/migrations/002_admin_analytics_and_user_controls.sql` (User Test mode, nâng gói thủ công, điều khiển Ads theo user, sổ doanh thu `revenue_events` và thống kê Ads `ad_telemetry_daily`).
3. Vào **Project Settings → API** và lấy 3 giá trị:
   - `SUPABASE_URL`
   - `SUPABASE_ANON_KEY`
   - `SUPABASE_SERVICE_ROLE_KEY` (chỉ đặt trên Vercel, không bao giờ đưa vào app Android/iOS).

---

## 2. Tạo cặp khóa Ed25519 chống giả mạo gói VIP

Chạy trên máy dev:
```powershell
cd server
npm run gen-keys
```
- Copy `ENTITLEMENT_SIGNING_KEY_ID`, `ENTITLEMENT_SIGNING_PRIVATE_KEY_PEM`, `ENTITLEMENT_VERIFY_PUBLIC_KEY_PEM` vào **Vercel Environment Variables**.
- Chỉ đưa `ENTITLEMENT_VERIFY_PUBLIC_KEY` (public key) vào `.env` của Android và `iosApp/Config/Secrets.xcconfig` của iOS.

---

## 3. Cấu hình Firebase (Auth, App Check, FCM Push)

1. Vào **Firebase Console → Project Settings → Service accounts → Generate new private key**.
   - Lấy `project_id` → `FIREBASE_PROJECT_ID`
   - Lấy `client_email` → `FIREBASE_CLIENT_EMAIL`
   - Lấy `private_key` → `FIREBASE_PRIVATE_KEY` (giữ `\n` trên 1 dòng khi dán lên Vercel).
2. Vào **Project Settings → General → Your apps (Web app)** lấy `apiKey`, `authDomain`, `projectId` điền vào:
   - `NEXT_PUBLIC_FIREBASE_API_KEY`
   - `NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN`
   - `NEXT_PUBLIC_FIREBASE_PROJECT_ID`
3. Đặt `ADMIN_ALLOWLIST_EMAILS=email-admin-cua-ban@gmail.com`.
4. Tạo chuỗi ngẫu nhiên >= 32 ký tự cho `CRON_SECRET`.

---

## 4. Deploy lên Vercel (2 cách — bảo mật tuyệt đối khỏi dịch ngược APK)

### Cách A: Deploy trực tiếp từ thư mục `server/` (Root Directory)
1. Vào [vercel.com](https://vercel.com) → **Add New Project** → kết nối Git repo.
2. Trong mục **Root Directory**, chọn **`server`**.
3. Dán toàn bộ biến môi trường từ `server/.env.example` vào **Settings → Environment Variables**.
4. Nhấn **Deploy**.

### Cách B: Tách thành Git Repository Private độc lập (khuyên dùng nếu muốn tách hẳn mã nguồn)
```powershell
cd server
node scripts/export-standalone-repo.mjs ..\inlove-server-private
```
Sau đó push thư mục `inlove-server-private` lên repo GitHub private riêng và deploy trên Vercel như bình thường.

---

## 5. Kiểm tra sau khi Deploy

1. Mở `https://<ten-domain-vercel>/api/v1/health` → trả về `{"ok": true, ...}`.
2. Mở `/privacy`, `/terms`, `/delete-account` → xác nhận hiển thị rõ ràng, dùng làm `LEGAL_BASE_URL` khi nộp Google Play & App Store.
3. Mở `/admin` → đăng nhập bằng email đã khai báo trong `ADMIN_ALLOWLIST_EMAILS` để thêm ngày lễ, sửa gợi ý quà, theo dõi cảnh báo lạm dụng khôi phục VIP và cấu hình quảng cáo từ xa.
4. Vercel Cron (`/api/cron/daily-love-reminders`) tự chạy mỗi giờ (`0 * * * *`), tự động tính giờ địa phương theo `iana_timezone` và gửi thông báo cho từng quốc gia qua FCM.
