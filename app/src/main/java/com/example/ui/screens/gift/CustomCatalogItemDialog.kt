@file:Suppress("FunctionName")
package com.example.ui.screens.gift

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shared.catalog.BudgetTier
import com.example.shared.catalog.CoupleItemEntry
import com.example.shared.catalog.DiningSpotIdea
import com.example.shared.catalog.GiftComboItem
import com.example.shared.catalog.ItemSourceOrigin
import com.example.shared.catalog.LocalizedText
import com.example.shared.catalog.MilestoneGuideItem
import com.example.shared.catalog.MilestoneKind
import com.example.shared.catalog.OutingTrendIdea
import com.example.shared.catalog.RecipientTarget
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SecondaryButton
import com.example.ui.designsystem.InLoveChoiceChip
import com.example.ui.designsystem.InLoveDialogCard
import com.example.ui.designsystem.InLoveModalHeader
import com.example.ui.designsystem.InLoveTextField
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.TextDarkPlum
import java.util.UUID

enum class CustomItemCategoryType {
    GIFT_COMBO,
    COUPLE_ITEM,
    DINING_SPOT,
    OUTING_TREND,
    MILESTONE,
}

/**
 * Dialog allowing user to manually add their own custom gift, couple item,
 * dining spot, date trend, or milestone to their local catalog overlay.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomCatalogItemDialog(
    isEnglish: Boolean = false,
    onDismiss: () -> Unit,
    onSaveItem: (Any) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedType by remember { mutableStateOf(CustomItemCategoryType.GIFT_COMBO) }
    var title by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var selectedBudgetTier by remember { mutableStateOf(BudgetTier.MID_300K_800K) }
    var selectedRecipient by remember { mutableStateOf(RecipientTarget.ANY) }

    InLoveDialogCard(
        onDismissRequest = onDismiss,
        modifier = modifier.testTag("dialog_custom_catalog_item"),
    ) {
        InLoveModalHeader(
            title = if (isEnglish) "Add Custom Idea" else "Thêm gợi ý riêng của bạn",
            subtitle = if (isEnglish) "Saved to your private local catalog" else "Lưu vào dữ liệu gợi ý riêng trên máy",
            icon = Icons.Filled.Add,
            onDismiss = onDismiss,
            closeContentDescription = if (isEnglish) "Close dialog" else "Đóng hộp thoại",
        )

        // Type selection
        Text(
            text = if (isEnglish) "Category:" else "Phân loại:",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextDarkPlum,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val typeLabels = listOf(
                CustomItemCategoryType.GIFT_COMBO to if (isEnglish) "Gift Combo" else "Combo quà",
                CustomItemCategoryType.COUPLE_ITEM to if (isEnglish) "Couple Item" else "Đồ đôi",
                CustomItemCategoryType.DINING_SPOT to if (isEnglish) "Dining Spot" else "Quán ăn",
                CustomItemCategoryType.OUTING_TREND to if (isEnglish) "Date Trend" else "Hẹn hò",
                CustomItemCategoryType.MILESTONE to if (isEnglish) "Milestone" else "Cột mốc",
            )
            typeLabels.forEach { (type, label) ->
                InLoveChoiceChip(
                    label = label,
                    selected = selectedType == type,
                    onClick = { selectedType = type },
                    testTag = "chip_custom_type_${type.name}",
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Title Input
        InLoveTextField(
            value = title,
            onValueChange = { title = it },
            label = if (isEnglish) "Title *" else "Tên gợi ý *",
            placeholder = if (isEnglish) "e.g. Handmade rose box & Polaroid" else "VD: Hộp hoa sáp pastel & ảnh in",
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
            testTag = "input_custom_title",
        )

        // Summary Input
        InLoveTextField(
            value = summary,
            onValueChange = { summary = it },
            label = if (isEnglish) "Summary / Description" else "Mô tả ngắn gọn",
            placeholder = if (isEnglish) "Why it's special" else "Lý do món quà/buổi hẹn này ý nghĩa",
            singleLine = false,
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
            testTag = "input_custom_summary",
        )

        // Details / Tips Input
        InLoveTextField(
            value = details,
            onValueChange = { details = it },
            label = if (isEnglish) "Details & Notes" else "Chi tiết & ghi chú chuẩn bị",
            placeholder = if (isEnglish) "Address, preparation notes, shop links..." else "Địa chỉ, link mua, lưu ý ngày giờ...",
            singleLine = false,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
            testTag = "input_custom_details",
        )

        // Budget tier picker
        if (selectedType != CustomItemCategoryType.MILESTONE) {
            Text(
                text = if (isEnglish) "Budget Tier:" else "Mức ngân sách:",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextDarkPlum,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val budgetLabels = listOf(
                    BudgetTier.UNDER_300K to if (isEnglish) "<$15 (<300k)" else "<300k",
                    BudgetTier.MID_300K_800K to if (isEnglish) "$15-$40 (300k-800k)" else "300k-800k",
                    BudgetTier.PREMIUM_800K_2M to if (isEnglish) "$40-$100 (800k-2M)" else "800k-2M",
                    BudgetTier.LUXURY_2M_PLUS to if (isEnglish) ">$100 (>2M)" else ">2M",
                )
                budgetLabels.forEach { (tier, label) ->
                    InLoveChoiceChip(
                        label = label,
                        selected = selectedBudgetTier == tier,
                        onClick = { selectedBudgetTier = tier },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Save Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SecondaryButton(
                text = if (isEnglish) "Cancel" else "Hủy",
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTouchBox),
            )

            PrimaryGradientButton(
                text = if (isEnglish) "Save to Catalog" else "Lưu gợi ý",
                onClick = {
                    val trimmedTitle = title.trim()
                    if (trimmedTitle.isNotEmpty()) {
                        val id = "user_${UUID.randomUUID()}"
                        val locTitle = LocalizedText(vi = trimmedTitle, en = trimmedTitle)
                        val locSummary = LocalizedText(vi = summary.trim(), en = summary.trim())
                        val locDetails = LocalizedText(vi = details.trim(), en = details.trim())

                        val newItem: Any = when (selectedType) {
                            CustomItemCategoryType.GIFT_COMBO -> GiftComboItem(
                                id = id,
                                title = locTitle,
                                summary = locSummary,
                                budgetTier = selectedBudgetTier,
                                recipient = selectedRecipient,
                                whyItWorks = locDetails,
                                origin = ItemSourceOrigin.USER_CUSTOM,
                            )
                            CustomItemCategoryType.COUPLE_ITEM -> CoupleItemEntry(
                                id = id,
                                title = locTitle,
                                subtitle = locSummary,
                                budgetTier = selectedBudgetTier,
                                whyCouplesLoveIt = locDetails,
                                origin = ItemSourceOrigin.USER_CUSTOM,
                            )
                            CustomItemCategoryType.DINING_SPOT -> DiningSpotIdea(
                                id = id,
                                title = locTitle,
                                cuisineCategory = locSummary,
                                ambience = locDetails,
                                budgetTier = selectedBudgetTier,
                                origin = ItemSourceOrigin.USER_CUSTOM,
                            )
                            CustomItemCategoryType.OUTING_TREND -> OutingTrendIdea(
                                id = id,
                                title = locTitle,
                                vibeSummary = locSummary,
                                prepTips = locDetails,
                                budgetTier = selectedBudgetTier,
                                origin = ItemSourceOrigin.USER_CUSTOM,
                            )
                            CustomItemCategoryType.MILESTONE -> MilestoneGuideItem(
                                id = id,
                                kind = MilestoneKind.COUPLE_OCCASION,
                                title = locTitle,
                                emotionalMeaning = locSummary,
                                origin = ItemSourceOrigin.USER_CUSTOM,
                            )
                        }
                        onSaveItem(newItem)
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTouchBox),
                testTag = "btn_submit_custom_item",
            )
        }
    }
}
