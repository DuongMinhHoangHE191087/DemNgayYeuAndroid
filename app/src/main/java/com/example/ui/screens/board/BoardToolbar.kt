@file:Suppress("FunctionName")
@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens.board

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.example.R
import com.example.shared.board.BoardPolicy
import com.example.ui.components.pressClickable
import com.example.ui.designsystem.InLoveChoiceChip
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveSheetModal
import com.example.ui.designsystem.InLoveSpacing
import com.example.ui.theme.Primary
import com.example.ui.theme.TextDarkPlum
import com.example.ui.viewmodel.BoardTool
import com.example.ui.viewmodel.CoupleBoardUiState
import com.example.ui.viewmodel.CoupleBoardViewModel

/** Extra pen colors for Pro (UI only; the server accepts any #RRGGBB for Pro). */
internal val PRO_PALETTE = listOf(
  "#FF0000", "#FF7A00", "#FFE600", "#8BC34A", "#00BFA5", "#00B0FF", "#2962FF", "#6200EA", "#D500F9",
  "#FF4081", "#F8BBD0", "#FFE0B2", "#C8E6C9", "#B3E5FC", "#D1C4E9", "#BDBDBD", "#795548", "#212121",
)

/** Pro emoji per pack: six packs of 21, named by R.array.board_emoji_packs. */
private const val PACK_SIZE = 21

internal fun proEmojiPacks(): List<List<String>> = BoardPolicy.PRO_EMOJI.chunked(PACK_SIZE)

/**
 * Tool, color, width, brush, frame and background pickers. Every Pro-only item stays visible and
 * tappable; a free user's tap calls [onProLocked] instead of changing the setting.
 */
@Composable
internal fun BoardToolbar(
  vm: CoupleBoardViewModel,
  state: CoupleBoardUiState,
  isPro: Boolean,
  s: BoardStrings,
  pickedEmoji: String,
  onEmojiPicked: (String) -> Unit,
  onProLocked: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showEmoji by remember { mutableStateOf(false) }

  @Composable
  fun Pick(label: String, selected: Boolean, proItem: Boolean, onPick: () -> Unit) {
    val locked = proItem && !isPro
    InLoveChoiceChip(
      label = label,
      selected = selected,
      onClick = if (locked) onProLocked else onPick,
      icon = if (locked) Icons.Filled.Lock else null,
      modifier = if (locked) Modifier.semantics { stateDescription = s.proOnly } else Modifier,
    )
  }

  Column(modifier, verticalArrangement = Arrangement.spacedBy(InLoveSpacing.Xs)) {
    ScrollRow {
      Pick(s.pen, state.tool == BoardTool.PEN, false) { vm.setTool(BoardTool.PEN) }
      Pick(s.eraser, state.tool == BoardTool.ERASER, false) { vm.setTool(BoardTool.ERASER) }
      Pick(s.text, state.tool == BoardTool.TEXT, false) { vm.setTool(BoardTool.TEXT) }
      InLoveChoiceChip(
        label = "${s.icon} $pickedEmoji",
        selected = state.tool == BoardTool.ICON,
        onClick = {
          vm.setTool(BoardTool.ICON)
          showEmoji = true
        },
      )
      Pick(s.move, state.tool == BoardTool.MOVE, false) { vm.setTool(BoardTool.MOVE) }
      TextButton(onClick = vm::undo, enabled = state.canUndo, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.undo) }
      TextButton(onClick = vm::redo, enabled = state.canRedo, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.redo) }
      TextButton(
        onClick = vm::clearBoard,
        enabled = state.draft.elements.isNotEmpty(),
        modifier = Modifier.heightIn(min = 48.dp),
      ) { Text(s.clear) }
    }

    ScrollRow {
      for (hex in BoardPolicy.FREE_COLORS + PRO_PALETTE) {
        val locked = !isPro && hex !in BoardPolicy.FREE_COLORS
        Swatch(
          hex = hex,
          selected = state.color.equals(hex, ignoreCase = true),
          locked = locked,
          description = if (locked) "${s.colorName(hex)}, ${s.proOnly}" else s.colorName(hex),
          onClick = if (locked) onProLocked else ({ vm.setColor(hex) }),
        )
      }
    }

    ScrollRow {
      for (level in 1..5) {
        Pick("$level", state.widthLevel == level, level !in BoardPolicy.FREE_WIDTHS) { vm.setWidth(level) }
      }
      for (id in BoardPolicy.FREE_BRUSHES + BoardPolicy.PRO_BRUSHES) {
        Pick(s.brush(id), state.brush == id, id in BoardPolicy.PRO_BRUSHES) { vm.setBrush(id) }
      }
    }

    LabeledRow(s.frame) {
      for (id in BoardPolicy.FREE_FRAMES + BoardPolicy.PRO_FRAMES) {
        Pick(s.frameName(id), state.draft.frameId == id, BoardPolicy.isProFrame(id)) { vm.setFrame(id) }
      }
    }

    LabeledRow(s.background) {
      for (id in BoardPolicy.FREE_BACKGROUNDS + BoardPolicy.PRO_BACKGROUNDS) {
        Pick(s.backgroundName(id), state.draft.background == id, BoardPolicy.isProBackground(id)) { vm.setBackground(id) }
      }
    }
  }

  if (showEmoji) {
    EmojiPickerSheet(
      isPro = isPro,
      s = s,
      onPick = {
        showEmoji = false
        onEmojiPicked(it)
      },
      onProLocked = {
        showEmoji = false
        onProLocked()
      },
      onDismiss = { showEmoji = false },
    )
  }
}

@Composable
private fun ScrollRow(content: @Composable () -> Unit) {
  Row(
    Modifier.horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(InLoveSpacing.Xs),
    verticalAlignment = Alignment.CenterVertically,
  ) { content() }
}

@Composable
private fun LabeledRow(label: String, content: @Composable () -> Unit) {
  ScrollRow {
    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextDarkPlum)
    content()
  }
}

@Composable
private fun Swatch(hex: String, selected: Boolean, locked: Boolean, description: String, onClick: () -> Unit) {
  Box(
    Modifier
      .size(48.dp)
      .semantics { contentDescription = description }
      .pressClickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      Modifier
        .size(30.dp)
        .clip(CircleShape)
        .background(Color(hex.toColorInt()))
        .border(BorderStroke(if (selected) 3.dp else 1.dp, if (selected) Primary else InLoveColors.InputBorder), CircleShape),
    )
    if (locked) LockBadge(Modifier.align(Alignment.BottomEnd))
  }
}

@Composable
private fun LockBadge(modifier: Modifier = Modifier) {
  Box(modifier.size(16.dp).clip(CircleShape).background(InLoveColors.WarmPearl), contentAlignment = Alignment.Center) {
    Icon(Icons.Filled.Lock, contentDescription = null, tint = TextDarkPlum, modifier = Modifier.size(11.dp))
  }
}

/** Free emoji first, then the Pro emoji in packs. Used for stickers and for the "more reactions" picker. */
@Composable
internal fun EmojiPickerSheet(
  isPro: Boolean,
  s: BoardStrings,
  onPick: (String) -> Unit,
  onProLocked: () -> Unit,
  onDismiss: () -> Unit,
) {
  InLoveSheetModal(
    title = s.icon,
    icon = Icons.Filled.Favorite,
    onDismiss = onDismiss,
    closeContentDescription = s.close,
  ) {
    EmojiGrid(BoardPolicy.FREE_EMOJI, locked = false, onClick = onPick)
    val names = stringArrayResource(R.array.board_emoji_packs)
    for ((i, pack) in proEmojiPacks().withIndex()) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(InLoveSpacing.Xxs)) {
        if (!isPro) Icon(Icons.Filled.Lock, contentDescription = null, tint = TextDarkPlum, modifier = Modifier.size(14.dp))
        Text(if (isPro) names[i] else "${names[i]} · ${s.proOnly}", fontSize = 12.sp, color = TextDarkPlum)
      }
      EmojiGrid(pack, locked = !isPro, onClick = if (isPro) onPick else ({ onProLocked() }))
    }
  }
}

@Composable
private fun EmojiGrid(emoji: List<String>, locked: Boolean, onClick: (String) -> Unit) {
  FlowRow(Modifier.padding(vertical = InLoveSpacing.Xxs)) {
    for (e in emoji) {
      Box(
        Modifier.size(48.dp).pressClickable(role = Role.Button, onClick = { onClick(e) }),
        contentAlignment = Alignment.Center,
      ) {
        Text(e, fontSize = 26.sp)
        if (locked) LockBadge(Modifier.align(Alignment.BottomEnd))
      }
    }
  }
}
