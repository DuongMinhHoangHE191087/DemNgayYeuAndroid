# Dynamic Love Catalog & Local-Only BYOK Gemini Architecture Spec

- **Status**: Phase 1 Architecture Spec (Ready for Phase 2 Parallel Implementation)
- **Target Platforms**: `:shared` (KMP Common + iOS Bridge), `:app` (Android Jetpack Compose), `iosApp` (SwiftPM `InLoveIosCore` + SwiftUI)
- **Non-Goals**: No Room DB schema migration (Room v12/v13/v14 hashes remain untouched); no new Android Gradle dependencies or plugins; no server-side storage or proxying of user BYOK Gemini keys; no changes to monetization SKUs (`vip_monthly`, `vip_yearly`, `vip_lifetime`).

---

## 1. Codebase Audit, Guardrails & Critical Gotchas

### 1.1 File-Size Budget & Headroom Audit (`ARCH-02`)
`scripts/qa/check-architecture.mjs` enforces `DEFAULT_MAX_LINES = 550` across **all** `.kt` files under `app/src/main/java/com/example/**`, `shared/src/**`, and **all** `.swift` files under `iosApp/**` unless explicitly listed in `REFACTORED_FILE_CAPS` or `LEGACY_RATCHET_CAPS`.

| File | Current Lines | Cap | Headroom | Strategy |
| --- | ---: | ---: | ---: | --- |
| `shared/src/iosMain/kotlin/com/example/ios/IosInLoveFacade.kt` | 533 | 550 | **17** | **DO NOT EDIT.** Create new `IosCatalogAndByokFacade.kt` (<= 300 lines). |
| `app/src/main/java/com/example/ui/screens/SettingsScreen.kt` | 1052 | 1071 | **19** | **Has uncommitted user WIP.** Extract UI into `ui/screens/settings/`; add <= 12 lines of callsite wiring only. |
| `app/src/main/java/com/example/ui/screens/GiftScreen.kt` | 540 | 650 | **110** | Extract discovery/modals into `ui/screens/gift/`; add <= 45 lines of wiring. |
| `app/src/main/java/com/example/ui/viewmodel/InLoveViewModel.kt` | 1333 | 1550 | **217** | Extract logic into `ui/viewmodel/controllers/`; add <= 50 lines of delegation. |
| `app/src/main/java/com/example/di/AppServiceLocator.kt` | 358 | 550 | **192** | Add catalog + BYOK singletons (~75 lines -> ~433 lines). |
| `app/src/main/java/com/example/data/ai/HybridAiGiftAdvisorRepository.kt` | 324 | 550 | **226** | Add optional BYOK direct routing (~55 lines -> ~379 lines). |
| `app/src/main/java/com/example/ui/screens/gift/AiGiftConciergeSection.kt` | 385 | 550 | **165** | Add BYOK source pill + unlimited quota display (~25 lines -> ~410 lines). |
| `app/src/main/java/com/example/MainActivity.kt` | 640 | 665 | **25** | **DO NOT EDIT.** |
| `app/src/main/java/com/example/ui/screens/CalendarScreen.kt` | 1497 | 1526 | **29** | **DO NOT EDIT** (milestone guide lives in Gift/Discovery tab). |
| `iosApp/InLoveIos/AppEnvironment.swift` | 480 | 550 | **70** | Delegate to new `CatalogAndGeminiState.swift` (+<= 25 lines in `AppEnvironment.swift`). |
| `iosApp/InLoveIos/Views/SettingsView.swift` | 341 | 550 | **209** | **Has uncommitted user WIP.** Extract BYOK views; add <= 15 lines callsite. |
| `iosApp/InLoveIos/Views/GiftConciergeView.swift` | 383 | 550 | **167** | Extract discovery view; add <= 25 lines callsite. |
| `iosApp/InLoveIos/Bridge/SharedKmpBridgeAdapter.swift` | 229 | 550 | **321** | Add catalog/BYOK bridge methods (~50 lines -> ~279 lines). |

### 1.2 Build, Dependency & Platform Gotchas
1. **Zero New Android Dependencies Required**:
   - `:shared` already includes `kotlinx-serialization-json` (1.11.0), `kotlinx-datetime` (0.8.0), and `kotlinx-coroutines-core` (1.11.0).
   - `:app` does **not** apply `kotlin.serialization` and `:shared` declares `kotlinx-serialization-json` as `implementation` (not `api`). Therefore **all `@Serializable` models and JSON wire codecs (`LoveCatalogJson`, `GeminiRestWireCodec`) MUST reside in `:shared` (`commonMain`)** and expose plain `String`/data-class methods to `:app` (matching `PartnerDossierJson` and `AiGiftAdviceJson`).
   - `:app` already includes `okhttp` (`libs.okhttp` 4.10.0), `firebase-firestore`, `firebase-auth`, and `firebase-functions`.
   - `:app` does **not** include deprecated `androidx.security:security-crypto`. With `minSdk = 24` (>= API 23), `LocalGeminiApiKeyStore` uses built-in **Android Keystore AES-256-GCM** (`KeyGenParameterSpec` + `Cipher("AES/GCM/NoPadding")`) directly—zero third-party crypto dependency.
2. **Android Backup Rules Gotcha (`FullBackupContent` Lint)**:
   - Both `app/src/main/res/xml/backup_rules.xml` and `data_extraction_rules.xml` already use a strict **allowlist** (`<include domain="file" path="media" ... />`).
   - Everything outside `files/media/`—including `SharedPreferences` (`inlove_byok_gemini_secure`) and `filesDir/catalog/`—is **automatically excluded** from cloud backup and device transfer.
   - **DO NOT** add `<exclude domain="sharedpref" ... />` to either XML file; Android Lint (`FullBackupContent`) fails when an `<exclude>` targets a path outside `<include>`.
3. **Compose Single-Scroll Invariant (`MainTabsScrollTest`)**:
   - `MainTabsScrollTest.kt` asserts `onAllNodes(hasVerticalScrollAction()).fetchSemanticsNodes().size == 1` on every main tab (`Home`, `Calendar`, `Gift`, `Settings`).
   - Any section embedded inside `GiftScreen` or `SettingsScreen` MUST NOT contain a nested vertical scroll container (horizontal `LazyRow` / `FlowRow` is allowed; full editors and Gemini Q&A chat MUST open in a `ModalBottomSheet` or `Dialog`).
   - `MainTabsScrollTest` also asserts `settings_login_sync_card` is displayed, `language_selection_toggle` exists, `settings_legal_section` is reachable, and **`settings_privacy_notice` DOES NOT EXIST** inside `SettingsScreen`. Place the new BYOK Gemini & Dynamic Catalog card between Section 4 (Notifications) and Section 5 (Security), and never reuse the tag `settings_privacy_notice`.
4. **iOS `Package.swift` StrictConcurrency & Bundled Resources**:
   - `iosApp/Packages/InLoveIosCore/Package.swift` enables `.enableExperimentalFeature("StrictConcurrency")`. Every new Swift model/service MUST be `Sendable`, an `actor`, or `@MainActor`.
   - `Package.swift` currently omits `resources:`. It MUST add `resources: [.process("Resources")]` to `.target(name: "InLoveIosCore", ...)` so `Bundle.module.url(forResource: "inlove_catalog_v1", withExtension: "json")` resolves in `swift test` and Xcode.
5. **QA Gate Compliance Checklist**:
   - **ARCH-01 / GG-01**: Zero `androidx.room.*` / `com.google.firebase.firestore.*` in `app/.../ui/**`; zero `android.*`, `java.*`, `javax.*`, `com.google.firebase.*`, `com.squareup.moshi.*`, `com.app.plugin.*` in `shared/src/commonMain/**`.
   - **ARCH-03**: Never call `OutlinedTextFieldDefaults.colors(` outside `ui/designsystem/` (use `inLoveOutlinedTextFieldColors()` or `InLoveTextField`). Never use `Color.Gray` or `Color.LightGray` in any new or refactored UI file (use `TextDarkPlum`, `TextSubtlePlum`, `InLoveColors.*`). Minimum `48.dp` (`MinTouchBox`) touch targets everywhere.
   - **ARCH-04**: Do not touch SKU definitions.
   - **ARCH-05**: **ZERO internal/storage jargon** in UI string literals in `app/.../ui/**` and `iosApp/InLoveIos/**`. Forbidden regex: `cơ sở dữ liệu|from the database|in the database|\bSQLite\b|\bRoom DB\b|\bSharedPreferences\b|\bFirestore\b`. Use natural copy: *"bộ nhớ mã hóa trên máy"*, *"dữ liệu trực tuyến"*, *"máy chủ InLove"*, *"dữ liệu của tôi"*.
   - **`check-fakes.mjs`**: Every `interface` in `shared/src/commonMain` ending in `Gateway|Api|Invoker|Storage|Store|Clock|Engine` MUST have `class Fake<Name>` in `fakes/`, `testing/`, or `commonTest`:
     - `LoveCatalogStore` -> `shared/src/commonMain/kotlin/com/example/shared/catalog/fakes/FakeLoveCatalogStore.kt`
     - `DirectGeminiGateway` -> `shared/src/commonMain/kotlin/com/example/shared/ai/fakes/FakeDirectGeminiGateway.kt`
     - Keep `LoveCatalogRecommendationEngine` and `LoveCatalogMerger` as concrete `object`s (no interface needed).
   - **`check-ios-bridge.sh`**: In `shared/src/iosMain/kotlin/com/example/ios/IosCatalogAndByokFacade.kt`, every public `fun` and constructor MUST have `@Throws(Exception::class)` or `// no-throw: <reason>`, zero default parameter values, zero `value class`, zero `kotlin.Result`, zero generic interfaces, zero `runBlocking`.

---

## 2. Capability A — Dynamic, Zero-Code-Update Love Catalog & Recommendation Engine

### 2.1 Zero-Code-Update 3-Layer Data Flow

```mermaid
flowchart LR
    A["Layer 1: Bundled Seed JSON<br/>assets/catalog/inlove_catalog_v1.json<br/>(offline-first fallback)"] --> M["LoveCatalogMerger<br/>(:shared commonMain)"]
    B["Layer 2: Remote Dynamic JSON<br/>Firestore dynamic_catalog/current<br/>OR HTTPS JSON URL + ETag cache"] --> M
    C["Layer 3: User Custom Overlay<br/>filesDir/catalog/user_overlay.json<br/>(Manual + JSON Import + 1-Tap AI Save)"] --> M
    M --> D["Effective LoveCatalogDocument<br/>(versioned, validated, merged by ID)"]
    D --> E["LoveCatalogRecommendationEngine<br/>(scores by Market, Dossier, Budget,<br/>Occasion, Flower+Companion, Allergies)"]
    E --> F["Android Gift/Discovery UI &<br/>iOS GiftConcierge/Discovery UI"]
```

**Why zero-code-update works**:
- Every taxonomy list (`markets`, `interests`, `occasions`, `flowerTypes`, `dietaryTags`, `vibeTags`) is **data-driven (`List<TaxonomyOption>`)**, not closed enums! Only coarse structural discriminators (`BudgetTier`, `RecipientTarget`, `SubtletyLevel`, `MilestoneKind`, `ItemSourceOrigin`) use enums, and lenient JSON decoding (`ignoreUnknownKeys = true`, `coerceInputValues = true`) ignores future additive fields gracefully.
- Publishers can ship new markets (e.g. `TH`, `AU`), new trending dates, new seasonal combos (e.g. Valentine 2027), or new flower pairings simply by updating the JSON document in Firestore (`dynamic_catalog/current`) or hosting a static HTTPS JSON pack—no Play Store / App Store release required.

### 2.2 Pure KMP `:shared` Catalog Package (`shared/src/commonMain/kotlin/com/example/shared/catalog/`)

#### File 1: `LoveCatalogModels.kt` (target ~290 lines)
Exact canonical `@Serializable` contract shared across Kotlin, JSON assets, and Swift `Codable`:

```kotlin
package com.example.shared.catalog

import com.example.shared.dossier.LoveLanguage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val LOVE_CATALOG_SCHEMA_VERSION: Int = 1

@Serializable
data class LocalizedText(
    val vi: String,
    val en: String,
) {
    fun resolve(isEnglish: Boolean): String =
        if (isEnglish) en.ifBlank { vi } else vi.ifBlank { en }
}

@Serializable
enum class CatalogMarket(val code: String) {
    VN("VN"),
    US("US"),
    EU("EU"),
    KR("KR"),
    JP("JP"),
    GLOBAL("GLOBAL"),
}

@Serializable
enum class BudgetTier {
    UNDER_300K,     // < 300k VND / < $15
    MID_300K_800K,  // 300k–800k VND / $15–$40
    PREMIUM_800K_2M,// 800k–2M VND / $40–$100
    LUXURY_2M_PLUS, // > 2M VND / $100+
    FLEXIBLE,
}

@Serializable
enum class RecipientTarget { FOR_HER, FOR_HIM, FOR_BOTH, ANY }

@Serializable
enum class SubtletyLevel { SUBTLE_EVERYDAY, BALANCED, PLAYFUL_STATEMENT }

@Serializable
enum class MilestoneKind { DAY_MILESTONE, YEAR_ANNIVERSARY, COUPLE_OCCASION }

@Serializable
enum class ItemSourceOrigin { BUNDLED_SEED, REMOTE_DYNAMIC, USER_CUSTOM, USER_AI_SAVED }

@Serializable
data class TaxonomyOption(
    val id: String,
    val label: LocalizedText,
    val emoji: String = "",
    val aliases: List<String> = emptyList(),
    val group: String = "",
    val deprecated: Boolean = false,
)

@Serializable
data class PreferenceTaxonomy(
    val markets: List<TaxonomyOption> = emptyList(),
    val interests: List<TaxonomyOption> = emptyList(),
    val occasions: List<TaxonomyOption> = emptyList(),
    val flowerTypes: List<TaxonomyOption> = emptyList(),
    val dietaryTags: List<TaxonomyOption> = emptyList(),
    val vibeTags: List<TaxonomyOption> = emptyList(),
)

@Serializable
data class MilestoneGuideItem(
    val id: String,
    val kind: MilestoneKind = MilestoneKind.COUPLE_OCCASION,
    val dayCount: Int? = null,
    val yearCount: Int? = null,
    val dateRule: String = "", // e.g. "day:100", "year:1", "solar:02-14", "lunar:07-07", "solar:11-22"
    val title: LocalizedText,
    val traditionalTheme: LocalizedText = LocalizedText("", ""),
    val modernTheme: LocalizedText = LocalizedText("", ""),
    val symbolicFlower: LocalizedText = LocalizedText("", ""),
    val emotionalMeaning: LocalizedText = LocalizedText("", ""),
    val prepLeadDays: Int = 7,
    val prepChecklist: List<LocalizedText> = emptyList(),
    val culturalTaboos: List<LocalizedText> = emptyList(),
    val markets: List<String> = listOf("GLOBAL"),
    val tags: List<String> = emptyList(),
    val origin: ItemSourceOrigin = ItemSourceOrigin.BUNDLED_SEED,
    val removed: Boolean = false,
)

@Serializable
data class FlowerCompanionPairing(
    val flowerTypeId: String,
    val flowerName: LocalizedText,
    val flowerMeaning: LocalizedText,
    val companionGift: LocalizedText,
    val whyItWorks: LocalizedText,
    val cardNoteSample: LocalizedText = LocalizedText("", ""),
)

@Serializable
data class GiftComboItem(
    val id: String,
    val title: LocalizedText,
    val summary: LocalizedText,
    val recipient: RecipientTarget = RecipientTarget.ANY,
    val budgetTier: BudgetTier = BudgetTier.MID_300K_800K,
    val minVnd: Long = 0L,
    val maxVnd: Long = 0L,
    val minUsd: Int = 0,
    val maxUsd: Int = 0,
    val flowerPairing: FlowerCompanionPairing? = null,
    val components: List<LocalizedText> = emptyList(),
    val whyItWorks: LocalizedText = LocalizedText("", ""),
    val prepTips: LocalizedText = LocalizedText("", ""),
    val leadTimeDays: Int = 1,
    val occasionIds: List<String> = emptyList(),
    val interestTags: List<String> = emptyList(),
    val loveLanguages: List<LoveLanguage> = emptyList(),
    val allergenTags: List<String> = emptyList(),
    val tabooConcepts: List<String> = emptyList(),
    val markets: List<String> = listOf("GLOBAL"),
    val origin: ItemSourceOrigin = ItemSourceOrigin.BUNDLED_SEED,
    val removed: Boolean = false,
)

@Serializable
data class CoupleItemEntry(
    val id: String,
    val title: LocalizedText,
    val subtitle: LocalizedText,
    val subtlety: SubtletyLevel = SubtletyLevel.SUBTLE_EVERYDAY,
    val category: String = "accessories",
    val budgetTier: BudgetTier = BudgetTier.MID_300K_800K,
    val minVnd: Long = 0L,
    val maxVnd: Long = 0L,
    val minUsd: Int = 0,
    val maxUsd: Int = 0,
    val whyCouplesLoveIt: LocalizedText = LocalizedText("", ""),
    val sizingOrPrepHint: LocalizedText = LocalizedText("", ""),
    val occasionIds: List<String> = emptyList(),
    val interestTags: List<String> = emptyList(),
    val loveLanguages: List<LoveLanguage> = emptyList(),
    val allergenTags: List<String> = emptyList(),
    val markets: List<String> = listOf("GLOBAL"),
    val origin: ItemSourceOrigin = ItemSourceOrigin.BUNDLED_SEED,
    val removed: Boolean = false,
)

@Serializable
data class DiningSpotIdea(
    val id: String,
    val title: LocalizedText,
    val cuisineCategory: LocalizedText,
    val signatureDishes: List<LocalizedText> = emptyList(),
    val ambience: LocalizedText = LocalizedText("", ""),
    val budgetTier: BudgetTier = BudgetTier.MID_300K_800K,
    val minVnd: Long = 0L,
    val maxVnd: Long = 0L,
    val minUsd: Int = 0,
    val maxUsd: Int = 0,
    val reservationTips: LocalizedText = LocalizedText("", ""),
    val dietaryTags: List<String> = emptyList(),
    val allergenTags: List<String> = emptyList(),
    val interestTags: List<String> = emptyList(),
    val loveLanguages: List<LoveLanguage> = emptyList(),
    val occasionIds: List<String> = emptyList(),
    val markets: List<String> = listOf("GLOBAL"),
    val origin: ItemSourceOrigin = ItemSourceOrigin.BUNDLED_SEED,
    val removed: Boolean = false,
)

@Serializable
data class OutingTrendIdea(
    val id: String,
    val title: LocalizedText,
    val trendSource: String = "",
    val vibeSummary: LocalizedText,
    val stepByStepPlan: List<LocalizedText> = emptyList(),
    val pairedFoodIdea: LocalizedText = LocalizedText("", ""),
    val durationHours: Double = 3.0,
    val budgetTier: BudgetTier = BudgetTier.MID_300K_800K,
    val minVnd: Long = 0L,
    val maxVnd: Long = 0L,
    val minUsd: Int = 0,
    val maxUsd: Int = 0,
    val prepTips: LocalizedText = LocalizedText("", ""),
    val interestTags: List<String> = emptyList(),
    val loveLanguages: List<LoveLanguage> = emptyList(),
    val occasionIds: List<String> = emptyList(),
    val allergenTags: List<String> = emptyList(),
    val markets: List<String> = listOf("GLOBAL"),
    val origin: ItemSourceOrigin = ItemSourceOrigin.BUNDLED_SEED,
    val removed: Boolean = false,
)

@Serializable
data class LoveCatalogDocument(
    val schemaVersion: Int = LOVE_CATALOG_SCHEMA_VERSION,
    val catalogVersion: String = "1.0.0",
    val updatedAtIso: String = "",
    val taxonomy: PreferenceTaxonomy = PreferenceTaxonomy(),
    val milestones: List<MilestoneGuideItem> = emptyList(),
    val giftCombos: List<GiftComboItem> = emptyList(),
    val coupleItems: List<CoupleItemEntry> = emptyList(),
    val diningSpots: List<DiningSpotIdea> = emptyList(),
    val outingTrends: List<OutingTrendIdea> = emptyList(),
)

@Serializable
data class CatalogOverlayDocument(
    val schemaVersion: Int = LOVE_CATALOG_SCHEMA_VERSION,
    val overlayId: String = "user_local",
    val updatedAtEpochMs: Long = 0L,
    val taxonomyPatch: PreferenceTaxonomy = PreferenceTaxonomy(),
    val milestones: List<MilestoneGuideItem> = emptyList(),
    val giftCombos: List<GiftComboItem> = emptyList(),
    val coupleItems: List<CoupleItemEntry> = emptyList(),
    val diningSpots: List<DiningSpotIdea> = emptyList(),
    val outingTrends: List<OutingTrendIdea> = emptyList(),
    val deletedIds: Set<String> = emptySet(),
)

@Serializable
data class CatalogValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
)
```

`LoveCatalogJson` object (in `LoveCatalogModels.kt` or `LoveCatalogMerger.kt`):
- Uses `Json { ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true; coerceInputValues = true }`.
- Exposes `encodeDocument`, `decodeDocumentOrNull`, `encodeOverlay`, `decodeOverlayOrNull`, `parsePackOrOverlay(rawJson): CatalogOverlayDocument?` (accepts either a full `LoveCatalogDocument` or a `CatalogOverlayDocument` when users import a JSON pack!).

#### File 2: `LoveCatalogMerger.kt` (target ~200 lines)
Concrete `object LoveCatalogMerger`:
- `validateDocument(doc: LoveCatalogDocument): CatalogValidationResult`:
  - Rejects `doc.schemaVersion !in 1..LOVE_CATALOG_SCHEMA_VERSION`.
  - Rejects blank IDs or duplicate IDs within the same vertical.
  - Rejects `minVnd < 0` or `maxVnd in 1 until minVnd`.
  - Warns if any item has empty `markets` or missing `vi`/`en` text.
- `merge(bundled: LoveCatalogDocument, remote: LoveCatalogDocument?, userOverlay: CatalogOverlayDocument?): LoveCatalogDocument`:
  1. Validates `remote`; if invalid or incompatible `schemaVersion`, silently ignores `remote` and keeps `bundled`.
  2. Tags `bundled` items as `BUNDLED_SEED`, `remote` items as `REMOTE_DYNAMIC`, and preserves `USER_CUSTOM` / `USER_AI_SAVED` on `userOverlay` items.
  3. Deterministically merges each vertical list via `LinkedHashMap<String, T>` in order `bundled -> remote -> userOverlay`, dropping any item whose `removed == true` or `id in userOverlay.deletedIds`.
  4. Merges `PreferenceTaxonomy` lists (`markets`, `interests`, `occasions`, `flowerTypes`, `dietaryTags`, `vibeTags`) by `id`, dropping `deprecated == true` only when overridden, allowing zero-code addition of new options.
  5. Sets effective `catalogVersion` to `remote?.catalogVersion ?: bundled.catalogVersion`.

#### File 3: `LoveCatalogRecommendationEngine.kt` (target ~290 lines)
Concrete `object LoveCatalogRecommendationEngine`:
- `CatalogRecommendationQuery`:
  ```kotlin
  @Serializable
  data class CatalogRecommendationQuery(
      val marketCode: String = "VN",
      val dossier: PartnerDossier = PartnerDossier(),
      val budgetTier: BudgetTier? = null,
      val maxBudgetVnd: Long? = null,
      val occasionId: String? = null,
      val recipient: RecipientTarget? = null,
      val flowerTypeId: String? = null,
      val subtlety: SubtletyLevel? = null,
      val dietaryFilter: String? = null,
      val searchQuery: String = "",
      val isEnglish: Boolean = false,
      val limit: Int = 20,
  )
  ```
- `ScoredCatalogEntry<T>` (generic in Kotlin commonMain; iOS bridge serializes concrete list DTOs so zero generic interfaces cross into ObjC/Swift!):
  ```kotlin
  @Serializable
  data class ScoredGiftCombo(val item: GiftComboItem, val score: Int, val matchReasons: List<LocalizedText>)
  @Serializable
  data class ScoredCoupleItem(val item: CoupleItemEntry, val score: Int, val matchReasons: List<LocalizedText>)
  @Serializable
  data class ScoredDiningSpot(val item: DiningSpotIdea, val score: Int, val matchReasons: List<LocalizedText>)
  @Serializable
  data class ScoredOutingTrend(val item: OutingTrendIdea, val score: Int, val matchReasons: List<LocalizedText>)
  ```
- **Scoring & Filtering Rules**:
  1. **Hard Exclusion (Allergies & Dislikes)**: Reuses `PartnerInterestCatalog.stripDiacritics` + semantic allergy alias map (`pollen/flowers`, `nuts/peanuts`, `dairy/milk`, `caffeine/coffee`, `scent/perfume`, `seafood`, `alcohol`, `gluten`). Any `GiftComboItem`, `DiningSpotIdea`, `OutingTrendIdea`, or `CoupleItemEntry` whose `allergenTags`, `tabooConcepts`, or localized title/dishes hit an allergy/dislike token is excluded!
  2. **Hard Filters (when explicitly selected by user)**: `budgetTier`, `maxBudgetVnd` (effective budget = `query.maxBudgetVnd ?: dossier.budgetMaxVnd`), `recipient` (`ANY` always matches), `flowerTypeId` (filters combos with `flowerPairing?.flowerTypeId == flowerTypeId`), `subtlety`, `dietaryFilter`, and diacritic-insensitive `searchQuery`.
  3. **Deterministic Multi-Factor Score**:
     - Base score: `20`
     - Exact market match (`marketCode in item.markets`): `+14`; fallback `"GLOBAL" in item.markets`: `+6`; other market: `-18` (demotes out-of-market items without hiding user custom items)
     - Interest tag match against `dossier.interestCategories` (normalized): `+16` each (capped at +48)
     - Love language match against `dossier.loveLanguages`: `+12` each (capped at +24)
     - Freeform likes / favoriteFoods / favoriteColors / favoriteScents / goToDrinks token hit: `+8` each (capped at +24)
     - Occasion match (`occasionId in item.occasionIds` or `"any"`): `+15`
     - User-created or AI-saved boost (`USER_CUSTOM` / `USER_AI_SAVED`): `+8`
     - Past gift title deduplication (`dossier.giftHistory`): `-35`
     - Tie-breaker: `id` ascending (100% deterministic across Android & iOS).
  4. **Public API**:
     - `recommendGiftCombos(catalog, query): List<ScoredGiftCombo>`
     - `recommendFlowerPairings(catalog, flowerTypeId, query): List<ScoredGiftCombo>`
     - `recommendCoupleItems(catalog, query): List<ScoredCoupleItem>`
     - `recommendDiningSpots(catalog, query): List<ScoredDiningSpot>`
     - `recommendOutingTrends(catalog, query): List<ScoredOutingTrend>`
     - `filterMilestones(catalog, marketCode, kind, searchQuery): List<MilestoneGuideItem>`

#### File 4: `LoveCatalogStore.kt` (~55 lines) & `fakes/FakeLoveCatalogStore.kt` (~65 lines)
```kotlin
@Serializable
data class CatalogCacheMetadata(
    val remoteVersion: String? = null,
    val remoteEtag: String? = null,
    val remoteSourceUrl: String? = null,
    val lastFetchedAtEpochMs: Long = 0L,
)

interface LoveCatalogStore {
    suspend fun loadBundledSeedJson(): String
    suspend fun loadCachedRemoteJson(): String?
    suspend fun saveCachedRemoteJson(rawJson: String, metadata: CatalogCacheMetadata)
    suspend fun loadCacheMetadata(): CatalogCacheMetadata
    suspend fun loadUserOverlay(): CatalogOverlayDocument
    suspend fun saveUserOverlay(overlay: CatalogOverlayDocument)
}
```
`FakeLoveCatalogStore` resides in `shared/src/commonMain/kotlin/com/example/shared/catalog/fakes/FakeLoveCatalogStore.kt` (in-memory fake passing `check-fakes.mjs`).

### 2.3 Bundled Seed Asset, Validator & Authoring Runbook
- **Seed Files** (byte-identical canonical JSON):
  - Android: `app/src/main/assets/catalog/inlove_catalog_v1.json`
  - iOS: `iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Resources/inlove_catalog_v1.json`
- **Minimum Richness Target** (populated from `docs/research/LOVE_ANNIVERSARY_GIFT_DINING_TRENDS_2026.md`):
  - `taxonomy`: >= 6 markets (`VN`, `US`, `EU`, `KR`, `JP`, `GLOBAL`), >= 16 interests, >= 16 occasions, >= 8 flower types (`pastel_rose`, `tulip`, `sunflower`, `babys_breath`, `peony`, `hydrangea`, `lily`, `orchid`), >= 8 dietary tags, >= 8 vibe tags.
  - `milestones`: >= 25 items covering day milestones (7..3650), yearly traditional/modern anniversary themes (1st..10th), VN couple occasions (14/2, 8/3, 14/3, 7/7 ÂL, Trung Thu, 20/10, 19/11, 24/12, Tết, Birthday), and International occasions (KR 14th Couple Days, Pepero Day 11/11, JP Good Couple Day 11/22, Girlfriend/Boyfriend Day, Sweetest Day).
  - `giftCombos`: >= 20 combos including >= 10 explicit **Flower + Companion Gift** pairings ("tặng hoa kèm theo gì đó" with `flowerPairing != null`) plus combos For Her, For Him, and For Both across all 4 budget tiers.
  - `coupleItems`: >= 14 items spanning `SUBTLE_EVERYDAY`, `BALANCED`, and `PLAYFUL_STATEMENT`.
  - `diningSpots`: >= 14 dining/food concepts covering VN & International cuisines with signature dishes, ambience, and dietary/allergen tags.
  - `outingTrends`: >= 16 social-media & timeless dating trends (A-Z Date, Color-Coded Date, 3-Course Progressive Dinner, Sunset Picnic, Pottery/Perfume/Tufting Workshop, Vinyl Listening Café, Indie Bookstore + Coffee, Late-Night Izakaya/Ramen, Museum + Film Walk, Glamping/Staycation, High Tea, Home-Cooked Pasta/Steak Night, etc.).
- **Validator**: `scripts/catalog/validate-catalog.mjs`
  - Validates schema version, required fields, non-empty bilingual `vi`/`en`, unique IDs, valid enums, allergen/market sanity, AND asserts Android & iOS seed files are identical.
  - Covered by `scripts/qa/test/validate-catalog.test.mjs` (automatically picked up by `node scripts/qa/run-all-gates.mjs`!).
- **Authoring Guide**: `docs/catalog/DYNAMIC_CATALOG_AUTHORING_GUIDE.md` explaining how to edit, validate, and publish remote updates to Firestore `dynamic_catalog/current` or HTTPS CDN JSON without rebuilding the app.

### 2.4 Android Runtime Catalog Repository (`app/src/main/java/com/example/data/catalog/`)
- `AndroidLoveCatalogStore.kt` (~170 lines):
  - Loads bundled asset `assets/catalog/inlove_catalog_v1.json`.
  - Persists `remote_cache.json`, `remote_meta.json`, `user_overlay.json` atomically (`tmp -> fsync -> rename`) under `filesDir/catalog/`.
- `RemoteCatalogFetcher.kt` (~175 lines):
  - Strategy 1: If user/config provides an HTTPS JSON URL (`https://` enforced, rejects `http://` / `file://` / private IP literal SSRF risks, max 2 MB response, 10s connect/read timeout), fetches via OkHttp sending `If-None-Match: <etag>` and handling `304 Not Modified`.
  - Strategy 2: Default remote source reads public Firestore document `dynamic_catalog/current` (`payloadJson: String`, `catalogVersion: String`, `etag: String?`) if `FirebaseApp.getApps(context).isNotEmpty()`, with graceful `Result` fallback if offline or doc not yet published.
- `DynamicLoveCatalogRepository.kt` (~230 lines):
  - Exposes `catalog: StateFlow<LoveCatalogDocument>`, `syncStatus: StateFlow<CatalogSyncStatus>`, `userOverlay: StateFlow<CatalogOverlayDocument>`.
  - Methods: `initialize()`, `refreshRemote(force: Boolean = false)`, `setCustomRemoteUrl(url: String?)`, `importJsonPack(rawJson: String): CatalogImportResult`, `importFromHttpsUrl(url: String): CatalogImportResult`, `saveCustomGiftCombo(...)`, `saveCustomCoupleItem(...)`, `saveCustomDiningSpot(...)`, `saveCustomOutingTrend(...)`, `saveCustomMilestone(...)`, `deleteUserItem(id: String)`, `resetUserOverlay()`.
  - `firestore.rules` addition (under Public Catalog Collections):
    ```
    match /dynamic_catalog/{docId} {
      allow read: if true;
      allow write: if false;
    }
    ```

---

## 3. Capability B — Optional Local-Only BYOK Gemini API Key & Interactive AI Q&A

### 3.1 Zero-Server Privacy & Security Invariants (NON-NEGOTIABLE)

| Security Property | Android Implementation | iOS Implementation |
| --- | --- | --- |
| **At-rest encryption** | Android Keystore `AES/GCM/NoPadding` 256-bit key (`inlove_byok_gemini_aes256_gcm_v1`), random 12-byte IV per write, 128-bit GCM auth tag, persisted in `SharedPreferences("inlove_byok_gemini_secure", MODE_PRIVATE)`. | iOS Keychain `kSecClassGenericPassword`, `kSecAttrService = "com.aistudio.inlove.byok.gemini"`, `kSecAttrAccount = "gemini_api_key"`, `kSecAttrAccessible = kSecAttrAccessibleWhenUnlockedThisDeviceOnly`. |
| **Zero cloud/backup sync** | Excluded automatically by allowlist in `backup_rules.xml` & `data_extraction_rules.xml` (only `files/media` is included). Never synced to Firestore. | `kSecAttrSynchronizable = kCFBooleanFalse` + `ThisDeviceOnly` accessibility prevents iCloud Keychain sync and cross-device backup restore. |
| **Transport security** | Direct HTTPS `POST https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent` via dedicated `OkHttpClient` with **NO** `HttpLoggingInterceptor`. | Direct HTTPS `POST` via `URLSession` (`ephemeral` configuration so no URLCache/cookies persist on disk!). |
| **Header-only API key** | Header `x-goog-api-key: <key>`. **FORBIDDEN** in URL query string (`?key=`). | Header `x-goog-api-key: <key>`. **FORBIDDEN** in URL query string (`?key=`). |
| **Zero log/telemetry leak** | Never passed to `Log.*`, `Crashlytics`, `FirebaseAnalytics`, exception messages, or UI state (UI only receives `maskedPreview` like `AIza••••1234` and `hasKey: Boolean`). | Never passed to `print`, `debugPrint`, `NSLog`, `os_log`, or SwiftUI view state (only `maskedPreview` & `hasKey`). |
| **No silent server fallback** | When BYOK key is configured, `HybridAiGiftAdvisorRepository` calls `DirectGeminiApiClient` directly; on BYOK failure, falls back **only** to offline `SmartRuleGiftAdvisor`, **never** to InLove Cloud Functions. | Same invariant: BYOK enabled -> direct `DirectGeminiApiService` -> offline `IosGiftConciergeService` fallback, never InLove backend. |

### 3.2 Pure KMP Shared BYOK Contracts & Wire Codec (`shared/src/commonMain/kotlin/com/example/shared/ai/`)

1. **`AiGiftAdvisorGateway.kt`** (small additive edit):
   - Add `BYOK_DIRECT_GEMINI` to `enum class AdviceSource`.
2. **`ByokGeminiModels.kt`** (target ~190 lines):
   - `GeminiModelOption(id: String, displayName: String, taglineVi: String, taglineEn: String, recommended: Boolean = false)`
   - `GeminiModelCatalog`:
     - `DEFAULT_MODEL_ID = "gemini-2.5-flash"`
     - `MODELS`: `gemini-2.5-flash` (Recommended), `gemini-2.5-flash-lite` (Fast & economical), `gemini-2.5-pro` (Deep creative reasoning).
     - `sanitizeModelId(raw: String): String` (allows `^[a-zA-Z0-9._-]{3,64}$` so future models like `gemini-3.0-flash` work with zero code update!).
     - `maskApiKey(rawKey: String?): String` (returns `""` if blank, else `"${prefix}••••${suffix}"` using first 4 + last 4 chars when length >= 12, or `"••••"` if shorter).
   - `ByokErrorCode`: `EMPTY_KEY`, `INVALID_KEY_OR_PERMISSION`, `MODEL_NOT_FOUND`, `RATE_LIMITED`, `NETWORK_ERROR`, `PARSE_ERROR`, `UNKNOWN`.
   - `ByokTestResult(success: Boolean, modelId: String, latencyMs: Long, errorCode: ByokErrorCode? = null, messageVi: String, messageEn: String)`.
   - `GeminiChatTurn(role: String, text: String)` (`"user"` / `"model"`).
   - `GeminiSuggestionKind`: `GIFT_COMBO`, `COUPLE_ITEM`, `DINING_SPOT`, `OUTING_TREND`, `MILESTONE_OCCASION`.
   - `GeminiSuggestedCatalogItem`:
     ```kotlin
     @Serializable
     data class GeminiSuggestedCatalogItem(
         val suggestionId: String,
         val kind: GeminiSuggestionKind,
         val giftCombo: GiftComboItem? = null,
         val coupleItem: CoupleItemEntry? = null,
         val diningSpot: DiningSpotIdea? = null,
         val outingTrend: OutingTrendIdea? = null,
         val milestone: MilestoneGuideItem? = null,
     )
     ```
   - `GeminiQaRequest(question: String, marketCode: String = "VN", dossier: PartnerDossier = PartnerDossier(), loveDays: Int = 0, occasionTitle: String = "", isEnglish: Boolean = false, history: List<GeminiChatTurn> = emptyList())`
   - `GeminiQaResponse(answerMarkdown: String, suggestions: List<GeminiSuggestedCatalogItem> = emptyList(), followUpPrompts: List<String> = emptyList(), modelUsed: String = "")`
   - `DirectGeminiGateway` interface:
     ```kotlin
     interface DirectGeminiGateway {
         suspend fun testConnection(apiKey: String, modelId: String): ByokTestResult
         suspend fun generateGiftAdvice(apiKey: String, modelId: String, request: AiGiftRequest): AiGiftAdviceBundle
         suspend fun askLoveAssistant(apiKey: String, modelId: String, request: GeminiQaRequest): GeminiQaResponse
     }
     ```
   - `fakes/FakeDirectGeminiGateway.kt` (~60 lines, satisfies `check-fakes.mjs`).
3. **`GeminiRestWireCodec.kt`** (target ~290 lines):
   - Pure KMP `object GeminiRestWireCodec` using `kotlinx.serialization.json`:
   - `buildEndpointUrl(modelId: String): String` -> `"https://generativelanguage.googleapis.com/v1beta/models/${GeminiModelCatalog.sanitizeModelId(modelId)}:generateContent"`
   - `buildTestConnectionRequestBody(): String` (minimal JSON ping, `maxOutputTokens = 32`, `responseMimeType = "application/json"`).
   - `buildGiftAdviceRequestBody(request: AiGiftRequest): String` (reuses `AiPromptBuilder.build(request)`, PII-sanitized).
   - `buildInteractiveQaRequestBody(request: GeminiQaRequest): String` (PII-sanitized partner profile + market + recent <= 6 chat turns; instructs Gemini to output strict JSON `{ "answerMarkdown": "...", "followUpPrompts": [...], "suggestions": [...] }` where each suggestion carries normalized fields matching `LoveCatalogModels`).
   - `extractCandidateText(rawResponseJson: String): String?` (extracts `candidates[0].content.parts[*].text`, strips accidental ` ```json ... ``` ` fences).
   - `parseGiftAdviceResponse(rawResponseJson: String, request: AiGiftRequest, nowEpochMs: Long): AiGiftAdviceBundle?` (always stamps `source = AdviceSource.BYOK_DIRECT_GEMINI`, `usedFreeAllowance = false`, `remainingFreeAllowance = null`).
   - `parseInteractiveQaResponse(rawResponseJson: String, modelId: String, nowEpochMs: Long): GeminiQaResponse?` (stamps deterministic IDs `"ai_${nowEpochMs}_${idx}"` and `origin = ItemSourceOrigin.USER_AI_SAVED` on every parsed catalog item!).
   - `mapHttpError(statusCode: Int, isEnglish: Boolean): ByokTestResult` (clean bilingual errors for 400/401/403/404/429/5xx, never echoes key or raw server body).

### 3.3 Android BYOK Storage, HTTP Client & Routing (`app/src/main/java/com/example/data/ai/`)
1. **`LocalGeminiApiKeyStore.kt`** (target ~210 lines):
   - Interfaces `ByokKeyCipher` (internal/public for deterministic JVM testing) + `AndroidKeystoreAesGcmCipher` (default on Android devices: AES-256-GCM in `AndroidKeyStore`, random 12-byte IV, `ivB64:cipherB64`).
   - Stores encrypted key + selected `modelId` + `lastVerifiedEpochMs` in `SharedPreferences("inlove_byok_gemini_secure", Context.MODE_PRIVATE)`.
   - Exposes `hasKeyFlow: StateFlow<Boolean>`, `maskedPreviewFlow: StateFlow<String>`, `selectedModelFlow: StateFlow<String>`, `saveKey(rawKey: String)`, `readKey(): String?`, `clearKey()`, `saveModelId(modelId: String)`, `markVerified(epochMs: Long)`.
   - Resilient self-healing: if Keystore key is invalidated (e.g., OS security reset), catches `AEADBadTagException` / `KeyStoreException`, clears corrupt ciphertext safely, returns `null` without crashing.
2. **`DirectGeminiApiClient.kt`** (target ~190 lines):
   - Implements `DirectGeminiGateway`.
   - Dedicated `OkHttpClient.Builder().connectTimeout(15, SECONDS).readTimeout(35, SECONDS).writeTimeout(20, SECONDS).followRedirects(false).followSslRedirects(false).build()` (NO logging interceptor; NO redirects that could leak headers!).
   - Sends `POST` to `GeminiRestWireCodec.buildEndpointUrl(modelId)` with headers `Content-Type: application/json; charset=utf-8` and `x-goog-api-key: $trimmedKey`.
   - Executes on `Dispatchers.IO` via `withContext(ioDispatcher)`.
3. **`HybridAiGiftAdvisorRepository.kt`** (additive ~55 lines):
   - Add optional constructor parameters (preserving full backward compatibility for existing tests!):
     ```kotlin
     private val byokKeyProvider: () -> String? = { null },
     private val byokModelProvider: () -> String = { GeminiModelCatalog.DEFAULT_MODEL_ID },
     private val directGeminiGateway: DirectGeminiGateway? = null,
     ```
   - Routing inside `advise(request)`:
     1. Check `val byokKey = byokKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }`.
     2. If `byokKey != null && directGeminiGateway != null`:
        - If `isOnlineProvider()`, call `directGeminiGateway.generateGiftAdvice(byokKey, byokModelProvider(), request)` and prepend local private `secret_*` hints (just like Cloud path!). Return bundle with `usedFreeAllowance = false`, `remainingFreeAllowance = null`.
        - If offline or BYOK call throws (except `CancellationException`), fall back **strictly to offline `localAdviceWithPrivateHints`** (never Cloud Functions!) without consuming free quota.
     3. Otherwise run existing Firebase Cloud Functions -> offline `SmartRuleGiftAdvisor` path untouched.
   - Add helper `isByokActive(): Boolean = !byokKeyProvider().isNullOrBlank()`.

### 3.4 Android ViewModel Controllers & UI Integration
1. **Controllers (`app/src/main/java/com/example/ui/viewmodel/controllers/`)**:
   - `DynamicCatalogController.kt` (~200 lines): wraps `DynamicLoveCatalogRepository` + `LoveCatalogRecommendationEngine`; manages selected `marketCode`, active discovery tab (`COMBOS`, `COUPLE_ITEMS`, `DINING`, `OUTINGS`, `MILESTONES`), selected `flowerTypeId`, `budgetTier`, `recipient`, `subtlety`, `searchQuery`, and exposes reactive `StateFlow` scored lists + custom item CRUD + JSON pack import/refresh actions.
   - `ByokGeminiController.kt` (~210 lines): wraps `LocalGeminiApiKeyStore` + `DirectGeminiGateway`; manages key save/delete/model selection, Test Connection state (`ByokTestResult?`), interactive Q&A conversation list (`List<GeminiAssistantMessage>`), loading/error state, and 1-tap `saveSuggestionToCatalog(suggestion)` delegating directly to `DynamicCatalogController` and marking the suggestion ID as saved!
2. **Settings UI (`app/src/main/java/com/example/ui/screens/settings/`)**:
   - `ByokGeminiSettingsCard.kt` (~250 lines):
     - Privacy badge surface (`InLoveColors.SuccessBg` / `InLoveColors.SuccessText`): *"Chỉ lưu mã hóa trên máy • Gửi thẳng Google Gemini • Không qua máy chủ InLove"*.
     - Masked API key input using `OutlinedTextField` + `inLoveOutlinedTextFieldColors()` + `PasswordVisualTransformation` + visibility toggle icon.
     - Model selector `FlowRow` of `InLoveChoiceChip` (`Gemini 2.5 Flash`, `Flash Lite`, `Pro`) + optional custom model ID field.
     - Actions (all >= 48dp): **Kiểm tra** (Test), **Lưu khóa** (Save), **Xóa khóa** (Delete with confirmation dialog), and primary CTA **"Hỏi Gemini & gợi ý thêm dữ liệu"**.
     - Compact Dynamic Catalog card below/attached: displays current `catalogVersion`, custom items count, **"Cập nhật gói gợi ý"** button, and **"Nhập gói JSON / URL"** button.
   - `GeminiAssistantSheet.kt` (~300 lines):
     - `ModalBottomSheet` (NO nested vertical scroll inside `SettingsScreen`!).
     - Starter prompt chips (VN/EN), chat message list with `LazyColumn` inside the sheet, structured `GeminiSuggestedCatalogItem` preview cards with 1-tap **"Lưu vào dữ liệu của tôi"** button (`Saved ✓` state), follow-up prompt chips, and clean input bar.
   - `SettingsScreen.kt` (minimal <= 12-line addition between Section 4 Notifications and Section 5 Security, preserving existing uncommitted WIP & `MainTabsScrollTest`!).
3. **Gift / Discovery UI (`app/src/main/java/com/example/ui/screens/gift/`)**:
   - `LoveCatalogDiscoverySection.kt` (~300 lines):
     - Embedded directly inside `GiftScreen`'s single `LazyColumn` (NO nested vertical scroll!).
     - Market selector chips (`VN`, `US`, `EU`, `KR`, `JP`, `GLOBAL` + any dynamic markets from `catalog.taxonomy.markets`), 5 vertical chips (`Hoa & Combo`, `Đồ Đôi`, `Ăn Uống`, `Trend Hẹn Hò`, `Cột Mốc`), dedicated **"Tặng hoa kèm quà gì?"** flower picker row on the Combo tab, budget pills, search box (`InLoveTextField`), scored cards showing match reasons, 1-tap **"Lưu nhắc quà"**, **"Chia sẻ"**, **"Thêm mục của tôi"**, and **"Hỏi Gemini"** button.
   - `CustomCatalogItemSheet.kt` (~260 lines):
     - `ModalBottomSheet` with two tabs: (1) **Thêm thủ công** (pick type: Combo / Đồ đôi / Ăn uống / Trend hẹn hò / Cột mốc -> Title, Description, Budget, Market, Tags -> Save to overlay) and (2) **Nhập gói JSON / URL** (paste JSON or HTTPS URL -> Validate & Merge).
   - `AiGiftConciergeSection.kt` (+25 lines): render `"Gemini cá nhân"` / `"Personal Gemini"` pill when `bundle.source == AdviceSource.BYOK_DIRECT_GEMINI` and show `"Không giới hạn (BYOK)"` instead of free monthly quota when BYOK is active.
   - `GiftScreen.kt` (+<= 45 lines): wire `LoveCatalogDiscoverySection`, `CustomCatalogItemSheet`, and `GeminiAssistantSheet`.

---

## 4. iOS & KMP Bridge Parity Specification

### 4.1 KMP iOS Bridge (`shared/src/iosMain/kotlin/com/example/ios/IosCatalogAndByokFacade.kt`, target ~240 lines)
Created as a **separate file** so `IosInLoveFacade.kt` (533/550 lines) is untouched. Every public declaration adheres strictly to `check-ios-bridge.sh`:
- `class IosLoveCatalogFacade`:
  - `fun mergeCatalogJson(bundledJson: String, remoteJson: String, overlayJson: String): String` (`// no-throw: falls back to bundled JSON on malformed remote/overlay`)
  - `fun validateCatalogJson(rawJson: String): String` (`// no-throw: returns serialized CatalogValidationResult`)
  - `@Throws(Exception::class) fun recommendGiftCombosJson(catalogJson: String, queryJson: String): String`
  - `@Throws(Exception::class) fun recommendCoupleItemsJson(catalogJson: String, queryJson: String): String`
  - `@Throws(Exception::class) fun recommendDiningSpotsJson(catalogJson: String, queryJson: String): String`
  - `@Throws(Exception::class) fun recommendOutingTrendsJson(catalogJson: String, queryJson: String): String`
  - `fun filterMilestonesJson(catalogJson: String, marketCode: String, kindName: String, searchQuery: String): String` (`// no-throw: safe decode and filter`)
- `class IosByokGeminiCodecFacade`:
  - `fun defaultModelId(): String` (`// no-throw: constant string`)
  - `fun supportedModelsJson(): String` (`// no-throw: serializes static catalog`)
  - `fun maskApiKey(rawKey: String): String` (`// no-throw: pure string masking`)
  - `fun buildEndpointUrl(modelId: String): String` (`// no-throw: sanitized URL`)
  - `fun buildTestConnectionBody(): String` (`// no-throw: constant JSON body`)
  - `@Throws(Exception::class) fun buildGiftAdviceBody(requestJson: String): String`
  - `@Throws(Exception::class) fun buildInteractiveQaBody(qaRequestJson: String): String`
  - `fun parseGiftAdviceResponseJson(rawResponseJson: String, requestJson: String, nowEpochMs: Long): String` (`// no-throw: returns empty string on parse error`)
  - `fun parseInteractiveQaResponseJson(rawResponseJson: String, modelId: String, nowEpochMs: Long): String` (`// no-throw: returns empty string on parse error`)

### 4.2 SwiftPM Core (`iosApp/Packages/InLoveIosCore/`)
- `Package.swift`: add `resources: [.process("Resources")]` to `.target(name: "InLoveIosCore", ...)`.
- `Models/LoveCatalogModels.swift` (~280 lines): exact `Codable, Equatable, Identifiable, Sendable` mirror of `LoveCatalogModels.kt`.
- `Models/ByokGeminiModels.swift` (~180 lines): exact `Codable, Equatable, Identifiable, Sendable` mirror of `ByokGeminiModels.kt`.
- `Models/GiftConciergeModels.swift`: add `case byokDirectGemini = "BYOK_DIRECT_GEMINI"` to `AdviceSource`.
- `Services/LoveCatalogService.swift` (~260 lines):
  - `Bundle.module` loader for `inlove_catalog_v1.json`.
  - Pure `LoveCatalogMerger` & `LoveCatalogRecommender` matching `:shared` logic (for previews, SwiftPM unit tests, and `#if !canImport(Shared)` fallback).
  - File-backed `UserOverlay` + Remote HTTPS JSON fetcher (`URLSession` + `If-None-Match` ETag + 2 MB limit).
- `Services/IosGeminiKeychainStore.swift` (~140 lines):
  - `public protocol GeminiApiKeyStoring: Sendable`
  - `public final class IosGeminiKeychainStore: GeminiApiKeyStoring` (`SecItem*`, `kSecAttrAccessibleWhenUnlockedThisDeviceOnly`, `kSecAttrSynchronizable = kCFBooleanFalse`, zero iCloud sync).
  - `public final class InMemoryGeminiKeyStore: GeminiApiKeyStoring` (`NSLock`-guarded for `swift test`).
- `Services/DirectGeminiApiService.swift` (~240 lines):
  - `URLSessionConfiguration.ephemeral` direct HTTPS POST with `x-goog-api-key` header (never query param!).
  - Methods: `testConnection`, `generateGiftAdvice`, `askLoveAssistant`, with injectable `URLProtocol` / transport closure for deterministic `swift test`!
- `Tests/InLoveIosCoreTests/`:
  - `LoveCatalogTests.swift` (bundled seed load, 3-layer merge, tombstone deletion, allergy exclusion, flower+companion recommendation, market scoring).
  - `ByokGeminiTests.swift` (key masking, Keychain/in-memory roundtrip, header-only auth verification, no `?key=` in URL, Q&A JSON suggestion parsing).

### 4.3 SwiftUI App (`iosApp/InLoveIos/`)
- `Services/CatalogAndGeminiState.swift` (~230 lines): `@MainActor final class CatalogAndGeminiState: ObservableObject` holding merged catalog, filter selections, BYOK key status, Q&A messages, and 1-tap save-to-overlay.
- `AppEnvironment.swift` (+<= 25 lines -> ~505/550): holds `public let catalogState = CatalogAndGeminiState()`, calls `await catalogState.bootstrap()` inside `bootstrap()`, routes `generateAdvice(...)` through `catalogState.directGeminiAdviceIfConfigured(request:)` before falling back to local engine!
- `Bridge/SharedKmpBridgeAdapter.swift` (+<= 50 lines): wires `#if canImport(Shared)` calls to `IosLoveCatalogFacade` and `IosByokGeminiCodecFacade` with clean `InLoveIosCore` fallback.
- `Views/ByokGeminiSettingsCard.swift` (~220 lines) + `Views/GeminiAssistantSheet.swift` (~250 lines) -> wired into `SettingsView.swift` (+<= 15 lines, preserving uncommitted WIP!).
- `Views/LoveCatalogDiscoverySection.swift` (~260 lines) + `Views/CustomCatalogItemSheet.swift` (~210 lines) -> wired into `GiftConciergeView.swift` (+<= 25 lines).

---

## 5. Phase 2 Parallel Worker Ownership Matrix (Zero File Overlap)

All 6 workers below own **strictly disjoint file sets**. No two workers may modify the same file.

### Wave 2A (Parallel Start — Shared Brain, Seed Data & iOS)

| Worker | Owned Files (Exclusive) | Dependency / Notes |
| --- | --- | --- |
| **`kmp-catalog`** | `shared/src/commonMain/kotlin/com/example/shared/catalog/LoveCatalogModels.kt`<br>`shared/src/commonMain/kotlin/com/example/shared/catalog/LoveCatalogMerger.kt`<br>`shared/src/commonMain/kotlin/com/example/shared/catalog/LoveCatalogRecommendationEngine.kt`<br>`shared/src/commonMain/kotlin/com/example/shared/catalog/LoveCatalogStore.kt`<br>`shared/src/commonMain/kotlin/com/example/shared/catalog/fakes/FakeLoveCatalogStore.kt`<br>`shared/src/commonTest/kotlin/com/example/shared/catalog/LoveCatalogEngineTest.kt` | Starts immediately. Must match Section 2.2 signatures verbatim so `kmp-byok`, `android-*`, and `ios-*` integrate seamlessly. |
| **`kmp-byok`** | `shared/src/commonMain/kotlin/com/example/shared/ai/AiGiftAdvisorGateway.kt` (enum entry only)<br>`shared/src/commonMain/kotlin/com/example/shared/ai/ByokGeminiModels.kt`<br>`shared/src/commonMain/kotlin/com/example/shared/ai/GeminiRestWireCodec.kt`<br>`shared/src/commonMain/kotlin/com/example/shared/ai/fakes/FakeDirectGeminiGateway.kt`<br>`shared/src/commonTest/kotlin/com/example/shared/ai/ByokGeminiWireCodecTest.kt` | Starts immediately against Section 2.2/3.2 contracts; runs `:shared:testAndroidHostTest` after `kmp-catalog` lands `LoveCatalogModels.kt`. |
| **`catalog-seed-and-qa`** | `app/src/main/assets/catalog/inlove_catalog_v1.json`<br>`iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Resources/inlove_catalog_v1.json`<br>`scripts/catalog/validate-catalog.mjs`<br>`scripts/qa/test/validate-catalog.test.mjs`<br>`docs/catalog/DYNAMIC_CATALOG_AUTHORING_GUIDE.md`<br>`firestore.rules` (add `dynamic_catalog/{docId}` public read rule) | Consumes `docs/research/LOVE_ANNIVERSARY_GIFT_DINING_TRENDS_2026.md` + Section 2.2 JSON schema. Ensures Android & iOS seed JSONs are byte-identical. |
| **`ios-parity`** | `shared/src/iosMain/kotlin/com/example/ios/IosCatalogAndByokFacade.kt`<br>`iosApp/Packages/InLoveIosCore/Package.swift`<br>`iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Models/{LoveCatalogModels,ByokGeminiModels,GiftConciergeModels}.swift`<br>`iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Services/{LoveCatalogService,IosGeminiKeychainStore,DirectGeminiApiService}.swift`<br>`iosApp/Packages/InLoveIosCore/Tests/InLoveIosCoreTests/{LoveCatalogTests,ByokGeminiTests}.swift`<br>`iosApp/InLoveIos/Bridge/SharedKmpBridgeAdapter.swift`<br>`iosApp/InLoveIos/Services/CatalogAndGeminiState.swift`<br>`iosApp/InLoveIos/AppEnvironment.swift`<br>`iosApp/InLoveIos/Views/{SettingsView,GiftConciergeView,ByokGeminiSettingsCard,GeminiAssistantSheet,LoveCatalogDiscoverySection,CustomCatalogItemSheet}.swift` | Preserves uncommitted WIP in `SettingsView.swift`. Must **not** touch `Resources/inlove_catalog_v1.json` (owned by `catalog-seed-and-qa`) or `IosInLoveFacade.kt`. |

### Wave 2B (Parallel Android Implementation — Starts Once `kmp-catalog` + `kmp-byok` Land)

| Worker | Owned Files (Exclusive) | Dependency / Notes |
| --- | --- | --- |
| **`android-data`** | `app/src/main/java/com/example/data/catalog/AndroidLoveCatalogStore.kt`<br>`app/src/main/java/com/example/data/catalog/RemoteCatalogFetcher.kt`<br>`app/src/main/java/com/example/data/catalog/DynamicLoveCatalogRepository.kt`<br>`app/src/main/java/com/example/data/ai/LocalGeminiApiKeyStore.kt`<br>`app/src/main/java/com/example/data/ai/DirectGeminiApiClient.kt`<br>`app/src/main/java/com/example/data/ai/HybridAiGiftAdvisorRepository.kt`<br>`app/src/main/java/com/example/di/AppServiceLocator.kt`<br>`app/src/test/java/com/example/data/catalog/DynamicLoveCatalogRepositoryTest.kt`<br>`app/src/test/java/com/example/data/ai/ByokGeminiDataLayerTest.kt` | Must NOT touch `backup_rules.xml` / `data_extraction_rules.xml` / Room `Entities.kt` / `AppDatabase.kt`. Exposes `AppServiceLocator.loveCatalogRepository`, `AppServiceLocator.localGeminiApiKeyStore`, `AppServiceLocator.directGeminiApiClient`. |
| **`android-ui`** | `app/src/main/java/com/example/ui/viewmodel/controllers/DynamicCatalogController.kt`<br>`app/src/main/java/com/example/ui/viewmodel/controllers/ByokGeminiController.kt`<br>`app/src/main/java/com/example/ui/viewmodel/InLoveViewModel.kt`<br>`app/src/main/java/com/example/ui/screens/settings/ByokGeminiSettingsCard.kt`<br>`app/src/main/java/com/example/ui/screens/settings/GeminiAssistantSheet.kt`<br>`app/src/main/java/com/example/ui/screens/SettingsScreen.kt` (<= 12 lines)<br>`app/src/main/java/com/example/ui/screens/gift/LoveCatalogDiscoverySection.kt`<br>`app/src/main/java/com/example/ui/screens/gift/CustomCatalogItemSheet.kt`<br>`app/src/main/java/com/example/ui/screens/gift/AiGiftConciergeSection.kt`<br>`app/src/main/java/com/example/ui/screens/GiftScreen.kt` (<= 45 lines)<br>`app/src/test/java/com/example/ui/screens/DynamicCatalogAndByokUiTest.kt` | Preserves uncommitted WIP in `SettingsScreen.kt`. Enforces single vertical scroll per tab (`MainTabsScrollTest`), ARCH-03 (`inLoveOutlinedTextFieldColors()`, no `Color.Gray`), ARCH-05 (no DB/storage jargon), and 48dp touch targets. |

---

## 6. Verification & Sign-Off Criteria (Phase 3 `verifier`)

Before completion, run sequentially on Windows (never parallel Gradle daemons):
1. `node scripts/catalog/validate-catalog.mjs` -> PASS (schema valid, bilingual complete, Android/iOS seed parity).
2. `node scripts/qa/run-all-gates.mjs` -> PASS (`check-workflows`, `check-grep-gates`, `check-fakes`, `check-architecture` ARCH-01..05, `qa-unit-tests` including `validate-catalog.test.mjs`, `functions-unit-tests`).
3. `bash scripts/kmp/schema-check.sh` -> PASS (Room v12/v13/v14 untouched).
4. `bash scripts/kmp/check-ios-bridge.sh` -> PASS (`IosInLoveFacade.kt` + `IosCatalogAndByokFacade.kt` zero violations).
5. `./gradlew :shared:compileCommonMainKotlinMetadata :shared:testAndroidHostTest :app:testDebugUnitTest :app:lintDebug` -> PASS (including existing `MainTabsScrollTest` + new catalog/BYOK unit & Compose tests + Android Lint clean).
6. **Security & Privacy Static Audit**:
   - Confirm zero occurrences of `?key=` or `apiKey=` in URLs across Android & iOS.
   - Confirm zero log calls printing API keys or `x-goog-api-key` headers.
   - Confirm `LocalGeminiApiKeyStore` and `IosGeminiKeychainStore` never call Firestore / Cloud Functions / iCloud Keychain sync.
   - Confirm `git diff` preserves all prior uncommitted WIP in `SettingsScreen.kt`, `SettingsView.swift`, `InLoveUserGuideDialog.kt`, `InLoveGuideSheet.swift`, and `MainTabsScrollTest.kt`.
