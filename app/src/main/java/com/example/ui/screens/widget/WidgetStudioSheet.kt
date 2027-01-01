@file:Suppress("FunctionName")
package com.example.ui.screens.widget

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shared.widget.CoupleWidgetConfig
import com.example.shared.widget.WidgetFontStyle
import com.example.shared.widget.WidgetFrameStyle
import com.example.shared.widget.WidgetQuickActionId
import com.example.shared.widget.WidgetThemePreset
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SecondaryButton
import com.example.ui.designsystem.InLoveChoiceChip
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveRadii
import com.example.ui.designsystem.InLoveSheetModal
import com.example.ui.designsystem.inLoveOutlinedTextFieldColors
import com.example.ui.theme.InLoveFonts
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.Primary
import com.example.ui.theme.TextDarkPlum
import com.example.ui.theme.TextSubtlePlum
import com.example.widget.CoupleWidgetFrameRenderer
import com.example.widget.CoupleWidgetMeta
import com.example.widget.CoupleWidgetStore
import com.example.widget.CoupleWidgetPhoto
import com.example.widget.CoupleWidgetProvider
import com.example.widget.PinWidgetResult
import com.example.widget.WidgetPinHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetStudioSheet(
    loveDays: Int,
    boyName: String,
    girlName: String,
    startDateText: String,
    nextMilestoneText: String,
    isEnglish: Boolean,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var config by remember { mutableStateOf(CoupleWidgetStore.loadConfig(context)) }
    var previewActiveBoard by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf(CoupleWidgetPhoto.load(context)) }
    val meta = remember(boyName, girlName, startDateText, nextMilestoneText) {
        CoupleWidgetMeta(boyName, girlName, startDateText, nextMilestoneText)
    }

    InLoveSheetModal(
        title = if (isEnglish) "Home Widget Studio" else "Thiết Kế Widget Màn Hình Chính",
        subtitle = if (isEnglish) "Themes, frames, personal note & quick actions" else "Khung viền, chủ đề, lời nhắn & phím tắt nhanh",
        icon = Icons.Filled.Widgets,
        onDismiss = onDismiss,
        closeContentDescription = if (isEnglish) "Close Widget Studio" else "Đóng Widget Studio",
        closeTestTag = "btn_close_widget_studio",
        modifier = modifier.testTag("widget_studio_sheet"),
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryGradientButton(
                    text = if (isEnglish) "Save & Refresh Widget" else "Lưu & Cập Nhật Widget",
                    icon = Icons.Filled.Check,
                    onClick = {
                        CoupleWidgetStore.updateCoupleMeta(context, boyName, girlName, startDateText, nextMilestoneText, refreshWidgets = false)
                        CoupleWidgetStore.saveConfig(context, config, refreshWidgets = true)
                        onShowToast(
                            if (isEnglish) "Widget style saved and refreshed!" else "Đã lưu & cập nhật Widget trên màn hình chính!"
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchBox),
                    testTag = "btn_save_widget_config",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SecondaryButton(
                        text = if (isEnglish) "Pin Counter" else "Ghim Đếm Ngày",
                        icon = Icons.AutoMirrored.Filled.AddToHomeScreen,
                        onClick = {
                            CoupleWidgetStore.updateCoupleMeta(context, boyName, girlName, startDateText, nextMilestoneText, refreshWidgets = false)
                            CoupleWidgetStore.saveConfig(context, config, refreshWidgets = true)
                            val res = WidgetPinHelper.requestPinCoupleWidget(context)
                            onShowToast(pinFeedbackMessage(res, isEnglish))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = MinTouchBox),
                        testTag = "btn_pin_couple_widget",
                    )
                    SecondaryButton(
                        text = if (isEnglish) "Pin Board" else "Ghim Bảng Đôi",
                        icon = Icons.Filled.DashboardCustomize,
                        onClick = {
                            val res = WidgetPinHelper.requestPinBoardWidget(context)
                            onShowToast(pinFeedbackMessage(res, isEnglish))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = MinTouchBox),
                        testTag = "btn_pin_board_widget",
                    )
                }
            }
        },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            InLoveChoiceChip(
                label = if (isEnglish) "Active 24h Board" else "Bảng Đang Vẽ (24h)",
                selected = previewActiveBoard,
                onClick = { previewActiveBoard = true },
                testTag = "chip_preview_active_board",
            )
            InLoveChoiceChip(
                label = if (isEnglish) "Expired → Love Days" else "Hết 24h → Đếm Ngày",
                selected = !previewActiveBoard,
                onClick = { previewActiveBoard = false },
                testTag = "chip_preview_expired_fallback",
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LiveWidgetPreviewCard(
            config = config,
            loveDays = loveDays,
            meta = meta,
            isEnglish = isEnglish,
            previewActiveBoard = previewActiveBoard,
            photo = photo,
        )

        Spacer(modifier = Modifier.height(6.dp))
        SectionLabel(if (isEnglish) "Background Photo" else "Ảnh Nền Của Hai Bạn")
        WidgetPhotoSection(hasPhoto = photo != null, isEnglish = isEnglish, onPhotoChange = { photo = it }, onShowToast = onShowToast)

        SectionLabel(if (isEnglish) "Color Theme Preset" else "Chọn Chủ Đề Màu Sắc")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WidgetThemePreset.entries.forEach { preset ->
                InLoveChoiceChip(
                    label = if (isEnglish) preset.titleEn else preset.titleVi,
                    selected = config.themeId == preset.id,
                    onClick = {
                        config = config.copy(
                            themeId = preset.id,
                            frameId = preset.defaultFrameId,
                            customAccentHex = null,
                        )
                    },
                    testTag = "chip_widget_theme_${preset.id}",
                )
            }
        }

        SectionLabel(if (isEnglish) "Decorative Frame" else "Khung Viền Trang Trí")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WidgetFrameStyle.entries.forEach { frame ->
                InLoveChoiceChip(
                    label = if (isEnglish) frame.titleEn else frame.titleVi,
                    selected = config.frameId == frame.id,
                    onClick = { config = config.copy(frameId = frame.id) },
                    testTag = "chip_widget_frame_${frame.id}",
                )
            }
        }

        SectionLabel(if (isEnglish) "Typography & Accent Color" else "Kiểu Chữ & Màu Nhấn")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WidgetFontStyle.entries.forEach { font ->
                InLoveChoiceChip(
                    label = if (isEnglish) font.titleEn else font.titleVi,
                    selected = config.fontStyle == font,
                    onClick = { config = config.copy(fontStyle = font) },
                    testTag = "chip_widget_font_${font.name}",
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp),
        ) {
            CoupleWidgetConfig.CURATED_ACCENT_HEXES.forEach { hex ->
                val color = Color(CoupleWidgetFrameRenderer.parseHexColor(hex, AndroidColor.MAGENTA))
                val isSelected = config.resolvedAccentHex().equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) TextDarkPlum else Color.White,
                            shape = CircleShape,
                        )
                        .clickable { config = config.copy(customAccentHex = hex) },
                )
            }
        }

        SectionLabel(if (isEnglish) "Write Note on Widget" else "Viết Lời Nhắn Lên Widget")
        OutlinedTextField(
            value = config.customNote,
            onValueChange = { raw ->
                config = config.copy(customNote = raw.take(CoupleWidgetConfig.MAX_NOTE_LENGTH))
            },
            placeholder = {
                Text(
                    if (isEnglish) "E.g. Always yours · Date night Friday!" else "VD: Mãi bên em · Hẹn cuối tuần nhé!",
                    fontSize = 13.sp,
                )
            },
            supportingText = {
                Text("${config.customNote.length}/${CoupleWidgetConfig.MAX_NOTE_LENGTH}", color = TextSubtlePlum, fontSize = 11.sp)
            },
            singleLine = true,
            shape = RoundedCornerShape(InLoveRadii.Input),
            colors = inLoveOutlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_widget_custom_note"),
        )

        SliderSetting(
            label = if (isEnglish) "Corner Radius: ${config.cornerRadiusDp}dp" else "Bo góc: ${config.cornerRadiusDp}dp",
            value = config.cornerRadiusDp.toFloat(),
            valueRange = CoupleWidgetConfig.MIN_CORNER_DP.toFloat()..CoupleWidgetConfig.MAX_CORNER_DP.toFloat(),
            onValueChange = { config = config.copy(cornerRadiusDp = it.toInt()) },
        )
        SliderSetting(
            label = if (isEnglish) "Opacity: ${(config.backgroundOpacity * 100).toInt()}%" else "Độ mờ nền: ${(config.backgroundOpacity * 100).toInt()}%",
            value = config.backgroundOpacity,
            valueRange = CoupleWidgetConfig.MIN_OPACITY..CoupleWidgetConfig.MAX_OPACITY,
            onValueChange = { config = config.copy(backgroundOpacity = it) },
        )

        ToggleRow(
            label = if (isEnglish) "Show couple names" else "Hiện tên hai bạn",
            checked = config.showCoupleNames,
            onCheckedChange = { config = config.copy(showCoupleNames = it) },
        )
        ToggleRow(
            label = if (isEnglish) "Show start date" else "Hiện ngày bắt đầu",
            checked = config.showStartDate,
            onCheckedChange = { config = config.copy(showStartDate = it) },
        )
        ToggleRow(
            label = if (isEnglish) "Show next milestone" else "Hiện cột mốc sắp tới",
            checked = config.showNextMilestone,
            onCheckedChange = { config = config.copy(showNextMilestone = it) },
        )
        ToggleRow(
            label = if (isEnglish) "Show app quick-action buttons" else "Hiện nút mở nhanh tính năng app",
            checked = config.showQuickActions,
            onCheckedChange = { config = config.copy(showQuickActions = it) },
        )
        ToggleRow(
            label = if (isEnglish) "Auto-show Love Days after 24h board expires" else "Bảng Đôi tự chuyển Đếm Ngày sau 24h",
            checked = config.fallbackToLoveDaysOnExpiry,
            onCheckedChange = { config = config.copy(fallbackToLoveDaysOnExpiry = it) },
        )

        if (config.showQuickActions) {
            SectionLabel(if (isEnglish) "Quick Actions (Max 4)" else "Phím Tắt Mở Tính Năng (Tối đa 4)")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WidgetQuickActionId.entries.forEach { action ->
                    val selected = action in config.quickActions
                    InLoveChoiceChip(
                        label = "${action.emoji} ${if (isEnglish) action.labelEn else action.labelVi}",
                        selected = selected,
                        onClick = {
                            val current = config.quickActions.toMutableList()
                            if (selected) {
                                if (current.size > 1) {
                                    current.remove(action)
                                    config = config.copy(quickActions = current)
                                }
                            } else {
                                val next = (current + action).takeLast(CoupleWidgetConfig.MAX_QUICK_ACTIONS)
                                config = config.copy(quickActions = next)
                            }
                        },
                        testTag = "chip_widget_action_${action.actionKey}",
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveWidgetPreviewCard(
    config: CoupleWidgetConfig,
    loveDays: Int,
    meta: CoupleWidgetMeta,
    isEnglish: Boolean,
    previewActiveBoard: Boolean = false,
    photo: Bitmap? = null,
) {
    val clean = config.sanitized()
    val theme = clean.resolvedTheme()
    fun tint(hex: String, fallback: Int, onPhoto: Int) =
        Color(if (photo != null) onPhoto else CoupleWidgetFrameRenderer.parseHexColor(hex, fallback))
    val primaryColor = tint(theme.primaryTextHex, AndroidColor.BLACK, AndroidColor.WHITE)
    val secondaryColor = tint(theme.secondaryTextHex, AndroidColor.DKGRAY, CoupleWidgetProvider.PHOTO_SECONDARY_TEXT)
    val accentColor = tint(clean.resolvedAccentHex(), AndroidColor.MAGENTA, AndroidColor.WHITE)
    val previewBitmap = remember(clean, photo) {
        CoupleWidgetFrameRenderer.renderFrameBitmap(clean, widthPx = 640, heightPx = 340, photo = photo).asImageBitmap()
    }
    val fontFamily = when (clean.fontStyle) {
        WidgetFontStyle.EDITORIAL_SERIF -> FontFamily.Serif // đúng phông mà launcher vẽ được
        WidgetFontStyle.HANDWRITTEN -> FontFamily.Cursive
        WidgetFontStyle.MODERN_SANS -> InLoveFonts.BodySans
    }

    Surface(
        shape = RoundedCornerShape(clean.cornerRadiusDp.dp),
        color = Color.Transparent,
        border = BorderStroke(0.5.dp, InLoveColors.BorderRose),
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .testTag("widget_live_preview"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (previewActiveBoard) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF16221B))
                        .padding(14.dp),
                ) {
                    Text(
                        text = if (isEnglish) "You · 23h left" else "Bạn vẽ · Còn 23g",
                        color = Color(0xFFFFD6DF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.TopStart),
                    )
                    Text(
                        text = "❤️  🤗  ✨",
                        fontSize = 18.sp,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            } else {
                Image(
                    bitmap = previewBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val names = meta.formattedNames().ifBlank { if (isEnglish) "You ❤ Partner" else "Bạn ❤ Người ấy" }
                    if (clean.showCoupleNames) {
                        Text(
                            text = names,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = loveDays.coerceAtLeast(1).toString(),
                        fontFamily = fontFamily,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryColor,
                    )
                    Text(
                        text = if (isEnglish) "days together" else "ngày bên nhau",
                        fontSize = 12.sp,
                        color = secondaryColor,
                    )
                    if (clean.customNote.isNotBlank()) {
                        Text(
                            text = "“${clean.customNote}”",
                            fontSize = 11.5.sp,
                            fontStyle = FontStyle.Italic,
                            color = primaryColor,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val metaParts = buildList {
                        if (clean.showStartDate && meta.startDateText.isNotBlank()) add(meta.startDateText)
                        if (clean.showNextMilestone && meta.nextMilestoneText.isNotBlank()) add(meta.nextMilestoneText)
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" • "),
                            fontSize = 10.5.sp,
                            color = secondaryColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (clean.showQuickActions && clean.quickActions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            clean.quickActions.forEach { action ->
                                Text(
                                    text = "${action.emoji} ${if (isEnglish) action.labelEn else action.labelVi}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderSetting(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = TextSubtlePlum)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary),
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchBox)
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, fontSize = 13.sp, color = TextDarkPlum)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Primary),
        )
    }
}

private fun pinFeedbackMessage(result: PinWidgetResult, isEnglish: Boolean): String = when (result) {
    PinWidgetResult.REQUESTED ->
        if (isEnglish) "Add widget prompt sent to your launcher!" else "Đã mở hộp thoại ghim Widget ra màn hình chính!"
    PinWidgetResult.UNSUPPORTED_LAUNCHER ->
        if (isEnglish) "Long-press your home screen > Widgets > InLove to add it." else "Nhấn giữ màn hình chính > Tiện ích (Widgets) > InLove để thêm."
}
