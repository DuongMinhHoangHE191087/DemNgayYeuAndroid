@file:Suppress("FunctionName")
package com.example.ui.screens.gift

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shared.catalog.BudgetTier
import com.example.shared.catalog.MilestoneGuideItem
import com.example.shared.catalog.ScoredCoupleItem
import com.example.shared.catalog.ScoredDiningSpot
import com.example.shared.catalog.ScoredGiftCombo
import com.example.shared.catalog.ScoredOutingTrend
import com.example.shared.catalog.SubtletyLevel
import com.example.shared.dossier.PartnerDossier
import com.example.ui.components.SecondaryButton
import com.example.ui.designsystem.InLoveBorders
import com.example.ui.designsystem.InLoveChoiceChip
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveRadii
import com.example.ui.designsystem.InLoveSurfaceCard
import com.example.ui.designsystem.InLoveTextField
import com.example.ui.designsystem.InLoveTypography
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.Primary
import com.example.ui.theme.TextDarkPlum
import com.example.ui.theme.TextSubtlePlum
import com.example.ui.viewmodel.controllers.CatalogCategoryTab
import com.example.ui.viewmodel.controllers.DynamicCatalogController

/**
 * Dynamic Love Catalog Discovery Section embedded in GiftScreen.
 * Provides market switching, category tabs, flower companion selector,
 * budget filtering, and AI-scored romance recommendations.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoveCatalogDiscoverySection(
    controller: DynamicCatalogController,
    dossier: PartnerDossier = PartnerDossier(),
    isEnglish: Boolean = false,
    onOpenCustomItemDialog: () -> Unit = {},
    onSaveToReminders: ((title: String, notes: String) -> Unit)? = null,
    onShareIdea: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val selectedMarket by controller.selectedMarket.collectAsState()
    val mergedCatalog by controller.mergedCatalog.collectAsState()
    val selectedTab by controller.selectedTab.collectAsState()
    val flowerFilter by controller.flowerPairingFilter.collectAsState()
    val searchQuery by controller.searchQuery.collectAsState()
    val selectedBudgetTier by controller.selectedBudgetTier.collectAsState()
    val selectedSubtlety by controller.selectedSubtlety.collectAsState()

    val markets = listOf(
        "VN" to if (isEnglish) "Vietnam" else "Việt Nam",
        "GLOBAL" to if (isEnglish) "Global" else "Quốc tế",
        "KR" to if (isEnglish) "Korea" else "Hàn Quốc",
        "JP" to if (isEnglish) "Japan" else "Nhật Bản",
    )

    val categoryTabs = listOf(
        CatalogCategoryTab.COMBOS to (if (isEnglish) "Combos & Flowers" else "Combo quà & Hoa"),
        CatalogCategoryTab.COUPLE_ITEMS to (if (isEnglish) "Couple Items" else "Đồ đôi"),
        CatalogCategoryTab.DINING to (if (isEnglish) "Dining & Spots" else "Quán ăn & Món"),
        CatalogCategoryTab.OUTINGS to (if (isEnglish) "Date Trends" else "Xu hướng hẹn hò"),
        CatalogCategoryTab.MILESTONES to (if (isEnglish) "Milestones" else "Cột mốc"),
    )

    val flowerTypes = listOf(
        null to (if (isEnglish) "All Flowers" else "Tất cả hoa"),
        "pastel_rose" to (if (isEnglish) "Pastel Roses" else "Hoa hồng pastel"),
        "tulip" to (if (isEnglish) "Tulips" else "Hoa tulip"),
        "sunflower" to (if (isEnglish) "Sunflowers" else "Hoa hướng dương"),
        "babys_breath" to (if (isEnglish) "Baby's Breath" else "Hoa baby"),
        "peony" to (if (isEnglish) "Peonies" else "Hoa mẫu đơn"),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("love_catalog_discovery_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Section Header with Title & "+ Thêm gợi ý riêng" button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.CardGiftcard,
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = if (isEnglish) "Love Discovery Catalog" else "Khám phá gợi ý & Trào lưu",
                    style = InLoveTypography.SectionHeader,
                )
            }

            SecondaryButton(
                text = if (isEnglish) "Add Custom" else "Thêm gợi ý riêng",
                icon = Icons.Filled.Add,
                onClick = onOpenCustomItemDialog,
                modifier = Modifier.heightIn(min = MinTouchBox),
                testTag = "btn_add_custom_catalog_item",
            )
        }

        // Market Switcher Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            markets.forEach { (code, label) ->
                InLoveChoiceChip(
                    label = label,
                    selected = selectedMarket == code,
                    onClick = { controller.selectMarket(code) },
                    testTag = "chip_market_$code",
                )
            }
        }

        // Category Tabs
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            categoryTabs.forEach { (tab, label) ->
                InLoveChoiceChip(
                    label = label,
                    selected = selectedTab == tab,
                    onClick = { controller.selectTab(tab) },
                    testTag = "chip_tab_${tab.name}",
                )
            }
        }

        // Category-Specific Filter: Flower Companion Selector ("Tặng hoa kèm gì?")
        if (selectedTab == CatalogCategoryTab.COMBOS) {
            Text(
                text = if (isEnglish) "Pair Flowers with a Gift:" else "Tặng hoa kèm gì?",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = Primary,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                flowerTypes.forEach { (typeId, label) ->
                    InLoveChoiceChip(
                        label = label,
                        icon = Icons.Filled.LocalFlorist,
                        selected = flowerFilter == typeId,
                        onClick = { controller.selectFlowerFilter(typeId) },
                        testTag = "chip_flower_${typeId ?: "all"}",
                    )
                }
            }
        }

        // Category-Specific Filter: Subtlety Level for Couple Items
        if (selectedTab == CatalogCategoryTab.COUPLE_ITEMS) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val subtletyOptions = listOf(
                    null to (if (isEnglish) "All Styles" else "Tất cả phong cách"),
                    SubtletyLevel.SUBTLE_EVERYDAY to (if (isEnglish) "Subtle & Minimal" else "Tối giản thanh lịch"),
                    SubtletyLevel.PLAYFUL_STATEMENT to (if (isEnglish) "Playful & Fun" else "Nổi bật, đáng yêu"),
                )
                subtletyOptions.forEach { (subtlety, label) ->
                    InLoveChoiceChip(
                        label = label,
                        selected = selectedSubtlety == subtlety,
                        onClick = { controller.selectSubtlety(subtlety) },
                    )
                }
            }
        }

        // Search text field
        InLoveTextField(
            value = searchQuery,
            onValueChange = { controller.updateSearchQuery(it) },
            label = if (isEnglish) "Search ideas, flowers, dishes..." else "Tìm kiếm gợi ý, hoa, món ăn...",
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = TextSubtlePlum)
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            testTag = "input_catalog_search",
        )

        // Render Active List Content
        val onResetFilters = { controller.clearFilters() }
        when (selectedTab) {
            CatalogCategoryTab.COMBOS -> {
                val combos = remember(mergedCatalog, selectedMarket, flowerFilter, searchQuery, selectedBudgetTier, dossier) {
                    controller.recommendGiftCombos(dossier, isEnglish)
                }
                if (combos.isEmpty()) EmptyCatalogSearchCard(isEnglish = isEnglish, onReset = onResetFilters)
                combos.forEach { scored ->
                    GiftComboCard(
                        scored = scored,
                        isEnglish = isEnglish,
                        onSaveReminder = { onSaveToReminders?.invoke(scored.item.title.resolve(isEnglish), scored.item.summary.resolve(isEnglish)) },
                        onShare = { onShareIdea?.invoke("${scored.item.title.resolve(isEnglish)}: ${scored.item.summary.resolve(isEnglish)}") },
                    )
                }
            }
            CatalogCategoryTab.COUPLE_ITEMS -> {
                val items = remember(mergedCatalog, selectedMarket, selectedSubtlety, searchQuery, selectedBudgetTier, dossier) {
                    controller.recommendCoupleItems(dossier, isEnglish)
                }
                if (items.isEmpty()) EmptyCatalogSearchCard(isEnglish = isEnglish, onReset = onResetFilters)
                items.forEach { scored ->
                    CoupleItemCard(
                        scored = scored,
                        isEnglish = isEnglish,
                        onShare = { onShareIdea?.invoke("${scored.item.title.resolve(isEnglish)}: ${scored.item.subtitle.resolve(isEnglish)}") },
                    )
                }
            }
            CatalogCategoryTab.DINING -> {
                val spots = remember(mergedCatalog, selectedMarket, searchQuery, selectedBudgetTier, dossier) {
                    controller.recommendDiningSpots(dossier, isEnglish)
                }
                if (spots.isEmpty()) EmptyCatalogSearchCard(isEnglish = isEnglish, onReset = onResetFilters)
                spots.forEach { scored ->
                    DiningSpotCard(
                        scored = scored,
                        isEnglish = isEnglish,
                        onShare = { onShareIdea?.invoke("${scored.item.title.resolve(isEnglish)}: ${scored.item.ambience.resolve(isEnglish)}") },
                    )
                }
            }
            CatalogCategoryTab.OUTINGS -> {
                val trends = remember(mergedCatalog, selectedMarket, searchQuery, selectedBudgetTier, dossier) {
                    controller.recommendOutingTrends(dossier, isEnglish)
                }
                if (trends.isEmpty()) EmptyCatalogSearchCard(isEnglish = isEnglish, onReset = onResetFilters)
                trends.forEach { scored ->
                    OutingTrendCard(
                        scored = scored,
                        isEnglish = isEnglish,
                        onShare = { onShareIdea?.invoke("${scored.item.title.resolve(isEnglish)}: ${scored.item.vibeSummary.resolve(isEnglish)}") },
                    )
                }
            }
            CatalogCategoryTab.MILESTONES -> {
                val milestones = remember(mergedCatalog, selectedMarket, searchQuery) {
                    controller.filterMilestones(searchQuery)
                }
                if (milestones.isEmpty()) EmptyCatalogSearchCard(isEnglish = isEnglish, onReset = onResetFilters)
                milestones.forEach { item ->
                    MilestoneCard(item = item, isEnglish = isEnglish)
                }
            }
        }
    }
}

@Composable
private fun EmptyCatalogSearchCard(isEnglish: Boolean, onReset: () -> Unit) {
    InLoveSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 16.dp,
        containerColor = InLoveColors.SoftBlushCard,
        borderColor = InLoveColors.BorderRose,
    ) {
        Text(
            text = if (isEnglish) "No matching ideas found" else "Chưa tìm thấy gợi ý phù hợp",
            style = InLoveTypography.CardTitle,
        )
        Text(
            text = if (isEnglish) "Try clearing search or filter chips to browse all curated romance ideas." else "Thử xóa từ khóa hoặc bộ lọc để xem toàn bộ gợi ý lãng mạn.",
            style = InLoveTypography.CardSubtitle,
        )
        SecondaryButton(
            text = if (isEnglish) "Reset filters" else "Đặt lại bộ lọc",
            onClick = onReset,
            modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchBox),
        )
    }
}

@Composable
private fun GiftComboCard(
    scored: ScoredGiftCombo,
    isEnglish: Boolean,
    onSaveReminder: () -> Unit,
    onShare: () -> Unit,
) {
    val item = scored.item
    InLoveSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 14.dp,
        containerColor = Color.White,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.title.resolve(isEnglish),
                style = InLoveTypography.CardTitle,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${scored.score}%",
                style = InLoveTypography.TabularMetric.copy(
                    fontSize = 12.sp,
                    color = InLoveColors.RoseHighlight,
                ),
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = item.summary.resolve(isEnglish),
            style = InLoveTypography.CardBody,
        )

        // Flower Companion Details (if present)
        item.flowerPairing?.let { pairing ->
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(InLoveRadii.Badge),
                color = InLoveColors.SoftBlushCard,
                border = BorderStroke(InLoveBorders.Hairline, InLoveColors.BorderRose),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "🌸 ${pairing.flowerName.resolve(isEnglish)} + ${pairing.companionGift.resolve(isEnglish)}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = pairing.whyItWorks.resolve(isEnglish),
                        fontSize = 11.5.sp,
                        color = TextSubtlePlum,
                    )
                    if (pairing.cardNoteSample.resolve(isEnglish).isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "💌 \"${pairing.cardNoteSample.resolve(isEnglish)}\"",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextDarkPlum,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SecondaryButton(
                text = if (isEnglish) "Share" else "Chia sẻ",
                icon = Icons.Filled.Share,
                onClick = onShare,
                modifier = Modifier.heightIn(min = MinTouchBox),
            )
            Spacer(modifier = Modifier.size(8.dp))
            SecondaryButton(
                text = if (isEnglish) "Remind Me" else "Nhắc chuẩn bị",
                icon = Icons.Filled.Favorite,
                onClick = onSaveReminder,
                modifier = Modifier.heightIn(min = MinTouchBox),
            )
        }
    }
}

@Composable
private fun CoupleItemCard(
    scored: ScoredCoupleItem,
    isEnglish: Boolean,
    onShare: () -> Unit,
) {
    val item = scored.item
    InLoveSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 14.dp,
        containerColor = Color.White,
    ) {
        Text(text = item.title.resolve(isEnglish), style = InLoveTypography.CardTitle)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = item.subtitle.resolve(isEnglish), style = InLoveTypography.CardSubtitle)
        if (item.whyCouplesLoveIt.resolve(isEnglish).isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = item.whyCouplesLoveIt.resolve(isEnglish), style = InLoveTypography.CardBody)
        }
    }
}

@Composable
private fun DiningSpotCard(
    scored: ScoredDiningSpot,
    isEnglish: Boolean,
    onShare: () -> Unit,
) {
    val item = scored.item
    InLoveSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 14.dp,
        containerColor = Color.White,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = item.title.resolve(isEnglish), style = InLoveTypography.CardTitle)
            Text(text = item.cuisineCategory.resolve(isEnglish), fontSize = 11.5.sp, color = Primary, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = item.ambience.resolve(isEnglish), style = InLoveTypography.CardBody)
        if (item.signatureDishes.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "🍽 " + item.signatureDishes.joinToString(", ") { it.resolve(isEnglish) },
                fontSize = 12.sp,
                color = TextSubtlePlum,
            )
        }
    }
}

@Composable
private fun OutingTrendCard(
    scored: ScoredOutingTrend,
    isEnglish: Boolean,
    onShare: () -> Unit,
) {
    val item = scored.item
    InLoveSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 14.dp,
        containerColor = Color.White,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = item.title.resolve(isEnglish), style = InLoveTypography.CardTitle)
            Text(text = item.trendSource, fontSize = 11.sp, color = TextSubtlePlum)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = item.vibeSummary.resolve(isEnglish), style = InLoveTypography.CardBody)
        if (item.prepTips.resolve(isEnglish).isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = "💡 " + item.prepTips.resolve(isEnglish), fontSize = 12.sp, color = TextSubtlePlum)
        }
    }
}

@Composable
private fun MilestoneCard(
    item: MilestoneGuideItem,
    isEnglish: Boolean,
) {
    InLoveSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 14.dp,
        containerColor = Color.White,
    ) {
        Text(text = item.title.resolve(isEnglish), style = InLoveTypography.CardTitle)
        Spacer(modifier = Modifier.height(4.dp))
        if (item.emotionalMeaning.resolve(isEnglish).isNotBlank()) {
            Text(text = item.emotionalMeaning.resolve(isEnglish), style = InLoveTypography.CardBody)
        }
        if (item.prepChecklist.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "✓ " + item.prepChecklist.first().resolve(isEnglish),
                fontSize = 12.sp,
                color = Primary,
            )
        }
    }
}
