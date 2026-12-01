# InLove Dynamic Catalog & Trend Research Plan (2026–2027)

> **Document Owner**: Deep Research Specialist (`@researcher`)  
> **Companion Data Reference**: [`LOVE_ANNIVERSARY_GIFT_DINING_TRENDS_2026.md`](./LOVE_ANNIVERSARY_GIFT_DINING_TRENDS_2026.md)  
> **Prior Baseline Audit**: [`2026-10-27-gift-occasion-market-research.md`](./2026-10-27-gift-occasion-market-research.md)  
> **Target Platforms**: `:shared` (KMP `commonMain`), `:app` (Android Compose), `iosApp` (SwiftUI + `InLoveIosCore`)  
> **Last Verified**: November 2026

---

## 1. Executive Purpose & Alignment with Existing Codebase

### 1.1 Why This Research Plan Exists
The October 2026 audit ([`2026-10-27-gift-occasion-market-research.md`](./2026-10-27-gift-occasion-market-research.md)) verified InLove's 2025–2040 lunar calendar and drafted 354 macro market records (87 occasions, 55 milestones, 142 gifts, 70 taboos). Since then, InLove's `:shared` KMP domain brain has stabilized around:
- **29 `GiftArchetype` entries** (`GiftArchetypeCatalog.kt` + `GiftArchetypeExtraCatalog.kt`)
- **16 `OccasionProfile` entries** (`OccasionProfilesCatalog.kt`)
- **20 `DAY_MILESTONE_SPECS`** (`AnniversaryBehaviorEngine.kt`, Day 1 = `startDate`, so Day `N` = `startDate + (N - 1)`)
- **14 canonical `PartnerInterestCatalog` keys** & **5 `LoveLanguage` values** (`PartnerDossierModels.kt`)
- **Room v12/v13/v14 schema pinned** (must stay untouched; dynamic catalog & user overlays persist via local JSON files, mirroring `LocalJsonPartnerDossierRepository`).

However, real-world couple discovery reveals **five high-impact content & lifecycle gaps** that this plan resolves without duplicating prior work:
1. **Effortless Gift Combos & Floral Pairings**: Users (especially men buying for girlfriends/wives) frequently ask *"tặng hoa bạn nữ kèm theo gì đó?"* — they need ready-to-pick **Flower + Companion Gift + Handwritten Note** pairings explaining *why* the combo works across budgets, plus balanced picks **For Him** (the October draft had only 1 `him`-specific gift out of 142!).
2. **Couple Items (Đồ đôi) by Subtlety**: Modern 2025–2026 couples (VN, KR, JP, US/EU) split strongly between **Subtle/Minimalist Everyday Synergy** (tonal outfits, layered scents, inside-engraved rings, coordinated tumblers, Bond Touch) and **Playful/Statement Matching** (pajamas, photo-op props, travel tags).
3. **Food, Dishes, Dining Venues & Viral Social Media Outing Trends**: Couples increasingly prioritize **experiential & co-creative dates** (A-Z Date Challenge, Color-Coded Date, Progressive Dinner, Pottery/Tufting/Perfume Workshops, Vinyl Cafés, Speakeasies, Omakase, Farmer's Market Cook-Together, Film Camera Walks) mapped directly to hobbies, dietary allergies, and love languages.
4. **Yearly Anniversary Themes & Complete International Couple Days**: Adding traditional/modern yearly themes (Years 1–15, 20, 25, 30, 50) plus Korea's full 12 monthly 14th Couple Days + Pepero Day (11/11), Japan's *Ii Fufu no Hi* (11/22), and US/Global National Girlfriend/Boyfriend Day, Sweetest Day, and Galentine's Day.
5. **Zero-Code-Update Dynamic Catalog + Direct BYOK Gemini AI Idea Saving**: Moving away from hardcoded Kotlin/Swift lists toward a **4-layer dynamic catalog lifecycle** where seasonal trends update remotely via versioned JSON packs and users can ask their own Google Gemini API key (BYOK) for tailored ideas and save them in 1 tap into their personal catalog.

---

## 2. Research Methodology & Evidence Quality Rubric

### 2.1 Multi-Channel Source Triangulation
| Channel | Target Signal | Geographic Focus |
|---|---|---|
| **Short-Form Social & Visual Discovery** | TikTok, Instagram Reels, Pinterest, Lemon8, Xiaohongshu (RED) | Viral date formats, floral aesthetics (Korean pastel wrapping, bento cake + bouquet), subtle couple-item trends |
| **Community Forums & Local Media** | Reddit (`r/DateIdeas`, `r/relationships`, `r/GiftIdeas`), VN lifestyle & couple editorial (Elle VN, Vietinsiders, Tuổi Trẻ, local Hanoi/HCMC guides) | High-retention real-world date reviews, dining ambience tips, booking lead times, cultural taboos |
| **Cultural Calendar Authorities** | Official holiday calendars, Japanese *goroawase* customs, Korean 14th-day traditions, HKO / VN lunar 2025–2040 tables | Accurate date rules, `whoGives` reciprocity, regional sensitivity gates |
| **Open-Source GitHub Ecosystem** | Public repositories, JSON holiday schemas (`Nager.Date`, `date-holidays`), gift/date recommendation apps, `SKILL.md` conventions | Structural schema best practices, prompt decomposition, clean-room synthesis (zero verbatim copy) |
| **Official Vendor API Documentation** | `ai.google.dev/gemini-api/docs` (Models, Deprecations, REST API, Structured Outputs) | Live 2026 stable model IDs, `x-goog-api-key` auth header, 0-token key validation endpoint |

### 2.2 Confidence & Editorial Governance Rubric
Every record encoded into InLove's dynamic catalog carries a `confidence` tag and provenance metadata:
- **`verified_high`**: Factually grounded across ≥2 independent sources (e.g., official API endpoints, fixed calendar dates, verified HKO lunar dates, standard traditional/modern anniversary tables). Safe for default auto-display.
- **`curated_med`**: Strong cross-platform social/editorial consensus (e.g., viral 2025–2026 date formats, floral combo pairings, typical urban price bands). Safe for default display with editable/localized budget hints.
- **`draft_low` / `ai_generated`**: Niche regional custom or user-saved AI output. Never auto-enabled as a global default; AI-saved entries are clearly badged as user-curated (`source = AI_SAVED`) inside Layer 3.

---

## 3. Unified Six-Domain Catalog Taxonomy

To keep `:shared` KMP models, Android Compose UI, and iOS `InLoveIosCore` clean and strongly typed without exploding into unrelated tables, all romantic discovery content maps into **six canonical catalog domains** sharing one envelope and common tagging vocabulary:

| Domain Enum | Vietnamese UI Label | English UI Label | Primary Use Case |
|---|---|---|---|
| `MILESTONE` | Cột mốc yêu thương | Relationship Milestones | Day counts (7–3650), monthiversaries, and yearly traditional/modern anniversary themes |
| `OCCASION` | Dịp lễ & Kỷ niệm | Couple Occasions | VN solar/lunar holidays + International couple days with 3-axis relevance & prep timelines |
| `GIFT_COMBO` | Combo quà & Hoa | Gift & Flower Combos | Effortless ready-to-pick combos, Flower + Companion Gift pairings, For Her / For Him / For Both |
| `COUPLE_ITEM` | Đồ đôi tinh tế | Couple Items | Matching everyday/statement items tagged by subtlety (`SUBTLE_MINIMALIST` vs `PLAYFUL_STATEMENT`) |
| `DINING_FOOD` | Ẩm thực & Bữa tối | Food & Dining | Signature dishes, restaurant vibes, home-cooked menus, dietary/allergy tags, reservation lead time |
| `OUTING_TREND` | Hẹn hò & Trải nghiệm | Dating & Outing Trends | Viral social challenges, hands-on workshops, cultural walks, healing escapes, staycations |

### 3.1 Universal Filtering Dimensions (Cross-Domain)
Every `GIFT_COMBO`, `COUPLE_ITEM`, `DINING_FOOD`, and `OUTING_TREND` record supports 8 shared filter axes:
1. **`regions`**: `["VN"]`, `["US", "EU", "GLOBAL"]`, `["KR"]`, `["JP"]`, or `["ALL"]`.
2. **`recipient`**: `HER`, `HIM`, `BOTH`, `ANY`.
3. **`budgetTier`**: `TIER_1_BUDGET` (`<300k VND` / `<$15`), `TIER_2_MODERATE` (`300k–800k VND` / `$15–$40`), `TIER_3_ELEVATED` (`800k–2M VND` / `$40–$100`), `TIER_4_LUXURY` (`2M+ VND` / `$100+`).
4. **`interestKeys`**: Subset of the **14 canonical `PartnerInterestCatalog` keys** (zero schema drift).
5. **`loveLanguages`**: Subset of the **5 `LoveLanguage` enum values**.
6. **`occasionTags`**: Stable occasion IDs (`valentine`, `women_day_0803`, `vn_women_day_2010`, `couple_anniversary`, `partner_birthday`, `christmas_eve`, `white_day`, `that_tich`, `kr_rose_day`, `jp_ii_fufu`, `any`, etc.).
7. **`allergenTags` & `tabooConcepts`**: Hard safety filters cross-checked against `PartnerDossier.foodAndCare.allergies` and `dislikesOrTaboos` (e.g., `pollen`, `lily_cat_toxic`, `dairy`, `nuts`, `alcohol`, `seafood`, `fragrance`, `clock_watch`, `shoes`, `sharp_object`, `white_chrysanthemum`).
8. **`leadTimeDays` & `bookingAdvised`**: Powers `AnniversaryBehaviorEngine` urgency filtering (e.g., if `daysRemaining <= 1`, prioritize `leadTimeDays <= 1` instant/same-day combos!).

---

## 4. VN vs. International (US / EU / KR / JP / Global) Market Matrix

| Dimension | Vietnam (`VN`) | South Korea (`KR`) | Japan (`JP`) | Western (`US / CA / UK / EU / AU`) | Global Fallback (`INTL`) |
|---|---|---|---|---|---|
| **Currency & 4 Budget Tiers** | `VND`: T1 `<300k`, T2 `300k–800k`, T3 `800k–2M`, T4 `2M+` | `KRW`: T1 `<₩20k`, T2 `₩20k–₩60k`, T3 `₩60k–₩150k`, T4 `₩150k+` | `JPY`: T1 `<¥2,500`, T2 `¥2,500–¥6,500`, T3 `¥6,500–¥16,000`, T4 `¥16,000+` | `USD/EUR/GBP`: T1 `<$15`, T2 `$15–$40`, T3 `$40–$100`, T4 `$100+` | `USD` equivalent tiers (`$15 / $40 / $100 / $100+`) |
| **Core Couple Calendar Density** | High: 14/2, 8/3, 14/3, 7/7 ÂL, Trung Thu, 20/10, 19/11, 24/12, Tết, Birthday, Anniversary | Very High: 14th of every month (12 days!) + 11/11 Pepero Day + 100/200/300/1000-day milestones + Christmas | Medium-High: 14/2 (F→M), 14/3 White Day (M→F), 7/7 Tanabata, 11/22 *Ii Fufu no Hi*, **24/12 Christmas Eve (peak romance)** | Focused: 13/2 Galentine's, 14/2 Valentine's, 1/8 Girlfriend Day, 3/10 Boyfriend Day, Sweetest Day, Christmas, Yearly Anniversaries | Core universal: Birthday, Couple Anniversary, Valentine's, Christmas Eve, New Year |
| **Giving Reciprocity (`whoGives`)** | Primarily M→F on 8/3 & 20/10; mutual on Valentine/Anniversary/Noel; F→M growing on 19/11 & 14/3 | Strict alternation on 14/2 (F→M) & 14/3 (M→F); mutual on 14th monthly days & 100-day milestones | Strict F→M on 14/2 (*Honmei-choco*), M→F on 14/3 (2–3× return custom); mutual on Christmas Eve & 11/22 | Mutual on Valentine's, Christmas & Anniversary; partner-focused on GF/BF days | Mutual default unless occasion profile specifies otherwise |
| **Floral Aesthetic & Etiquette** | Korean-style pastel matte wrapping (tulips, pastel roses, baby's breath, hydrangeas, sunflowers); **flower + bento cake / lip tint / card** is peak formula. Avoid funeral yellow/white chrysanthemums. | Single-stem chic blooms, pastel rose boxes, Rose Day (5/14) yellow/pink roses, dried preserved flowers. | Compact, refined seasonal bouquets (lilies, pastel roses, freesia); avoid potted plants for hospital/illness contexts and white chrysanthemums. | Lush organic garden bouquets (peonies, garden roses, ranunculus, eucalyptus); check pet safety (lilies toxic to cats); odd stem counts in Eastern Europe. | Seasonal pastel/garden bouquet + handwritten note; always surface allergy & pet-safety badges. |
| **Couple Items (Đồ đôi) Style** | Shifting rapidly from matching graphic tees to **Subtle Tonal Matching** (coordinated hoodies/linen, tumblers, silver rings, Bond Touch, perfume layering). | *Keo-peul-look* epicenter: tonal layering, hotel loungewear (*homsun*), custom Seongsu-dong perfumes, silver promise rings (Jul 14), sneakers. | Very discreet/private: inside-engraved platinum/silver bands, matching chopsticks (*meoto-bashi*), paired ceramic mugs, subtle leather keychains. | Low-key lifestyle synergy: Owala/Stanley duo colors, Bond Touch for LDR, matching holiday flannel pajamas, coordinated watches/caps. | Default to `SUBTLE_MINIMALIST` first; offer `PLAYFUL_STATEMENT` via filter toggle. |
| **Dining & Outing Culture** | Workshops (pottery, perfume, tufting, baking) booming in HN/HCMC; sunset rooftops, hidden speakeasies, omakase, cozy hotpot/BBQ, acoustic cafés, Đà Lạt/Sóc Sơn glamping. | Aesthetic café hopping, Seongsu-dong workshops, Han River sunset picnic, pojangmacha/izakaya late-night bites, photo booths (*Insaengnecut*). | Counter-seating omakase/kappou, izakaya + late-night ramen crawl, illumination walks, onsen ryokan staycations, afternoon tea at grand hotels. | Viral TikTok/Pinterest formats: A-Z Date Challenge, 3-Course Progressive Dinner, $25 Thrift Swap, Natural Wine & Tapas, Farmer's Market + Cook-Together, Museum + Film Walk. | Mix of 50% experiential/hands-on + 30% dining + 20% cozy low-cost/at-home ideas. |
| **Key Cultural Taboos (Soft Warnings)** | Avoid giving sharp objects (knives/scissors), white/yellow funeral chrysanthemums; for watches/shoes/handkerchiefs, include lighthearted "1,000đ symbolic coin" tip. | Avoid gifting shoes (superstition of partner running away — offset with coin) and chicken wings; avoid writing names in red ink. | Avoid sets of 4 (*shi* = death) or 9 (*ku* = suffering), combs (*kushi*), green tea (*ryokucha* funeral link), white lilies/chrysanthemums. | Avoid cheap cliché last-minute gifts without personal note; avoid age-insensitive jokes; always honor vegan/nut/gluten/alcohol dietary choices. | Surface gentle, non-judgmental cultural tips only when `severity >= med`. |

---

## 5. Interest × Love Language × Recommendation Mapping Framework

### 5.1 Canonical Interest Keys (100% Compatible with `PartnerInterestCatalog`)
InLove already standardizes 14 interest keys in `PartnerDossierModels.kt`. To support richer dining and outing trends **without breaking existing dossiers or golden tests**, sub-interests map deterministically onto the 14 canonical keys while preserving fine-grained `subTags` for search & AI prompts:

| Canonical Key (`PartnerInterestCatalog`) | Recommended `subTags` (Dynamic Catalog) | Top Gift / Combo Fit | Top Couple Item Fit | Top Dining & Outing Fit |
|---|---|---|---|---|
| `coffee` | `specialty_coffee`, `matcha`, `high_tea`, `cafe_hopping` | Artisan pour-over set, matcha whisk kit, rose + café gift card | Handcrafted couple ceramic mugs, coordinated Owala/Stanley tumblers | Indie Bookstore + Specialty Coffee, Retro High Tea, Vinyl Listening Café |
| `travel` | `staycation`, `glamping`, `road_trip`, `beach_sunset` | Travel skincare mini set, Instax camera + film pack, weekend getaway voucher | Engraved leather passport covers & luggage tags, Bond Touch (for LDR/trips) | Glamping / Boutique Staycation, Sunset Golden-Hour Picnic, Botanical Garden |
| `technology` | `desk_setup`, `audio_hifi`, `smartwatch`, `edc_gadgets` | Wireless earbuds/charger, mechanical keycap set, smart mug | Coordinated Apple Watch / smartwatch bands, MagSafe matching cases, Bond Touch | Vinyl Hi-Fi Listening Bar, Arcade / VR Co-Op Date |
| `fashion` | `minimalist_jewelry`, `thrifting`, `streetwear`, `accessories` | Pastel roses + minimalist silver necklace, silk scarf, leather cardholder | Inside-engraved silver rings, tonal couple hoodies, coordinated neutral sneakers | $25/300k Thrift Outfit Pick Swap, Color-Coded Date, Boutique Shopping + Rooftop |
| `skincare` | `clean_beauty`, `lip_tint`, `spa_healing`, `body_care` | Tulips + luxury lip tint/balm, hand cream + silk pillowcase, head-spa voucher | Matching mulberry silk sleep masks, waffle hotel loungewear pajamas | Healing Head-Spa / Couples Massage + Herbal Tea, Staycation Spa Night |
| `books` | `indie_bookstore`, `journaling`, `stationery`, `poetry` | Dried flower + blind-date-with-a-book, fountain pen + leather notebook | Couple 365-question guided journal, matching engraved bookmarks | Indie Bookstore + Specialty Coffee, Sant Jordi Book & Rose Exchange, Quiet Acoustic Café |
| `music` | `vinyl`, `acoustic_live`, `indie_jazz`, `concert` | Vinyl record of partner's favorite album, portable retro speaker, concert tickets | Paired Spotify/soundwave plaque, matching retro headphones/earbud cases | Vinyl Listening Café, Intimate Acoustic Live-Music Café, Jazz Speakeasy Bar |
| `cinema` | `film_photography`, `indie_film`, `home_projector`, `art_gallery` | Mini home projector + gourmet popcorn box, 35mm film rolls + flower bouquet | Polaroid/Instax memory album, matching vintage camera straps | Museum/Art Gallery + Film Camera Walk, Home Projector + Pasta Night, Outdoor Cinema |
| `cooking` | `home_chef`, `baking`, `fine_dining`, `wine_tapas`, `street_food` | Bento cake + bouquet, artisan olive oil/chocolate box, Japanese chef knife *(with coin tip)* | Matching linen aprons, engraved ceramic dinnerware / couple chopsticks | Farmer's Market + Cook-Together, Couple Baking Class, 3-Course Progressive Dinner, Home Pasta/Steak Night, Omakase, Izakaya & Ramen Crawl, Natural Wine & Tapas |
| `gaming` | `board_game`, `co_op_console`, `puzzle`, `escape_room` | Two-player strategy board game + craft snacks, Nintendo/Steam co-op gift + dessert | Matching custom controller grips, subtle pixel-art enamel pins / keychains | Board Game Café Night, Co-Op Gaming + Homemade Pizza/Hotpot Night |
| `fitness` | `yoga_pilates`, `running`, `cycling`, `outdoors` | Insulated sports bottle + recovery massage balm, stylish gym tote, athletic socks set | Coordinated Stanley/Owala tumblers, matching tonal running caps / windbreakers | Sunrise Walk + Farmer's Market, Botanical Garden Cycle, Sunset Picnic |
| `flowers_scents` | `fresh_florals`, `niche_perfume`, `scented_candle`, `aromatherapy` | All 10 Flower + Companion Gift Pairings, niche discovery perfume kit, botanical soy candle | Couple Perfume Layering Set (complementary wood + floral/musk notes) | Custom Perfume-Blending / Candle Lab Workshop, Botanical Garden Stroll, High Tea |
| `handmade` | `pottery`, `tufting`, `diy_keepsake`, `painting` | Crochet/preserved floral bouquet, custom engraved leather tray, handwritten memory jar | Hand-thrown pottery couple mugs, matching woven cord bracelets, DIY beaded phone charms | Pottery Wheel Workshop, Rug Tufting Studio, Bento Cake Decorating, Mosaic/Canvas Painting |
| `pets` | `cat_lover`, `dog_lover`, `pet_friendly_cafe` | Custom pet-portrait keychain + **pet-safe flowers** (roses/sunflowers — **strictly NO lilies!**) | Custom pet-engraved couple keychains / tote bags | Pet-Friendly Garden Café, Golden-Hour Park Picnic with Pet |

### 5.2 Five Love Languages Mapping Rules
| `LoveLanguage` | Primary Signal | Highest-Scoring Catalog Domains & Must-Have Touchpoints |
|---|---|---|
| `WORDS_OF_AFFIRMATION` | Sincere written & spoken appreciation | **Handwritten card mandatory** on every flower/gift combo; couple guided journals; acoustic song dedication; prompt-card dinner conversation; custom engraved message inside rings/keychains. |
| `QUALITY_TIME` | Undivided presence, shared novelty, zero-phone focus | `OUTING_TREND` & `DINING_FOOD` boosted (+20%): A-Z Date Challenge, Workshops (pottery/perfume/baking), Farmer's Market + Cook-Together, Film Camera Walk, Progressive Dinner, Vinyl Café, Glamping. |
| `RECEIVING_GIFTS` | Thoughtful presentation, symbolism, lasting keepsakes | `GIFT_COMBO` & `COUPLE_ITEM` boosted (+20%): Flower + Companion Gift pairings with clear *meaning*, yearly anniversary-material gifts (Paper/Cotton/Leather/Wood), niche perfume discovery, minimalist jewelry, surprise bento box. |
| `ACTS_OF_SERVICE` | Reduced mental load, care, planning every detail | Pre-booked seamless itinerary (reservation + transport + backup plan), Home-Cooked Pasta/Steak Night (you cook & clean!), skincare/healing head-spa booking, practical daily-comfort upgrades (silk pillowcase, pour-over kit, tumbler). |
| `PHYSICAL_TOUCH` | Warmth, closeness, sensory intimacy | `COUPLE_ITEM` tactile wearables (Bond Touch, waffle pajamas, silk scarf, perfume layering that blends on hugs), side-by-side counter seating (Omakase, Izakaya, Vinyl Bar), dim speakeasies, couples massage/spa, Hug Day (12/14). |

### 5.3 Deterministic Ranking & Safety Filter Algorithm (KMP + Swift Shared Logic)
When filtering the merged dynamic catalog for a user's `PartnerDossier`:
1. **Hard Exclusion Gate (Safety First)**: Drop any item whose `allergenTags` intersect `dossier.foodAndCare.allergies` OR whose `keywordTags`/`tabooConcepts` match `dossier.foodAndCare.dislikesOrTaboos`. If `pets` is in interests (especially cats), automatically flag `lily_cat_toxic` items with a prominent warning or swap to pet-safe roses/sunflowers.
2. **Duplicate Guard**: Penalize (`-100`) any item whose `id` or normalized title closely matches `dossier.giftHistory` within the past 18 months.
3. **Composite Relevance Score (0–100)**:
   - Region match (`VN` / `US` / `KR` / `JP` / `ALL`): `+15`
   - Interest overlap (`interestKeys ∩ dossier.interestCategories`): `+12` per match (cap `+30`)
   - Love Language fit (`loveLanguages ∩ dossier.loveLanguages`): `+10` per match (cap `+20`)
   - Occasion fit (`occasionId ∈ item.occasionTags` or `"any"`): `+15`
   - Budget compatibility (within `dossier.budgetMaxVnd` or selected `budgetTier`): `+10`
   - Lead-time feasibility (`item.leadTimeDays <= daysUntilOccasion`): `+10` (else `-25` if urgent last-minute!)
   - Subtlety / Recipient filter match: hard filter when user picks a specific pill (`For Her`, `For Him`, `Subtle`, `Playful`).

---

## 6. Zero-Code-Update 4-Layer Dynamic Catalog Lifecycle

InLove MUST be able to ship new seasonal trends (e.g., 2027 viral dates, new floral combos, regional holiday updates) and let users personalize or save AI-generated ideas **without an Android/iOS app release and without altering Room database schemas v12/v13/v14**.

```mermaid
flowchart TD
    L1["Layer 1: Bundled Seed Pack\n(KMP / App Assets JSON)\n100% Offline Cold-Start"]
    L2["Layer 2: Remote Content Pack\n(Firestore content_packs/{region} or CDN JSON)\nVersioned + SHA-256 + ETag + Last-Good Cache"]
    L3["Layer 3: User Custom Overlay\n(Local-First JSON Delta Store)\nEdits, Favorites, Custom Entries, Hide Tombstones"]
    L4["Layer 4: Direct BYOK Gemini AI\n(User Key -> Google Gemini REST API)\nStructured JSON Draft -> 1-Tap Save"]
    M["Deterministic Catalog Merger\n(:shared CatalogRepository)"]
    UI["Android Compose & iOS SwiftUI\n(Gift Combos, Couple Items, Dining, Outings, Occasions)"]

    L1 --> M
    L2 --> M
    L3 --> M
    L4 -->|"1-Tap 'Lưu vào dữ liệu của tôi'"| L3
    M --> UI
```

### 6.1 Layer Responsibilities & Storage Contracts
| Layer | Source & Transport | Storage Location | Update Trigger | Failure / Fallback Behavior |
|---|---|---|---|---|
| **Layer 1: Bundled Seed** | Packaged JSON inside app binary (`assets/catalog/seed_catalog_v1.json` & iOS Bundle resource) | Read-only app bundle | App release only (baseline guarantee) | Always present; guarantees rich offline UX on first launch. |
| **Layer 2: Remote Pack** | Firestore document `content_packs/{packKey}` (or versioned static JSON on HTTPS CDN) with `schemaVersion`, `packVersion`, `minAppVersion`, `sha256`, `etag` | Atomic file write in app-private storage (`filesDir/catalog/remote_{packKey}.json` on Android; `Application Support/catalog/` on iOS) | Background stale-while-revalidate (TTL 24h) or manual "Cập nhật dữ liệu" button in Settings | Validates `schemaVersion`, `sha256`, and required fields before swapping pointer; corrupted or incompatible payloads are discarded and **last-known-good** cache (or Layer 1) stays active. |
| **Layer 3: User Custom Overlay** | User manual edits/additions, hide/dismiss flags, favorite pins, personal dining spots | Local-first JSON file (`filesDir/catalog/user_overlay_{scopeId}.json`) — **zero Room schema change**; optional encrypted/owner-only sync mirroring `CloudPartnerDossierSync` | Immediate atomic write on every user action | Survives remote pack updates completely; `id`-keyed merge ensures user edits are never overwritten by Layer 2 refreshes. |
| **Layer 4: AI-Generated Idea Saving** | Direct HTTPS call from device to Google Gemini REST API using user's optional BYOK key (`x-goog-api-key`) | Never stored on InLove servers; accepted drafts serialize directly into Layer 3 Overlay with `source = "AI_SAVED"` and `createdAtEpochMs` | User taps **"Lưu vào dữ liệu của tôi" / "Save to My Catalog"** on any structured card in Gemini Q&A sheet | If offline or no BYOK key configured, existing Cloud Functions (VIP) + offline `SmartRuleGiftAdvisor` continue working unchanged. |

### 6.2 Deterministic Merge Rules (Conflict-Free)
Given `seedItems` (Layer 1), `remoteItems` (Layer 2), and `overlayDeltas` (Layer 3 + Layer 4):
1. Start with `merged = LinkedHashMap<String, CatalogItem>()` keyed by stable `id`.
2. Insert all `seedItems`.
3. For each `item` in `remoteItems`: overwrite `merged[item.id] = item` if `remotePack.packVersion > seedPack.packVersion` (or append new IDs).
4. For each `delta` in `overlayDeltas`:
   - If `delta.action == HIDE`: remove `delta.id` from active browse list (keep in hidden list so user can restore).
   - If `delta.action == UPSERT`: replace or append `merged[delta.id] = delta.item` (preserving `source = USER_CUSTOM` or `AI_SAVED`).
   - If `delta.action == PIN_FAVORITE`: set `isFavorite = delta.isFavorite` and optional `personalNote`.
5. **Legacy Compatibility**: Preserve existing `arch_*` and `seed_*` IDs so previously favorited items in Room (`isFavorited` via `remoteId`) continue linking cleanly.

---

## 7. Canonical JSON Schema Specification (KMP `kotlinx.serialization` & Swift `Codable`)

Below is the target schema designed to be lightweight, human-reviewable, schema-validated, and 100% compatible with both `:shared` (`kotlinx-serialization-json`) and `InLoveIosCore` (`Codable`).

### 7.1 Remote / Bundled Pack Envelope (`CatalogPackEnvelope`)
```json
{
  "schemaVersion": 1,
  "packId": "inlove_core_vn_intl",
  "packVersion": 20261120,
  "minAppVersionCode": 1,
  "regionScope": ["VN", "US", "EU", "KR", "JP", "GLOBAL"],
  "updatedAtIso": "2026-11-20T00:00:00Z",
  "sha256": "<hex-digest-of-canonical-items-payload>",
  "items": [
    {
      "id": "combo_tulip_liptint_note",
      "domain": "GIFT_COMBO",
      "regions": ["VN", "KR", "GLOBAL"],
      "recipient": "HER",
      "subtlety": "NONE",
      "budgetTier": "TIER_2_MODERATE",
      "priceDisplayVi": "450k - 750k",
      "priceDisplayEn": "$22 - $38",
      "estimatedMinVnd": 450000,
      "estimatedMaxVnd": 750000,
      "titleVi": "Bó Tulip Hồng Pastel + Son Tint Dưỡng & Thiệp Tay",
      "titleEn": "Pastel Pink Tulips + Glossy Lip Tint & Handwritten Card",
      "subtitleVi": "Combo tinh tế kiểu Hàn, dễ chọn không lo lệch gu",
      "subtitleEn": "Effortless Korean-inspired floral & beauty pairing",
      "whyItWorksVi": "Tulip đại diện cho tình yêu dịu dàng hiện đại; son dưỡng tông hồng đất hợp mọi tông da giúp món quà vừa lãng mạn vừa dùng mỗi ngày.",
      "whyItWorksEn": "Tulips symbolize tender modern romance while a sheer rose lip tint adds daily practicality that flatters every skin tone.",
      "flowerType": "tulip",
      "companionItemsVi": ["Son tint/son dưỡng tông hồng đào hoặc MLBB", "Thiệp viết tay 3-5 câu chân thành"],
      "companionItemsEn": ["Sheer rose/MLBB lip tint or tinted balm", "3-5 sentence handwritten note"],
      "dishesOrActivitiesVi": [],
      "dishesOrActivitiesEn": [],
      "ambienceTipVi": "Chọn giấy gói mờ tông kem hoặc hồng pastel, tặng kèm lời khen chi tiết về nàng.",
      "ambienceTipEn": "Ask for matte cream/blush Korean wrapping and pair with a specific compliment.",
      "prepTipVi": "Đặt hoa trước 1-2 ngày để chọn bông còn búp tươi; kiểm tra dị ứng hương liệu môi.",
      "prepTipEn": "Order 1-2 days ahead for fresh closed buds; verify lip-product fragrance sensitivity.",
      "interestKeys": ["flowers_scents", "skincare", "fashion"],
      "subTags": ["tulip", "lip_tint", "korean_style", "effortless_combo"],
      "loveLanguages": ["RECEIVING_GIFTS", "WORDS_OF_AFFIRMATION"],
      "occasionTags": ["valentine", "women_day_0803", "vn_women_day_2010", "partner_birthday", "white_day"],
      "allergenTags": ["pollen", "fragrance"],
      "tabooConcepts": [],
      "leadTimeDays": 1,
      "bookingAdvised": false,
      "source": "BUNDLED_SEED",
      "confidence": "curated_med"
    }
  ]
}
```

### 7.2 User Overlay & AI-Saved Delta (`CatalogOverlayStore`)
```json
{
  "schemaVersion": 1,
  "scopeId": "guest",
  "updatedAtEpochMs": 1795180800000,
  "hiddenIds": [],
  "favoriteIds": ["combo_tulip_liptint_note", "outing_pottery_workshop"],
  "customItems": [
    {
      "id": "ai_20261120_rooftop_jazz",
      "domain": "DINING_FOOD",
      "regions": ["VN"],
      "recipient": "BOTH",
      "budgetTier": "TIER_3_ELEVATED",
      "titleVi": "Bữa tối Rooftop & Cocktail Jazz kỷ niệm 100 ngày",
      "titleEn": "100-Day Rooftop Dinner & Jazz Cocktail Night",
      "whyItWorksVi": "Hợp gu thích âm nhạc nhẹ và không gian riêng tư ngắm hoàng hôn của hai bạn.",
      "whyItWorksEn": "Matches your shared love for soft live music and private sunset city views.",
      "interestKeys": ["music", "cooking"],
      "loveLanguages": ["QUALITY_TIME"],
      "occasionTags": ["couple_anniversary", "milestone_100"],
      "leadTimeDays": 2,
      "bookingAdvised": true,
      "source": "AI_SAVED",
      "aiPromptContext": "Kỷ niệm 100 ngày ở Sài Gòn ngân sách 1tr5",
      "createdAtEpochMs": 1795180800000
    }
  ]
}
```

### 7.3 Guardrails for Clean Architecture & Zero Regression
- **ARCH-01**: All catalog models, merge engine, and ranking live in `shared/src/commonMain/kotlin/com/example/shared/catalog/` (pure Kotlin, zero `android.*`, `java.*`, or Firebase imports).
- **ARCH-02**: Keep every new `.kt` and `.swift` file **≤ 550 lines**; store bulky seed catalogs as JSON resources (or chunked files) rather than monolithic Kotlin objects.
- **ARCH-05**: Zero technical/storage jargon in user-facing copy — say *"Dữ liệu của bạn" / "Your saved ideas"* and *"Cập nhật gợi ý mới" / "Refresh ideas"*, never *"JSON"*, *"Firestore"*, *"SQLite"*, or *"cơ sở dữ liệu"*.
- **Privacy (BYOK Gemini)**: Re-use `AiPromptBuilder.sanitizeFreeText` so real names, phone numbers, emails, and private URLs are stripped even when sending directly to the user's own Gemini API key; store the API key strictly in Android Encrypted Storage / iOS Keychain (never cloud-synced, never logged, never passed in URL query strings).

---

## 8. Phased Implementation Roadmap (Zero-Code-Update Readiness)

| Phase | Deliverable | Exit Criteria |
|---|---|---|
| **Phase 1 (Complete via Research Docs)** | Taxonomy, VN + International 2026 trend dataset, GitHub schema synthesis, Gemini REST API verification | `LOVE_CATALOG_RESEARCH_PLAN.md` + `LOVE_ANNIVERSARY_GIFT_DINING_TRENDS_2026.md` approved |
| **Phase 2 (Seed + Merge Engine + BYOK)** | `:shared/catalog/` models + `CatalogMerger` + bundled v1 JSON seed + Layer 3 local overlay + Direct BYOK Gemini client (`x-goog-api-key`) + interactive Q&A 1-tap Save | All QA gates, KMP tests, Android unit tests, and Swift `InLoveIosCore` tests green; Room v14 schema hash unchanged |
| **Phase 3 (Remote Pack Delivery)** | Firestore `content_packs/{region}` read-only public doc (or CDN JSON) + client `sha256` verification + 24h stale-while-revalidate refresh + Settings manual refresh button | Verified rollback on malformed payload; new seasonal trend appears live without app binary update |
| **Phase 4 (Multi-Market Expansion)** | Native-reviewed KR / JP / PH / BR / EU packs + BCP-47 localization hookup | Native QA sign-off (`verified_high`) per market pack before setting `defaultOn = true` |
