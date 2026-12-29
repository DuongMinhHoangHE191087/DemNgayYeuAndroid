package com.example.shared.widget

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class WidgetThemePreset(
    val id: String,
    val titleVi: String,
    val titleEn: String,
    val bgStartHex: String,
    val bgMidHex: String,
    val bgEndHex: String,
    val primaryTextHex: String,
    val secondaryTextHex: String,
    val accentHex: String,
    val defaultFrameId: String,
    val isDark: Boolean,
) {
    BLUSH_BLOOM(
        id = "blush_bloom",
        titleVi = "Hoa Anh Đào",
        titleEn = "Blush Bloom",
        bgStartHex = "#FFF8FA",
        bgMidHex = "#FFEAF1",
        bgEndHex = "#FFDCE8",
        primaryTextHex = "#240619",
        secondaryTextHex = "#632948",
        accentHex = "#E91E63",
        defaultFrameId = "heart_corners",
        isDark = false,
    ),
    POLAROID_MEMORY(
        id = "polaroid_memory",
        titleVi = "Ảnh Polaroid",
        titleEn = "Polaroid Snap",
        bgStartHex = "#FFFDF9",
        bgMidHex = "#FFF7EE",
        bgEndHex = "#FCEEE4",
        primaryTextHex = "#2A1520",
        secondaryTextHex = "#6E4456",
        accentHex = "#D81B60",
        defaultFrameId = "polaroid",
        isDark = false,
    ),
    MIDNIGHT_NEON(
        id = "midnight_neon",
        titleVi = "Đêm Neon",
        titleEn = "Midnight Neon",
        bgStartHex = "#1A0D24",
        bgMidHex = "#291237",
        bgEndHex = "#3A1648",
        primaryTextHex = "#FFF3F8",
        secondaryTextHex = "#F7BDD6",
        accentHex = "#FF4FA3",
        defaultFrameId = "neon_glow",
        isDark = true,
    ),
    VINTAGE_LETTER(
        id = "vintage_letter",
        titleVi = "Thư Tay Cổ Điển",
        titleEn = "Vintage Letter",
        bgStartHex = "#FDF6E9",
        bgMidHex = "#F9EBD4",
        bgEndHex = "#F2DEC0",
        primaryTextHex = "#3B2214",
        secondaryTextHex = "#7A523B",
        accentHex = "#B84A39",
        defaultFrameId = "stamp_postage",
        isDark = false,
    ),
    GLASS_AURORA(
        id = "glass_aurora",
        titleVi = "Kính Cực Quang",
        titleEn = "Glass Aurora",
        bgStartHex = "#F3F0FF",
        bgMidHex = "#FCE7F3",
        bgEndHex = "#E0F2FE",
        primaryTextHex = "#1E1438",
        secondaryTextHex = "#5A4178",
        accentHex = "#9333EA",
        defaultFrameId = "dashed_stitch",
        isDark = false,
    ),
    ROSE_GOLD_LUXE(
        id = "rose_gold_luxe",
        titleVi = "Vàng Hồng Sang",
        titleEn = "Rose Gold Luxe",
        bgStartHex = "#FFF9F5",
        bgMidHex = "#FBE9E7",
        bgEndHex = "#F5D5CE",
        primaryTextHex = "#331218",
        secondaryTextHex = "#733D47",
        accentHex = "#C48A69",
        defaultFrameId = "double_gold",
        isDark = false,
    ),
    BOTANICAL_SPRING(
        id = "botanical_spring",
        titleVi = "Vườn Xuân",
        titleEn = "Botanical Spring",
        bgStartHex = "#F4FBF6",
        bgMidHex = "#E6F6EC",
        bgEndHex = "#FCEEF2",
        primaryTextHex = "#143023",
        secondaryTextHex = "#3F6B55",
        accentHex = "#2E8B57",
        defaultFrameId = "heart_corners",
        isDark = false,
    ),
    SUNSET_GLOW(
        id = "sunset_glow",
        titleVi = "Hoàng Hôn Ấm",
        titleEn = "Sunset Glow",
        bgStartHex = "#FFF3E6",
        bgMidHex = "#FFE0D6",
        bgEndHex = "#FFC9DE",
        primaryTextHex = "#38121E",
        secondaryTextHex = "#7A344B",
        accentHex = "#F4511E",
        defaultFrameId = "double_gold",
        isDark = false,
    );

    companion object {
        fun fromId(id: String?): WidgetThemePreset =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: BLUSH_BLOOM
    }
}

@Serializable
enum class WidgetFrameStyle(
    val id: String,
    val titleVi: String,
    val titleEn: String,
) {
    NONE("none", "Không khung", "Minimal"),
    DOUBLE_GOLD("double_gold", "Viền Vàng Đôi", "Double Gold"),
    POLAROID("polaroid", "Khung Polaroid", "Polaroid"),
    NEON_GLOW("neon_glow", "Viền Phát Sáng", "Neon Glow"),
    DASHED_STITCH("dashed_stitch", "Chỉ Khâu Tay", "Stitched"),
    HEART_CORNERS("heart_corners", "Góc Trái Tim", "Heart Corners"),
    STAMP_POSTAGE("stamp_postage", "Tem Thư Yêu", "Love Stamp");

    companion object {
        fun fromId(id: String?): WidgetFrameStyle =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: HEART_CORNERS
    }
}

@Serializable
enum class WidgetFontStyle(
    val titleVi: String,
    val titleEn: String,
) {
    EDITORIAL_SERIF("Thanh lịch", "Editorial"),
    HANDWRITTEN("Viết tay", "Handwritten"),
    MODERN_SANS("Hiện đại", "Modern"),
}

@Serializable
enum class WidgetQuickActionId(
    val actionKey: String,
    val labelVi: String,
    val labelEn: String,
    val emoji: String,
) {
    HOME("home", "Trang chủ", "Home", "💕"),
    ADD_MEMORY("add_memory", "Lưu ảnh", "Memory", "📸"),
    GIFTS("gifts", "Quà & AI", "Gifts", "🎁"),
    BOARD("board", "Bảng đôi", "Board", "🎨"),
    CALENDAR("calendar", "Lịch hẹn", "Calendar", "📅");

    companion object {
        val DEFAULT_DOCK: List<WidgetQuickActionId> = listOf(ADD_MEMORY, GIFTS, BOARD, CALENDAR)
    }
}

@Serializable
data class CoupleWidgetConfig(
    val version: Int = CURRENT_VERSION,
    val themeId: String = WidgetThemePreset.BLUSH_BLOOM.id,
    val frameId: String = WidgetFrameStyle.HEART_CORNERS.id,
    val fontStyle: WidgetFontStyle = WidgetFontStyle.EDITORIAL_SERIF,
    val customAccentHex: String? = null,
    val cornerRadiusDp: Int = 22,
    val backgroundOpacity: Float = 0.96f,
    val customNote: String = "",
    val showCoupleNames: Boolean = true,
    val showStartDate: Boolean = true,
    val showNextMilestone: Boolean = true,
    val showQuickActions: Boolean = true,
    val fallbackToLoveDaysOnExpiry: Boolean = true,
    val quickActions: List<WidgetQuickActionId> = WidgetQuickActionId.DEFAULT_DOCK,
) {
    fun resolvedTheme(): WidgetThemePreset = WidgetThemePreset.fromId(themeId)
    fun resolvedFrame(): WidgetFrameStyle = WidgetFrameStyle.fromId(frameId)
    fun resolvedAccentHex(): String =
        customAccentHex?.takeIf { HEX_COLOR_REGEX.matches(it) } ?: resolvedTheme().accentHex

    fun sanitized(): CoupleWidgetConfig {
        val theme = WidgetThemePreset.fromId(themeId)
        val frame = WidgetFrameStyle.fromId(frameId)
        val cleanAccent = customAccentHex?.trim()?.uppercase()?.takeIf { HEX_COLOR_REGEX.matches(it) }
        val cleanNote = customNote
            .replace('\n', ' ')
            .replace('\r', ' ')
            .trim()
            .take(MAX_NOTE_LENGTH)
        val cleanActions = quickActions.distinct().take(MAX_QUICK_ACTIONS).ifEmpty {
            WidgetQuickActionId.DEFAULT_DOCK
        }
        return copy(
            version = CURRENT_VERSION,
            themeId = theme.id,
            frameId = frame.id,
            customAccentHex = cleanAccent,
            cornerRadiusDp = cornerRadiusDp.coerceIn(MIN_CORNER_DP, MAX_CORNER_DP),
            backgroundOpacity = backgroundOpacity.coerceIn(MIN_OPACITY, MAX_OPACITY),
            customNote = cleanNote,
            quickActions = cleanActions,
        )
    }

    companion object {
        const val CURRENT_VERSION: Int = 1
        const val MIN_CORNER_DP: Int = 12
        const val MAX_CORNER_DP: Int = 32
        const val MIN_OPACITY: Float = 0.65f
        const val MAX_OPACITY: Float = 1.0f
        const val MAX_NOTE_LENGTH: Int = 80
        const val MAX_QUICK_ACTIONS: Int = 4
        private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

        val CURATED_ACCENT_HEXES: List<String> = listOf(
            "#E91E63",
            "#FF4081",
            "#C48A69",
            "#9333EA",
            "#F4511E",
            "#2E8B57",
        )
    }
}

object CoupleWidgetConfigJson {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        isLenient = true
    }

    fun encode(config: CoupleWidgetConfig): String =
        json.encodeToString(CoupleWidgetConfig.serializer(), config.sanitized())

    fun decodeOrNull(raw: String): CoupleWidgetConfig? =
        if (raw.isBlank()) null else runCatching {
            json.decodeFromString(CoupleWidgetConfig.serializer(), raw).sanitized()
        }.getOrNull()

    fun decodeOrDefault(raw: String): CoupleWidgetConfig =
        decodeOrNull(raw) ?: CoupleWidgetConfig()
}
