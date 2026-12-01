package com.example.data.catalog

import com.example.shared.catalog.CatalogCacheMetadata
import com.example.shared.catalog.CatalogMarket
import com.example.shared.catalog.CoupleItemEntry
import com.example.shared.catalog.DiningSpotIdea
import com.example.shared.catalog.GiftComboItem
import com.example.shared.catalog.ItemSourceOrigin
import com.example.shared.catalog.LocalizedText
import com.example.shared.catalog.LoveCatalogDocument
import com.example.shared.catalog.LoveCatalogJson
import com.example.shared.catalog.MilestoneGuideItem
import com.example.shared.catalog.OutingTrendIdea
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LoveCatalogRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var catalogDir: File
    private lateinit var store: LocalJsonLoveCatalogStore
    private lateinit var fakeGateway: RemoteCatalogSyncGateway
    private lateinit var repository: LoveCatalogRepository

    private val sampleBundledDoc = LoveCatalogDocument(
        catalogVersion = "1.0.0",
        giftCombos = listOf(
            GiftComboItem(
                id = "seed_combo_1",
                title = LocalizedText("Hoa hồng pastel & Son dưỡng", "Pastel Rose & Lip Tint"),
                summary = LocalizedText("Combo ngọt ngào", "Sweet combo"),
                origin = ItemSourceOrigin.BUNDLED_SEED,
            )
        ),
        coupleItems = listOf(
            CoupleItemEntry(
                id = "seed_couple_1",
                title = LocalizedText("Vòng tay bạc tối giản", "Minimalist Silver Bracelets"),
                subtitle = LocalizedText("Thanh lịch mỗi ngày", "Elegant daily"),
                origin = ItemSourceOrigin.BUNDLED_SEED,
            )
        )
    )

    private var remoteResultToReturn: RemoteCatalogFetchResult = RemoteCatalogFetchResult.NotModified

    @Before
    fun setUp() {
        catalogDir = tempFolder.newFolder("catalog")
        val bundledJson = LoveCatalogJson.encodeDocument(sampleBundledDoc)

        store = LocalJsonLoveCatalogStore(
            catalogDir = catalogDir,
            assetLoader = { bundledJson },
        )

        fakeGateway = object : RemoteCatalogSyncGateway(
            httpClient = OkHttpClient(),
            firestoreProvider = { null },
            isOnlineProvider = { true },
        ) {
            override suspend fun fetchLatest(
                customUrl: String?,
                currentMetadata: CatalogCacheMetadata?,
            ): RemoteCatalogFetchResult = remoteResultToReturn

            override suspend fun fetchFromHttps(
                url: String,
                currentEtag: String?,
            ): RemoteCatalogFetchResult = remoteResultToReturn
        }

        repository = LoveCatalogRepository(
            catalogStore = store,
            remoteGateway = fakeGateway,
        )
    }

    @Test
    fun initializeLoadsBundledDocumentAndEmptyOverlay() = runBlocking {
        repository.initialize()

        val merged = repository.mergedCatalog.value
        assertEquals("1.0.0", merged.catalogVersion)
        assertEquals(1, merged.giftCombos.size)
        assertEquals("seed_combo_1", merged.giftCombos[0].id)
        assertEquals(1, merged.coupleItems.size)
        assertEquals("seed_couple_1", merged.coupleItems[0].id)

        val overlay = repository.userOverlay.value
        assertTrue(overlay.giftCombos.isEmpty())
        assertTrue(overlay.deletedIds.isEmpty())
    }

    @Test
    fun addCustomItemPersistsAndReflectsInMergedCatalog() = runBlocking {
        repository.initialize()

        val customCombo = GiftComboItem(
            id = "custom_combo_101",
            title = LocalizedText("Hộp bánh macaron tự làm", "Homemade Macaron Box"),
            summary = LocalizedText("Tự tay chuẩn bị", "Handmade with love"),
        )

        repository.addCustomItem(customCombo)

        val overlay = repository.userOverlay.value
        assertEquals(1, overlay.giftCombos.size)
        assertEquals("custom_combo_101", overlay.giftCombos[0].id)
        assertEquals(ItemSourceOrigin.USER_CUSTOM, overlay.giftCombos[0].origin)

        val merged = repository.mergedCatalog.value
        assertEquals(2, merged.giftCombos.size)
        assertTrue(merged.giftCombos.any { it.id == "custom_combo_101" })
        assertTrue(merged.giftCombos.any { it.id == "seed_combo_1" })
    }

    @Test
    fun deleteUserItemRemovesAndAddsTombstone() = runBlocking {
        repository.initialize()

        repository.deleteUserItem("seed_combo_1")

        val overlay = repository.userOverlay.value
        assertTrue(overlay.deletedIds.contains("seed_combo_1"))

        val merged = repository.mergedCatalog.value
        assertFalse(merged.giftCombos.any { it.id == "seed_combo_1" })
    }

    @Test
    fun resetCustomOverlayRestoresToDefault() = runBlocking {
        repository.initialize()

        val customSpot = DiningSpotIdea(
            id = "custom_spot_1",
            title = LocalizedText("Quán cà phê acoustic góc phố", "Corner Acoustic Cafe"),
            cuisineCategory = LocalizedText("Cà phê & Bánh", "Coffee & Pastry"),
        )
        repository.addCustomItem(customSpot)
        assertEquals(1, repository.mergedCatalog.value.diningSpots.size)

        repository.resetCustomOverlay()

        assertTrue(repository.userOverlay.value.diningSpots.isEmpty())
        assertTrue(repository.userOverlay.value.deletedIds.isEmpty())
        assertEquals(0, repository.mergedCatalog.value.diningSpots.size)
    }

    @Test
    fun importJsonPackMergesSuccessfully() = runBlocking {
        repository.initialize()

        val pack = LoveCatalogDocument(
            catalogVersion = "2.0.0",
            outingTrends = listOf(
                OutingTrendIdea(
                    id = "trend_az_date",
                    title = LocalizedText("A-Z Date Challenge", "A-Z Date Challenge"),
                    vibeSummary = LocalizedText("Khám phá từng chữ cái", "Explore alphabet dates"),
                )
            )
        )
        val packJson = LoveCatalogJson.encodeDocument(pack)

        val result = repository.importJsonPack(packJson)

        assertTrue(result.success)
        assertEquals(1, result.itemCount)
        assertEquals(1, repository.mergedCatalog.value.outingTrends.size)
        assertEquals("trend_az_date", repository.mergedCatalog.value.outingTrends[0].id)
    }

    @Test
    fun refreshFromRemoteSuccessUpdatesMergedCatalog() = runBlocking {
        repository.initialize()

        val remoteDoc = LoveCatalogDocument(
            catalogVersion = "1.1.0",
            giftCombos = listOf(
                GiftComboItem(
                    id = "remote_combo_2",
                    title = LocalizedText("Bộ ly gốm vẽ tay", "Hand-painted Ceramic Mugs"),
                    summary = LocalizedText("Món quà ấm áp", "Warm gift"),
                )
            )
        )
        val remoteJson = LoveCatalogJson.encodeDocument(remoteDoc)
        remoteResultToReturn = RemoteCatalogFetchResult.Success(
            rawJson = remoteJson,
            metadata = CatalogCacheMetadata(
                remoteVersion = "1.1.0",
                remoteEtag = "etag_123",
                lastFetchedAtEpochMs = 123456L,
            )
        )

        val refreshed = repository.refreshFromRemote()

        assertTrue(refreshed)
        assertEquals(CatalogSyncStatus.SUCCESS, repository.syncStatus.value)

        val merged = repository.mergedCatalog.value
        assertEquals("1.1.0", merged.catalogVersion)
        assertEquals(2, merged.giftCombos.size)
        assertTrue(merged.giftCombos.any { it.id == "remote_combo_2" })
    }

    @Test
    fun refreshFromRemoteFailureSetsErrorStatusWithoutCorruptingData() = runBlocking {
        repository.initialize()
        remoteResultToReturn = RemoteCatalogFetchResult.Failure(RuntimeException("Network timeout"))

        val refreshed = repository.refreshFromRemote()

        assertFalse(refreshed)
        assertEquals(CatalogSyncStatus.ERROR, repository.syncStatus.value)
        assertEquals(1, repository.mergedCatalog.value.giftCombos.size)
    }
}
