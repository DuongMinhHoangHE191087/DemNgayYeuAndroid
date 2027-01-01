package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.media.AvatarSizing
import java.io.File

/** Ảnh nền do người dùng tự chọn cho widget. Chỉ nằm trên máy này: không đồng bộ, không sao lưu, xoá khi đăng xuất. */
object CoupleWidgetPhoto {
    private fun file(context: Context) = File(File(context.applicationContext.filesDir, "widget"), "photo.jpg")

    fun load(context: Context): Bitmap? =
        file(context).takeIf { it.exists() }?.let { runCatching { BitmapFactory.decodeFile(it.path) }.getOrNull() }

    /** Gọi ngoài luồng chính. Lỗi ở bước nào thì ảnh cũ vẫn còn nguyên. */
    fun save(context: Context, uri: Uri): Boolean {
        val target = file(context).also { it.parentFile?.mkdirs() }
        val raw = File.createTempFile("widget_pick", null, context.cacheDir)
        val small = File(target.parentFile, "photo.tmp")
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            input.use { src -> raw.outputStream().use { src.copyTo(it) } }
            AvatarSizing.downscaleToJpeg(raw, small) && small.renameTo(target)
        } catch (_: Exception) {
            false
        } finally {
            raw.delete()
            small.delete()
        }
    }

    fun delete(context: Context) {
        file(context).delete()
    }
}
