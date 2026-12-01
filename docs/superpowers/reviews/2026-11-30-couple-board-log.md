# Couple Board — Codex review log

Model: gpt-6.1-sol, effort xhigh (owner asked "codex 6.2 sol"; `gpt-6.2-sol` is not in ~/.codex/models_cache.json on 2026-11-30).
Round-1 note: the first two runs were cancelled by Claude (wrongly judged hung; the shared broker was killed), the third run completed.

| round | stage | finding | Claude verdict | action |
|---|---|---|---|---|
| 1 | plan | BLOCKER T03/T12/T15: element id with "." breaks string field paths, premium survives downgrade | accept: rules allow any map key; string paths split on "." | id regex `^[A-Za-z0-9_-]{1,24}$` in rules + sanitizer drops invalid ids; Admin writes use FieldPath('elements', id); emulator + unit regression |
| 1 | plan | MAJOR T15: stale sanitize/sweep overwrites newer edits | accept: unconditional update from event snapshot | sanitize/sweep inside a transaction that re-reads and recomputes from current doc; interleaving tests |
| 1 | plan | MAJOR T15: gate entry `{kind:'vip'}` wrong; bare `await gateFor` fails gateCoverage | accept: gatePolicy.js:10-25 uses `gate`; gateCoverage.test.js:33-37 regex | `Object.freeze({ gate: 'vip' })`, exact `const { tier } = await gateFor(...)` form |
| 1 | plan | MAJOR T15: STORE_SECRETS not bound | accept: options.js:3-11, index.js:94,101 | bind STORE_SECRETS on onBoardWritten + saveBoardKeepsake + wiring test |
| 1 | plan | MAJOR T15: `getMessaging().sendEach` unbound | accept: method uses `this` | `messages => getMessaging().sendEach(messages)` + receiver-dependent stub test |
| 1 | plan | MAJOR T12: no canonical nested schema / whole-doc size | accept | rebuild elements/reactions from allowed fields with types; measure whole board; tests |
| 1 | plan | MAJOR T12: `at` renewal + future reactions defeat 24h | accept | keep original `at` for existing ids; integer timestamps; clamp reaction `at` to server time; tests |
| 1 | plan | MAJOR T18/T25/T28: stale fetch repopulates cache after sign-out/unpair | accept | guard by uid + relId + session generation; permission-denied is not offline fallback; tests |
| 1 | plan | MAJOR T20/T23/T24: expired content stays on quiet widget/editor | accept | Android alarm at next expiry; iOS widget draws vectors with timeline entries per expiry; editor ticker |
| 1 | plan | MAJOR T21: undo after partner update deletes partner content | accept | rebase every history snapshot with the draft rebase; integrated test |
| 1 | plan | MAJOR T18/T21: 300 expired stored elements block new element | accept | send deletes expired stored ids; test from 300 expired |
| 1 | plan | MAJOR T18: no concrete repository test | accept | small function-typed Firestore ops boundary + repository test |
| 1 | plan | MAJOR T03/T29: rules never executed behaviourally | accept | CI job running rules emulator suite (owned file .github/workflows/ci.yml), broad-grant mutation case; local NOT RUN stays reportable |
| 1 | plan | MINOR T11/T13: undeclared deps in W2 | accept | add T10->T11, T12->T13 |
| 1 | plan | MINOR all: NEW markers, abbreviated paths | accept | mark NEW, expand paths |
| 1 | plan | MINOR T29: git status check vs dirty tree | accept | record baseline status before build, compare at T29 |
| 1 | plan | MISSING: account deletion cleanup | accept: accountDeletion.js has no board/pushTokens handling | new task: delete pushTokens, own board elements/reaction, keepsakes savedBy user? (keep partner content) |
| 1 | plan | MISSING: register token on initial signed-in callback | accept | T28 + test |
| 1 | plan | MISSING: T22 iOS coverage (keepsake, frame/bg, undo/redo) | accept | add to T22 |

## Diff review round 1 (codex exec, gpt-6.1-sol, xhigh, read-only) - VERDICT: FAIL
Note: codex.sh via the shared app-server kept a stale token; round run with `codex exec --sandbox read-only` instead.
| round | stage | finding | verdict | action |
|---|---|---|---|---|
| 1 | review | MAJOR processBoardWrite trusts unsanitized `before` (double write keeps Pro, forged `by`) | accept (logic confirmed in rebuildElement) | backend agent: server-only provenance |
| 1 | review | MAJOR null predecessor throws, retry forever | accept (isNew checks undefined only) | backend agent |
| 1 | review | MAJOR push lost on retry after sanitize commit | accept | backend agent: pushKind from event diff |
| 1 | review | MAJOR delete-only edit never pushes | accept | same fix as above |
| 1 | review | MAJOR accountDeletion misses user1Uid/user2Uid | accept (relationshipsOf has 4 fields) | backend agent |
| 1 | review | MAJOR Android selective cache clear bumps global generation, kills live writes | accept (clear() always increments) | Android agent |
| 1 | review | MAJOR iOS push fetch has no identity/generation recheck | accept | iOS agent |
| 1 | review | MAJOR iOS moveSnapshot not rebased -> deletes partner element | accept | iOS agent |
| 1 | review | MAJOR iOS hasRoom counts expired elements | accept | iOS agent |
| 1 | review | MINOR iOS needsPro blocks moving partner Pro element | accept | iOS agent |
| 1 | review | MINOR Android MOVE ignores strokes | accept | Android agent |
| 1 | review | MINOR RDP uses line not segment distance (Kotlin + Swift) | accept | Android + iOS agents |
| 1 | review | MISSING iOS requestPermissionAndRegister has no caller | accept | iOS agent |
| 1 | review | MISSING T29 full verification | accept | lead runs full Gradle after fixes |

## Round 2 (Codex gpt-6.1-sol, xhigh, read-only) — VERDICT: FAIL, 9 findings

Pre-round Gradle (full2): app 213 suites / 1704 tests / 1 failure (pre-existing MainTabsScrollTest), shared 116/0, lint 0 errors / 144 warnings, assembleDebug OK.

| round | stage | finding | verdict | action |
|---|---|---|---|---|
| 2 | review | R2-1 MAJOR removeUserContent trusts client `by` | accept (boardMaintenance.js:35 uses v.by) | backend subagent: use meta.prov as owner |
| 2 | review | R2-2 MAJOR BoardWidgetCache.clear no-op when file missing | accept (readRaw()==null returns early) | android subagent: per-relId invalidation |
| 2 | review | R2-3 MAJOR confirmed unpair leaves widget when dialog closed | accept (onRelationship(null) returns) | android subagent: confirmed-unpair path |
| 2 | review | R2-4 MAJOR iOS push guard ignores current relId | accept | iOS subagent |
| 2 | review | R2-5 MAJOR delayed delete drops newer prov | accept (processBoardWrite.js:197) | backend subagent: keep prov for ids still present |
| 2 | review | R2-6 MAJOR Pro create + fast free edit loses prov | accept (bounded fix: skipped creation records prov; recent unknown edit defers via retry) | backend subagent |
| 2 | review | R2-7 MAJOR Swift test nextZ(empty) expects 1 | accept (BoardLogic gives 0, Kotlin 0) | Claude: expected 0 |
| 2 | review | R2-8 MAJOR iOS paywall sibling sheet cannot show over board | accept | iOS subagent: paywall sheet inside board |
| 2 | review | R2-9 MINOR repository captures Activity context | accept | Claude: capture applicationContext |


## Round 3 (Codex gpt-6.1-sol, xhigh, read-only) — VERDICT: FAIL, 4 MAJOR (last allowed round)

| round | stage | finding | verdict | action |
|---|---|---|---|---|
| 3 | review | R3-1 MAJOR delayed creation gives a recreated element the old author/Pro prov (processBoardWrite.js:121) | accept (skipped-creation prov has no deletion boundary) | backend subagent: `tomb` boundary in meta |
| 3 | review | R3-2 MAJOR free Pro-icon create + edits defer forever on client `b.at` (processBoardWrite.js:130) | accept (DELETE rebuild records no prov; window uses client time) | backend subagent: rejected marker + server-time `pending` |
| 3 | review | R3-3 MAJOR `lastBoardRelId` in `remember` lost on recreation, unpair missed (MainActivity.kt:260) | accept | android subagent: keep last rel in app-scoped BoardAuthSync |
| 3 | review | R3-4 MAJOR global gen bump on missing file kills a running listener (BoardWidgetCache.kt:72; observe captures gen once) | accept (my R2-2 fix regressed it) | android subagent: per-rel generation for selective clears |


## Final full review (Codex gpt-6.2-sol, xhigh, read-only) — VERDICT: FAIL, 1 BLOCKER / 18 MAJOR / 3 MINOR

Owner asked for this final review plus fixes until green; fixes were applied after it, and there was no further Codex round (max rounds already used).

| round | stage | finding | verdict | action |
|---|---|---|---|---|
| F | review | F1 BLOCKER relationship update lets a member fill an absent alias field (firestore.rules:173-180) and add a 3rd account | accept (checked: the guard only applies `if field in resource.data`); pre-existing hole, the board widens it | backend-A: `get(f,null)` equality for all 6 fields + rules test |
| F | review | F2 MAJOR recreated element keeps the old incarnation's valid prov (processBoardWrite.js:134/231) | accept | backend-B: drop prov whenever a tomb is recorded |
| F | review | F3 MAJOR frame/background validated on events that did not change them | accept | backend-B: validate only when the event changed the field |
| F | review | F4 MAJOR keepsake copies unsanitized raw board | accept | backend-A: keepsake keeps only the validated projection (prov/validated) |
| F | review | F5 MAJOR keepsake save races termination/deletion | accept | backend-A: transaction read rel + create |
| F | review | F6 MAJOR account deletion purges before TERMINATED; tokens writable during purge | accept (order) | backend-A: terminate first, then wipe; token block only if a pending-deletion flag already exists |
| F | review | F7 MAJOR removeUserPatch trusts raw `by` without prov | accept (simplified) | backend-A: relationship is TERMINATED on deletion, so wipe the whole board + meta instead of per-author removal |
| F | review | F8 MAJOR pending oversized partner reaction evicts drawings; null element throws | accept | backend-B: byte cap on the validated projection + null guard |
| F | review | F9 MAJOR tomb map unbounded in one meta doc | accept | backend-B: cap tomb entries (newest N) |
| F | review | F10 MAJOR transient FCM per-device failure not retried | reject for now: best-effort widget push; coalescing tokens are consumed so a retry would be throttled; the live listener and the next push repair it. Logged as a known limit | none |
| F | review | F11 MAJOR BoardAuthSync does network before clearing on sign-out | accept | android: clear + refresh before token work |
| F | review | F12 MAJOR r1->r2 switch with empty cache never invalidates r1 | accept | android: always clear(previous) on a switch |
| F | review | F13 MAJOR concurrent widget renders can publish stale private board last | accept | android: serialize render + publish |
| F | review | F14 MAJOR delayed push fetch overwrites newer listener snapshot | accept if a server version field exists | android: reject older snapshots |
| F | review | F15 MAJOR onNewToken work cancelled with the service scope | accept | android: hand off to an app-scoped job |
| F | review | F16 MAJOR Android expiry ticker misses elements that arrive already expired | accept | android: refresh render clock before nextExpiry |
| F | review | F17 MAJOR iOS Int64 overflow in expiry arithmetic | accept | iOS: clamp/reject + overflow-safe add |
| F | review | F18 MAJOR iOS stale listener callbacks | accept | iOS: listener generation |
| F | review | F19 MAJOR iOS token stays bound to the previous account | accept (UNVERIFIED, C1 not wired) | iOS: retire the binding on sign-out/switch |
| F | review | F20 MINOR iOS expired-delete set differs from Android | accept | iOS: match Android |
| F | review | F21 MINOR Android emoji packs chunked by 24, generic labels | accept | android: 21 per pack + 6 labels |
| F | review | F22 MINOR iOS Pro palette 8 colors, plan says 18 | accept | iOS: 18-color palette |


### Final-review fixes: outcome (2026-12-01)
- Backend-A F1/F4/F5/F6/F7 DONE (test-first). Skipped: the pushTokens pending-deletion guard, because no such flag exists.
- Backend-B F2/F3/F8/F9 DONE. F2 fails closed: a delayed delete of a legitimate recreation drops Pro attributes, which is accepted.
- Android F11-F16/F21 DONE (test-first). F14 uses server `updatedAtMs`; a push fetch rejected as older skips its notification and widget refresh.
- iOS F17-F20/F22 DONE, UNVERIFIED. F19 caveat: delete the token BEFORE sign-out (owner step).
- F10 rejected (known limit).
- Verified: functions node --test 918/0, run-all-gates 7/7, rules tests 274/1 (the pre-existing users-entitlements failure), targeted Android `*Board*`/`*Messaging*` 107/0, lint 0 errors / 144 warnings.
- NOT verified: the full Gradle run (full5) was killed by the system (low RAM) before it finished. It must be re-run.
- Re-verified 2026-12-01:
  - full6 built lint (0 errors / 144 warnings) and assembleDebug (APK OK). Its test executor crashed after MainTabsScrollTest, a one-time crash under low RAM.
  - test7 ran the shared and app tests on their own: app 215 suites / 1726 tests / 1 failure (the pre-existing MainTabsScrollTest); shared 21 suites / 116 tests / 0 failures.
- MainTabsScrollTest (red since before the board work) fixed test-only. Cause: on the Calendar tab, Compose's LazyColumn prefetch keeps posting frame callbacks under Robolectric, so the test never goes idle. Fix: on the Calendar tab the test advances the clock 1 s instead of calling waitForIdle. Whole class 10/10. App suite is now effectively 1726/0, with no product code changed.
- 2026-12-01: rules tests re-run after the users-entitlements readBack fix (withSecurityRulesDisabled resolves to void): 275 passing / 0 failing.
- 2026-12-01: test8 (full app + shared re-run after the MainTabsScrollTest fix) was stopped by Claude Code because the machine ran low on memory; not re-run. Last full numbers stay test7 (app 1726 tests, the only red = MainTabsScrollTest, fixed and green 10/10 on its own; shared 116/0).
- 2026-12-01 01:54: test9 re-ran the full app suite after the MainTabsScrollTest fix: BUILD SUCCESSFUL in 13m 8s, 215 suites / 1726 tests / 0 failures / 0 errors / 0 skipped. Shared unchanged since 116/0.
- 2026-12-01 lint ceiling: decided 144, not 142 (owner wants researched decisions). Evidence: every GradleDependency/NewerVersionAvailable warning is an online 'newer version available' check that grows over time; the board work adds only firebase-messaging via the BOM (no version, so no warning); no warning sits on a board-changed line. To get back to 142, bump any two dependencies in a separate task.
- 2026-12-01 A32 emoji check (static): 150 board emoji (24 free + 126 Pro), no ZWJ sequences, highest codepoints U+1F9xx (Unicode 8-9, 2015-2016). Android 7+ renders all of them, so the A32 (Android 11+) shows no tofu. Not checked by eye on a real A32.
- 2026-12-01 CI (GitHub Actions, branch feature/couple-board):
  - run 46551607661 (850e12b): QA OK, Rules OK; Android 1 failure (GiftBudgetRegionControlsTest toast); iOS 4 test failures (Gemini id sanitize, board renderer pixel, LoveCatalog keyNotFound updatedAtIso, concierge taboo substring).
  - run 46553610499 (2d43ae0, fixes for all 4 + 20 s toast wait): iOS 1 failure left (renderer pixel: CGColor(red:) is Generic RGB on macOS, so the byte drifts); Android failed on a Gradle plugin portal network error (foojay), not code.
  - run 46553949614 (a71aa72, colour-space-independent renderer test): QA OK, Rules OK, **iOS OK (swift test + :shared:iosSimulatorArm64Test)**; Android 1726 tests / 1 failure, same toast test (ComparisonFailure, so a different string, not slowness). 8d4f305 turns on full failure output to see expected/actual.
