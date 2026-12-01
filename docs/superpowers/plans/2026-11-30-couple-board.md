# Couple Board (Bảng Đen Đôi) — implementation plan

Date: 2026-11-30. Planner: Opus 5.5 (plans only, writes no code). Status: r2, after Codex round 1 (19 findings accepted, see §12), waiting for Codex round 2 and the owner gate.
Spec (source of truth): [docs/superpowers/specs/2026-11-30-couple-board-design.md](../specs/2026-11-30-couple-board-design.md)

## 1. Goal

Two partners who are paired online (`relationships/{relId}` with status `ACTIVE`) share one black board stored in a
single Firestore doc, `relationships/{relId}/board/current`. Either partner can write a short note, draw freehand,
drop emoji icons, or react with one emoji. The other partner sees the change in the app and on a home-screen widget
within seconds, delivered by FCM/APNs push. Every element and every reaction disappears 24 h after it was added.
Pro is per user: Pro unlocks premium brushes, colors, emoji, frames and backgrounds for what the sender creates, and
"Lưu kỷ niệm" keeps a frozen copy forever. The pure logic lives in `:shared` `board/`, with a pure-Swift mirror held in
line by golden/parity tests. The backend validates writes, enforces Pro by downgrading, cleans up expired content, and
pushes updates. Android ships fully verified on the host. iOS code is written, but it is UNVERIFIED and dormant until
the owner adds the Firebase iOS SDK and real iOS sign-in (see §3, C1).

## 2. Assumptions

| # | Assumption | Status |
|---|---|---|
| A1 | `isRelationshipMember(relData)` checks partnerAId/partnerBId/user1/user2/user1Uid/user2Uid | VERIFIED firestore.rules:19-28 |
| A2 | `isActiveRelMember(relId)` exists (member + status ACTIVE, 2 `get()`s) | VERIFIED firestore.rules:149-154 |
| A3 | `isOwner(userId)` exists; owner-only subcollection pattern = `match /users/{userId}/privateDossier/{docId}` | VERIFIED firestore.rules:77-100 |
| A4 | Default deny at the end of rules | VERIFIED firestore.rules:53-55 |
| A5 | Relationship doc is readable by members (`allow get, list: if isRelationshipMember(resource.data)`) | VERIFIED firestore.rules:122 |
| A6 | Rules emulator harness exists: `scripts/rules-tests/*.rules.test.js` (mocha + `@firebase/rules-unit-testing`), run by `cd scripts && npm run test:rules` | VERIFIED scripts/package.json (`test:rules`) |
| A7 | The Firestore emulator (Java) actually starts on this Windows host | UNVERIFIED |
| A8 | Callable pattern `onCall({region: cfg.region, enforceAppCheck: true, maxInstances: 10}, …)` + `requireUid` / `limit(name, uid)` / `gateFor(name, uid)`; trigger pattern `onDocumentWritten` (retry true); schedule pattern `sweepMediaAssets` `onSchedule('0 * * * *', Etc/UTC)` | VERIFIED firebase/functions/index.js |
| A9 | Gate kinds are only `free` / `vip` / `tiered` (no `pro`); `gateCoverage.test.js` + `appCheckEnforcement.test.js` enforce every callable | VERIFIED firebase/functions/src/entitlement/gatePolicy.js, test/ |
| A10 | `rateLimit.enforce({db,uid,name,nowMs})` is per uid, fixed window, throws `resource-exhausted` | VERIFIED firebase/functions/src/rateLimit.js |
| A11 | `config.js` rateLimits shape `name: Object.freeze({ max, windowMs })` | VERIFIED firebase/functions/src/config.js |
| A12 | `test/helpers/fakeFirestore.js` has no dotted field paths and no `FieldValue.delete` | VERIFIED |
| A13 | `test/client-contract.test.js` has a `readKotlin(rel)` helper (shared then app path) to copy | VERIFIED |
| A14 | Firebase BoM 34.17.0, Firebase libs listed in the catalog; BoM platform + Firebase impls in app Gradle | VERIFIED gradle/libs.versions.toml:41,115-123; app/build.gradle.kts:197,224-233 |
| A15 | Manifest: POST_NOTIFICATIONS declared, `CoupleWidgetProvider` receiver (exported false), no `<service>` yet | VERIFIED app/src/main/AndroidManifest.xml:7,78-87 |
| A16 | Widget pattern to copy: `widget/CoupleWidgetProvider.kt` (122 lines, companion `refresh(context)`, injectable `nowMillis`, `buildViews`) + `CoupleWidgetProviderTest.kt` | VERIFIED |
| A17 | Notification channels are created in `alarm/ReminderAlarmReceiver.kt` | VERIFIED alarm/ReminderAlarmReceiver.kt:185-210 |
| A18 | `AndroidCloudFunctionsClient.call(name, data): Map<String,Any?>` exists for callables | VERIFIED data/cloud/AndroidCloudFunctionsClient.kt |
| A19 | `InLoveViewModel` exposes `currentOnlineUser` (l.148), `activeRelationship` (l.150), `isVip` (l.158), `appLanguage` (l.198), `setVipDialogVisible` | VERIFIED ui/viewmodel/InLoveViewModel.kt |
| A20 | MainActivity is 640/665 lines; deep link `target_tab` at l.244-253; LoveHomeScreen call l.390-395; AppDialog pattern l.597-605; paywall AppDialog l.623-636 | VERIFIED MainActivity.kt |
| A21 | Screens use `val isEnglish = appLanguage == AppLanguage.EN` | VERIFIED LoveHomeScreen.kt:107 |
| A22 | `Localization.kt` is 728/728 (ratchet), `OnlineCoupleRepository` 873/873: zero headroom, must not be edited | VERIFIED |
| A23 | `SacredZone` enum (6 values) and its Swift mirror | VERIFIED MonetizationPolicy.kt:156-163; SubscriptionModels.swift:38-45 |
| A24 | Ads sacred-zone usage: `AppServiceLocator.adsManager.enterSacredZone(SacredZone.PAYWALL)` / exit | VERIFIED PaywallScreen.kt:145 |
| A25 | Lint baseline is 142 warnings, 0 errors. Compare per occurrence using the TEXT report `app/build/reports/lint-results-debug.txt` (the XML report reads as 0 entries) | VERIFIED career plan log rows 163/172 |
| A26 | `check-fakes` needs `Fake<Name>` only for shared commonMain interfaces ending Gateway/Api/Invoker/Storage/Store/Clock/Engine | VERIFIED scripts/qa/check-fakes.mjs |
| A27 | iOS links no Firebase SDK (project.yml has only InLoveIosCore; only `#if canImport(FirebaseFirestore)` guards exist) and fabricates the uid | VERIFIED iosApp/project.yml; AppEnvironment.swift:275-277 |
| A28 | CI only runs `swift test --package-path iosApp/Packages/InLoveIosCore` for iOS | VERIFIED .github/workflows/ci.yml:78 |
| A29 | Widget extension has one `@main struct InLoveWidget: Widget` (kind "InLoveWidget") | VERIFIED iosApp/InLoveWidget/InLoveWidget.swift:206-222 |
| A30 | iOS URL scheme is `inlove`; Info.plist has `UIBackgroundModes`; `handleIncomingURL` at AppEnvironment.swift:370-390; `.onOpenURL` at InLoveIosApp.swift:18; `en.lproj` / `vi.lproj` exist | VERIFIED Info.plist:33-36,55 |
| A31 | `kotlin.io.encoding.Base64` is usable in commonMain on Kotlin 2.4.21 without opt-in | UNVERIFIED (add `@OptIn(ExperimentalEncodingApi::class)` if the compiler asks) |
| A32 | google/fonts ships Dancing Script only as a variable font `ofl/dancingscript/DancingScript[wght].ttf`, with Vietnamese glyphs | UNVERIFIED (T06 checks this) |
| A33 | Android `SetOptions.mergeFieldPaths(List<FieldPath>)` replaces each listed path wholesale, accepts `FieldValue.delete()` / `increment()` / `serverTimestamp()`, and works for create and update offline | UNVERIFIED (the rules emulator test in T03 covers the rules side) |
| A34 | An FCM data-only message with `android.priority = high` reaches `onMessageReceived` when the app is in the background | UNVERIFIED (Firebase docs say yes; needs a device) |
| A35 | An unfiltered `collectionGroup('board')` query paged by document works with no composite index | UNVERIFIED (fallback in T15) |
| A36 | `androidx.lifecycle:lifecycle-viewmodel-compose` and `kotlinx-coroutines-play-services` (`Task.await()`) are already on the app classpath | UNVERIFIED (grep `viewModel(` / `.await()` in app/src/main first) |
| A37 | Firestore rules `List.join(',')` + `string.matches(re)` work on `map.keys()` (rules have no loops, so this is the only way to check every element id) | UNVERIFIED (T03 emulator case "id `a.b` denied"; if the rules compiler rejects `join`, drop the rule line and rely on the T12 sanitizer, which deletes bad ids, and log it) |
| A38 | `firebase-admin` `FieldPath` keeps its segments on a readable property, and `FieldValue.delete().isEqual(v)` detects the delete sentinel | UNVERIFIED (T15 checks with `node -e` on the installed version before extending the fake, and records the property name in the log) |
| A39 | The InLoveWidget target already depends on the InLoveIosCore package, and the package's macOS 14 / iOS 17 platforms allow CoreGraphics + CoreText in it | VERIFIED iosApp/project.yml (InLoveWidget dependencies), Package.swift platforms (read 2026-11-30) |

## 3. Spec contradictions and resolutions (DECIDED unless the owner objects)

- **C1. The iOS board cannot work yet.** iOS has no Firebase SDK, no FirebaseAuth and no online pairing (A27), so it
  has no real uid or relId. Resolution: write all iOS Firebase code behind `#if canImport(FirebaseFirestore)` /
  `canImport(FirebaseMessaging)`. Without the SDK, the board view shows its "not paired" state. This is an owner step
  (§9).
- **C2. Gate name.** The spec says gate `pro`, but the code has only `free` / `vip` / `tiered` (A9). Resolution:
  `saveBoardKeepsake: vip`.
- **C3. Coalescing.** The spec says "max 1 push / 15 s via `rateLimit`", but `rateLimit.enforce` is per uid and throws
  (A10). Resolution: a new non-throwing `rateLimit.tryConsume({db,key,max,windowMs,nowMs})` keyed by
  `board_push_<relId>`.
- **C4. iOS does not use `:shared`.** The spec says "iOS uses shared through the KMP framework", but project.yml does
  not link Shared (A27). Resolution: a pure-Swift port in InLoveIosCore, kept identical by golden vectors and a
  Swift/Kotlin parity test.
- **C5. Field-name clash.** Icon `s` (int scale) clashes with text `s` (string) in one flat element model.
  Resolution: the icon scale is named `size` (same as text). The Firestore field names are therefore
  `t,by,at,z,c,w,b,p,s,x,y,size,f,k,r`.
- **C6. Android push format.** The spec sends "`notification` + data" FCM. On Android, a notification payload
  bypasses `onMessageReceived` in the background, so the widget would not refresh. Resolution: Android tokens get
  data-only high-priority messages and the app draws the notification. iOS tokens get an APNs alert with `loc-key`
  (or a silent `content-available` message when coalesced).
- **C7. Rule shape.** The spec says board writes use `update()` field paths. Resolution: clients use
  `set(payload, SetOptions.mergeFieldPaths([...]))` instead. It replaces exactly the same field paths and also
  creates the doc on first use with no read and no transaction, which keeps it offline-capable (A33). Rules use
  `get(key, default)` so a doc without `elements` / `reactions` is valid.

Other DECIDED points (not contradictions):
- The board is square, with coordinates 0..1023 on both axes.
- The emoji catalog is limited to Unicode ≤ 9 so that API 24 system fonts render every glyph in Canvas `drawText`
  (EmojiCompat does not apply to bitmaps).
- The keepsake list viewer is not in the spec and is not built (§8 open question Q1).

## 4. Shared constants (copy exactly; Kotlin, JS and Swift must match — parity tests enforce it)

```
FREE_COLORS      = ["#FFFFFF","#FF5C8A","#FFD166","#06D6A0","#4CC9F0","#B388FF"]
PRO_PALETTE (UI) = ["#FF0000","#FF7A00","#FFE600","#8BC34A","#00BFA5","#00B0FF","#2962FF","#6200EA","#D500F9","#FF4081","#F8BBD0","#FFE0B2","#C8E6C9","#B3E5FC","#D1C4E9","#BDBDBD","#795548","#212121"]
FREE_WIDTHS = [2,4]           STROKE_WIDTH_UNITS = [3,6,10,16,24]   (w 1..5 -> board units of 1/1024)
TEXT_SIZE_UNITS = [32,44,60,80,104]   ICON_SIZE_UNITS = [48,72,96,128,176]
FREE_BRUSHES = ["pen"]        PRO_BRUSHES = ["marker","neon","chalk"]      FONTS = ["hand","serif"] (both free)
FREE_FRAMES = ["chalk_classic","none"]
PRO_FRAMES  = ["hearts","polaroid","gold_line","neon_pink","lace","stars","film","washi","double_line","sunset"]
FREE_BACKGROUNDS = ["black"]  PRO_BACKGROUNDS = ["slate_green","navy","plum","kraft"]
DEFAULT_FRAME = "chalk_classic"  DEFAULT_BACKGROUND = "black"
MAX_ELEMENTS = 300  MAX_TEXT = 120  MAX_STROKE_B64 = 8192  TTL_MS = 86400000  MAX_UNDO = 50  COORD_MAX = 1023
MAX_DOC_BYTES = 300000 (server only)  FUTURE_SKEW_MS = 300000 (server only)  PUSH_COALESCE_MS = 15000 (server only)
WIDGET_REACTIONS = ["❤️","😍","😂"]
FREE_EMOJI (24) = ["❤️","😍","😘","😚","😂","😊","😢","😡","👍","👏","🙏","🔥","✨","🌹","🎁","🎂","🍀","☕","🍕","🌙","⭐","🎵","💋","🤗"]
PRO_EMOJI (126, 6 packs x 21, order = pack order love, faces, food, nature, fun, symbols) =
 ["💕","💞","💓","💗","💖","💘","💝","💟","❣️","💌","💑","💏","💍","💐","🌷","🌸","🌺","🌻","🦋","🕊️","💒",
  "😁","😆","😅","🤣","😉","😇","🙂","🙃","😋","😛","😜","😝","😏","🤐","🤔","😴","😔","😭","😳","🤠","😎",
  "🍰","🍮","🍫","🍬","🍭","🍩","🍪","🍓","🍒","🍑","🍉","🍦","🍜","🍣","🍔","🍟","🍿","🍵","🍷","🥂","🍾",
  "🌞","🌈","☁️","🌧️","❄️","⛄","🌊","🌴","🌵","🍁","🍂","🌼","🌛","🌟","💫","⚡","🌍","🐶","🐱","🐰","🐻",
  "🎉","🎊","🎈","🎀","🎶","🎸","🎮","🎬","📷","📚","✈️","🚗","🏖️","🏕️","⚽","🏀","🎯","🎨","🎲","🛍️","🎡",
  "💯","💢","💤","💦","💨","💥","✅","❌","❓","❗","🔔","🎗️","🏆","🥇","👑","💎","🔑","🗝️","⏰","📍","🎐"]
PRO_EMOJI_PACKS (UI labels, chunk PRO_EMOJI by 21) vi = ["Yêu thương","Biểu cảm","Đồ ăn","Thiên nhiên","Vui chơi","Biểu tượng"]
                                                    en = ["Love","Faces","Food","Nature","Fun","Symbols"]
```

In source code, write each list on ONE line: Kotlin `val X = listOf(...)`, JS `const X = Object.freeze([...])`, Swift
`static let x = [...]` (camelCase names: `freeColors`, `freeEmoji`, `proEmoji`, `freeBrushes`, `proBrushes`,
`freeWidths`, `freeFrames`, `proFrames`, `freeBackgrounds`, `proBackgrounds`). This keeps the parity regexes simple.
Emoji strings must be byte-identical: the VS16 (U+FE0F) in ❤️ ❣️ 🕊️ ☁️ 🌧️ ❄️ ✈️ 🏖️ 🏕️ 🛍️ 🎗️ 🗝️ is part of the value.

Policy rules (the same in all three languages):
- `isProElement(e)`:
  - stroke: `b !in FREE_BRUSHES || c !in FREE_COLORS || w !in FREE_WIDTHS`
  - text: `c !in FREE_COLORS`
  - icon: `k !in FREE_EMOJI`
- `isValidEmoji(k) = k in FREE_EMOJI || k in PRO_EMOJI`.
- `nearestFreeColor(hex)`: Euclidean RGB distance to FREE_COLORS. Invalid hex gives `#FFFFFF`.
- `nearestFreeWidth(w)`: nearest in FREE_WIDTHS; a tie goes to the lower value. So 1→2, 3→2, 5→4.
- `downgrade(e)`:
  - stroke: `b=pen`, `c=nearestFreeColor`, `w=nearestFreeWidth`
  - text: `c=nearestFreeColor`
  - icon with a non-free `k`: `null` (dropped)

Frame styles (drawn in code; `widthUnits` is in board units; `motif` is a glyph repeated along the border):

| id | pro | colors | widthUnits | dashed | doubleLine | cornerUnits | motif |
|---|---|---|---|---|---|---|---|
| chalk_classic | no | #8B5E3C,#C8A27A | 28 | no | no | 10 | – |
| none | no | – | 0 | no | no | 0 | – |
| hearts | yes | #FF5C8A | 18 | no | no | 16 | ♥ |
| polaroid | yes | #FFFFFF | 40 | no | no | 4 | – |
| gold_line | yes | #D4AF37 | 10 | no | yes | 6 | – |
| neon_pink | yes | #FF2E88 | 12 | no | no | 20 | – (glow) |
| lace | yes | #F8E1E7 | 20 | yes | no | 12 | – |
| stars | yes | #FFD166 | 16 | no | no | 12 | ★ |
| film | yes | #111111,#FFFFFF | 36 | yes | no | 0 | – |
| washi | yes | #B5EAD7,#FFDAC1 | 22 | yes | no | 0 | – |
| double_line | yes | #FFFFFF | 8 | no | yes | 8 | – |
| sunset | yes | #FF7E5F,#FEB47B | 24 | no | no | 14 | – (gradient) |

Background colors: black `#1B1B1B`, slate_green `#2F4F3A`, navy `#1B2A49`, plum `#3D1F3A`, kraft `#C9A27E`.

## 5. Tasks

Model routing (CLAUDE.md §3): **haiku (effort max)** for boilerplate, docs and simple wiring; **sonnet (effort high)**
for logic, codec, rules, sync, concurrency, security and Pro enforcement. Always pass `model` and `effort`.

Rules for every task:
- Logic tasks are TDD: write the named test first, run it RED, implement, run it GREEN.
- Every file stays ≤ 550 lines. The ratchet caps in AGENTS.md also apply.
- Never edit `Localization.kt`, `OnlineCoupleRepository.kt`, Room entities or schemas.
- **Gradle runs one at a time**, never in parallel, even across tasks in the same wave. Queue Gradle-using tasks.
  On Windows, launch Gradle through PowerShell `Start-Process` with file-redirected output and `WaitForExit` (do not
  pipe it). Node tests may run in parallel.
- Robolectric test method names stay under about 80 chars (Windows path limit).

### Tasks table

| id | files (owned, exact paths) | change | test or command | depends on | model |
|---|---|---|---|---|---|
| **W0** | | | | | |
| T00 | NEW docs/superpowers/reviews/2026-11-30-couple-board-baseline-status.txt | Record the dirty-tree baseline before any build task (§T00) | see §T00 | – | haiku |
| **W1** | | | | | |
| T01 | NEW shared/src/commonMain/kotlin/com/example/shared/board/BoardModels.kt; NEW shared/src/commonTest/kotlin/com/example/shared/board/BoardModelsTest.kt | Board data classes, JSON, ids (§T01) | `./gradlew :shared:testAndroidHostTest --tests "com.example.shared.board.*"` | – | sonnet |
| T02 | NEW shared/src/commonMain/kotlin/com/example/shared/board/StrokeCodec.kt; NEW shared/src/commonTest/kotlin/com/example/shared/board/StrokeCodecTest.kt | Quantize + RDP + zigzag-varint + base64 codec, golden vectors (§T02) | same as T01 | – | sonnet |
| T03 | firestore.rules; NEW scripts/rules-tests/board.rules.test.js; NEW firebase/functions/test/board/boardRules.test.js; .github/workflows/ci.yml | Rules for board (incl. element-id regex), boardKeepsakes, pushTokens + emulator test (incl. broad-grant mutation case) + static test + NEW CI job `firestore-rules` (§T03) | `cd firebase/functions && node --test test/board/boardRules.test.js`; `cd scripts && npm run test:rules`; `node scripts/qa/check-workflows.mjs` | – | sonnet |
| T04 | firebase/functions/src/config.js; firebase/functions/src/rateLimit.js; NEW firebase/functions/test/board/tryConsume.test.js | `board` config + `saveBoardKeepsake` rate limit + `rateLimit.tryConsume` (§T04) | `cd firebase/functions && node --test test/board/tryConsume.test.js` | – | sonnet |
| T05 | NEW firebase/functions/src/board/boardPolicy.js; NEW firebase/functions/test/board/boardPolicy.test.js | JS copy of allowlists + `isProElement` / `downgrade` / nearest helpers (§T05) | `cd firebase/functions && node --test test/board/boardPolicy.test.js` | – | sonnet |
| T06 | NEW app/src/main/res/font/dancing_script.ttf; docs/FONT_LICENSES_OFL.txt | Bundle Dancing Script (OFL) + license (§T06) | `./gradlew :app:mergeDebugResources` | – | haiku |
| T07 | gradle/libs.versions.toml; app/build.gradle.kts | Add `firebase-messaging` (BoM-managed) (§T07) | `./gradlew :app:compileDebugKotlin` | – | haiku |
| T08 | shared/src/commonMain/kotlin/com/example/shared/monetization/MonetizationPolicy.kt; shared/src/commonTest/kotlin/com/example/shared/monetization/MonetizationPolicyTest.kt; iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Models/SubscriptionModels.swift | Add `SacredZone.COUPLE_BOARD` / `.coupleBoard` (§T08) | `./gradlew :shared:testAndroidHostTest`; `node scripts/qa/run-all-gates.mjs` | – | haiku |
| T09 | NEW app/src/main/java/com/example/data/board/PushTokenRegistrar.kt; NEW app/src/test/java/com/example/data/board/PushTokenRegistrarTest.kt | Token doc id + payload, injectable writer (§T09) | `./gradlew :app:testDebugUnitTest --tests "com.example.data.board.PushTokenRegistrarTest"` | – | sonnet |
| **W2** | | | | | |
| T10 | NEW shared/src/commonMain/kotlin/com/example/shared/board/BoardPolicy.kt; NEW shared/src/commonTest/kotlin/com/example/shared/board/BoardPolicyTest.kt | Kotlin policy constants + rules + frame/background tables (§T10) | same as T01 | T01 | sonnet |
| T11 | NEW shared/src/commonMain/kotlin/com/example/shared/board/BoardDiff.kt; NEW shared/src/commonMain/kotlin/com/example/shared/board/BoardExpiry.kt; NEW shared/src/commonMain/kotlin/com/example/shared/board/BoardHitTest.kt; NEW shared/src/commonTest/kotlin/com/example/shared/board/BoardDiffTest.kt; NEW shared/src/commonTest/kotlin/com/example/shared/board/BoardExpiryTest.kt | diff/apply/rebase, expiry filter + expiredIds + nextExpiryMs, hit test (§T11) | same as T01 | T01, T02, T10 | sonnet |
| T12 | NEW firebase/functions/src/board/processBoardWrite.js; NEW firebase/functions/test/board/processBoardWrite.test.js | Pure trigger core: id check, canonical rebuild, Pro enforcement, expiry, whole-doc caps, push kind, all from the CURRENT doc (§T12) | `cd firebase/functions && node --test test/board/processBoardWrite.test.js` | T04, T05 | sonnet |
| T13 | NEW firebase/functions/src/board/boardMaintenance.js; NEW firebase/functions/test/board/boardMaintenance.test.js | Pure sweep patch, remove-user patch, keepsake builder, member helpers (§T13) | `cd firebase/functions && node --test test/board/boardMaintenance.test.js` | T04, T05, T12 | sonnet |
| T14 | NEW app/src/main/java/com/example/data/board/BoardFirestoreMapper.kt; NEW app/src/main/java/com/example/data/board/BoardWidgetCache.kt; NEW app/src/test/java/com/example/data/board/BoardFirestoreMapperTest.kt; NEW app/src/test/java/com/example/data/board/BoardWidgetCacheTest.kt | Firestore map <-> BoardDoc, patch -> merge payload; atomic widget cache file guarded by uid + generation (§T14) | `./gradlew :app:testDebugUnitTest --tests "com.example.data.board.*"` | T01 | sonnet |
| **W3** | | | | | |
| T15 | firebase/functions/index.js; firebase/functions/src/entitlement/gatePolicy.js; NEW firebase/functions/src/board/boardRuntime.js; NEW firebase/functions/test/board/boardRuntime.test.js; firebase/functions/test/helpers/fakeFirestore.js; NEW firebase/functions/test/helpers/fakeFirestore.board.test.js | Wire `onBoardWritten`, `sweepBoards`, `saveBoardKeepsake` (STORE_SECRETS bound); transactional sanitize/sweep with FieldPath args; push fan-out + prune + coalesce; gate entry; fake Firestore FieldPath/delete/transaction support (§T15) | `cd firebase/functions && npm test` | T12, T13 | sonnet |
| T16 | NEW firebase/functions/test/board/boardPolicyParity.test.js | JS vs Kotlin allowlist + limit parity (§T16) | `cd firebase/functions && node --test test/board/boardPolicyParity.test.js` | T05, T10 | sonnet |
| T17 | NEW iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Board/BoardModels.swift; NEW iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Board/StrokeCodec.swift; NEW iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Board/BoardPolicy.swift; NEW iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Board/BoardLogic.swift; NEW iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Board/BoardCGRenderer.swift; NEW iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Board/BoardWidgetStore.swift; NEW iosApp/Packages/InLoveIosCore/Tests/InLoveIosCoreTests/CoupleBoardTests.swift; NEW scripts/qa/test/boardIosParity.test.mjs | Pure-Swift port (incl. rebase, expiry timeline, CoreGraphics renderer, App Group JSON store) + swift tests + Swift/Kotlin parity test (§T17) | `node --test scripts/qa/test/boardIosParity.test.mjs`; macOS: `swift test --package-path iosApp/Packages/InLoveIosCore` (UNVERIFIED here) | T02, T10, T11 | sonnet |
| T18 | NEW app/src/main/java/com/example/data/board/CoupleBoardRepository.kt; NEW app/src/main/java/com/example/data/board/FirestoreCoupleBoardRepository.kt (holds `BoardFirestoreOps`); NEW app/src/main/java/com/example/di/BoardServiceLocator.kt; NEW app/src/test/java/com/example/data/board/FakeCoupleBoardRepository.kt; NEW app/src/test/java/com/example/data/board/CoupleBoardRepositoryTest.kt | Repository interface + Firestore impl over a function-typed ops boundary + DI object + test fake + concrete repository test (§T18) | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "com.example.data.board.*"` | T09, T14 | sonnet |
| T19 | NEW app/src/main/java/com/example/widget/BoardBitmapRenderer.kt; NEW app/src/test/java/com/example/widget/BoardBitmapRendererTest.kt | Canvas renderer shared by widget and editor (§T19) | `./gradlew :app:testDebugUnitTest --tests "com.example.widget.BoardBitmapRendererTest"` | T06, T10, T11 | sonnet |
| **W4** | | | | | |
| T20 | NEW app/src/main/java/com/example/widget/CoupleBoardWidgetProvider.kt; NEW app/src/main/res/layout/widget_couple_board.xml; NEW app/src/main/res/xml/couple_board_widget_info.xml; app/src/main/AndroidManifest.xml; app/src/main/res/values/strings.xml; app/src/main/res/values-vi/strings.xml; app/src/main/java/com/example/di/BoardServiceLocator.kt; NEW app/src/test/java/com/example/widget/CoupleBoardWidgetProviderTest.kt | Widget: bitmap, 3 reaction buttons (goAsync), tap -> board, expiry alarm at the next expiry (§T20) | `./gradlew :app:testDebugUnitTest --tests "com.example.widget.*"` then `./gradlew :app:lintDebug` | T18, T19 | sonnet |
| T21 | NEW app/src/main/java/com/example/ui/viewmodel/CoupleBoardViewModel.kt; NEW app/src/test/java/com/example/ui/viewmodel/CoupleBoardViewModelTest.kt | Draft, undo/redo with history rebase, send (deletes expired stored ids), expiry ticker, react, keepsake, Pro-lock events (§T21) | `./gradlew :app:testDebugUnitTest --tests "com.example.ui.viewmodel.CoupleBoardViewModelTest"` | T11, T18 | sonnet |
| T22 | NEW iosApp/InLoveIos/Board/CoupleBoardView.swift; NEW iosApp/InLoveIos/Board/CoupleBoardViewModel.swift; NEW iosApp/InLoveIos/Board/BoardFirestoreService.swift; NEW iosApp/InLoveIos/Board/BoardPushRegistrar.swift; iosApp/InLoveIos/Info.plist; iosApp/InLoveIos/InLoveIos.entitlements; iosApp/InLoveIos/en.lproj/Localizable.strings; iosApp/InLoveIos/vi.lproj/Localizable.strings; NEW iosApp/InLoveIos/Resources/DancingScript.ttf (folder per project.yml) | iOS board screen (Canvas + BoardCGRenderer), Firestore service, push, keepsake callable, frame/background pickers, undo/redo, widget JSON write (all UNVERIFIED) (§T22) | `node scripts/qa/run-all-gates.mjs` (ARCH-05 + 550 lines); Xcode build is an owner step | T17 | sonnet |
| T23 | NEW iosApp/InLoveWidget/InLoveBoardWidget.swift; iosApp/InLoveWidget/InLoveWidget.swift | `InLoveBoardWidget` kind (vector draw, one timeline entry per expiry) + `@main WidgetBundle` (§T23) | `node scripts/qa/run-all-gates.mjs`; Xcode build is an owner step | T17 | sonnet |
| T30 | firebase/functions/src/accountDeletion.js; firebase/functions/test/accountDeletion.test.js | Account deletion removes the user's push tokens, own board elements + reaction, and keepsakes they saved; partner content stays (§T30) | `cd firebase/functions && npm test` | T13, T15 | sonnet |
| **W5** | | | | | |
| T24 | NEW app/src/main/java/com/example/ui/screens/board/BoardStrings.kt; NEW app/src/main/java/com/example/ui/screens/board/CoupleBoardScreen.kt; NEW app/src/main/java/com/example/ui/screens/board/BoardToolbar.kt; NEW app/src/main/java/com/example/ui/screens/board/CoupleBoardHost.kt; NEW app/src/main/java/com/example/ui/screens/board/HomeCoupleBoardCard.kt; NEW app/src/test/java/com/example/ui/screens/board/CoupleBoardScreenTest.kt | Editor UI, toolbar, Pro locks -> paywall, sacred zone, Home card (§T24) | `./gradlew :app:testDebugUnitTest --tests "com.example.ui.screens.board.*"` then `./gradlew :app:lintDebug` | T19, T21 | sonnet |
| T25 | NEW app/src/main/java/com/example/push/InLoveMessagingService.kt; NEW app/src/main/java/com/example/push/BoardPushHandler.kt; app/src/main/AndroidManifest.xml; NEW app/src/test/java/com/example/push/BoardPushHandlerTest.kt | FCM service + testable handler (generation-guarded fetch, Denied clears) + "couple_board" channel (§T25) | `./gradlew :app:testDebugUnitTest --tests "com.example.push.*"` then `./gradlew :app:lintDebug` | T07, T18, T20 | sonnet |
| T26 | iosApp/InLoveIos/AppEnvironment.swift; iosApp/InLoveIos/InLoveIosApp.swift; iosApp/InLoveIos/Views/LoveHomeView.swift | iOS deep link `inlove://board`, sheet, AppDelegate adaptor, Home entry (§T26) | `node scripts/qa/run-all-gates.mjs` | T22, T23 | haiku |
| T27 | AGENTS.md | Document the board module (§T27) | `node scripts/qa/run-all-gates.mjs` | T15, T17, T18 | haiku |
| **W6** | | | | | |
| T28 | app/src/main/java/com/example/MainActivity.kt; app/src/main/java/com/example/ui/screens/LoveHomeScreen.kt; app/src/main/java/com/example/InLoveApplication.kt; NEW app/src/main/java/com/example/data/board/BoardAuthSync.kt; NEW app/src/test/java/com/example/data/board/BoardAuthSyncTest.kt | Wire host, Home slot, deep link, auth-driven token sync (initial signed-in register, uid change, relationship change) (§T28) | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "com.example.ui.screens.*" --tests "com.example.data.board.BoardAuthSyncTest"` | T07, T09, T24, T25 | sonnet |
| **W7** | | | | | |
| T29 | docs/superpowers/plans/2026-11-30-couple-board.md (execution log only) | Final verification on the closed tree (§T29) | see §T29 | all | sonnet |

31 tasks in 8 waves (W0..W7). T00 and T30 are new in r2 (T30 is listed at the end of W4); numbers were not reshuffled so
Codex round-1 references stay valid. Waves W1..W5 contain parallel tasks with exclusive file ownership, rechecked
for r2: `AndroidManifest.xml` (T20 W4, T25 W5) and `BoardServiceLocator.kt` (T18 W3, T20 W4) are each touched in
two different waves, never in the same one; `fakeFirestore.js` (T15), `.github/workflows/ci.yml` (T03),
`accountDeletion.js` (T30), `MonetizationPolicyTest.kt` (T08) and `BoardAuthSync.kt` (T28) have one owner each.

### Task details

**T00 — dirty-tree baseline (W0, before any build task).** The tree is already dirty (many uncommitted files from
earlier plans), so `git status` alone cannot show what this plan touched. Write a small node script in the scratchpad
(not committed) that writes to `docs/superpowers/reviews/2026-11-30-couple-board-baseline-status.txt`:
1. the full output of `git status --porcelain=v1 --untracked-files=all`;
2. one line `<git hash-object path> <path>` for every modified or untracked path in that output (skip deleted paths,
   write `DELETED <path>` instead).
T29 step 7 re-runs the same script into a scratch file and diffs it against this baseline. Write no product file.

**T01 — BoardModels.kt (TDD).** Package `com.example.shared.board`, using `kotlinx.serialization`.
- `@Serializable data class BoardElement(val t: String, val by: String, val at: Long, val z: Int = 0, val c: String? = null, val w: Int? = null, val b: String? = null, val p: String? = null, val s: String? = null, val x: Int? = null, val y: Int? = null, val size: Int? = null, val f: String? = null, val k: String? = null, val r: Int? = null)`.
  - Stroke uses c/w/b/p, text uses s/x/y/size/c/f, icon uses k/x/y/size/r (C5).
- `object BoardElementType { const val STROKE = "stroke"; const val TEXT = "text"; const val ICON = "icon" }`.
- `@Serializable data class BoardReaction(val e: String, val at: Long)`.
- `@Serializable data class BoardDoc(val schema: Int = 1, val rev: Long = 0, val updatedBy: String = "", val updatedAtMs: Long = 0, val frameId: String = "chalk_classic", val background: String = "black", val elements: Map<String, BoardElement> = emptyMap(), val reactions: Map<String, BoardReaction> = emptyMap())`.
- `data class BoardPatch(val set: Map<String, BoardElement> = emptyMap(), val delete: Set<String> = emptySet(), val frameId: String? = null, val background: String? = null) { val isEmpty get() = … }`.
- `object BoardJson { encode(doc): String; decode(json): BoardDoc? }`.
  - Uses `Json { ignoreUnknownKeys = true; explicitNulls = false }`.
  - `decode` returns null on any exception.
- `object BoardIds { fun newId(random: Random = Random.Default): String }`: 12 chars from `[A-Za-z0-9]`.

Tests:
- JSON round-trip of one element of each type.
- A null field is omitted in the output.
- Unknown keys are ignored.
- Garbage input decodes to null.
- `newId` has length 12, matches the charset, and two ids from a seeded `Random(1)` differ.

No interface, so no fake (A26).

**T02 — StrokeCodec.kt (TDD).**

API:
- `data class QPoint(val x: Int, val y: Int)`
- `object StrokeCodec`:
  - `fun quantize(v: Float, extent: Float): Int` = `round(v / extent * 1023)` clamped to 0..1023. Returns 0 if
    extent ≤ 0.
  - `fun simplify(points: List<QPoint>, epsilon: Double): List<QPoint>`: iterative RDP (no recursion; use an explicit
    stack). Always keeps the first and last points. Returns the input unchanged when size < 3.
  - `fun encode(points: List<QPoint>, epsilon: Double = 2.0): String`
  - `fun decode(p: String): List<QPoint>`

Encode steps:
1. Clamp every point to 0..1023.
2. Drop consecutive duplicates.
3. `simplify`.
4. Write the bytes: `varint(count)`, then `zigzagVarint(x0)`, `zigzagVarint(y0)`, then for each next point
   `zigzagVarint(dx)`, `zigzagVarint(dy)`. Zigzag is `(n shl 1) xor (n shr 31)`. Varint is 7 bits per byte, LSB
   first, high bit = continue.
5. Base64 standard with padding (`kotlin.io.encoding.Base64.Default`, A31).
6. If the result is longer than 8192 chars: double epsilon and retry up to 6 times. If it is still too long, keep
   every 2nd interior point until it fits.

`decode` returns an empty list on any malformed input (bad base64, truncated varint, count mismatch). It never throws.

Golden vectors (the same strings appear in the Swift test, checked by T17's parity test):
- `[(0,0),(10,0),(10,10)]`, eps 0 → `"AwAAFAAAFA=="`
- `[(1023,1023),(1000,1023)]`, eps 0 → `"Av4P/g8tAA=="`
- `[]` → `"AA=="`

Also test:
- decode(encode(x)) == simplified x for a 500-point random walk (seeded).
- A straight 100-point line simplifies to 2 points.
- `decode("!!!")` and `decode("")` return empty.
- A 20 000-point stroke encodes to ≤ 8192 chars.

**T03 — Rules (TDD with the emulator test first).** Add to firestore.rules after the `privateDossier` block (top-level
full-path matches, reusing `isAuthenticated`, `isOwner` and `isActiveRelMember`):
```
function validBoard() {
  let d = request.resource.data;
  let ks = d.get('elements', {}).keys();
  return d.keys().hasOnly(['schema','rev','updatedBy','updatedAt','frameId','background','elements','reactions'])
    && d.schema == 1 && d.updatedBy == request.auth.uid && d.updatedAt == request.time
    && d.get('rev', 0) is int
    && d.get('elements', {}) is map && d.get('elements', {}).size() <= 300
    && (ks.size() == 0 || ks.join(',').matches('[A-Za-z0-9_-]{1,24}(,[A-Za-z0-9_-]{1,24})*'))
    && d.get('reactions', {}) is map && d.get('reactions', {}).size() <= 2
    && d.get('frameId', 'chalk_classic') is string && d.get('frameId', 'chalk_classic').size() <= 32
    && d.get('background', 'black') is string && d.get('background', 'black').size() <= 32;
}
match /relationships/{relId}/board/{docId} {
  allow get: if docId == 'current' && isActiveRelMember(relId);
  allow list: if false;
  allow create: if docId == 'current' && isActiveRelMember(relId) && validBoard()
    && request.resource.data.get('reactions', {}).keys().hasOnly([request.auth.uid]);
  allow update: if docId == 'current' && isActiveRelMember(relId) && validBoard()
    && request.resource.data.get('reactions', {}).diff(resource.data.get('reactions', {})).affectedKeys().hasOnly([request.auth.uid]);
  allow delete: if false;
}
match /relationships/{relId}/boardKeepsakes/{keepsakeId} {
  allow get, list: if isActiveRelMember(relId);
  allow write: if false;
}
match /users/{userId}/pushTokens/{tokenId} {
  allow get, list, delete: if isOwner(userId);
  allow create, update: if isOwner(userId)
    && request.resource.data.keys().hasOnly(['token','platform','updatedAt'])
    && request.resource.data.keys().hasAll(['token','platform','updatedAt'])
    && request.resource.data.token is string && request.resource.data.token.size() > 0
    && request.resource.data.token.size() <= 4096
    && request.resource.data.platform in ['android','ios']
    && request.resource.data.updatedAt == request.time;
}
```
First check that no existing recursive match (`{document=**}`) under `users/` or `relationships/` grants broader
access. Add a Vietnamese comment in the file's style explaining that the function enforces Pro, size and expiry, and
the rules only cap shape.

`scripts/rules-tests/board.rules.test.js`: copy the setup of an existing `*.rules.test.js` (seedRel, `RULES_PATH`).
Cases:
1. Member creates `current` with `{schema:1, updatedBy:self, updatedAt:serverTimestamp(), elements:{a:{t:'text',…}}}`: allowed.
2. Same with `docId 'x'`: denied.
3. Non-member get/set: denied.
4. `updatedBy` = partner: denied.
5. Extra key `foo`: denied.
6. 301 elements: denied.
7. Set own `reactions.<self>`: allowed. Set `reactions.<partner>`: denied.
8. Delete: denied.
9. List on the `board` collection: denied.
10. TERMINATED relationship: get denied.
11. Keepsake get by member: allowed. Write by member: denied. Get by non-member: denied.
12. pushTokens:
    - The owner sets a valid doc: allowed.
    - `platform:'web'`: denied.
    - Another user's get: denied.
    - A missing key: denied.
13. A merge-style update (set with merge of `elements.b` + `updatedBy` + `updatedAt` + `rev` increment) on an existing
    doc: allowed.
14. Element id check (A37): id `a.b` (set via `FieldPath('elements','a.b')`) denied; id of 25 chars denied; id
    `Ab_9-x` allowed. Firestore rules have no loops, so the check joins the keys with `,` (an id cannot contain `,`)
    and matches the whole string. If `List.join` is rejected by the emulator (A37 fails), drop the line, record it in
    the log, and rely on the T12 sanitizer deleting bad ids; case 14 then asserts the sanitizer path in T12 instead.
15. Broad-grant mutation: write a scratch copy of the rules with `match /{document=**} { allow read, write: if true; }`
    appended inside `match /databases/{database}/documents`, load it in a second test env (second projectId), and
    assert the non-member get of case 3 now SUCCEEDS. This proves the denial cases actually detect a broad grant.

`firebase/functions/test/board/boardRules.test.js` (static fallback so `run-all-gates` covers it; copy the read
pattern of `test/privateDossierRules.test.js`). It asserts that the rules text contains (and that the text has no
`allow read, write: if true` anywhere):
- `[A-Za-z0-9_-]{1,24}(,[A-Za-z0-9_-]{1,24})*` (the element id check)
- `match /relationships/{relId}/board/{docId}`
- `docId == 'current'`
- `elements', {}).size() <= 300`
- `affectedKeys().hasOnly([request.auth.uid])`
- in the board block, `allow delete: if false`
- the boardKeepsakes block with `allow write: if false`
- the pushTokens block with `platform in ['android','ios']`

If the emulator cannot start on this host (A7), record "rules emulator NOT RUN: <error>" in the log. The static test
must still pass.

CI job (so the emulator suite runs behaviourally even when the host cannot): add a job `firestore-rules` to
`.github/workflows/ci.yml`, next to `qa-gates`, copying its pinned actions:
```yaml
  firestore-rules:
    runs-on: ubuntu-24.04
    timeout-minutes: 15
    steps:
      - uses: actions/checkout@v4.2.2
      - uses: actions/setup-node@v4.2.0
        with: { node-version: '22', cache: npm, cache-dependency-path: scripts/package-lock.json }
      - uses: actions/setup-java@v4.7.0
        with: { distribution: temurin, java-version: '21' }
      - run: npm ci --prefix scripts
      - run: npm run test:rules
        working-directory: scripts
```
No `secrets.` (the workflow runs on pull_request). If the CLI needs a project in CI, change the run line to
`npx firebase emulators:exec --project demo-inlove --only firestore "mocha rules-tests/**/*.test.js --timeout 20000"`
(a `demo-` project needs no login). Run `node scripts/qa/check-workflows.mjs` after the edit; it must pass. The
local "NOT RUN" stays reportable, but §10 forbids deploying the rules until this job is green on the branch.

**T04 — config + tryConsume (TDD).**

In `src/config.js`:
- Add `saveBoardKeepsake: Object.freeze({ max: 20, windowMs: 3600000 })` to rateLimits.
- Add an exported `board: Object.freeze({ maxElements: 300, maxDocBytes: 300000, ttlMs: 86400000, futureSkewMs: 300000, pushCoalesceMs: 15000 })`, following the file's export style.

In `src/rateLimit.js`, add `async function tryConsume({ db, key, max, windowMs, nowMs })`:
- Same fixed-window transaction as `enforce`.
- Doc id `rl_${key}_${Math.floor(nowMs / windowMs)}` in the same collection `enforce` uses.
- Returns `true` when consumed and `false` when the window is full. It never throws for "full".
- Export it next to `enforce`.

Test with `test/helpers/fakeFirestore.js` (as the existing rateLimit tests do):
- First call true, second false within the window.
- True again in the next window.
- Keys are independent.

**T05 — boardPolicy.js (TDD).** CommonJS module exporting:
- The §4 constants (one-line `Object.freeze([...])` each).
- `isProElement(e)`, `isValidEmoji(k)`, `nearestFreeColor(hex)`, `nearestFreeWidth(w)`, `downgrade(e)` (returns a new
  object or `null`), `isProFrame(id)`, `isProBackground(id)`, `isKnownFrame(id)`, `isKnownBackground(id)`.

Tests cover each rule in §4, including:
- The tie case `nearestFreeWidth(3) === 2`.
- An invalid hex gives `#FFFFFF`.
- `downgrade` of a Pro icon is `null`.
- The free and pro emoji sets do not overlap, with counts 24 and 126.

**T06 — font.**
1. Download `https://github.com/google/fonts/raw/main/ofl/dancingscript/DancingScript%5Bwght%5D.ttf` (and `OFL.txt`)
   into a new empty scratch dir.
2. Check the size (> 50 KB) and the first bytes (`00 01 00 00` TrueType).
3. Copy it to `app/src/main/res/font/dancing_script.ttf`. Android resource names allow only `[a-z0-9_]`.
4. Append the Dancing Script copyright line + "SIL Open Font License 1.1" entry to `docs/FONT_LICENSES_OFL.txt` in
   the file's existing format.

If only a static `DancingScript-Regular.ttf` exists, use that and record it. Vietnamese glyph coverage is checked
visually in T19's test render ("Yêu em nhiều lắm ạ"). If glyphs are missing, report it in the log; do not swap fonts
silently.

**T07 — messaging dependency.**
- Add `firebase-messaging = { group = "com.google.firebase", name = "firebase-messaging" }` next to the other Firebase
  libs (no version; the BoM manages it).
- Add `implementation(libs.firebase.messaging)` next to the Firebase impls in `app/build.gradle.kts`.
- Do not touch anything else.

**T08 — SacredZone.**
- Add `COUPLE_BOARD` as the last entry of `SacredZone` (MonetizationPolicy.kt).
- Add `case coupleBoard = "COUPLE_BOARD"` to the Swift enum.
- r2: the planner already grepped. There is no exhaustive `when` / `switch` over `SacredZone` anywhere;
  `MonetizationPolicyTest.kt:46` loops over `SacredZone.entries` and the Swift
  `MonetizationAndWidgetTests.swift:46` loops over `allCases`, so both cover the new case with no edit to the Swift
  test. The owned files are exactly the three in the table. If the build or a re-grep shows any other file needs the
  case, stop and report; do not edit it.
- `AdPlacementPolicy` must already block ads in every sacred zone. Add one explicit assertion in
  `MonetizationPolicyTest.kt` (`COUPLE_BOARD` → no ad).

**T09 — PushTokenRegistrar (TDD).**
- `class PushTokenRegistrar(private val write: suspend (uid: String, docId: String, data: Map<String, Any>) -> Unit, private val serverTimestamp: () -> Any)`.
- `companion object { fun docId(token: String): String }` = SHA-256 hex (lowercase) of the UTF-8 token, first 32
  chars (`java.security.MessageDigest`).
- `suspend fun register(uid: String, token: String)`:
  - Ignores a blank uid or token.
  - Otherwise calls `write(uid, docId(token), mapOf("token" to token, "platform" to "android", "updatedAt" to serverTimestamp()))`.

Tests:
- docId is deterministic, 32 hex chars, and differs for different tokens.
- The payload keys are exactly `token`, `platform`, `updatedAt`.
- A blank input does not write.

**T10 — BoardPolicy.kt (TDD).**
- `object BoardPolicy` with the §4 constants (UPPER_SNAKE names, one line each) and the §4 rule functions with the
  same names as JS (T05).
- `data class BoardFrameStyle(val id: String, val pro: Boolean, val colors: List<String>, val widthUnits: Int, val dashed: Boolean, val doubleLine: Boolean, val cornerUnits: Int, val motif: String?)`.
- `val FRAME_STYLES: Map<String, BoardFrameStyle>` from the §4 table.
- `val BACKGROUND_COLORS: Map<String, String>`.
- `fun frameStyle(id) = FRAME_STYLES[id] ?: FRAME_STYLES.getValue(DEFAULT_FRAME)`, and the same for backgrounds.
- `fun strokeWidthUnits(w: Int)`, `textSizeUnits(size)`, `iconSizeUnits(size)`, each clamped to 1..5.

Tests mirror T05's cases, plus: every FREE/PRO frame has a style, and every background has a color.

**T11 — BoardDiff / BoardExpiry / BoardHitTest (TDD).**
- `object BoardDiff`:
  - `fun diff(base: BoardDoc?, draft: BoardDoc): BoardPatch`:
    - `set` = draft elements that are absent or different in base.
    - `delete` = base ids absent in draft.
    - `frameId` / `background` are set only when they differ.
  - `fun apply(base: BoardDoc?, patch: BoardPatch): BoardDoc` (null base = `BoardDoc()`).
  - `fun rebase(oldBase: BoardDoc?, newBase: BoardDoc?, doc: BoardDoc): BoardDoc` = `apply(newBase, diff(oldBase, doc))`.
    Used for the draft AND every undo/redo snapshot (T21, T22).
  - `fun nextZ(doc: BoardDoc): Int` = max z + 1, or 0 when empty.
- `object BoardExpiry`:
  - `fun visible(doc: BoardDoc, nowMs: Long, ttlMs: Long = BoardPolicy.TTL_MS): BoardDoc` keeps elements and
    reactions with `at > nowMs - ttlMs`.
  - `fun expiredIds(doc: BoardDoc, nowMs: Long, ttlMs: Long = BoardPolicy.TTL_MS): Set<String>`: element ids with
    `at <= nowMs - ttlMs`.
  - `fun nextExpiryMs(doc: BoardDoc, nowMs: Long, ttlMs: Long = BoardPolicy.TTL_MS): Long?`: the smallest
    `at + ttlMs` that is `> nowMs`, over elements and reactions; null when none.
  - `fun ordered(doc): List<Pair<String, BoardElement>>` sorts by z, then at, then id. This is the draw order.
- `object BoardHitTest`:
  - `fun hit(doc: BoardDoc, x: Int, y: Int, radius: Int = 24): String?` returns the topmost element (reverse draw
    order) whose shape is within `radius`:
    - stroke: the distance from the point to any decoded segment ≤ radius + width units / 2
    - text: box centred on x,y, width = `s.length * textSizeUnits * 0.55`, height = `textSizeUnits`
    - icon: square of `iconSizeUnits`

Tests:
- The rebase property: `rebase(oldBase, newBase, draft)` keeps the partner's new element and my unsent element.
- A delete of an id the partner already deleted is harmless.
- Expiry boundary (exactly ttl is gone).
- `expiredIds` returns exactly the ids at/over the boundary; `nextExpiryMs` picks the earliest future expiry across
  elements and reactions and returns null for an empty or fully expired doc.
- Hit picks the top z.
- A miss returns null.

**T12 — processBoardWrite.js (TDD).** Exports `DELETE = Symbol('board.delete')`, `ID_RE = /^[A-Za-z0-9_-]{1,24}$/`
and `processBoardWrite({ before, after, current, senderIsPro, nowMs, limits })` → `{ patch, pushKind }`.
- `patch` is an array `[{ path: ['elements', id] | ['reactions', uid] | ['frameId'] | ['background'], value }]`
  where `value` is a plain value or `DELETE`. Path segments are never joined with `.` (T15 turns them into
  `FieldPath` args), so an id with `.` can never address a nested field.
- `pushKind` is `'board' | 'reaction' | null`.
- `before` / `after` are the event's plain board objects (`before` may be null). `current` is the doc re-read inside
  the T15 transaction (null = deleted → return an empty patch, null push). The sender is `after.updatedBy`.
- The patch is computed against `current`, never against `after`, so a stale delivery cannot overwrite a newer edit
  and a re-run is idempotent.

Steps:
1. `changedIds` = element ids whose stable stringify (sorted keys) differs between `before` and `after`.
2. For each changed id: skip it if `current.elements[id]` is missing or its stable stringify differs from
   `after.elements[id]` (a newer write owns it; its own trigger will sanitize it).
3. Otherwise rebuild the element canonically from `current.elements[id]` (unknown fields are dropped):
   - Allowed fields: common `t, by, at, z`; stroke `c, w, b, p`; text `s, x, y, size, c, f`; icon `k, x, y, size, r`.
   - Unknown `t` → DELETE.
   - Numbers: `Math.round`, then clamp (x, y 0..1023; size, w 1..5; r -180..180; z 0..100000). A non-number takes
     the default: size 3, w 2, r 0, z 0.
   - Strings: invalid color → `#FFFFFF`; `f` not in FONTS → `hand`; `b` not in brushes → `pen`; text `s` truncated
     to `MAX_TEXT`.
   - Required: stroke `p` (non-empty string, ≤ `MAX_STROKE_B64`); text `s` (non-empty string), `x`, `y`; icon `k`
     (`isValidEmoji`), `x`, `y`. Missing or invalid → DELETE.
   - `by`: new id (absent in `before`) → sender; existing id → `before.elements[id].by`.
   - `at`: existing id → `before.elements[id].at` (an edit never renews the 24 h clock); new id → the value if it is
     a safe integer `<= nowMs + futureSkewMs`, else `nowMs`.
4. Pro enforcement (only when `!senderIsPro`), on the rebuilt element:
   - New element: if `isProElement`, downgrade it (null → DELETE).
   - Existing element: compare the Pro attributes `b,c,w,k` before vs rebuilt. Unchanged → allowed (geometry-only
     edits of a partner's Pro element). Changed and `isProElement` → downgrade.
   - `frameId` / `background`: only when `current` equals `after` for that field. Changed to a Pro or unknown value →
     `chalk_classic` / `black`. Unknown values are reset for everyone.
5. Sender's reaction (only when `current.reactions[sender]` equals `after.reactions[sender]`): rebuild as `{e, at}`;
   invalid `e` → DELETE; `at` not a safe integer or `> nowMs + futureSkewMs` → `nowMs`; extra fields dropped.
6. Whole current doc: every element id failing `ID_RE` → DELETE; every element or reaction with
   `at <= nowMs - ttlMs` → DELETE.
7. Caps on the board as it will be after the patch: while element count > `maxElements` or
   `Buffer.byteLength(JSON.stringify(boardAfterPatch))` > `maxDocBytes` (the whole board, not only elements), DELETE
   the oldest element by `at`.
8. Emit only the entries whose value differs from `current` (a DELETE of a missing path is not emitted).
9. `pushKind` from the event view: `'board'` if any changed element, frame or background from the sender survived in
   the patched current doc; else `'reaction'` if `reactions.<sender>` changed to a valid value; else `null`.

Tests (≥ 20):
- A free sender's neon stroke is downgraded to pen with the nearest color.
- A Pro sender is untouched.
- A free sender moving a partner's Pro stroke (x/y or p only) is untouched.
- A free sender changing a partner's Pro stroke color is downgraded.
- A Pro emoji from a free sender is DELETE.
- An invalid emoji is DELETE.
- A forged `by` is restored.
- A future `at` is clamped.
- An expired element is DELETE.
- 301 elements → the oldest is DELETE.
- A Pro frame from a free sender is reset.
- Reaction-only → pushKind `'reaction'`.
- No changes → empty patch, null push.
- Malformed values (string x, NaN size, object `c`) take defaults or DELETE as listed.
- Extra fields (`foo`, `html`) are stripped from an element.
- An oversized or extra-field reaction is rebuilt as `{e, at}`.
- An edit of an existing element keeps the original `at` (no renewal).
- A future reaction `at` is clamped to `nowMs`.
- An id `a.b` (and a 25-char id) in current is DELETE, and the patch path is `['elements', 'a.b']`.
- Newer-edit skip: `current.elements[id]` differs from `after` → no entry for that id.
- `current` null → empty patch.
- Idempotent: running again with `current` = the patched doc yields an empty patch (duplicate delivery).
- Whole-doc size: a board under the element-bytes cap but over `maxDocBytes` because of frame/reactions trims oldest.

**T13 — boardMaintenance.js (TDD).**
- `memberUids(relData)`: the unique non-empty values of partnerAId/partnerBId/user1/user2/user1Uid/user2Uid.
- `isActiveMember(relData, uid)`: status `'ACTIVE'` && uid in memberUids.
- `sweepPatch(board, nowMs, ttlMs)`: same array format as T12; DELETE (import `DELETE` and `ID_RE` from
  processBoardWrite) for every expired `['elements', id]` and `['reactions', uid]`, and every id failing `ID_RE`.
- `removeUserPatch(board, uid)`: DELETE for every element with `by === uid` and for `['reactions', uid]` when present
  (used by account deletion, T30).
- `buildKeepsake(board, { uid, nowMs, ttlMs })` returns
  `{ schema: 1, frameId, background, elements: <visible only>, reactions: <visible only>, savedBy: uid }`.
  It returns `null` when there are no visible elements.

Tests for each function, including the expiry boundary and duplicate uids across the legacy fields.

**T14 — mapper + widget cache (TDD, JVM/Robolectric).**

`BoardFirestoreMapper` (pure; no Firestore runtime calls):
- `fun fromData(data: Map<String, Any?>?): BoardDoc?`
  - Numbers can come as Long or Double.
  - `updatedAt` can be `com.google.firebase.Timestamp`, `java.util.Date` or null → ms.
  - Malformed elements are skipped, not thrown.
- `fun elementToMap(e: BoardElement): Map<String, Any>` omits nulls.
- `fun setPayload(uid: String, patch: BoardPatch, delete: Any, serverTimestamp: Any, increment: Any): Pair<Map<String, Any>, List<List<String>>>`
  returns the nested payload and the list of field-path segment lists:
  - `["schema"]`, `["updatedBy"]`, `["updatedAt"]`, `["rev"]`
  - `["elements", id]` for each set/delete
  - `["frameId"]` / `["background"]` when present
- `fun reactionPayload(uid, emoji: String?, nowMs, delete, serverTimestamp)` does the same for `["reactions", uid]`.

`BoardWidgetCache(dir: File, currentUid: () -> String?)` (one instance per process, memoized in T18's locator):
- The file is `dir/board/widget_board.json`, holding `{"relId":…, "uid":…, "board": <BoardJson>}`.
- `generation(): Long`: an in-memory counter, bumped by every `clear`.
- `@Synchronized fun writeIfCurrent(gen: Long, relId: String, uid: String, doc: BoardDoc): Boolean`: writes (via
  `android.util.AtomicFile`) only when `gen == generation()` and `currentUid() == uid`; returns whether it wrote.
  Every writer captures `generation()` before its async fetch/listen and passes it here, so a result that arrives
  after sign-out, unpair or account switch cannot repopulate the cache.
- `read(): Cached?` returns null on missing, corrupt, or `cached.uid != currentUid()`.
- `@Synchronized fun clear(onlyRelId: String? = null)`: bumps the generation; deletes the file always when
  `onlyRelId` is null, else only when the cached relId equals it.

Tests:
- Round-trips.
- A Double coordinate maps to Int.
- A Timestamp maps to ms.
- The payload paths for set+delete+frame.
- A corrupt cache file reads as null.
- A write with a stale generation (captured before `clear`) returns false and leaves no file.
- A cached uid different from `currentUid()` reads as null.
- `clear("r1")` keeps a cache for `r2` but still bumps the generation; `clear()` always deletes.

**T15 — functions wiring (TDD for boardRuntime.js).** First read `gatePolicy.js`, `requireEntitlement.js`,
`entitlement/runtime.js` and the existing `sweepMediaAssets` / trigger options in `index.js`.

`src/board/boardRuntime.js` exports:
- `toAdminUpdateArgs(patch, FieldPath, FieldValue)` → the alternating varargs array for `update`:
  `[new FieldPath(...path), value === DELETE ? FieldValue.delete() : value, …, 'updatedBy', 'server', 'updatedAt',
  FieldValue.serverTimestamp()]`. Never a dotted string path (an id is data, not a path).
- `async handleBoardWrite({ db, FieldPath, FieldValue, relId, before, after, senderIsPro, nowMs, limits })`:
  `ref = db.doc('relationships/'+relId+'/board/current')`; inside `db.runTransaction(async tx => …)`:
  `snap = await tx.get(ref)`; `current = snap.exists ? snap.data() : null`; run `processBoardWrite` with `current`;
  `tx.update(ref, ...toAdminUpdateArgs(patch, FieldPath, FieldValue))` only when the patch is non-empty. Returns
  `{ pushKind }`. Firestore retries the callback on contention, so the patch is always recomputed from the doc that
  commits.
- `async sweepDoc({ db, FieldPath, FieldValue, ref, nowMs, ttlMs })`: one transaction per doc, `sweepPatch` on the
  re-read doc, update only when non-empty.
- `async removeUserContent({ db, FieldPath, FieldValue, ref, uid })`: one transaction, `removeUserPatch` on the
  re-read doc; no-op when the doc is missing.
- `async isProUser(uid, evaluate)`:
  - `evaluate` runs the server-side `vip` gate evaluation (the same path `gateFor('saveBoardKeepsake', uid)` uses).
  - Resolve → true. HttpsError `permission-denied` → false. Anything else → rethrow.
- `async sendBoardPush({ relId, relData, senderUid, kind, rev, nowMs, coalesceMs, listTokens, deleteToken, tryConsume, sendEach })`:
  1. Targets = `memberUids(relData)` minus the sender.
  2. Tokens = `await listTokens(uid)` → `[{docId, token, platform}]` (max 10 per uid).
  3. `visible = await tryConsume('board_push_' + relId)`.
  4. Data = `{type:'board', relId, rev:String(rev), kind, silent: visible ? '0' : '1'}`.
  5. Android message: `{token, data, android:{priority:'high', collapseKey:'board_'+relId}}`.
  6. iOS message when visible: `{token, data, apns:{headers:{'apns-priority':'10','apns-push-type':'alert','apns-collapse-id':'board_'+relId}, payload:{aps:{alert:{'loc-key': kind === 'reaction' ? 'BOARD_REACTION_PUSH' : 'BOARD_PUSH_BODY'}, sound:'default','content-available':1}}}}`.
  7. iOS message when coalesced: `{token, data, apns:{headers:{'apns-priority':'5','apns-push-type':'background'}, payload:{aps:{'content-available':1}}}}`.
  8. Call `sendEach` only when the list is non-empty.
  9. For responses failing with `messaging/registration-token-not-registered` or `messaging/invalid-registration-token`,
     call `deleteToken(uid, docId)`.

Test it with plain fakes:
- An Android data-only shape.
- iOS alert vs background.
- Coalesced → silent '1'.
- Pruning calls `deleteToken` only for the two codes.
- No targets → no `sendEach`.
- `toAdminUpdateArgs` emits a `FieldPath` for `['elements','a.b']` (not the string `elements.a.b`) and
  `FieldValue.delete()` for DELETE.
- Interleaving, with the fake's `beforeTxCommit` hook (see below):
  - a newer element edit lands between the event and the transaction → the newer edit survives untouched;
  - the partner refreshes their reaction mid-transaction → the transaction retries and keeps the refreshed reaction;
  - duplicate delivery of the same event → the second run writes nothing;
  - out-of-order delivery (older event processed after a newer one) → no newer content is reverted.
- `sweepDoc` with an element added mid-transaction keeps it; `removeUserContent` deletes only the uid's elements and
  reaction.

`test/helpers/fakeFirestore.js` (owned by T15; read it and its two existing tests first). Extend it, keeping every
existing behaviour:
- `update(...args)` accepts the alternating form: a `FieldPath` arg sets the nested path from its segments (read the
  segments as A38 found them, e.g. `_segments` or `segments`; check with
  `node -e "const {FieldPath}=require('firebase-admin/firestore');console.log(new FieldPath('a','b.c'))"` in
  `firebase/functions`), a string arg keeps today's dotted behaviour.
- A value equal to `FieldValue.delete()` (detected with `.isEqual(FieldValue.delete())` per A38, falling back to the
  helper's current sentinel check) removes the nested key.
- `runTransaction(fn)`: tracks a per-doc version; on commit, if any doc read in the transaction changed version,
  re-run `fn` (max 5 attempts, then throw `aborted`). An optional `beforeTxCommit(attempt)` hook on the fake runs
  before each commit so tests can interleave a write.
- NEW `test/helpers/fakeFirestore.board.test.js` covers each extension. The existing
  `fakeFirestore.delete.test.js`, `fakeFirestore.extensions.test.js` and the full `npm test` stay green.

`index.js` (it already requires `STORE_SECRETS` and `gateFor` at l.21-22):
- `onBoardWritten` = `onDocumentWritten({ document: 'relationships/{relId}/board/{docId}', region: cfg.region, retry: true, secrets: [...STORE_SECRETS] }, …)`
  (`isProUser` evaluates store entitlements, which need the same secrets bound as at index.js:94,101):
  1. Return unless `docId === 'current'` and `after.exists` and `after.updatedBy !== 'server'` (loop guard).
  2. `senderIsPro = await isProUser(…)`, evaluated before the transaction (no I/O to external stores inside it).
  3. `{ pushKind } = await handleBoardWrite({ db, FieldPath, FieldValue, … })`.
  4. After the commit, if `pushKind`, read `relationships/{relId}`. Skip unless `status === 'ACTIVE'`. Otherwise call
     `sendBoardPush` with real adapters:
     - `listTokens` = `db.collection('users/'+uid+'/pushTokens').limit(10).get()`
     - `deleteToken` = `doc.delete()`
     - `tryConsume` = `rateLimit.tryConsume({db, key, max:1, windowMs: cfg.board.pushCoalesceMs, nowMs})`
     - `sendEach` = `messages => getMessaging().sendEach(messages)` (the method uses `this`; a bare reference loses
       it). Test the adapter shape with a stub whose `sendEach` throws unless `this` is the stub.
- `sweepBoards` = `onSchedule` with the same options shape as `sweepMediaAssets` (hourly, Etc/UTC).
  - It pages `db.collectionGroup('board').limit(300)` with `startAfter(lastDoc)`.
  - For each doc, it calls `sweepDoc` (transactional).
  - Add `// ponytail: full scan of every board each hour; add an oldestAt field + index when boards > ~10k`.
  - If A35 fails (index error in the emulator or logs), page `relationships` where `status == 'ACTIVE'` and read
    `board/current` for each instead.
- `saveBoardKeepsake` = `onCall({region: cfg.region, enforceAppCheck: true, maxInstances: 10, secrets: [...STORE_SECRETS]}, …)`:
  1. `requireUid`.
  2-3. Exactly these two lines, adjacent, two-space indented, as `test/entitlement/gateCoverage.test.js:33-37`
     requires:
     ```js
       await limit('saveBoardKeepsake', uid);
       const { tier } = await gateFor('saveBoardKeepsake', uid);
     ```
     (`tier` may stay unused; keep the destructuring so the coverage regex matches.)
  4. `relId` must match `/^[A-Za-z0-9_-]{1,128}$/`, else `invalid-argument`.
  5. Read the relationship. `!isActiveMember` → `permission-denied`.
  6. Read `board/current`. `buildKeepsake` null → `failed-precondition`.
  7. `add({...k, savedAt: FieldValue.serverTimestamp()})` to `relationships/{relId}/boardKeepsakes`.
  8. Return `{ id }`.
- Add `saveBoardKeepsake: Object.freeze({ gate: 'vip' })` to GATES in `gatePolicy.js` (the file's entries use
  `gate`, gatePolicy.js:10-25). Test it through `gateFor` with fake deps, copying
  `test/entitlement/gateForDefaultDeps.test.js` / `depsBuilder.js`: a free uid is denied, a vip uid resolves.
- Static wiring test in `boardRuntime.test.js` (read `index.js` as text): the `onBoardWritten` and
  `saveBoardKeepsake` option objects both contain `secrets: [...STORE_SECRETS]`, and the `sendEach` adapter is the
  arrow form.

Run the full `npm test`. `gateCoverage` and `appCheckEnforcement` must stay green.

**T16 — JS/Kotlin parity.**
- Read `shared/src/commonMain/kotlin/com/example/shared/board/BoardPolicy.kt` (reuse the `readKotlin` approach of
  `test/client-contract.test.js`).
- For each list name in §4 (FREE_COLORS, FREE_WIDTHS, FREE_BRUSHES, PRO_BRUSHES, FREE_EMOJI, PRO_EMOJI, FREE_FRAMES,
  PRO_FRAMES, FREE_BACKGROUNDS, PRO_BACKGROUNDS, FONTS), extract `NAME = listOf(...)` with a regex and parse the
  string or int literals.
- `deepStrictEqual` against `require('../../src/board/boardPolicy')`.
- Also compare MAX_ELEMENTS, MAX_TEXT, MAX_STROKE_B64, TTL_MS (Kotlin `86_400_000L` → strip `_` and `L`).
- Fail with a clear message naming the list.

**T17 — Swift core port.**

Sources in `Sources/InLoveIosCore/Board/` (check `Package.swift` that the target picks up subfolders; add the path
if not):
- `BoardModels.swift`: Codable structs mirroring T01, with optional fields.
  - `enum BoardWidgetContract { static let kind = "InLoveBoardWidget"; static let fileName = "board_widget.json"; static let appGroup = CoupleWidgetSnapshot.appGroupIdentifier }`
    (the existing constant at CoupleWidgetSnapshot.swift:68). r2: the widget stores the board JSON, not a PNG, so it
    can draw each expiry state itself.
- `StrokeCodec.swift`: T02, byte-identical.
- `BoardPolicy.swift`: §4, one-line arrays, camelCase names.
- `BoardLogic.swift`: diff / apply / rebase / nextZ / visible / expiredIds / nextExpiryMs / ordered / hit (T11), plus
  `widgetTimeline(doc:, now:, cap: Int = 10) -> (dates: [Date], more: Bool)`: `now` followed by up to `cap - 1`
  distinct future expiry instants (each `at + ttl`, ascending); `more` is true when further expiries remain.
- `BoardCGRenderer.swift`: `draw(in: CGContext, doc:, now:, size:)` with the T19 rules (background, visible ordered
  elements, frame) using CoreGraphics + CoreText only (A39), drawing in a y-down coordinate space. Shared by the app
  (T22, via SwiftUI `Canvas` + `withCGContext`) and the widget (T23).
- `BoardWidgetStore.swift`: `write(doc:)` encodes `BoardJson`-compatible JSON and writes it atomically
  (`Data.write(options: .atomic)`) to the App Group container `BoardWidgetContract.fileName`; `read() -> BoardDoc?`
  (nil on missing or corrupt); `clear()`.

`Tests/InLoveIosCoreTests/CoupleBoardTests.swift` (XCTest, same style as the sibling tests):
- The 3 golden vectors (the same literals).
- The round-trip.
- Policy cases (tie width, invalid hex, pro icon → nil).
- Diff/apply rebase, including an undo snapshot rebased onto a partner addition.
- Expiry boundary; `nextExpiryMs`; `widgetTimeline` caps at 10 dates and sets `more`.
- Renderer: draw an empty board into a `CGBitmapContext` (flipped to y-down with `translateBy` + `scaleBy(1,-1)`)
  and assert the centre pixel is the background colour; a white pen stroke across the centre changes it.
- Store: write then read round-trips in a temp directory (inject the directory URL; the App Group URL is the default).

`scripts/qa/test/boardIosParity.test.mjs` (node:test, auto-run by run-all-gates' qa-unit-tests):
- Extract the Kotlin lists (`NAME = listOf(...)`) and the Swift lists (`static let camelName = [...]`) and compare
  them.
- Assert that each golden base64 literal from StrokeCodecTest.kt appears in CoupleBoardTests.swift.
- Assert `BoardWidgetContract.kind == "InLoveBoardWidget"`.

`swift test` cannot run here. Mark it UNVERIFIED in the log.

**T18 — repository + DI.**
- `interface CoupleBoardRepository`:
  - `fun observe(relId: String, uid: String): Flow<BoardDoc?>`
  - `suspend fun send(relId: String, uid: String, patch: BoardPatch): SendResult`
  - `suspend fun react(relId: String, uid: String, emoji: String?)`
  - `suspend fun fetch(relId: String): BoardFetch`
  - `suspend fun saveKeepsake(relId: String): Result<String>`
  - `enum class SendResult { SENT, QUEUED_OFFLINE, FAILED }`
  - `sealed interface BoardFetch { data class Found(val doc: BoardDoc?) : BoardFetch; data object Denied : BoardFetch; data object Unavailable : BoardFetch }`
  - The interface exists for the VM test fake.
- In the same file as the impl (not a new abstraction file), a function-typed boundary so the impl is testable
  without the Firestore runtime:
  ```kotlin
  internal class BoardFirestoreOps(
      val setMerge: suspend (path: String, data: Map<String, Any>, fieldPaths: List<List<String>>) -> Unit,
      val listen: (path: String, onData: (Map<String, Any?>?) -> Unit, onError: (Throwable) -> Unit) -> () -> Unit,
      val getServer: suspend (path: String) -> Map<String, Any?>?,
      val isPermissionDenied: (Throwable) -> Boolean,
      val delete: Any, val serverTimestamp: () -> Any, val increment: (Long) -> Any,
  ) { companion object { fun real(db: FirebaseFirestore): BoardFirestoreOps = … } }
  ```
  `real` maps to `set(data, SetOptions.mergeFieldPaths(paths.map { FieldPath.of(*it.toTypedArray()) })).await()`,
  `addSnapshotListener` (returning `registration::remove`), `get(Source.SERVER).await()`,
  `(e as? FirebaseFirestoreException)?.code == PERMISSION_DENIED`, `FieldValue.delete()`,
  `FieldValue.serverTimestamp()`, `FieldValue.increment(n)`.
- `FirestoreCoupleBoardRepository(ops: BoardFirestoreOps, functions: CloudFunctionsClient, cache: BoardWidgetCache, onCached: () -> Unit = {})`:
  - `observe`: a `callbackFlow` over `ops.listen("relationships/$relId/board/current", …)` (pattern:
    `data/sync/SyncCoordinator.kt`). Capture `gen = cache.generation()` when the flow starts. Each snapshot →
    `BoardFirestoreMapper.fromData`, then `cache.writeIfCurrent(gen, relId, uid, doc)`; call `onCached()` only when
    that returns true. Emit null when the doc is missing. On a listener error: if `ops.isPermissionDenied(e)` →
    `cache.clear(onlyRelId = relId)` and `onCached()`; then close the flow. `awaitClose` calls the remover.
  - `send`:
    - Payload from `setPayload(…, ops.delete, ops.serverTimestamp(), ops.increment(1))`.
    - Then `withTimeoutOrNull(5000) { ops.setMerge(path, payload, paths) }`: null → QUEUED_OFFLINE (the SDK keeps
      the write queued and may commit it later), exception → FAILED, else SENT.
  - `react`: the same with `reactionPayload`.
  - `fetch`: `ops.getServer(path)` → `Found(fromData(it))`; a permission-denied error → `Denied`; any other error →
    `Unavailable`. No cache fallback: a cached read could resurrect a board the user can no longer see.
  - `saveKeepsake`: `functions.call("saveBoardKeepsake", mapOf("relId" to relId))["id"]`.
- `di/BoardServiceLocator.kt`: an `internal object`.
  - `fun repository(ctx: Context): CoupleBoardRepository?` returns null if `FirebaseApp.getApps(ctx).isEmpty()`
    (pattern: `di/RemoteSyncServiceLocator.kt`). It is lazily memoized and uses `BoardFirestoreOps.real(db)`.
  - `fun widgetCache(ctx)`: ONE memoized `BoardWidgetCache(ctx.applicationContext.filesDir, currentUid = { FirebaseAuth.getInstance().currentUser?.uid })`
    (one instance so the generation is shared by every writer; `currentUid` returns null when no FirebaseApp).
  - `fun registrar(ctx)` = `PushTokenRegistrar(write = { uid, id, data -> db.document("users/$uid/pushTokens/$id").set(data).await() }, serverTimestamp = { FieldValue.serverTimestamp() })`.
- `FakeCoupleBoardRepository` (test source): a `MutableStateFlow<BoardDoc?>`, recorded patches and reactions, a
  configurable SendResult and BoardFetch.
- NEW `CoupleBoardRepositoryTest.kt` (plain JVM, `runTest`, a hand-written `BoardFirestoreOps` with recording lambdas):
  - `send` passes the exact payload and field paths (`["elements", id]`, `["rev"]`, …) and the delete sentinel for a
    deleted id;
  - collecting `observe` then cancelling calls the listener remover;
  - a `setMerge` that never completes within 5 s (virtual time) → QUEUED_OFFLINE, and its late completion changes
    nothing;
  - a permission-denied `getServer` → `Denied`; another error → `Unavailable`;
  - a permission-denied listener error clears the cache for that relId;
  - a snapshot delivered after `cache.clear()` (stale generation) is not written and `onCached` is not called.

ARCH-01: Firestore imports stay in `data/` and `di/` only.

**T19 — BoardBitmapRenderer (TDD, Robolectric `@GraphicsMode(NATIVE)` like GreetingScreenshotTest).**
- `class BoardBitmapRenderer(private val hand: Typeface, private val serif: Typeface)` with:
  - `companion fun create(ctx)` loading `R.font.dancing_script` and `R.font.lora_regular` via
    `ResourcesCompat.getFont`, falling back to `Typeface.DEFAULT`.
  - `fun draw(canvas: android.graphics.Canvas, doc: BoardDoc, nowMs: Long, sizePx: Int)`.
  - `fun render(doc, nowMs, sizePx: Int): Bitmap` (ARGB_8888, `sizePx` coerced to 64..720).
- Draw order:
  1. Background color.
  2. `BoardExpiry.visible` + `ordered` elements, each scaled by `sizePx / 1024f`.
  3. The frame on top.
- Strokes: `StrokeCodec.decode` → Path with quad smoothing, round caps, width `strokeWidthUnits`.
  - pen: solid.
  - marker: alpha 0x99, square cap, 1.6× width.
  - neon: a `BlurMaskFilter` glow pass in the color plus a thin white core.
  - chalk: `DiscretePathEffect(3f, 1.5f)`, alpha 0xCC.
- Text: centred at x,y, size `textSizeUnits`, typeface `hand` / `serif`.
- Icons: emoji via `drawText`, size `iconSizeUnits`, rotated by r around the centre.
- Frame: from `BoardPolicy.frameStyle`:
  - width / colors / dash / double line / corner
  - motif glyphs every 2× width along the border
  - neon_pink glow
  - sunset `LinearGradient`
- The editor reuses `draw` through `drawIntoCanvas { it.nativeCanvas }`.

Tests:
- An empty board renders the background pixel color at the centre.
- A white pen stroke across the centre makes the centre pixel non-background.
- An expired element is not drawn.
- `sizePx` 2000 → bitmap 720.
- A Vietnamese text render does not throw (and A32 is logged).

**T20 — board widget.**
- `CoupleBoardWidgetProvider : AppWidgetProvider`. Copy the structure of `CoupleWidgetProvider` (companion
  `refresh(context)`, testable `buildViews`).
- `onUpdate`:
  - Read `BoardServiceLocator.widgetCache(ctx).read()`.
  - Cache present → render `BoardBitmapRenderer.render(cache.board, now, min(OPTION_APPWIDGET_MIN_WIDTH px, 720))`
    into `R.id.board_image`.
  - No cache → hide the image and show the placeholder text set in code ("Ghép đôi online để dùng Bảng Đen" /
    "Pair online to use the board"). Read the language the same way `CoupleWidgetProvider` does.
- 3 reaction TextViews have their emoji set in code from `WIDGET_REACTIONS`. Each gets
  `PendingIntent.getBroadcast(ctx, 100+i, Intent(ctx, CoupleBoardWidgetProvider::class.java).setAction(ACTION_REACT).putExtra(EXTRA_EMOJI, e), FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT)`.
- Image tap → `PendingIntent.getActivity` of MainActivity with `target_tab=board`, FLAG_IMMUTABLE.
- `onReceive(ACTION_REACT)`:
  1. `goAsync()`.
  2. On `Dispatchers.IO`: capture `gen = cache.generation()`, read the cache (relId, uid) and call
     `repository.react(relId, uid, emoji)` inside `withTimeoutOrNull(8000)`.
  3. Update the cache's reaction locally with `cache.writeIfCurrent(gen, relId, uid, updated)`.
  4. `refresh`.
  5. `finish()` in `finally`.
- Expiry alarm (a quiet board must still drop expired content): at the end of every `onUpdate` render, compute
  `next = BoardExpiry.nextExpiryMs(cache.board, now)`. If non-null, `alarmManager.set(AlarmManager.RTC, next + 1000, expiryIntent)`;
  else `alarmManager.cancel(expiryIntent)`. `expiryIntent` = `PendingIntent.getBroadcast(ctx, 99, Intent(ctx, CoupleBoardWidgetProvider::class.java).setAction(ACTION_EXPIRY), FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT)`.
  Inexact `set` like `CoupleWidgetProvider.scheduleMidnight` (no exact-alarm permission). `onReceive(ACTION_EXPIRY)`
  → `refresh(ctx)`. Also cancel it when there is no cache.
- Layout `widget_couple_board.xml`: no hardcoded text (avoids HardcodedText lint).
  - The ImageView has `android:contentDescription="@string/couple_board_widget_label"`.
- `couple_board_widget_info.xml`: copy `couple_widget_info.xml` (initialLayout `@layout/widget_couple_board`,
  `updatePeriodMillis 0`, about 180dp square).
- Manifest: add a receiver next to the existing one (exported false, APPWIDGET_UPDATE, meta-data, label
  `@string/couple_board_widget_label`).
- strings: add `couple_board_widget_label` = "Bảng Đen Đôi" (values-vi) / "Couple Board" (values). Exactly 1 key
  per file.
- `BoardServiceLocator`: pass `onCached = { CoupleBoardWidgetProvider.refresh(ctx) }`.

Tests (Robolectric): `buildViews` with and without a cache, and that the 3 reaction intents carry distinct emoji;
with `ShadowAlarmManager`, a cached board whose oldest element expires at T schedules an alarm at T + 1000, a board
with nothing left to expire (or no cache) leaves no scheduled alarm, and `ACTION_EXPIRY` triggers a refresh.
Then run lint: 0 errors, ≤ 142 warnings.

**T21 — CoupleBoardViewModel (TDD).**
- `class CoupleBoardViewModel(repo: CoupleBoardRepository, relId: String, uid: String, isPro: StateFlow<Boolean>, nowMs: () -> Long = System::currentTimeMillis) : ViewModel()`.
- `CoupleBoardUiState`:
  - `base: BoardDoc?`, `draft: BoardDoc`
  - `tool` (PEN, ERASER, TEXT, ICON, MOVE)
  - `color = "#FFFFFF"`, `widthLevel = 2`, `brush = "pen"`, `textSize = 3`, `iconSize = 3`, `font = "hand"`
  - `canUndo`, `canRedo`, `hasUnsent`, `sending`
  - `message: BoardMessage?` (QUEUED_OFFLINE, SEND_FAILED, FULL, KEEPSAKE_SAVED, KEEPSAKE_FAILED, KEEPSAKE_EMPTY)
  - `myReaction`, `partnerReaction`
- `events: SharedFlow<BoardEvent>` (`OpenPaywall`).
- Init: collect `repo.observe` → `onSnapshot(newBase)`.
  - No unsent changes → `draft = newBase`.
  - Else `draft = BoardDiff.rebase(oldBase, newBase, draft)`.
  - Every undo and redo snapshot is rebased the same way (`rebase(oldBase, newBase, snapshot)`), so undo after a
    partner update cannot delete the partner's content.
  - Then `base = newBase`.
- History is cleared (undo and redo) when `send` returns SENT or QUEUED_OFFLINE: once sent, the old snapshots are
  part of the base and undoing them would mean a new edit, not an undo.
- Expiry ticker: `renderNowMs: StateFlow<Long>`. A coroutine does `draft.collectLatest { d -> while (true) { val next = BoardExpiry.nextExpiryMs(d, nowMs()) ?: break; delay(next + 1 - nowMs()); renderNowMs.value = nowMs() } }`.
  The UI and the visible-count checks use `renderNowMs`, so expired content disappears from an open editor.
- Mutations push the previous draft onto undo (cap 50) and clear redo:
  - `addStroke(points)` (`p = StrokeCodec.encode`)
  - `eraseAt(x, y)` (`BoardHitTest`)
  - `addText(s, x, y)` (trim to 120, ignore blank)
  - `addIcon(k, x, y)`
  - `moveElement(id, x, y)`
  - `setFrame(id)`, `setBackground(id)`
- New elements get `by = uid`, `at = nowMs()`, `z = nextZ`. Edits keep `by` and `at`.
- Adding when the visible count ≥ 300 → FULL, no change.
- Pro-gated choices emit `OpenPaywall` and change nothing when `!isPro.value`: non-free color / width / brush / emoji
  / frame / background.
- `send()`: `p = diff(base, draft)`; then drop from `p.set` every id in `expiredIds(draft, nowMs())`, and add to
  `p.delete` every id in `expiredIds(base, nowMs())`. This frees slots: a stored doc holding 300 expired elements no
  longer blocks the rules' 300 cap. Empty → no-op; else `sending = true`, `repo.send`, map the result to a message.
- `react(e)`: toggling the same emoji clears it.
- `saveKeepsake()`: `!isPro` → OpenPaywall; else `repo.saveKeepsake` → message.

Tests:
- Undo/redo depth and clearing.
- Rebase keeps both sides.
- A free user picking neon emits OpenPaywall and the state is unchanged.
- send → the fake recorded the patch with only changed ids.
- Offline → QUEUED_OFFLINE.
- FULL at 300.
- A keepsake from a free user → paywall.
- Integrated undo: local edit A → partner snapshot adds P → undo → send; the recorded patch deletes nothing of P and
  the draft still holds P.
- History is empty after a SENT and after a QUEUED_OFFLINE send.
- Starting from a base of 300 expired elements: adding one element succeeds (not FULL) and the sent patch deletes
  all 300 expired ids and sets only the new one.
- Ticker (virtual time with the test dispatcher): advancing past the earliest expiry updates `renderNowMs` and the
  visible draft no longer shows that element.

Use the existing VM test dispatcher pattern in `app/src/test/java/com/example/ui/viewmodel/`.

**T22 — iOS app board (UNVERIFIED; no macOS).** Everything Firebase is inside `#if canImport(FirebaseFirestore)`
(or `FirebaseMessaging`), with a non-Firebase fallback so the app compiles today.
- `BoardFirestoreService`: listen, send (`setData(_:mergeFields:)` with `FieldPath(["elements", id])` and the other
  paths from T14), react, fetch. `static var isAvailable: Bool`.
- `CoupleBoardViewModel` (ObservableObject): mirrors T21 on InLoveIosCore `BoardLogic`, with a
  `relIdProvider: () -> String?` and a uid from `Auth.auth().currentUser?.uid` (under `canImport(FirebaseAuth)`):
  - undo/redo (cap 50) with every snapshot rebased on each server snapshot (`BoardLogic.rebase`), history cleared
    after a sent/queued send;
  - send drops expired ids from `set` and deletes expired base ids (as T21);
  - an expiry ticker driven by `nextExpiryMs` (a `Task` with `Task.sleep`, cancelled and restarted on each change);
  - `setFrame` / `setBackground` with Pro checks;
  - `saveKeepsake()`: not Pro → show the paywall; else, under `#if canImport(FirebaseFunctions)`,
    `Functions.functions(region: "asia-southeast1").httpsCallable("saveBoardKeepsake").call(["relId": relId])`
    and map the result to the same messages as T21 (saved / failed / empty).
  - After each snapshot: `BoardWidgetStore.write(doc:)` then
    `WidgetCenter.shared.reloadTimelines(ofKind: BoardWidgetContract.kind)`. On sign-out or when `relIdProvider`
    returns a different relId: `BoardWidgetStore.clear()` then reload.
- Rendering: SwiftUI `Canvas { ctx, size in ctx.withCGContext { BoardCGRenderer.draw(in: $0, doc:, now:, size:) } }`
  (T17; no separate app renderer file). The Canvas context is already y-down.
- `CoupleBoardView` (SwiftUI): the Canvas + live stroke `Path` overlay + DragGesture; tools pen / eraser / text /
  icon / move; undo / redo buttons; frame and background pickers (free first, Pro items with a lock); keepsake button
  with a Pro lock; send; reactions; Pro locks → existing PaywallView; "not paired" state when unavailable.
- `BoardPushRegistrar`: an `AppDelegate` class (UIApplicationDelegate + `MessagingDelegate` +
  `UNUserNotificationCenterDelegate`).
  - `registerForRemoteNotifications`.
  - Token → `users/{uid}/pushTokens/{sha256(token).prefix(32)}` `{token, platform:"ios", updatedAt: FieldValue.serverTimestamp()}`.
  - `didReceiveRemoteNotification` with `type == "board"` → fetch; if the payload's `relId` still equals the current
    relId and the uid is unchanged, `BoardWidgetStore.write` + reload; a permission error → `BoardWidgetStore.clear()`
    + reload; then the completion handler.
- Info.plist: `UIAppFonts` += `DancingScript.ttf`; `UIBackgroundModes` += `remote-notification` (keep the existing
  entries).
- Entitlements: `aps-environment` = `development`.
- Localizable.strings (both): `BOARD_PUSH_BODY` = "Người ấy vừa viết lên bảng đen" / "Your partner just wrote on the
  board"; `BOARD_REACTION_PUSH` = "Người ấy vừa thả cảm xúc lên bảng đen" / "Your partner reacted on the board"; plus
  the UI strings from T24's list.
- The font: copy `app/src/main/res/font/dancing_script.ttf` to the iOS resources folder that `project.yml` includes
  (check `project.yml` `sources`; if resources are listed explicitly, add the file there).
- ARCH-05 applies to the copy. Each file ≤ 550 lines.

**T23 — iOS board widget (UNVERIFIED).**
- `InLoveBoardWidget.swift`: `StaticConfiguration(kind: BoardWidgetContract.kind)`.
  - The TimelineProvider reads `BoardWidgetStore.read()` (nil → placeholder text "Ghép đôi online để dùng Bảng Đen").
  - Entries: one per date of `BoardLogic.widgetTimeline(doc:, now:)` (now + up to 9 expiry instants), each carrying
    the doc and its date. Policy `.atEnd` when `more` is true, else `.never` (other reloads come from the app).
  - The entry view draws with SwiftUI `Canvas` + `withCGContext` + `BoardCGRenderer.draw(…, now: entry.date, …)`,
    so each entry shows only what is still visible at its date.
  - `.widgetURL(URL(string: "inlove://board"))`; supported families `.systemSmall`, `.systemLarge`.
- `InLoveWidget.swift`: remove `@main` from `struct InLoveWidget` and add
  `@main struct InLoveWidgetBundle: WidgetBundle { var body: some Widget { InLoveWidget(); InLoveBoardWidget() } }`.
  Change nothing else.
- The widget target already depends on InLoveIosCore (project.yml ~l.47-48, A39), so import it directly; no
  duplicated constants.

**T24 — Android editor UI.** All copy goes in `BoardStrings.kt`:
`internal class BoardStrings(private val en: Boolean)`, with properties returning `if (en) "…" else "…"`. There are no
new `strings.xml` keys and no `Localization.kt` edits. Strings (vi / en):

| key | vi | en |
|---|---|---|
| title | Bảng Đen Đôi | Couple Board |
| send | Gửi | Send |
| sending | Đang gửi… | Sending… |
| undo | Hoàn tác | Undo |
| redo | Làm lại | Redo |
| pen | Bút | Pen |
| eraser | Tẩy | Eraser |
| text | Chữ | Text |
| icon | Biểu tượng | Stickers |
| move | Di chuyển | Move |
| frame | Khung | Frame |
| background | Nền | Background |
| textHint | Viết vài lời thương… | Write something sweet… |
| keepsake | Lưu kỷ niệm | Save as keepsake |
| keepsakeSaved | Đã lưu vào kỷ niệm | Saved to keepsakes |
| keepsakeEmpty | Bảng đang trống, chưa có gì để lưu | The board is empty, nothing to save yet |
| keepsakeFailed | Chưa lưu được, thử lại sau nhé | Couldn't save, please try again |
| proOnly | Dành cho Pro | Pro only |
| empty | Bảng đang trống. Viết điều gì đó cho người ấy nhé! | The board is empty. Leave your partner a note! |
| expiryNote | Nội dung tự biến mất sau 24 giờ | Notes fade after 24 hours |
| partnerReacted | Người ấy đã thả %s | Your partner reacted %s |
| queued | Chưa có mạng, bảng sẽ tự gửi khi có kết nối | You're offline, it will send when you're back online |
| sendFailed | Chưa gửi được, thử lại nhé | Couldn't send, please try again |
| full | Bảng đã đầy, hãy tẩy bớt trước khi thêm | The board is full, erase something first |
| notPaired | Ghép đôi online để dùng Bảng Đen | Pair online to use the board |
| openBoard | Mở bảng đen | Open board |
| close | Đóng | Close |

Files:
- `CoupleBoardScreen.kt`:
  - Top bar: close, title, keepsake button.
  - Square board (`Modifier.aspectRatio(1f)`).
    - The committed layer is `remember(draft, size, renderNowMs) { BoardBitmapRenderer.render(draft, renderNowMs, …).asImageBitmap() }`,
      drawn as one image (`renderNowMs` from T21's ticker, so expired content leaves an open editor).
    - The active stroke is a Compose `Path` updated in `pointerInput` (`detectDragGestures`, PEN tool, points
      quantized with `StrokeCodec.quantize`).
    - Tap → ERASER / TEXT (opens an input dialog using `InLoveTextField`; never `OutlinedTextFieldDefaults.colors(`)
      / ICON (places the selected emoji).
    - MOVE drags the hit element.
  - Below: the reactions row (partner's reaction + `WIDGET_REACTIONS` + a "more" picker), expiryNote, BoardToolbar,
    and the send button (enabled when `hasUnsent`).
  - Snackbar for `message`.
- `BoardToolbar.kt`:
  - Tool chips.
  - Palette: FREE_COLORS + PRO_PALETTE with lock badges.
  - Width 1..5 (locks on 1,3,5 for free).
  - Brushes.
  - Emoji picker bottom sheet (free first, then 6 packs with lock badges).
  - Frame and background pickers.
  - Every locked item stays visible and clickable → `onProLocked()`.
  - Touch targets ≥ 48.dp. Colors from `InLoveTokens`, no `Color.Gray` / `Color.LightGray`. Every icon button has a
    `contentDescription` from BoardStrings.
- `CoupleBoardHost.kt`: `@Composable fun CoupleBoardHost(viewModel: InLoveViewModel, onDismiss: () -> Unit)`.
  - A full-screen dialog using the same AppDialog pattern as PairingScreen (MainActivity.kt:597-605).
  - Collects `currentOnlineUser`, `activeRelationship`, `isVip`, `appLanguage`.
  - If uid, relId or `BoardServiceLocator.repository` is null → a notPaired message + close.
  - Else creates the board VM with `viewModel(key = "board_$relId", factory = …)` (A36; if unavailable, use
    `remember(relId) {}` and clear it in `DisposableEffect`).
  - `isPro` = `viewModel.isVip`.
  - `DisposableEffect(Unit) { AppServiceLocator.adsManager.enterSacredZone(SacredZone.COUPLE_BOARD); onDispose { exitSacredZone(SacredZone.COUPLE_BOARD) } }`. Use the exact API names at PaywallScreen.kt:145.
  - Collect events: `OpenPaywall` → `viewModel.setVipDialogVisible(true)`.
- `HomeCoupleBoardCard.kt`: `@Composable fun HomeCoupleBoardCard(viewModel: InLoveViewModel, onOpen: () -> Unit)`.
  - Renders nothing unless signed in online and `activeRelationship != null`.
  - Otherwise an `InLoveCard` with the title, expiryNote and an openBoard button.
  - No live thumbnail (ponytail: add when asked).

Test (`CoupleBoardScreenTest`, Robolectric Compose, short names):
- The screen with a fake-backed VM shows the title and send disabled.
- Tapping a locked brush calls `onProLocked`.
- `HomeCoupleBoardCard` is hidden when not paired.

Then run lint: 0 errors, ≤ 142.

**T25 — push service.**
- `BoardPushHandler(repo: CoupleBoardRepository?, cache: BoardWidgetCache, refreshWidget: () -> Unit, notify: (kind: String) -> Unit)`.
- `suspend fun handle(data: Map<String, String>, currentUid: String?)`:
  1. Ignore unless `type == "board"`, `relId` non-blank and `currentUid != null`.
  2. Capture `gen = cache.generation()`, then `repo?.fetch(relId)`:
     - `Found(doc)`: `cache.writeIfCurrent(gen, relId, currentUid, doc)`; if it returns false (sign-out, unpair or
       account switch during the fetch) → return with no refresh and no notify. Otherwise `refreshWidget()`, then
       `notify(kind)` unless `silent == "1"`.
     - `Denied`: `cache.clear(onlyRelId = relId)`, `refreshWidget()`, no notify (an old relationship's push).
     - `Unavailable` or a null repo: no cache write; `notify(kind)` unless `silent == "1"`.
- `InLoveMessagingService : FirebaseMessagingService`:
  - `onNewToken`: uid from `FirebaseAuth.getInstance().currentUser` → `BoardServiceLocator.registrar(this).register`
    (in a service scope).
  - `onMessageReceived`: `runBlocking { withTimeoutOrNull(8000) { handler.handle(msg.data, uid) } }`. This runs on the
    FCM worker thread.
- `notify`:
  - Creates channel `couple_board` (IMPORTANCE_DEFAULT; name "Bảng Đen Đôi" / "Couple Board").
  - Skips unless `NotificationManagerCompat.areNotificationsEnabled()` and, on API 33+, POST_NOTIFICATIONS is granted
    (explicit check keeps lint MissingPermission quiet).
  - Body: board "Người ấy vừa viết lên bảng đen" / "Your partner just wrote on the board"; reaction "Người ấy vừa thả
    cảm xúc lên bảng đen" / "Your partner reacted on the board".
  - Language read the way `ReminderAlarmReceiver` reads it (grep `AppLanguage` in `alarm/`).
  - Small icon: the same as ReminderAlarmReceiver.
  - Content intent: MainActivity `target_tab=board`.
  - Notification id: a fixed `0xB0A2D` (replaces, does not stack).
- Manifest: `<service android:name=".push.InLoveMessagingService" android:exported="false"><intent-filter><action android:name="com.google.firebase.MESSAGING_EVENT"/></intent-filter></service>`. Match the name style of the existing receivers.

Tests:
- Wrong type → no calls.
- `silent=1` → refresh but no notify.
- Normal → fetch, write, refresh, notify("board").
- Null uid → nothing.
- Sign-out during the fetch (the fake repo calls `cache.clear()` before returning `Found`) → no cache file, no
  refresh, no notify.
- A delayed push from an old relationship → `Denied` → that relId's cache cleared, refresh, no notify; a cache for
  the current relId is kept.
- `Unavailable` → no write, notify unless silent.

Then run lint.

**T26 — iOS wiring (UNVERIFIED).**
- `AppEnvironment`: `@Published var showBoard = false`; in `handleIncomingURL`, host `board` → `showBoard = true`;
  `var boardRelId: String? { nil }` with a comment that real iOS online pairing is an owner step (C1).
- `InLoveIosApp`: `@UIApplicationDelegateAdaptor(BoardPushRegistrar.AppDelegate.self)` (or merge into the existing
  delegate if one exists) and `.sheet(isPresented: $env.showBoard) { CoupleBoardView(…) }`.
- `LoveHomeView`: one card or button "Bảng Đen Đôi" → `env.showBoard = true`.
- Each file stays ≤ 550 lines (AppEnvironment is at 491).

**T27 — AGENTS.md.** Add the board to the existing sections only (keep it short):
- In §1 `:shared`: a `board/` bullet (BoardModels, StrokeCodec, BoardPolicy, BoardDiff, BoardExpiry, BoardHitTest).
- In §2 Android: `data/board/` (repository, mapper, widget cache, PushTokenRegistrar), `push/`, the board widget,
  `ui/screens/board/`, `di/BoardServiceLocator`.
- The `firebase/functions` line: `onBoardWritten`, `sweepBoards`, `saveBoardKeepsake`, `src/board/`.
- iOS: `InLoveIosCore/Board`, `InLoveIos/Board`, `InLoveBoardWidget`.
- A guardrail line: "Board allowlists must stay identical in BoardPolicy.kt / boardPolicy.js / BoardPolicy.swift
  (parity tests)".
- Add `ui/screens/board/**` and `data/board/**` to the ARCH-02 550-line package list.

**T28 — Android wiring.** First read MainActivity.kt l.230-260, l.380-400 and l.590-640, LoveHomeScreen's parameter
list and list body, and InLoveApplication `onCreate`.
- `MainActivity` (≤ 665):
  - `var showBoard by rememberSaveable { mutableStateOf(false) }`.
  - Deep link `"board" -> showBoard = true` in the `target_tab` handling. If deep links are also handled in
    `onNewIntent`, cover that path too.
  - Pass `coupleBoardCard = { HomeCoupleBoardCard(viewModel, onOpen = { showBoard = true }) }` to LoveHomeScreen.
  - `if (showBoard) CoupleBoardHost(viewModel, onDismiss = { showBoard = false })` placed BEFORE the paywall
    AppDialog, so the paywall stacks on top.
- `LoveHomeScreen` (≤ 550): a new last parameter `coupleBoardCard: @Composable () -> Unit = {}`, rendered right
  after the main counter card item.
- NEW `data/board/BoardAuthSync.kt` (testable; the Firebase calls are injected lambdas):
  ```kotlin
  internal class BoardAuthSync(
      private val scope: CoroutineScope,
      private val register: suspend (uid: String) -> Unit,   // token fetch + PushTokenRegistrar.register
      private val deleteToken: suspend () -> Unit,
      private val clearCache: (onlyRelId: String?) -> Unit,
      private val refreshWidget: () -> Unit,
      private val cachedRelId: () -> String?,
  )
  ```
  - `fun onAuth(uid: String?)`: launched on `scope`, serialized with one `Mutex`, each step in `runCatching`:
    - first callback: record `lastUid`; if `uid != null` → `register(uid)` (fixes: a user already signed in at
      startup gets a token doc);
    - later, `uid == lastUid` → nothing;
    - later, changed and the old one was non-null → `deleteToken()`, `clearCache(null)`, `refreshWidget()`, then
      `register(uid)` if the new uid is non-null;
    - later, changed from null to non-null → `register(uid)`.
  - `fun onRelationship(relId: String?)`: when `relId != null` and `cachedRelId()` is non-null and differs →
    `clearCache(null)`, `refreshWidget()` (re-pair to a different partner). A null relId clears only through the
    T18/T25 Denied path, so a transient null during load does not wipe the cache.
- `InLoveApplication`: if `FirebaseApp.getApps(this).isNotEmpty()`, create `boardAuthSync` (app scope: reuse the
  existing one, else `CoroutineScope(SupervisorJob() + Dispatchers.IO)`; `register` =
  `FirebaseMessaging.getInstance().token.await()` → `BoardServiceLocator.registrar(this).register(uid, token)`;
  `deleteToken` = `FirebaseMessaging.getInstance().deleteToken().await()`; `clearCache` / `cachedRelId` from
  `BoardServiceLocator.widgetCache(this)`; `refreshWidget` = `CoupleBoardWidgetProvider.refresh(this)`) and add one
  `FirebaseAuth.AuthStateListener { boardAuthSync.onAuth(it.currentUser?.uid) }`. Expose `boardAuthSync` as a
  nullable property.
- `MainActivity`: `LaunchedEffect(relId) { (application as InLoveApplication).boardAuthSync?.onRelationship(relId) }`
  where `relId` is the collected `activeRelationship` id.
- NEW `BoardAuthSyncTest.kt` (`runTest`, recording lambdas): initial non-null uid registers; initial null does
  nothing; same uid twice does nothing; A → B deletes the token, clears, refreshes, registers B; A → null deletes,
  clears, refreshes, no register; relationship change to a different relId clears, same relId or null does not.

Run the existing LoveHomeScreen / MainActivity tests plus `BoardAuthSyncTest` (the table command).

**T29 — final verification (closed tree; run sequentially; paste outputs into the log).**
1. `node scripts/qa/run-all-gates.mjs`: all gates green (includes functions tests, parity tests, static rules test,
   architecture 550-line, fakes, grep gates).
2. `cd scripts && npm run test:rules`: green, or "NOT RUN: <reason>" (A7).
3. `bash scripts/kmp/schema-check.sh`: unchanged (no Room change).
4. `bash scripts/kmp/check-ios-bridge.sh`: green (IosInLoveFacade untouched).
5. `./gradlew :shared:compileCommonMainKotlinMetadata :shared:testAndroidHostTest :app:testDebugUnitTest :app:lintDebug`
   (one Gradle invocation, nothing else running).
   - Lint is read from the text report `app/build/reports/lint-results-debug.txt`: 0 errors and ≤ 142 warnings.
   - Compare per occurrence against the pre-change report. Record any new issue id, and fix it, or report it if it
     cannot be fixed.
6. `./gradlew :app:assembleDebug`.
7. Re-run the T00 script into a scratch file and diff it against
   `docs/superpowers/reviews/2026-11-30-couple-board-baseline-status.txt`. Every path whose status or hash changed
   (or that is new) must be a file owned by a task in this plan, this plan, or a file under
   `docs/superpowers/reviews/2026-11-30-couple-board*`. List any other path in the log and stop. No commit.
8. Not runnable here (record as UNVERIFIED): `swift test --package-path iosApp/Packages/InLoveIosCore`,
   `./gradlew :shared:iosSimulatorArm64Test`, Xcode build, real FCM/APNs delivery, widget on a device.

**T30 — account deletion cleanup (TDD; listed at the end of W4, runs after T15).** First read
`src/accountDeletion.js` (114 lines) and `test/accountDeletion.test.js`.
- `accountDeletion.js`: add `const { FieldPath, FieldValue } = require('firebase-admin/firestore');` and
  `const { removeUserContent } = require('./board/boardRuntime');`.
- In step 1's relationship loop, after the memories `deleteQuery`:
  - `await deleteQuery(db, rel.ref.collection('boardKeepsakes').where('savedBy', '==', uid));`
  - `await removeUserContent({ db, FieldPath, FieldValue, ref: rel.ref.collection('board').doc('current'), uid });`
- In step 3, before `db.collection('users').doc(uid).delete()`:
  `await deleteQuery(db, db.collection('users').doc(uid).collection('pushTokens'));` (a subcollection is not removed
  by deleting its parent doc).
- Idempotent: a retry after a partial run finds nothing left and does nothing. The partner's elements, reaction and
  partner-saved keepsakes stay (Q4).
- Tests in `accountDeletion.test.js` (existing fake Firestore, extended by T15): the user's push tokens, own board
  elements + reaction and own keepsakes are gone; the partner's elements, reaction and keepsakes stay; a missing board
  doc is a no-op; running twice gives the same state. File stays ≤ 550 lines (about +6).

Optional device smoke (only if the device-lab locks are free; never `svc` or network toggles):
- Install the debug build on the real phone.
- Open the board with two test accounts if available, else only check that the screen opens and the widget can be
  added.

## 6. Review (Codex)

- **Plan review:** Codex model `gpt-6.1-sol` (the owner asked for "codex 6.2 sol", but `gpt-6.2-sol` is not in `~/.codex/models_cache.json` on 2026-11-30; the newest sol model listed is `gpt-6.1-sol`), read-only, via skill
  `codex-flow`. On this host, run `codex.sh` through `"C:\Program Files\Git\bin\bash.exe"`. Max 3 rounds. Claude checks
  each finding against the code and revises this plan.
- **Diff review after the build:** the same model, max 3 rounds.
- **Fallback:** if the CLI rejects `gpt-6.2-sol` as unknown, retry once with the CLI default model and record which
  model actually ran. If Codex is unavailable (quota, auth, missing plugin), report it and stop that loop. Claude does
  NOT substitute its own review and call it done (CLAUDE.md §5).

## 7. Risks

1. **iOS is written but dormant and unverified (C1).** There is no Firebase SDK, no FirebaseAuth, no iOS online
   pairing and no macOS here. Only the pure Swift core gets CI coverage (`swift test`), and even that cannot run
   locally. The Swift app and widget code may not compile until the owner builds it in Xcode.
2. **Push and widget delivery are only provable on devices after the owner deploys.**
   - FCM data-only background delivery (A34) can be blocked by OEM battery savers (Sony STAMINA).
   - APNs needs the key upload.
   - `goAsync` widget reactions may be cut off on slow networks; the write stays queued in the Firestore cache.
   - Host tests cover the logic only.
3. **Zero headroom.**
   - Lint is at 142, so any new warning fails T29.
   - MainActivity has 25 lines left (T28 uses about 8).
   - Localization.kt and OnlineCoupleRepository are at their caps (not touched).
   - The rules emulator may not run on this host (A7). The behavioural rules suite (cases 1-15, incl. the
     broad-grant mutation) runs in the new CI job `firestore-rules` (T03); deploy waits for it to be green (§10).
   - The rules id check uses `keys().join(',').matches(...)` (A37, UNVERIFIED until the emulator runs); if it fails,
     the server sanitizer's `ID_RE` drop is the fallback (T12).
4. Other risks:
   - `mergeFieldPaths` semantics (A33).
   - The hourly full collection-group scan cost (ponytail ceiling noted in T15) and its index assumption (A35).
   - On API 24-25 the variable font renders only its default weight (A32).
   - Retry-enabled triggers can push twice on a retry; coalescing limits it to 1 visible notification per 15 s.

## 8. Open questions (defaults applied; the owner may override at the gate)

- **Q1.** Keepsakes are saved but there is no viewer screen (the spec lists only the save button). Default: no
  viewer. Add a list screen when asked.
- **Q2.** A notification shows even if the receiving partner has the board open. Default: show it (simple). Add a
  "board visible" suppression flag when asked.
- **Q3.** The Home card has no live thumbnail (avoids a second Firestore listener on Home). Default: a static card.
- **Q4.** On account deletion, what happens to the partner's board content and keepsakes the partner saved (which may
  show the deleted user's drawings)? Default: keep both; only the deleted user's own elements, reaction, push tokens
  and keepsakes they saved are removed (T30).

## 9. Out of scope (spec §9, verbatim)

- RTDB live stroke streaming — add when "watch the partner draw live" is requested.
- iOS 26 WidgetKit push tokens — add when FCM-driven reloads prove too slow.
- iOS in-widget reactions — add with a REST token bridge.
- Photos on the board, multiple boards per couple — add on demand.
- "1 Pro covers the couple" — owner chose per-user.

## 10. Owner-only steps

Spec §10: "Deploy rules + functions; upload APNs auth key; create the Firestore TTL policy if later wanted; Xcode push
capability." In detail:
1. Only after the CI job `firestore-rules` (T03) is green on the commit being deployed: deploy the functions, then
   the rules:
   `firebase deploy --only functions:onBoardWritten,functions:sweepBoards,functions:saveBoardKeepsake,functions:processAccountDeletion,firestore:rules`.
   `processAccountDeletion` (index.js l.125) is redeployed because T30 changes `accountDeletion.js`; it is the only
   trigger that runs `processAccountDeletion()`. Only then release the app build that uses the board.
2. Upload the APNs auth key (.p8) in Firebase console → Project settings → Cloud Messaging.
3. iOS:
   - Add firebase-ios-sdk (FirebaseCore, FirebaseAuth, FirebaseFirestore, FirebaseMessaging, FirebaseFunctions) to
     `iosApp/project.yml`.
   - Add `GoogleService-Info.plist`.
   - Wire real iOS sign-in + online pairing so `boardRelId` returns the real relId (until then the iOS board shows
     "not paired").
   - Enable the Push Notifications + Background Modes (remote notifications) capabilities in Xcode/the Apple
     Developer portal.
   - Build in Xcode and run `swift test` on macOS.
4. A Firestore TTL policy is NOT needed: per-element expiry is done by `sweepBoards`. Create one only if a whole-doc
   TTL is wanted later.
5. Device check: two paired Android phones.
   - Send from A → B gets a notification and a widget update within seconds, with the app in the background and after
     a reboot.
   - A widget reaction from B appears on A.
   - A free account cannot keep a Pro brush (it gets downgraded).
   - Content disappears after 24 h.

## 11. Execution log

| task | attempt | model | result | notes |
|---|---|---|---|---|
| — | — | — | owner approval | 2026-11-30: owner chose "Duyệt, code tiếp" (AskUserQuestion). Codex plan round 2 NOT finished (wrapper killed by low memory); owner approved without it |
| T00 | 1 | haiku | DONE | baseline 321 lines |
| T01+T02 | 1 | sonnet | DONE | :shared:testAndroidHostTest green: BoardModelsTest 6/0, StrokeCodecTest 8/0; golden vectors match |
| T03 | 1 | sonnet | DONE | static 5/0; emulator ran on host (`--project demo-inlove`), board.rules 15/0 incl. broad-grant mutant; A37 VERIFIED (List.join accepted) |
| T04+T05 | 1 | sonnet | DONE | 13/0. Known transient red: test/rateLimit.test.js #11 needs a callable per rateLimits key; `saveBoardKeepsake` callable arrives in T15 (W3). Accepted, no test edit |
| T06+T07+T08 | 1 | haiku | DONE | variable DancingScript TTF 133 KB; firebase-messaging BoM; MonetizationPolicyTest 5/0 |
| T09 | 1 | sonnet | DONE | PushTokenRegistrarTest 4/0 (app compiles with firebase-messaging) |
| T10 | 1 | sonnet | DONE | BoardPolicyTest 13/0 (`:shared:testAndroidHostTest` green, 43 board tests) |
| T11 | 1 | sonnet | DONE | BoardDiffTest 7/0, BoardExpiryTest 9/0 |
| T12 | 1 | sonnet | DONE | processBoardWrite 29 tests; `node --test test/board/` 45/0 (code written before tests: no RED run) |
| T13 | 1 | sonnet | DONE | boardMaintenance 8 tests; test/board 53/0 |
| T14 | 1 | sonnet | DONE | BoardFirestoreMapperTest 9/0, BoardWidgetCacheTest 8/0 (`:app:testDebugUnitTest --tests com.example.data.board.*`) |
| T16 | 1 | haiku | DONE | boardPolicyParity 16/0 (renamed from boardParity.test.js to the plan name) |
| T15 | 1 | sonnet | DONE | npm test 873/0 (incl. rateLimit #11, 23 boardRuntime, 9 fakeFirestore.board); lazy requires in index.js; Claude bumped gatePolicy.test.js GATES count 10 -> 11 (test outside T15's file list) |
| T17 | 1 | sonnet | DONE (Swift UNVERIFIED) | boardIosParity 5/0, check-ios-bridge OK; `swift test` not run (no macOS) |
| T18 | 1 | sonnet | DONE | CoupleBoardRepositoryTest 9/0 after Claude fix (TemporaryFolder used in class init -> `by lazy`) |
| T19 | 1 | sonnet | DONE | BoardBitmapRendererTest 6/0; A32 glyph check left for device |
| W3 | - | - | GREEN | `:app:testDebugUnitTest --tests data.board.* --tests BoardBitmapRendererTest` 36/0 |
| T30 | 1 | sonnet | DONE | accountDeletion RED then GREEN; npm test 875/0 |
| T23 | 1 | sonnet | DONE (Swift UNVERIFIED) | InLoveBoardWidget + WidgetBundle; gates 7/7 |
| T20 | 1 | sonnet | DONE | CoupleBoardWidgetProviderTest 7/0; tap sends target_tab=board, MainActivity handling left to T28 |
| T21 | 1 | sonnet | DONE | CoupleBoardViewModelTest 22/0 |
| T22 | 1 | sonnet | DONE (Swift UNVERIFIED) | 4 Board/*.swift + font/plist/entitlements/strings; gates 7/7; Claude fixed T17 BoardPolicy.swift emoji lists (tuple-in-array -> [String]) |
| W4 | - | - | GREEN (lint gap) | widget/VM/board tests 77/0; lint 0 errors / 147 -> Claude removed 3 UseKtx in BoardBitmapRenderer -> 144; the 2 above 142 are on no board-changed line (likely new dependency versions since 2026-11-25); recheck in T29 |
| T25 | 1 | sonnet | DONE | BoardPushHandlerTest 7/0 |
| T27 | 1 | haiku | DONE | AGENTS.md board bullets + guardrail 8; gates 7/7 |
| T24 | 1 | sonnet | DONE | CoupleBoardScreenTest 5/0; Claude fix: board VM moved from the activity store to a dialog-scoped ViewModelStore cleared on dispose, so the live listener stops when the dialog closes (unsent draft lost on close) |
| T26 | 1 | sonnet | DONE after Claude fix (Swift UNVERIFIED) | BLOCKED on private @EnvironmentObject in CoupleBoardView; Claude dropped `private` and added the showBoard sheet in InLoveIosApp.swift; uses BoardAppDelegate (plan said BoardPushRegistrar.AppDelegate); boardRelId = nil until iOS pairing C1 |
| W5 | - | - | GREEN | push/board/VM tests 34/0; lint 0 errors / 144 (unchanged from W4) |
| T28 | 1 | sonnet | DONE | BoardAuthSyncTest 9/0; ui.screens.* 181 tests / 1 failure = MainTabsScrollTest AppNotIdleException (pre-existing red since 2026-11-25, checked in T29); lint 0 / 144; no onNewIntent in MainActivity (standard launch mode, launch path only); cachedRelId = cache.read()?.relId |
| W6 | - | - | GREEN | see T28 |
| T29 | 1 | - | PARTIAL | run-all-gates 7/7 (qa 105/0, functions 875/0); schema-check OK; ios-bridge OK; rules tests 273 passing / 1 failing = users-entitlements "keeps pre-existing server fields" (same failure with HEAD firestore.rules, so pre-existing, not board); baseline diff: 100 changed paths, all named in this plan; full Gradle run KILLED by Claude Code low-memory reaper during :app:testDebugUnitTest (not a test failure), not restarted per harness rule; leftover Firestore emulator PID 30544 (~690 MB) from the first test:rules run still holds port 8080 (kill was refused by the permission classifier) |
| Codex r1 | 1 | gpt-6.1-sol | NOT RUN | Codex error: access token could not be refreshed (logged out / other account); loop stopped per rules, no self-review |

## 12. Revision r2 (Codex round 1)

All 19 round-1 findings were accepted (log: `docs/superpowers/reviews/2026-11-30-couple-board-log.md`). New tasks:
T00 (W0) and T30 (end of W4). No task was renumbered. Owner decisions D1-D4 are unchanged.

| # | finding | fixed in |
|---|---|---|
| 1 | BLOCKER: element ids with "." break field paths | A37; T03 (rules id regex + cases 14-15); T12 (`ID_RE`, invalid ids dropped); T15 (`toAdminUpdateArgs` with `FieldPath('elements', id)`) |
| 2 | Stale sanitize/sweep overwrites newer edits | T12 (patch from the CURRENT doc); T15 (`handleBoardWrite` / `sweepDoc` in transactions, interleaving tests, fake transaction retry) |
| 3 | Gate entry form + exact `gateFor` lines | T15 (`Object.freeze({ gate: 'vip' })`, the two adjacent `limit` / `const { tier } = await gateFor(...)` lines) |
| 4 | STORE_SECRETS not bound | T15 (`secrets: [...STORE_SECRETS]` on onBoardWritten + saveBoardKeepsake, static wiring test) |
| 5 | `sendEach` unbound | T15 (arrow adapter + `this`-dependent stub test) |
| 6 | Canonical schema + whole-doc size | T12 (canonical rebuild with defaults and required fields, whole-doc caps) |
| 7 | `at` renewal + future reactions | T12 (keep original `at`, integer timestamps, reaction `at` clamped to server time) |
| 8 | Stale fetch repopulates cache after sign-out/unpair | T14 (generation, `writeIfCurrent`, uid-checked `read`, `clear(onlyRelId)`); T18 (`BoardFetch` Found/Denied/Unavailable, no cache fallback); T25 (gen-guarded push handler); T28 (`BoardAuthSync`) |
| 9 | Expired content stays on a quiet widget/editor | T11/T17 (`expiredIds`, `nextExpiryMs`, `widgetTimeline`); T20 (expiry alarm); T21/T22/T24 (`renderNowMs` ticker); T23 (timeline entries per expiry, vector drawing) |
| 10 | Undo after a partner update deletes partner content | T11 (`rebase`); T21/T22 (rebase every undo/redo snapshot, history cleared after send) |
| 11 | 300 expired elements block new ones | T21/T22 (send drops expired ids and deletes expired stored ids; test from 300 expired) |
| 12 | No concrete repository test | T18 (`BoardFirestoreOps` lambdas + `CoupleBoardRepositoryTest`) |
| 13 | Rules never run behaviourally | T03 (CI job `firestore-rules`, broad-grant mutation case 15); §7 risk 3; §10 step 1 (deploy gated on that job) |
| 14 | Missing deps T10→T11, T12→T13 | Task table |
| 15 | NEW markers, abbreviated paths | Task table (all paths full, NEW marked) |
| 16 | T29 git status vs dirty tree | T00 (baseline status + hashes); T29 step 7 (diff against it) |
| 17 | Account deletion cleanup | T13 (`removeUserPatch`); T15 (`removeUserContent`); T30; Q4; §10 step 1 |
| 18 | Token registration on the initial signed-in callback | T28 (`BoardAuthSync.onAuth` registers on the first non-null uid, `BoardAuthSyncTest`) |
| 19 | T22 iOS keepsake, frame/background, undo/redo | T22 (VM undo/redo with rebase, frame/background pickers, keepsake callable); T17 (`BoardCGRenderer`, `BoardWidgetStore`) |

Behaviour changes worth noting at the gate:
- Undo/redo history is cleared after a successful send (SENT or QUEUED_OFFLINE), so undo can never delete what the
  partner already has.
- The iOS widget no longer reads a PNG; the app writes `board_widget.json` to the app group and the widget draws it
  with CoreGraphics per timeline entry (A39).
- A37 (rules `join`/`matches` id check) and A38 are UNVERIFIED here; each has a stated fallback.
