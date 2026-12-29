package com.example.ui.screens.board

import com.example.ui.viewmodel.BoardAttribution
import com.example.ui.viewmodel.BoardMessage

/** All couple-board copy (vi / en). Kept out of strings.xml and Localization.kt on purpose. */
internal class BoardStrings(private val en: Boolean) {
  private fun t(vi: String, e: String) = if (en) e else vi

  val title get() = t("Bảng Đen Đôi", "Couple Board")
  val send get() = t("Gửi", "Send")
  val sendToWidgetCta get() = t("Gửi lên Widget màn hình chính (24h)", "Send to Home Widget (24h)")
  val sending get() = t("Đang gửi…", "Sending…")
  val undo get() = t("Hoàn tác", "Undo")
  val redo get() = t("Làm lại", "Redo")
  val clear get() = t("Xoá bảng", "Clear")
  val pen get() = t("Bút", "Pen")
  val eraser get() = t("Tẩy", "Eraser")
  val text get() = t("Chữ", "Text")
  val icon get() = t("Biểu tượng", "Stickers")
  val move get() = t("Di chuyển", "Move")
  val frame get() = t("Khung", "Frame")
  val background get() = t("Nền", "Background")
  val textHint get() = t("Viết vài lời thương…", "Write something sweet…")
  val keepsake get() = t("Lưu kỷ niệm", "Save as keepsake")
  val proOnly get() = t("Dành cho Pro", "Pro only")
  val empty get() = t("Bảng đang trống. Viết điều gì đó cho người ấy nhé!", "The board is empty. Leave your partner a note!")
  val expiryNote get() = t("Nội dung tự biến mất sau 24 giờ", "Notes fade after 24 hours")
  val widgetSyncHint get() = t(
    "Hiện trực tiếp trên Widget màn hình chính của người ấy",
    "Updates live on your partner's home screen widget",
  )
  val notPaired get() = t("Ghép đôi online để dùng Bảng Đen", "Pair online to use the board")
  val openBoard get() = t("Mở bảng đen", "Open board")
  val close get() = t("Đóng", "Close")

  fun partnerReacted(emoji: String) = t("Người ấy đã thả %s", "Your partner reacted %s").format(emoji)

  fun message(m: BoardMessage) = when (m) {
    BoardMessage.QUEUED_OFFLINE -> t("Chưa có mạng, bảng sẽ tự gửi khi có kết nối", "You're offline, it will send when you're back online")
    BoardMessage.SEND_FAILED -> t("Chưa gửi được, thử lại nhé", "Couldn't send, please try again")
    BoardMessage.FULL -> t("Bảng đã đầy, hãy tẩy bớt trước khi thêm", "The board is full, erase something first")
    BoardMessage.KEEPSAKE_SAVED -> t("Đã lưu vào kỷ niệm", "Saved to keepsakes")
    BoardMessage.KEEPSAKE_FAILED -> t("Chưa lưu được, thử lại sau nhé", "Couldn't save, please try again")
    BoardMessage.KEEPSAKE_EMPTY -> t("Bảng đang trống, chưa có gì để lưu", "The board is empty, nothing to save yet")
  }

  // Extra labels (not in the plan table): a locked item must still be named, so every pickable id gets a name.
  fun brush(id: String) = when (id) {
    "marker" -> t("Bút lông", "Marker")
    "neon" -> "Neon"
    "chalk" -> t("Phấn", "Chalk")
    else -> t("Bút mực", "Ink")
  }

  fun frameName(id: String) = when (id) {
    "chalk_classic" -> t("Phấn", "Chalk")
    "none" -> t("Không", "None")
    "hearts" -> t("Trái tim", "Hearts")
    "polaroid" -> "Polaroid"
    "gold_line" -> t("Viền vàng", "Gold")
    "neon_pink" -> t("Neon hồng", "Neon pink")
    "lace" -> t("Ren", "Lace")
    "stars" -> t("Ngôi sao", "Stars")
    "film" -> t("Phim", "Film")
    "washi" -> "Washi"
    "double_line" -> t("Viền đôi", "Double")
    "sunset" -> t("Hoàng hôn", "Sunset")
    else -> id
  }

  fun attribution(attr: BoardAttribution): String = when (attr) {
    BoardAttribution.MINE -> t("Bạn vẽ", "You drew")
    BoardAttribution.PARTNER -> t("Người ấy vẽ", "Partner drew")
    BoardAttribution.BOTH -> t("Bạn & Người ấy vẽ", "You & Partner drew")
    BoardAttribution.NONE -> ""
  }

  fun countdown(remainingMs: Long): String {
    val totalMin = (remainingMs / 60_000L).coerceAtLeast(0L)
    val h = totalMin / 60L
    val m = totalMin % 60L
    return if (en) {
      if (h > 0) "${h}h ${m}m left" else "${m.coerceAtLeast(1)}m left"
    } else {
      if (h > 0) "Còn ${h}g ${m}p" else "Còn ${m.coerceAtLeast(1)}p"
    }
  }

  fun backgroundName(id: String) = when (id) {
    "black" -> t("Nhung tối", "Dark Velvet")
    "slate_green" -> t("Bảng lưới", "Slate Grid")
    "navy" -> t("Đêm xanh", "Midnight")
    "plum" -> t("Hồng mận", "Blush Plum")
    "kraft" -> t("Giấy kem", "Cream Kraft")
    else -> id
  }

  fun colorName(hex: String) = t("Màu $hex", "Color $hex")

  fun widthName(level: Int) = t("Nét $level", "Width $level")
}
