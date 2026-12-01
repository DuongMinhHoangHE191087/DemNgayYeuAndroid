import Foundation

public final class IosLoveCatalogService: @unchecked Sendable {
    private let lock = NSLock()
    private var bundledDocument: LoveCatalogDocument
    private var remoteDocument: LoveCatalogDocument?
    private var userOverlay: CatalogOverlayDocument
    private var effectiveCatalog: LoveCatalogDocument
    private let overlayFileUrl: URL?

    public init(overlayFileUrl: URL? = nil, bundledDoc: LoveCatalogDocument? = nil) {
        self.overlayFileUrl = overlayFileUrl ?? Self.defaultOverlayFileUrl()
        let bundled = bundledDoc ?? Self.loadBundledCatalog()
        self.bundledDocument = bundled
        self.userOverlay = CatalogOverlayDocument()
        self.effectiveCatalog = bundled

        loadOverlayFromDisk()
        recomputeEffective()
    }

    public static func defaultOverlayFileUrl() -> URL? {
        let fm = FileManager.default
        guard let appSupport = fm.urls(for: .applicationSupportDirectory, in: .userDomainMask).first else {
            return nil
        }
        let catalogDir = appSupport.appendingPathComponent("InLoveCatalog", isDirectory: true)
        try? fm.createDirectory(at: catalogDir, withIntermediateDirectories: true)
        return catalogDir.appendingPathComponent("user_overlay.json")
    }

    public static func loadBundledCatalog() -> LoveCatalogDocument {
        #if canImport(Foundation)
        if let url = Bundle.module.url(forResource: "inlove_catalog_v1", withExtension: "json"),
           let data = try? Data(contentsOf: url),
           let doc = try? JSONDecoder().decode(LoveCatalogDocument.self, from: data) {
            return doc
        }
        #endif
        return LoveCatalogDocument()
    }

    public func getEffectiveCatalog() -> LoveCatalogDocument {
        lock.lock()
        defer { lock.unlock() }
        return effectiveCatalog
    }

    public func getUserOverlay() -> CatalogOverlayDocument {
        lock.lock()
        defer { lock.unlock() }
        return userOverlay
    }

    public func setRemoteDocument(_ doc: LoveCatalogDocument?) {
        lock.lock()
        defer { lock.unlock() }
        self.remoteDocument = doc
        recomputeEffective()
    }

    public func saveOverlay(_ overlay: CatalogOverlayDocument) {
        lock.lock()
        self.userOverlay = overlay
        recomputeEffective()
        lock.unlock()
        persistOverlayToDisk()
    }

    public func deleteItem(id: String) {
        lock.lock()
        userOverlay.deletedIds.insert(id)
        userOverlay.giftCombos.removeAll { $0.id == id }
        userOverlay.coupleItems.removeAll { $0.id == id }
        userOverlay.diningSpots.removeAll { $0.id == id }
        userOverlay.outingTrends.removeAll { $0.id == id }
        userOverlay.milestones.removeAll { $0.id == id }
        recomputeEffective()
        lock.unlock()
        persistOverlayToDisk()
    }

    public func saveCustomGiftCombo(_ item: GiftComboItem) {
        lock.lock()
        userOverlay.giftCombos.removeAll { $0.id == item.id }
        userOverlay.giftCombos.append(item)
        userOverlay.deletedIds.remove(item.id)
        recomputeEffective()
        lock.unlock()
        persistOverlayToDisk()
    }

    public func saveCustomCoupleItem(_ item: CoupleItemEntry) {
        lock.lock()
        userOverlay.coupleItems.removeAll { $0.id == item.id }
        userOverlay.coupleItems.append(item)
        userOverlay.deletedIds.remove(item.id)
        recomputeEffective()
        lock.unlock()
        persistOverlayToDisk()
    }

    public func saveCustomDiningSpot(_ item: DiningSpotIdea) {
        lock.lock()
        userOverlay.diningSpots.removeAll { $0.id == item.id }
        userOverlay.diningSpots.append(item)
        userOverlay.deletedIds.remove(item.id)
        recomputeEffective()
        lock.unlock()
        persistOverlayToDisk()
    }

    public func saveCustomOutingTrend(_ item: OutingTrendIdea) {
        lock.lock()
        userOverlay.outingTrends.removeAll { $0.id == item.id }
        userOverlay.outingTrends.append(item)
        userOverlay.deletedIds.remove(item.id)
        recomputeEffective()
        lock.unlock()
        persistOverlayToDisk()
    }

    public func saveSuggestion(_ suggestion: GeminiSuggestedCatalogItem) {
        if let combo = suggestion.giftCombo {
            saveCustomGiftCombo(combo)
        } else if let couple = suggestion.coupleItem {
            saveCustomCoupleItem(couple)
        } else if let dining = suggestion.diningSpot {
            saveCustomDiningSpot(dining)
        } else if let outing = suggestion.outingTrend {
            saveCustomOutingTrend(outing)
        }
    }

    public func importJsonPack(_ rawJson: String) -> Bool {
        guard let data = rawJson.data(using: .utf8) else { return false }
        if let overlay = try? JSONDecoder().decode(CatalogOverlayDocument.self, from: data) {
            saveOverlay(overlay)
            return true
        } else if let doc = try? JSONDecoder().decode(LoveCatalogDocument.self, from: data) {
            var newOverlay = CatalogOverlayDocument()
            newOverlay.giftCombos = doc.giftCombos
            newOverlay.coupleItems = doc.coupleItems
            newOverlay.diningSpots = doc.diningSpots
            newOverlay.outingTrends = doc.outingTrends
            newOverlay.milestones = doc.milestones
            saveOverlay(newOverlay)
            return true
        }
        return false
    }

    // MARK: - Internal Merging & Persistence

    private func recomputeEffective() {
        var catalog = bundledDocument
        if let remote = remoteDocument {
            catalog.catalogVersion = remote.catalogVersion
            catalog.giftCombos = mergeList(bundled: catalog.giftCombos, remote: remote.giftCombos, overlay: userOverlay.giftCombos, deleted: userOverlay.deletedIds)
            catalog.coupleItems = mergeList(bundled: catalog.coupleItems, remote: remote.coupleItems, overlay: userOverlay.coupleItems, deleted: userOverlay.deletedIds)
            catalog.diningSpots = mergeList(bundled: catalog.diningSpots, remote: remote.diningSpots, overlay: userOverlay.diningSpots, deleted: userOverlay.deletedIds)
            catalog.outingTrends = mergeList(bundled: catalog.outingTrends, remote: remote.outingTrends, overlay: userOverlay.outingTrends, deleted: userOverlay.deletedIds)
            catalog.milestones = mergeList(bundled: catalog.milestones, remote: remote.milestones, overlay: userOverlay.milestones, deleted: userOverlay.deletedIds)
        } else {
            catalog.giftCombos = mergeList(bundled: catalog.giftCombos, remote: [], overlay: userOverlay.giftCombos, deleted: userOverlay.deletedIds)
            catalog.coupleItems = mergeList(bundled: catalog.coupleItems, remote: [], overlay: userOverlay.coupleItems, deleted: userOverlay.deletedIds)
            catalog.diningSpots = mergeList(bundled: catalog.diningSpots, remote: [], overlay: userOverlay.diningSpots, deleted: userOverlay.deletedIds)
            catalog.outingTrends = mergeList(bundled: catalog.outingTrends, remote: [], overlay: userOverlay.outingTrends, deleted: userOverlay.deletedIds)
            catalog.milestones = mergeList(bundled: catalog.milestones, remote: [], overlay: userOverlay.milestones, deleted: userOverlay.deletedIds)
        }
        self.effectiveCatalog = catalog
    }

    private func mergeList<T: Identifiable>(bundled: [T], remote: [T], overlay: [T], deleted: Set<String>) -> [T] where T.ID == String {
        var map: [String: T] = [:]
        var order: [String] = []

        for item in bundled {
            map[item.id] = item
            order.append(item.id)
        }
        for item in remote {
            if map[item.id] == nil { order.append(item.id) }
            map[item.id] = item
        }
        for item in overlay {
            if map[item.id] == nil { order.append(item.id) }
            map[item.id] = item
        }

        return order.compactMap { id -> T? in
            if deleted.contains(id) { return nil }
            return map[id]
        }
    }

    private func loadOverlayFromDisk() {
        guard let url = overlayFileUrl,
              let data = try? Data(contentsOf: url),
              let overlay = try? JSONDecoder().decode(CatalogOverlayDocument.self, from: data) else {
            return
        }
        self.userOverlay = overlay
    }

    private func persistOverlayToDisk() {
        guard let url = overlayFileUrl else { return }
        lock.lock()
        let overlay = self.userOverlay
        lock.unlock()
        guard let data = try? JSONEncoder().encode(overlay) else { return }
        try? data.write(to: url, options: [.atomic])
    }

    // MARK: - Recommendation Queries

    public func recommendGiftCombos(query: CatalogRecommendationQuery) -> [ScoredGiftCombo] {
        lock.lock()
        let items = effectiveCatalog.giftCombos
        lock.unlock()

        var results: [ScoredGiftCombo] = []
        let allergies = normalizedTokens(from: query.dossier.foodAndCare.dislikesOrTaboos + query.dossier.foodAndCare.allergies)

        for item in items {
            if item.removed { continue }
            if isAllergyConflict(allergenTags: item.allergenTags, tabooConcepts: item.tabooConcepts, text: item.title.resolve(isEnglish: query.isEnglish), allergies: allergies) {
                continue
            }
            if let budget = query.budgetTier, budget != .flexible && item.budgetTier != budget {
                continue
            }
            if let maxBudget = query.maxBudgetVnd, item.minVnd > maxBudget {
                continue
            }
            if let recipient = query.recipient, recipient != .any && item.recipient != .any && item.recipient != recipient {
                continue
            }
            if let flowerType = query.flowerTypeId, !flowerType.isEmpty {
                if item.flowerPairing?.flowerTypeId != flowerType {
                    continue
                }
            }
            if !query.searchQuery.isEmpty {
                let s = query.searchQuery.lowercased()
                let titleMatch = item.title.vi.lowercased().contains(s) || item.title.en.lowercased().contains(s)
                let summaryMatch = item.summary.vi.lowercased().contains(s) || item.summary.en.lowercased().contains(s)
                if !titleMatch && !summaryMatch { continue }
            }

            var score = 20
            var reasons: [LocalizedText] = []

            if item.markets.contains(query.marketCode) {
                score += 14
                reasons.append(LocalizedText(vi: "Phù hợp thị trường \(query.marketCode)", en: "Tailored for \(query.marketCode)"))
            } else if item.markets.contains("GLOBAL") {
                score += 6
            } else {
                score -= 18
            }

            let interestOverlap = Set(item.interestTags).intersection(Set(query.dossier.interestCategories))
            if !interestOverlap.isEmpty {
                let boost = min(48, interestOverlap.count * 16)
                score += boost
                reasons.append(LocalizedText(vi: "Hợp sở thích của người ấy", en: "Matches partner interests"))
            }

            let loveLangOverlap = Set(item.loveLanguages).intersection(Set(query.dossier.loveLanguages))
            if !loveLangOverlap.isEmpty {
                score += min(24, loveLangOverlap.count * 12)
                reasons.append(LocalizedText(vi: "Đúng ngôn ngữ tình yêu", en: "Fits love language"))
            }

            if item.origin == .userCustom || item.origin == .userAiSaved {
                score += 8
                reasons.append(LocalizedText(vi: "Ý tưởng bạn đã lưu", en: "Saved idea"))
            }

            results.append(ScoredGiftCombo(item: item, score: score, matchReasons: reasons))
        }

        results.sort {
            if $0.score != $1.score { return $0.score > $1.score }
            return $0.item.id < $1.item.id
        }
        return Array(results.prefix(query.limit))
    }

    public func recommendCoupleItems(query: CatalogRecommendationQuery) -> [ScoredCoupleItem] {
        lock.lock()
        let items = effectiveCatalog.coupleItems
        lock.unlock()

        var results: [ScoredCoupleItem] = []
        for item in items {
            if item.removed { continue }
            if let subtlety = query.subtlety, item.subtlety != subtlety { continue }
            if let budget = query.budgetTier, budget != .flexible && item.budgetTier != budget { continue }
            if !query.searchQuery.isEmpty {
                let s = query.searchQuery.lowercased()
                if !item.title.vi.lowercased().contains(s) && !item.title.en.lowercased().contains(s) { continue }
            }

            var score = 20
            var reasons: [LocalizedText] = []
            if item.markets.contains(query.marketCode) { score += 14 }
            else if item.markets.contains("GLOBAL") { score += 6 }
            if item.subtlety == .subtleEveryday {
                reasons.append(LocalizedText(vi: "Tinh tế đeo hàng ngày", en: "Subtle everyday wear"))
            }
            results.append(ScoredCoupleItem(item: item, score: score, matchReasons: reasons))
        }

        results.sort {
            if $0.score != $1.score { return $0.score > $1.score }
            return $0.item.id < $1.item.id
        }
        return Array(results.prefix(query.limit))
    }

    public func recommendDiningSpots(query: CatalogRecommendationQuery) -> [ScoredDiningSpot] {
        lock.lock()
        let items = effectiveCatalog.diningSpots
        lock.unlock()

        var results: [ScoredDiningSpot] = []
        for item in items {
            if item.removed { continue }
            if let budget = query.budgetTier, budget != .flexible && item.budgetTier != budget { continue }
            if !query.searchQuery.isEmpty {
                let s = query.searchQuery.lowercased()
                if !item.title.vi.lowercased().contains(s) && !item.title.en.lowercased().contains(s) { continue }
            }

            var score = 20
            var reasons: [LocalizedText] = []
            if item.markets.contains(query.marketCode) { score += 14 }
            reasons.append(LocalizedText(vi: "Không gian lãng mạn", en: "Romantic atmosphere"))
            results.append(ScoredDiningSpot(item: item, score: score, matchReasons: reasons))
        }

        results.sort {
            if $0.score != $1.score { return $0.score > $1.score }
            return $0.item.id < $1.item.id
        }
        return Array(results.prefix(query.limit))
    }

    public func recommendOutingTrends(query: CatalogRecommendationQuery) -> [ScoredOutingTrend] {
        lock.lock()
        let items = effectiveCatalog.outingTrends
        lock.unlock()

        var results: [ScoredOutingTrend] = []
        for item in items {
            if item.removed { continue }
            if !query.searchQuery.isEmpty {
                let s = query.searchQuery.lowercased()
                if !item.title.vi.lowercased().contains(s) && !item.title.en.lowercased().contains(s) { continue }
            }

            var score = 20
            var reasons: [LocalizedText] = []
            if item.markets.contains(query.marketCode) { score += 14 }
            reasons.append(LocalizedText(vi: "Trend hẹn hò ấn tượng", en: "Viral dating trend"))
            results.append(ScoredOutingTrend(item: item, score: score, matchReasons: reasons))
        }

        results.sort {
            if $0.score != $1.score { return $0.score > $1.score }
            return $0.item.id < $1.item.id
        }
        return Array(results.prefix(query.limit))
    }

    public func filterMilestones(marketCode: String, kind: MilestoneKind?, searchQuery: String) -> [MilestoneGuideItem] {
        lock.lock()
        let items = effectiveCatalog.milestones
        lock.unlock()

        return items.filter { item in
            if item.removed { return false }
            if let kind = kind, item.kind != kind { return false }
            if !searchQuery.isEmpty {
                let s = searchQuery.lowercased()
                if !item.title.vi.lowercased().contains(s) && !item.title.en.lowercased().contains(s) { return false }
            }
            return true
        }
    }

    // MARK: - Helpers

    private func normalizedTokens(from list: [String]) -> Set<String> {
        var set: Set<String> = []
        for item in list {
            let parts = item.lowercased().components(separatedBy: CharacterSet.alphanumerics.inverted)
            for part in parts where part.count >= 2 {
                set.insert(part)
            }
        }
        return set
    }

    private func isAllergyConflict(allergenTags: [String], tabooConcepts: [String], text: String, allergies: Set<String>) -> Bool {
        if allergies.isEmpty { return false }
        for a in allergenTags where allergies.contains(a.lowercased()) { return true }
        for t in tabooConcepts where allergies.contains(t.lowercased()) { return true }
        let textTokens = normalizedTokens(from: [text])
        return !allergies.intersection(textTokens).isEmpty
    }
}
