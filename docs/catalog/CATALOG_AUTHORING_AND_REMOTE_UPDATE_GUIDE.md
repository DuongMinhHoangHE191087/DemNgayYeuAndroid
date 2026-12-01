# InLove Dynamic Catalog Authoring & Remote Update Guide

> **Target Audience**: Product Managers, Content Curators, System Admins, and Community Creators.  
> **Applicable App Versions**: InLove v1.0.0+ (Android & iOS).  
> **Key Guarantee**: Update, expand, or curate anniversary milestones, gift combos, flower pairings, couple items, dining spots, and outing trends with **ZERO app code changes and ZERO Play Store / App Store releases**.

---

## 1. Architecture Overview: 3-Layer Deterministic Merging

InLove uses an offline-first, three-layer data pipeline to serve relationship ideas and occasion recommendations:

```mermaid
flowchart TD
    L1["Layer 1: Bundled Seed Asset<br/>assets/catalog/inlove_catalog_v1.json<br/>(174 canonical research items, 100% offline fallback)"] --> M["LoveCatalogMerger<br/>(Deterministically merges by ID)"]
    L2["Layer 2: Remote Dynamic Catalog<br/>Firestore: dynamic_catalog/current<br/>OR Configured HTTPS JSON CDN URL"] --> M
    L3["Layer 3: User Custom Overlay<br/>filesDir/catalog/user_overlay.json<br/>(Manual edits, 1-tap AI saves, JSON packs)"] --> M
    M --> R["Effective Catalog Document<br/>(Validated, ranked by Recommendation Engine)"]
```

### Merging Rules:
1. **Deterministic Override by `id`**:
   - Items in **Layer 2 (Remote)** override matching IDs in **Layer 1 (Bundled)**.
   - Items in **Layer 3 (User Overlay)** override matching IDs in Layer 1 and Layer 2.
2. **Additive New Items**:
   - Any new item with a fresh `id` in Layer 2 or Layer 3 is automatically appended to the respective list.
3. **Data-Driven Taxonomy**:
   - Markets (`VN`, `US`, `KR`, `JP`, etc.), interest categories, occasion tags, flower types, and dietary filters are data-driven taxonomy entries in the JSON document, not closed code enums. Adding a new market or occasion tag in JSON works immediately without releasing app binary updates.
4. **Soft Deletions**:
   - Setting `"removed": true` on a remote item removes it from user recommendations without breaking backwards compatibility.

---

## 2. Publishing Remote Catalog Updates

### Method A: Publishing via Google Cloud Firestore (Recommended)

InLove clients check Firestore for dynamic updates on app launch and network reconnect.

#### 1. Target Collection and Document
- **Collection**: `dynamic_catalog` (or `catalogs`)
- **Document ID**: `current` (or `inlove_catalog_v1`)

#### 2. Firestore Document Structure
```json
{
  "catalogVersion": "1.1.0",
  "schemaVersion": 1,
  "etag": "20261120-v110",
  "updatedAt": "2026-11-20T00:00:00Z",
  "payloadJson": "{ ... full stringified inlove_catalog_v1.json ... }"
}
```

#### 3. Security Rules (Pre-configured in `firestore.rules`)
```javascript
match /catalogs/{catalogId} {
  allow read: if true;
  allow write: if false; // Only Firebase Admin SDK or Cloud Functions can publish
}

match /dynamic_catalog/{docId} {
  allow read: if true;
  allow write: if false; // Read-only for clients, admin write only
}
```

#### 4. Automated Publishing Script (Node.js + Firebase Admin SDK)
Create or run a publish script from the admin workspace:

```javascript
import admin from 'firebase-admin';
import fs from 'node:fs';

// Initialize Admin SDK with service account
admin.initializeApp({
  credential: admin.credential.applicationDefault()
});

const db = admin.firestore();
const catalogJson = fs.readFileSync('app/src/main/assets/catalog/inlove_catalog_v1.json', 'utf8');
const parsed = JSON.parse(catalogJson);

await db.doc('dynamic_catalog/current').set({
  catalogVersion: parsed.catalogVersion,
  schemaVersion: parsed.schemaVersion,
  etag: `etag-${Date.now()}`,
  updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  payloadJson: catalogJson
});

console.log(`Successfully published InLove Catalog v${parsed.catalogVersion} to Firestore!`);
```

---

### Method B: Static HTTPS / GitHub Releases / CDN Hosting

InLove also supports direct HTTPS URL fetching with standard HTTP caching headers (`ETag` and `If-None-Match`).

1. **Host the JSON file**:
   - Host `inlove_catalog_v1.json` on any HTTPS CDN, GitHub Pages, AWS S3, or Cloudflare Workers.
   - Example URL: `https://cdn.example.com/inlove/catalogs/inlove_catalog_v1.json`
2. **Client Configuration**:
   - In InLove app -> **Cài đặt (Settings)** -> **Dữ liệu danh mục & Gợi ý (Catalog & Discovery)**.
   - Enter the custom HTTPS URL.
   - InLove validates the URL (`https://` required, private IP / localhost blocked for security, 2 MB max size limit).
   - The app downloads and caches the catalog locally in `filesDir/catalog/remote_cache.json`.
   - On subsequent launches, the app sends `If-None-Match: <etag>`. If unchanged, the server returns `304 Not Modified`, consuming zero bandwidth!

---

## 3. Catalog JSON Schema Specification

The root document MUST have `schemaVersion: 1`:

```json
{
  "schemaVersion": 1,
  "catalogVersion": "1.0.0",
  "updatedAtIso": "2026-11-20T00:00:00Z",
  "taxonomy": { ... },
  "milestones": [ ... ],
  "giftCombos": [ ... ],
  "coupleItems": [ ... ],
  "diningSpots": [ ... ],
  "outingTrends": [ ... ]
}
```

### 3.1 LocalizedText Schema
Every human-readable text field in the catalog uses `LocalizedText` supporting English and Vietnamese:
```json
{
  "vi": "Tiếng Việt",
  "en": "English"
}
```

---

### 3.2 Taxonomy Specification (`taxonomy`)
Defines the selectable tags, markets, and categories:
```json
{
  "markets": [
    { "id": "VN", "label": { "vi": "Việt Nam", "en": "Vietnam" }, "emoji": "🇻🇳" },
    { "id": "US", "label": { "vi": "Hoa Kỳ", "en": "United States" }, "emoji": "🇺🇸" },
    { "id": "KR", "label": { "vi": "Hàn Quốc", "en": "South Korea" }, "emoji": "🇰🇷" },
    { "id": "JP", "label": { "vi": "Nhật Bản", "en": "Japan" }, "emoji": "🇯🇵" },
    { "id": "GLOBAL", "label": { "vi": "Toàn cầu", "en": "Global" }, "emoji": "🌍" }
  ],
  "interests": [
    { "id": "flowers_scents", "label": { "vi": "Hoa & Mùi hương", en: "Flowers & Scents" }, "emoji": "🌸" }
  ],
  "occasions": [
    { "id": "valentine", "label": { "vi": "Valentine 14/2", "en": "Valentine's Day" }, "emoji": "🌹" }
  ],
  "flowerTypes": [
    { "id": "pastel_rose", "label": { "vi": "Hồng pastel", "en": "Pastel Roses" }, "emoji": "🌹" }
  ],
  "dietaryTags": [
    { "id": "vegetarian", "label": { "vi": "Ăn chay", "en": "Vegetarian" } }
  ],
  "vibeTags": [
    { "id": "romantic_candlelight", "label": { "vi": "Lãng mạn ánh nến", "en": "Romantic Candlelight" } }
  ]
}
```

---

### 3.3 Milestone Guide Item (`milestones[]`)
Covers Day Milestones (`7..3650`), Yearly Themes (`Years 1..50`), and Couple Occasions.

```json
{
  "id": "milestone_100",
  "kind": "DAY_MILESTONE",
  "dayCount": 100,
  "dateRule": "day:100",
  "title": { "vi": "Bách Nhật Yêu (100 Ngày)", "en": "100 Days in Love" },
  "traditionalTheme": { "vi": "", "en": "" },
  "modernTheme": { "vi": "", "en": "" },
  "symbolicFlower": { "vi": "", "en": "" },
  "emotionalMeaning": {
    "vi": "Cột mốc cảm xúc bùng nổ nhất giai đoạn đầu tại Việt Nam và Đông Á.",
    "en": "The iconic first major milestone celebrated with flowers and keepsakes."
  },
  "prepLeadDays": 14,
  "prepChecklist": [
    { "vi": "Đặt trước bó hoa hoa hồng pastel hoặc tulip", "en": "Pre-order pastel roses or tulips" },
    { "vi": "Đặt bàn nhà hàng có không gian lãng mạn ánh nến", "en": "Reserve candlelit dinner table" }
  ],
  "culturalTaboos": [
    { "vi": "Tránh quên ngày này vì đối phương thường rất kỳ vọng sự chu đáo.", "en": "Avoid forgetting; partner usually holds high expectations." }
  ],
  "markets": ["VN", "KR", "JP", "GLOBAL"],
  "tags": ["core_milestone", "high_emotion"],
  "origin": "REMOTE_DYNAMIC",
  "removed": false
}
```

*Fields:*
- `kind`: `"DAY_MILESTONE"`, `"YEAR_ANNIVERSARY"`, or `"COUPLE_OCCASION"`.
- `dateRule`: `"day:N"`, `"year:N"`, `"solar:MM-DD"`, `"lunar:MM-DD"`, or `"custom"`.
- `prepLeadDays`: Advance notification trigger in days.

---

### 3.4 Gift Combo Item (`giftCombos[]`)
Ready-to-pick combos with optional flower pairing, budget tier, and why-it-works explanation.

```json
{
  "id": "combo_t2_tulip_liptint_note",
  "title": { "vi": "Bó Tulip Hồng Pastel + Son Tint Dưỡng & Thiệp", "en": "Pastel Tulips + Glossy Lip Tint & Card" },
  "summary": { "vi": "5–7 cành tulip Hàn Quốc kèm thỏi son tint dưỡng sheer bóng tự nhiên.", "en": "5-7 pastel tulips with a universal hydrating glossy lip tint." },
  "recipient": "FOR_HER",
  "budgetTier": "MID_300K_800K",
  "minVnd": 450000,
  "maxVnd": 750000,
  "minUsd": 20,
  "maxUsd": 35,
  "flowerPairing": {
    "flowerTypeId": "tulip",
    "flowerName": { "vi": "Hoa Tulip Hàn Quốc", "en": "Korean-Style Tulips" },
    "flowerMeaning": { "vi": "Tình yêu chân thành, thanh lịch", "en": "Sincere affection, modern grace" },
    "companionGift": { "vi": "Son tint dưỡng bóng tone hồng đất MLBB", "en": "Sheer glossy MLBB lip tint" },
    "whyItWorks": { "vi": "Tulip dáng mảnh tối giản kết hợp son dưỡng dễ dùng.", "en": "Minimalist tulips paired with universal sheer tint." },
    "cardNoteSample": { "vi": "Với anh, em luôn là điều dịu mắt nhất.", "en": "To me, you are always the most soothing presence." }
  },
  "components": [
    { "vi": "Bó 5–7 cành tulip Hà Lan/Đà Lạt", "en": "5-7 stems of Dutch/Dalat tulips" },
    { "vi": "Son tint dưỡng Rom&nd / Glossier tone hồng đào MLBB", "en": "Universal sheer peach/rose lip tint" },
    { "vi": "Thiệp viết tay", "en": "Handwritten letterpress card" }
  ],
  "whyItWorks": { "vi": "Lựa chọn quốc dân an toàn nhất.", "en": "Most reliable crowd-pleaser." },
  "prepTips": { "vi": "Đặt trước 1 ngày.", "en": "Order 1 day ahead." },
  "leadTimeDays": 1,
  "occasionIds": ["valentine", "women_day_0803", "vn_women_day_2010"],
  "interestTags": ["flowers_scents", "skincare", "fashion"],
  "loveLanguages": ["RECEIVING_GIFTS", "WORDS_OF_AFFIRMATION"],
  "allergenTags": ["pollen", "fragrance"],
  "tabooConcepts": [],
  "markets": ["VN", "KR", "GLOBAL"],
  "origin": "REMOTE_DYNAMIC",
  "removed": false
}
```

*Valid Enums:*
- `recipient`: `"FOR_HER"`, `"FOR_HIM"`, `"FOR_BOTH"`, `"ANY"`.
- `budgetTier`: `"UNDER_300K"`, `"MID_300K_800K"`, `"PREMIUM_800K_2M"`, `"LUXURY_2M_PLUS"`, `"FLEXIBLE"`.

---

### 3.5 Couple Item Entry (`coupleItems[]`)
Matching items spanning subtle/everyday wear and playful holiday/home date items.

```json
{
  "id": "couple_sub_engraved_rings",
  "title": { "vi": "Nhẫn Bạc / Titanium Tối Giản Khắc Ngày Yêu Mặt Trong", "en": "Minimalist Inside-Engraved Promise Rings" },
  "subtitle": { "vi": "Thiết kế trơn tối giản, ngày kỷ niệm được khắc kín đáo ở lòng nhẫn.", "en": "Clean exterior with date hidden on inner band." },
  "subtlety": "SUBTLE_EVERYDAY",
  "category": "jewelry",
  "budgetTier": "MID_300K_800K",
  "minVnd": 500000,
  "maxVnd: 1800000,
  "minUsd": 25,
  "maxUsd": 85,
  "whyCouplesLoveIt": { "vi": "Khắc mặt trong tạo sự gắn kết riêng tư tuyệt đối.", "en": "Hidden inner engraving preserves intimacy." },
  "sizingOrPrepHint": { "vi": "Kiểm tra ringSize trong hồ sơ trước khi đặt.", "en": "Check ringSize in partner dossier before ordering." },
  "occasionIds": ["kr_silver_day", "milestone_100", "couple_anniversary"],
  "interestTags": ["fashion"],
  "loveLanguages": ["RECEIVING_GIFTS", "PHYSICAL_TOUCH"],
  "allergenTags": [],
  "markets": ["VN", "KR", "GLOBAL"],
  "origin": "REMOTE_DYNAMIC",
  "removed": false
}
```

*Valid Enums:*
- `subtlety`: `"SUBTLE_EVERYDAY"`, `"BALANCED"`, `"PLAYFUL_STATEMENT"`.

---

### 3.6 Dining Spot Idea (`diningSpots[]`)
Curated restaurant, cafe, bar, and culinary concepts.

```json
{
  "id": "trend_omakase_counter",
  "title": { "vi": "Bữa Tối Omakase / Quầy Bếp Trưởng 12–18 Món", "en": "Intimate Omakase & Chef's Counter" },
  "cuisineCategory": { "vi": "Ẩm thực Nhật Bản cao cấp", "en": "Seasonal Japanese Fine Dining" },
  "signatureDishes": [
    { "vi": "Trứng hấp Chawanmushi nấm truffle", "en": "Truffle Chawanmushi with caviar" },
    { "vi": "Nigiri cá ngừ Otoro tươi béo", "en": "Otoro tuna nigiri" }
  ],
  "ambience": { "vi": "Trang trọng, riêng tư tại quầy gỗ hinoki.", "en": "Intimate counter seating watching master chefs craft every piece." },
  "budgetTier": "LUXURY_2M_PLUS",
  "minVnd": 2500000,
  "maxVnd": 6500000,
  "minUsd": 120,
  "maxUsd": 300,
  "reservationTips": { "vi": "Cần đặt bàn trước 7–14 ngày.", "en": "Book 7-14 days ahead." },
  "dietaryTags": ["seafood", "shellfish", "soy"],
  "allergenTags": ["seafood", "shellfish", "soy", "alcohol"],
  "interestTags": ["cooking", "travel"],
  "loveLanguages": ["QUALITY_TIME", "ACTS_OF_SERVICE"],
  "occasionIds": ["couple_anniversary", "milestone_365", "partner_birthday"],
  "markets": ["VN", "JP", "GLOBAL"],
  "origin": "REMOTE_DYNAMIC",
  "removed": false
}
```

---

### 3.7 Outing Trend Idea (`outingTrends[]`)
Viral dating formats, workshops, and immersive romantic activities.

```json
{
  "id": "trend_pottery_workshop",
  "title": { "vi": "Workshop Nặn Gốm Thủ Công Đôi", en: "Pottery Wheel Studio Date" },
  "trendSource": "Instagram, TikTok healing date trend",
  "vibeSummary": { "vi": "Trải nghiệm vuốt gốm tạo nên chiếc cốc đôi độc nhất.", "en": "Tactile date shaping clay together on pottery wheels." },
  "stepByStepPlan": [
    { "vi": "Nghe nghệ nhân hướng dẫn kỹ thuật", "en": "Learn centering and shaping techniques" },
    { "vi": "Cùng nhau vuốt cốc và trang trí họa tiết riêng", "en": "Shape cups and carve personal initials" },
    { "vi": "Hẹn ngày quay lại nhận thành phẩm (2 tuần sau)", "en": "Schedule pickup after firing in 2 weeks" }
  ],
  "pairedFoodIdea": { "vi": "Trà sen nóng và bánh quy bơ tại studio", "en": "Hot lotus tea and studio cookies" },
  "durationHours": 2.5,
  "budgetTier": "MID_300K_800K",
  "minVnd": 500000,
  "maxVnd": 950000,
  "minUsd": 24,
  "maxUsd": 45,
  "prepTips": { "vi": "Cắt móng tay ngắn trước buổi học.", "en": "Trim nails short before class." },
  "interestTags": ["handmade", "coffee"],
  "loveLanguages": ["QUALITY_TIME", "PHYSICAL_TOUCH"],
  "occasionIds": ["milestone_100", "valentine", "couple_anniversary"],
  "allergenTags": [],
  "markets": ["VN", "GLOBAL"],
  "origin": "REMOTE_DYNAMIC",
  "removed": false
}
```

---

## 4. Local Validation Tool & Quality Assurance

Before publishing any remote JSON update, **ALWAYS** validate the document using InLove's validation tool:

### 1. Validate Single Catalog File
```bash
node scripts/catalog/validate-catalog.mjs path/to/your_catalog.json
```
- Exits with `0` on success.
- Exits with `1` on error and lists all syntax, schema, missing translation, or duplicate ID violations.

### 2. Compare Android & iOS Bundled Copies
```bash
node scripts/catalog/validate-catalog.mjs app/src/main/assets/catalog/inlove_catalog_v1.json iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Resources/inlove_catalog_v1.json
```
Verifies both platforms have 100% byte-identical seed assets.

### 3. Automated QA Suite
Run the test suite to ensure automated gates pass:
```bash
node --test scripts/qa/test/validate-catalog.test.mjs
```

---

## 5. Best Practices & Publishing Checklist

1. **Unique IDs**: Use prefix conventions (`milestone_`, `year_`, `combo_`, `couple_`, `trend_`) and ensure the `id` is globally unique.
2. **Bilingual Text**: Always provide meaningful `vi` and `en` strings.
3. **Allergen & Safety Tags**: Explicitly tag items with allergens (`pollen`, `nuts`, `dairy`, `alcohol`, `seafood`, `fragrance`). InLove's recommendation engine automatically hides matching items if the user's partner dossier lists that allergy.
4. **Pet-Safety**: Flower lilies (`lily`) must include `lily_cat_toxic` taboo tag to protect cat owners.
5. **No Technical Jargon**: Keep descriptions warm, human-centered, and romantic (ARCH-05).
6. **Increment Version**: Increment `catalogVersion` (e.g., `"1.0.0"` -> `"1.1.0"`) and update `updatedAtIso` upon every publication.
