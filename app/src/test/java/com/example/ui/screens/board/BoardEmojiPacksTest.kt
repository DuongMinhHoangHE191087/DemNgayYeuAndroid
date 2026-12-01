package com.example.ui.screens.board

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.shared.board.BoardPolicy
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi")
class BoardEmojiPacksTest {

  @Test
  fun sixPacksOf21() {
    val packs = proEmojiPacks()
    assertEquals(6, packs.size)
    assertEquals(List(6) { 21 }, packs.map { it.size })
    assertEquals(BoardPolicy.PRO_EMOJI, packs.flatten())
  }

  @Test
  fun packNamesMatchThePlan() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    assertEquals(
      listOf("Yêu thương", "Biểu cảm", "Đồ ăn", "Thiên nhiên", "Vui chơi", "Biểu tượng"),
      ctx.resources.getStringArray(R.array.board_emoji_packs).toList(),
    )
  }
}
