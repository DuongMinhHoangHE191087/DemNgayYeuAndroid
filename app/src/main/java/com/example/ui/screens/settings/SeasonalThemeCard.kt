@file:Suppress("FunctionName")
package com.example.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.SecondaryButton
import com.example.ui.components.pressClickable
import com.example.ui.designsystem.InLoveBorders
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveRadii
import com.example.ui.designsystem.InLoveStatusPill
import com.example.ui.designsystem.InLoveSurfaceCard
import com.example.ui.designsystem.InLoveTypography
import com.example.ui.theme.InLoveThemeMode
import com.example.ui.theme.LocalSeasonalTheme
import com.example.ui.theme.MinTouchBox
import com.example.ui.viewmodel.InLoveViewModel

@Composable
fun SettingsSeasonalThemeSection(viewModel: InLoveViewModel, isEnglish: Boolean) {
  val themeMode by viewModel.themeMode.collectAsState()
  val christmasFrameEnabled by viewModel.christmasHeroFrameEnabled.collectAsState()
  SeasonalThemeSettingsCard(
    currentMode = themeMode,
    christmasFrameEnabled = christmasFrameEnabled,
    isEnglish = isEnglish,
    onSelectMode = { viewModel.setThemeMode(it) },
    onToggleChristmasFrame = { viewModel.setChristmasHeroFrameEnabled(it) },
    onPickChristmasWallpaper = { viewModel.openWallpaperDialog() },
  )
}

@Composable
fun HomeSeasonalThemeChip(
  currentMode: InLoveThemeMode,
  isEnglish: Boolean,
  onToggleMode: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isChristmas = currentMode == InLoveThemeMode.COZY_CHRISTMAS
  val seasonal = LocalSeasonalTheme.current
  Surface(
    shape = RoundedCornerShape(InLoveRadii.Pill),
    color = if (isChristmas) seasonal.pineTint else Color.White.copy(alpha = 0.94f),
    border = BorderStroke(
      width = if (isChristmas) InLoveBorders.Emphasis else InLoveBorders.Hairline,
      color = if (isChristmas) seasonal.frameBorderColor else InLoveColors.BorderDelicate,
    ),
    modifier = modifier
      .heightIn(min = MinTouchBox)
      .pressClickable(onClick = onToggleMode)
      .testTag("btn_home_theme_switcher"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = if (isChristmas) Icons.Filled.AcUnit else Icons.Filled.AutoAwesome,
        contentDescription = null,
        tint = if (isChristmas) seasonal.accentHighlight else InLoveColors.RoseHighlight,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = when {
          isChristmas && isEnglish -> "Cozy Christmas · Tap for Rose"
          isChristmas -> "Noel Ấm Áp · Đổi Hồng"
          isEnglish -> "Try Cozy Christmas 2026"
          else -> "Thử giao diện Noel Ấm Áp"
        },
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (isChristmas) seasonal.accentHighlight else InLoveColors.RoseHighlight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Seasonal appearance switcher allowing couples to toggle between Romantic Rose and Cozy Christmas,
 * control the pine-gold hero & board frame, and jump straight to Christmas wallpaper presets.
 */
@Composable
fun SeasonalThemeSettingsCard(
  currentMode: InLoveThemeMode,
  christmasFrameEnabled: Boolean,
  isEnglish: Boolean,
  onSelectMode: (InLoveThemeMode) -> Unit,
  onToggleChristmasFrame: (Boolean) -> Unit,
  onPickChristmasWallpaper: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val seasonal = LocalSeasonalTheme.current
  val isChristmas = currentMode == InLoveThemeMode.COZY_CHRISTMAS

  InLoveSurfaceCard(
    modifier = modifier
      .fillMaxWidth()
      .testTag("settings_seasonal_theme_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (isEnglish) "Seasonal Theme" else "Giao diện theo mùa",
          style = InLoveTypography.CardTitle.copy(color = seasonal.accentHighlight),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = if (isEnglish) {
            "Switch between signature Rose and Cozy Christmas 2026"
          } else {
            "Đổi nhanh giữa Hồng Lãng Mạn và Noel Ấm Áp 2026"
          },
          style = InLoveTypography.CardSubtitle,
        )
      }
      if (isChristmas) {
        Spacer(modifier = Modifier.width(8.dp))
        InLoveStatusPill(
          text = if (isEnglish) "Cozy Xmas" else "Noel Ấm Áp",
          icon = Icons.Filled.AcUnit,
          containerColor = seasonal.pineTint,
          contentColor = seasonal.accentHighlight,
          borderColor = seasonal.pineAccent.copy(alpha = 0.35f),
          modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("seasonal_active_pill"),
        )
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      ThemeModePillOption(
        label = if (isEnglish) "Romantic Rose" else "Hồng Lãng Mạn",
        icon = Icons.Filled.Favorite,
        selected = !isChristmas,
        activeColor = InLoveColors.RoseAccent,
        onClick = { onSelectMode(InLoveThemeMode.ROMANTIC_ROSE) },
        modifier = Modifier.weight(1f).testTag("btn_theme_mode_rose"),
      )
      ThemeModePillOption(
        label = if (isEnglish) "Cozy Christmas" else "Noel Ấm Áp",
        icon = Icons.Filled.AcUnit,
        selected = isChristmas,
        activeColor = Color(0xFF14532D),
        onClick = { onSelectMode(InLoveThemeMode.COZY_CHRISTMAS) },
        modifier = Modifier.weight(1f).testTag("btn_theme_mode_christmas"),
      )
    }

    AnimatedVisibility(
      visible = isChristmas,
      enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
        expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy)),
      exit = fadeOut() + shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.AutoAwesome,
              contentDescription = null,
              tint = seasonal.goldAccent,
              modifier = Modifier.size(18.dp),
            )
            Column {
              Text(
                text = if (isEnglish) "Pine & gold Hero/Board frame" else "Khung viền Thông & Vàng",
                style = InLoveTypography.CardTitle.copy(fontSize = 13.5.sp),
              )
              Text(
                text = if (isEnglish) "Festive ring on Love Counter & Board" else "Viền lễ hội quanh Trái tim & Bảng đôi",
                style = InLoveTypography.CardSubtitle.copy(fontSize = 11.5.sp),
              )
            }
          }
          Switch(
            checked = christmasFrameEnabled,
            onCheckedChange = onToggleChristmasFrame,
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = seasonal.pineAccent,
            ),
            modifier = Modifier.testTag("switch_christmas_hero_frame"),
          )
        }

        Spacer(modifier = Modifier.height(10.dp))

        SecondaryButton(
          text = if (isEnglish) "Browse Christmas wallpapers" else "Chọn hình nền Noel 2026",
          icon = Icons.Filled.Wallpaper,
          onClick = onPickChristmasWallpaper,
          modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchBox),
          testTag = "btn_open_christmas_wallpapers",
        )
      }
    }
  }
}

@Composable
private fun ThemeModePillOption(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  activeColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(InLoveRadii.Chip),
    color = if (selected) activeColor else InLoveColors.RoseTint,
    border = BorderStroke(
      width = if (selected) InLoveBorders.Emphasis else InLoveBorders.Hairline,
      color = if (selected) activeColor else InLoveColors.BorderDelicate,
    ),
    modifier = modifier
      .heightIn(min = MinTouchBox)
      .pressClickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) Color.White else InLoveColors.TextPrimary,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        color = if (selected) Color.White else InLoveColors.TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
