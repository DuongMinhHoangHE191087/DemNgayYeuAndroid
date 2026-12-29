@file:Suppress("FunctionName")
package com.example.ui.screens.settings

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.feedback.FeedbackReceiptStore
import com.example.data.feedback.FeedbackTicketClient
import com.example.data.feedback.FeedbackTicketReceipt
import com.example.ui.components.SecondaryButton
import com.example.ui.designsystem.InLoveBorders
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveRadii
import com.example.ui.designsystem.InLoveSpacing
import com.example.ui.designsystem.InLoveStatusPill
import com.example.ui.designsystem.InLoveSurfaceCard
import com.example.ui.designsystem.InLoveTintedCard
import com.example.ui.designsystem.InLoveTypography
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.Primary
import com.example.ui.theme.TextDarkPlum

/**
 * Settings card providing 1-tap access to the InLove structured bug-report & support ticket sheet.
 */
@Composable
fun SupportTicketSettingsCard(
    isEnglish: Boolean,
    supportCode: String = "",
    loveDays: Int = 0,
    isVip: Boolean = false,
    isOnline: Boolean = true,
    onShowToast: (String) -> Unit = {},
    feedbackClient: FeedbackTicketClient? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val receiptStore = remember(context) {
        FeedbackReceiptStore(
            context.applicationContext.getSharedPreferences("inlove_feedback_receipts", android.content.Context.MODE_PRIVATE)
        )
    }
    var receipts by remember { mutableStateOf(receiptStore.loadAll()) }
    var showTicketSheet by remember { mutableStateOf(false) }

    val latest: FeedbackTicketReceipt? = receipts.firstOrNull()

    InLoveSurfaceCard(
        modifier = modifier.testTag("settings_support_ticket_card"),
        contentPadding = InLoveSpacing.Md,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.BugReport,
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = if (isEnglish) "Support & Bug Report" else "Hỗ trợ & Báo lỗi",
                    style = InLoveTypography.SectionHeader.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.Bold,
                )
            }
            if (latest != null) {
                InLoveStatusPill(
                    text = latest.ticketCode,
                    icon = Icons.Filled.ConfirmationNumber,
                    containerColor = InLoveColors.RoseTint,
                    contentColor = InLoveColors.RoseHighlight,
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isEnglish) {
                "Send a structured support ticket or track your existing ticket code."
            } else {
                "Gửi báo lỗi chi tiết kèm thông số thiết bị hoặc tra cứu mã phiếu hỗ trợ."
            },
            style = InLoveTypography.CardSubtitle,
        )
        Spacer(modifier = Modifier.height(8.dp))
        SecondaryButton(
            text = if (isEnglish) "Report Issue / Support Ticket" else "Gửi phiếu hỗ trợ / Báo lỗi",
            icon = Icons.Filled.ChevronRight,
            onClick = { showTicketSheet = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchBox),
            testTag = "btn_open_support_ticket",
        )
    }

    if (showTicketSheet) {
        SupportTicketSheet(
            isEnglish = isEnglish,
            defaultSupportCode = supportCode,
            loveDays = loveDays,
            isVip = isVip,
            isOnline = isOnline,
            receiptStore = receiptStore,
            initialReceipts = receipts,
            onReceiptsChanged = { receipts = it },
            onShowToast = onShowToast,
            clientOverride = feedbackClient,
            onDismiss = { showTicketSheet = false },
        )
    }
}

@Composable
internal fun ReceiptSuccessCard(
    receipt: FeedbackTicketReceipt,
    isEnglish: Boolean,
    copied: Boolean,
    isRefreshing: Boolean,
    onCopy: () -> Unit,
    onRefresh: () -> Unit,
    onNewTicket: () -> Unit,
) {
    InLoveTintedCard(
        containerColor = InLoveColors.SuccessBg,
        borderColor = InLoveColors.SuccessBorder,
        modifier = Modifier.testTag("ticket_receipt_card"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = InLoveColors.SuccessText,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = if (isEnglish) "Ticket Received!" else "Đã tiếp nhận phiếu hỗ trợ!",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = InLoveColors.SuccessText,
            )
        }
        Text(
            text = receipt.ticketCode,
            style = InLoveTypography.ChapterHeadline.copy(
                fontFeatureSettings = "tnum",
                color = TextDarkPlum,
            ),
            modifier = Modifier.testTag("ticket_receipt_code"),
        )
        InLoveStatusPill(
            text = if (isEnglish) "Status: ${receipt.status}" else "Trạng thái: ${receipt.status}",
            containerColor = Color.White,
            contentColor = InLoveColors.SuccessText,
            borderColor = InLoveColors.SuccessBorder,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SecondaryButton(
                text = if (copied) (if (isEnglish) "Copied" else "Đã chép") else (if (isEnglish) "Copy Code" else "Chép mã"),
                icon = Icons.Filled.ContentCopy,
                onClick = onCopy,
                modifier = Modifier.weight(1f).heightIn(min = MinTouchBox),
                testTag = "btn_copy_ticket_code",
            )
            SecondaryButton(
                text = if (isRefreshing) "..." else (if (isEnglish) "Refresh" else "Cập nhật"),
                icon = Icons.Filled.Refresh,
                onClick = onRefresh,
                modifier = Modifier.weight(1f).heightIn(min = MinTouchBox),
                testTag = "btn_refresh_ticket_receipt",
            )
        }
        SecondaryButton(
            text = if (isEnglish) "Submit Another Ticket" else "Gửi thêm phiếu khác",
            onClick = onNewTicket,
            modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchBox),
            testTag = "btn_submit_another_ticket",
        )
    }
}

@Composable
internal fun StatusBanner(
    text: String,
    isError: Boolean,
    testTag: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(InLoveRadii.Input),
        color = if (isError) InLoveColors.DangerBg else InLoveColors.WarningBg,
        border = BorderStroke(
            InLoveBorders.Hairline,
            if (isError) InLoveColors.DangerBorder else InLoveColors.WarningBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .let { if (testTag != null) it.testTag(testTag) else it },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = if (isError) InLoveColors.DangerText else InLoveColors.WarningText,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = text,
                fontSize = 12.sp,
                color = if (isError) InLoveColors.DangerText else InLoveColors.WarningText,
            )
        }
    }
}

@Composable
internal fun TicketPublicReplyBox(
    isEnglish: Boolean,
    reply: String,
    updatedAt: String = "",
) {
    InLoveTintedCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("ticket_lookup_reply"),
    ) {
        Text(
            text = if (isEnglish) "Support team reply" else "Phản hồi từ đội ngũ hỗ trợ",
            style = InLoveTypography.CardTitle.copy(fontSize = 12.sp, color = Primary),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = reply,
            style = InLoveTypography.CardBody.copy(fontSize = 13.sp, color = TextDarkPlum),
        )
        if (updatedAt.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = updatedAt.take(10),
                style = InLoveTypography.TabularMetric.copy(fontSize = 11.sp, color = InLoveColors.TextSecondary),
            )
        }
    }
}
