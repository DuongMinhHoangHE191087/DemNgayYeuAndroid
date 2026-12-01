package com.example.shared.catalog.fakes

import com.example.shared.catalog.CatalogCacheMetadata
import com.example.shared.catalog.CatalogOverlayDocument
import com.example.shared.catalog.LoveCatalogDocument
import com.example.shared.catalog.LoveCatalogJson
import com.example.shared.catalog.LoveCatalogStore

class FakeLoveCatalogStore(
    var seedJson: String = LoveCatalogJson.encodeDocument(LoveCatalogDocument()),
    var cachedRemoteJson: String? = null,
    var cacheMetadata: CatalogCacheMetadata = CatalogCacheMetadata(),
    var userOverlay: CatalogOverlayDocument = CatalogOverlayDocument(),
) : LoveCatalogStore {

    override suspend fun loadBundledSeedJson(): String = seedJson

    override suspend fun loadCachedRemoteJson(): String? = cachedRemoteJson

    override suspend fun saveCachedRemoteJson(rawJson: String, metadata: CatalogCacheMetadata) {
        this.cachedRemoteJson = rawJson
        this.cacheMetadata = metadata
    }

    override suspend fun loadCacheMetadata(): CatalogCacheMetadata = cacheMetadata

    override suspend fun loadUserOverlay(): CatalogOverlayDocument = userOverlay

    override suspend fun saveUserOverlay(overlay: CatalogOverlayDocument) {
        this.userOverlay = overlay
    }
}
