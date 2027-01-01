package com.example.ads

import com.app.plugin.ads.AdsHelper

/**
 * Call right before the app sends the user out (share sheet, photo picker, billing, permission dialog):
 * the trip back resumes the app, and an app open ad there would punish the user for using a feature.
 * The next resume inside [TTL_MS] shows no app open ad; the SDK is told too (`suppressNextOpenAd`).
 */
object AppOpenGuard {
    const val TTL_MS = 120_000L
    private const val SDK_SUPPRESS_MS = 30_000L

    @Volatile private var untilMs = 0L

    /** Replaceable in tests; the real one forwards to appplugin and never throws. */
    @Volatile internal var sdkSuppress: (Long) -> Unit = { ms -> runCatching { AdsHelper.instance.suppressNextOpenAd(ms) } }

    fun beforeExternalFlow(nowMs: Long = System.currentTimeMillis()) {
        untilMs = nowMs + TTL_MS
        sdkSuppress(SDK_SUPPRESS_MS)
    }

    /** True once for the resume that follows [beforeExternalFlow]; the flag is cleared either way. */
    fun consume(nowMs: Long = System.currentTimeMillis()): Boolean {
        val active = nowMs < untilMs
        untilMs = 0L
        return active
    }

    internal fun resetForTest() {
        untilMs = 0L
    }
}
