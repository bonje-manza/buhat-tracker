# Test catalog

The list of tests we keep. Update it in the same change that adds, renames, or deletes a test.
A row without a class name is planned work, not coverage — treat it as a gap.

The automated device layer runs on the Gradle-managed Pixel 6 / API 35 emulator (`pixel6api35DebugAndroidTest`).

## Automated

| Area | Class | Layer | Guards | Added in |
|---|---|---|---|---|
| Tab navigation | `TabNavigationTest` (2 tests) | UI | Tabs switch screens; selected tab survives `recreate()` | Phase 0 |
| Content validation | `domain/ContentRulesTest` (10 tests) | unit | Blank/duplicate names, 200-char text cap, zero exercises, duplicate exercise, sets 1..10, reps 1..30, min <= max, RIR 0..5 | Phase 2 |
| Content repository | `data/ContentRepositoryTest` (15 tests) | data | Custom exercise/template round trip, premade read-only, duplicate, reorder/remove, archive hides but keeps template rows, delete archives a referenced exercise, cards carry counts and names, profile stats, preferences including notes/unilateral save for premade and custom rows through repository recreation, invalid preferences and missing exercise rejected, 2,000-character notes accepted and 2,001 rejected before any write, blank notes clear without snapshots or dirtying the session | Phase 2/11/17 |
| Content screens | `ui/ScreenTest` (14 tests) | UI | Workouts filter/create, validation messages, premade duplicate only, custom exercise create/edit/archive, referenced delete offers archive, profile persists and Settings opens, bottom tab labels fit at 1.3x, exercise-picker rows meet 48dp, premade exercise settings keep content read-only, custom menu keeps its actions and adds settings, Library notes follow premade/custom exercises into workouts across Activity recreation, multiline Unicode and exercise selection stay distinct, recreation cannot restore another exercise's note draft | Phase 2/7/12/17 |
| Session rules | `domain/SessionRulesTest` (11 tests) | unit | Prefill from the matching position, same-side current-session fallback, blank first time, opposite-side default, RIR default 2, working-index renumbering, set field bounds, non-finite weight rejected, elapsed formatting | Phase 3/19 |
| Rest timer rules | `domain/RestTimerTest` (8 tests) | unit | Per-type seconds, zero disables, remaining clamped at zero, elapsed deadline ignores wall-clock changes, ceil countdown format, m:ss format, per-exercise working override wins while warmup/failure stay global, null falls back and zero is kept | Phase 4/12 |
| Rest timer state | `data/RestTimerRepositoryTest` (12 tests) | data | Each type schedules its default, zero disabled, new set replaces, skip serializes with an in-flight set, finish/discard clear, end time survives repository recreate, finished sessions reject late sets, working override applies only to working sets, zero override starts no rest, archived rows stay in allExercises/observeExercise | Phase 4/12 |
| Rest timer alerts | `timer/RestTimerTest` (11 tests) | device | Ongoing countdown and exact alarm, stale completion/start/cancel ignored, completion notification and state clear, channel sound/vibration, direct alarm-usage sound/vibration alert when notifications are off, a muted, silenced, or missing completion channel falls back to the direct alert | Phase 4/7 |
| Rest timer screen | `ui/RestTimerTest` (10 tests) | UI | Rest card after a set, Skip clears it, `recreate()` restores it, finish/discard/discard-and-start cancel it, leaving Active/Workouts during writes preserves cleanup, zero-rest replacement cancels the prior alarm, expired cleanup preserves a newer rest, Settings defaults persist across recreate | Phase 4 |
| Rest permission recovery | `ui/RestPermissionTest` (1 test) | UI | Restoring an unprompted saved timer requests notification permission once, including screen re-entry; only Android's permission boundary is substituted | Phase 4 |
| Profile/settings store | `data/ProfileSettingsStoreTest` (5 tests) | data | Profile/settings persistence, notification permission requested once, settings save does not clear a running rest | Phase 1/4 |
| Session repository | `data/SessionRepositoryTest` (33 tests) | data | Template snapshot copy, template edit after start is invisible, one active session, warmup/working/failure positions, set validation, finish, warmups-only finish refused, discard cascades, repository recreation, finished-only history, bounded stays the latest overall plus the latest same-template session, reorder survives repository recreation and finish with sets/rest/template intact, invalid IDs and inactive sessions rejected, failed reorder rolls back all positions, finish waits for reorder, add/edit/remove/replace renumber positions and preserve logged sets, duplicates and inactive sessions rejected, every structure change and reorder sets the dirty flag, this-workout-only leaves the template alone, update rewrites a custom template in session order, copies a premade as `(copy)`/`(copy 2)`, recreates a deleted custom template or falls back to `(copy)` if the name was reused, excludes replaced rows, clears a dangling replacement link, treats a repeated finish as a no-op, and rolls back the whole finish when the template write fails | Phase 3/5/13/18 |
| Set edits | `data/SetEditTest` (4 tests) | data | Retype working to warmup renumbers, delete a middle set renumbers, retype warmup to working appends, weight/reps/RIR edit keeps the position | Phase 3 |
| Active workout | `ui/ActiveWorkoutTest` (31 tests) | UI | Log a working set and see the next position target, `recreate()` restore, zero-working-set finish offers discard, Resume prompt for a second start, empty state, idle rest card explains automatic start, design RIR hint, named 48dp numeric inputs including the editor, lb logging/targets/steps, mixed kg/lb exercises in one workout, target-card settings change unit mid-session while the logged kg and running rest stay put, live reorder preserves selection/sets/rest through Activity recreation and finish, Home shows finished order, template unchanged, single-row and in-flight arrows disabled, write failure is visible and retryable, a second move in the same frame is rejected instead of overwriting the first, notes save/cancel/recreate/follow into the next workout/clear while preserving unilateral, note cap blocks save without truncation, failed note save retains the draft for retry, switching exercises hides the previous note/settings while the new Room read is pending, add/edit/replace/remove mid-workout through the picker and prescription dialog, replace selects the new row and keeps both set groups in history, logged rows cannot be removed, finish offers the template prompt only when dirty, this-workout-only leaves the premade alone, update creates the premade copy, a failed save-back shows its error with the workout still active, and a finish failure without a structure change also shows its error | Phase 3/7/12/13/17/18 |
| Progression targets | `domain/ProgressionTest` (26 tests) | unit | No history, below range, mid-range, top of range, per-position independence, missing position fallback, any-workout vs same-template, same-template fallback, no-source null, bodyweight, lb top-of-range adds 5 lb, lb messages use pounds, lb bodyweight never adds weight, per-side numbering and lookup across repeated occurrences, unsided history excluded from side targets, flattening every occurrence by completion time | Phase 1/12/19/23 |
| e1RM and PRs | `domain/AnalyticsTest` (20 tests) | unit | Epley, strictly-greater PR chronology, ties are not PRs, window boundaries 28/30/90/365 days, warmups excluded, volume, best e1RM, heaviest-set tie by reps, session count, all-time seed stops a window-only PR, window plus seed equals the full-history stats, the Home clock follows a just-finished session but caps a far-future one at one day, Left/Right/unsided PRs and seeds are independent, selected-side stats/trend, each side counts as one set | Phase 1/5/19 |
| Units | `domain/UnitsTest` (9 tests) | unit | kg/lb round trip, 0.1 lb rounding, kg caps converted values at two decimals, pound round trip stays whole, height stays cm, effective unit uses override then global, weight increment is 2.5 kg or 5 lb | Phase 1/12/15 |
| Seeded content | `data/SeedTest` | data | 6 templates, total sets 9/16/17/13/12/16, exercise library present, seed idempotent | Phase 1 |
| Backup validation | `data/BackupTest` (34 tests) | unit | Captured phone backup round trip, export size guard accepts the limit and an injected limit, required nullable fields, strict field types, version/enums/ranges, UUIDs, references, duplicate names/IDs, timestamps, contiguous positions, deleted snapshots, oversized text, format-1 import defaults to null overrides and format-3 fields, format-2 defaults every format-3 field, format-2 override round trip, required override keys, invalid override values, format-3 round trip of notes/import key/replacement link/side, required format-3 keys, 2,000-char note cap, invalid side, duplicate import key, nonblank import keys with a 200-character cap, dangling replacement link | Phase 6/11/16 |
| Backup persistence | `data/BackupRepositoryTest` (10 tests) | data | All six tables plus profile/settings, file round trip into a fresh container including archived/custom rows, active guard, rejected files preserve data, actual SQLite failure rolls back, DataStore failure can retry, seed complete and rest cleared, exercise preferences saved through the repository including note/unilateral survive export/import, notes/unilateral/import key/replacement link/side survive export/import and reach full, per-exercise, latest, and dashboard history | Phase 6/11/16/17 |
| CSV reader | `domain/CsvTest` (8 tests) | unit | Quoted delimiter, escaped quote and multiline field stay in one record, BOM/CRLF accepted, empty fields and blank lines, unclosed quote reports its start line, an unescaped quote inside a quoted field stays literal, a raw quote that ends a Strong note keeps the following rows, escaped quote before a delimiter stays inside its field, files over 100,000 rows rejected | Phase 21 fix |
| Strong CSV parser | `domain/StrongCsvTest` (20 tests) | unit | Sanitized 33-workout export (2026-06-24..2026-08-30), RPE half-step table, rest/note rows never become sets, failure keeps reps and counts as working, blank weight/RPE, repeated exercise occurrences, note joins and workout-note conflicts, empty workouts skipped, duplicate identity rejected, unknown tag/distance/missing reps with row numbers, date/name/duration agreement, device-local dates, quoted semicolons/newlines, zero duration, forgotten durations longer than a day accepted up to a year, names and dates that would not survive a backup, durations over a year rejected, unescaped quote in a note keeps later workouts, capped and truncated error report | Phase 21 fix |
| Strong import repository | `data/StrongImportRepositoryTest` (12 tests) | data | Preview counts and exact-name preselect, append with sentinel snapshot/import key/notes/RIR/unsided sets, reimport skips all, overlap adds only new identities, two sources mapped to one exercise merge into one round-trippable card with all sets and notes, archived exercises are never auto-matched, custom exercise validation, unsupported row writes nothing, forced trigger rollback, active workout blocks, backup round trip plus history, >10-set prescription clamp keeps all 12 sets | Phase 21 |
| Strong import screen | `ui/StrongImportScreenTest` (5 tests) | UI | Settings entry opens the picker, preview maps an unmatched name then imports all 33 workouts with notes, reimport reports skipped duplicates and hides confirm, a warmup-only file reports skipped empty workouts, unsupported row shows its row error and writes nothing, active workout disables the entry. Only the system picker is substituted | Phase 21 |
| Room migrations | `data/MigrationTest` (4 tests) | data | 1->2 keeps rows and adds history indexes, 2->3 keeps rows and adds null override columns, 3->4 keeps every row and adds notes/unilateral/import/side defaults plus the unique import-key index, 1->3 runs the whole chain | Phase 6/11/16 |
| Settings controls | `ui/SettingsScreenTest` (7 tests) | UI | Live palette/system bars, kg/lb profile conversion without rounding drift, lb logging/editing preserves exact kilograms, previous source changes targets but not history, active session disables data actions, profile text over backup cap rejected, units card names both weight steps and the per-exercise settings location | Phase 6/7/12 |
| Backup screen | `ui/BackupScreenTest` (7 tests) | UI | Real file export/import, preview/cancel/replace, live profile reload, timer alarm cleanup, malformed/newer files and picker cancellation, visible write errors, import failure/retry survives recreation, export and import timeouts report and unlock the screen, the export cap fails before the chosen file is opened. Only system picker substituted | Phase 6 |
| Theme contrast | `ui/theme/ThemeContrastTest` (6 tests) | UI | Light and dark body/card/muted/inset/link/button/badge text >= 4.5:1; failure badge readable in dark and light; stat tile value readable in dark and light | Phase 7/24 |
| Finished history | `data/HistoryRepositoryTest` (6 tests) | data | Snapshot names/order, skipped exercises, warmups, active workouts excluded, reactive deletion cascade, recomputed PRs/profile totals, active-session deletion rejected with rest intact, selected read returns only a FINISHED session with its own timestamps, ordered occurrences, position, notes and import key, null for active/missing/deleted ids, repeated exercise occurrences stay separate | Phase 5/24 |
| Bounded history query | `data/ExerciseHistoryQueryTest` (6 tests) | data | Latest overall plus latest same-template session, collapse when the newest is both, active sessions excluded, a newer session without sets never hides the older one, the template subquery also skips a same-template session without sets, `finishedAt` ties break by session id | Phase 3/5 |
| Home dashboard | `data/HomeDashboardTest` (7 tests) | data | 200 old sessions stay counted in SQL while only the 90-day window loads, the statement log shows no full-history query, the SQL seed matches `e1rm()` including warmup/bodyweight/tie shapes, the all-time seed stops a four-week tie and deleting it makes the tie a PR, the DAO window and seed reproduce the full-history four-week stats on both sides of the prior-window boundary, a far-future session does not shift the recent four-week stats, SQL seeds separate Left/Right/unsided and preserve independent PRs, set counts and volume | Phase 5/19 |
| PR recompute | `data/PrRecomputeTest` (3 tests) | data | Editing a later set above and below the earlier record, deleting the record promotes the next set, importing a backup replaces every previous PR set | Phase 5 |
| Analytics fixtures | `ui/ProgressScreenTest` (17 tests) | UI | Log via UI feeds Home 106.7 kg/2160 kg/3 sets/1 PR, Home strength card carries the design "Est. 1RM" label, range changes and all-time PR badges, empty/range-empty, max-four recent chips, skipped-first default, selection handoff, archived bodyweight history, units/recreation, load-failure retry recovery, confirmed deletion recalculates, per-exercise lb in Progress/Home while volume stays global, archived exercise keeps its unit, latest-side default and independent side charts/stats, L/R history rows, bilateral controls hidden, workout history shows every finished workout with session/exercise notes, per-exercise units, PR badges, mode survival and deletion, replaced exercise occurrences stay separate with side labels | Phase 5/7/12/19/20 |
| Menu and validation | `ui/ScreenTest` | UI | Blank/duplicate names rejected, bounds enforced, zero-working-set finish prompts discard | Phase 2 |
| Unilateral logging additions | `ui/ActiveWorkoutTest` (40 total), `ui/ScreenTest` | UI | Settings switch enables independent targets from old unsided history and can return to bilateral; default alternation, manual selection resumes alternation after save, six logged sets finish both three-set prescriptions, same-side fallback, independent position targets/prefill/RIR, side selection survives recreation, editor preserves null or corrects side, side changes preserve set type, L/R rows, session and template `Sets/side` copy including archived rows | Phase 19 |
| Unilateral persistence additions | `data/SessionRepositoryTest` (35 total) | data | Each side stores independently with global completion indices, rest restarts after each side, changing side preserves the working index | Phase 19 |
| Last-session reference | `ui/ActiveWorkoutTest` (48 total) | UI | Read-only card below the target shows the source session's sets, same session as the target under both Previous-set settings, warmup and working rows with type and RIR, hidden when the source has no sets, effective unit, L/R working positions for both sides, collapse and Activity recreation, rows do not fill the form | Phase 23 |
| Workout summary totals | `domain/WorkoutSummaryTest` (5 tests) | unit | 4.9.6 fixture gives 3 exercises/6 sets/61 reps/1,940 kg, repeated occurrences count once, empty and warmup-only exercises are excluded, zero weight/reps still count, both sides count once each without a multiplier | Phase 24 |
| Workout summary screen | `ui/WorkoutSummaryScreenTest` (6 tests) | UI | History opens the saved summary and back keeps History mode, recreation, deletion while open shows missing, per-exercise override and global volume convert independently while stored kg stays, read failure and retry are distinct from missing, post-commit cleanup failure opens the saved summary and retry clears rest | Phase 24 |
| Finish summary navigation | `ui/ActiveWorkoutTest` (51 total), `ui/ProgressScreenTest`, `ui/RestTimerTest`, `ui/RestPermissionTest` | UI | Finish opens the exact saved workout's summary and back returns to Workouts, finish does not navigate unless the session is confirmed FINISHED, a double tap opens one summary, history reopens the same summary, rest tests follow the new destination | Phase 24 |

Phase 19 totals above supersede the earlier Active workout and Session repository counts. `ProgressScreenTest` also checks L1/R1/L2 history numbering with warmups excluded from positions. Existing format-3 backup tests cover side round trips without a format change. Phase 20 raises `ProgressScreenTest` to 17 with the Progress History mode. Phase 23 raises `ActiveWorkoutTest` to 48 and `ProgressionTest` to 26. Phase 24 raises `ActiveWorkoutTest` to 51, `HistoryRepositoryTest` to 6, and moves finish/discard tests in `ProgressScreenTest` and `RestTimerTest` to expect the Workout summary route before returning to Workouts.

## Manual, release checklist

Run on the test phone (SM-S711W) against the signed release build. The automated suite runs on the emulator above; these checks stay physical because the payoff per tester is low and the setup cannot be reproduced in an emulator.

- [ ] Rest alert fires within ±2 s with the screen locked; sound and vibration; Skip cancels it
- [ ] `scripts/verify-release.ps1` passes: invalid signing files fail, debug needs no key, signer matches the approved key, R8/resource shrinking ran, no INTERNET, backup disabled, version 5/1.2.0
- [ ] Notification permission denied: in-app timer still runs, hint shown once
- [ ] Airplane mode: full app usable; `adb shell dumpsys package com.buhat.tracker | findstr INTERNET` shows nothing
- [ ] Signed release installed over the previous versionCode: data survives
- [ ] 1.3x font scale, long exercise/template names, empty states, 48dp touch targets
- [ ] Bench Press in lb and Leg Extension in kg: input, target, logged rows, past workouts, and that exercise's Progress chart use the chosen unit while volume stays global
- [ ] One exercise with a working-rest override: warmup and failure use the global rest, working uses the override
- [ ] Reorder or change the exercises in an active workout, kill its process, relaunch, and verify order plus the finish prompt. Automated tests cover Room rows, repository recreation, and Activity recreation, not an actual process kill.
- [ ] Export on the phone, clear app data, import, counts and values match the hand-computed fixture
- [ ] Import a format-1 backup: both exercise overrides and every format-3 field default to null or false

## Deliberately not tested

Rare, mostly unrecoverable in v1, and expensive to automate for a user base of a few friends on a handful of phones:

- Reboot or clock change during a rest timer
- Storage permission revoked mid export/import
- The 20 MB import size cap
- OEM battery tuning beyond the test phone
- Localization (English only in v1)
- Chart pixel output (assert the text summary instead)

## Keep or delete

Delete when:

- The behavior no longer exists in the app.
- Another test asserts the same values against the same inputs.
- It only checks a framework (Compose renders text, Room stores a row).

Never delete:

- Import/export data loss
- Progression targets
- Analytics math
- Permission and network checks

## When to run

| Trigger | Run |
|---|---|
| Feature complete | New feature test first, then the full suite |
| Bug fix | Regression test that failed before the fix, then the full suite |
| Before a release APK | Full suite, then the manual checklist above |
| AGP / Kotlin / Compose / Room upgrade | Full suite |
| Change to shared domain or data code | Full suite |
| Debugging one failure | `-Feature <class>` or `-Layer <layer>`, then the full suite before claiming done |

## Updating the runner

`scripts/run-e2e.ps1` changes only when a layer is added (for example a web client, out of scope for v1). For a new test, add a row here instead. If you feel like editing the script per feature, use `-Feature` instead.
