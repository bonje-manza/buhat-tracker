# Active Last-Session Reference

## 1. Status, goal, and success criteria

**Status:** Implemented and verified on 2026-12-08. Full suite passes: 166 unit tests and 281 device tests, 0 failed, 0 skipped. The Phase 3 visual check remains before release.

**Goal:** While a workout is active, the selected exercise shows a read-only card with every set logged for that exercise in the finished session that supplies the next target. The card lets you choose a warmup weight and a working weight by looking at what you actually lifted last time.

**Success criteria:**

1. The card appears below the target card when the source session has at least one logged set for the selected exercise. It is absent otherwise.
2. The header reads "Last session" and shows the source date (`MMM d, yyyy`) and template name.
3. Each row shows the set type, weight × reps in the exercise's effective unit, RIR when present, and a side with working position (`L1`, `R2`) for unilateral working and failure sets.
4. The source session is the same one `sourceSetForPosition` uses, under either Previous-set setting.
5. The card is expanded by default when an exercise is selected. A 48dp header toggles it, and the choice survives Activity recreation for that session.
6. Rows are read-only. Tapping one does not change the logging form.
7. No Room schema, DAO, repository, DataStore, or backup format change.

## 2. Scope

**Included**

- A last-session reference card on the Active workout screen for the selected exercise.
- Warmup, working, and failure sets from that session, in completion order.
- Both sides for unilateral exercises.
- Date and template name in the header.
- Collapse and expand.

**Excluded**

- Tap-to-fill or any other row interaction.
- More than one previous session, trends, or a session picker.
- Changing target calculation, prefill, working positions, or warmup behavior.
- Changes to Progress, Home, Workouts, the set editor, or history screens.
- New persistence, settings, imports, or exports.
- Localization.

## 3. Decisions and rationale

| Decision | Basis | Reason |
|---|---|---|
| Source session = the session that feeds the target | User-confirmed (Q1 A) | Reference and target cannot disagree |
| Separate card below the target card | User-confirmed (Q2 B) | Keeps the target card focused; reference visible without a tap |
| Expanded by default with a collapse toggle | User-confirmed (Q2 B) | Glanceable during weight entry; collapsible once the weight is chosen |
| Read-only rows | User-confirmed (Q3 A) | Delivers the requested display without overwriting typed values |
| Both sides shown for unilateral exercises | User-confirmed (Q4 A) | Full last-session record; L/R labels remove ambiguity |
| Header shows date and template name | User-confirmed (Q2 B) | Makes the source session obvious |
| Card hidden when there is no source session or no sets | Assumption | Avoids an empty card; the target card already explains a first-time exercise |
| Rows include warmups and use completion order | Derived from request | Warmup reference is the primary use case; order matches what happened |
| Side and working position labels only for sided sets | Assumption, matches Progress history | Reuses the existing `L1`/`R1` convention |
| Weight uses the exercise's effective unit | App convention | Bench in lb and Leg Extension in kg must render correctly |
| Collapse state is per active session and exercise | Assumption | Prevents one exercise's collapsed state from hiding another's reference |

## 4. Implementation plan

### 4.1 User flow

1. Start a workout from a template.
2. Active shows the exercise chips, rest card, target card, then the new "Last session" card.
3. The card lists the source session's warmups and work sets for the selected exercise. Long lists stay inside the card; the page scrolls as it does now.
4. Toggle the header to collapse the rows. Switching exercises shows that exercise's reference, expanded.
5. A first-time exercise shows no card. The target card still reads "First time. Set your working weight."
6. Changing the exercise's unit changes both the target and the reference rows.

### 4.2 Technical approach

**Domain (`app/src/main/java/com/buhat/tracker/domain/Progression.kt`)**

- Extract the session-selection block from `sourceSetForPosition` into:
  ```kotlin
  fun sourceSessionFor(
      history: List<HistorySession>,
      exerciseId: String,
      source: PreviousSetSource,
      templateIdSnapshot: String,
  ): HistorySession?
  ```
  Behavior stays identical: sort by `finishedAt` descending; for `SAME_TEMPLATE`, prefer the latest session matching the template snapshot, then fall back to the latest overall; for `ANY_WORKOUT`, use the latest overall.
- `sourceSetForPosition` delegates to `sourceSessionFor`, then applies the existing filtering, per-side numbering, and last-set fallback. No behavior change.
- Add:
  ```kotlin
  fun exerciseSetsInSession(session: HistorySession, exerciseId: String): List<LoggedSetRecord>
  ```
  Flatten every occurrence of the exercise in the session, include all set types and sides, and sort by `completedAt`. This mirrors `sourceSetForPosition`'s flattening so repeated exercise occurrences are handled.

**UI (`app/src/main/java/com/buhat/tracker/ui/screens/ActiveWorkoutScreen.kt`)**

- Compute the reference from the existing `history` flow; no new repository call or query:
  ```kotlin
  val referenceSession = selected?.let {
      sourceSessionFor(history, it.exerciseId, settings.previousSetSource, session.templateIdSnapshot)
  }
  val referenceSets = remember(referenceSession?.id, selected?.exerciseId) { ... }
  ```
- Insert the card after the target-card block and before the logged-sets card.
- Card structure:
  - `BuhatCard(Modifier.testTag("last-session-card"))`.
  - Header row with `heightIn(min = 48.dp)`, `clickable`, test tag `last-session-toggle`, and a content description that flips between "Collapse last session" and "Expand last session".
  - Header text: "Last session" (`titleMedium`) and `"${workoutDate(session.finishedAt)} · ${session.templateNameSnapshot}"` (`bodyMedium`, `onSurfaceVariant`) with test tag `last-session-meta`.
  - Chevron text (`▾` / `▸`) at the end.
  - Rows only while expanded, each with `semantics(mergeDescendants = true)`, test tag `last-session-set-<n>`, and the same visual language as Progress history: optional side and position label, `SetTypeBadge`, `formatWeight(set.weightKg, unit) × reps`, and `RIR <label>` when non-null.
- Compute side positions once per render with the existing `workingPositions` logic. Promote `workingPositions` from private to internal in `ProgressScreen.kt` and reuse it; no behavior change there.
- Promote `workoutDate` from private to internal in `ProgressScreen.kt` and reuse it; no behavior change there.
- Expanded state: `rememberSaveable(session.id, selected?.exerciseId) { mutableStateOf(true) }`. Selecting another exercise resets to expanded.
- Rows use the already-computed `unit` (exercise override, global fallback).

### 4.3 Edge cases

- **Only warmups in the source session:** the card shows them. The target still has no source working set and reads "First time. Set your working weight."
- **Requested position missing:** the card shows every set anyway; the target keeps its existing last-set fallback.
- **Repeated exercise occurrences in the source session:** sets from all occurrences appear in completion order, matching `sourceSetForPosition`.
- **Unilateral:** both sides appear. Sided working and failure rows read `L1`, `R2`; sided warmups read `L`, `R`. Unsided legacy or imported sets show no side label.
- **Import as source:** unsided sets render normally; no L/R label.
- **Bodyweight:** weight 0 renders through `formatWeight` as the app does elsewhere.
- **Missing RIR:** the RIR label is omitted.
- **Archived/deleted exercise:** history comes from snapshots, and the unit falls back to the global setting via the existing `exerciseRow` handling.
- **Process death:** the card recomputes from Room flows; the collapse state restores with saved Activity state.
- **No writes:** the card never mutates Room or DataStore.

### 4.4 Validation approach

**Unit tests (`ProgressionTest`)**

- `sourceSessionFor`: latest overall for `ANY_WORKOUT`; latest matching template for `SAME_TEMPLATE`; fallback when no template match; no match returns null.
- `exerciseSetsInSession`: includes warmups and failure sets, preserves completion order, flattens repeated occurrences, keeps both sides, and ignores other exercises.
- Existing target tests remain unchanged and pass.

**Device tests (`ActiveWorkoutTest`)**

- Seed a previous Bench Press session with warmups (for example `40 kg × 10`, RIR 4) and three working sets. Assert the card exists, the header names the source template, and all rows appear in order with RIR.
- Assert a first-time exercise shows no `last-session-card`.
- Assert the reference matches the target when Previous-set is `Same template`, and follows the latest workout under `Any workout`.
- Assert lb display on an exercise with a lb override.
- Assert unilateral rows show both sides and `L1`/`R1` labels.
- Assert collapse hides rows and expand restores them; assert the state survives Activity recreation.
- Assert rows are not clickable: tapping a row leaves `weight-input` unchanged.

**Commands**

- Unit: `.\gradlew.bat testDebugUnitTest --console=plain`
- Full suite: `powershell -NoProfile -ExecutionPolicy Bypass -File .opencode/skills/e2e-testing/scripts/run-e2e.ps1`

## 5. Phase-by-phase roadmap

### Phase 1 - Shared source-session rule

**Outcome:** One resolver decides the source session for both the target and the reference, with no change to target behavior.

**Prerequisites:** None.

**Work**

- [x] Add `sourceSessionFor` to `Progression.kt` and refactor `sourceSetForPosition` to use it.
- [x] Add `exerciseSetsInSession`.
- [x] Add unit tests for source selection, fallback, and set flattening.
- [x] Confirm no caller signature changes outside the domain.

**Acceptance checks**

- `sourceSetForPosition` produces identical results in every existing unit and device test.
- `ANY_WORKOUT`, `SAME_TEMPLATE`, and the template fallback each resolve the documented session.
- `exerciseSetsInSession` includes warmups and failure sets, merges repeated occurrences, sorts by completion time, and returns both sides.
- `.\gradlew.bat testDebugUnitTest --console=plain` passes.

### Phase 2 - Last-session card on Active

**Outcome:** The card is visible, readable, collapsible, and scoped to the selected exercise.

**Prerequisites:** Phase 1.

**Work**

- [x] Promote `workoutDate` and `workingPositions` to internal in `ProgressScreen.kt`.
- [x] Compute `referenceSession` and `referenceSets` from the existing `history` flow in `ActiveSession`.
- [x] Add the `LastSessionCard` composable and insert it below the target card.
- [x] Add the tested tags: `last-session-card`, `last-session-toggle`, `last-session-meta`, `last-session-set-<n>`.
- [x] Make rows read-only with merged semantics and a 48dp toggle header.
- [x] Add the device tests listed in 4.4.
- [x] Add the new tests to `.opencode/skills/e2e-testing/references/test-catalog.md`.

**Acceptance checks**

- A previous session with warmups and working sets shows every row under "Last session" with the correct date and template name.
- The card uses the same session that produced the current target under both Previous-set settings.
- The card is hidden with no history and for an exercise with no logged sets in the source session.
- The exercise's effective unit is used for every row.
- Unilateral rows show both sides with `L1`/`R1` labels; unsided rows show none.
- Collapse hides rows, expand restores them, and the state survives Activity recreation.
- Tapping a row does not change the weight or reps fields.
- The full suite passes with no regressions.

### Phase 3 - Visual and release verification

**Outcome:** The card holds at phone size and does not disturb existing flows.

**Prerequisites:** Phase 2.

**Work**

- [ ] Check dark and light themes at 1.0x and 1.3x font scale on the managed Pixel 6 / API 35 emulator.
- [ ] Check a long template name and a long exercise set list; confirm the header chevron stays visible and rows scroll with the page.
- [ ] Confirm the full suite still reports zero failures and no INTERNET permission.
- [ ] Bump the version only if this ships in a release; no schema or backup change is required.

**Acceptance checks**

- The target, rest, logged-sets, and logging cards keep their current behavior and order.
- The card does not clip text or overlap the bottom bar at 1.3x font scale.
- The 48dp toggle meets touch-target guidance.
- No database, DataStore, bootstrap, or backup files changed.

## 6. Dependencies, remaining uncertainties, and next step

**Dependencies**

- Phase 2 depends on Phase 1.
- Phase 3 depends on Phase 2.
- Phases 1 and 2 both touch `Progression.kt` and `ActiveWorkoutScreen.kt`; land them serially.

**Remaining uncertainties**

None block the work. Assumptions to revisit if the result feels wrong: hiding the card with no history, expanded-by-default state, and showing both sides at once.

**Recommended assumptions not revisited**

- No tap-to-fill in this version.
- The reference is one session only.
- Collapse state resets to expanded when switching exercises.

**Next step**

Phases 1 and 2 are complete. Next is Phase 3: the 1.0x and 1.3x font-scale visual check in dark and light themes, then the release decision.
