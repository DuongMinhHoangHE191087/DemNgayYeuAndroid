package com.example.shared.update

const val NOTICE_PERIOD_MS: Long = 24L * 60L * 60L * 1000L

fun <T : Comparable<T>> shouldShowNotice(installed: T, store: T?, minVersion: T, dismissedFor: T?): Boolean =
    installed < minVersion && store != null && store >= minVersion && dismissedFor != minVersion

fun isDue(lastMs: Long?, nowMs: Long): Boolean =
    lastMs == null || lastMs > nowMs || nowMs - lastMs >= NOTICE_PERIOD_MS
