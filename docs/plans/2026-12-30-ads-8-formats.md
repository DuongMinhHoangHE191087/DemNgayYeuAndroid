# Đợt 3 (InLove): quảng cáo đủ 8 loại, nhánh feat/ads-8-formats

Ngày: 2026-12-30. Nguồn: hợp đồng chung 08-hop-dong-chung.md (mục 1, 2, 3, 4, 5, 6), khảo sát 04 mục 3.1, soát 06 (C1, V1), soát 07 (N1, N2).

## Mục tiêu
- Luật 8 slot là hàm thuần ở :shared, app gọi qua luật, SDK (appplugin, lối AdsHelper) chỉ được gọi khi luật cho phép.
- Mặc định khi thiếu khoá: CHỈ banner bật. interstitial, rewarded, app open và 4 loại mới tắt. Bỏ hai hằng số tắt cứng (AdsManagerImpl.kt:360-361) nhưng appOpenEnabled đổi mặc định true thành false.
- ID đưa vào build bằng -P (không ghi ID thật vào tệp có git). Thiếu ID thì slot coi như không có.

## Tệp sẽ sửa hoặc tạo
:shared
- shared/.../monetization/MonetizationPolicy.kt: AdFormat (8 loại), AdBlockReason thêm lý do mới, hàm thuần AdPlacementPolicy.evaluateSlot + chọn rwi/interstitial (một lượt chỉ một loại toàn màn hình), trần và cooldown CHUNG cho interstitial/rwi/app open. Hàm evaluate cũ giữ chữ ký, nay gọi evaluateSlot.
- shared/.../monetization/RemoteAdPolicy.kt: 6 công tắc mới, appOpenEnabled mặc định false; RemoteAdScenario + bộ đọc khoan dung adScenario (bỏ mục lạ/ngoài khoảng).
- shared/.../monetization/AdPlacementCatalog.kt (mới): danh mục vị trí inlove (mục 4 hợp đồng): khoá -> loại, mặc định.
- shared/.../sync/RemoteSyncModels.kt: RemoteBootstrapPayload.adScenario, LocalRemoteSyncCache.adScenario.
:app
- ads/AdsSdk.kt (mới): cổng mỏng trước AdsHelper (bản thật + bản giả cho test).
- ads/AdsManager.kt + AdsManagerImpl.kt: bỏ mã gọi thẳng Google cho interstitial/app open; một hệ duy nhất AdsHelper; công tắc từ luật; lượt toàn màn hình (rwi trước, interstitial sau), app open (full_splash, full_resume), rewarded gift_adfree.
- ads/AdUnitList.kt (mới): đọc resource admob_* của SDK để biết slot có ID chưa.
- ads/AppOpenGuard.kt (mới): suppress app open một lượt quanh chia sẻ, chọn ảnh, thanh toán, xin quyền.
- monetization/MonetizationGates.kt: AdPolicyGate nhận adScenario, evaluateSlot.
- data/remotesync/RemoteSyncRepository.kt: đẩy adScenario vào cổng.
- InLoveApplication.kt: AdsHelper.setAutoShowOpenAdOnForeground(false).
- ui/components/AdSlotViews.kt (mới): bn_collapsible, rect_settings, nt_memories (AndroidView + AdsHelper).
- ui/screens/SettingsAdsSection.kt (mới): chuyển AdPrivacyOptionsRow sang đây (SettingsScreen đang đúng trần ratchet 1071) + rect_settings + nút gift_adfree.
- MemoriesGridScreen.kt (trần 1551): bn_collapsible + nt_memories (thêm ít dòng).
- InLoveViewModel.kt (trần 1550): sau khi lưu kỷ niệm thành công gọi lượt toàn màn hình full_default/rwi_default.
- app/build.gradle.kts: 5 thuộc tính -P mới + tác vụ sinh ads_ids.xml cho release vào thư mục build (không đụng tệp có git); app/src/debug/res/values/ads_ids.xml thêm ID thử của Google cho các slot mới.
- Các điểm suppress app open: BillingManager, AndroidShareGateway, CoupleCodeShare, GiftScreen (chia sẻ), AndroidPermissionService, các nơi chọn ảnh.

## Test viết trước
:shared (commonTest)
- AdSlotRulesTest: ma trận luật (mỗi điều kiện sai thì không hiện: nền tảng, consent, ID, công tắc loại, vị trí tắt, Pro, cửa sổ không quảng cáo, vùng cấm, warmup, cooldown chung, trần phiên chung, tỉ lệ), thiếu khoá thì chỉ banner, SacredZone cho mọi loại, rwi và interstitial không cùng lượt, rwi không bao giờ cho Pro, rewarded tự bấm vẫn cho Pro và không bị cooldown chung.
- RemoteAdPolicyTest/RemoteSyncModelsTest: 6 khoá mới, mặc định, adScenario (mục lạ, ngoài khoảng, tối đa 40, thiếu thì rỗng).
:app
- AdsEligibilityTest: thay v1ShipsBannerOnly bằng "thiếu khoá thì interstitial và app open tắt".
- AdsManagerSlotTest: bản giả AdsSdk; luật từ chối thì không gọi SDK; luật cho phép thì gọi đúng placement; rwi trước interstitial; app open không tự bật.
- AdUnitListTest: parse chuỗi admob_*; slot thiếu ID.

## Cơ chế đưa ID vào build
-P ADMOB_*_RELEASE (đã có 4 + 5 mới) -> tác vụ generateReleaseAdsIds ghi build/generated/.../res/values/ads_ids.xml với cú pháp SDK (`placement,ca-app-pub-...#placement2,...`) -> thêm vào nguồn res của biến thể release. Thuộc tính trống thì slot đó bị bỏ khỏi chuỗi; ads_collapsible_placements chỉ liệt kê bn_collapsible khi có ID.

## Màn hình từng vị trí
bn_default: khung chính trên cùng (đang chạy, không đổi). bn_collapsible: đáy màn Kỷ niệm. rect_settings: cuối Cài đặt, cách nút 16dp. nt_memories: một hàng rộng hết chiều ngang sau mỗi 8 kỷ niệm. full_default / rwi_default: sau khi lưu kỷ niệm. gift_adfree: nút trong Cài đặt, xem xong tắt quảng cáo 24 giờ. full_splash: một lần sau consent lúc khởi động nguội. full_resume: quay lại app từ nền.

## Tiến độ
- [ ] test :shared  - [ ] mã :shared  - [ ] test :app  - [ ] mã :app  - [ ] build.gradle  - [ ] kiểm
