package com.example.data.catalog

import com.example.shared.catalog.LoveCatalogStore

/** Tiny internal holder avoiding getter proliferation on AppServiceLocator. */
internal object LoveCatalogStoreHolder {
    @Volatile
    var storeOrNull: LoveCatalogStore? = null
}
