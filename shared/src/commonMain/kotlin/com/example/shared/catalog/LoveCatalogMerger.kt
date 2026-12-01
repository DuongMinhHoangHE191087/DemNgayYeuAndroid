package com.example.shared.catalog

object LoveCatalogMerger {

    fun validateDocument(doc: LoveCatalogDocument): CatalogValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (doc.schemaVersion !in 1..LOVE_CATALOG_SCHEMA_VERSION) {
            errors.add("Unsupported schemaVersion: ${doc.schemaVersion} (supported: 1..$LOVE_CATALOG_SCHEMA_VERSION)")
        }

        checkIdsAndText(
            items = doc.milestones,
            categoryName = "milestones",
            getId = { it.id },
            getTitle = { it.title },
            getMarkets = { it.markets },
            errors = errors,
            warnings = warnings,
        )

        checkIdsAndText(
            items = doc.giftCombos,
            categoryName = "giftCombos",
            getId = { it.id },
            getTitle = { it.title },
            getMarkets = { it.markets },
            minVnd = { it.minVnd },
            maxVnd = { it.maxVnd },
            errors = errors,
            warnings = warnings,
        )

        checkIdsAndText(
            items = doc.coupleItems,
            categoryName = "coupleItems",
            getId = { it.id },
            getTitle = { it.title },
            getMarkets = { it.markets },
            minVnd = { it.minVnd },
            maxVnd = { it.maxVnd },
            errors = errors,
            warnings = warnings,
        )

        checkIdsAndText(
            items = doc.diningSpots,
            categoryName = "diningSpots",
            getId = { it.id },
            getTitle = { it.title },
            getMarkets = { it.markets },
            minVnd = { it.minVnd },
            maxVnd = { it.maxVnd },
            errors = errors,
            warnings = warnings,
        )

        checkIdsAndText(
            items = doc.outingTrends,
            categoryName = "outingTrends",
            getId = { it.id },
            getTitle = { it.title },
            getMarkets = { it.markets },
            minVnd = { it.minVnd },
            maxVnd = { it.maxVnd },
            errors = errors,
            warnings = warnings,
        )

        return CatalogValidationResult(
            isValid = errors.isEmpty(),
            errors = errors,
            warnings = warnings,
        )
    }

    private inline fun <T> checkIdsAndText(
        items: List<T>,
        categoryName: String,
        getId: (T) -> String,
        getTitle: (T) -> LocalizedText,
        getMarkets: (T) -> List<String>,
        minVnd: (T) -> Long = { 0L },
        maxVnd: (T) -> Long = { 0L },
        errors: MutableList<String>,
        warnings: MutableList<String>,
    ) {
        val seenIds = mutableSetOf<String>()
        for (item in items) {
            val id = getId(item)
            if (id.isBlank()) {
                errors.add("[$categoryName] Item contains blank id")
            } else if (!seenIds.add(id)) {
                errors.add("[$categoryName] Duplicate id detected: '$id'")
            }

            val title = getTitle(item)
            if (title.vi.isBlank() && title.en.isBlank()) {
                warnings.add("[$categoryName:$id] Both vi and en titles are blank")
            }

            val markets = getMarkets(item)
            if (markets.isEmpty()) {
                warnings.add("[$categoryName:$id] Item has empty markets list")
            }

            val min = minVnd(item)
            val max = maxVnd(item)
            if (min < 0L) {
                errors.add("[$categoryName:$id] minVnd ($min) cannot be negative")
            }
            if (max > 0L && max < min) {
                errors.add("[$categoryName:$id] maxVnd ($max) cannot be less than minVnd ($min)")
            }
        }
    }

    fun merge(
        bundled: LoveCatalogDocument,
        remote: LoveCatalogDocument? = null,
        userOverlay: CatalogOverlayDocument? = null,
    ): LoveCatalogDocument {
        val validRemote = remote?.takeIf {
            it.schemaVersion in 1..LOVE_CATALOG_SCHEMA_VERSION && validateDocument(it).isValid
        }

        val deletedIds = userOverlay?.deletedIds ?: emptySet()

        val mergedTaxonomy = mergeTaxonomy(
            bundled = bundled.taxonomy,
            remote = validRemote?.taxonomy,
            overlay = userOverlay?.taxonomyPatch,
        )

        val mergedMilestones = mergeVertical(
            bundled = bundled.milestones.map { it.copy(origin = ItemSourceOrigin.BUNDLED_SEED) },
            remote = validRemote?.milestones?.map { it.copy(origin = ItemSourceOrigin.REMOTE_DYNAMIC) },
            overlay = userOverlay?.milestones?.map {
                val origin = if (it.origin == ItemSourceOrigin.BUNDLED_SEED || it.origin == ItemSourceOrigin.REMOTE_DYNAMIC) {
                    ItemSourceOrigin.USER_CUSTOM
                } else it.origin
                it.copy(origin = origin)
            },
            getId = { it.id },
            isRemoved = { it.removed },
            deletedIds = deletedIds,
        )

        val mergedGiftCombos = mergeVertical(
            bundled = bundled.giftCombos.map { it.copy(origin = ItemSourceOrigin.BUNDLED_SEED) },
            remote = validRemote?.giftCombos?.map { it.copy(origin = ItemSourceOrigin.REMOTE_DYNAMIC) },
            overlay = userOverlay?.giftCombos?.map {
                val origin = if (it.origin == ItemSourceOrigin.BUNDLED_SEED || it.origin == ItemSourceOrigin.REMOTE_DYNAMIC) {
                    ItemSourceOrigin.USER_CUSTOM
                } else it.origin
                it.copy(origin = origin)
            },
            getId = { it.id },
            isRemoved = { it.removed },
            deletedIds = deletedIds,
        )

        val mergedCoupleItems = mergeVertical(
            bundled = bundled.coupleItems.map { it.copy(origin = ItemSourceOrigin.BUNDLED_SEED) },
            remote = validRemote?.coupleItems?.map { it.copy(origin = ItemSourceOrigin.REMOTE_DYNAMIC) },
            overlay = userOverlay?.coupleItems?.map {
                val origin = if (it.origin == ItemSourceOrigin.BUNDLED_SEED || it.origin == ItemSourceOrigin.REMOTE_DYNAMIC) {
                    ItemSourceOrigin.USER_CUSTOM
                } else it.origin
                it.copy(origin = origin)
            },
            getId = { it.id },
            isRemoved = { it.removed },
            deletedIds = deletedIds,
        )

        val mergedDiningSpots = mergeVertical(
            bundled = bundled.diningSpots.map { it.copy(origin = ItemSourceOrigin.BUNDLED_SEED) },
            remote = validRemote?.diningSpots?.map { it.copy(origin = ItemSourceOrigin.REMOTE_DYNAMIC) },
            overlay = userOverlay?.diningSpots?.map {
                val origin = if (it.origin == ItemSourceOrigin.BUNDLED_SEED || it.origin == ItemSourceOrigin.REMOTE_DYNAMIC) {
                    ItemSourceOrigin.USER_CUSTOM
                } else it.origin
                it.copy(origin = origin)
            },
            getId = { it.id },
            isRemoved = { it.removed },
            deletedIds = deletedIds,
        )

        val mergedOutingTrends = mergeVertical(
            bundled = bundled.outingTrends.map { it.copy(origin = ItemSourceOrigin.BUNDLED_SEED) },
            remote = validRemote?.outingTrends?.map { it.copy(origin = ItemSourceOrigin.REMOTE_DYNAMIC) },
            overlay = userOverlay?.outingTrends?.map {
                val origin = if (it.origin == ItemSourceOrigin.BUNDLED_SEED || it.origin == ItemSourceOrigin.REMOTE_DYNAMIC) {
                    ItemSourceOrigin.USER_CUSTOM
                } else it.origin
                it.copy(origin = origin)
            },
            getId = { it.id },
            isRemoved = { it.removed },
            deletedIds = deletedIds,
        )

        return LoveCatalogDocument(
            schemaVersion = bundled.schemaVersion,
            catalogVersion = validRemote?.catalogVersion?.ifBlank { null } ?: bundled.catalogVersion,
            updatedAtIso = validRemote?.updatedAtIso?.ifBlank { null } ?: bundled.updatedAtIso,
            taxonomy = mergedTaxonomy,
            milestones = mergedMilestones,
            giftCombos = mergedGiftCombos,
            coupleItems = mergedCoupleItems,
            diningSpots = mergedDiningSpots,
            outingTrends = mergedOutingTrends,
        )
    }

    private inline fun <T> mergeVertical(
        bundled: List<T>,
        remote: List<T>?,
        overlay: List<T>?,
        getId: (T) -> String,
        isRemoved: (T) -> Boolean,
        deletedIds: Set<String>,
    ): List<T> {
        val map = LinkedHashMap<String, T>()
        for (item in bundled) {
            map[getId(item)] = item
        }
        if (remote != null) {
            for (item in remote) {
                map[getId(item)] = item
            }
        }
        if (overlay != null) {
            for (item in overlay) {
                map[getId(item)] = item
            }
        }
        return map.values.filter { !isRemoved(it) && getId(it) !in deletedIds }
    }

    private fun mergeTaxonomy(
        bundled: PreferenceTaxonomy,
        remote: PreferenceTaxonomy?,
        overlay: PreferenceTaxonomy?,
    ): PreferenceTaxonomy {
        return PreferenceTaxonomy(
            markets = mergeTaxonomyOptions(bundled.markets, remote?.markets, overlay?.markets),
            interests = mergeTaxonomyOptions(bundled.interests, remote?.interests, overlay?.interests),
            occasions = mergeTaxonomyOptions(bundled.occasions, remote?.occasions, overlay?.occasions),
            flowerTypes = mergeTaxonomyOptions(bundled.flowerTypes, remote?.flowerTypes, overlay?.flowerTypes),
            dietaryTags = mergeTaxonomyOptions(bundled.dietaryTags, remote?.dietaryTags, overlay?.dietaryTags),
            vibeTags = mergeTaxonomyOptions(bundled.vibeTags, remote?.vibeTags, overlay?.vibeTags),
        )
    }

    private fun mergeTaxonomyOptions(
        bundled: List<TaxonomyOption>,
        remote: List<TaxonomyOption>?,
        overlay: List<TaxonomyOption>?,
    ): List<TaxonomyOption> {
        val map = LinkedHashMap<String, TaxonomyOption>()
        for (opt in bundled) {
            map[opt.id] = opt
        }
        if (remote != null) {
            for (opt in remote) {
                map[opt.id] = opt
            }
        }
        if (overlay != null) {
            for (opt in overlay) {
                map[opt.id] = opt
            }
        }
        return map.values.filter { !it.deprecated }
    }
}
