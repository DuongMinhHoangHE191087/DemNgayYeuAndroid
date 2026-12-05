@file:Suppress("FunctionName")
package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shared.ai.GeminiSuggestedCatalogItem
import com.example.shared.ai.GeminiSuggestionKind
import com.example.shared.dossier.PartnerDossier
import com.example.ui.components.SecondaryButton
import com.example.ui.designsystem.InLoveBorders
import com.example.ui.designsystem.InLoveChoiceChip
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveRadii
import com.example.ui.designsystem.InLoveSheetModal
import com.example.ui.designsystem.InLoveSurfaceCard
import com.example.ui.designsystem.inLoveOutlinedTextFieldColors
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.Primary
import com.example.ui.theme.TextDarkPlum
import com.example.ui.theme.TextSubtlePlum
import com.example.ui.viewmodel.controllers.ByokGeminiController
import com.example.ui.viewmodel.controllers.DynamicCatalogController
import kotlinx.coroutines.launch

/**
 * Interactive romantic Q&A assistant powered directly by the user's BYOK Gemini key.
 * Allows asking dating/gifting questions, exploring curated ideas, and 1-tap saving to local catalog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiAssistantSheet(
    controller: ByokGeminiController,
    catalogController: DynamicCatalogController? = null,
    dossier: PartnerDossier = PartnerDossier(),
    loveDays: Int = 0,
    occasionTitle: String = "",
    isEnglish: Boolean = false,
    serverAiAvailable: Boolean = controller.isServerAiModeActive,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val chatMessages by controller.chatMessages.collectAsState()
    val isAsking by controller.isAsking.collectAsState()
    val errorMessage by controller.errorMessage.collectAsState()
    val savedIds by controller.savedSuggestionIds.collectAsState()
    val hasByokKey by controller.hasApiKey.collectAsState()
    val quotaRemaining by controller.lastQuotaRemaining.collectAsState()

    var inputPrompt by remember { mutableStateOf("") }

    val starterPrompts = remember(isEnglish) {
        if (isEnglish) {
            listOf(
                "Gift combo: Flowers + subtle gift under $25",
                "Weekend date ideas for art & indie lovers",
                "Minimalist elegant couple items",
                "Romantic dining spots for 1st anniversary",
            )
        } else {
            listOf(
                "Gợi ý combo hoa + quà tinh tế dưới 500k",
                "Xu hướng hẹn hò cuối tuần cho cặp đôi mê nghệ thuật",
                "Đồ đôi tối giản thanh lịch",
                "Quán ăn lãng mạn kỉ niệm 1 năm",
            )
        }
    }

    val modeSubtitle = when {
        serverAiAvailable -> {
            val quotaNote = quotaRemaining?.let {
                if (isEnglish) " • $it left today" else " • Còn $it lượt hôm nay"
            }.orEmpty()
            (if (isEnglish) "Protected Server Gift AI · No API key needed" else "AI quà tặng máy chủ · Không cần API key") + quotaNote
        }
        hasByokKey -> if (isEnglish) "Personal Gemini Key (Offline/BYOK fallback)" else "Dùng Gemini API key cá nhân (BYOK)"
        else -> if (isEnglish) "Server AI paused · Add personal key in Settings" else "AI máy chủ đang tắt · Dùng API key cá nhân"
    }

    InLoveSheetModal(
        title = if (isEnglish) "Gift & Romance AI" else "Trợ lý Quà Tặng AI",
        subtitle = modeSubtitle,
        icon = Icons.Filled.AutoAwesome,
        onDismiss = onDismiss,
        closeContentDescription = if (isEnglish) "Close Assistant" else "Đóng trợ lý",
        closeTestTag = "btn_close_gemini_assistant",
        modifier = modifier.testTag("gemini_assistant_sheet"),
        footer = {
            // Input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = inputPrompt,
                    onValueChange = { inputPrompt = it },
                    placeholder = {
                        Text(
                            text = if (isEnglish) "Ask Gemini for ideas..." else "Hỏi Gemini ý tưởng hẹn hò...",
                            fontSize = 13.sp,
                        )
                    },
                    singleLine = true,
                    colors = inLoveOutlinedTextFieldColors(),
                    shape = RoundedCornerShape(InLoveRadii.Input),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_gemini_prompt"),
                )

                IconButton(
                    onClick = {
                        val text = inputPrompt.trim()
                        if (text.isNotEmpty() && !isAsking) {
                            inputPrompt = ""
                            coroutineScope.launch {
                                controller.askAssistant(
                                    question = text,
                                    dossier = dossier,
                                    loveDays = loveDays,
                                    occasionTitle = occasionTitle,
                                    isEnglish = isEnglish,
                                )
                            }
                        }
                    },
                    enabled = inputPrompt.isNotBlank() && !isAsking,
                    modifier = Modifier
                        .size(MinTouchBox)
                        .clip(RoundedCornerShape(InLoveRadii.Input))
                        .background(if (inputPrompt.isNotBlank() && !isAsking) Primary else InLoveColors.RoseTint)
                        .testTag("btn_send_gemini_prompt"),
                ) {
                    if (isAsking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = if (isEnglish) "Send" else "Gửi",
                            tint = if (inputPrompt.isNotBlank()) androidx.compose.ui.graphics.Color.White else TextSubtlePlum,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        },
    ) {
        // Starter Prompt Chips
        if (chatMessages.isEmpty()) {
            Text(
                text = if (isEnglish) "Suggested Topics:" else "Chủ đề gợi ý mở đầu:",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextDarkPlum,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                starterPrompts.forEach { prompt ->
                    InLoveChoiceChip(
                        label = prompt,
                        selected = false,
                        onClick = {
                            coroutineScope.launch {
                                controller.askAssistant(
                                    question = prompt,
                                    dossier = dossier,
                                    loveDays = loveDays,
                                    occasionTitle = occasionTitle,
                                    isEnglish = isEnglish,
                                )
                            }
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Chat Transcript
        chatMessages.forEach { message ->
            if (message.role == "user") {
                // User message bubble (Right aligned)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = InLoveRadii.Card,
                            topEnd = InLoveRadii.Card,
                            bottomStart = InLoveRadii.Card,
                            bottomEnd = 4.dp,
                        ),
                        color = InLoveColors.RoseBright,
                        border = BorderStroke(InLoveBorders.Hairline, InLoveColors.BorderRose),
                        modifier = Modifier.fillMaxWidth(0.85f),
                    ) {
                        Text(
                            text = message.content,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextDarkPlum,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            } else {
                // Model message bubble (Left aligned)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = InLoveRadii.Card,
                            topEnd = InLoveRadii.Card,
                            bottomStart = 4.dp,
                            bottomEnd = InLoveRadii.Card,
                        ),
                        color = androidx.compose.ui.graphics.Color.White,
                        border = BorderStroke(InLoveBorders.Hairline, InLoveColors.BorderDelicate),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = message.content,
                            fontSize = 13.5.sp,
                            color = TextDarkPlum,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(14.dp),
                        )
                    }

                    // Structured Suggestions (1-tap save)
                    message.suggestions.forEach { suggestion ->
                        StructuredSuggestionCard(
                            item = suggestion,
                            isSaved = savedIds.contains(suggestion.suggestionId),
                            isEnglish = isEnglish,
                            onSave = {
                                coroutineScope.launch {
                                    controller.saveSuggestionToCatalog(suggestion, catalogController)
                                }
                            },
                        )
                    }

                    // Follow-up prompt chips
                    if (message.followUpPrompts.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            message.followUpPrompts.forEach { followUp ->
                                InLoveChoiceChip(
                                    label = followUp,
                                    selected = false,
                                    onClick = {
                                        coroutineScope.launch {
                                            controller.askAssistant(
                                                question = followUp,
                                                dossier = dossier,
                                                loveDays = loveDays,
                                                occasionTitle = occasionTitle,
                                                isEnglish = isEnglish,
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isAsking) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Primary)
                Text(
                    text = if (isEnglish) "Gemini is writing romantic ideas..." else "Gemini đang suy nghĩ gợi ý riêng...",
                    fontSize = 12.sp,
                    color = TextSubtlePlum,
                )
            }
        }

        errorMessage?.let { err ->
            Text(
                text = err,
                fontSize = 12.sp,
                color = InLoveColors.DangerText,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

/**
 * Preview card for a structured suggestion returned by Gemini, with a 1-tap save button.
 */
@Composable
private fun StructuredSuggestionCard(
    item: GeminiSuggestedCatalogItem,
    isSaved: Boolean,
    isEnglish: Boolean,
    onSave: () -> Unit,
) {
    val (title, subtitle, typeLabel) = when (item.kind) {
        GeminiSuggestionKind.GIFT_COMBO -> Triple(
            item.giftCombo?.title?.resolve(isEnglish) ?: "",
            item.giftCombo?.summary?.resolve(isEnglish) ?: "",
            if (isEnglish) "Gift Combo" else "Combo quà",
        )
        GeminiSuggestionKind.COUPLE_ITEM -> Triple(
            item.coupleItem?.title?.resolve(isEnglish) ?: "",
            item.coupleItem?.subtitle?.resolve(isEnglish) ?: "",
            if (isEnglish) "Couple Item" else "Đồ đôi",
        )
        GeminiSuggestionKind.DINING_SPOT -> Triple(
            item.diningSpot?.title?.resolve(isEnglish) ?: "",
            item.diningSpot?.cuisineCategory?.resolve(isEnglish) ?: "",
            if (isEnglish) "Dining Spot" else "Quán ăn",
        )
        GeminiSuggestionKind.OUTING_TREND -> Triple(
            item.outingTrend?.title?.resolve(isEnglish) ?: "",
            item.outingTrend?.vibeSummary?.resolve(isEnglish) ?: "",
            if (isEnglish) "Date Trend" else "Xu hướng hẹn hò",
        )
        GeminiSuggestionKind.MILESTONE_OCCASION -> Triple(
            item.milestone?.title?.resolve(isEnglish) ?: "",
            item.milestone?.emotionalMeaning?.resolve(isEnglish) ?: "",
            if (isEnglish) "Milestone" else "Cột mốc",
        )
    }

    InLoveSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 12.dp,
        containerColor = InLoveColors.SoftBlushCard,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(InLoveRadii.Badge),
                color = InLoveColors.RoseTint,
                border = BorderStroke(InLoveBorders.Hairline, InLoveColors.BorderDelicate),
            ) {
                Text(
                    text = typeLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            SecondaryButton(
                text = if (isSaved) (if (isEnglish) "Saved ✓" else "Đã lưu ✓") else (if (isEnglish) "+ Save Idea" else "+ Lưu vào dữ liệu"),
                icon = if (isSaved) Icons.Filled.BookmarkAdded else Icons.Filled.BookmarkBorder,
                onClick = onSave,
                modifier = Modifier.heightIn(min = MinTouchBox),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = TextDarkPlum,
        )

        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = TextSubtlePlum,
                lineHeight = 17.sp,
            )
        }
    }
}
