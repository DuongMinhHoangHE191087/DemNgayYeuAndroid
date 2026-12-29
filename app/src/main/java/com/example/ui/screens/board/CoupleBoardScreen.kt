@file:Suppress("FunctionName")

package com.example.ui.screens.board

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.example.shared.board.BoardExpiry
import com.example.shared.board.BoardHitTest
import com.example.shared.board.BoardPolicy
import com.example.shared.board.QPoint
import com.example.shared.board.StrokeCodec
import com.example.ui.components.AppAlertDialog
import com.example.ui.components.SecondaryButton
import com.example.ui.components.pressClickable
import com.example.ui.designsystem.InLoveBorders
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveRadii
import com.example.ui.designsystem.InLoveSpacing
import com.example.ui.designsystem.InLoveStatusPill
import com.example.ui.designsystem.InLoveTextField
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.TextDarkPlum
import com.example.ui.theme.TextSubtlePlum
import com.example.ui.viewmodel.BoardAttribution
import com.example.ui.viewmodel.BoardTool
import com.example.ui.viewmodel.CoupleBoardViewModel
import com.example.widget.BoardBitmapRenderer
import com.example.widget.CoupleBoardWidgetProvider
import com.example.widget.PinWidgetResult
import com.example.widget.WidgetPinHelper
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The couple-board editor. Pro-only choices by a free user call [onProLocked] (the VM's own paywall event does too). */
@Composable
internal fun CoupleBoardScreen(
  vm: CoupleBoardViewModel,
  isPro: Boolean,
  en: Boolean,
  onClose: () -> Unit,
  onProLocked: () -> Unit,
) {
  val s = remember(en) { BoardStrings(en) }
  val ctx = LocalContext.current
  val scope = androidx.compose.runtime.rememberCoroutineScope()
  val state by vm.state.collectAsState()
  val renderNow by vm.renderNowMs.collectAsState()
  val snackbar = remember { SnackbarHostState() }
  var emoji by remember { mutableStateOf(BoardPolicy.FREE_EMOJI.first()) }
  var moreReactions by remember { mutableStateOf(false) }
  var textAt by remember { mutableStateOf<QPoint?>(null) }
  val onProLockedNow by rememberUpdatedState(onProLocked)
  val attribution = remember(state.draft, renderNow) { vm.attributionFor(state.draft, renderNow) }
  val remainingMs = remember(state.draft, renderNow) { BoardExpiry.remainingUntilEmptyMs(state.draft, renderNow) }

  LaunchedEffect(vm) { vm.events.collect { onProLockedNow() } }
  LaunchedEffect(state.message) {
    val m = state.message ?: return@LaunchedEffect
    snackbar.showSnackbar(s.message(m))
    vm.consumeMessage()
  }

  Scaffold(
    snackbarHost = { SnackbarHost(snackbar) },
    containerColor = InLoveColors.ScreenSurface,
  ) { inner ->
    Column(Modifier.fillMaxSize().padding(inner).padding(horizontal = InLoveSpacing.Sm)) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
          Icon(Icons.Filled.Close, contentDescription = s.close, tint = TextDarkPlum)
        }
        Text(
          s.title,
          modifier = Modifier.weight(1f),
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          color = TextDarkPlum,
        )
        IconButton(onClick = vm::saveKeepsake, modifier = Modifier.size(48.dp)) {
          Icon(Icons.Filled.Favorite, contentDescription = s.keepsake, tint = InLoveColors.RoseAccent)
        }
      }

      if (attribution != BoardAttribution.NONE || remainingMs != null) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = InLoveSpacing.Xxs),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (attribution != BoardAttribution.NONE) {
            InLoveStatusPill(
              text = s.attribution(attribution),
              containerColor = InLoveColors.RoseTint,
              contentColor = InLoveColors.RoseHighlight,
            )
          }
          remainingMs?.let { rem ->
            InLoveStatusPill(
              text = s.countdown(rem),
              containerColor = InLoveColors.WarmPearl,
              contentColor = TextDarkPlum,
            )
          }
        }
      }

      BoardCanvas(vm, state, renderNow, emoji, s) { textAt = it }

      Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = InLoveSpacing.Xs),
        verticalArrangement = Arrangement.spacedBy(InLoveSpacing.Xs),
      ) {
        state.partnerReaction?.let { Text(s.partnerReacted(it), fontSize = 14.sp, color = TextDarkPlum) }
        Row(
          Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(InLoveSpacing.Xxs),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val mine = state.myReaction
          for (e in BoardPolicy.WIDGET_REACTIONS + listOfNotNull(mine?.takeIf { it !in BoardPolicy.WIDGET_REACTIONS })) {
            ReactionButton(e, selected = mine == e) { vm.react(e) }
          }
          ReactionButton("…", selected = false, description = s.icon) { moreReactions = true }
        }
        Text(s.expiryNote, fontSize = 12.sp, color = TextSubtlePlum)
        Surface(
          shape = RoundedCornerShape(InLoveRadii.Card),
          color = InLoveColors.WarmPearl.copy(alpha = 0.93f),
          border = BorderStroke(InLoveBorders.Hairline, InLoveColors.BorderRose),
          shadowElevation = 3.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          BoardToolbar(
            vm = vm,
            state = state,
            isPro = isPro,
            s = s,
            pickedEmoji = emoji,
            onEmojiPicked = { emoji = it },
            onProLocked = onProLocked,
            modifier = Modifier.padding(InLoveSpacing.Sm),
          )
        }
      }

      val fontScale = LocalConfiguration.current.fontScale
      Surface(
        shape = RoundedCornerShape(InLoveRadii.Card),
        color = InLoveColors.WarmPearl.copy(alpha = 0.95f),
        border = BorderStroke(InLoveBorders.Hairline, InLoveColors.BorderRose),
        shadowElevation = 4.dp,
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = InLoveSpacing.Xxs),
      ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
          val compactFooter = maxWidth < 380.dp || fontScale >= 1.35f
          val onPinWidget = {
            if (state.hasUnsent && !state.sending) vm.send()
            CoupleBoardWidgetProvider.refresh(ctx)
            val res = WidgetPinHelper.requestPinBoardWidget(ctx)
            scope.launch {
              snackbar.showSnackbar(
                when (res) {
                  PinWidgetResult.REQUESTED ->
                    if (en) "Board synced — confirm adding the 24h widget!" else "Đã đồng bộ bảng — xác nhận ghim Widget 24h nhé!"
                  PinWidgetResult.UNSUPPORTED_LAUNCHER ->
                    if (en) "Board synced! Long-press home screen > Widgets > InLove." else "Đã đồng bộ! Nhấn giữ màn hình chính > Tiện ích > InLove."
                },
              )
            }
            Unit
          }
          if (compactFooter) {
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = vm::send,
                enabled = state.hasUnsent && !state.sending,
                modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchBox),
              ) { Text(if (state.sending) s.sending else s.send) }
              SecondaryButton(
                text = s.sendToWidgetCta,
                onClick = onPinWidget,
                modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchBox),
                testTag = "btn_pin_board_cta",
              )
            }
          } else {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Button(
                onClick = vm::send,
                enabled = state.hasUnsent && !state.sending,
                modifier = Modifier.weight(1f).heightIn(min = MinTouchBox),
              ) { Text(if (state.sending) s.sending else s.send) }
              SecondaryButton(
                text = s.sendToWidgetCta,
                onClick = onPinWidget,
                modifier = Modifier.weight(1.4f).heightIn(min = MinTouchBox),
                testTag = "btn_pin_board_cta",
              )
            }
          }
        }
      }
    }
  }

  if (moreReactions) {
    EmojiPickerSheet(
      isPro = isPro,
      s = s,
      onPick = {
        moreReactions = false
        vm.react(it)
      },
      onProLocked = {
        moreReactions = false
        onProLocked()
      },
      onDismiss = { moreReactions = false },
    )
  }

  textAt?.let { at ->
    TextInputDialog(
      s = s,
      onDismiss = { textAt = null },
      onConfirm = {
        vm.addText(it, at.x, at.y)
        textAt = null
      },
    )
  }
}

@Composable
private fun ReactionButton(emoji: String, selected: Boolean, description: String = emoji, onClick: () -> Unit) {
  Box(
    Modifier
      .size(48.dp)
      .clip(CircleShape)
      .background(if (selected) InLoveColors.RoseTintHigh else Color.Transparent)
      .semantics { contentDescription = description }
      .pressClickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) { Text(emoji, fontSize = 24.sp) }
}

@Composable
private fun TextInputDialog(s: BoardStrings, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
  var value by remember { mutableStateOf("") }
  AppAlertDialog(
    onDismissRequest = onDismiss,
    scrollableText = false,
    title = { Text(s.text) },
    text = {
      InLoveTextField(
        value = value,
        onValueChange = { value = it.take(BoardPolicy.MAX_TEXT) },
        label = s.text,
        placeholder = s.textHint,
        singleLine = false,
        maxLines = 3,
      )
    },
    confirmButton = {
      TextButton(onClick = { onConfirm(value) }, enabled = value.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Filled.Check, contentDescription = s.text)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.close) }
    },
  )
}

/**
 * Square drawing surface: the committed layer is one bitmap from [BoardBitmapRenderer]; the stroke being drawn
 * is a Compose path on top until the finger lifts.
 */
@Composable
private fun BoardCanvas(
  vm: CoupleBoardViewModel,
  state: com.example.ui.viewmodel.CoupleBoardUiState,
  renderNow: Long,
  emoji: String,
  s: BoardStrings,
  onTextTap: (QPoint) -> Unit,
) {
  val ctx = LocalContext.current
  val renderer = remember { BoardBitmapRenderer.create(ctx) }
  var boardPx by remember { mutableIntStateOf(0) }
  val image = remember(state.draft, boardPx, renderNow) {
    if (boardPx > 0) renderer.render(state.draft, renderNow, boardPx).asImageBitmap() else null
  }
  val live = remember { mutableStateListOf<Offset>() }
  val livePath = remember { Path() }
  val chalkDash = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f) }
  val cur by rememberUpdatedState(state)
  val nowRef by rememberUpdatedState(renderNow)
  val emojiRef by rememberUpdatedState(emoji)
  val onTextTapRef by rememberUpdatedState(onTextTap)
  val empty = BoardExpiry.visible(state.draft, renderNow).elements.isEmpty()
  val penColor = Color(state.color.toColorInt())

  Box(
    Modifier
      .fillMaxWidth()
      .aspectRatio(1f)
      .clip(RoundedCornerShape(12.dp))
      .onSizeChanged { boardPx = it.width }
      .semantics { contentDescription = s.title }
      .pointerInput(state.tool) {
        val extent = size.width.toFloat()
        fun qp(o: Offset) = QPoint(StrokeCodec.quantize(o.x, extent), StrokeCodec.quantize(o.y, extent))
        when (cur.tool) {
          BoardTool.PEN -> detectDragGestures(
            onDragStart = { live.clear(); live.add(it) },
            onDrag = { change, _ ->
              change.consume()
              live.add(change.position)
            },
            onDragEnd = {
              vm.addStroke(live.map(::qp))
              live.clear()
            },
            onDragCancel = { live.clear() },
          )
          BoardTool.MOVE -> {
            var id: String? = null
            var from = QPoint(0, 0)
            detectDragGestures(
              onDragStart = {
                from = qp(it)
                id = BoardHitTest.hit(BoardExpiry.visible(cur.draft, nowRef), from.x, from.y)
                live.clear()
                if (id != null) live.add(it)
              },
              onDrag = { change, _ ->
                change.consume()
                if (live.isNotEmpty()) live[0] = change.position
              },
              onDragEnd = {
                val e = id?.let { cur.draft.elements[it] }
                val to = live.firstOrNull()?.let(::qp)
                if (e != null && to != null) vm.moveElement(id!!, (e.x ?: 0) + to.x - from.x, (e.y ?: 0) + to.y - from.y)
                live.clear()
              },
              onDragCancel = { live.clear() },
            )
          }
          else -> Unit
        }
      }
      .pointerInput(state.tool) {
        val extent = size.width.toFloat()
        detectTapGestures { o ->
          val p = QPoint(StrokeCodec.quantize(o.x, extent), StrokeCodec.quantize(o.y, extent))
          when (cur.tool) {
            BoardTool.PEN -> vm.addStroke(listOf(p))
            BoardTool.ERASER -> vm.eraseAt(p.x, p.y)
            BoardTool.TEXT -> onTextTapRef(p)
            BoardTool.ICON -> vm.addIcon(emojiRef, p.x, p.y)
            BoardTool.MOVE -> Unit
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(Modifier.fillMaxSize()) {
      image?.let { drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())) }
      if (live.isEmpty()) return@Canvas
      if (cur.tool == BoardTool.MOVE) {
        drawCircle(Color.White, radius = 28.dp.toPx(), center = live[0], style = Stroke(width = 3.dp.toPx()))
      } else {
        val width = (BoardPolicy.strokeWidthUnits(cur.widthLevel) * size.width / 1024f).coerceAtLeast(1f)
        livePath.reset()
        livePath.moveTo(live[0].x, live[0].y)
        if (live.size == 1) {
          livePath.lineTo(live[0].x, live[0].y)
        } else {
          for (i in 1 until live.size - 1) {
            val midX = (live[i].x + live[i + 1].x) * 0.5f
            val midY = (live[i].y + live[i + 1].y) * 0.5f
            livePath.quadraticTo(live[i].x, live[i].y, midX, midY)
          }
          val lastPt = live[live.size - 1]
          livePath.lineTo(lastPt.x, lastPt.y)
        }
        when (cur.brush) {
          "marker" -> drawPath(
            path = livePath,
            color = penColor.copy(alpha = 0.6f),
            style = Stroke(width = width * 1.6f, cap = StrokeCap.Square, join = StrokeJoin.Round),
          )
          "neon" -> {
            drawPath(
              path = livePath,
              color = penColor.copy(alpha = 0.42f),
              style = Stroke(width = width * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
              path = livePath,
              color = Color.White,
              style = Stroke(width = (width * 0.45f).coerceAtLeast(1f), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
          "chalk" -> drawPath(
            path = livePath,
            color = penColor.copy(alpha = 0.8f),
            style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = chalkDash),
          )
          else -> drawPath(
            path = livePath,
            color = penColor,
            style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }
      }
    }
    if (empty) {
      Text(
        s.empty,
        modifier = Modifier.padding(InLoveSpacing.Lg),
        color = Color.White.copy(alpha = 0.75f),
        fontSize = 16.sp,
        textAlign = TextAlign.Center,
      )
    }
  }
}
