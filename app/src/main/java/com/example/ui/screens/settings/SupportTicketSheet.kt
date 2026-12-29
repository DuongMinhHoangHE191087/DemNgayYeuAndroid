@file:Suppress("FunctionName")
package com.example.ui.screens.settings

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.feedback.BackendHealthOutcome
import com.example.data.feedback.FeedbackCategory
import com.example.data.feedback.FeedbackLookupOutcome
import com.example.data.feedback.FeedbackReceiptStore
import com.example.data.feedback.FeedbackSeverity
import com.example.data.feedback.FeedbackSubmitOutcome
import com.example.data.feedback.FeedbackTicketClient
import com.example.data.feedback.FeedbackTicketReceipt
import com.example.data.feedback.FeedbackTicketRequest
import com.example.data.feedback.FeedbackTicketStatus
import com.example.di.AppServiceLocator
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.pressClickable
import com.example.ui.designsystem.InLoveBorders
import com.example.ui.designsystem.InLoveChoiceChip
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveRadii
import com.example.ui.designsystem.InLoveSheetModal
import com.example.ui.designsystem.InLoveStatusPill
import com.example.ui.designsystem.InLoveTextField
import com.example.ui.designsystem.InLoveTintedCard
import com.example.ui.designsystem.InLoveTypography
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.Primary
import com.example.ui.theme.TextDarkPlum
import com.example.ui.theme.TextSubtlePlum
import kotlinx.coroutines.launch

/**
 * Tactile support ticket & bug report sheet backed by `POST /api/v1/feedback` and
 * `GET /api/v1/feedback?ticketCode=...`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupportTicketSheet(
    isEnglish: Boolean,
    defaultSupportCode: String = "",
    loveDays: Int = 0,
    isVip: Boolean = false,
    isOnline: Boolean = true,
    receiptStore: FeedbackReceiptStore? = null,
    initialReceipts: List<FeedbackTicketReceipt> = emptyList(),
    onReceiptsChanged: (List<FeedbackTicketReceipt>) -> Unit = {},
    onShowToast: (String) -> Unit = {},
    clientOverride: FeedbackTicketClient? = null,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val client = remember(clientOverride) {
        clientOverride ?: AppServiceLocator.feedbackTicketClientOrNull ?: FeedbackTicketClient()
    }

    var category by remember { mutableStateOf(FeedbackCategory.BUG) }
    var severity by remember { mutableStateOf(FeedbackSeverity.MEDIUM) }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var supportCode by remember { mutableStateOf(defaultSupportCode) }
    var idempotencyKey by remember { mutableStateOf(FeedbackTicketRequest.generateIdempotencyKey()) }

    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var activeReceipt by remember { mutableStateOf<FeedbackTicketReceipt?>(null) }
    var receipts by remember(initialReceipts) { mutableStateOf(initialReceipts) }

    var lookupCode by remember(initialReceipts) { mutableStateOf(initialReceipts.firstOrNull()?.ticketCode.orEmpty()) }
    var isLookingUp by remember { mutableStateOf(false) }
    var lookupStatus by remember { mutableStateOf<FeedbackTicketStatus?>(null) }
    var lookupError by remember { mutableStateOf<String?>(null) }
    var copiedCode by remember { mutableStateOf<String?>(null) }
    var healthNonce by remember { mutableStateOf(0) }
    var healthOutcome by remember { mutableStateOf<BackendHealthOutcome?>(null) }
    LaunchedEffect(client, healthNonce) { healthOutcome = client.checkHealth() }

    val trimmedMessage = message.trim()
    val isMessageReady = trimmedMessage.length >= FeedbackTicketRequest.MIN_MESSAGE_LEN
    val diagnosticsMap = remember(isVip, isOnline, loveDays, isEnglish) {
        mapOf(
            "isVip" to isVip.toString(),
            "isOnline" to isOnline.toString(),
            "loveDays" to loveDays.toString(),
            "locale" to if (isEnglish) "en" else "vi",
            "sdkInt" to Build.VERSION.SDK_INT.toString(),
        )
    }

    fun submitCurrent() {
        if (isSubmitting) return
        val req = FeedbackTicketRequest(
            category = category,
            severity = severity,
            subject = subject,
            message = message,
            email = email,
            supportCode = supportCode,
            platform = "android",
            appVersion = BuildConfig.VERSION_NAME,
            osVersion = "Android ${Build.VERSION.RELEASE ?: ""} (API ${Build.VERSION.SDK_INT})",
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            screenName = "SettingsScreen",
            diagnostics = diagnosticsMap,
            idempotencyKey = idempotencyKey,
        )
        req.validate()?.let { (vi, en) ->
            submitError = if (isEnglish) en else vi
            return
        }

        isSubmitting = true
        submitError = null
        scope.launch {
            when (val outcome = client.submitTicket(req)) {
                is FeedbackSubmitOutcome.Success -> {
                    activeReceipt = outcome.receipt
                    lookupCode = outcome.receipt.ticketCode
                    val updatedList = receiptStore?.save(outcome.receipt)
                        ?: (listOf(outcome.receipt) + receipts.filterNot { it.ticketCode == outcome.receipt.ticketCode })
                    receipts = updatedList
                    onReceiptsChanged(updatedList)
                    idempotencyKey = FeedbackTicketRequest.generateIdempotencyKey()
                }
                is FeedbackSubmitOutcome.ValidationError -> {
                    submitError = if (isEnglish) outcome.messageEn else outcome.messageVi
                }
                is FeedbackSubmitOutcome.Error -> {
                    submitError = if (isEnglish) outcome.messageEn else outcome.messageVi
                }
                FeedbackSubmitOutcome.Unconfigured -> {
                    submitError = if (isEnglish) {
                        "Support service URL is not configured in this build yet."
                    } else {
                        "Máy chủ hỗ trợ chưa được cấu hình cho bản dựng này."
                    }
                }
            }
            isSubmitting = false
        }
    }

    fun refreshTicket(code: String) {
        if (isLookingUp) return
        val normalized = code.trim().uppercase()
        if (!FeedbackTicketRequest.TICKET_CODE_REGEX.matches(normalized)) {
            lookupError = if (isEnglish) "Enter a valid code like TKT-A1B2C3." else "Nhập đúng mã dạng TKT-A1B2C3."
            return
        }
        isLookingUp = true
        lookupError = null
        scope.launch {
            when (val outcome = client.lookupTicket(normalized)) {
                is FeedbackLookupOutcome.Success -> {
                    lookupStatus = outcome.status
                    val updatedList = receiptStore?.updateStatus(normalized, outcome.status.status)
                    if (updatedList != null) {
                        receipts = updatedList
                        onReceiptsChanged(updatedList)
                    }
                    activeReceipt?.let { current ->
                        if (current.ticketCode.equals(normalized, ignoreCase = true)) {
                            activeReceipt = current.copy(status = outcome.status.status)
                        }
                    }
                }
                FeedbackLookupOutcome.InvalidCode -> {
                    lookupError = if (isEnglish) "Invalid ticket code format." else "Mã phiếu không đúng định dạng."
                }
                FeedbackLookupOutcome.NotFound -> {
                    lookupError = if (isEnglish) "Ticket not found." else "Không tìm thấy phiếu hỗ trợ này."
                }
                is FeedbackLookupOutcome.Error -> {
                    lookupError = if (isEnglish) outcome.messageEn else outcome.messageVi
                }
                FeedbackLookupOutcome.Unconfigured -> {
                    lookupError = if (isEnglish) "Support server is not configured." else "Máy chủ hỗ trợ chưa được cấu hình."
                }
            }
            isLookingUp = false
        }
    }

    InLoveSheetModal(
        title = if (isEnglish) "Support & Bug Report" else "Hỗ trợ & Báo lỗi",
        subtitle = if (isEnglish) "Get a trackable ticket code in seconds" else "Nhận mã phiếu theo dõi trực tiếp",
        icon = Icons.Filled.BugReport,
        onDismiss = onDismiss,
        closeContentDescription = if (isEnglish) "Close" else "Đóng",
        closeTestTag = "btn_close_support_sheet",
        modifier = Modifier.testTag("support_ticket_sheet"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val h = healthOutcome
            val (pillText, pillIcon, pillBg, pillFg) = when (h) {
                is BackendHealthOutcome.Connected -> listOf(
                    if (isEnglish) "Backend connected" else "Máy chủ đã kết nối",
                    Icons.Filled.CloudDone,
                    InLoveColors.SuccessBg,
                    InLoveColors.SuccessText,
                )
                is BackendHealthOutcome.Offline -> listOf(
                    if (isEnglish) "Backend offline" else "Máy chủ ngoại tuyến",
                    Icons.Filled.CloudOff,
                    InLoveColors.WarningBg,
                    InLoveColors.WarningText,
                )
                else -> listOf(
                    if (isEnglish) "Local offline mode" else "Chế độ cục bộ",
                    Icons.Filled.CloudOff,
                    InLoveColors.RoseTint,
                    TextDarkPlum,
                )
            }
            InLoveStatusPill(
                text = pillText as String,
                icon = pillIcon as androidx.compose.ui.graphics.vector.ImageVector,
                containerColor = pillBg as Color,
                contentColor = pillFg as Color,
                modifier = Modifier
                    .semantics(mergeDescendants = true) {}
                    .testTag("support_backend_status_pill"),
            )
            if (h is BackendHealthOutcome.Offline) {
                TextButton(
                    onClick = { healthNonce++ },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_retry_backend_health"),
                ) { Text(if (isEnglish) "Retry" else "Thử lại", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        if (!isOnline) {
            StatusBanner(
                text = if (isEnglish) "You appear offline — your draft stays safe until you retry." else "Đang ngoại tuyến — nội dung của bạn vẫn được giữ để gửi lại.",
                isError = false,
            )
        }

        AnimatedContent(
            targetState = activeReceipt,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "ticket_receipt_transition",
        ) { receipt ->
            if (receipt != null) {
                ReceiptSuccessCard(
                    receipt = receipt,
                    isEnglish = isEnglish,
                    copied = copiedCode == receipt.ticketCode,
                    isRefreshing = isLookingUp,
                    onCopy = {
                        clipboard.setText(AnnotatedString(receipt.ticketCode))
                        copiedCode = receipt.ticketCode
                        onShowToast(if (isEnglish) "Copied ${receipt.ticketCode}" else "Đã sao chép ${receipt.ticketCode}")
                    },
                    onRefresh = { refreshTicket(receipt.ticketCode) },
                    onNewTicket = {
                        activeReceipt = null
                        subject = ""
                        message = ""
                        submitError = null
                        idempotencyKey = FeedbackTicketRequest.generateIdempotencyKey()
                    },
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEnglish) "Category" else "Phân loại",
                        style = InLoveTypography.CategoryOverline,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FeedbackCategory.entries.forEach { cat ->
                            InLoveChoiceChip(
                                label = if (isEnglish) cat.labelEn else cat.labelVi,
                                selected = category == cat,
                                onClick = { category = cat },
                                testTag = "chip_feedback_cat_${cat.wireValue}",
                            )
                        }
                    }

                    Text(
                        text = if (isEnglish) "Severity" else "Mức độ ảnh hưởng",
                        style = InLoveTypography.CategoryOverline,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FeedbackSeverity.entries.forEach { sev ->
                            InLoveChoiceChip(
                                label = if (isEnglish) sev.labelEn else sev.labelVi,
                                selected = severity == sev,
                                onClick = { severity = sev },
                                testTag = "chip_feedback_sev_${sev.wireValue}",
                            )
                        }
                    }

                    InLoveTextField(
                        value = subject,
                        onValueChange = { if (it.length <= FeedbackTicketRequest.MAX_SUBJECT_LEN) subject = it },
                        label = if (isEnglish) "Subject (optional)" else "Tiêu đề ngắn (tuỳ chọn)",
                        placeholder = if (isEnglish) "e.g. Anniversary notification delayed" else "Ví dụ: Nhắc hẹn kỷ niệm bị trễ",
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "input_ticket_subject",
                    )

                    InLoveTextField(
                        value = message,
                        onValueChange = {
                            if (it.length <= FeedbackTicketRequest.MAX_MESSAGE_LEN) {
                                message = it
                                if (submitError != null) submitError = null
                            }
                        },
                        label = if (isEnglish) "Describe what happened *" else "Mô tả chi tiết *",
                        placeholder = if (isEnglish) "Steps to reproduce or your question..." else "Mô tả tình huống hoặc câu hỏi của bạn...",
                        singleLine = false,
                        minLines = 3,
                        maxLines = 6,
                        supportingText = {
                            val hint = if (!isMessageReady && message.isNotEmpty()) {
                                if (isEnglish) "At least 5 characters (${trimmedMessage.length}/5)" else "Tối thiểu 5 ký tự (${trimmedMessage.length}/5)"
                            } else {
                                "${trimmedMessage.length}/${FeedbackTicketRequest.MAX_MESSAGE_LEN}"
                            }
                            Text(
                                text = hint,
                                style = InLoveTypography.TabularMetric.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (!isMessageReady && message.isNotEmpty()) InLoveColors.DangerText else TextSubtlePlum,
                                ),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "input_ticket_message",
                    )

                    InLoveTextField(
                        value = email,
                        onValueChange = { if (it.length <= FeedbackTicketRequest.MAX_EMAIL_LEN) email = it },
                        label = if (isEnglish) "Contact email (optional)" else "Email nhận phản hồi (tuỳ chọn)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "input_ticket_email",
                    )

                    InLoveTintedCard {
                        Text(
                            text = if (isEnglish) {
                                "Auto-attached diagnostics: Android ${Build.VERSION.SDK_INT} · v${BuildConfig.VERSION_NAME} · ${Build.MODEL}"
                            } else {
                                "Thông số đính kèm an toàn: Android ${Build.VERSION.SDK_INT} · v${BuildConfig.VERSION_NAME} · ${Build.MODEL}"
                            },
                            fontSize = 11.5.sp,
                            color = TextSubtlePlum,
                        )
                    }

                    submitError?.let { err ->
                        StatusBanner(text = err, isError = true, testTag = "ticket_submit_error")
                    }

                    PrimaryGradientButton(
                        text = when {
                            isSubmitting -> if (isEnglish) "Sending..." else "Đang gửi..."
                            submitError != null -> if (isEnglish) "Retry Sending" else "Thử gửi lại"
                            else -> if (isEnglish) "Submit Ticket" else "Gửi phiếu hỗ trợ"
                        },
                        icon = if (submitError != null) Icons.Filled.Refresh else Icons.AutoMirrored.Filled.Send,
                        onClick = { submitCurrent() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchBox),
                        testTag = "btn_submit_ticket",
                    )
                    if (isSubmitting) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(
                                color = Primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // Ticket Status Lookup & Recent Receipts
        InLoveTintedCard {
            Text(
                text = if (isEnglish) "Check Ticket Status" else "Tra cứu trạng thái phiếu",
                style = InLoveTypography.CardTitle.copy(fontSize = 14.sp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InLoveTextField(
                    value = lookupCode,
                    onValueChange = { lookupCode = it.uppercase().take(16) },
                    label = if (isEnglish) "Ticket code (TKT-...)" else "Mã phiếu (TKT-...)",
                    modifier = Modifier.weight(1f),
                    testTag = "input_ticket_lookup",
                )
                SecondaryButton(
                    text = if (isLookingUp) "..." else if (isEnglish) "Check" else "Tra cứu",
                    icon = Icons.Filled.Search,
                    onClick = { refreshTicket(lookupCode) },
                    modifier = Modifier.heightIn(min = MinTouchBox),
                    testTag = "btn_lookup_ticket",
                )
            }
            lookupError?.let { err ->
                StatusBanner(text = err, isError = true, testTag = "ticket_lookup_error")
            }
            lookupStatus?.let { st ->
                StatusBanner(
                    text = if (isEnglish) {
                        "${st.ticketCode} · ${st.status.uppercase()} (${st.severity})" +
                            if (st.hasAdminResponse) " · Team replied" else ""
                    } else {
                        "${st.ticketCode} · ${st.status.uppercase()} (${st.severity})" +
                            if (st.hasAdminResponse) " · Đã có phản hồi" else ""
                    },
                    isError = false,
                    testTag = "ticket_lookup_result",
                )
                if (st.publicReply.isNotBlank()) {
                    TicketPublicReplyBox(isEnglish = isEnglish, reply = st.publicReply, updatedAt = st.updatedAt)
                }
            }
            if (receipts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    receipts.take(4).forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(InLoveRadii.Pill),
                            color = Color.White,
                            border = BorderStroke(InLoveBorders.Hairline, InLoveColors.BorderDelicate),
                            modifier = Modifier
                                .heightIn(min = MinTouchBox)
                                .pressClickable(onClick = {
                                    lookupCode = item.ticketCode
                                    refreshTicket(item.ticketCode)
                                }),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ConfirmationNumber,
                                    contentDescription = null,
                                    tint = Primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "${item.ticketCode} · ${item.status}",
                                    style = InLoveTypography.TabularMetric.copy(fontSize = 11.5.sp, color = TextDarkPlum),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
