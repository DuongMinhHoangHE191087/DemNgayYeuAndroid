package com.example.ads

import android.app.Activity
import android.app.Application
import android.content.Context
import com.example.shared.monetization.AdDecision
import com.example.shared.monetization.AdSessionState
import com.example.shared.monetization.SacredZone
import com.example.shared.sync.RemoteAdUnitsBundle
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random

/**
 * Contract trừu tượng hóa toàn bộ nghiệp vụ quảng cáo.
 *
 * Tuân thủ Clean Architecture: UI (Activity/Composable) không phụ thuộc trực tiếp
 * vào Google Mobile Ads SDK — chỉ tương tác qua interface này.
 *
 * Nguyên tắc bắt buộc:
 *  - Mọi lệnh gọi phải kiểm tra [setVipStatus] trước — VIP không bao giờ thấy quảng cáo.
 *  - Mọi loại quảng cáo đi qua luật 8 slot của `:shared` ([com.example.shared.monetization.AdPlacementPolicy.evaluateSlot]):
 *    luật từ chối thì không gọi SDK. Interstitial, rewarded interstitial và app open dùng chung một cooldown và một trần phiên.
 *  - Thiếu khoá công tắc thì chỉ banner bật (mặc định của InLove).
 *  - App Open Ad không hiện khi Paywall/Splash/Permission dialog hoặc SacredZone đang mở.
 */
interface AdsManager {
    /**
     * Trạng thái đồng thuận hiển thị quảng cáo từ UMP (User Messaging Platform).
     * Chỉ nạp hoặc hiển thị quảng cáo khi [canRequestAds] là true.
     */
    val canRequestAds: StateFlow<Boolean>

    /** Resolved AdMob Banner unit ID (remote `adUnits.android.banner` with BuildConfig fallback). */
    val bannerAdUnitId: StateFlow<String>

    /** Phiên quảng cáo hiện tại (VIP, consent, vùng cấm, cửa sổ không quảng cáo); đổi giá trị thì UI tính lại [decide]. */
    val sessionState: StateFlow<AdSessionState>

    /** Apply remote `adUnits` from `/api/v1/sync/bootstrap` with release test-ID protection (banner only: the other IDs are build-time). */
    fun updateRemoteAdUnits(bundle: RemoteAdUnitsBundle) {}

    /** Khởi tạo Google Mobile Ads SDK và cấu hình Test Device IDs */
    fun initialize(context: Context)

    /**
     * Yêu cầu cập nhật thông tin đồng thuận UMP (User Messaging Platform / GDPR CMP)
     * và tự động hiển thị form consent nếu cần trước khi khởi tạo quảng cáo.
     */
    fun requestConsentAndInitialize(activity: Activity, onConsentCompleted: (canRequestAds: Boolean) -> Unit = {})

    /**
     * Đồng bộ trạng thái VIP. Khi [isVip] = true, quảng cáo không bao giờ được hiện
     * cho đến khi gói hết hạn.
     */
    fun setVipStatus(isVip: Boolean)

    /**
     * Phán quyết của luật 8 slot cho một vị trí (khoá = tên slot SDK, xem `AdPlacementCatalog`). Không chạm SDK.
     * [userInitiated]: người dùng tự bấm nút (rewarded). [rateRoll] 0..99: bốc một lần cho mỗi cơ hội hiện.
     */
    fun decide(placement: String, userInitiated: Boolean = false, rateRoll: Int = Random.nextInt(100)): AdDecision

    /** Khoảng cách native trong danh sách: một quảng cáo sau mỗi N mục (mặc định 8, máy chủ chỉnh qua `everyN`). */
    fun nativeEveryN(placement: String): Int = 8

    /** Nạp trước quảng cáo của vị trí (rewarded, toàn màn hình) nếu luật cho phép; không hiện gì. */
    fun prepare(placement: String) {}

    /**
     * Hiển thị interstitial `full_default` nếu luật cho phép.
     *
     * @param onAdDismissed Callback luôn được gọi đúng một lần — dù ad được hiển thị rồi đóng,
     *   hoặc bị chặn bởi luật/VIP/SacredZone/chưa nạp xong. Người dùng không bao giờ bị chờ.
     */
    fun showInterstitial(activity: Activity, onAdDismissed: () -> Unit)

    /**
     * Sau khi lưu kỷ niệm: thử rewarded interstitial `rwi_default` trước; chưa sẵn sàng hoặc luật từ chối thì tới
     * interstitial `full_default`. Một lượt chỉ một quảng cáo toàn màn hình. [onDone] luôn được gọi đúng một lần.
     */
    fun showAfterMemorySaved(onDone: () -> Unit = {})

    /**
     * Rewarded do người dùng tự bấm (`gift_adfree`): xem xong thì tắt quảng cáo theo `rewardedAdFreeHours` (mặc định 24 giờ).
     * [onResult] luôn được gọi đúng một lần; true khi đã nhận thưởng.
     */
    fun showRewardedAdFree(onResult: (granted: Boolean) -> Unit)

    /** Đăng ký lắng nghe Application Lifecycle để phát App Open Ad (full_resume) khi quay lại app */
    fun registerAppOpenAdLifecycle(application: Application)

    /**
     * Bật/tắt chế độ chặn App Open Ad.
     * Phải gọi [setAppOpenAdSuppressed](true) khi mở Paywall, Splash, Permission dialog.
     * Gọi lại [setAppOpenAdSuppressed](false) khi đóng các màn hình đó.
     */
    fun setAppOpenAdSuppressed(isSuppressed: Boolean)

    /** Đánh dấu user đang ở vùng cảm xúc thiêng liêng (tắt toàn bộ quảng cáo). */
    fun enterSacredZone(zone: SacredZone) {}

    /** Rời khỏi vùng cảm xúc thiêng liêng. */
    fun exitSacredZone(zone: SacredZone) {}

    /** Đánh dấu hôm nay là ngày kỷ niệm/sinh nhật trọng đại (tắt quảng cáo cả ngày). */
    fun setCelebrationDay(isCelebrationDay: Boolean) {}

    /** Trả true nếu đang trong bất kỳ SacredZone hoặc ngày kỷ niệm nào. */
    fun isInSacredZone(): Boolean = false
}
