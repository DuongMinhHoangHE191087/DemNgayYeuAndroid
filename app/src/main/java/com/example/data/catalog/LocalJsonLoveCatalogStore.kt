package com.example.data.catalog

import android.content.Context
import com.example.shared.catalog.CatalogCacheMetadata
import com.example.shared.catalog.CatalogOverlayDocument
import com.example.shared.catalog.LoveCatalogDocument
import com.example.shared.catalog.LoveCatalogJson
import com.example.shared.catalog.LoveCatalogMerger
import com.example.shared.catalog.LoveCatalogStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Local JSON persistence and bundled asset loader for Love Catalog data.
 *
 * Implements [LoveCatalogStore]:
 * - Reads bundled seed asset `catalog/inlove_catalog_v1.json` as the offline base catalog.
 * - Manages cached remote dynamic catalog pack (`remote_catalog_pack.json`) and metadata (`remote_meta.json`).
 * - Manages user local overlays (`catalog_overlay.json`) with atomic file writes (tmp -> fsync -> rename).
 * - Deterministically merges 3 layers using [LoveCatalogMerger.merge].
 */
class LocalJsonLoveCatalogStore(
    private val catalogDir: File,
    private val assetLoader: suspend () -> String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : LoveCatalogStore {

    constructor(
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        clock: () -> Long = { System.currentTimeMillis() },
    ) : this(
        catalogDir = File(context.applicationContext.filesDir, CATALOG_DIR_NAME),
        assetLoader = {
            withContext(ioDispatcher) {
                context.applicationContext.assets.open(BUNDLED_ASSET_PATH)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            }
        },
        ioDispatcher = ioDispatcher,
        clock = clock,
    )

    private val mutex = Mutex()
    private val seedMutex = Mutex()

    @Volatile
    private var bundledSeedCache: String? = null

    @Volatile
    private var bundledDocCache: Pair<String, LoveCatalogDocument>? = null

    @Volatile
    private var remoteDocCache: Pair<String, LoveCatalogDocument>? = null

    private data class MergedSnapshot(
        val bundledIdentity: String,
        val remoteLength: Long,
        val remoteModified: Long,
        val overlayLength: Long,
        val overlayModified: Long,
        val document: LoveCatalogDocument,
    )

    @Volatile
    private var mergedSnapshot: MergedSnapshot? = null

    override suspend fun loadBundledSeedJson(): String {
        bundledSeedCache?.let { return it }
        return seedMutex.withLock {
            bundledSeedCache?.let { return@withLock it }
            val raw = withContext(ioDispatcher) {
                runCatching { assetLoader() }.getOrElse { "" }
            }
            bundledSeedCache = raw
            raw
        }
    }

    override suspend fun loadCachedRemoteJson(): String? = mutex.withLock {
        withContext(ioDispatcher) {
            val file = File(catalogDir, REMOTE_PACK_FILE)
            if (!file.exists() || !file.isFile || file.length() == 0L) {
                null
            } else {
                runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
            }
        }
    }

    override suspend fun saveCachedRemoteJson(
        rawJson: String,
        metadata: CatalogCacheMetadata,
    ): Unit = mutex.withLock {
        withContext(ioDispatcher) {
            ensureDirectory()
            atomicWrite(File(catalogDir, REMOTE_PACK_FILE), rawJson)
            val metaJson = LoveCatalogJson.encodeMetadata(metadata)
            atomicWrite(File(catalogDir, REMOTE_META_FILE), metaJson)
            remoteDocCache = null
            mergedSnapshot = null
        }
    }

    override suspend fun loadCacheMetadata(): CatalogCacheMetadata = mutex.withLock {
        withContext(ioDispatcher) {
            val file = File(catalogDir, REMOTE_META_FILE)
            if (!file.exists() || !file.isFile) {
                CatalogCacheMetadata()
            } else {
                val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
                if (text.isNullOrBlank()) {
                    CatalogCacheMetadata()
                } else {
                    LoveCatalogJson.decodeMetadataOrNull(text) ?: CatalogCacheMetadata()
                }
            }
        }
    }

    override suspend fun loadUserOverlay(): CatalogOverlayDocument = mutex.withLock {
        withContext(ioDispatcher) {
            val file = File(catalogDir, OVERLAY_FILE)
            if (!file.exists() || !file.isFile) {
                CatalogOverlayDocument()
            } else {
                val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
                if (text.isNullOrBlank()) {
                    CatalogOverlayDocument()
                } else {
                    LoveCatalogJson.decodeOverlayOrNull(text) ?: CatalogOverlayDocument()
                }
            }
        }
    }

    override suspend fun saveUserOverlay(overlay: CatalogOverlayDocument): Unit = mutex.withLock {
        withContext(ioDispatcher) {
            ensureDirectory()
            val stamped = overlay.copy(updatedAtEpochMs = clock())
            val raw = LoveCatalogJson.encodeOverlay(stamped)
            atomicWrite(File(catalogDir, OVERLAY_FILE), raw)
            mergedSnapshot = null
        }
    }

    override suspend fun getMergedCatalog(): LoveCatalogDocument {
        val bundledJson = loadBundledSeedJson()
        val remoteFile = File(catalogDir, REMOTE_PACK_FILE)
        val overlayFile = File(catalogDir, OVERLAY_FILE)
        val remoteLen = if (remoteFile.exists() && remoteFile.isFile) remoteFile.length() else -1L
        val remoteMod = if (remoteLen > 0L) remoteFile.lastModified() else -1L
        val overlayLen = if (overlayFile.exists() && overlayFile.isFile) overlayFile.length() else -1L
        val overlayMod = if (overlayLen > 0L) overlayFile.lastModified() else -1L

        mergedSnapshot?.let { snap ->
            if (snap.bundledIdentity === bundledJson &&
                snap.remoteLength == remoteLen &&
                snap.remoteModified == remoteMod &&
                snap.overlayLength == overlayLen &&
                snap.overlayModified == overlayMod
            ) {
                return snap.document
            }
        }

        val bundled = bundledDocCache?.takeIf { it.first === bundledJson }?.second
            ?: (LoveCatalogJson.decodeDocumentOrNull(bundledJson) ?: LoveCatalogDocument()).also {
                bundledDocCache = bundledJson to it
            }
        val remoteJson = loadCachedRemoteJson()
        val remote = remoteJson?.let { raw ->
            remoteDocCache?.takeIf { it.first == raw }?.second
                ?: LoveCatalogJson.decodeDocumentOrNull(raw)?.also { remoteDocCache = raw to it }
        }
        val overlay = loadUserOverlay()
        val merged = LoveCatalogMerger.merge(bundled, remote, overlay)
        mergedSnapshot = MergedSnapshot(
            bundledIdentity = bundledJson,
            remoteLength = remoteLen,
            remoteModified = remoteMod,
            overlayLength = overlayLen,
            overlayModified = overlayMod,
            document = merged,
        )
        return merged
    }

    suspend fun clearUserOverlay(): Unit = mutex.withLock {
        withContext(ioDispatcher) {
            val file = File(catalogDir, OVERLAY_FILE)
            if (file.exists()) {
                file.delete()
            }
            mergedSnapshot = null
        }
    }

    private fun ensureDirectory() {
        if (!catalogDir.exists()) {
            catalogDir.mkdirs()
        }
    }

    private fun atomicWrite(targetFile: File, content: String) {
        val tmp = File(targetFile.parentFile, "${targetFile.name}.tmp")
        FileOutputStream(tmp).use { fos ->
            fos.write(content.toByteArray(Charsets.UTF_8))
            fos.flush()
            fos.fd.sync()
        }
        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (!tmp.renameTo(targetFile)) {
            tmp.copyTo(targetFile, overwrite = true)
            tmp.delete()
        }
    }

    companion object {
        const val CATALOG_DIR_NAME = "catalog"
        const val BUNDLED_ASSET_PATH = "catalog/inlove_catalog_v1.json"
        const val REMOTE_PACK_FILE = "remote_catalog_pack.json"
        const val REMOTE_META_FILE = "remote_meta.json"
        const val OVERLAY_FILE = "catalog_overlay.json"
    }
}
