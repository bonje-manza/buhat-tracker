# Phase 24 Workout Summary Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Finish opens the exact saved workout's detailed summary, and History can reopen it later.

**Architecture:** Read one FINISHED session through the existing `FinishedWorkout` relation, derive totals with one pure helper, render a read-only Compose route, and own the finish callback above `ActiveSession` so Room's FINISHED emission cannot cancel navigation.

**Tech Stack:** Kotlin, Compose, Room, Navigation Compose, JUnit4, Compose UI test.

**Spec:** `planning/buhat-tracker-roadmap.md`, sections 4.9.1, 4.9.2, 4.9.6, Phase 24.

## Global Constraints

- No schema, DAO entity, DataStore, or backup format change.
- No new dependency.
- Warmups appear in the record but are excluded from totals.
- Duration is frozen from `startedAt`/`finishedAt`; never the summary open time.
- Volume converts once to the global unit; per-set weights use each exercise's effective unit.
- A missing/deleted/ACTIVE id never falls back to another workout.
- Both successful finish choices open the same summary. Failed commit or discard opens none.
- History mode and expansion survive the summary round trip.

## Review Focus

- Repeated exercise occurrences must stay separate in the list and count once in exercises.
- Left and Right rows count separately in sets/reps/volume with no unilateral multiplier.
- Zero-rep and zero-weight rows still count as sets/reps and add zero volume.
- A post-commit rest-cleanup failure must open the summary with a warning, not claim the workout was lost.
- Repeated finish taps must open the summary once.

---

### Task 1: Pure totals helper

**Files:**
- Create: `app/src/test/java/com/buhat/tracker/domain/WorkoutSummaryTest.kt`
- Create: `app/src/main/java/com/buhat/tracker/domain/WorkoutSummary.kt`

**Interfaces:**
- Produces: `data class WorkoutSummaryTotals(val exerciseCount: Int, val setCount: Int, val reps: Long, val volumeKg: Double)`
- Produces: `fun workoutSummaryTotals(exercises: List<HistoryExercise>): WorkoutSummaryTotals`

- [x] **Step 1: Write the failing test** with the 4.9.6 fixture (3 exercises, 6 sets, 61 reps, 1940 kg), plus repeated exercise IDs, repeated set IDs, zero weight/reps, and empty rows.
- [x] **Step 2: Run `.\gradlew.bat testDebugUnitTest --tests com.buhat.tracker.domain.WorkoutSummaryTest --console=plain`; expect unresolved reference.**
- [x] **Step 3: Implement the helper** by filtering `setType.countsForProgression`, summing `reps.toLong()`, summing `weightKg * reps`, and counting distinct exercise ids with eligible sets.
- [x] **Step 4: Re-run the test; expect PASS.**
- [x] **Step 5: Commit.**

### Task 2: Selected FINISHED workout read

**Files:**
- Modify: `app/src/main/java/com/buhat/tracker/data/local/BuhatDao.kt`
- Modify: `app/src/main/java/com/buhat/tracker/data/BuhatRepository.kt`
- Modify: `app/src/main/java/com/buhat/tracker/domain/Models.kt`
- Modify: `app/src/androidTest/java/com/buhat/tracker/data/HistoryRepositoryTest.kt`

**Interfaces:**
- Produces: `fun BuhatDao.observeFinishedWorkout(id: String): Flow<FinishedWorkout?>`
- Produces: `fun BuhatRepository.finishedWorkout(id: String): Flow<HistorySession?>`
- Produces: `HistorySession.startedAt: Long` (defaults to `finishedAt`)
- Produces: `HistoryExercise.sessionExerciseId: String` (defaults to empty)

- [x] **Step 1: Write failing data tests** for: selected id returns its own timestamps and occurrence ids; a second finished workout never leaks; ACTIVE, missing, and deleted ids return null; repeated exercise occurrences stay separate; notes survive.
- [x] **Step 2: Run `run-e2e.ps1 -Feature com.buhat.tracker.data.HistoryRepositoryTest`; expect compile failure for `finishedWorkout`.**
- [x] **Step 3: Add the FINISHED-only relation query and repository mapping**, including `startedAt` and `sessionExerciseId`, ordered by position and completion time.
- [x] **Step 4: Re-run the class; expect PASS.**
- [x] **Step 5: Commit.**

### Task 3: Summary screen and route

**Files:**
- Create: `app/src/main/java/com/buhat/tracker/ui/screens/WorkoutSummaryScreen.kt`
- Modify: `app/src/main/java/com/buhat/tracker/ui/BuhatApp.kt`
- Modify: `app/src/main/java/com/buhat/tracker/ui/screens/ProgressScreen.kt`
- Create: `app/src/androidTest/java/com/buhat/tracker/ui/WorkoutSummaryScreenTest.kt`

**Interfaces:**
- Consumes: `finishedWorkout`, `workoutSummaryTotals`, `workingPositions`, `HistorySetLine`.
- Produces: route `workout-summary/{sessionId}?cleanupFailed={cleanupFailed}`.
- Produces: `WorkoutSummaryScreen(repository, sessionId, cleanupFailed, onBack)`.

- [x] **Step 1: Write failing UI tests** for: summary after finish shows name, date, 45:00 duration, 3/6/61/1940 totals, all eight set rows, both notes, L/R and RIR; recreation keeps the route; deleting the workout while open shows the missing state; History > View summary opens it and back keeps History mode.
- [x] **Step 2: Run `run-e2e.ps1 -Feature com.buhat.tracker.ui.WorkoutSummaryScreenTest`; expect missing route/screen.**
- [x] **Step 3: Implement the screen and route**, with loading, error/retry, missing, and data states.
- [x] **Step 4: Re-run the class; expect PASS.**
- [x] **Step 5: Commit.**

### Task 4: Finish ownership above ActiveSession

**Files:**
- Modify: `app/src/main/java/com/buhat/tracker/ui/screens/ActiveWorkoutScreen.kt`
- Modify: `app/src/androidTest/java/com/buhat/tracker/ui/ActiveWorkoutTest.kt`
- Modify: `app/src/androidTest/java/com/buhat/tracker/ui/RestTimerTest.kt`

- [x] **Step 1: Update finish tests first**: both finish-prompt branches open one summary; commit failure opens none; repeated taps open one; success returns to Workouts after closing; cleanup failure opens summary with `summary-cleanup-error`.
- [x] **Step 2: Run the finish subset; expect old active-empty behavior to fail.**
- [x] **Step 3: Hoist finish/discard state and the finish coroutine to `ActiveWorkoutScreen`**, pass callbacks into `ActiveSession`, guard in-flight taps, and treat a FINISHED session after an exception as a saved workout with a cleanup warning.
- [x] **Step 4: Re-run `ActiveWorkoutTest` and `RestTimerTest`; expect PASS.**
- [x] **Step 5: Commit.**

### Task 5: Test catalog and full verification

**Files:**
- Modify: `.opencode/skills/e2e-testing/references/test-catalog.md`

- [x] **Step 1: Add the new unit, data, and UI coverage to the catalog.**
- [x] **Step 2: Run the full suite: `powershell -NoProfile -ExecutionPolicy Bypass -File .opencode/skills/e2e-testing/scripts/run-e2e.ps1`.**
- [x] **Step 3: Read the output; record counts and confirm 0 failed, 0 skipped, no INTERNET permission.**
- [x] **Step 4: Commit.**
