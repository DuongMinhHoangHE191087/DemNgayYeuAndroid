@file:Suppress("FunctionName")
package com.example.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.prompts.DailyCoupleQuestionState
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SecondaryButton
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveStatusPill
import com.example.ui.designsystem.InLoveSurfaceCard
import com.example.ui.designsystem.InLoveTextField
import com.example.ui.designsystem.InLoveTintedCard
import com.example.ui.designsystem.InLoveTypography
import com.example.ui.theme.InLoveFonts
import com.example.ui.theme.LocalSeasonalTheme
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.Primary
import com.example.ui.theme.TextDarkPlum
import com.example.ui.theme.TextSubtlePlum

private const val MAX_DAILY_ANSWER_LEN = 280
private const val MAX_PARTNER_NOTE_LEN = 180

/**
 * Daily Couple Question Card rotating 1 curated bilingual prompt per day, persisting local answers
 * with a streak counter and offering a 1-tap bridge to save answers into Memories.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyCoupleQuestionCard(
  state: DailyCoupleQuestionState,
  isEnglish: Boolean,
  meLabel: String,
  partnerLabel: String,
  onSaveAnswer: (answer: String, partnerNote: String) -> Unit,
  onSaveToMemory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isEditing by remember(state.dateIso) { mutableStateOf(false) }
  var answerDraft by remember(state.dateIso, state.myAnswer) { mutableStateOf(state.myAnswer) }
  var partnerDraft by remember(state.dateIso, state.partnerPreviewNote) {
    mutableStateOf(state.partnerPreviewNote)
  }
  var validationError by remember(state.dateIso) { mutableStateOf<String?>(null) }

  val categoryLabel = if (isEnglish) state.question.category.labelEn else state.question.category.labelVi
  val promptText = if (isEnglish) state.question.promptEn else state.question.promptVi
  val hasSavedAnswer = state.myAnswer.isNotBlank()
  val seasonal = LocalSeasonalTheme.current

  InLoveSurfaceCard(
    borderColor = if (seasonal.isCozyChristmas) seasonal.frameBorderColor else InLoveColors.BorderDelicate,
    modifier = modifier
      .fillMaxWidth()
      .testTag("daily_couple_question_card"),
  ) {
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      InLoveStatusPill(
        text = if (isEnglish) "Daily Question · $categoryLabel" else "Hỏi đáp mỗi ngày · $categoryLabel",
        containerColor = if (seasonal.isCozyChristmas) seasonal.pineTint else InLoveColors.RoseTint,
        contentColor = if (seasonal.isCozyChristmas) seasonal.accentHighlight else InLoveColors.RoseHighlight,
        icon = Icons.Filled.QuestionAnswer,
        modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("daily_question_category_pill"),
      )
      if (state.streakDays > 0) {
        InLoveStatusPill(
          text = if (isEnglish) "${state.streakDays}d streak" else "Chuỗi ${state.streakDays} ngày",
          containerColor = InLoveColors.WarningBg,
          contentColor = InLoveColors.WarningText,
          icon = Icons.Filled.LocalFireDepartment,
          modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("daily_question_streak_pill"),
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Text(
      text = promptText,
      fontFamily = InLoveFonts.DisplaySerif,
      fontSize = 17.sp,
      fontWeight = FontWeight.SemiBold,
      lineHeight = 24.sp,
      color = TextDarkPlum,
      modifier = Modifier.testTag("daily_question_prompt_text"),
    )

    AnimatedVisibility(
      visible = hasSavedAnswer && !isEditing,
      enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
        expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy)),
      exit = fadeOut() + shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        InLoveTintedCard(
          modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("daily_question_saved_answer"),
        ) {
          Text(
            text = if (isEnglish) "$meLabel's note" else "Chia sẻ của $meLabel",
            style = InLoveTypography.CardTitle.copy(fontSize = 12.sp, color = InLoveColors.RoseHighlight),
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = state.myAnswer,
            style = InLoveTypography.CardBody.copy(fontSize = 13.5.sp, color = TextDarkPlum),
          )
          if (state.partnerPreviewNote.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "$partnerLabel: ${state.partnerPreviewNote}",
                style = InLoveTypography.CardSubtitle.copy(fontSize = 12.5.sp, color = TextSubtlePlum),
                modifier = Modifier.testTag("daily_question_partner_preview"),
              )
            }
          } else {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = if (isEnglish) {
                "Waiting for $partnerLabel's reply — tap Edit to add a note together."
              } else {
                "Chờ hồi âm từ $partnerLabel — chạm Chỉnh sửa để ghi thêm lời nhắn."
              },
              style = InLoveTypography.CardSubtitle.copy(fontSize = 11.5.sp, color = InLoveColors.TextSecondary),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          PrimaryGradientButton(
            text = when {
              state.savedToMemory -> if (isEnglish) "Saved in Memories" else "Đã lưu Kỷ niệm"
              isEnglish -> "Save to Memory"
              else -> "Lưu vào Kỷ niệm"
            },
            onClick = onSaveToMemory,
            icon = if (state.savedToMemory) Icons.Filled.BookmarkAdded else Icons.Filled.Bookmarks,
            modifier = Modifier.weight(1.35f).heightIn(min = MinTouchBox),
            testTag = "btn_daily_question_save_memory",
          )
          SecondaryButton(
            text = if (isEnglish) "Edit" else "Chỉnh sửa",
            onClick = {
              answerDraft = state.myAnswer
              partnerDraft = state.partnerPreviewNote
              validationError = null
              isEditing = true
            },
            icon = Icons.Filled.Edit,
            modifier = Modifier.weight(1f).heightIn(min = MinTouchBox),
            testTag = "btn_daily_question_edit",
          )
        }
      }
    }

    AnimatedVisibility(
      visible = isEditing,
      enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
        expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy)),
      exit = fadeOut() + shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy)),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        InLoveTextField(
          value = answerDraft,
          onValueChange = {
            answerDraft = it.take(MAX_DAILY_ANSWER_LEN)
            if (validationError != null) validationError = null
          },
          label = if (isEnglish) "Your answer" else "Câu trả lời của bạn",
          placeholder = if (isEnglish) "Write a warm memory or honest thought..." else "Viết một suy nghĩ thật lòng hôm nay...",
          singleLine = false,
          maxLines = 4,
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
          testTag = "input_daily_question_answer",
        )
        InLoveTextField(
          value = partnerDraft,
          onValueChange = { partnerDraft = it.take(MAX_PARTNER_NOTE_LEN) },
          label = if (isEnglish) "$partnerLabel's note (optional)" else "Lời nhắn của $partnerLabel (tuỳ chọn)",
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          testTag = "input_daily_partner_note",
        )
        validationError?.let { err ->
          Text(
            text = err,
            fontSize = 12.sp,
            color = InLoveColors.DangerText,
            modifier = Modifier.testTag("daily_question_error"),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          SecondaryButton(
            text = if (isEnglish) "Cancel" else "Huỷ",
            onClick = {
              answerDraft = state.myAnswer
              partnerDraft = state.partnerPreviewNote
              validationError = null
              isEditing = false
            },
            modifier = Modifier.weight(1f).heightIn(min = MinTouchBox),
            testTag = "btn_daily_question_cancel",
          )
          PrimaryGradientButton(
            text = if (isEnglish) "Save answer" else "Lưu câu trả lời",
            onClick = {
              val trimmed = answerDraft.trim()
              if (trimmed.isEmpty()) {
                validationError = if (isEnglish) {
                  "Please write a short answer before saving."
                } else {
                  "Hãy viết vài chữ trước khi lưu nhé."
                }
              } else {
                onSaveAnswer(trimmed, partnerDraft.trim())
                validationError = null
                isEditing = false
              }
            },
            modifier = Modifier.weight(1.3f).heightIn(min = MinTouchBox),
            testTag = "btn_daily_question_save",
          )
        }
      }
    }

    if (!hasSavedAnswer && !isEditing) {
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = if (isEnglish) {
          "One short question each day to keep your story alive."
        } else {
          "Mỗi ngày một câu hỏi nhỏ để hai bạn hiểu và thương nhau hơn."
        },
        style = InLoveTypography.CardSubtitle.copy(fontSize = 12.5.sp, color = TextSubtlePlum),
      )
      Spacer(modifier = Modifier.height(10.dp))
      PrimaryGradientButton(
        text = if (isEnglish) "Answer today's question" else "Trả lời câu hỏi hôm nay",
        onClick = {
          answerDraft = ""
          partnerDraft = state.partnerPreviewNote
          validationError = null
          isEditing = true
        },
        icon = Icons.Filled.Edit,
        modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchBox),
        testTag = "btn_daily_question_answer",
      )
    }
  }
}
