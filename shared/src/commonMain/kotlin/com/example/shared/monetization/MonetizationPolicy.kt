package com.example.shared.monetization

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ProPlanBillingKind {
    SUBSCRIPTION_MONTHLY,
    SUBSCRIPTION_YEARLY,
    ONE_TIME_LIFETIME,
}

@Serializable
data class ProPlanSpec(
    val sku: String,
    val billingKind: ProPlanBillingKind,
    val titleVi: String,
    val titleEn: String,
    val badgeVi: String,
    val badgeEn: String,
    val freeTrialDays: Int = 0,
    val isRecommended: Boolean = false,
    val referencePriceVnd: Long = 0L,
    val referencePriceUsd: String = "",
    val savingsPercent: Int = 0,
    val taglineVi: String = "",
    val taglineEn: String = "",
)

/**
 * Single cross-platform source of truth for Pro SKUs and free starter quotas.
 * SKU constants MUST match Android `VipProductIds` and iOS `InLove.storekit`.
 */
object ProTierCatalog {
    const val MONTHLY = "vip_monthly"
    const val YEARLY = "vip_yearly"
    const val LIFETIME = "vip_lifetime"

    val ALL_SKUS: Set<String> = setOf(MONTHLY, YEARLY, LIFETIME)

    const val FREE_AI_GENERATIONS_PER_MONTH = 2
    const val FREE_SECRET_NOTES_LIMIT = 5
    const val VIP_AI_GENERATIONS_PER_MONTH = 60

    val PLANS: List<ProPlanSpec> = listOf(
        ProPlanSpec(
            sku = MONTHLY,
            billingKind = ProPlanBillingKind.SUBSCRIPTION_MONTHLY,
            titleVi = "InLove Pro Tháng",
            titleEn = "InLove Pro Monthly",
            badgeVi = "Linh hoạt",
            badgeEn = "Flexible",
            freeTrialDays = 0,
            isRecommended = false,
            referencePriceVnd = 39_000L,
            referencePriceUsd = "2.99",
            savingsPercent = 0,
            taglineVi = "Trải nghiệm linh hoạt theo tháng",
            taglineEn = "Flexible month-to-month",
        ),
        ProPlanSpec(
            sku = YEARLY,
            billingKind = ProPlanBillingKind.SUBSCRIPTION_YEARLY,
            titleVi = "InLove Pro Năm",
            titleEn = "InLove Pro Yearly",
            badgeVi = "Tiết kiệm nhất · 3 ngày miễn phí",
            badgeEn = "Best Value · 3-Day Free Trial",
            freeTrialDays = 3,
            isRecommended = true,
            referencePriceVnd = 199_000L,
            referencePriceUsd = "17.99",
            savingsPercent = 57,
            taglineVi = "Tiết kiệm 57% · Dùng thử 3 ngày miễn phí",
            taglineEn = "Save 57% · 3-day free trial",
        ),
        ProPlanSpec(
            sku = LIFETIME,
            billingKind = ProPlanBillingKind.ONE_TIME_LIFETIME,
            titleVi = "InLove Pro Trọn Đời",
            titleEn = "InLove Pro Lifetime",
            badgeVi = "Mua một lần, dùng trọn đời",
            badgeEn = "One-Time Unlock",
            freeTrialDays = 0,
            isRecommended = false,
            referencePriceVnd = 399_000L,
            referencePriceUsd = "39.99",
            savingsPercent = 0,
            taglineVi = "Thanh toán một lần · Gắn bó trọn đời",
            taglineEn = "One-time unlock · Forever yours",
        ),
    )

    fun isVipSku(productId: String): Boolean = productId in ALL_SKUS

    fun planFor(sku: String): ProPlanSpec? = PLANS.firstOrNull { it.sku == sku }
}

@Serializable
enum class ProFeature(
    val titleVi: String,
    val titleEn: String,
    val descriptionVi: String,
    val descriptionEn: String,
) {
    AD_FREE(
        titleVi = "Không quảng cáo",
        titleEn = "Ad-Free Space",
        descriptionVi = "Giữ không gian hai bạn luôn riêng tư, liền mạch",
        descriptionEn = "Zero banners or interruptions across every tab",
    ),
    AI_GIFT_CONCIERGE_UNLIMITED(
        titleVi = "Trợ lý quà tặng & lời chúc",
        titleEn = "Gift & Love-Note Advisor",
        descriptionVi = "Chọn quà theo hồ sơ, lọc dị ứng (tối đa 60 lượt/tháng)",
        descriptionEn = "Dossier-matched picks & allergy filters (up to 60/month)",
    ),
    DEEP_PARTNER_DOSSIER_UNLIMITED(
        titleVi = "Hồ sơ người thương chuyên sâu",
        titleEn = "Unlimited Partner Dossier",
        descriptionVi = "Lưu không giới hạn ghi chú bí mật, số đo và mùi hương",
        descriptionEn = "Save unlimited secret hints, sizes, scents & gift history",
    ),
    EARLY_14D_30D_REMINDERS(
        titleVi = "Nhắc hẹn sớm 14–30 ngày",
        titleEn = "14–30 Day Early Alerts",
        descriptionVi = "Báo trước 30 và 14 ngày để đặt bàn, chuẩn bị quà riêng",
        descriptionEn = "Alerts 30 and 14 days ahead to book dining or custom gifts",
    ),
    MONTHIVERSARY_CADENCE(
        titleVi = "Kỷ niệm tròn tháng & mốc đẹp",
        titleEn = "Monthly & Special Milestones",
        descriptionVi = "Tự động báo tròn tháng cùng mốc 520, 1.314 ngày",
        descriptionEn = "Automatic monthly anniversaries plus 520 & 1,314 days",
    ),
    PREMIUM_WALLPAPERS_AND_WIDGETS(
        titleVi = "Hình nền đôi & Widget cao cấp",
        titleEn = "Curated Themes & Widgets",
        descriptionVi = "Mở bộ hình nền độc quyền và widget đếm ngày trên màn hình chính",
        descriptionEn = "Unlock couple themes and home-screen day counters",
    ),
    ;

    fun isUnlocked(isVip: Boolean, currentUsageCount: Int = 0): Boolean {
        if (isVip) return true
        return when (this) {
            AI_GIFT_CONCIERGE_UNLIMITED -> currentUsageCount < ProTierCatalog.FREE_AI_GENERATIONS_PER_MONTH
            DEEP_PARTNER_DOSSIER_UNLIMITED -> currentUsageCount < ProTierCatalog.FREE_SECRET_NOTES_LIMIT
            AD_FREE,
            EARLY_14D_30D_REMINDERS,
            MONTHIVERSARY_CADENCE,
            PREMIUM_WALLPAPERS_AND_WIDGETS -> false
        }
    }
}

@Serializable
enum class SacredZone {
    ONBOARDING,
    PAYWALL,
    PIN_LOCK,
    MILESTONE_CELEBRATION_DAY,
    MEMORY_CAPTURE_FLOW,
    PAIRING_ACCEPT_FLOW,
    COUPLE_BOARD,
}

@Serializable
enum class AdPlacementType {
    BANNER,
    INTERSTITIAL,
    APP_OPEN,
}

/** The eight ad slots of the shared contract; the wire names are the `format` values of `adScenario`. */
@Serializable
enum class AdFormat {
    @SerialName("banner") BANNER,
    @SerialName("banner_collapsible") BANNER_COLLAPSIBLE,
    @SerialName("rect") RECT,
    @SerialName("native") NATIVE,
    @SerialName("interstitial") INTERSTITIAL,
    @SerialName("rewarded") REWARDED,
    @SerialName("rewarded_interstitial") REWARDED_INTERSTITIAL,
    @SerialName("app_open") APP_OPEN;

    /** Interstitial, rewarded interstitial and app open take over the screen and share one cooldown and one session cap. */
    val forcesFullScreen: Boolean
        get() = this == INTERSTITIAL || this == REWARDED_INTERSTITIAL || this == APP_OPEN

    val wire: String
        get() = name.lowercase()

    companion object {
        fun fromWire(value: String): AdFormat? = entries.firstOrNull { it.wire == value }
    }
}

@Serializable
enum class AdBlockReason {
    VIP_USER,
    NO_CONSENT,
    SACRED_ZONE,
    WARMUP_ACTIVE,
    COOLDOWN_ACTIVE,
    SESSION_CAP_REACHED,
    REMOTE_DISABLED,
    REWARDED_AD_FREE_ACTIVE,
    NO_AD_UNIT,
    PLACEMENT_DISABLED,
    PLACEMENT_LIMIT,
    RATE_SKIPPED,
}

/** What the app knows about one placement so far; the rules read it, the app keeps it. */
data class AdPlacementUsage(
    val lastShownAtMs: Long = 0L,
    val shownThisSession: Int = 0,
    val shownToday: Int = 0,
    /** 1-based count of this opportunity; "every N" shows an ad at the Nth. */
    val opportunityIndex: Int = 1,
)

/** One chance to show an ad. [rateRoll] is 0..99 and is drawn once per opportunity by the caller. */
data class AdSlotRequest(
    val format: AdFormat,
    val placement: String,
    val hasAdUnit: Boolean,
    /** Rewarded only: the user tapped a button to get the reward. Pro and the shared cooldown do not apply. */
    val userInitiated: Boolean = false,
    val rateRoll: Int = 0,
    val usage: AdPlacementUsage = AdPlacementUsage(),
    val skipsWarmup: Boolean = false,
)

@Serializable
data class AdSessionState(
    val isVip: Boolean = false,
    val hasConsent: Boolean = false,
    val activeSacredZones: Set<SacredZone> = emptySet(),
    val sessionStartedAtMs: Long = 0L,
    val lastInterstitialShownAtMs: Long = 0L,
    val interstitialsShownThisSession: Int = 0,
    val isCelebrationDay: Boolean = false,
    val rewardedAdFreeUntilMs: Long = 0L,
)

@Serializable
data class AdDecision(
    val allowed: Boolean,
    val blockReason: AdBlockReason? = null,
)

@Serializable
enum class UpsellTrigger {
    AI_QUOTA_REACHED,
    SECRET_NOTES_LIMIT,
    EARLY_REMINDER_14D_30D,
    MONTHIVERSARY_CADENCE,
    WIDGET_OR_WALLPAPER_LOCKED,
    POST_MILESTONE_CELEBRATION,
}

@Serializable
data class SoftPaywallPrompt(
    val trigger: UpsellTrigger,
    val feature: ProFeature,
    val titleVi: String,
    val titleEn: String,
    val messageVi: String,
    val messageEn: String,
    val ctaVi: String,
    val ctaEn: String,
    val recommendedSku: String,
)

/**
 * Win-win monetization rules:
 * - Zero ads for VIP users, missing UMP consent, celebration days, or any SacredZone.
 * - Enforces 60s warmup, 120s interstitial cooldown, and max 3 interstitials/session.
 * - Contextual non-intrusive soft-paywall prompts tied to genuine user intent.
 */
object AdPlacementPolicy {
    const val SESSION_WARMUP_MS: Long = 60_000L
    const val INTERSTITIAL_COOLDOWN_MS: Long = 120_000L
    const val MAX_INTERSTITIALS_PER_SESSION: Int = 3

    fun isInSacredZone(state: AdSessionState): Boolean =
        state.isCelebrationDay || state.activeSacredZones.isNotEmpty()

    fun evaluate(type: AdPlacementType, state: AdSessionState, nowMs: Long): AdDecision =
        evaluate(type, state, nowMs, RemoteAdPolicyConfig(), isAndroid = true)

    fun evaluate(
        type: AdPlacementType,
        state: AdSessionState,
        nowMs: Long,
        remoteConfig: RemoteAdPolicyConfig,
        isAndroid: Boolean = true,
    ): AdDecision {
        val format = when (type) {
            AdPlacementType.BANNER -> AdFormat.BANNER
            AdPlacementType.INTERSTITIAL -> AdFormat.INTERSTITIAL
            AdPlacementType.APP_OPEN -> AdFormat.APP_OPEN
        }
        return evaluateSlot(AdSlotRequest(format, format.wire, hasAdUnit = true), state, nowMs, remoteConfig, isAndroid = isAndroid)
    }

    /**
     * The eight-slot display rule (contract section 2). Every condition must hold; the first one that fails is the reason.
     * Sacred zones and celebration days block every format, including a rewarded ad the user asked for.
     */
    fun evaluateSlot(
        request: AdSlotRequest,
        state: AdSessionState,
        nowMs: Long,
        remoteConfig: RemoteAdPolicyConfig,
        scenario: RemoteAdScenario = RemoteAdScenario(),
        isAndroid: Boolean = true,
    ): AdDecision {
        val cfg = remoteConfig.clamped()
        val format = request.format
        val userInitiated = format == AdFormat.REWARDED && request.userInitiated
        fun block(reason: AdBlockReason) = AdDecision(allowed = false, blockReason = reason)

        if (state.isVip && !userInitiated) return block(AdBlockReason.VIP_USER)
        if (!state.hasConsent) return block(AdBlockReason.NO_CONSENT)
        if (!cfg.isPlatformEnabled(isAndroid)) return block(AdBlockReason.REMOTE_DISABLED)
        if (!request.hasAdUnit) return block(AdBlockReason.NO_AD_UNIT)
        if (!cfg.isFormatEnabled(format)) return block(AdBlockReason.REMOTE_DISABLED)
        val entry = scenario.forPlacement(request.placement, format)
        if (entry != null && !entry.enabled) return block(AdBlockReason.PLACEMENT_DISABLED)
        val adFree = state.rewardedAdFreeUntilMs > 0L && nowMs > 0L && nowMs < state.rewardedAdFreeUntilMs
        if (adFree && !userInitiated) return block(AdBlockReason.REWARDED_AD_FREE_ACTIVE)
        if (isInSacredZone(state)) return block(AdBlockReason.SACRED_ZONE)

        if (format.forcesFullScreen) {
            if (!request.skipsWarmup && nowMs - state.sessionStartedAtMs < cfg.sessionWarmupMs) {
                return block(AdBlockReason.WARMUP_ACTIVE)
            }
            if (state.interstitialsShownThisSession >= cfg.maxInterstitialsPerSession) {
                return block(AdBlockReason.SESSION_CAP_REACHED)
            }
            if (state.lastInterstitialShownAtMs > 0L && nowMs - state.lastInterstitialShownAtMs < cfg.interstitialCooldownMs) {
                return block(AdBlockReason.COOLDOWN_ACTIVE)
            }
        }

        if (entry != null) {
            val usage = request.usage
            val coolingDown = entry.cooldownSec > 0 && usage.lastShownAtMs > 0L &&
                nowMs - usage.lastShownAtMs < entry.cooldownSec * 1_000L
            val sessionFull = entry.sessionCap > 0 && usage.shownThisSession >= entry.sessionCap
            val dayFull = entry.dailyCap > 0 && usage.shownToday >= entry.dailyCap
            val notNth = format.forcesFullScreen && (entry.everyN ?: 1) > 1 && usage.opportunityIndex % (entry.everyN ?: 1) != 0
            if (coolingDown || sessionFull || dayFull || notNth) return block(AdBlockReason.PLACEMENT_LIMIT)
            if (entry.showRatePct < 100 && request.rateRoll >= entry.showRatePct) return block(AdBlockReason.RATE_SKIPPED)
        }
        return AdDecision(allowed = true, blockReason = null)
    }

    /** One full-screen ad per turn: a ready rewarded interstitial first, otherwise the interstitial, otherwise none. */
    fun chooseFullScreen(rewardedInterstitial: AdDecision, rwiReady: Boolean, interstitial: AdDecision): AdFormat? = when {
        rewardedInterstitial.allowed && rwiReady -> AdFormat.REWARDED_INTERSTITIAL
        interstitial.allowed -> AdFormat.INTERSTITIAL
        else -> null
    }

    fun canShowBanner(state: AdSessionState, nowMs: Long = 0L): Boolean =
        evaluate(AdPlacementType.BANNER, state, nowMs).allowed

    fun canShowInterstitial(state: AdSessionState, nowMs: Long, remoteConfig: RemoteAdPolicyConfig = RemoteAdPolicyConfig()): Boolean =
        evaluate(AdPlacementType.INTERSTITIAL, state, nowMs, remoteConfig).allowed

    fun canShowAppOpen(state: AdSessionState, nowMs: Long, remoteConfig: RemoteAdPolicyConfig = RemoteAdPolicyConfig()): Boolean =
        evaluate(AdPlacementType.APP_OPEN, state, nowMs, remoteConfig).allowed

    /** Records any full-screen ad (interstitial, rewarded interstitial, app open) against the shared cooldown and cap. */
    fun recordFullScreenShown(state: AdSessionState, shownAtMs: Long): AdSessionState =
        state.copy(
            lastInterstitialShownAtMs = shownAtMs,
            interstitialsShownThisSession = state.interstitialsShownThisSession + 1,
        )

    fun recordInterstitialShown(state: AdSessionState, shownAtMs: Long): AdSessionState =
        recordFullScreenShown(state, shownAtMs)

    fun softPaywallUpsell(
        trigger: UpsellTrigger,
        isVip: Boolean,
        currentCount: Int = 0,
    ): SoftPaywallPrompt? {
        if (isVip) return null
        return when (trigger) {
            UpsellTrigger.AI_QUOTA_REACHED -> {
                if (currentCount < ProTierCatalog.FREE_AI_GENERATIONS_PER_MONTH) return null
                SoftPaywallPrompt(
                    trigger = trigger,
                    feature = ProFeature.AI_GIFT_CONCIERGE_UNLIMITED,
                    titleVi = "Đã dùng ${ProTierCatalog.FREE_AI_GENERATIONS_PER_MONTH} lượt gợi ý AI tháng này",
                    titleEn = "Used ${ProTierCatalog.FREE_AI_GENERATIONS_PER_MONTH} AI concierge runs this month",
                    messageVi = "Nâng cấp InLove Pro để dùng tới ${ProTierCatalog.VIP_AI_GENERATIONS_PER_MONTH} lượt gợi ý mỗi tháng, kèm 3 ngày dùng thử miễn phí gói năm",
                    messageEn = "Upgrade to InLove Pro for up to ${ProTierCatalog.VIP_AI_GENERATIONS_PER_MONTH} monthly concierge runs, starting with a 3-day free yearly trial",
                    ctaVi = "Dùng thử Pro 3 ngày",
                    ctaEn = "Start 3-day Pro trial",
                    recommendedSku = ProTierCatalog.YEARLY,
                )
            }
            UpsellTrigger.SECRET_NOTES_LIMIT -> {
                if (currentCount < ProTierCatalog.FREE_SECRET_NOTES_LIMIT) return null
                SoftPaywallPrompt(
                    trigger = trigger,
                    feature = ProFeature.DEEP_PARTNER_DOSSIER_UNLIMITED,
                    titleVi = "Đã lưu tối đa ${ProTierCatalog.FREE_SECRET_NOTES_LIMIT} ghi chú bí mật",
                    titleEn = "Saved ${ProTierCatalog.FREE_SECRET_NOTES_LIMIT} secret surprise notes",
                    messageVi = "Gói miễn phí lưu tối đa ${ProTierCatalog.FREE_SECRET_NOTES_LIMIT} ghi chú. Nâng cấp InLove Pro để lưu thêm không giới hạn",
                    messageEn = "Free accounts store up to ${ProTierCatalog.FREE_SECRET_NOTES_LIMIT} notes. Upgrade to InLove Pro for unlimited notes",
                    ctaVi = "Xem gói InLove Pro",
                    ctaEn = "View InLove Pro",
                    recommendedSku = ProTierCatalog.YEARLY,
                )
            }
            UpsellTrigger.EARLY_REMINDER_14D_30D -> SoftPaywallPrompt(
                trigger = trigger,
                feature = ProFeature.EARLY_14D_30D_REMINDERS,
                titleVi = "Nhắc sớm 14–30 ngày trước dịp lớn",
                titleEn = "Early 14–30 day reminders",
                messageVi = "Đặt bàn và chuẩn bị quà làm riêng trước cao điểm lễ với lịch nhắc sớm Pro",
                messageEn = "Book dining and custom gifts ahead of peak dates with Pro early alerts",
                ctaVi = "Bật nhắc sớm với Pro",
                ctaEn = "Enable with Pro",
                recommendedSku = ProTierCatalog.YEARLY,
            )
            UpsellTrigger.MONTHIVERSARY_CADENCE -> SoftPaywallPrompt(
                trigger = trigger,
                feature = ProFeature.MONTHIVERSARY_CADENCE,
                titleVi = "Nhắc kỷ niệm tròn tháng tự động",
                titleEn = "Monthly monthiversary reminders",
                messageVi = "Theo dõi từng mốc tròn tháng cùng các cột mốc 520 và 1314 ngày với InLove Pro",
                messageEn = "Celebrate every month together plus 520 and 1314 day milestones with Pro",
                ctaVi = "Xem gói InLove Pro",
                ctaEn = "View InLove Pro",
                recommendedSku = ProTierCatalog.YEARLY,
            )
            UpsellTrigger.WIDGET_OR_WALLPAPER_LOCKED -> SoftPaywallPrompt(
                trigger = trigger,
                feature = ProFeature.PREMIUM_WALLPAPERS_AND_WIDGETS,
                titleVi = "Giao diện và widget InLove Pro",
                titleEn = "InLove Pro themes and widgets",
                messageVi = "Đưa bộ đếm ngày yêu ra màn hình chính cùng bộ hình nền riêng và không quảng cáo",
                messageEn = "Put your love counter on the home screen with curated themes and no ads",
                ctaVi = "Xem gói InLove Pro",
                ctaEn = "View InLove Pro",
                recommendedSku = ProTierCatalog.YEARLY,
            )
            UpsellTrigger.POST_MILESTONE_CELEBRATION -> SoftPaywallPrompt(
                trigger = trigger,
                feature = ProFeature.AD_FREE,
                titleVi = "Không gian hai bạn không quảng cáo",
                titleEn = "Keep your couple space ad-free",
                messageVi = "Loại bỏ toàn bộ quảng cáo và lưu giữ kỷ niệm trọn vẹn với InLove Pro",
                messageEn = "Remove all ads and keep every milestone uninterrupted with InLove Pro",
                ctaVi = "Xem gói InLove Pro",
                ctaEn = "View InLove Pro",
                recommendedSku = ProTierCatalog.LIFETIME,
            )
        }
    }
}
