@file:Suppress("FunctionName")
package com.example.ui.screens.settings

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shared.ai.GeminiModelCatalog
import com.example.ui.components.AppAlertDialog
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SecondaryButton
import com.example.ui.designsystem.InLoveBorders
import com.example.ui.designsystem.InLoveChoiceChip
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveRadii
import com.example.ui.designsystem.InLoveSpacing
import com.example.ui.designsystem.InLoveSurfaceCard
import com.example.ui.designsystem.InLoveTypography
import com.example.ui.designsystem.inLoveOutlinedTextFieldColors
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.Primary
import com.example.ui.theme.TextDarkPlum
import com.example.ui.theme.TextSubtlePlum
import com.example.shared.dossier.PartnerDossier
import com.example.ui.viewmodel.controllers.ByokGeminiController
import com.example.ui.viewmodel.controllers.DynamicCatalogController
import kotlinx.coroutines.launch

/**
 * Settings card allowing users to configure their own Google Gemini API key (BYOK).
 * Enforces zero-server privacy guarantee and direct on-device calls to Gemini.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ByokGeminiSettingsCard(
    controller: ByokGeminiController,
    catalogController: DynamicCatalogController? = null,
    dossier: PartnerDossier = PartnerDossier(),
    loveDays: Int = 0,
    occasionTitle: String = "",
    isEnglish: Boolean = false,
    serverAiAvailable: Boolean = controller.isServerAiModeActive,
    allowByokFallback: Boolean = true,
    onOpenAssistant: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val hasKey by controller.hasApiKey.collectAsState()
    val maskedPreview by controller.maskedPreview.collectAsState()
    val selectedModel by controller.selectedModel.collectAsState()
    val isTesting by controller.isTesting.collectAsState()
    val testResult by controller.testResult.collectAsState()

    var inputKey by remember { mutableStateOf("") }
    var isKeyVisible by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showAssistantSheet by remember { mutableStateOf(false) }

    InLoveSurfaceCard(
        modifier = modifier.testTag("byok_gemini_settings_card"),
        contentPadding = InLoveSpacing.Md,
    ) {
        // Section Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Key,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = if (isEnglish) "Google Gemini API Key (BYOK)" else "Khóa Google Gemini riêng (BYOK)",
                style = InLoveTypography.SectionHeader.copy(fontSize = 15.sp),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = when {
                serverAiAvailable -> if (isEnglish) {
                    "InLove Server Gift AI is active — get tailored gift suggestions right away without an API key. Adding a personal key acts as your offline/unlimited fallback."
                } else {
                    "AI Quà Tặng máy chủ đang bật — dùng ngay không cần API key. Nhập khóa riêng bên dưới nếu muốn dùng dự phòng khi ngoại tuyến hoặc không giới hạn."
                }
                else -> if (isEnglish) {
                    "Server AI is currently paused. Enter your personal Google Gemini API key for direct offline/BYOK romantic & gift suggestions."
                } else {
                    "AI máy chủ đang tạm tắt. Nhập API key Google Gemini riêng để tiếp tục hỏi đáp và gợi ý quà tặng trực tiếp."
                }
            },
            style = InLoveTypography.CardSubtitle,
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Privacy Guarantee Surface
        Surface(
            shape = RoundedCornerShape(InLoveRadii.Input),
            color = InLoveColors.SuccessBg,
            border = BorderStroke(InLoveBorders.Hairline, InLoveColors.SuccessBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = InLoveColors.SuccessText,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (isEnglish) {
                        "Encrypted on your device only • Calls Google Gemini directly • NEVER sent to InLove servers"
                    } else {
                        "Chỉ lưu mã hóa trên thiết bị của bạn • Gọi trực tiếp Google Gemini API • KHÔNG gửi về máy chủ InLove"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InLoveColors.SuccessText,
                    lineHeight = 16.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Key Input Field
        val effectivePlaceholder = if (hasKey) maskedPreview else if (isEnglish) "Enter API key (AIza...)" else "Nhập API key (AIza...)"
        OutlinedTextField(
            value = inputKey,
            onValueChange = { inputKey = it },
            label = {
                Text(
                    text = if (hasKey && inputKey.isEmpty()) {
                        if (isEnglish) "Active Key ($maskedPreview)" else "Khóa đang dùng ($maskedPreview)"
                    } else {
                        if (isEnglish) "API Key" else "Mã khóa API"
                    }
                )
            },
            placeholder = { Text(effectivePlaceholder) },
            singleLine = true,
            visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(
                    onClick = { isKeyVisible = !isKeyVisible },
                    modifier = Modifier.size(MinTouchBox),
                ) {
                    Icon(
                        imageVector = if (isKeyVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (isKeyVisible) "Hide key" else "Show key",
                        tint = TextSubtlePlum,
                    )
                }
            },
            shape = RoundedCornerShape(InLoveRadii.Input),
            colors = inLoveOutlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_byok_api_key"),
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Model Selector Chips
        Text(
            text = if (isEnglish) "Select Gemini Model:" else "Chọn mô hình Gemini:",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextDarkPlum,
        )

        Spacer(modifier = Modifier.height(6.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GeminiModelCatalog.MODELS.forEach { modelOption ->
                InLoveChoiceChip(
                    label = modelOption.displayName,
                    selected = selectedModel == modelOption.id,
                    onClick = { controller.selectModel(modelOption.id) },
                    testTag = "chip_model_${modelOption.id}",
                )
            }
        }

        // Connection Test Result Badge
        testResult?.let { result ->
            Spacer(modifier = Modifier.height(10.dp))
            val badgeBg = if (result.success) InLoveColors.SuccessBg else InLoveColors.DangerBg
            val badgeBorder = if (result.success) InLoveColors.SuccessBorder else InLoveColors.DangerBorder
            val badgeText = if (result.success) InLoveColors.SuccessText else InLoveColors.DangerText

            Surface(
                shape = RoundedCornerShape(InLoveRadii.Badge),
                color = badgeBg,
                border = BorderStroke(InLoveBorders.Hairline, badgeBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (result.success) Icons.Filled.CheckCircle else Icons.Filled.Error,
                        contentDescription = null,
                        tint = badgeText,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (result.success) {
                            if (isEnglish) "Connected successfully (${result.latencyMs}ms)" else "Kết nối thành công (${result.latencyMs}ms)"
                        } else {
                            if (isEnglish) result.messageEn else result.messageVi
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = badgeText,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Action Buttons Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Save Key Button (when user typed a new key)
            if (inputKey.isNotBlank()) {
                PrimaryGradientButton(
                    text = if (isEnglish) "Save Key" else "Lưu khóa",
                    onClick = {
                        controller.saveApiKey(inputKey)
                        inputKey = ""
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = MinTouchBox),
                    testTag = "btn_save_byok_key",
                )
            }

            // Test Connection Button
            SecondaryButton(
                text = if (isEnglish) "Test" else "Kiểm tra kết nối",
                onClick = {
                    coroutineScope.launch {
                        if (inputKey.isNotBlank()) {
                            controller.saveApiKey(inputKey)
                            inputKey = ""
                        }
                        controller.testConnection()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTouchBox),
                testTag = "btn_test_byok_connection",
            )

            // Delete Key Button (when key exists)
            if (hasKey) {
                SecondaryButton(
                    text = if (isEnglish) "Delete" else "Xóa",
                    icon = Icons.Filled.DeleteOutline,
                    isDestructive = true,
                    onClick = { showDeleteConfirmDialog = true },
                    modifier = Modifier.heightIn(min = MinTouchBox),
                    testTag = "btn_delete_byok_key",
                )
            }
        }

        if (isTesting) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Primary)
                Text(
                    text = if (isEnglish) "Testing connection to Gemini..." else "Đang kiểm tra kết nối tới Gemini...",
                    fontSize = 12.sp,
                    color = TextSubtlePlum,
                )
            }
        }

        if (serverAiAvailable || (hasKey && allowByokFallback)) {
            Spacer(modifier = Modifier.height(10.dp))

            PrimaryGradientButton(
                text = if (isEnglish) "Ask Gift AI & Explore Ideas" else "Hỏi Trợ Lý Quà Tặng AI",
                icon = Icons.Filled.AutoAwesome,
                onClick = { onOpenAssistant?.invoke() ?: run { showAssistantSheet = true } },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchBox),
                testTag = "btn_open_gemini_assistant",
            )
        }
    }

    // Delete Confirmation Dialog
    if (showDeleteConfirmDialog) {
        AppAlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            scrollableText = false,
            title = {
                Text(
                    text = if (isEnglish) "Remove API Key?" else "Xóa khóa API?",
                    fontWeight = FontWeight.Bold,
                    color = TextDarkPlum,
                )
            },
            text = {
                Text(
                    text = if (isEnglish) {
                        "Are you sure you want to remove your personal Gemini key from this device?"
                    } else {
                        "Bạn có chắc chắn muốn xóa khóa API Gemini cá nhân khỏi thiết bị này không?"
                    },
                    color = TextSubtlePlum,
                    fontSize = 13.5.sp,
                )
            },
            confirmButton = {
                SecondaryButton(
                    text = if (isEnglish) "Delete Key" else "Xóa khóa",
                    isDestructive = true,
                    onClick = {
                        controller.clearApiKey()
                        inputKey = ""
                        showDeleteConfirmDialog = false
                    },
                    modifier = Modifier.heightIn(min = MinTouchBox),
                )
            },
            dismissButton = {
                SecondaryButton(
                    text = if (isEnglish) "Cancel" else "Hủy",
                    onClick = { showDeleteConfirmDialog = false },
                    modifier = Modifier.heightIn(min = MinTouchBox),
                )
            },
        )
    }

    if (showAssistantSheet) {
        GeminiAssistantSheet(
            controller = controller,
            catalogController = catalogController,
            dossier = dossier,
            loveDays = loveDays,
            occasionTitle = occasionTitle,
            isEnglish = isEnglish,
            serverAiAvailable = serverAiAvailable,
            onDismiss = { showAssistantSheet = false },
        )
    }
}
