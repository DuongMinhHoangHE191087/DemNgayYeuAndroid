package com.example.perf

import com.example.data.catalog.LocalJsonLoveCatalogStore
import com.example.data.model.GiftIdeaEntity
import com.example.domain.GiftRanker
import com.example.shared.catalog.CatalogRecommendationQuery
import com.example.shared.catalog.LoveCatalogRecommendationEngine
import com.example.shared.dossier.GivenGiftRecord
import com.example.shared.dossier.LoveLanguage
import com.example.shared.dossier.PartnerDossier
import com.example.shared.dossier.PartnerFoodAndCare
import com.example.shared.dossier.PartnerSizes
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.management.ManagementFactory
import kotlin.io.path.createTempDirectory

/**
 * Deterministic CPU + allocation microbenchmark for InLove's catalog & ranking hot paths.
 * Uses real `app/src/main/assets/catalog/inlove_catalog_v1.json` (~289 KB).
 */
class CatalogAndRankerBenchmarkTest {

    @Test
    fun benchmarkCatalogLoadRecommendationAndGiftRanker() {
        val assetFile = listOf(
            File("src/main/assets/catalog/inlove_catalog_v1.json"),
            File("app/src/main/assets/catalog/inlove_catalog_v1.json"),
        ).first { it.exists() }
        val bundledRaw = assetFile.readText(Charsets.UTF_8)
        val tempDir = createTempDirectory("inlove-bench").toFile()

        try {
            val store = LocalJsonLoveCatalogStore(
                catalogDir = tempDir,
                assetLoader = { bundledRaw },
            )

            // 1) LocalJsonLoveCatalogStore.getMergedCatalog()
            runBlocking {
                repeat(5) { store.getMergedCatalog() }
            }
            val catalogLoadStats = measure(iterations = 30) {
                runBlocking {
                    val doc = store.getMergedCatalog()
                    check(doc.giftCombos.isNotEmpty())
                }
            }

            val catalog = runBlocking { store.getMergedCatalog() }
            val richDossier = PartnerDossier(
                interestCategories = setOf("coffee", "flowers", "music", "travel", "skincare", "books"),
                loveLanguages = setOf(LoveLanguage.QUALITY_TIME, LoveLanguage.RECEIVING_GIFTS),
                freeformLikes = "matcha, hoa baby, nến thơm, son dưỡng, cafe sân vườn, gốm thủ công",
                sizes = PartnerSizes(
                    favoriteColors = listOf("pastel pink", "cream"),
                    favoriteScents = listOf("lavender", "vanilla"),
                ),
                foodAndCare = PartnerFoodAndCare(
                    allergies = listOf("pollen", "seafood"),
                    dislikesOrTaboos = listOf("alcohol"),
                    favoriteFoods = listOf("pasta", "matcha cake"),
                    goToDrinks = "iced matcha latte",
                ),
                giftHistory = listOf(
                    GivenGiftRecord(id = "h1", title = "Bó hoa hồng pastel"),
                    GivenGiftRecord(id = "h2", title = "Nến thơm Lavender"),
                ),
                budgetMaxVnd = 2_500_000L,
            )
            val query = CatalogRecommendationQuery(
                marketCode = "VN",
                dossier = richDossier,
                searchQuery = "",
                isEnglish = false,
                limit = 20,
            )

            // 2) LoveCatalogRecommendationEngine across all 4 categories
            repeat(20) {
                LoveCatalogRecommendationEngine.recommendGiftCombos(catalog, query)
                LoveCatalogRecommendationEngine.recommendCoupleItems(catalog, query)
                LoveCatalogRecommendationEngine.recommendDiningSpots(catalog, query)
                LoveCatalogRecommendationEngine.recommendOutingTrends(catalog, query)
            }
            val recStats = measure(iterations = 120) {
                val c = LoveCatalogRecommendationEngine.recommendGiftCombos(catalog, query)
                val i = LoveCatalogRecommendationEngine.recommendCoupleItems(catalog, query)
                val d = LoveCatalogRecommendationEngine.recommendDiningSpots(catalog, query)
                val o = LoveCatalogRecommendationEngine.recommendOutingTrends(catalog, query)
                check(c.size + i.size + d.size + o.size > 0)
            }

            // 3) GiftRanker.rank over 240 items
            val baseIdeas = (0 until 240).map { idx ->
                GiftIdeaEntity(
                    id = idx.toLong(),
                    title = "Romantic Gift #$idx Matcha Candle",
                    category = if (idx % 2 == 0) "romantic" else "handmade",
                    badgeText = "Hot",
                    tag = "candle,coffee,matcha,date",
                    description = "Handcrafted gift set with lavender scent and warm coffee date voucher #$idx",
                    imageUrl = "",
                    targetInterests = "coffee,music,travel,books,skincare",
                    suggestedOccasion = if (idx % 3 == 0) "kỷ niệm ngày yêu" else "bất kỳ dịp nào",
                )
            }
            val interests = setOf("coffee", "music", "matcha", "travel", "lavender", "candle")
            repeat(40) {
                GiftRanker.rank(baseIdeas, interests, "kỷ niệm 1 năm")
            }
            val rankStats = measure(iterations = 250) {
                val ranked = GiftRanker.rank(baseIdeas, interests, "kỷ niệm 1 năm")
                check(ranked.size == 240)
            }

            println(
                "BENCHMARK_RESULT " +
                    "catalogLoad=${catalogLoadStats.format()} | " +
                    "catalogRecommend=${recStats.format()} | " +
                    "giftRanker240=${rankStats.format()}"
            )
            assertTrue(catalogLoadStats.totalMs >= 0.0)
            assertTrue(recStats.totalMs >= 0.0)
            assertTrue(rankStats.totalMs >= 0.0)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private data class Stats(
        val iterations: Int,
        val totalMs: Double,
        val perOpMs: Double,
        val opsPerSec: Double,
        val allocatedBytesPerOp: Long,
    ) {
        fun format(): String = String.format(
            java.util.Locale.US,
            "%.3fms/op (%.1f ops/s, %.1f KB/op, n=%d, total=%.1fms)",
            perOpMs,
            opsPerSec,
            allocatedBytesPerOp / 1024.0,
            iterations,
            totalMs,
        )
    }

    private fun measure(iterations: Int, block: () -> Unit): Stats {
        val threadBean = ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean
        val tid = Thread.currentThread().threadId()
        val allocSupported = threadBean?.isThreadAllocatedMemorySupported == true &&
            runCatching {
                if (!threadBean.isThreadAllocatedMemoryEnabled) threadBean.isThreadAllocatedMemoryEnabled = true
                true
            }.getOrDefault(false)

        val allocBefore = if (allocSupported) threadBean!!.getThreadAllocatedBytes(tid) else -1L
        val startNs = System.nanoTime()
        repeat(iterations) { block() }
        val elapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1L)
        val allocAfter = if (allocSupported) threadBean!!.getThreadAllocatedBytes(tid) else -1L

        val totalMs = elapsedNs / 1_000_000.0
        val perOpMs = totalMs / iterations
        val opsPerSec = iterations / (elapsedNs / 1_000_000_000.0)
        val bytesPerOp = if (allocSupported && allocAfter >= allocBefore) {
            (allocAfter - allocBefore) / iterations
        } else {
            -1L
        }
        return Stats(iterations, totalMs, perOpMs, opsPerSec, bytesPerOp)
    }
}
