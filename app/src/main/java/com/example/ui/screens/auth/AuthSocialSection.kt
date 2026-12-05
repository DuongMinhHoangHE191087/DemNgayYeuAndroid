@file:Suppress("FunctionName")
package com.example.ui.screens.auth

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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.components.SecondaryButton
import com.example.ui.components.disabledLook
import com.example.ui.designsystem.InLoveBorders
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveRadii
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.Primary
import com.example.ui.theme.TextDarkPlum
import com.example.ui.theme.TextSubtlePlum

/**
 * Social sign-in options (Google Credential Manager / OAuth + Facebook) and
 * inline email-verification resend card when signup/login awaits email confirmation.
 */
@Composable
fun AuthSocialSection(
    isBusy: Boolean,
    pendingVerificationEmail: String?,
    onGoogleClick: () -> Unit,
    onFacebookClick: (() -> Unit)? = null,
    onResendVerification: (String) -> Unit,
    onDebugTesterClick: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!pendingVerificationEmail.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(InLoveRadii.Card),
                color = InLoveColors.WarningBg,
                border = BorderStroke(InLoveBorders.Hairline, InLoveColors.WarningBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_pending_email_verification"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MarkEmailUnread,
                            contentDescription = null,
                            tint = Primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Email $pendingVerificationEmail chưa xác nhận",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDarkPlum,
                        )
                    }
                    Text(
                        text = "Hãy kiểm tra hộp thư (hoặc thư rác) và bấm vào liên kết xác nhận trước khi đăng nhập.",
                        fontSize = 12.sp,
                        color = TextSubtlePlum,
                        lineHeight = 16.sp,
                    )
                    SecondaryButton(
                        text = "Gửi lại email xác nhận",
                        onClick = { if (!isBusy) onResendVerification(pendingVerificationEmail) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchBox)
                            .disabledLook(!isBusy),
                        testTag = "btn_resend_verification",
                    )
                }
            }
        }

        val socialEnabled = !isBusy
        SecondaryButton(
            text = "Tiếp tục với Google",
            icon = Icons.Filled.AccountCircle,
            onClick = { if (socialEnabled) onGoogleClick() },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchBox)
                .disabledLook(socialEnabled),
            testTag = "btn_login_google",
        )

        if (onFacebookClick != null) {
            Spacer(modifier = Modifier.height(2.dp))
            SecondaryButton(
                text = "Tiếp tục với Facebook",
                onClick = { if (socialEnabled) onFacebookClick() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchBox)
                    .disabledLook(socialEnabled),
                testTag = "btn_login_facebook",
            )
        }

        if (BuildConfig.DEBUG && onDebugTesterClick != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tài khoản kiểm thử nhanh (chỉ debug):",
                fontSize = 11.5.sp,
                color = TextSubtlePlum,
                fontWeight = FontWeight.Medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SecondaryButton(
                    text = "Tester A 👨",
                    onClick = { if (socialEnabled) onDebugTesterClick(false) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = MinTouchBox)
                        .disabledLook(socialEnabled),
                    testTag = "btn_quick_login_tester_a",
                )
                SecondaryButton(
                    text = "Tester B 👩",
                    onClick = { if (socialEnabled) onDebugTesterClick(true) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = MinTouchBox)
                        .disabledLook(socialEnabled),
                    testTag = "btn_quick_login_tester_b",
                )
            }
        }
    }
}
