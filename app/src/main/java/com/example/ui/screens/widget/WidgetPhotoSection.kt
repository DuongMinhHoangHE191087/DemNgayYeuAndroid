@file:Suppress("FunctionName")
package com.example.ui.screens.widget

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ads.AppOpenGuard
import com.example.ui.components.SecondaryButton
import com.example.ui.theme.TextDarkPlum
import com.example.widget.CoupleWidgetPhoto
import com.example.widget.CoupleWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Chọn hoặc bỏ ảnh nền của widget đếm ngày. Áp dụng ngay, không đợi nút Lưu. */
@Composable
internal fun WidgetPhotoSection(
    hasPhoto: Boolean,
    isEnglish: Boolean,
    onPhotoChange: (Bitmap?) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = if (LocalActivityResultRegistryOwner.current != null) {
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) scope.launch {
                val photo = withContext(Dispatchers.IO) {
                    if (CoupleWidgetPhoto.save(context, uri)) CoupleWidgetPhoto.load(context) else null
                }
                if (photo == null) {
                    onShowToast(if (isEnglish) "Couldn't open this photo. Try another one." else "Không mở được ảnh này. Hãy thử ảnh khác nhé!")
                } else {
                    onPhotoChange(photo)
                    CoupleWidgetProvider.updateAll(context)
                }
            }
        }
    } else null

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SecondaryButton(
            text = when {
                hasPhoto -> if (isEnglish) "Change Photo" else "Đổi Ảnh"
                else -> if (isEnglish) "Use Your Photo" else "Dùng Ảnh Của Bạn"
            },
            icon = Icons.Filled.AddPhotoAlternate,
            onClick = {
                AppOpenGuard.beforeExternalFlow()
                launcher?.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            testTag = "btn_pick_widget_photo",
        )
        if (hasPhoto) {
            SecondaryButton(
                text = if (isEnglish) "Remove Photo" else "Bỏ Ảnh",
                icon = Icons.Filled.Close,
                onClick = {
                    CoupleWidgetPhoto.delete(context)
                    onPhotoChange(null)
                    CoupleWidgetProvider.updateAll(context)
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                testTag = "btn_remove_widget_photo",
            )
        }
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = TextDarkPlum,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
    )
}
