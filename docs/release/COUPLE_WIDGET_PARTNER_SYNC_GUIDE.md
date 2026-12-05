# InLove — Kiến Trúc & Hướng Dẫn Widget Đôi Hiển Thị Trực Tiếp Sang Máy Người Ấy

Khi hai người đã ghép đôi online (`relationships/{relId}` trạng thái `ACTIVE`), mọi nét vẽ, chữ viết hoặc biểu tượng cảm xúc mà **bạn vẽ trên Bảng Đen Đôi** sẽ **tự động đồng bộ sang Widget màn hình chính của người ấy** theo thời gian thực (Android & iOS chéo nền tảng).

---

## 1. Luồng Đồng Bộ Chéo Máy (Android ↔ iOS)

```text
[Máy A: Vẽ trên CoupleBoardScreen / thả Reaction trên Widget]
        │
        ▼ (Firestore write: relationships/{relId}/board/current)
[Cloud Function: firebase/functions/src/board/processBoardWrite.js & boardRuntime.js]
        │  • Kiểm tra quyền thành viên ACTIVE & giới hạn Free/Pro (boardPolicy.js)
        │  • Gửi FCM / APNs Data Push ("type": "board", "relId", "kind") tới Máy B
        ▼
[Máy B nhận Push ngay cả khi đóng app]
  ├── Android: InLoveMessagingService -> BoardPushHandler -> CoupleBoardRepository.fetch()
  │            -> BoardWidgetCache -> CoupleBoardWidgetProvider.refresh()
  │            -> BoardBitmapRenderer vẽ lại hình + thanh reaction (❤️ 😍 😂) trên màn hình chính
  └── iOS:     BoardPushRegistrar / BoardFirestoreService -> BoardWidgetStore (App Group)
               -> WidgetCenter.shared.reloadTimelines("InLoveBoardWidget")
               -> InLoveBoardWidget (Canvas BoardCGRenderer) vẽ lại nét phấn & reaction
```

---

## 2. Hai Loại Widget Cặp Đôi Có Sẵn Trong App

1. **Widget Đếm Ngày Yêu (`CoupleWidgetProvider` / `InLoveWidget`)**:
   - Hiển thị tên cặp đôi, số ngày yêu (`367 ngày`), và sự kiện sắp tới.
   - Đọc từ dữ liệu đồng bộ cặp đôi và tự cập nhật mỗi ngày.
2. **Widget Bảng Đen Đôi (`CoupleBoardWidgetProvider` / `InLoveBoardWidget`)**:
   - Hiển thị trực tiếp **hình vẽ phấn, lời nhắn tay, khung & sticker** mà bạn hoặc người ấy vừa gửi (tự ẩn nội dung quá 24 giờ qua `BoardExpiry`).
   - Hỗ trợ **đổi kích thước ngang/dọc** (`resizeMode="horizontal|vertical"`, mặc định 3×3 trên Android; hỗ trợ `.systemSmall`, `.systemMedium`, `.systemLarge` trên iOS).
   - **Thả nhanh cảm xúc ngay trên Widget Android** (`❤️ 😍 😂`) không cần mở app — phản hồi sẽ gửi lên Firestore và bắn thông báo ngược lại máy người kia.

---

## 3. Điều Kiện Bắt Buộc Để Hoạt Động Ngoài Thực Tế (Production Checklist)

1. **Cả 2 người đều đã đăng nhập và ghép đôi 1-1 (`ACTIVE`)** trên màn hình **Ghép đôi**.
2. **Deploy Cloud Functions & Firestore Rules** trong `firebase/functions/`:
   - Gồm hàm xử lý bảng (`src/board/`) để dọn rác 24h và bắn Push notification sang máy người thương ngay khi có nét vẽ mới.
   - Chạy `npx firebase-tools deploy --only functions,firestore:rules`.
3. **Cấu hình Push cho cả Android & iOS**:
   - **Android:** Đã có `InLoveMessagingService` + quyền `POST_NOTIFICATIONS`. Cần `google-services.json` khớp với package ID chính thức **`com.inlove.lovedays.couple`**.
   - **iOS:** Tạo **APNs Auth Key (.p8)** trong Apple Developer và upload lên **Firebase Console → Project Settings → Cloud Messaging → Apple app configuration**; bật App Group **`group.com.inlove.lovedays.couple`** cho cả target `InLoveIos` và `InLoveWidget`.
4. **Thêm Widget ra màn hình chính trên cả 2 máy:**
   - **Android:** Nhấn giữ khoảng trống màn hình chính → **Widgets** → tìm **InLove** → kéo **Bảng Đen Đôi** ra màn hình chính.
   - **iOS:** Nhấn giữ màn hình chính → chạm **`+`** → tìm **InLove** → chọn kích thước Nhỏ / Vừa / Lớn → **Add Widget**.

---

## 4. Các File Nguồn Liên Quan
- Android Widget & Renderer: [CoupleBoardWidgetProvider.kt](file:///f:/Github_Project/DemNgayYeuAndroid/app/src/main/java/com/example/widget/CoupleBoardWidgetProvider.kt), [BoardBitmapRenderer.kt](file:///f:/Github_Project/DemNgayYeuAndroid/app/src/main/java/com/example/widget/BoardBitmapRenderer.kt), [widget_couple_board.xml](file:///f:/Github_Project/DemNgayYeuAndroid/app/src/main/res/layout/widget_couple_board.xml), [couple_board_widget_info.xml](file:///f:/Github_Project/DemNgayYeuAndroid/app/src/main/res/xml/couple_board_widget_info.xml)
- Android Home Card & Push: [HomeCoupleBoardCard.kt](file:///f:/Github_Project/DemNgayYeuAndroid/app/src/main/java/com/example/ui/screens/board/HomeCoupleBoardCard.kt), [BoardPushHandler.kt](file:///f:/Github_Project/DemNgayYeuAndroid/app/src/main/java/com/example/push/BoardPushHandler.kt)
- iOS Widget & Sync: [InLoveBoardWidget.swift](file:///f:/Github_Project/DemNgayYeuAndroid/iosApp/InLoveWidget/InLoveBoardWidget.swift), [BoardWidgetStore.swift](file:///f:/Github_Project/DemNgayYeuAndroid/iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Board/BoardWidgetStore.swift), [BoardFirestoreService.swift](file:///f:/Github_Project/DemNgayYeuAndroid/iosApp/InLoveIos/Board/BoardFirestoreService.swift)
- Shared KMP & Backend Parity: [BoardPolicy.kt](file:///f:/Github_Project/DemNgayYeuAndroid/shared/src/commonMain/kotlin/com/example/shared/board/BoardPolicy.kt), [boardPolicy.js](file:///f:/Github_Project/DemNgayYeuAndroid/firebase/functions/src/board/boardPolicy.js)
