package com.example.widget

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.board.BoardWidgetCache
import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardElement
import com.example.shared.board.BoardElementType
import com.example.shared.board.BoardPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoupleBoardWidgetProviderTest {

    private lateinit var ctx: Context
    private val now = 1_700_000_000_000L

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
    }

    private fun cached(vararg at: Long) = BoardWidgetCache.Cached(
        "rel", "u",
        BoardDoc(
            elements = at.mapIndexed { i, t ->
                "e$i" to BoardElement(t = BoardElementType.ICON, by = "u", at = t, k = "❤️", x = 512, y = 512, size = 2)
            }.toMap(),
        ),
    )

    private fun inflate(c: BoardWidgetCache.Cached?): View =
        CoupleBoardWidgetProvider.buildViews(ctx, c, now, 300).apply(ctx, FrameLayout(ctx))

    private fun alarms() = shadowOf(ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager)

    @Test
    fun withCacheShowsImage() {
        val v = inflate(cached(now))
        assertEquals(View.VISIBLE, v.findViewById<View>(R.id.board_image).visibility)
        assertNotNull(v.findViewById<ImageView>(R.id.board_image).drawable)
        assertEquals(View.GONE, v.findViewById<View>(R.id.board_placeholder).visibility)
    }

    @Test
    fun noCacheShowsPlaceholder() {
        val v = inflate(null)
        assertEquals(View.GONE, v.findViewById<View>(R.id.board_image).visibility)
        assertEquals(View.VISIBLE, v.findViewById<View>(R.id.board_placeholder).visibility)
        assertEquals("Pair online to use the board", v.findViewById<TextView>(R.id.board_placeholder).text.toString())
    }

    @Test
    fun reactionsCarryDistinctEmoji() {
        val v = inflate(cached(now))
        val ids = listOf(R.id.board_react_0, R.id.board_react_1, R.id.board_react_2)
        assertEquals(BoardPolicy.WIDGET_REACTIONS, ids.map { v.findViewById<TextView>(it).text.toString() })
        val sent = BoardPolicy.WIDGET_REACTIONS.mapIndexed { i, e ->
            shadowOf(CoupleBoardWidgetProvider.reactIntent(ctx, i, e)).savedIntent
        }
        assertEquals(setOf(CoupleBoardWidgetProvider.ACTION_REACT), sent.map { it.action }.toSet())
        assertEquals(BoardPolicy.WIDGET_REACTIONS, sent.map { it.getStringExtra(CoupleBoardWidgetProvider.EXTRA_EMOJI) })
    }

    @Test
    fun expiryAlarmAtOldestPlusSlack() {
        val oldest = now - 1000
        CoupleBoardWidgetProvider.scheduleExpiry(ctx, cached(now, oldest), now)
        val alarm = alarms().nextScheduledAlarm!!
        assertEquals(AlarmManager.RTC, alarm.type)
        assertEquals(oldest + BoardPolicy.TTL_MS + 1000, alarm.triggerAtMs)
    }

    @Test
    fun nothingToExpireCancelsAlarm() {
        CoupleBoardWidgetProvider.scheduleExpiry(ctx, cached(now), now)
        assertNotNull(alarms().peekNextScheduledAlarm())
        CoupleBoardWidgetProvider.scheduleExpiry(ctx, cached(now - BoardPolicy.TTL_MS - 5), now)
        assertNull(alarms().peekNextScheduledAlarm())
    }

    @Test
    fun noCacheCancelsAlarm() {
        CoupleBoardWidgetProvider.scheduleExpiry(ctx, cached(now), now)
        CoupleBoardWidgetProvider.scheduleExpiry(ctx, null, now)
        assertNull(alarms().peekNextScheduledAlarm())
    }

    @Test
    fun refreshWaitsForTheRenderLock() {
        shadowOf(AppWidgetManager.getInstance(ctx))
            .createWidget(CoupleBoardWidgetProvider::class.java, R.layout.widget_couple_board)
        val worker = Thread { CoupleBoardWidgetProvider.refresh(ctx) }
        synchronized(CoupleBoardWidgetProvider.renderLock) {
            worker.start()
            worker.join(500)
            // F13: read + render + publish is one critical section, so a second refresh waits for the first.
            assertTrue(worker.isAlive)
        }
        worker.join(5000)
        assertFalse(worker.isAlive)
    }

    @Test
    fun expiryActionRefreshesWidget() {
        val id = shadowOf(AppWidgetManager.getInstance(ctx))
            .createWidget(CoupleBoardWidgetProvider::class.java, R.layout.widget_couple_board)
        CoupleBoardWidgetProvider.scheduleExpiry(ctx, cached(now), now)
        val intent = Intent(ctx, CoupleBoardWidgetProvider::class.java).setAction(CoupleBoardWidgetProvider.ACTION_EXPIRY)
        CoupleBoardWidgetProvider().onReceive(ctx, intent)
        // No signed-in user in a unit test, so the refresh draws the placeholder and cancels the alarm.
        val view = shadowOf(AppWidgetManager.getInstance(ctx)).getViewFor(id)
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.board_placeholder).visibility)
        assertNull(alarms().peekNextScheduledAlarm())
    }
}
