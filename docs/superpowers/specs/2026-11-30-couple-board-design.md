# Bảng Đen Đôi (Couple Board) — design spec

Date: 2026-11-30. Status: owner chose the options below on 2026-11-30 (AskUserQuestion).

## 1. Goal

Two partners who are paired online (`relationships/{relId}`, status ACTIVE) share one black board. Either one writes a
short note, draws by hand, or drops icons; the other sees it in the app and on a home-screen widget within seconds and
can edit it too. The partner can react with an emoji, like Instagram/Messenger Notes. Content disappears 24 h after it
was added. Pro users get premium brushes, colors, icons, frames and backgrounds, and can keep a board forever
("Lưu kỷ niệm"). Android and iOS. The backend validates, enforces Pro, cleans up expired content and pushes updates.

## 2. Owner decisions (2026-11-30)

| # | Question | Decision |
|---|---|---|
| D1 | Sync architecture | A: one Firestore doc per couple, vector strokes, sync on "Gửi", FCM/APNs push. No RTDB live strokes. |
| D2 | Pro scope | Per user. Pro unlocks what the sender creates. The partner can always view, react and edit everything. |
| D3 | iOS | Write the full iOS code (SwiftUI screen, widget, push) + swift tests; mark it UNVERIFIED (no macOS here). |
| D4 | Lifetime | Auto-delete 24 h after an element was added (Instagram Notes style). |

Derived decisions (mine, recorded as DECIDED):
- DECIDED: expiry is per element (`at` + 24 h), not per board, so a busy couple's board does not grow forever and old
  doodles fade out while new ones stay. Reactions also expire 24 h after they were set.
- DECIDED: Pro "Lưu kỷ niệm" copies the visible board into `relationships/{relId}/boardKeepsakes/{id}` with no expiry
  (callable, server-gated). Free users only have the live 24 h board. No separate free history list (YAGNI).
- DECIDED: icons and stickers are emoji (system emoji font on both platforms). No image assets, no download, and
  widgets render them as text. Free = 24 emoji, Pro = full catalog (~150 in themed packs).
- DECIDED: "nét chữ viết tay" = (a) freehand pen strokes and (b) a text element drawn in a bundled OFL handwriting font
  with Vietnamese support (Dancing Script or equivalent; license added to `docs/FONT_LICENSES_OFL.txt`).
- DECIDED: frames and backgrounds are drawn in code (border style + colors), not images. Free: 2 frames
  (`chalk_classic`, `none`) + black background. Pro: 10+ frames, 4+ backgrounds.
- DECIDED: brushes. Free: `pen`. Pro: `marker`, `neon`, `chalk`. Free palette: 6 colors, 2 widths. Pro: full picker, 5 widths.
- DECIDED: widget cannot take drawing or text input (platform limit). Android widget: board image + reaction buttons
  that write directly (broadcast → app process → Firestore). iOS widget: board image; tap opens the board screen.
  iOS in-widget reactions are skipped (would need Firebase inside the extension); add when there is a REST token bridge.

## 3. Why it is fast ("100x")

| Naive approach | This design |
|---|---|
| Upload a PNG per edit (~300 KB), partner downloads it | Vector strokes: quantized (0..1023), RDP-simplified, delta + varint, base64. A stroke ≈ 100–600 bytes |
| Write on every touch move | Local draft; one batched `update()` per "Gửi" (only changed elements as field paths) |
| Widget polls | Push (FCM data + visible notification) → receiver renders the widget bitmap locally from vectors |
| Redraw every stroke each frame | Committed strokes cached in one bitmap layer; only the active stroke is redrawn |
| Wait for server | Firestore local cache: own edits appear instantly and work offline; sync when back online |

## 4. Data model

`relationships/{relId}/board/current` (one doc):
```
schema: 1
rev: int                       // incremented by each client send
updatedBy: uid
updatedAt: serverTimestamp
frameId: string                // e.g. "chalk_classic"
background: string             // e.g. "black"
elements: map<id, Element>     // id = random 12-char
reactions: map<uid, { e: string(emoji), at: int ms }>
```
Element:
```
t: "stroke" | "text" | "icon"
by: uid, at: int ms (client clock), z: int
stroke: { c: "#RRGGBB", w: 1..5, b: "pen"|"marker"|"neon"|"chalk", p: base64 packed points }   // p <= 8 KB
text:   { s: string <= 120, x, y: 0..1023, size: 1..5, c: "#RRGGBB", f: "hand"|"serif" }
icon:   { k: emoji string, x, y: 0..1023, s: 1..5 (scale), r: -180..180 }
```
Limits: <= 300 elements, doc <= 300 KB (enforced by function; rules cap element count and key sets).
Merge: per-element last-writer-wins. A send writes `elements.<id>` for added/changed elements and
`FieldValue.delete()` for removed ones, so two partners editing different elements never overwrite each other.

`users/{uid}/pushTokens/{tokenId}`: `{ token, platform: "android"|"ios", updatedAt }`, owner-only.
`relationships/{relId}/boardKeepsakes/{id}`: frozen copy + `savedBy`, `savedAt`. Members read; only the function writes.

## 5. Shared logic (`:shared` commonMain `board/`)

Pure Kotlin, used by Android and (through the KMP framework) iOS:
- `BoardModels` (data classes + JSON via kotlinx-serialization), `StrokeCodec` (quantize, RDP, delta-varint-base64,
  decode), `BoardPolicy` (free palette, free emoji, free frames/brushes, limits, `isProElement`), `BoardDiff`
  (local draft vs synced base → patch of set/delete ids), `BoardExpiry` (visible elements at time T).
- The Node function keeps a JS copy of the Pro allowlists; a parity test reads the Kotlin source and compares.

## 6. Backend (`firebase/functions`)

- `onBoardWritten` (Firestore trigger on `relationships/{relId}/board/current`):
  1. Skip writes made by itself (`updatedBy == "server"`).
  2. Validate size/element caps; trim oldest elements if over.
  3. Pro enforcement: for elements changed in this write by the sender, if `isProElement` and the sender is not Pro
     (server entitlement, same evaluation as `gatePolicy`), downgrade them to free equivalents (pen, nearest free color,
     default frame) or drop Pro emoji. One admin update, `updatedBy: "server"`.
  4. Push: send FCM to the partner's tokens (`notification` + `data {type:"board", relId, rev}`), coalesced per board
     (max 1 push / 15 s via `rateLimit`), prune invalid tokens.
- `sweepBoards` (schedule, hourly): remove elements and reactions older than 24 h by server clock.
- `saveBoardKeepsake` (callable, App Check, gate `pro`): copy visible board to `boardKeepsakes`.
- Rules: board read/write only for active members; top-level keys allowlist; `elements.size() <= 300`; a client may
  change only its own `reactions.<uid>`; keepsakes read-only for members; `pushTokens` owner-only.

## 7. Android

- `data/board/`: `CoupleBoardRepository` (snapshot listener on the board doc while the app runs, send patch, react,
  cache the latest board JSON to a file for the widget), `PushTokenRegistrar`.
- `push/InLoveMessagingService` (new `firebase-messaging` dependency): on token → register; on `board` data →
  fetch board, cache, update the widget, show a notification ("Người ấy vừa viết lên bảng đen").
- `widget/CoupleBoardWidgetProvider` (RemoteViews): bitmap rendered by `BoardBitmapRenderer` at the widget size
  (capped, RGB 565/ARGB), 3 reaction buttons, tap → board screen.
- `ui/screens/board/`: editor (pen/eraser/text/icon/frame/background, undo/redo, Gửi), reactions bar, Pro lock badges
  that open the existing paywall, "Lưu kỷ niệm" (Pro). Entry point from Home.
- Ads: the board is a sacred zone (no ads).

## 8. iOS (UNVERIFIED on this machine)

- `iosApp/InLoveIos/Board/`: SwiftUI `CoupleBoardView` (Canvas), Firestore listener + send, emoji/text/pen tools.
- Push: FirebaseMessaging + APNs registration, token → `users/{uid}/pushTokens`; on board push → render PNG to the App
  Group + `WidgetCenter.reloadTimelines(ofKind:)`.
- `iosApp/InLoveWidget/`: new `InLoveBoardWidget` kind showing the PNG, tap → deep link to the board.
- Owner-only: upload an APNs key to Firebase, enable Push capability; `swift test` + Xcode build on macOS/CI.

## 9. Out of scope (skipped)

- RTDB live stroke streaming — add when "watch the partner draw live" is requested.
- iOS 26 WidgetKit push tokens — add when FCM-driven reloads prove too slow.
- iOS in-widget reactions — add with a REST token bridge.
- Photos on the board, multiple boards per couple — add on demand.
- "1 Pro covers the couple" — owner chose per-user.

## 10. Owner-only steps

Deploy rules + functions; upload APNs auth key; create the Firestore TTL policy if later wanted; Xcode push capability.
