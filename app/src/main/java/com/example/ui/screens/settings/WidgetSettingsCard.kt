@file:Suppress("FunctionName")
package com.example.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SecondaryButton
import com.example.ui.designsystem.InLoveSpacing
import com.example.ui.designsystem.InLoveSurfaceCard
import com.example.ui.designsystem.InLoveTypography
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.Primary
import com.example.widget.CoupleWidgetStore
import com.example.widget.PinWidgetResult
import com.example.widget.WidgetPinHelper

@Composable
fun WidgetSettingsCard(
    isEnglish: Boolean,
    onOpenStudio: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var fallbackOnExpiry by remember {
        mutableStateOf(CoupleWidgetStore.loadConfig(context).fallbackToLoveDaysOnExpiry)
    }
    InLoveSurfaceCard(modifier = modifier, contentPadding = InLoveSpacing.Md) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Widgets,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = if (isEnglish) "Home Widget & Themes" else "Widget Màn Hình Chính & Khung Theme",
                style = InLoveTypography.SectionHeader.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isEnglish) {
                "Pick creative frames, write a love note, and add 1-tap app shortcuts right on your home screen."
            } else {
                "Tùy chỉnh khung trang trí, viết lời nhắn yêu thương và gắn phím tắt mở nhanh tính năng InLove."
            },
            style = InLoveTypography.CardSubtitle,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchBox),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (isEnglish) "Board -> Love Days after 24h" else "Bảng 24h tự về Đếm Ngày",
                style = InLoveTypography.CardSubtitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = fallbackOnExpiry,
                onCheckedChange = { checked ->
                    fallbackOnExpiry = checked
                    val current = CoupleWidgetStore.loadConfig(context)
                    CoupleWidgetStore.saveConfig(
                        context = context,
                        config = current.copy(fallbackToLoveDaysOnExpiry = checked),
                        refreshWidgets = true,
                    )
                },
                modifier = Modifier.testTag("switch_widget_board_fallback_settings"),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryGradientButton(
                text = if (isEnglish) "Customize" else "Thiết kế Widget",
                onClick = onOpenStudio,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTouchBox),
                testTag = "btn_open_widget_studio_settings",
            )
            SecondaryButton(
                text = if (isEnglish) "Pin" else "Ghim",
                icon = Icons.AutoMirrored.Filled.AddToHomeScreen,
                onClick = {
                    val res = WidgetPinHelper.requestPinCoupleWidget(context)
                    onShowToast(
                        when (res) {
                            PinWidgetResult.REQUESTED ->
                                if (isEnglish) "Pin widget prompt opened!" else "Đã mở hộp thoại ghim Widget!"
                            PinWidgetResult.UNSUPPORTED_LAUNCHER ->
                                if (isEnglish) "Long-press home screen > Widgets > InLove." else "Nhấn giữ màn hình chính > Tiện ích > InLove."
                        },
                    )
                },
                modifier = Modifier.heightIn(min = MinTouchBox),
                testTag = "btn_quick_pin_widget_settings",
            )
        }
    }
}
