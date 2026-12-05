# InLove — Cẩm Nang Đặt Package Name Chuẩn SEO, ASO & Tăng Trưởng Tìm Kiếm Tự Nhiên

Tài liệu giúp bạn nắm vững **tư duy đặt Package Name / Bundle ID chuẩn SEO (không chứa tên riêng)**, cách **Google Play & Apple App Store xếp hạng kết quả tìm kiếm**, và **bộ từ khóa + copy ASO tối ưu nhất** để người dùng gõ là ra ứng dụng InLove.

---

## 1. Công Thức Đặt Package Name Chuẩn SEO (Để Học & Áp Dụng Cho Mọi App)

### 1.1 Vì sao đổi từ `com.aistudio.inlove.kmrv` sang `com.inlove.lovedays.couple`?
- **Tên cũ (`com.aistudio.inlove.kmrv`)**: chứa hậu tố vô nghĩa (`kmrv`), không có từ khóa tìm kiếm nào ngoài `inlove`, khó nhớ khi chia sẻ URL.
- **Tên mới (`com.inlove.lovedays.couple`)**:
  - **Không chứa tên riêng cá nhân**, sạch sẽ, chuyên nghiệp như một sản phẩm độc lập lâu dài.
  - **Tích hợp 3 cụm từ khóa có lượng tìm kiếm cao nhất** trong ngành hẹn hò/cặp đôi:
    - `inlove` → tên thương hiệu (Brand query)
    - `lovedays` → *love days / đếm ngày yêu* (Keyword #1 toàn cầu cho app đếm ngày)
    - `couple` → *couple / cặp đôi* (Keyword #2 mở rộng tệp người dùng đang tìm widget & lịch đôi)
  - **URL Google Play tự động chứa từ khóa SEO**:
    `https://play.google.com/store/apps/details?id=com.inlove.lovedays.couple`
  - **Đồng bộ cả 2 hệ điều hành**:
    - Android `applicationId`: `com.inlove.lovedays.couple`
    - iOS Bundle ID: `com.inlove.lovedays.couple`
    - iOS Widget Bundle ID: `com.inlove.lovedays.couple.widget`
    - iOS App Group: `group.com.inlove.lovedays.couple`

### 1.2 Công thức 4 bước đặt Package Name cho các dự án sau của bạn
```text
com.<ten_app_hoac_studio_trung_lap>.<tu_khoa_chinh>.<tu_khoa_phu>
```
**Ví dụ áp dụng thực tế cho các app khác:**
- App đếm ngày yêu: `com.inlove.lovedays.couple`
- App nhắc uống nước: `com.hydro.watertracker.reminder`
- App chi tiêu cá nhân: `com.moneta.budget.expensetracker`
- App học từ vựng: `com.lexi.flashcards.vocab`

**4 quy tắc bắt buộc khi đặt tên:**
1. Chữ thường hoàn toàn (`a-z`), 3–4 đoạn cách nhau bởi dấu chấm (`.`), không dấu gạch ngang (`-`), không chứa năm (`2026`), không chứa `example` / `test` / `demo`.
2. **Không bao giờ đổi** sau khi đã bấm phát hành bản đầu tiên lên Google Play / App Store (nếu đổi coi như tạo app mới mất toàn bộ review & lượt tải).
3. Chỉ cần đổi `applicationId` và `PRODUCT_BUNDLE_IDENTIFIER`; **không cần đổi tên thư mục code Java/Kotlin** (`namespace = "com.example"`), vừa an toàn vừa tránh lỗi migration.
4. Dùng script tự động [rename-package-id.mjs](file:///f:/Github_Project/DemNgayYeuAndroid/scripts/release/rename-package-id.mjs) để đổi đồng bộ cả Android, iOS, Widget, App Group và Server trong 1 lệnh.

---

## 2. Cơ Chế Xếp Hạng Tìm Kiếm Trên Google Play & Apple App Store (ASO)

### 2.1 Trọng số thuật toán tìm kiếm
| Vị trí | Google Play (Android) | Apple App Store (iOS) |
|---|---|---|
| **Mạnh nhất (#1)** | **App Title (30 ký tự)** | **App Name (30 ký tự)** |
| **Mạnh nhì (#2)** | **Short Description (80 ký tự)** | **Subtitle (30 ký tự)** |
| **Mạnh ba (#3)** | **Package Name URL** + **Full Description** (lặp tự nhiên 3–5 lần từ khóa chính) | **Keyword Field (100 ký tự)** (chỉ bạn thấy, Apple đọc ngầm) |
| **Tín hiệu phụ quyết định Top 1–5** | Tỷ lệ cài đặt (Conversion), tốc độ tăng trưởng, đánh giá 4.5★+, tỷ lệ giữ chân (D1/D7) & ít gỡ app | Lượt tải theo từ khóa, đánh giá sao, ít crash, cập nhật đều đặn |

### 2.2 Quy tắc vàng tránh bị Store từ chối hoặc tụt hạng
- **Trên Apple App Store**:
  - Ô **Keywords (100 ký tự)** phải viết liền sau dấu phẩy **KHÔNG có khoảng trắng**: `đếm ngày yêu,cặp đôi,kỷ niệm,quà tặng,hẹn hò,valentine,widget,nhắc hẹn,love days`
  - **KHÔNG lặp lại** từ đã có trong *App Name* hoặc *Subtitle* (Apple tự ghép chéo từ giữa Tên + Phụ đề + Keywords).
  - **Mẹo Cross-Localization (nhân đôi từ khóa iOS):** Trong App Store Connect, bật thêm ngôn ngữ `English (U.S.)`, `English (U.K.)`, `Vietnamese` — Apple index đồng thời từ khóa từ các locale này tại cùng một quốc gia!
- **Trên Google Play**:
  - **Tuyệt đối không nhồi nhét từ khóa (Keyword Stuffing)** kiểu liệt kê danh sách từ khóa ở cuối mô tả (Google Play sẽ phạt/reject). Hãy dệt từ khóa tự nhiên vào các câu mô tả tính năng thật.
  - **Trả lời mọi đánh giá (Reply Reviews)** có chèn nhẹ tên tính năng tự nhiên.

---

## 3. Bộ Copy & Từ Khóa Chuẩn SEO Dán Trực Tiếp Lên Store

### 3.1 Google Play (Tiếng Việt — `vi`)
- **Tên ứng dụng (28/30 ký tự):** `InLove: Đếm Ngày Yêu & Widget`
- **Mô tả ngắn (79/80 ký tự):** `Đếm ngày yêu, widget cặp đôi, bảng vẽ đôi 24h, nhắc kỷ niệm & gợi ý quà chuẩn gu`
- **Cụm từ khóa cần xuất hiện tự nhiên 3–4 lần trong Mô tả đầy đủ:**
  `đếm ngày yêu`, `kỷ niệm tình yêu`, `cặp đôi`, `widget màn hình chính`, `bảng vẽ đôi`, `nhắc hẹn kỷ niệm`, `gợi ý quà tặng`, `lịch âm thất tịch`

### 3.2 Google Play (English — `en-US`)
- **App Title (30/30 chars):** `InLove: Love Days & Couple App`
- **Short Description (79/80 chars):** `Love day counter, couple widget, 24h shared board, reminders & gift ideas`
- **Core natural keywords for Full Description:**
  `love day counter`, `couple days tracker`, `relationship milestone`, `home screen widget`, `couple drawing board`, `anniversary reminder`, `partner gift ideas`

### 3.3 Apple App Store (Tiếng Việt — `vi`)
- **Name (22/30):** `InLove: Đếm Ngày Yêu`
- **Subtitle (28/30):** `Widget Cặp Đôi & Nhắc Kỷ Niệm`
- **Keywords (97/100 — không dấu cách sau dấu phẩy):**
  `bên nhau,tình yêu,ngày yêu,bảng đen,bảng vẽ,hẹn hò,quà tặng,valentine,thất tịch,lịch âm,been together`

### 3.4 Apple App Store (English — `en-US`)
- **Name (23/30):** `InLove: Love Day Counter`
- **Subtitle (28/30):** `Couple Widget & Gift Advisor`
- **Keywords (99/100 — không dấu cách sau dấu phẩy):**
  `been together,relationship,anniversary,days in love,milestone,board,drawing,reminder,date,tracker,pair`

---

## 4. Quy Trình 5 Bước Để Tăng Tỷ Lệ Tìm Thấy & Chuyển Đổi (Conversion)

1. **Chuẩn hóa 3 ảnh Store đầu tiên (quyết định 80% lượt tải):**
   - Ảnh 1: Con số `367 ngày yêu` to, rõ ràng.
   - Ảnh 2: Lịch nhắc kỷ niệm & Lịch Âm (đánh trúng nỗi sợ quên ngày quan trọng).
   - Ảnh 3–4: **Widget Bảng Vẽ Đôi hiển thị trực tiếp trên màn hình người ấy** — đây là tính năng lan truyền tự nhiên mạnh nhất vì **1 người dùng sẽ tự rủ thêm 1 người nữa tải app để ghép đôi (Viral Loop 1→2)**.
2. **Đính kèm Video Preview 28 giây** (`inlove_appstore_preview_*_886x1920.mp4` trên iOS & `inlove_promo_*_16x9.mp4` trên YouTube cho Google Play): giữ nhịp mượt mà, âm thanh piano nhẹ nhàng.
3. **Kích hoạt Widget ngay sau khi ghép đôi thành công:** hướng dẫn người dùng thêm `Widget Đếm Ngày` & `Widget Bảng Đen Đôi` ra màn hình chính — ứng dụng có Widget hoạt động thường có tỷ lệ giữ chân ngày 30 (D30) cao gấp 2–3 lần app thông thường.
4. **Xin đánh giá 5★ đúng thời điểm hạnh phúc:** chỉ hiện hộp thoại xin đánh giá sau khi người dùng vừa xem cột mốc đẹp hoặc vừa gửi bảng vẽ/kỷ niệm thành công (không hiện ngay lúc vừa mở app).
5. **Cập nhật đều đặn (Release Cadence):** mỗi 3–4 tuần cập nhật thêm mẫu quà/lễ hội mới và ghi rõ mục *What's New* bằng song ngữ để thuật toán Store ưu tiên giữ thứ hạng tìm kiếm.
