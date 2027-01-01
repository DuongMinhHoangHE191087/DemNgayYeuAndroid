package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.shared.monetization.AdPlacementCatalog
import com.example.di.AppServiceLocator
import com.example.ui.components.rememberSlotAllowed

/** One row of the memories grid: a memory, or (when [item] is null) a native ad that spans the full width. */
internal data class MemoryGridEntry<T>(val item: T?, val key: Any) {
    val isAd: Boolean get() = item == null
    val span: Int get() = if (isAd) 2 else 1
}

/** One ad after every [everyN] items, only between items (never trailing), at most [maxAds] per list. */
internal fun <T> withNativeAds(items: List<T>, keyOf: (T) -> Any, everyN: Int, maxAds: Int): List<MemoryGridEntry<T>> {
    val n = everyN.coerceAtLeast(1)
    val out = ArrayList<MemoryGridEntry<T>>(items.size + items.size / n)
    var ads = 0
    items.forEachIndexed { index, item ->
        out += MemoryGridEntry(item, keyOf(item))
        val groupDone = (index + 1) % n == 0
        if (groupDone && index < items.lastIndex && ads < maxAds) {
            out += MemoryGridEntry<T>(null, "ad_native_$ads")
            ads++
        }
    }
    return out
}

internal const val MAX_NATIVE_ADS_PER_LIST = 3

/** The grid rows: memories, with native ads between them when the shared rules allow `nt_memories`. */
@Composable
internal fun <T> rememberMemoryGridEntries(items: List<T>, keyOf: (T) -> Any): List<MemoryGridEntry<T>> {
    val allowed = rememberSlotAllowed(AdPlacementCatalog.NT_MEMORIES)
    val everyN = if (allowed) runCatching { AppServiceLocator.adsManager.nativeEveryN(AdPlacementCatalog.NT_MEMORIES) }
        .getOrDefault(AdPlacementCatalog.DEFAULT_NATIVE_EVERY_N) else 0
    return remember(items, allowed, everyN) {
        if (allowed) withNativeAds(items, keyOf, everyN, MAX_NATIVE_ADS_PER_LIST) else items.map { MemoryGridEntry(it, keyOf(it)) }
    }
}
