# Buhat Roadmap

## 1. Status, goal, and success criteria

**Current status (2026-12-27):** Phases 0–28 are complete through release 1.3.0. Phases 29–35 are implemented and validated on the API 35 emulator. The full isolated suite passed on 2026-12-27: 196 unit tests and 376 device tests, 0 failed, 0 skipped. Physical-phone and signed-release upgrade checks remain open.

**Start here in a fresh session:** Phase 35 emulator validation is complete. Read the Phases 29–35 decisions in section 3, the rules in section 4.10 and the Phase 29–35 results. Section 4.10 uses the 1.3.0 baseline at `5d08639`. Section 4.9 describes the earlier baseline at `d0455be`. See Phase 28 for release evidence and the exported APK. Remaining checks are physical-phone use and a signed-release upgrade/restore.

**Review follow-up:** Phase 32 tests cover repeated historical warm-ups with distinct IDs. Phase 33 covers template fallback and unmatched sides when counting stalls. A latest finished workout with only warm-ups for the exercise can still hide arrows and improved-set suppression. Fixing it changes the existing reference lookup.

**Release 1.3.0 baseline:** The owner reported all manual checks passed on 2026-12-19: manual checks 10-19, the visual pass, physical-phone process kill/rest/vibration, the real Strong export, and real social-app single- and multipage sharing. The signed `versionCode 6` / `versionName 1.3.0` build passes the release verifier (approved signer, R8, resource shrinking, backup disabled, non-debuggable, no INTERNET, no broad storage permission). Latest full run (2026-12-19): 171 unit tests and 319 device tests, 0 failed, 0 skipped. A same-key install of the release over a code 5 build on the API 35 emulator showed the one-time update prompt and kept the profile and weight. Baseline recorded on 2026-11-08: 101 unit tests and 181 device tests, 0 failed. Rerun both suites before and after each phase.

**Goal:** A private, offline Android strength log for you and your friends. Each install owns its data. You train from premade or custom templates, log every set with weight, reps, RIR, and type, get per-set double-progression targets, run a rest timer, and review e1RM progress. Any exercise can show and accept its own weight unit and its own working rest, and exercises can be reordered during an active workout. Each exercise can carry a persistent note and a unilateral flag. Exercises can be added, edited, replaced, or removed during a workout, with an optional template save-back at finish. Data moves by JSON export/import, and Strong CSV exports can be imported. Progress can show whole workouts. Delivery is a signed APK.

**Users:** You and a small group of friends. No accounts, no shared server, no cross-device sync.

**Design source:** `docs/design/home-profile.png`, `workouts.png`, `active-workout.png`, `progress.png`, `settings.png`. These are the visual reference for every screen.

**Success criteria:**

1. A fresh install shows 6 premade templates and a seeded exercise library, fully usable in airplane mode.
2. A custom exercise and custom template can be created, edited, reordered, and used in a session.
3. A session logs warmup, working, and failure sets with weight, reps, and RIR. Each working-set position gets its own next target from its own history. The active session, logged sets, and rest timer survive app process death.
4. Rest timer auto-starts after a set, continues with the screen off or app backgrounded, and alerts at zero within ±2 seconds on the test phone. Skip and finish cancel it.
5. Finishing a workout writes history. Home and Progress show hand-verifiable e1RM, volume, working-set, session, and PR numbers. Warmups are excluded.
6. Export to JSON, clear app data, import, and get identical profile, settings, exercises, templates, sessions, and sets. Invalid or newer files leave existing data unchanged.
7. A signed release APK installs and runs on the test phone. The manifest has no INTERNET permission.
8. All five designs are implemented in dark and light themes at phone size, with readable contrast and 48dp touch targets.
9. Any exercise, premade or custom, can override the global kg/lb setting. Bench Press in lb and Leg Extension in kg display and accept the right unit in Active Workout, target messages, logged sets, past workouts, and that exercise's Progress chart. Stored weights stay kilograms, and aggregate volume and body weight stay in the global unit.
10. Any exercise can override its working rest. The override applies after a working set; warmup and failure rests keep the global defaults. Changing it mid-workout affects the next set, not a running timer.
11. Exercises can be reordered inside an active workout. The new order survives process death and appears in the finished workout. The template changes only when the finish prompt chooses Update template.
12. Each exercise has one persistent, editable note that follows it into future workouts.
13. Exercises can be added, edited, replaced, or removed during a workout. Completed sets stay under the exercise that was actually performed.
14. Finishing a workout with structural changes asks whether to update the template. Updating a premade creates an editable custom copy. Choosing "This workout only" leaves the template unchanged.
15. A unilateral exercise records Left and Right independently for weight, reps, RIR, and progression targets. Rest starts after each side. Each side counts as one set.
16. Progress offers Exercise progress and Workout history modes. Workout history shows complete sessions without choosing an exercise first.
17. Strong-exported workouts can be imported from a CSV file with preview, duplicate skipping, exercise mapping, RPE-to-RIR conversion, and notes.
18. Imported Strong exercise notes stay attached to their original workouts and are visible in history.
19. Converted exercise weights display with at most two decimal places. Storage keeps canonical kilograms. The existing one-decimal pound display is unchanged.
20. Schema 3 installs migrate to schema 4 without data loss. Backups from formats 1 and 2 still restore. New data survives backup round trips.
21. Active Workout shows a read-only last-session reference for the selected exercise, using the same source session as the target, including warmup, working, and failure sets with type, weight, reps, RIR, and side labels.
22. A successful Finish automatically opens the saved workout's summary with its template-name snapshot, duration, exercise count, working/failure set and rep counts, total volume, and every performed set. The same summary opens from Progress > Workout history for native and imported workouts.
23. A custom template's menu offers Duplicate. The copy preserves exercise order and prescriptions, has a unique copy name and new template/row IDs, and can be edited without changing the original.
24. Each exercise occurrence in an active workout has its own editable workout-specific note, separate from its persistent exercise cue. The saved note survives restart, finish, history, and JSON backup restore. Replacing a noted exercise with no sets asks before removing its note.
25. Share offers Compact and Full record previews. Both include the summary totals; Compact lists performed exercise names and Full record includes their set records. Long content becomes numbered 4:5 portrait images. Android's share sheet receives PNG files, and neither mode includes notes or profile data.
26. Choose a gym before starting. Restore the same gym after interruption, display it in Active, History and Summary, and correct selected finished workouts without changing their sets.
27. The same exercise at two gyms has independent warm-ups, targets, last-session references, progress indicators, charts and personal records. Training totals still cover every gym.
28. Tapping Progress directly from Active opens the selected exercise and gym, even on a first visit with no previous sets.
29. Past warm-ups appear as editable pending sets. Only explicitly logged sets enter the workout record or start rest.
30. A calculator previews an editable, rounded warm-up sequence and replaces only the pending sets the user confirms.
31. A green arrow identifies a weight or rep increase after logging. Plateau feedback uses the selected training level. Existing targets and “Use target” still behave as in section 4.3.
32. Progress shows a calendar-month report with all-gym totals, gym-specific PR counts and working-set distribution by muscle group.

## 2. Scope

**Included**

- Native Android app, offline only, one local database per install.
- Profile: name, gender, age, weight, height and, from Phase 29, training level. All fields are optional and editable.
- Exercise library: seeded common exercises plus custom exercises with name, muscle group, and equipment.
- Templates: 6 read-only premade templates, custom create/edit/duplicate/delete, exercise order, working-set count, rep range, optional target RIR.
- Active workout: start from template, exercise order, per-set logging (weight, reps, RIR, type), set edit/delete, add set, finish/discard, resume after process death, elapsed session time.
- Active-workout last-session reference card for the selected exercise: warmup, working, and failure sets from the target's source session, read-only, collapsible, rendered in the exercise's effective unit.
- Active-workout exercise reordering through an "Edit order" dialog. Session only by default; the finish prompt can save structural changes to the template.
- Per-exercise weight unit for premade and custom exercises. Nullable override with the global kg/lb setting as fallback. Display and input only; storage stays kilograms.
- Per-exercise working-rest override. Nullable seconds value with the global working rest as fallback. Warmup and failure rests stay global.
- Persistent exercise note, editable from the library and active workout, with no snapshot into sessions.
- Workout-specific notes on individual session exercise occurrences, editable while active and read-only after finish, alongside the existing persistent notes.
- A finished-workout summary shown automatically after Finish and reopenable from Workout history, including Strong imports.
- Duplicate on custom-template menus using the existing template-copy operation.
- Offline generation of Compact or Full record PNGs, paginated into 4:5 images when needed, shared through Android's share sheet.
- Mid-workout add, edit, replace, and remove for session exercises, with a finish-time choice between this workout only and updating the template.
- Unilateral Left/Right tracking with independent weight, reps, RIR, and progression targets.
- Progress modes: Exercise progress, Workout history and, from Phase 34, Month with muscle distribution.
- Phases 29–35: saved gyms, gym assignment and correction, gym-specific lift history, Active → Progress selection, pending warm-ups, warm-up calculator, progress arrows and plateau warnings. Include data migration, JSON backup compatibility, accessibility and regression tests for criteria 26–32.
- Strong CSV import with preview, duplicate skipping, exercise mapping, RPE-to-RIR conversion, and imported notes.
- Weight display with at most two decimal places after a unit conversion.
- Per-set double progression: each working-set position has its own weight and rep target derived from the same position in the previous source session.
- Rest timer: per-type defaults, auto-start after a set, countdown, skip, background notification, sound/vibration, restore after process death.
- Home: profile card, 3-month e1RM trend, 4-week analytics (workouts, working sets, volume, new PRs).
- Progress: exercise picker, 1M/3M/1Y/All e1RM chart, best e1RM, heaviest set, session count, past workouts, PR badges, expandable sets, delete workout.
- Settings: dark/light theme, kg/lb, previous-set source, rest defaults and increment, export/import.
- JSON export/import through Android's file picker, full replace on import with confirmation and validation.
- Signed APK for direct install, no Play Store.

**Excluded**

- Accounts, login, cloud sync, shared data between devices, social feeds, and direct social-platform integrations. User-initiated image sharing through Android is included.
- Play Store listing, iOS, web, Wear OS, widgets.
- Health Connect, Google Fit, or other health-platform integration.
- Body-weight history, nutrition, cardio, 1RM test workflows.
- Exercise images, instructions, muscle diagrams, video.
- Percentage-based programs, auto-deloads, periodization, RPE-based progression.
- Editing a finished workout except for confirmed gym assignment or correction from Phase 30. Deleting a workout remains allowed.
- Changes to the double-progression formula, automatic gym or experience detection, GPS, location permissions, machine calibration, equipment profiles, secondary-muscle weighting, monthly notifications and report sharing. Existing shared images and template prescriptions stay unchanged.
- Per-exercise warmup or failure rest overrides. Only working rest is configurable per exercise.
- A per-exercise weight increment setting. kg exercises step 2.5 kg; lb exercises step 5 lb.
- Reordering a finished workout. Template changes from the active session happen only through the explicit finish prompt.
- Applying or editing a last-session reference row. The reference card is read-only and shows one previous session.
- Exercise-specific units for aggregate volume, body weight, height, or other whole-app numbers.
- Snapshotting unit or rest into historical sessions. History renders with the exercise's current preference and falls back to the global setting when the exercise no longer exists.
- Localization beyond English.
- App lock, encryption at rest, cloud auto-backup.
- Automatic folder export.
- Encrypted backup files.
- Network crash reporting or analytics.
- Importers for other apps. Strong is the only external source in this roadmap.
- Whole-workout note editing and editing any note after finish. Native per-exercise session notes are included in Phase 26. Imported Strong workout and exercise notes remain read-only.
- Image customization, photos, profile details, note sharing, automatic posting, dedicated gallery export, and additional image aspect-ratio choices.
- Generating templates from imported workouts. The export contains performed sets, not prescriptions.
- Replacing previously imported workouts when Strong data changes. Repeat imports add new workouts only.

## 3. Decisions and rationale

| Area | Decision | Basis | Reason |
|---|---|---|---|
| Platform | Kotlin, Jetpack Compose, Material 3, Room, DataStore | User-confirmed | Android-only, local data, reliable notifications, no JS runtime |
| Data ownership | Local-only, no accounts. Profile stored on device | User-confirmed | Private personal tracker. No server cost or sync conflicts |
| Data movement | Versioned JSON export/import via Storage Access Framework | User-confirmed | Works offline, no permissions, user controls the file |
| Import failure | Room replace, then DataStore write | User-confirmed | A settings write failure is reported and retryable. Temporary mismatch is accepted |
| Scope | All five designs in v1 | User-confirmed | Home, Workouts, Active, Progress, Settings all ship |
| Progression | Per-set double progression | User-confirmed | Each set position advances independently. Focus on beating that set |
| Distribution | Signed APK shared directly | User-confirmed | Small friend group. No store review or account |
| Test target | Gradle-managed Pixel 6 / API 35 emulator for automated E2E; physical phone for hardware acceptance | User-confirmed | Reproducible clean device for the suite; real timer, vibration, and lock-screen checks stay on the phone |
| Template targets | Working-set count + rep range + optional target RIR | User-confirmed | Small editable template, supports double progression |
| Previous-set source | Any workout (default) or Same template | Design + assumption | Drives which session supplies per-set history and prefill |
| Weight model | Store kilograms, display kg or lb | Design + assumption | One canonical value, no drift. Step follows the effective unit (see below) |
| Rest defaults | Warmup 1:00, Working 2:00, Failure 3:00. Increment 15s | Design + assumption | Matches Settings design. Increment value was cut off |
| Per-exercise unit | Nullable `weightUnitOverride` on `Exercise`; effective unit = override else global. Display and input only | User-confirmed | Bench Press lb, Leg Extension kg. Must work for premade rows. Aggregate analytics stay global |
| Per-exercise rest | Nullable `restWorkingSecondsOverride` on `Exercise`; applies to working sets only | User-confirmed | One rest value per exercise. Warmup and failure keep global defaults |
| Exercise settings entry | One shared dialog from Exercise Library and Active Workout | User-confirmed | Set preferences before or during training |
| Weight step by unit | kg: 2.5 kg; lb: 5 lb, stored as the exact kg conversion | User-confirmed | Natural plate jumps without adding an increment setting |
| Active-workout reorder | "Edit order" dialog with up/down buttons; session only by default | User-confirmed | Mirrors the template editor. No drag-and-drop. Template changes only through the finish prompt |
| Preference compatibility | Room schema migrations through 4; backup format 3; import accepts v1, v2, and v3 | User-confirmed | Existing installs and old backups must keep working |
| Premade editability | Premade rows allow only preference fields: unit, rest, note, unilateral. Name, muscle group, equipment stay read-only | Derived from user-confirmed entry point | Preserves the read-only content rule |
| Analytics | Epley e1RM. Warmups excluded. Volume = weight × reps for working/failure | Assumption | Standard, simple, matches design intent |
| Progress ranges | 1M = 30 days, 3M = 90 days, 1Y = 365 days, All = no cutoff | User-confirmed | Windows include today |
| App identity | App name "Buhat", package `com.buhat.tracker` | User-confirmed | Launcher label only. Package stays `com.buhat.tracker` |
| Android range | minSdk 26, compile/target 35 | Assumption | Covers Android 8+ friends. SDK 35 is installed |
| Bodyweight moves | Log external weight only. e1RM shown only when weight > 0 | Assumption | Avoids body-weight history in v1. Reps still tracked |
| Android auto-backup | Disabled. Explicit export is the backup path | Assumption | Keeps profile data off cloud services |
| Build versions | Gradle 8.11.1, AGP 8.7.3, Kotlin 2.1.0, Compose BOM 2025.01.00, Room 2.7.1 | Assumption | Known-good baseline. Verify and adjust at scaffold time |

**Workout flexibility and Strong import decisions (Phases 15-22)**

| Area | Decision | Basis | Reason |
|---|---|---|---|
| Finish prompt | Ask at Finish whether changes apply only to this workout or update the template | User-confirmed | User specified the timing and choices |
| Replacement sets | Completed sets stay under the original exercise. Later sets go to the replacement | User-confirmed | Preserve what was actually performed |
| Premade update | Updating a premade template creates an editable custom copy | User-confirmed | Reuse custom-template behavior |
| Exercise note | One persistent, editable note per exercise | User-confirmed | The note follows the exercise into future workouts |
| Unilateral data | Independent Left and Right weight, reps, RIR, and progression targets | User-confirmed | Distinguish performance on each side |
| Unilateral rest | Rest starts after every side, not after a pair | User-confirmed | User selected separate rest periods |
| Unilateral sets | Each side counts as one set. Three Left plus three Right equals six sets | User-confirmed | Both sides contribute to workload totals |
| Import source | Initial external source is Strong, using its exported CSV | User-confirmed | User supplied an actual export |
| RPE conversion | Convert imported Strong RPE to whole-number RIR | User-confirmed | Accept approximation for half-step ratings |
| Imported notes | Keep imported Strong exercise notes attached to their original workouts | User-confirmed | Preserve the date and context of each note |
| Unmatched names | Review unmatched Strong exercise names and map them or create custom exercises | User-confirmed | User controls which exercise histories are combined |
| History entry point | Put whole-workout history under Progress, with Exercise progress and Workout history modes | User-confirmed | User selected Progress as the entry point |
| Old unsided logs | Start fresh side-specific targets when older logs have no side labels | User-confirmed | Older weights may represent both sides combined |
| Repeat import | Repeat imports add new workouts only and skip workouts already imported | User-confirmed | Simple, predictable repeat imports |
| Strong dates | Interpret Strong export dates as local time on the importing device | User-confirmed | Common case, no extra import step |
| Side order | Alternate sides set by set during a unilateral exercise | User-confirmed | Keeps fatigue comparable between sides |
| Data versioning | Room schema 4 and backup format 3. Backup import accepts formats 1, 2, and 3 | Derived | New fields need storage and old backups must keep restoring |
| Side storage | Store `side` on each set; compute per-side progression positions in domain code | Derived | Keeps the existing unique working-index index and chronological renumbering |
| Note cap | Notes are capped at 2,000 characters. Blank input stores null | Derived | Bounds backup and UI size without truncating data silently |

**Active last-session reference decisions (Phase 23)**

| Area | Decision | Basis | Reason |
|---|---|---|---|
| Source session | Same session as the target, respecting the Previous-set setting | User-confirmed | Reference and target cannot disagree |
| Placement | Separate card below the target card | User-confirmed | Keeps the target card focused; visible without a tap |
| Display | Expanded by default, collapsible with a 48dp header | User-confirmed | Glanceable during weight entry, then collapsible |
| Interaction | Read-only rows | User-confirmed | No accidental overwrite of a typed value |
| Unilateral | Both sides with L/R and working-position labels | User-confirmed | Full last-session record and visible asymmetry |
| Empty state | Card hidden when the source session has no sets for the exercise | Assumption | Avoids an empty card; the target already explains a first-time exercise |
| Data path | Reuse the existing history flow; no new query or storage | Derived | The target already loads both candidate sessions |

**Workout summary, duplication, sharing, and notes (Phases 24-28)**

| Area | Decision | Basis | Reason |
|---|---|---|---|
| Summary contents | Template name, session duration, exercise/set/rep counts, total volume, and exercises with every performed set record | User-confirmed, Q1 | Review the workout just completed |
| Summary totals | Working and failure sets only for set count, rep count, and volume. Warmups still appear in the detailed record | User-confirmed, Q2 | Agree with existing analytics |
| Notes | Add workout-specific exercise notes while keeping persistent exercise notes | User-confirmed, Q3 | Separate recurring cues from observations about one workout |
| Image modes | Choose Compact or Full record when sharing | User-confirmed, Q4 | Support both a concise post and the full training record |
| Long images | Split into numbered 4:5 portrait pages rather than shrinking into one tall image | User-confirmed, Q5 | Keep text readable in social posts |
| Notes in images | Omit all notes from both image modes. Persistent cues remain in-app | User-confirmed, Q6 | Notes are training context rather than share content |
| Summary entry points | Automatically after successful Finish and from Workout history, including Strong imports | User-confirmed, Q7 | Reopen and share later |
| Replacement before any sets | Ask before removing an existing workout-specific note. Confirm replaces the exercise and clears the note; cancel preserves both | User-confirmed, Q8 | User chose removal rather than retaining a note-only replaced entry |
| Summary data | Read saved session data by ID. Reuse Room's `FinishedWorkout` relations and existing formatters | Assumption, implementation choice | Stored records already contain all required data, including timestamps |
| Exercise count | Count distinct exercise IDs with at least one working/failure set. Repeated occurrences and Left/Right do not inflate the exercise count | Assumption | Keeps the totals about completed working activity while detailed rows retain every occurrence |
| Duration | Finish timestamp minus start timestamp, including rests and background time | Assumption | Matches the existing elapsed-session timer |
| Note editing | Explicit Save/Cancel during the active workout, 2,000-character cap, blank means null, new workouts start blank | Assumption | Reuse the existing note conventions and keep finished workouts read-only |
| Duplicate interaction | Save immediately with `(copy)`, `(copy 2)`, etc., stay on Workouts, rename through Edit | Assumption | Matches current premade duplication and avoids a separate flow |
| Sharing mechanism | Native PNG rendering and Android share intents using the existing AndroidX Core dependency | Assumption, implementation choice | Works offline without a social SDK or account |
| Image presentation | 1080 × 1350 PNG pages using Buhat's dark palette and bundled typeface, independent of app theme; no profile data | Assumption | One consistent export layout with readable text |
| Versioning | Keep Room schema 4 and backup format 3 | Assumption backed by source inspection | `SessionExercise.note`, both timestamps, and their backup mappings already exist |

**Gym-specific progress, warm-ups and monthly review (Phases 29–35)**

Question numbers below refer to the Phases 29–35 planning session.

| Area | Decision | Basis | Reason |
|---|---|---|---|
| Progress arrows | Preserve the current recommendation. Compare performed sets and indicate increases beside weight or reps. | User-confirmed Q1–Q2 | A planned increase in load often reduces reps. More reps with a lighter load should not earn a green arrow. |
| Gym history | Use a saved gym for every lift comparison, including charts and PRs. Keep overall training totals and History combined. | User-confirmed Q3–Q4 | Different machines can feel different at the same indicated weight. A label alone would still mix their records. |
| Past workouts | Leave legacy and Strong sessions Unassigned. Allow one or more selected sessions to be assigned or corrected after confirmation. | User-confirmed Q5 | Existing history may span both gyms. A blanket assignment would distort it. |
| Workout start | Confirm each start from saved gyms, Add gym or Unassigned. List the last used first. | User-confirmed Q6 | A silent default could load the wrong targets. |
| Warm-ups | Show the complete warm-up sequence as pending. Allow edit, log and skip. Offer a preview of 40% × 8, 60% × 5, 80% × 3 with an editable working weight and step. | User-confirmed Q7–Q8 | Reuse a known sequence or calculate one without claiming it was performed. |
| Plateau threshold | Count stalled workouts after a baseline. Clear the warning on the first improved set. Choose Beginner, Intermediate or Advanced in Profile, or leave it unset. | User-confirmed Q9, Q12 | Two stalls for beginners, four for intermediate/advanced. Installation age says little about experience. |
| Plateau comparisons | “Same template” requires its own baseline for plateau detection. A visit with working sets but no matching set starts a new baseline. | User-confirmed Q13–Q14 | Exercise order can change fatigue. Left and Right can have different starting points. |
| Monthly report | Include one primary muscle group per working/failure set and an in-app monthly review under Progress. | User-confirmed Q10–Q11 | Set counts include bodyweight work and avoid using machine weights to estimate muscle contribution. |
| Navigation | Open the Exercise view on a direct Active → Progress tap. | User request, Q4 | Avoid reselecting the lift or gym mid-session. |

**Assumptions:** Use stable gym IDs and a saved picker to avoid splitting history over spelling or case. Keep Unassigned as a separate comparison group. Persist pending rows separately so they survive restarts without fake completion times. Calculate PRs and plateaus from history so corrections take effect. Use the current library muscle group for old months, with an Unclassified fallback. Carry the active side into Progress. Keep gym and level private in shared images. The rounding and queue rules in section 4.10 are implementation proposals.

## 4. Implementation plan

### 4.1 User flows

**First launch**

1. Database seeds 6 premade templates and the exercise library.
2. Home shows an empty profile card, an empty strength card, and empty 4-week stats.
3. Workouts is immediately usable. No onboarding gate.

**Create content**

1. Workouts > Library. Search or create a custom exercise (name, muscle group, equipment).
2. Workouts > New. Name the template, add exercises from the library, set working-set count, rep range, optional target RIR, reorder, save.
3. Premade templates are read-only. "Duplicate" creates an editable custom copy.

**Run a workout**

1. Workouts > Start workout. From Phase 30, confirm the gym before starting. The session copies the template structure into `SessionExercise` rows, so later template edits do not change the session.
2. Active screen: template name, session elapsed pill, exercise chips, logged sets for the selected exercise, next-set target card, logging card, rest timer.
3. Logging card: type (Warmup/Working/Failure), weight, reps, RIR. Fields prefill from the same working-set position in the previous source session, else the last set in this session, else blank. A "Use target" action fills the recommended values.
4. Log set. It is persisted immediately. The rest timer starts from the type's default. The next target updates.
5. Log warm-ups manually or, from Phase 32, edit, log or skip pending warm-ups from history or the calculator. Warm-ups never count as template working sets, feed progression or enter analytics.
6. Finish saves the session. If the session structure changed (add, edit, replace, remove, or reorder), Finish first asks "Update template" or "This workout only". Phase 24 then opens the saved workout's summary. Discard deletes the session after confirmation and opens no summary. Only one active session exists.

**Configure an exercise**

1. Workouts > Exercise library > row menu > Exercise settings. The action exists for premade and custom rows.
2. Unit offers Default (shows the current global unit), kg, and lb. Working rest offers Default (shows the global working rest) and a value from 0 to 600 seconds in 15-second steps. Note is a free-text field capped at 2,000 characters. Unilateral is a switch.
3. Save. Preferences persist immediately and apply to the next set, the target card, the rest timer, and the active exercise card. Logged sets keep their stored kilograms and side.
4. The same dialog opens from the Active Workout target card for the selected exercise.

**Reorder during a workout**

1. Active workout overflow > Edit exercise order.
2. The dialog lists the session's exercises with up/down buttons. Each move saves; the dialog stays open.
3. The template is not changed immediately. Logged sets stay attached to their exercise. The selected exercise and any running rest are unaffected.
4. Finishing stores the final order; if the structure changed, Finish asks whether to update the template. Past workouts show the final order.

**Change exercises during a workout**

1. Active workout overflow > Add exercise. The exercise picker and prescription fields reuse the template editor.
2. The selected exercise offers Edit, Replace, and Remove. Edit changes sets, rep range, or target RIR for this workout. Replace keeps completed sets under the original exercise and attaches later sets to the replacement.
3. Remove is available only when the exercise has no logged sets.
4. Finish asks "Update template" or "This workout only". Updating a custom template replaces its exercises and order. Updating a premade creates a uniquely named editable copy.

**Track a unilateral exercise**

1. Turn on Unilateral in Exercise settings. The logging card shows a Left/Right selector.
2. The default side alternates from the last logged side for that exercise, starting with Left. The side can be changed before saving.
3. Logging a side starts rest. Each side is its own set, target, and progression position.
4. Exercise progress and Home show separate Left and Right data for that exercise.

**Review progress**

1. Home shows the profile, a 3-month e1RM trend for a selected exercise, and 4-week analytics with deltas against the prior 4 weeks.
2. Progress offers Exercise progress and Workout history modes. Exercise progress lets the user pick any exercise, switch 1M/3M/1Y/All, see the e1RM chart and all-time stats, and open past workouts with PR badges and expandable sets. Workout history lists complete finished sessions newest first without choosing an exercise.
3. A finished workout can be deleted with confirmation from Exercise or History. From Phase 30, History also allows confirmed gym corrections. Derived analytics recalculate.
4. From Phase 31, Active → Progress selects the current lift and gym. From Phase 34, Month reviews all gyms together. See sections 4.10.2 and 4.10.5.

**Back up and restore**

1. Settings > Export data. Pick a location. JSON contains profile, settings, exercises, templates, sessions and sets. Format 4 adds gyms, session gym IDs and training level.
2. Settings > Import data. Pick a file. The app validates everything, shows counts and export date, and requires "Replace all local data".
3. Validation runs before any write. Room data replaces in one transaction; profile and settings are written after it. A validation failure leaves existing data untouched. A write failure is reported and the same file can be retried.
4. Export and import are blocked while a workout is active.

**Import from Strong**

1. Settings > Import from Strong. Pick a Strong CSV export.
2. The preview shows new workouts, skipped duplicates, date range, set counts, and unsupported rows. Unmatched exercise names must be mapped to an existing exercise or given a new custom exercise.
3. Confirm writes all new exercises and workouts in one transaction. Reimporting the same file reports zero new workouts.

### 4.2 Data model

This section describes the 1.3.0 baseline. Section 4.10.1 specifies the Phase 29 changes to Room schema 5, backup format 4 and Profile.

All IDs are UUID strings. Timestamps are epoch milliseconds UTC. Weights are kilograms.

| Entity | Fields | Notes |
|---|---|---|
| `Exercise` | `id`, `name`, `muscleGroup`, `equipment`, `isCustom`, `archivedAt`, `createdAt`, `weightUnitOverride`, `restWorkingSecondsOverride`, `note`, `isUnilateral` | Name unique case-insensitive. Seeded and custom share one table. Overrides are nullable; null means use the global setting. Premade rows may change only the preference fields: unit, rest, note, and unilateral. |
| `Template` | `id`, `name`, `isPremade`, `createdAt`, `updatedAt`, `archivedAt` | Premade rows are read-only. Custom rows editable. |
| `TemplateExercise` | `id`, `templateId`, `exerciseId`, `position`, `workingSets`, `repMin`, `repMax`, `targetRir` | Unique positions and unique exercise per template. Cascade on template delete. |
| `WorkoutSession` | `id`, `templateIdSnapshot`, `templateNameSnapshot`, `startedAt`, `finishedAt`, `status`, `note`, `importKey`, `structureDirty` | `status`: ACTIVE, FINISHED. Template ID is a string snapshot, not an FK. Imported sessions use `importKey`; native sessions leave it null. `structureDirty` drives the finish prompt. |
| `SessionExercise` | `id`, `sessionId`, `exerciseId`, `exerciseNameSnapshot`, `position`, `workingSets`, `repMin`, `repMax`, `targetRir`, `note`, `replacesSessionExerciseId` | Snapshot of the template at start. `note` stores historical imported notes and, from Phase 26, native workout-specific notes. `replacesSessionExerciseId` links a replacement row to the row it replaced. Cascade on session delete. |
| `LoggedSet` | `id`, `sessionExerciseId`, `setType`, `workingIndex`, `weightKg`, `reps`, `rir`, `completedAt`, `side` | `workingIndex` is 1-based among working/failure sets; null for warmups. `side` is LEFT, RIGHT, or null for bilateral, unsided legacy, or imported sets. |

`weightUnitOverride` stores `"KG"`, `"LB"`, or null. `restWorkingSecondsOverride` stores 0..600 or null. Null means "use global". These are preferences, not content: premade rows may change unit, rest, note, and unilateral preferences while name, muscle group, and equipment stay read-only. Preferences are not snapshotted into `SessionExercise`. Logging, targets, history, and charts resolve the exercise's current preference and fall back to the global setting when the exercise row no longer exists.

`Exercise.note` is nullable and capped at 2,000 characters. It follows the exercise into every future workout and is not copied into sessions. `Exercise.isUnilateral` defaults to false. A unilateral exercise's sets are logged one side at a time.

`WorkoutSession.importKey` identifies an imported workout and is null for native sessions. `structureDirty` records add, edit, replace, remove, or reorder inside an active workout and persists across process death. `WorkoutSession.note` holds an imported Strong workout note and is null for native sessions. `SessionExercise.note` holds the note for that exercise occurrence: currently imported, and writable in native active workouts from Phase 26. `LoggedSet.side` is `LEFT`, `RIGHT`, or null.

Room schema version becomes 4. Migration 2->3 added the two override columns; migration 3->4 adds the note, unilateral, import, dirty, replacement, and side fields plus the unique import-key index. Backup format becomes 3 and adds the same fields. Import accepts formats 1, 2, and 3; formats 1 and 2 default the new fields.

`Profile` and `Settings` live in DataStore: name, gender, age, weightKg, heightCm; theme, unit, previous-set source, rest seconds per type, rest increment, rest timer end state.

Indices and uniqueness: `LoggedSet(sessionExerciseId)`, unique `LoggedSet(sessionExerciseId, workingIndex)` where `workingIndex` is not null, unique `SessionExercise(sessionId, position)`, unique `TemplateExercise(templateId, position)` and `(templateId, exerciseId)`, `WorkoutSession(status)`, `WorkoutSession(finishedAt)`, unique `WorkoutSession(importKey)` where `importKey` is not null. SQLite allows multiple null import keys. Foreign keys are enforced. Room schema JSON is committed to the repo for future migrations.

### 4.3 Progression, analytics, and units

**Working-set position**

- Warmups are ignored for progression and analytics.
- Bilateral working and failure sets are numbered 1..M in completion order for each exercise in a session.
- A unilateral exercise is numbered per side. Filter its working/failure sets by `side`, then number each side 1..M in completion order. The stored `workingIndex` remains the completion-order index for that session exercise row; per-side positions are computed in domain code.
- Each position P has its own history. Position 1 never borrows from position 2. An unsided set never supplies a side-specific position.

**Source session**

- From Phase 30, apply the gym filter before either lookup. The “Same template” fallback stays within that gym. Plateau counts in Phase 33 require matching templates when that setting is selected (section 4.10.4).
- "Any workout": the most recent FINISHED session containing the exercise.
- "Same template": the most recent FINISHED session whose `templateIdSnapshot` matches the active session's template snapshot. Falls back to Any workout if none.
- Within the source session, flatten all occurrences of the exercise in row order, then filter to the requested side. Bilateral target lookup uses only unsided sets. A unilateral lookup uses only the matching side.
- Within that filtered list, use the working/failure set at position P. If P does not exist, use the last working/failure set. If none exists, this is a first-time exercise for that side.

**Target for the next set at position P**

| Source state | Suggested weight | Suggested reps | Card text |
|---|---|---|---|
| No history | blank | `repMin` | "First time. Set your working weight." |
| Last reps < `repMax` | same weight | `min(lastReps + 1, repMax)` | "Beat N reps at X kg." or "Beat N reps at X lb." |
| Last reps >= `repMax` | weight + one step (2.5 kg or 5 lb) | `repMin` | "Top of range reached. Add 2.5 kg, restart at repMin." (or "Add 5 lb" in lb) |
| Weight is 0 (bodyweight) | 0 | `min(lastReps + 1, repMax)` | Reps target only; no e1RM point |

The bodyweight row overrides the add-weight row: weight 0 never increases.

- The logging fields prefill the raw source values (weight, reps, RIR), as requested. The target card is advisory; "Use target" applies the suggested weight and reps.
- RIR prefill: source RIR, else 2. Target RIR from the template is displayed but never enforced.
- For a unilateral exercise, P is the position for the side about to be logged. The target card and prefill show that side's history.
- If all M positions are logged, show "All prescribed sets logged" and allow Add set. The added position is M+1 and gets its own history.
- This per-position rule changes the Active design's exercise-level "beat your lowest set" copy into a target for the current position. The layout stays the same; the comparison is like-for-like by set number. The target-versus-prefill difference is confirmed for v1.

**Estimated 1RM**

- Epley: `weightKg × (1 + reps / 30)`. Only working/failure sets with `weightKg > 0` and `reps > 0`.
- Chart point per finished session and selected side: maximum e1RM for the selected exercise in that session.
- Latest value = last point. Change = latest minus first point in the selected range, plus percent.
- Progress ranges: 1M = 30 days, 3M = 90 days, 1Y = 365 days, All = no cutoff. Windows include today.
- Heaviest set = highest `weightKg`, tie-break by reps.
- Left and Right are separate series. Unsided sets are excluded when a side is selected.

**PR rule**

- Walk finished sessions chronologically per exercise and side, also separating gyms from Phase 31. A working/failure set is a PR when its e1RM is strictly greater than every earlier e1RM in that group. Ties are not PRs. Bilateral sets compare only with unsided sets.
- A session gets a PR badge if it contains at least one PR set for the selected exercise and side.
- "New PRs" in the 4-week card = count of PR sets in the window. This is an assumption; change to distinct exercises if the number feels inflated.

**4-week analytics**

- Current window: last 28 days including today. Prior window: the 28 days before that.
- Workouts: distinct FINISHED sessions with at least one working/failure set.
- Working sets: count each working/failure row. Warmups excluded. Each logged unilateral side counts as one set.
- Volume: sum of `weightKg × reps` over working/failure rows. Warmups excluded. Left and Right each contribute their own weight times reps with no pair multiplier.
- Show percent deltas where meaningful; otherwise "vs prior 4".

**Units**

- Store kilograms. Every exercise has an effective unit: its `weightUnitOverride`, else the global Settings unit.
- Display pounds as `kg × 2.20462`, rounded to 0.1 lb. Display kilograms rounded half-up to at most two decimal places, then strip trailing zeros.
- The two-decimal cap applies after any conversion, so switching an exercise between kg and lb never shows long floating-point tails. Stored kilograms stay exact for progression, prefills, and editing.
- Weight steps follow the effective unit: 2.5 kg for kg, 5 lb for lb. The lb step is stored as `lbToKg(5.0)` (2.26796... kg) so repeated display conversions stay at whole pounds. The top-of-range bump uses the same step.
- Use the effective unit for every exercise-specific value: Active Workout target, prefill, logged rows, weight input and steps, set editor, past workouts, the exercise's Progress chart and stats, and the Home strength-trend card for that exercise.
- Keep the global unit for whole-app values: body weight, height, 4-week volume, Settings copy, and any aggregate.
- When an exercise row is missing (deleted custom exercise), fall back to the global unit for its history.
- Height stays in centimeters in both unit modes. Age is an integer.
- RIR is an integer 0..5. Set types are Warmup, Working, Failure.

**Unilateral tracking**

- `Exercise.isUnilateral` is a preference switch, available for premade and custom rows. It applies from the next logged set.
- The logging card offers Left and Right. The default is the opposite of the most recent logged side for this exercise, or Left when none exists. The user can change it before saving.
- Rest runs after every logged set, including each side. `logSet` already starts rest after each set; no pair branch is added.
- Template working sets are per side for a unilateral exercise. Three prescribed sets means three Left and three Right.
- Switching an exercise to unilateral with only old unsided sets seeds neither side. Old unsided sets keep their volume and set counts and remain valid display rows.
- Switching back to bilateral ignores side-specific sets for targets. Side history remains in storage and in workout history.
- History and whole-workout history show L/R labels per set. Side-specific set numbers remain visible.

**Per-exercise rest**

- Resolve rest by set type. Warmup uses `restWarmupSeconds`. Failure uses `restFailureSeconds`. Working uses `restWorkingSecondsOverride` when set, else `restWorkingSeconds`.
- An override of 0 means no rest for that exercise's working sets.
- Validate overrides at 0..600 seconds. The editor uses the existing rest increment (default 15 s).
- Changing an override while a rest is running does not change the current `restEndsAt`. The next logged set uses the new value.

### 4.4 Technical approach

**Historical code map for Phases 15-22**

The additions below have shipped. Do not implement them again. Section 4.9.1 is the locally verified code map for the new work.

- `app/src/main/java/com/buhat/tracker/data/local/Entities.kt`: Room entities. Phase 16 adds `Exercise.note`, `Exercise.isUnilateral`, `WorkoutSession.note`, `WorkoutSession.importKey`, `WorkoutSession.structureDirty`, `SessionExercise.note`, `SessionExercise.replacesSessionExerciseId`, and `LoggedSet.side`. `SessionExercise.position` is the active-session order.
- `BuhatDao.kt`: queries. `observeSessionExercises` is ordered by position. Add a session-exercises suspend read and position updates for reordering, an all-exercises flow that includes archived rows for preference lookup, an import-key lookup, and a whole-workout history read.
- `BuhatDatabase.kt`: currently version 3 with migrations 1->2 and 2->3. Add version 4 and `MIGRATION_3_4`.
- `data/BuhatRepository.kt`: `startSession`, `logSet` (computes rest from type), `updateSet`, `deleteSet`, finish/discard, export/import, and `sessionWriteMutex`. New work adds add/edit/replace/remove session exercises, the finish prompt's transactional template save-back, side-aware logging, and Strong import preview/append. Per-exercise rest resolution belongs in `logSet`.
- `data/SettingsStore.kt`: global `unit`, rest defaults, `restEndsAt`, and rest timer persistence. No new keys are needed.
- `data/Backup.kt`: DTOs, `BACKUP_FORMAT_VERSION = 3`, strict decode and validation. Extend all affected DTOs and keep formats 1 and 2 importable.
- `domain/Units.kt`: kg/lb conversion and formatting. Add the effective-unit helper here and cap kg display at two decimals.
- `domain/Progression.kt`: `nextTarget`, `WEIGHT_INCREMENT_KG`, `formatKg`, and `sourceSetForPosition`. Make the increment unit-aware, cap `formatKg`, and make source lookup side-aware and occurrence-safe.
- `domain/RestTimer.kt`: `restSecondsFor`. Add the exercise working-rest override.
- `domain/SessionRules.kt`: prefill, working-index renumbering, set validation. Add side selection and per-side prefill.
- `domain/Analytics.kt`: set counts, volume, PRs, e1RM, and trends. Add a side dimension to exercise-specific analytics.
- `ui/screens/ActiveWorkoutScreen.kt`: selected exercise, target card, rest card, logged rows, logging card, overflow menu. Add add/edit/replace/remove actions, side selection, and the finish dialog.
- `ui/screens/ExerciseLibraryScreen.kt`: exercise rows and menus. `ExerciseEditorScreen.kt`: custom-only editor. Extend `ExerciseSettingsDialog` with note and unilateral controls.
- `ui/screens/ProgressScreen.kt`: add Exercise progress and Workout history modes. Its existing history card uses `first { exerciseId }`, so repeated occurrences of one exercise in a session need explicit handling.
- `ui/screens/HomeScreen.kt`: per-exercise e1RM/stat display, global volume, and a Left/Right selector for unilateral exercises.
- `ui/BuhatApp.kt`: Navigation Compose routes. Add the Strong import route.
- `app/schemas/com.buhat.tracker.data.local.BuhatDatabase/`: committed Room schemas 1-3. Commit 4 after the migration.
- Tests: `app/src/test/java/com/buhat/tracker/` (unit), `app/src/androidTest/java/com/buhat/tracker/` (device, including `MigrationTest.kt`).
- Commands: `.\gradlew.bat testDebugUnitTest --console=plain` and `.\gradlew.bat pixel6api35DebugAndroidTest --rerun`. Follow `.opencode/skills/e2e-testing/SKILL.md` for the full suite. Release build: `.\gradlew.bat assembleRelease`; signing requires an external `keystore.properties`.
- No new dependency is needed. Use the existing Compose dialog, segmented control, text button, and stepper components. Parse Strong CSV with a small in-repo parser.

**Stack and structure**

- Single `app` module, single activity, Compose + Navigation Compose.
- `data/local` (Room entities, DAOs, database, seed), `data/repo`, `domain` (pure progression, e1RM, PR, analytics), `ui` (theme, components, screens), `timer`.
- Repository + ViewModel + Flow. Manual dependency container in `BuhatApplication`; no Hilt, no networking library.
- Kotlin serialization for backup DTOs. KSP for Room.
- The app exists and Phases 0-10 are shipped. Reuse the existing repository, Compose state patterns, dialogs, segmented control, steppers, and test conventions. Do not add a chart library: the line chart is a small Compose Canvas.

**UI system**

- Dark palette from the designs: near-black background, dark gray cards, white text, lime working accent, amber warmup, orange primary actions and PR badges. Light palette derived with the same accents and checked contrast.
- Bundle Inter (OFL) at 400/600/800 with tabular figures. Fall back to system sans if the asset cannot be fetched.
- Shared components: rounded card, pill chip, segmented control, large number stepper, set-type badge, PR badge, line chart, empty state.
- Edge-to-edge; status bar icons follow theme. Bottom tab bar is a custom four-pill row, not Material NavigationBar.
- Touch targets at least 48dp. Set type is always shown as text, not color alone. Charts have text summaries.

**Screens**

- Home: profile card, 3-month trend with exercise chips, 4-week stat grid. Settings button in the profile card.
- Workouts: count, All/Premade/My templates filters, template cards, Start. Overflow opens Exercise library.
- Active: header, elapsed pill, exercise chips, target card, rest card, logged sets, logging card. Overflow: Finish workout, Discard workout, Edit exercise order, Add exercise. Selected exercise: Edit, Replace, Remove, Exercise settings. Logging card: side selector for unilateral exercises.
- Progress: Exercise progress and Workout history modes. Exercise progress keeps the exercise picker, range segmented control, e1RM card, three stat tiles, past workouts with expand and delete, and a Left/Right selector for unilateral exercises. Workout history lists complete finished sessions.
- Settings: appearance, global units, previous set, rest timer defaults and increment, data export/import, Import from Strong, profile link. Per-exercise unit, working rest, note, and unilateral switches live in Exercise settings.
- Full-screen editors: template, exercise, profile. Back arrow, no bottom nav.

**Active session persistence**

- Logged sets are written on tap, not on finish.
- The active session is a normal Room row. On launch, the Active tab shows it.
- Starting another session prompts Resume or Discard.
- Session elapsed time derives from `startedAt`, so it survives backgrounding.

**Per-exercise preferences**

- Phase 12 added the two nullable columns to `Exercise`. Add these helpers in `domain/Units.kt` and `domain/RestTimer.kt`:
  - `Exercise.effectiveUnit(global: WeightUnit): WeightUnit = weightUnitOverride?.let(WeightUnit::valueOf) ?: global`
  - `Exercise.effectiveWorkingRest(globalSeconds: Int): Int = restWorkingSecondsOverride ?: globalSeconds`
- `saveExercisePreferences(exerciseId, unitOverride, restWorkingSecondsOverride)` in Phase 12 updates only the two override columns. It validates rest at 0..600 and works for premade and custom rows. It never touches name, `nameLower`, muscle group, equipment, or the custom flag. Phase 17 extends it to the note and unilateral preference.
- Phase 17 extends this to `saveExercisePreferences(exerciseId, unitOverride, restWorkingSecondsOverride, note, isUnilateral)`. Note is capped at 2,000 characters and blank stores null. Unilateral is a boolean preference.
- Active Workout observes the selected exercise row by ID and derives `unit`. All existing `formatWeight`, `formatWeightValue`, `displayToKg`, step, target, and set-editor calls use that value. If the row is gone, use the global unit.
- `logSet` reads the session exercise's override in the same write path, then calls the extended rest resolver. Do not pass a rest value from the UI.
- Progress and Home add a small all-exercises flow that includes archived rows to resolve effective units; the existing `repository.exercises()` flow filters archived rows. Keep volume, profile, and height on `settings.unit`.
- The shared dialog is one small composable, opened from both entry points. It offers Unit: Default (current global), kg, lb. Working rest: Default (current global), or 0..600 with +/− using `restIncrementSeconds`, plus "Use default" to clear. Note is a multiline text field. Unilateral is a switch. Save calls the repository. Suggested tags: `exercise-settings`, `pref-unit-default|kg|lb`, `pref-rest-value|plus|minus|default`, `pref-note`, `pref-unilateral`, `save-exercise-prefs`.
- Exercise Library rows gain a menu for every row. Custom rows keep Edit, Archive, and Delete, plus Exercise settings. Premade rows get only Exercise settings.
- The Active target card gets a 48dp "Settings" text button for the selected exercise.

**Active session reorder**

- Add DAO methods:
  - `SELECT * FROM SessionExercise WHERE sessionId = :sessionId ORDER BY position` (suspend).
  - `UPDATE SessionExercise SET position = -position WHERE sessionId = :sessionId`.
  - `UPDATE SessionExercise SET position = :position WHERE id = :id`.
- Repository `reorderSessionExercises(sessionId, orderedIds)` runs inside `sessionWriteMutex` and a Room transaction:
  1. Load the session; require `status = ACTIVE`.
  2. Require `orderedIds` to contain exactly the session's exercise IDs, with no duplicates.
  3. Move all positions to their negative values, then write 1..N in the given order. Negatives are unique, so the unique `(sessionId, position)` index never collides mid-update.
- The dialog calls the repository on each move with the swapped ID list and disables the arrows while a write is in flight. It reads the same `sessionExercises` Flow, so the list updates live. Up/down buttons are disabled at the ends. Do not touch `TemplateExercise`.
- Reordering does not move logged sets because sets reference `sessionExerciseId`. Keep the selected exercise by ID. A running rest is untouched.

**Workout notes and structure edits (Phases 17-18)**

- The persistent exercise note is read from the `Exercise` row in Active Workout and Exercise Library. It is never copied into `SessionExercise`. Imported historical notes live on `SessionExercise.note`; Phase 26 also uses that field for native workout-specific notes.
- Add session structure operations to the repository, all inside `sessionWriteMutex` and one Room transaction:
  - **Add:** choose an exercise and prescriptions, insert at the end, mark `structureDirty`.
  - **Edit:** change sets, rep range, or target RIR, validate with the template rules, mark dirty. Logged sets and working indices are unchanged.
  - **Replace:** if the original has no logged sets, update it in place. Otherwise insert a new row immediately after it with `replacesSessionExerciseId` set, shift later positions, mark dirty, and keep the original row and its sets.
  - **Remove:** allowed only when the row has no logged sets. Delete it, clear links that point to it, renumber positions, mark dirty.
  - **Reorder:** the existing reorder operation also marks dirty.
- The finish flow reads `structureDirty`. When false, finish normally. When true, show a dialog with "Update template", "This workout only", and cancel.
- "This workout only" clears the dirty flag and finishes without touching the template.
- "Update template" builds a draft from the session rows in position order, excluding rows referenced by another row's `replacesSessionExerciseId`. It updates the custom template, recreates a missing custom template from the session name, or creates a custom copy of a premade with the existing unique-name pattern.
- Template save-back and session finish run in one transaction. A validation or write failure leaves the workout active and shows the error. The dirty flag persists across process death.
- Edits made to a template outside the active workout still do not change the session.

**Unilateral tracking (Phase 19)**

- Add `enum class SetSide { LEFT, RIGHT }` and a Room converter storing the enum name. Null means bilateral, unsided legacy, or imported.
- Side selection default: the opposite of the most recent logged side for the selected exercise in this session, else LEFT. The selector remains editable before logging.
- `workingIndex` continues to number all working/failure sets in completion order. Domain helpers compute per-side positions by filtering `side`, and source lookup flattens all occurrences of the exercise before filtering.
- `prefillFor` and the target card take the side about to be logged. A side switch re-renders the prefill target for that side.
- Analytics keys include the side. `exerciseStats`, `e1rmTrend`, `prSetIds`, and best-e1RM maps accept a side filter. Bilateral views use unsided sets only.
- Progress and Home add a Left/Right segmented control for unilateral exercises, defaulting to the side with the most recent set. Other exercises hide it.
- History rows show L/R labels. Set editing preserves the side and allows correcting it.
- Template and session prescriptions show "sets per side" for unilateral exercises.

**Whole-workout history (Phase 20)**

- `repository.history()` already returns complete FINISHED sessions. Add a mode enum in `ProgressScreen` and preserve the selected mode with `rememberSaveable`.
- Workout history cards show workout name, date, session note when present, exercises in position order, sets with side labels, and imported exercise notes.
- Replaced exercises appear as separate occurrences with their own sets. Do not collapse rows by exercise id.
- Reuse the existing unit resolution, weight formatting, PR badge, expandable sets, and delete-confirmation paths. Deleting from either mode removes the workout from both.
- Keep the existing exercise-filtered mode unchanged except for side labels and side filtering.

**Strong CSV import (Phase 21)**

- Add a small CSV parser in `data/` or `domain/` that handles quoted semicolons, escaped quotes, multiline fields, BOM, CRLF, and empty fields. Do not add a dependency.
- Parse into rows, group by `Workout #` while preserving order, and validate each group before mapping. Unsupported rows block the preview with row-level messages.
- Convert RPE with `10 - RPE`, half-up, clamped to the valid RIR range. Blank RPE stays null.
- Build a preview model: new workouts, skipped duplicate identities, date range, set counts by type, distinct source exercise names, and errors. Duplicate identity is `strong|<raw exported date-time>|<workout name>`; the raw date text avoids timezone-dependent identity changes.
- Exercise mapping: exact case-insensitive matches preselect. Seed names often differ from Strong names, for example `Seated Cable Row` versus `Seated Row (Cable)`, so unmatched names are expected. Unmatched names require mapping to an existing exercise or a new custom exercise with explicit name, muscle group, and equipment. Mapping two source names to one exercise is allowed; occurrences remain separate rows and exercise-specific views merge their sets. The exercise editor's defaults are not valid evidence for classifying imported exercises.
- Append only after preview succeeds. Missing custom exercises and all sessions/sets are inserted in one transaction. Use sentinel `templateIdSnapshot = "strong-import"` and the Strong workout name as `templateNameSnapshot`.
- Block import while a workout is active, matching backup import. Reuse the file-size guard and SAF picker.
- Add the route in `BuhatApp.kt` and "Import from Strong" in Settings below backup restore.

**Rest timer**

- On set log, compute `restEndsAt = now + resolved rest for the set's type and exercise` and persist it. If the duration is 0, do not start.
- In-app countdown ticks from `restEndsAt` using elapsed-realtime math, so it does not drift.
- Background alert: post an ongoing notification with a native countdown chronometer and schedule an exact `AlarmManager.setAlarmClock` broadcast at `restEndsAt`. The broadcast posts a completion notification with sound and vibration, cancels the ongoing notification, and clears timer state.
- Use `setAlarmClock` for the exact background alert. Android 13+ uses `USE_EXACT_ALARM` for this direct-APK app. Android 12/12L needs `SCHEDULE_EXACT_ALARM`; the app opens the system access screen, while the in-app countdown remains available if access is denied. The alarm icon appears during rest. If device testing shows unreliable delivery or the icon is unacceptable, replace with a foreground service (`specialUse` on Android 14+) behind the same timer interface. This is the Phase 4 decision gate.
- Skip, finish, discard, and starting a new rest cancel the alarm and notification.
- Notification permission is requested when the first rest starts. If denied, the in-app timer still works and a one-time hint explains that background alerts need permission.
- On app restart, read `restEndsAt`; if future, show the countdown, otherwise clear it. A reboot loses the alarm; opening the app clears stale state. Acceptable for v1.

**Export/import**

- Format version 3. Import accepts versions 1, 2, and 3. Formats 1 and 2 are patched with the new keys before JSON type validation. Root: `formatVersion`, `appVersion`, `exportedAt`, `profile`, `settings`, `exercises`, `templates`, `templateExercises`, `sessions`, `sessionExercises`, `sets`. Exercises carry `weightUnitOverride`, `restWorkingSecondsOverride`, `note`, and `isUnilateral`. Sessions carry `note` and `importKey`. Session exercises carry `note` and `replacesSessionExerciseId`. Sets carry `side`. `structureDirty` is omitted because exported sessions are finished and the flag is always false.
- SAF contracts: CreateDocument and OpenDocument, MIME `application/json`, suggested name `buhat-backup-YYYY-MM-DD.json`.
- Validate before touching the database: version, required fields, enum values, numeric ranges, unique IDs, referential integrity, timestamps.
- Read the whole file with a size cap (20 MB). Reject with a specific message.
- Import validates fully, replaces all Room data in one transaction, then writes profile/settings to DataStore and clears rest timer state. Room rolls back on failure. A DataStore failure after the Room commit is reported and retryable. Accepted: imported training data may remain with the previous profile/settings until the retry.
- File contents are plain text and include profile data. The UI warns that the file is not encrypted.

**Privacy and release**

- No INTERNET permission. No analytics, ads, or crash-reporting SDK.
- `android:allowBackup="false"` so profile and training data do not silently leave the device.
- Release signing key and `keystore.properties` live outside the repo and are gitignored. Losing the key means friends must uninstall and lose local data before installing an update.
- Disable Google backup; explicit JSON export is the only backup path.

### 4.5 Edge cases

- **Template changes during a session:** session snapshots exercises and targets at start. Editing or deleting the template outside the workout does not change the active session or history. In-workout add, edit, replace, remove, or reorder changes the session immediately and reaches the template only through the finish prompt.
- **Exercise rename/archive:** history uses `exerciseNameSnapshot`. Archiving hides an exercise from pickers but keeps history and templates working. Hard delete only when unreferenced; otherwise archive.
- **Deleted template:** sessions keep `templateIdSnapshot` and name; "Same template" history still works for sessions that used it.
- **Set edit/retype:** editing weight, reps, or RIR recalculates nothing stored. Changing type renumbers working indices chronologically for that exercise. Only the current session is editable.
- **Delete set:** deleting the last set recalculates the next target. Deleting a middle working/failure set renumbers later working indices so positions stay contiguous. Sets in finished workouts cannot be edited.
- **Process death:** active session, logged sets, selected exercise, and rest end time restore. An unlogged input row is lost.
- **Clock changes/reboot:** timer may drift or disappear; opening the app reconciles. Documented limitation.
- **Bodyweight sets:** weight 0 is valid. They count for sets and reps but produce no e1RM point.
- **Zero working sets:** finishing prompts to discard. A session with only warmups does not appear in analytics.
- **Import during active session:** blocked with "Finish or discard the workout first."
- **Invalid import:** validation writes nothing; the Room transaction rolls back on failure. A post-commit settings write failure is reported and retryable, and can leave imported training data with the previous profile/settings until retry. Newer format rejected.
- **Duplicate names:** exercise and template names unique case-insensitive. Blank names rejected.
- **Validation:** sets 1..10, repMin 1..30, repMax >= repMin, RIR 0..5, weight 0..1000 kg, reps 0..100, rest 0..600s. Template must have at least one exercise.
- **Unit change mid-session:** stored kg is untouched; all fields re-render in the new unit. Prefill uses converted values and rounds only for display. Changing an exercise override resets the unlogged form to that unit's prefill; logged sets stay kilograms.
- **Exercise preference change mid-session:** applies to the next set, target card, and rest timer. Previously logged sets and a running `restEndsAt` are unchanged.
- **Exercise deleted or archived:** archiving keeps the preferences. Hard delete removes them; history and charts for that exercise fall back to the global unit.
- **Rest override 0:** no rest starts for that exercise's working sets; warmup and failure keep their global defaults.
- **Reorder with logged sets:** sets stay attached by `sessionExerciseId`; only display order changes.
- **Reorder with one exercise:** arrows are disabled and no write occurs.
- **Reorder during rest or process death:** the timer is unaffected; positions are Room rows and restore on launch.
- **Replace before any logged sets:** the session exercise is updated in place. No replacement link or extra history row is created. From Phase 26, a nonblank workout-specific note requires confirmation before replacement clears it. Cancelling preserves the original exercise and note.
- **Replace after sets:** completed sets stay under the original row. The replacement row holds later sets and links back through `replacesSessionExerciseId`. Template save-back excludes the replaced row.
- **Remove with sets:** blocked with a clear message. Remove without sets deletes the row, clears links pointing at it, and renumbers positions.
- **Finish with a deleted template:** if a custom template was deleted elsewhere, "Update template" recreates it from the session name using the unique-name pattern.
- **Failed template save-back:** the transaction rolls back, the workout stays active, and the error is shown.
- **Dirty session after process death:** `structureDirty` is persisted, so the finish prompt still appears.
- **Note cleared:** blank input stores null and the note disappears from its active card. Persistent and workout-specific notes are independent. A new session never inherits a workout-specific note from history.
- **Note too long:** 2,000 characters accepted. Longer input and imported notes block save or preview instead of truncating.
- **Unilateral with old unsided logs:** unsided sets keep their volume and set counts but seed neither Left nor Right targets.
- **Unilateral side switch mid-exercise:** the next logged set uses the selected side. Earlier sets keep their side. Rest is unaffected.
- **Unilateral failure and warmup:** rest still follows the global type defaults. Only working rest uses the per-exercise override.
- **Unilateral off after side history:** side sets remain in history and whole-workout history. Bilateral targets use only unsided sets.
- **Repeated exercise in one workout:** history and workout history show each occurrence separately. Exercise-specific progress merges sets across occurrences.
- **Imported workout identity:** the sentinel template id is not a real template. Repeat imports skip the same raw date-time plus workout name even after a timezone change.
- **Unsupported Strong row:** the preview shows the row and writes nothing. There are no partial imports.
- **Old backup import:** formats 1 and 2 default notes and sides to null, replacement links to null, import keys to null, and `isUnilateral` to false.
- **New backup on an old app:** older builds reject format 3 as newer. Export before installing the update.
- **Mixed units in one list:** a finished workout can show Bench Press in lb and Leg Extension in kg. Each row resolves its own exercise's unit.
- **Notification permission denied:** timer remains usable in-app; no background alert until permission is granted.
- **Storage revoked during export/import:** operation fails cleanly; database untouched.

### 4.6 Validation approach

**Automated**

- Unit tests for progression: no history, below range, mid-range, top of range, per-position independence, fallback when a position is missing, Any workout vs Same template, bodyweight.
- Unit tests for Epley e1RM, PR chronology (strictly greater), 4-week, 30-day, 90-day, and 365-day window boundaries, volume excluding warmups.
- Unit tests for kg/lb conversion round trips and display formatting.
- Import tests: valid round trip, malformed JSON, missing references, duplicate IDs, newer version, transaction rollback.
- Unit tests for effective unit: override wins, null follows global, missing row follows global, kg and lb formatting.
- Unit tests for unit-aware progression: 2.5 kg bump, 5 lb bump, message text, bodyweight still never adds weight.
- Unit tests for rest resolution: working override, null fallback, warmup and failure always global, 0 override.
- Unit tests for kg display: two-decimal half-up rounding, trailing-zero stripping, zero, long converted values, and pound formatting unchanged.
- Unit tests for side positions and source selection: per-side numbering, unsided sets excluded, side switch, fallback position, repeated exercise occurrences.
- Unit tests for side-aware analytics: PR keys include side, e1RM series separate, set count and volume add each side once.
- Unit tests for note validation: 2,000 accepted, 2,001 rejected, blank stores null.
- Unit tests for template draft exclusion: replaced rows excluded, replacement rows included, order preserved, missing template recreated, premade copied.
- Unit tests for the finish dirty flag: add, edit, replace, remove, and reorder set it; set logging and notes do not.
- Unit tests for the Strong parser: quoted semicolons, escaped quotes, multiline notes, BOM, CRLF, empty fields, and malformed rows.
- Unit tests for Strong mapping: RPE-to-RIR table, blank RPE null, failure does not add a rep, rest rows ignored, workout grouping, duplicate identity, date parsing.
- Backup tests: format 1 and 2 import defaults; format 3 round trip; invalid side, duplicate import key, overlong note, and dangling replacement link rejected.
- Room migration tests: 3->4 keeps rows and sets defaults; 1->4 and 2->4 chains work; commit schema 4 JSON.
- Room in-memory tests for DAO constraints, cascade deletes, working-index uniqueness, import-key uniqueness, active-session queries.
- Device tests: shared dialog from Library and Active, premade note and preferences allowed with content unchanged, lb logging and target, rest override starts the right countdown, reorder persists across process death and appears in history, template unchanged for This workout only, add/edit/replace/remove flows, finish prompt branches, unilateral logging and rest, history modes, Strong preview and rollback.
- `.\gradlew.bat testDebugUnitTest --console=plain` and `.\gradlew.bat assembleRelease` must pass before release.

**Manual on the test phone**

1. Fresh install, airplane mode, seeded content visible.
2. Create custom exercise and template; edit, reorder, duplicate, delete.
3. Start workout; log warmup, working, failure; verify each set position's target and prefill.
4. Kill the app from recents mid-session; reopen; session and logged sets restore.
5. Start a 1:00 rest; background and lock the screen; confirm notification countdown and completion sound/vibration within ±2s; repeat with Skip.
6. Finish; verify history, charts, volume, working sets, sessions, and PR badges against a hand calculation.
7. Change theme and units; verify every screen and conversion.
8. Export, clear app data, import, compare counts and values. Try a corrupted file and a newer-version file.
9. Install the signed release over the previous release with a higher versionCode; confirm data survives.
10. Set Bench Press to lb and Leg Extension to kg. Log both. Verify input, target, logged rows, past workouts, and each exercise's Progress chart use the right unit while volume stays global.
11. Give one exercise a working-rest override. Log a warmup, a working set, and a failure set. Verify only the working rest uses the override.
12. Reorder exercises mid-session. Finish and choose "This workout only". Verify the finished workout order and that the template order is unchanged.
13. Install over the current v1.0.1 release. Confirm exercises, templates, sessions, and preferences survive. Import a format-1 backup and confirm overrides default to global.
14. Set a note on a premade exercise, start a workout, verify the note appears, edit and clear it, restart, and confirm the final value.
15. Add, edit, replace, and remove exercises mid-workout. Finish with "This workout only" and confirm the template is unchanged. Repeat with "Update template" on a custom template and on a premade, and confirm the custom copy behavior.
16. Mark an exercise unilateral. Log three Left and three Right sets. Confirm rest after each side, six working sets, separate targets, L/R labels, and separate Progress data.
17. Open Workout history, open a session without using the exercise picker, verify mixed units and repeated exercise occurrences, and delete it from both modes.
18. Import a Strong CSV. Verify preview counts, mapping, notes, RPE conversion, and unsided sets. Reimport and confirm zero new workouts. Try an unsupported row and confirm nothing is written.
19. Enter 225 lb in an exercise, switch its unit to kg, and switch back. Confirm the display shows at most two decimals and returns to 225 lb without changing the stored kilogram value.

**Visual**

- Compare each of the five designs at the test phone's resolution in dark and light themes.
- Check 1.3× font scaling, long exercise/template names, empty states, and one-handed logging.
- Check the note field, unilateral switch, finish prompt, add/edit/replace/remove dialogs, Progress mode control, side selector, and Strong import preview at 1.0× and 1.3× font scale.

### 4.7 Seed content

**Premade templates**

| Template | Exercises (sets × rep range) | Total sets |
|---|---|---|
| Push Day A | Bench Press 3×6-8, Incline Dumbbell Press 3×8-10, Cable Fly 3×10-12 | 9 |
| Pull Day A | Barbell Row 3×6-8, Lat Pulldown 3×8-10, Seated Cable Row 3×8-10, Face Pull 3×12-15, Barbell Curl 4×8-12 | 16 |
| Leg Day | Back Squat 3×5-8, Romanian Deadlift 3×6-8, Leg Press 4×10-12, Leg Curl 3×10-12, Standing Calf Raise 4×12-15 | 17 |
| Push Day B | Overhead Press 3×6-8, Incline Barbell Press 3×8-10, Lateral Raise 4×12-15, Triceps Pushdown 3×10-12 | 13 |
| Pull Day B | Deadlift 3×5-6, Chin-up 3×6-10, Chest-Supported Row 3×8-10, Hammer Curl 3×10-12 | 12 |
| Leg Day B | Front Squat 3×6-8, Hip Thrust 3×8-10, Walking Lunge 3×10-12, Leg Extension 3×10-12, Seated Calf Raise 4×12-15 | 16 |

The first three match the counts visible in the Workouts design: 3/9, 5/16, 5/17.

**Exercise library**

- Chest: Bench Press, Incline Bench Press, Dumbbell Bench Press, Incline Dumbbell Press, Cable Fly, Pec Deck, Push-up, Dip.
- Back: Barbell Row, Pendlay Row, Lat Pulldown, Pull-up, Chin-up, Seated Cable Row, Chest-Supported Row, Single-Arm Dumbbell Row, Face Pull, Straight-Arm Pulldown, Back Extension.
- Shoulders: Overhead Press, Seated Dumbbell Press, Arnold Press, Lateral Raise, Rear Delt Fly, Upright Row.
- Biceps: Barbell Curl, Dumbbell Curl, Hammer Curl, Preacher Curl, Cable Curl.
- Triceps: Close-Grip Bench Press, Triceps Pushdown, Overhead Triceps Extension, Skull Crusher, Bench Dip.
- Quads: Back Squat, Front Squat, Leg Press, Hack Squat, Leg Extension, Walking Lunge, Bulgarian Split Squat.
- Hamstrings: Romanian Deadlift, Good Morning, Leg Curl, Nordic Curl, Stiff-Leg Deadlift.
- Glutes: Hip Thrust, Glute Bridge, Cable Kickback.
- Calves: Standing Calf Raise, Seated Calf Raise.
- Core: Plank, Hanging Leg Raise, Cable Crunch, Ab Wheel.

Equipment values: Barbell, Dumbbell, Cable, Machine, Bodyweight, Other. Muscle group values: Chest, Back, Shoulders, Biceps, Triceps, Quads, Hamstrings, Glutes, Calves, Core. All seed rows are `isCustom = false`, have null unit/rest overrides, null notes, and `isUnilateral = false`. Users can create custom exercises. Premade names, muscle groups, and equipment stay read-only; only the preference fields (unit, working rest, note, unilateral) are editable. No seed version bump is needed.

### 4.8 Schema, backup, and Strong import details (Phases 15-22)

**Schema 4 migration**

Room schema becomes 4. All new fields are nullable or have defaults. Migration 3->4:

```sql
ALTER TABLE Exercise ADD COLUMN note TEXT;
ALTER TABLE Exercise ADD COLUMN isUnilateral INTEGER NOT NULL DEFAULT 0;
ALTER TABLE WorkoutSession ADD COLUMN note TEXT;
ALTER TABLE WorkoutSession ADD COLUMN importKey TEXT;
ALTER TABLE WorkoutSession ADD COLUMN structureDirty INTEGER NOT NULL DEFAULT 0;
ALTER TABLE SessionExercise ADD COLUMN note TEXT;
ALTER TABLE SessionExercise ADD COLUMN replacesSessionExerciseId TEXT;
ALTER TABLE LoggedSet ADD COLUMN side TEXT;
CREATE UNIQUE INDEX index_WorkoutSession_importKey ON WorkoutSession(importKey);
```

Commit the generated schema 4 JSON. Do not edit or replace the existing schema 1-3 files. The existing unique `(sessionExerciseId, workingIndex)` index is unchanged. `HistorySetRow`, `HistoryExercise`, `HistorySession`, and `LoggedSetRecord` carry the new note, side, and import metadata needed by the UI.

**Backup format 3**

- `BackupExercise`: `note`, `isUnilateral`.
- `BackupSession`: `note`, `importKey`.
- `BackupSessionExercise`: `note`, `replacesSessionExerciseId`.
- `BackupSet`: `side`.
- `structureDirty` is omitted because backup validation only accepts finished sessions, where it is always false.
- `BACKUP_FORMAT_VERSION` becomes 3. New fields use `@Required` with defaults, so a format 3 file must contain them. Formats 1 and 2 are patched with the new keys before JSON type validation, the same way format 1 is currently patched for format 2 fields.
- Validation adds: note length at most 2,000 characters; `side` null or a valid `SetSide`; `importKey` nonblank when present, bounded in length, and unique across non-null keys; `replacesSessionExerciseId` references another session exercise in the same session and not itself.
- A format 3 backup restores all new fields. A format 2 backup defaults notes, side, and links to null and `isUnilateral` to false. A format 1 backup does the same and also defaults the unit and rest overrides.

**Weight display fix**

Change `formatKg` to round half-up to two decimal places, then strip trailing zeros. Keep pound formatting at one decimal. Do not round stored kilograms; targets, prefills, and editing keep the canonical value. Extend `UnitsTest` with converted values and two-decimal cases.

**Strong CSV source evidence**

The supplied text contains workout numbers 1 through 33, dated 2026-06-24 through 2026-08-30. No local copy was found in the repository or the approved temporary directory. Original bytes, encoding, BOM, and line endings have not been inspected, and no exhaustive parser run has been made. The format below is the evidence to implement against.

**Strong columns**

13 named columns, semicolon delimiter, double-quoted fields, `.` decimal separator, empty fields as `""`. A record is an exercise event, not always a set.

| Column | Format and meaning | Mapping |
|---|---|---|
| `Workout #` | Integer-like text repeated within a workout | Group rows in one file. Not a cross-export identity |
| `Date` | `yyyy-MM-dd HH:mm:ss`, repeated, no zone | Parse as device local time. Assume start time |
| `Workout Name` | Text such as `FBEOD` or `FB x3` | Display name. Does not create a template |
| `Duration (sec)` | Whole seconds, repeated | Read once per workout. Finish is start plus duration |
| `Exercise Name` | Full source name | Preserve in history. Map to a Buhat exercise for data keys |
| `Set Order` | Number, `W`, `F`, `Rest Timer`, or `Note` | Row discriminator |
| `Weight (kg)` | Decimal kilograms, sometimes long tails | Store as kg. Blank on a set row means bodyweight 0 |
| `Reps` | Integer text on set rows | Completed reps. Failure does not add a rep |
| `RPE` | Optional decimal including `8.5` and `9.5` | Convert to integer RIR |
| `Distance (meters)` | Empty in the sample | Populated value blocks the import |
| `Seconds` | Decimal seconds on rest rows | Rest metadata, never a set |
| `Notes` | Text on `Note` rows, including an empty row | Preserve under the session exercise |
| `Workout Notes` | Empty in the sample | Preserve on the session when nonempty |

**Strong row types**

| `Set Order` | Treatment |
|---|---|
| Positive integer | Working set |
| `W` | Warmup. Excluded from progression and totals |
| `F` | Failure set. Counts as working and uses the recorded reps |
| `Rest Timer` | Ignore as a set. Do not add its seconds to duration |
| `Note` | Exercise note metadata |
| Unknown tag, including drop sets | Block the import with a row-level error |

Group by `Workout #` while preserving row order. Each imported session is `FINISHED`, with `startedAt` parsed from `Date` as device local time and `finishedAt = startedAt + duration`. Convert RPE with `10 - RPE`, half-up, clamped to 0..5. Expected RIR for RPE 6, 6.5, 7, 7.5, 8, 8.5, 9, 9.5, 10 is 4, 4, 3, 3, 2, 2, 1, 1, 0. Blank RPE stays null. Invalid values block the import. Blank weight on a set row becomes 0.0. Missing reps on a set row block the import. Validate that date, name, and duration are consistent within a group. Skip groups with no working/failure sets and report them. Ignore source set numbers for indexing and assign working indices in row order. Assign synthetic completion timestamps in row order inside the workout's start and finish. Imported sets stay unsided and never seed Left or Right targets. Join multiple note rows for one exercise occurrence with blank lines. A blank note stores null and never inherits from another workout. Use the first nonblank workout note; differing nonblank values in one workout block the import.

Import identity is `strong|<raw exported date-time>|<workout name>`. The raw date text avoids timezone-dependent identity changes. Reject duplicate identities inside one file. Preview skips identities already in the database. Preview everything before writing. Any parse, mapping, range, or unsupported-field error blocks the whole import with no partial writes. Import creates missing custom exercises and all sessions in one transaction and does not call the destructive backup restore path. Only exercises present in the export can be recovered; unused Strong custom exercises remain absent.

### 4.9 New feature handoff: summaries, duplication, sharing, and notes

This section describes planned behavior, not completed work. User choices are recorded in section 3. Minor UI and implementation choices below are assumptions that the implementer may refine without changing those choices. No code, build, emulator run, or image-sharing trial was performed in the planning session.

**Approaches considered:** Extend the existing saved-session flow and render export pages from its data (selected implementation assumption). Persisting a second summary record would duplicate data already stored in Room and add consistency/migration work. Capturing the visible screen would miss offscreen sets and include notes or controls that the user excluded from images. Reusing the session plus a dedicated paginated renderer is the smallest approach that meets the confirmed behavior.

#### 4.9.1 Verified starting point

Buhat is a single-module offline Android app, Kotlin + Compose + Room, with manual dependency injection. Source paths in this subsection are relative to `app/src/main/java/com/buhat/tracker/` unless otherwise stated. Line references describe commit `d0455be`; find the named symbols again if the checkout changes.

| Existing code | Verified behavior | Planned use/change |
|---|---|---|
| `ui/screens/ActiveWorkoutScreen.kt:118-160,384-405` | `ActiveWorkoutScreen` observes the active session. Its `ActiveSession` child owns a coroutine scope and disappears when the session becomes FINISHED. `finish` saves and cancels rest, but does not navigate | Put finish completion/navigation ownership above this disappearing child. Open the exact finished session ID once |
| `data/BuhatRepository.kt:650-685` | `finishSession` serializes through `sessionWriteMutex`, rejects no working sets, optionally saves the template transactionally, commits FINISHED, then clears DataStore rest state | Preserve finish rules and distinguish transaction failure from a rest-cleanup failure after commit |
| `ui/BuhatApp.kt:78-134,137-194` | Root `NavHost` holds editor routes. Tabs are state inside `TabsScreen`; Active and Progress currently have no summary callbacks | Add a `workout-summary/{sessionId}` route and callbacks from Finish and whole-workout history |
| `data/local/Entities.kt:86-128` | `WorkoutSession` already stores `startedAt`/`finishedAt`; `SessionExercise` already has `id`, `position`, `note`, and replacement link | Derive summaries and save session notes with no new persisted fields |
| `data/local/BuhatDao.kt:311-317,430-440` | `FinishedWorkout` relates one session to `HistoryExerciseRows`, each with its exercise row and sets. Existing queries read latest/all finished workouts | Add a single-session, FINISHED-only observable lookup by ID using these relations |
| `data/BuhatRepository.kt:475-476,736-751`; `domain/Models.kt:23-39` | `history()` returns complete workouts; its domain mapping retains occurrence order but omits `startedAt` and session-exercise IDs | The summary needs the complete selected relation, including timestamps and occurrence IDs. Do not infer duration from set timestamps or load all history just to find one ID |
| `ui/screens/ProgressScreen.kt:374-430,484-497` | `WholeWorkoutCard` renders occurrence notes and all sets; `HistorySetLine`, `workingPositions`, `analyticsWeight`, and `workoutDate` provide formatting | Add a View summary action to whole-workout cards. Reuse the set-row presentation with only the visibility/extraction needed by the new screen |
| `domain/Analytics.kt:89-97`; `domain/Models.kt:9-10`; `domain/SessionRules.kt:40-54` | Working/failure rows count toward analytics. `rirLabel` displays 4/5 as `4+`. `formatElapsed` handles hours and clamps negative elapsed time to zero | Add one pure totals calculation following those rules; reuse formatting |
| `ui/screens/WorkoutsScreen.kt:151-159,266-290`; `data/BuhatRepository.kt:307-323,695-703` | UI exposes Duplicate only on premade cards. `duplicateTemplate` already accepts any source and copies prescriptions with unique copy naming | Expose that same action for custom cards. Existing custom Edit/Delete and premade Duplicate remain |
| `data/BuhatRepository.kt:356-469,516-553` | New session rows have null notes. Edit uses `copy`; replacement before sets reuses the row; replacement after sets inserts a blank row; removal deletes an unlogged row | Add a guarded session-note write. Clear confirmed notes on in-place replacement, retain original notes on replacement after sets |
| `ui/screens/ExerciseLibraryScreen.kt`, `ExerciseSettingsDialog`; `domain/ContentRules.kt` | Persistent notes have explicit Save/Cancel, blank normalization, and `MAX_NOTE_LENGTH = 2000` | Reuse conventions. Keep the new workout-note editor separate from persistent Exercise settings |
| `data/Backup.kt:31,106-117,340,469-485`; `data/local/BuhatDatabase.kt:18` | Schema 4 and backup format 3 already carry and validate `SessionExercise.note` | Add native-note round-trip coverage. No schema/format bump is expected |
| `app/src/main/AndroidManifest.xml`; `app/build.gradle.kts:118-143` | No share provider exists. AndroidX Core 1.15.0, Compose UI/graphics, and the test dependencies are installed | Add a restricted FileProvider and platform PNG/intent code. No new dependency is expected |
| `ui/theme/Color.kt`, existing typography/resources | Dark/light app palettes and bundled font system already exist | Summary follows app theme. Export uses the fixed Buhat dark palette and the same typography |

Existing test locations:

- Unit tests: `app/src/test/java/com/buhat/tracker/domain/` (`AnalyticsTest`, `SessionRulesTest`, `UnitsTest`) and `data/BackupTest.kt`.
- Device data tests: `app/src/androidTest/java/com/buhat/tracker/data/` (`ContentRepositoryTest`, `SessionRepositoryTest`, `HistoryRepositoryTest`, `BackupRepositoryTest`).
- Device UI tests: `app/src/androidTest/java/com/buhat/tracker/ui/` (`ActiveWorkoutTest`, `ProgressScreenTest`, `ScreenTest`) and `app/src/androidTest/java/com/buhat/tracker/TabNavigationTest.kt`.
- Full runner: `.opencode/skills/e2e-testing/scripts/run-e2e.ps1`. Test catalog: `.opencode/skills/e2e-testing/references/test-catalog.md`. Load the e2e-testing skill before implementation verification.

#### 4.9.2 Summary flow and calculations

**Flow**

1. Finish keeps the existing structural-change prompt. Both successful choices open the same summary. A workout without working/failure sets still offers discard instead.
2. Navigate only after the intended session is confirmed FINISHED. Pass its ID, never a “latest workout” query result. Disable duplicate finish requests while the operation is in flight.
3. The summary is a read-only full-screen route with name snapshot, date, frozen elapsed duration, totals, and exercise occurrences in session order. Within each occurrence, show all logged sets in completion order with type, weight/unit, reps, RIR when present, and existing L/R position labels.
4. Show a small “Working + failure sets; warmups excluded from totals” explanation. Warmups still appear in the record. Rows with no sets may show “No sets logged” and a saved note, but contribute nothing to totals.
5. Phase 26 adds native workout-specific notes to this display. Existing imported exercise and workout notes are also readable here. Current persistent exercise notes are not historical notes and are not injected into the summary.
6. Share opens the Compact/Full preview described below. Closing a summary opened after Finish returns to Workouts. Closing one opened from History returns to that History context. These return destinations are UI assumptions.
7. Progress > History adds View summary without removing existing expand/delete behavior. Native, older, and Strong-imported finished workouts use the same route.

**Calculation contract**

- Use the saved template/workout name, not the current template record. Renaming or deleting a template does not change the summary heading.
- Duration is `formatElapsed(startedAt, finishedAt)`, not the time the summary opens. It includes rest, pauses in activity, and background time. Long imported durations may exceed 24 hours and must not wrap.
- Eligible sets are all WORKING and FAILURE rows across all occurrences and sides. Warmups are excluded from the three totals below.
- Set count is eligible row count. Each logged Left or Right side counts once. A zero-rep logged working set still counts as a set, matching the current data rules.
- Rep count is the sum of eligible `reps`. A failure set adds only its recorded reps. Use an aggregate type that cannot overflow on a normal large history import.
- Volume is the sum of stored `weightKg × reps`, with no unilateral multiplier. Convert the aggregate once to the global unit using existing formatting, not each rounded display value.
- Exercise count is distinct `exerciseId` values with eligible sets (assumption). A unilateral exercise counts once. Repeated occurrences count once in this number but remain separate in the detailed list.
- Per-set weights use the exercise's current effective unit, including archived exercises, with global fallback when missing. Aggregate volume uses the global unit.
- A bodyweight set contributes sets and reps, with zero volume when external weight is zero.

**Small implementation**

- Add a FINISHED-only DAO query by session ID returning the existing `FinishedWorkout` relation, and a repository read for the summary. Keep occurrence IDs and positions so notes and repeated rows cannot be merged accidentally.
- Add the small pure totals helper in `domain/` (proposed `WorkoutSummary.kt`) and a screen in `ui/screens/WorkoutSummaryScreen.kt`. Those names are proposed, not existing files.
- Reuse the existing set-line component, effective-unit lookup, duration/date/RIR formatting, cards, and typography. Extract only presentation shared by this screen and history.
- A callback added at the end of `finish` inside the existing `ActiveSession` scope is insufficient: its parent stops composing it on FINISHED. Own the finish operation and completion callback in a surviving parent or lifecycle owner, and test the real Room emission timing.
- Keep the repository transaction atomic for template update plus finish. If it fails, remain active and show the error. If the transaction committed but DataStore/timer cleanup then fails, preserve the saved workout, show its summary with a cleanup error/retry, and do not ask the user to finish a second time.
- Retain the session ID in navigation state through Activity recreation. After process death between commit and navigation, the workout remains recoverable from History; no new durable “pending summary” setting is required.
- Loading, missing/deleted workout, and read errors must be distinct. A missing route ID never falls back to another workout. Read errors allow retry and back.

#### 4.9.3 Custom-template duplication

- Add Duplicate template to custom cards alongside Edit and Delete, calling the existing `duplicateTemplate`.
- Preserve ordered exercise IDs, working sets, rep range, and target RIR. Create new template and template-exercise row IDs. The referenced exercise-library rows remain shared, including their persistent preferences.
- Keep existing names such as `Push Day A (copy)` and `Push Day A (copy 2)`. The new copy is editable, and editing/deleting it cannot alter the source template, active snapshots, or history.
- Stay on the current Workouts filter; a custom copy is visible in All and My templates. Renaming uses the existing editor. Do not introduce a second copying implementation.
- A failed save shows the existing error and does not leave a partial copy. Rapid taps should not launch overlapping copy writes from one card.

#### 4.9.4 Workout-specific exercise notes

**Editing**

- Under the selected exercise in Active, distinguish the existing persistent cue from “This workout's note”. Provide Add note/Edit note, a multiline field, Save, and Cancel.
- The editor is keyed by `SessionExercise.id`, not only `exerciseId`. Switching exercises, delayed Room emissions, and Activity recreation must not transfer a draft to another occurrence.
- Save explicitly writes the occurrence's `SessionExercise.note`. Validate the 2,000-character limit using the existing convention, retain entered content on write failure, and normalize blank/whitespace-only input to null. Do not silently truncate.
- Saved notes survive process death. Drafts survive Activity recreation using the current dialog patterns; unsaved drafts are not promised across a full process kill.
- Add a repository operation such as `saveSessionExerciseNote(id, note)` using `sessionWriteMutex` and the existing ACTIVE checks. Update only that row's note. It must not set `structureDirty`, alter prescriptions, or update `Exercise.note`.
- Notes cannot be edited after Finish, including imported notes. The summary and whole-workout history read the saved field. Starting another workout starts its session notes blank. Persistent cues remain available through Exercise settings.

**Structural changes**

- Reorder and prescription edits keep the note attached to the same occurrence.
- Replace after any logged sets: keep the original row's sets and note. The replacement starts with a null session note, using the current insert-new-row behavior.
- Replace before any sets, no session note: keep the existing in-place replacement.
- Replace before any sets, nonblank session note: after choosing the new exercise, ask whether to replace it and remove the original note. Cancel changes nothing. Confirm clears the note in the same transaction as replacement. Never carry it into the new exercise or clear the persistent cue.
- Make the destructive choice explicit at the repository boundary as well as the UI. A caller that has not confirmed note removal must not accidentally erase a noted row. Recheck the row's current sets and note under the mutex before applying the chosen path.
- Remove an unlogged exercise with a note: the removal confirmation explicitly includes its workout note. Cancel preserves it. A row with logged sets still cannot be removed.
- Template save-back never copies session notes into a template or the exercise library. Note-only changes never trigger the template update prompt.
- Discard deletes the workout and its session notes under the existing confirmation. Existing persistent notes are unaffected.

**Compatibility**

Schema 4, backup format 3, and Strong parsing already support the field. Exercise cues and imported notes must remain byte-for-byte unchanged by this feature. Verify a native note round trip through the existing backup mapping, including old format-1/2 imports defaulting to null. Do not add a migration for behavior that uses an existing column.

#### 4.9.5 Compact and Full record image sharing

**User flow and content**

1. Tap Share on any finished summary.
2. A preview defaults to Compact and offers Full record. Mode choice is local to this preview (assumption).
3. Compact contains Buhat branding, workout name/date/duration, the same exercise/set/rep/volume totals, and names of exercises with performed sets. Keep occurrence order, including repeated names where separate occurrences were performed.
4. Full record contains the same header/totals plus every performed set, including warmups, with the same type, weight, unit, reps, RIR, and side labels as the in-app summary. Exercises with no sets are omitted from both image modes.
5. Both modes exclude persistent notes, session-exercise notes, imported workout notes, profile name/photo/body measurements, and app controls. Do not capture the screen as a screenshot.
6. Preview all numbered pages, show the page count, and offer Share. The chosen mode produces readable 4:5 pages. Compact normally fits one page, but long names/lists must also paginate rather than silently truncate.
7. Send the generated PNGs through Android's share sheet. Cancelling preview or the chooser does not change workout data. A chooser launch is not proof that the user posted anything.

**Rendering**

- Use 1080 × 1350 pages (assumption) with fixed Buhat dark theme colors from `ui/theme/Color.kt` and the bundled font. Preview controls follow the current light/dark app theme.
- Use platform `Bitmap`/`Canvas` and measured text layout, such as `StaticLayout`, for offscreen export. This avoids depending on the visible portion of a scrolling Compose screen or adding an image library.
- Build page content from the same calculated summary and formatted set records used on screen. Do not recompute totals independently for sharing.
- Measure wrapped text before paging. Keep an exercise heading with at least its first set. If an exercise continues onto another page, repeat its heading with “continued”. Repeat enough workout identity and page numbering to identify each image. Never split a set record, drop rows, or shrink all text to force a single page.
- Freeze the workout data, mode, and effective units for one preview/share generation. A mode change regenerates the preview. If the source disappears, invalidate the preview and show the missing-workout state instead of sharing stale files. Share the same files that were previewed.
- Render/compress one full-size page at a time on an appropriate background dispatcher; do not retain a bitmap for every page. Load previews lazily. Show a busy state and prevent overlapping generations.
- A render/write failure leaves the summary usable and permits retry. Delete only incomplete files from that failed generation. Never report a completed share without valid nonempty images.

**Android handoff**

- Proposed new code: a small `ui/WorkoutSummaryShare.kt` renderer/share helper and `app/src/main/res/xml/workout_share_paths.xml`. Keep drawing, page layout, and file sharing together unless their size genuinely requires a split.
- Use the already installed AndroidX Core FileProvider. Declare authority `${applicationId}.workout-share`, `exported=false`, and URI grants. Expose only a dedicated `cacheDir/workout-share/` subdirectory, not the whole cache or filesystem.
- Use PNG MIME type, `content://` URIs, read grants, and ClipData. Use `ACTION_SEND` with `EXTRA_STREAM` for one page and `ACTION_SEND_MULTIPLE` with ordered streams for multiple pages, wrapped in a chooser.
- Do not add network, broad storage, or media-library permissions. The receiver app handles its own posting/network behavior.
- Use unique per-generation file names, without note or profile content. Keep files after launching the chooser because the receiving app may read asynchronously. Prune expired generations on a later share (24-hour retention is an assumption), leaving the current preview/generation intact.
- Handle no compatible receiver, missing files, storage failures, cancellation, and return from the chooser without losing the summary.
- Receiving apps may impose their own image-count or import limits. Validate one-page and multipage handoff on a real installed social app before release. Do not promise direct publishing, a posting confirmation, or universal carousel support.

#### 4.9.6 Hand-computed acceptance fixture

Create a finished 45-minute session with these ordered occurrences. Each row below is a fixture specification, not generated test output.

| Occurrence | Performed sets | Workout-specific note |
|---|---|---|
| Bench Press, first occurrence | Warmup 40 kg × 10; Working 80 kg × 8, RIR 2; Failure 80 kg × 6, RIR 0 | `Bench note only` |
| Unilateral Cable Raise | Working Left 10 kg × 12, RIR 4; Working Right 10 kg × 10, RIR null | `Cable note only` |
| Push-up | Working 0 kg × 15 | null |
| Bench Press, later occurrence | Working 60 kg × 10 | `Second bench occurrence` |
| Calf Raise | Warmup 20 kg × 5 only | null |
| Unperformed exercise | No sets | `Skipped today` |

Expected summary:

- **3 exercises**, **6 working/failure sets**, **61 reps**, **1,940 kg volume**, **45:00 duration**.
- Calculation: reps = 8 + 6 + 12 + 10 + 15 + 10 = 61. Volume = 640 + 480 + 120 + 100 + 0 + 600 = 1,940 kg.
- The detailed record contains all **8 performed sets**, including both warmups. Both Bench occurrences and their notes remain separate. Calf Raise and the unperformed row do not increase the exercise total.
- Setting Bench Press to lb renders 80 kg as **176.4 lb** and 60 kg as **132.3 lb**, while volume remains **1,940 kg** with the global unit set to kg. Switching global to lb changes aggregate volume to **4,277 lb** with current formatting and leaves canonical values unchanged.
- Left/Right are separate set rows, not a multiplier; RIR 4 renders `4+`, and null RIR has no invented value.
- Compact exports the performed exercise names without set detail. Full exports all eight set records. Neither exports any fixture note, even though notes are visible in-app.
- Add enough long-name exercises/sets to force multiple image pages. Verify every set ID appears exactly once in the full page-content model, every rendered row fits its page, and the actual PNG preview is readable at phone size. Do not use the production totals helper to generate expected test values.

### 4.10 Gym-specific progress, warm-ups and monthly review (Phases 29–35)

Keep one offline Kotlin/Compose app. Store gyms, session assignments and pending warm-ups in Room. Store training level in the existing Profile DataStore. Derive comparisons and reports from completed sets. Keep per-set double progression intact.

#### 4.10.1 Storage and history

Paths below are relative to `app/src/main/java/com/buhat/tracker/` at `5d08639`. Unit and device tests use the same package paths under `app/src/test/java/` and `app/src/androidTest/java/`. Names introduced below are proposed contracts.

- `data/local/Entities.kt:77–158`, `BuhatDatabase.kt:9–57`, `BuhatDao.kt:140–325,403–447`, `AppContainer.kt:76`: Room **4 → 5**. Add `Gym(id, name, nameLower)` with UUID identity and case-insensitive uniqueness, nullable `WorkoutSession.gymId` referencing it, and `PendingWarmup(id, sessionExerciseId, position, weightKg, reps, rir, side)` with a cascading occurrence reference and unique occurrence/position. Use the same weight, rep, RIR and side types as `LoggedSet`. An empty queue stays empty. No completion time or working index belongs on a pending row.
- Validate trimmed gym names using `MAX_TEXT_LENGTH` (200), reject blanks, duplicates and the reserved label “Unassigned”. Keep saved gyms independent of workout deletion. Derive most recent use from session start time. Display names through the saved gym list. `null` means Unassigned only. A named gym never reads Unassigned data. Unassigned sessions can compare only with each other, and may contain mixed machines until corrected.
- `data/ProfileStore.kt:13–52`, `ui/screens/ProfileEditorScreen.kt:47–154`: add nullable `Profile.trainingLevel` with `BEGINNER`, `INTERMEDIATE`, `ADVANCED`. Allow setting, changing and clearing it. Missing level keeps arrows enabled and shows a small Profile prompt in place of a plateau warning.
- `data/Backup.kt:31–56,94–104,134–224,244–366,382–384,453–468` and `data/BuhatRepository.kt:825–897,1000–1014`: JSON **3 → 4**. Export gyms, session gym IDs and profile level. Require the new keys in v4, validate references, uniqueness, names and level before replacing anything. Patch formats 1–3 with empty gyms, null gym IDs and unset level after the existing upgrades. Keep existing active-workout guards, atomic Room replacement and preference-write retry. Delete sessions before gyms and insert gyms before sessions. Keep Strong import keys intact and default new imports to Unassigned. Exclude pending rows because export is blocked during workouts.
- `domain/Models.kt:23–42`, both repository history mappings at `:783–823` and every flat history projection in `BuhatDao.kt`: propagate `gymId`. Compare nullable IDs with SQLite `IS :gymId`. Scope outer queries and candidate subqueries **before** ordering and limiting. Keep deterministic ties by session ID and then set completion time/ID. An active workout never supplies its own history.
- `domain/Progression.kt:14–83`, `BuhatRepository.kt:546–562`, `BuhatDao.kt:208–265`: reuse `sourceSessionFor`, `exerciseSetsInSession`, `numberWorkingSets` and `nextTarget` on gym-filtered rows. For the reference, targets, prefill, warm-ups and arrows, “Same template” prefers the same template at this gym and falls back to any template at this gym only when none exists. Plateau counting never uses this fallback. “Any workout” stays inside the gym. A first visit has no prior values. The target may still borrow the last working set for a missing position. Arrows require an exact matching position.

#### 4.10.2 Start, correction and navigation

- `ui/screens/WorkoutsScreen.kt:136–152,206–245`, `data/BuhatRepository.kt:562–601`: confirm the gym before calling `startSession(templateId: String, gymId: String?): String`. Cancel leaves no new session. Resume keeps the existing gym. On “Discard and start”, choose the new gym before discarding anything. Recheck the active ID and gym on commit. Protect against duplicate taps and preserve the old session and timer if replacement fails.
- Use `ProgressScreen.kt:214–225` History selection for one or several workouts. Show the destination and count before writing. `assignGym(sessionIds: Set<String>, gymId: String?)` must update only those finished sessions in one transaction. Reject missing, active or stale selections with no partial changes. Support correction back to Unassigned. Preserve import identity, timestamps, sets, notes and template references. Refresh affected histories, PRs, plateau calculations and monthly counts. Show the gym in the Active header, History and `WorkoutSummaryScreen.kt:147–166`. Keep gym names and training level out of both PNG modes and diagnostics.
- `ui/BuhatApp.kt:169–218` already passes Home's selection to Progress. `ActiveWorkoutScreen.kt:243–263,363–397` holds the occurrence selection locally. Keep the active occurrence keyed by session across tab switches. Publish the resolved **exercise ID**, gym and selected side to the parent. Use them once on direct Active → Progress navigation. Open Exercise mode, preserve the chosen range, and allow manual changes afterward. Returning to Active restores the occurrence. Refresh selection on reorder, replacement (including reused occurrence IDs), removal, finish and discard. Clear stale state when no session/exercise exists.
- `ProgressScreen.kt:89–192,226–273` should retain an explicit exercise/gym selection even when there are no finished sets there. Show an empty chart and zero sessions. A gym picker switches the exercise history. Distinguish “no selection yet” from an explicit Unassigned choice. Normal entry without a prior choice uses the exercise's latest gym. Home passes the gym of its latest workout. Preserve History → Summary → Back and other entry paths.
- `domain/Analytics.kt:28–67,100–139,149–183`, `BuhatDao.kt:267–299`, `BuhatRepository.kt:76–82,530–545`, `HomeScreen.kt:162–174,305–310`: key all-time e1RM bests and prior-window SQL groups by `(gymId, exerciseId, side)`. Use the same key for PR badges, counts and pre-window bests. Filter Home's trend and side default to the displayed gym. Keep its four-week totals across gyms. Exercise charts, heaviest set, best e1RM, session count and exercise history use the selected gym. Whole-workout History includes every gym.

#### 4.10.3 Warm-ups

- At start, seed each exercise once from its reference session using `exerciseSetsInSession`. Templates and live add/replace reject duplicate exercise IDs (`Entities.kt:60–64`, `BuhatRepository.kt:371–374,448–451`). If historical data has repeated occurrences, merge their warm-ups in completion order once into the single current occurrence. Preserve repeated sets with distinct IDs. Copy weight, reps, RIR and matching side. Skip incompatible unsided/sided data. No warm-ups in that source means an empty queue.
- Apply the same rule on add or replace. Discard the old queue when an occurrence is replaced, even if its ID is reused. Reorder by occurrence identity. Resume reads saved pending rows. History corrections and preference changes never silently replace an already prepared queue. If the exercise switches between bilateral and unilateral, prevent logging an incompatible pending row and allow skipping or recalculating it.
- `BuhatRepository.kt:358–396,435–515,603–656,696–736`, `ActiveWorkoutScreen.kt:393–425,450–474,865–988`: show pending rows separately from logged sets. For example: `Warm-up 1 · 20 kg × 10 · Edit / Log / Skip`. Preserve the read-only last-session card and manual logging. Edit or skip only the selected pending ID. Consume a row and insert one `WARMUP` in the same transaction, using the normal validation and rest path. A stale tap saves nothing. Start warm-up rest only after commit. Retain the current timer on edits, skips and preview. Report timer failure separately from a committed log. Deleting a logged set does not recreate a pending row. Finish/discard clears outstanding rows. Queue changes never mark the template dirty or affect working positions, totals, summary, share or PRs.
- Calculator: use the first working target for the exercise and side at this gym. If missing or zero, request a positive working weight. Use the exercise unit and an editable step defaulting to 2.5 kg or 5 lb. Compute percentages in that unit, round to the nearest step with ties up, keep the first of duplicate loads and omit zero or loads at/above the working weight. Validate finite positive inputs and the existing 1,000 kg storage bound. For no usable steps, explain how to lower the step or log manually. Use `domain/Units.kt` and `SessionRules.kt:34–39`. Convert only once for storage.
- Preview, edit and explicitly apply to the remaining queue for the selected side. Show which rows will change. Cancel or invalid input leaves the queue unchanged. Check for intervening logs before replacement. Existing logged sets and the other side survive. Calculator RIR starts at the existing default of 2 and remains editable. Never change the working target or save a new global increment.

#### 4.10.4 Arrows and plateaus

- Compare each completed working/failure set with its exact prior ordinal for this exercise, side and gym, following the previous-set setting. Ignore warm-ups. Compare canonical kg, treating differences up to 0.000001 kg as equal to absorb conversion noise. No exact prior set means no arrow. A heavier successful set earns a weight arrow even with fewer reps. More reps at equal weight earn a reps arrow, including at bodyweight. When both rise show both. A lighter load earns neither. A zero-rep attempt earns no improvement. These are progress indicators, independent of e1RM records.
- Render next to the logged values in `ActiveWorkoutScreen.kt:876–927`, e.g. `82.5 kg ↑ × 6` or `80 kg × 11 ↑`. Announce the improved field for accessibility. No success signal from typing, prefilling, a pending warm-up or tapping “Use target”. Recompute on edit, deletion, side or type changes.
- For a plateau use comparable **finished workouts**, once per exercise per session. The existing latest-session lookup returns at most two candidates. Reuse the exercise-history query for this gym. In “Same template” filter to the active `templateIdSnapshot` before counting, with no fallback. In “Any workout” include every template at this gym. Skip active workouts, skipped exercises and warm-up-only visits. The latest three or five eligible sessions suffice to test the threshold.
- In chronological order, compare adjacent eligible visits at matching set positions within each side. No matching pair makes the later visit the new baseline with zero stalls. One improved pair on either side resets the exercise count. A comparable repeat or decline adds one stall regardless of set count. Do not persist a counter.
- Example: `80 × 8 → 80 × 8 → 80 × 8` gives two stalls. Show “No increase in 2 workouts at this gym” on the next visit for Beginner. Intermediate and Advanced require five comparable finished visits including the baseline. Do not count today's incomplete session as another stall. Suppress the warning immediately on an improved logged set, restore it if the improvement is undone, and leave no effect after discard.

#### 4.10.5 Monthly review and muscle distribution

- Add Month alongside Exercise and History in `ProgressScreen.kt:89–117,155–225`. Default to the current month, allow past calendar months and label the current one “In progress”. Use local `YearMonth` boundaries via the device zone, from the first day's start inclusive to the next month's start exclusive, using `finishedAt`. Omit future sessions. Keep existing 28-day Home and 30-day Progress windows unchanged.
- Reuse finished `history()`, `allExercises()`, `prSetIds` and the working/failure predicate. Calculate PRs chronologically with earlier months included before counting the selected month. Sum across gyms. Include a workout once if it has an eligible set. Count each unilateral side and each repeated occurrence once per performed set. Sum `weightKg × reps` and display the global unit. Active sessions and warm-ups contribute nothing. Reflect edits to gym assignments, deletes and imports. Compute off the UI thread while Month is open.
- Show workouts, working/failure sets, volume and PR-set count. For completed months show the previous calendar month's values and differences. Avoid dividing by a zero previous total. For the current month show totals to date. Handle an empty month with zero totals and a clear empty state.
- Count eligible sets by the exercise's single primary `muscleGroup`, including archived exercises. Keep unmatched exercises in Unclassified so the count reconciles. Show counts and `100 × group sets / eligible sets` to one decimal place in descending count order. Display no percentages for an empty month. Count bodyweight sets even at zero volume. No secondary credit.

**Hand-check fixture:** Prior month: Gym A bench 80 kg × 8. Selected month: Gym A bench warm-up 40 × 10, working 80 × 8, failure 80 × 6. Gym B bench 60 × 10, plus a Back exercise 10 × 10 Left and 10 × 10 Right. No other history. Expect **2 workouts, 5 sets, 1,920 kg, 3 PR sets** (Gym B bench and each Back side). Chest **3/5 = 60%**, Back **2/5 = 40%**. Gym A ties its prior best. Moving the second workout to Gym A drops the month to 2 PRs and leaves volume and distribution unchanged.

## 5. Phase-by-phase roadmap

Each phase ends with a working build and a verifiable outcome. Do not start a phase until its prerequisites pass.

**Verification for Phases 29–35:** Run the isolated runner in section 6 before and after each phase. Add the phase's tests first, observe the intended failure, then implement and rerun. Record fresh counts and failures. The full run must say `RESULT: PASS` with zero failures or skips. Focused runs can diagnose a failure. They do not close a phase.

### Phase 0 - Build and device gate

**Outcome:** An empty but themed app builds, installs, and launches on the phone; the build toolchain is reproducible.

**Prerequisites:** None.

**Work**

- [x] Install Temurin JDK 21 and set `JAVA_HOME`. Verify `java -version` reports 21.
- [x] ADB works over USB: `adb devices -l` lists `SM-S711W` as `device` (Android 16, 1080x2340, 450 dpi).
- [x] Scaffold the Gradle project: Kotlin DSL, `app` module, package `com.buhat.tracker`, minSdk 26, compile/target 35, versionCode 1, versionName 1.0.0.
- [x] Add `.gitignore` for `.gradle`, `build`, `local.properties`, `.idea`, `keystore.properties`, `*.jks`, `*.keystore`.
- [x] Create `local.properties` pointing at `%LOCALAPPDATA%\Android\Sdk` (gitignored).
- [x] Add Gradle wrapper 8.11.1. Gradle is not installed; fetch a distribution once or generate the wrapper from a temporary install.
- [x] Theme shell, Inter font, four-tab bottom bar, empty Home/Workouts/Active/Progress screens, edge-to-edge.
- [x] Build and install a debug APK on the phone.
- [x] Record the phone model, Android version, and screen size in this document.

**Acceptance checks**

- `./gradlew assembleDebug` succeeds from a clean checkout with JDK 21.
- `adb devices -l` shows the phone as `device`.
- App launches, tabs switch, app survives rotation, no crash.
- No INTERNET permission in the merged debug manifest.

**Decision gate:** ADB works over USB. If it fails before Phase 3, try wireless debugging on the same network. Do not proceed to timer work without a real device.

### Phase 1 - Data foundation and design system

**Outcome:** Local data, seed content, pure calculation rules, and reusable UI primitives are in place and tested.

**Prerequisites:** Phase 0.

**Work**

- [x] Room entities, DAOs, indices, foreign keys, and `exportSchema = true` with the schema directory committed.
- [x] Repositories and manual dependency container in `BuhatApplication`.
- [x] DataStore for profile and settings with documented defaults.
- [x] Idempotent seed of the exercise library and 6 premade templates, guarded by a seed version.
- [x] Domain functions: working-position numbering, source-session lookup, per-set target, Epley e1RM, PR chronology, 4-week and 90-day analytics, unit conversion.
- [x] Unit tests for every rule in section 4.3, especially per-position independence and source fallback.
- [x] Dark and light color schemes, typography, spacing, and shared components: card, pill, segmented control, stepper, badge, chart, empty state.
- [x] Settings/profile persistence smoke test.

**Acceptance checks**

- `./gradlew test` passes.
- Fresh install has 6 templates, the seeded exercise list, and correct total-set counts (9, 16, 17, 13, 12, 16).
- Profile and settings values persist across process death.
- Theme switch renders both palettes without hard-coded colors.
- Progression test matrix passes: no history, 7/10, 10/10, missing position, same-template vs any-workout, bodyweight.

### Phase 2 - Exercise library, templates, and profile

**Outcome:** The user can manage all content without touching the database.

**Prerequisites:** Phase 1.

**Work**

- [x] Workouts screen: header count, All/Premade/My templates filters, cards, empty states, Start button placeholder.
- [x] Template editor: create, rename, duplicate premade, delete custom, add/remove/reorder exercises, sets, rep range, optional target RIR, validation.
- [x] Exercise library: search, muscle-group filter, custom create/edit, archive, delete rules, custom badge.
- [x] Premade rows read-only; duplicate available.
- [x] Profile view/edit: name, gender, age, weight, height; training-since and total-session fields derive from data.
- [x] Wire Settings entry from the Home profile card.

**Acceptance checks**

- Create a custom exercise, then a template using it; edit both; restart; values persist.
- Premade template cannot be edited; Duplicate creates a custom copy with the same exercises.
- Reordering and removing exercises save correctly.
- Validation blocks blank names, zero exercises, sets outside 1..10, and min > max.
- Archiving a custom exercise hides it from pickers but keeps it in existing templates.
- Deleting an unreferenced custom exercise works; deleting a referenced one offers archive instead.

### Phase 3 - Active workout and per-set progression

**Outcome:** The core logging loop works end to end with per-set double progression and survives process death.

**Prerequisites:** Phase 2, Phase 1 domain functions.

**Work**

- [x] Start session: copy template into `SessionExercise` snapshots; enforce one active session; Resume/Discard prompt.
- [x] Active header: template name, elapsed time, overflow Finish/Discard.
- [x] Exercise chips and selected exercise.
- [x] Logged-set list: type badge, weight × reps, type label, RIR; edit and delete current-session sets; retype with working-index renumbering.
- [x] Target card for the next working position: source set, suggested weight/reps, progression message, target RIR, "Use target".
- [x] Logging card: segmented type, weight stepper and numeric entry, reps stepper and entry, RIR 0..5, Log set.
- [x] Prefill from the same position in the source session; fallback to the last set in the current session; fallback to blank.
- [x] Add set beyond the prescribed count; finish and discard flows.
- [x] Session elapsed time and active-session restore on launch.
- [x] Unit tests for prefill and target computation, including warmup exclusion and type changes.

**Acceptance checks**

- A 3 × 6-10 exercise with last session 10/9/8 at 80 kg shows targets 82.5×6, 80×10, 80×9 for positions 1/2/3.
- Prefill shows last session's raw values for each position, not the target.
- Logging a warmup does not change working positions or analytics; it uses the warmup rest default.
- Failure sets count as working positions and in analytics.
- Kill the app from recents after logging two sets; reopen; both sets and the active session restore.
- Finish writes a FINISHED session; starting another session prompts Resume/Discard.
- A template edit made outside the workout after starting does not change the active session. In-workout edits follow the later finish prompt.
- `./gradlew test` passes.

### Phase 4 - Rest timer and notifications

**Outcome:** A reliable rest timer with background alerts and configurable defaults.

**Prerequisites:** Phase 3 set-logging hook. Timer infrastructure can start after Phase 1; the phone is required for acceptance.

**Work**

- [x] Timer controller with `restEndsAt`, in-app countdown, skip, cancel on finish/discard, and restore on launch.
- [x] Rest settings section: Warmup, Working, Failure seconds; increment; 15s default; 0..600s validation.
- [x] Notification channels: ongoing rest (low importance) and rest complete (high importance, sound).
- [x] Ongoing notification with native countdown chronometer; exact `setAlarmClock` broadcast at zero.
- [x] Completion notification, sound, vibration, and cleanup of timer state.
- [x] Runtime POST_NOTIFICATIONS request on first rest; denial path keeps the in-app timer.
- [x] Replace/cancel behavior when a new set is logged, skipped, finished, or discarded.
- [x] Airplane-mode and lock-screen behavior implemented; physical acceptance checks remain.

**Acceptance checks**

- Logging a set starts the configured rest for its type and shows a live countdown.
- With the app backgrounded and screen locked, the completion alert fires within ±2 seconds of zero and vibrates.
- Skip cancels the notification and alarm; logging a new set replaces them; finishing cancels them.
- Kill the app during rest; reopen; remaining time is correct.
- Notification permission denied: in-app timer still works and the hint appears once.
- `setAlarmClock` behavior is confirmed on the test phone, including OEM battery settings.

**Decision gate:** If `setAlarmClock` is late, silenced unexpectedly, or the alarm icon is unacceptable, replace the background mechanism with a foreground service behind the same timer controller. Do not ship Phase 4 until the phone passes the lock-screen test.

### Phase 5 - Home dashboard and Progress

**Outcome:** The Home and Progress designs are functional against real logged data.

**Prerequisites:** Phase 3 data, Phase 1 analytics functions.

**Work**

- [x] Home profile card: name, training since, total workouts, gender/age/weight/height, Settings button.
- [x] Strength trend card: recent-exercise chips (most recent workout's exercises, max 4), 3-month e1RM chart, latest value, change, and a "View progress" link.
- [x] 4-week analytics grid: workouts, working sets, volume, new PRs, deltas vs prior 4 weeks.
- [x] Progress screen: exercise picker, 1M/3M/1Y/All selector defaulting to 3M, e1RM chart, best e1RM, heaviest set, sessions.
- [x] Past workouts: date, template snapshot, best set, e1RM, PR badge, expandable sets, delete workout with confirmation.
- [x] Empty states for no profile, no history, and no data in range.
- [x] Chart accessibility: text summary, content descriptions, no color-only meaning.
- [x] Fixture-based tests for analytics and PR badges.

**Acceptance checks**

- With a hand-built fixture of sessions, Home and Progress numbers match hand calculations.
- Warmup sets appear in history but never in volume, working sets, e1RM, or PRs.
- PR badges reflect the all-time chronology, not only the selected range.
- Range switches update the chart and change value; 1M with no data shows the empty state.
- Deleting a workout recalculates all derived values.
- The Home chips match the most recent workout and open the corresponding Progress exercise.

### Phase 6 - Settings, export, and import

**Outcome:** All Settings controls work and data can round-trip through a file.

**Prerequisites:** Phase 1 DataStore, Phase 5 history data, Phase 3 active-session guard.

**Work**

- [x] Settings screen: appearance, units, previous-set source, rest defaults/increment (complete Phase 4), data section, profile link.
- [x] Export JSON via CreateDocument; include profile, settings, exercises, templates, template exercises, sessions, session exercises, and sets; exclude rest state (an active session cannot be exported).
- [x] Import JSON via OpenDocument; validate version, fields, enums, ranges, IDs, references, timestamps; show counts and export date.
- [x] Replace-all confirmation; Room transaction; then profile/settings; mark seed complete; clear rest state; reload flows.
- [x] Block export/import while a session is active.
- [x] Specific errors for not-a-backup, newer version, corrupt file, and write failure.
- [x] Round-trip and failure tests.

**Acceptance checks**

- Export on the phone, clear app data, import, and compare all counts and values.
- Import preserves templates, custom exercises, sessions, profile, and settings exactly.
- Malformed, truncated, and newer-version files are rejected with no data change.
- Importing during an active session is blocked.
- kg/lb and theme changes apply immediately across every screen.
- Previous-set source changes future targets only, never stored history.

### Phase 7 - Visual pass and release

**Outcome:** A signed APK that matches the designs and passes the full device checklist.

**Prerequisites:** Phases 0-6.

**Work**

- [x] Compare all five screens plus editors with the designs in dark and light themes; fix spacing, type scale, and color drift.
- [x] Font scaling, long names, empty states, contrast, and 48dp touch targets.
- [x] Full E2E checklist from section 4.6 on the phone.
- [x] Release keystore outside the repo; `keystore.properties` gitignored; signing config fails clearly when absent.
- [x] `allowBackup="false"`, no INTERNET permission, R8 minify and resource shrink; verify release build, not only debug.
- [x] versionCode 2 / versionName 1.0.0; build signed APK; install on the phone; test in airplane mode.
- [x] Back up the keystore and credentials in two places; record the update steps.
- [x] Share the APK with one friend; confirm install and launch.

**Acceptance checks**

- Signed release APK installs on the test phone and one other Android device.
- App runs fully in airplane mode; no network permission.
- All Phase 3-6 acceptance checks pass on the release build.
- Data survives installing a higher-versionCode release over the previous release.
- Designs match at phone size; no clipped text at 1.3× font scale.
- Keystore and `keystore.properties` are outside git; `git status` is clean of secrets.

### Phase 8 - Personal release hardening

**Outcome:** The app protects its own data and explains failures without a network or cloud service. A missing or stale backup is visible, a crash leaves a local report, a database that cannot open shows a recovery path, and an app update asks for a backup.

**Prerequisites:** Phase 7.

**Work**

- [x] Add a local diagnostics log under app-private `filesDir/diagnostics`. Debug builds record informational events, release builds record warnings and errors only. Rotate at a fixed size and keep the previous file. Never record profile fields, exercise names, weights, reps, or backup contents.
- [x] Install a default uncaught exception handler that writes a crash report and a pending-crash marker, then delegates to the previous handler. Keep the last few crash reports and prune older ones.
- [x] Add "Export diagnostics" to Settings. The file contains app version, versionCode, Android version, device model, recent log lines, and crash reports. It uses the Storage Access Framework and contains no training data. The action works during an active workout.
- [x] Check the database explicitly on startup and expose loading, ready, database-error, and seed-error states. Do not render the main UI when the database cannot open.
- [x] Add a recovery screen for database open failures. Offer "Export diagnostics", "Import backup", and "Reset local data". Validate a chosen backup before resetting anything, reset the database and DataStore, recreate the container, then import. A reset requires confirmation. A downgrade gets a specific "created by a newer version" message, not a crash.
- [x] Catch seed failures, log them, and show a retry action instead of crashing.
- [x] Store `lastExportAt` only after the export file write succeeds. Show the last backup date in Settings.
- [x] Show a Home reminder when the user has at least one finished workout and has never exported or the last export is 14 days old. The reminder opens export directly. "Remind me in 7 days" stores a snooze.
- [x] Store the acknowledged app versionCode. On the first launch after a version change, show a one-time dialog with "Export backup" and "Not now". Fresh installs do not show it. A successful export or "Not now" acknowledges the version. If a workout is active, explain that export needs the workout finished.
- [x] Log export, import, seed, database, and crash failures with event names and counts. Keep user-facing messages unchanged.
- [x] Add unit tests for the reminder threshold and snooze, log level gating, rotation, crash formatting, and the no-PII rule.
- [x] Add device tests for the last-export timestamp, reminder and snooze, update prompt, seed-failure retry, crash notice, diagnostics export, and the recovery screen for a higher-version database. Cover reset and import recovery end to end.

**Acceptance checks**

- A fresh install with no finished workouts shows no backup reminder. After the first finished workout, Home shows it. Export clears it. It returns after 14 days or after a 7-day snooze expires.
- A cancelled, failed, or oversized export does not update the last backup date.
- A debug crash writes a local report and the next launch shows a one-time notice. Diagnostics export contains the report and no profile, exercise, or workout values.
- A database file with a higher schema version opens to the recovery screen instead of crashing. Diagnostics export works. Reset reseeds. Import backup restores the previous data.
- The first launch after a versionCode change shows the update prompt once. Fresh installs and later launches do not.
- A forced seed failure is logged, shows a retry action, and does not crash.
- The full E2E suite passes on the current head. The release build has no INTERNET permission, no new permissions, and writes diagnostics only to app-private storage or a user-chosen file.
- Existing export/import, timer, active-session, analytics, and visual behavior is unchanged.

### Phase 9 - Recovery and diagnostics hardening

**Outcome:** The Phase 8 recovery and diagnostics paths hold under failure. Reset and recovery reopen the same DataStore without a collision, a failed restore is visible, large backups are validated off the main thread, and a failed preference write cannot crash the app.

**Prerequisites:** Phase 8.

**Work**

- [x] Make `AppContainer.close()` suspend and join the DataStore scope before returning. Use it in reset and recovery so a second DataStore cannot open `buhat.preferences_pb` before the first releases it.
- [x] Disable the Home backup reminder's "Export now" during an active workout and show the same "Finish or discard the workout first." hint as Settings.
- [x] Show a recovery import failure in the new app. State that local data was reset, the backup file is unchanged, and it can be imported again from Settings.
- [x] Move recovery backup decoding and validation onto `Dispatchers.IO`.
- [x] Open a recovery container without seeding, then import, so a seed failure cannot leave a false setup error. If the import fails, seed the fresh app before showing it.
- [x] Wrap the update-prompt acknowledgement and Home snooze writes so a failed preference write cannot crash the app.
- [x] Guard the `MainActivity` theme flow with a fallback so a closed DataStore cannot crash the app.
- [x] Use a loaded state for the Home backup reminder and the Settings last-backup label so neither shows "No backup yet" before the DataStore emits.
- [x] Replace the two date formatters with one shared helper.
- [x] Add tests: end-to-end recovery reset/import, failed export leaves the last-export date null, no-PII diagnostics after a real workout, update prompt active-session and successful-export branches, and the active-workout Home reminder.

**Acceptance checks**

- A reset or recovery on an unreadable database completes without a DataStore collision and leaves a usable app.
- A failed post-reset import shows a message, keeps the backup file, and does not crash.
- The Home reminder's export button is disabled with a clear hint while a workout is active.
- A 20 MB recovery backup validates without blocking the main thread.
- A failed preference write does not crash the app on "Not now," a successful update export, or "Remind me in 7 days."
- A successful recovery import restores the backup, and the app does not seed over it.
- Diagnostics exported after a workout contains no exercise name, weight, or profile value.
- The full E2E suite and release verifier pass.
- Existing export/import, timer, active-session, analytics, and visual behavior is unchanged.

### Phase 10 - Post-release UI refinements

**Outcome:** The deployed UI matches the Active Workout RIR selector and Home profile banner designs. RIR offers 0, 1, 2, 3, 4+. Home shows Weight, Height, and Sessions in equal-height cards. No database or backup-format change.

**Prerequisites:** Phase 9. Existing installs and backups must keep working.

**Work**

- [x] Active Workout RIR selector: replace the 0..5 stepper with five design-matched choices, 0, 1, 2, 3, 4+, in the logging card and the set edit dialog. 4+ stores 4. Stored 4 and 5 render 4+ in logged rows, the target card, and Progress history. Keep the Room schema and backup validation at 0..5.
- [x] Add a 16dp vertical gap between the RIR selector and the Log set button so the logging card does not read as compressed.
- [x] Home profile banner: keep the avatar, name, and Settings button. The subtext becomes "Training since MMM yyyy" with no workout count. Replace the three tiles with Weight, Height, and Sessions.
- [x] Equal-height stat cards: give all three cards one height and align labels and values. Sessions shows total finished workouts with a "total" suffix. Weight uses the current kg/lb setting.
- [x] Height display follows the weight unit: cm for kg, feet/inches for lb to the nearest inch. Stored height stays cm and the profile editor stays cm-only.
- [x] Update unit and device tests for the selector, subtext, values, and equal card height. Update the E2E test catalog.
- [x] Visual check against `docs/design/active-workout.png` and `docs/design/home-profile.png` on the Pixel 6 / API 35 emulator in dark theme, including null weight/height and a finished workout. Light theme, 1.3x font scale, and long names stay in the release checklist.

**Acceptance checks**

- The RIR selector shows exactly 0, 1, 2, 3, 4+. There is no 5 choice. Logging 4+ stores `rir = 4`, and the logged row reads "RIR 4+".
- An existing or imported RIR 5 still loads, displays "RIR 4+", and does not break import. Template target RIR and validation remain 0..5.
- Home subtext reads "Training since Nov 2024" for a first finished workout in November 2024 and shows no workout count. With no finished workouts it reads "No workouts yet".
- Home shows only Weight, Height, and Sessions cards. Gender and age are not shown in the banner.
- kg mode shows the stored kilogram value. lb mode shows the converted pound value. Height shows "178 cm" in kg mode and "5'10\"" in lb mode for 178 cm.
- All three cards have equal height at 1.0x and 1.3x font scale. Labels and values line up across cards. Long names do not clip the Settings button.
- `./gradlew test` and the full E2E suite pass. The release verifier still passes with no new permissions.
- Side-by-side check against both updated designs passes in dark and light themes.
- No Room schema version, entity, DAO, DataStore key, or backup DTO changes.

**Result:** 2026-11-08. Full E2E suite passes: 101 unit tests and 181 device tests, 0 failed. The RIR selector shows exactly 0, 1, 2, 3, 4+; logging 4+ stores `rir = 4` and the row reads "RIR 4+". A stored RIR 5 reads "RIR 4+" in the logged row and Progress history, and a target RIR 5 reads "Target RIR 4+"; validation and backup import remain 0..5. Home shows only Weight, Height, and Sessions in equal-height cards, with no gender or age, and 178 cm renders as `5'10"` in lb mode. Manual dark-theme flows on the emulator passed. No schema or backup-format change.

### Phase 11 - Preference storage, migration, and backup compatibility

**Outcome:** Exercise rows can store optional unit and working-rest overrides. Existing installs migrate without data loss, and both old and new backups round-trip.

**Prerequisites:** Phase 10. Export current data before testing the migration.

**Work**

- [x] Add `weightUnitOverride: String? = null` and `restWorkingSecondsOverride: Int? = null` to `Exercise`. Keep `nameLower` and every existing field unchanged.
- [x] Bump `BuhatDatabase` to version 3. Add `MIGRATION_2_3` with `ALTER TABLE Exercise ADD COLUMN weightUnitOverride TEXT` and `ALTER TABLE Exercise ADD COLUMN restWorkingSecondsOverride INTEGER`. Register both migrations. Commit the generated `3.json`.
- [x] Extend `BackupExercise` with `@Required val weightUnitOverride: String? = null` and `@Required val restWorkingSecondsOverride: Int? = null`. Extend `Exercise.toBackup()` and `BackupExercise.toExercise()`.
- [x] Bump `BACKUP_FORMAT_VERSION` to 2. `decodeBackup` accepts 1 and 2. For a version-1 file, add both keys with JSON null to every exercise object, then use that patched root for both decoding and `validateJsonTypes`. Export writes version 2 only.
- [x] Validate the new fields: unit override is null, `"KG"`, or `"LB"`; rest override is null or 0..600.
- [x] Add `saveExercisePreferences(exerciseId, unitOverride, restWorkingSecondsOverride)` to the repository. It updates only the two columns, validates rest, and works for premade and custom rows.
- [x] Add unit tests for v1 import defaults, v2 round trip, and invalid overrides. Add a migration test for 2->3 and the 1->3 chain.

**Acceptance checks**

- A version-2 database with exercises upgrades to version 3; rows, names, and references survive; both new columns are null.
- A format-1 backup imports with null overrides and unchanged everything else.
- A format-2 backup round-trips overrides exactly.
- Invalid unit strings or rest outside 0..600 are rejected before any write.
- `.\gradlew.bat testDebugUnitTest --console=plain` passes, the migration device test passes, and `3.json` is committed.

**Result:** 2026-11-08. Full E2E suite passes: 106 unit tests and 186 device tests, 0 failed. `Exercise` stores nullable `weightUnitOverride` and `restWorkingSecondsOverride`; database version 3 migrates 1->2->3 with both columns null on existing rows, and `3.json` is committed. Backup format 2 round-trips overrides, format-1 files import with null overrides, and invalid units or rest outside 0..600 are rejected before any write. `saveExercisePreferences` updates only the two columns for premade and custom rows. Effective-unit fallback stays in Phase 12, where the helper is introduced.

### Phase 12 - Per-exercise unit and working rest

**Outcome:** Any exercise can use its own display unit and working rest in logging, targets, history, Progress, and Home, with global fallback.

**Prerequisites:** Phase 11.

**Work**

- [x] Add `Exercise.effectiveUnit(global)` and `Exercise.effectiveWorkingRest(globalSeconds)`. Add `weightIncrementKg(unit)` returning 2.5 kg for kg and `lbToKg(5.0)` for lb.
- [x] Change `nextTarget` to use the unit-aware increment and to format its message with the effective unit.
- [x] Extend `restSecondsFor` or add a resolver: working uses the exercise override when non-null, else global; warmup and failure always global. Use it in `logSet`.
- [x] Active Workout: observe the selected exercise row; use the effective unit for target, prefill, logged rows, set editor, weight labels, and step buttons. Add the Settings button to the target card.
- [x] Build one Exercise Settings dialog and open it from the Exercise Library row menu and the Active target card. Unit: Default (current global), kg, lb. Working rest: Default (current global), 15-second steps 0..600, and "Use default". Save through `saveExercisePreferences`.
- [x] Exercise Library: show the menu on every row. Premade rows offer only Exercise settings; custom rows keep Edit, Archive, Delete, and Exercise settings.
- [x] Progress: use the selected exercise's effective unit for the e1RM chart, best e1RM, heaviest set, and past sets. Home: use the selected trend exercise's effective unit. Add a DAO flow for all exercises including archived rows so archived exercises keep their unit. Keep volume, body weight, and height on the global unit.
- [x] Update the Settings Units copy: kg steps 2.5 kg, lb steps 5 lb, and exercises can override the unit and working rest from Exercise settings.
- [x] Tests: unit helpers, kg and lb progression, rest resolution, dialog from both entry points, premade name unchanged, lb logging, override 0, global fallback, mixed units in one history list.

**Acceptance checks**

- Bench Press set to lb and Leg Extension to kg: logging 135 shows 135 lb, logging 60 shows 60 kg, stored values remain kilograms, and each row renders its own unit.
- At the top of the rep range, an lb exercise is bumped 5 lb and a kg exercise 2.5 kg. The target message matches.
- A 3:00 working-rest override starts 3:00 after a working set. Warmup and failure still use their global defaults. A 0 override starts no rest.
- Bench Press Progress uses lb; Home volume stays in the global unit.
- A premade exercise's name, muscle group, and equipment cannot be changed. Changing the global unit does not change explicit overrides.
- Changing a preference mid-session changes the next set and target, not logged sets or a running timer.

**Result:** 2026-11-09. Full E2E suite passes: 113 unit tests and 195 device tests, 0 failed. `Exercise.effectiveUnit` and `effectiveWorkingRest` resolve overrides with global fallback, and `nextTarget` bumps 2.5 kg or 5 lb with a matching message. One Exercise Settings dialog opens from every Exercise Library row and the Active target card, and premade rows stay read-only. Logging applies the working-rest override to working sets only; a 0 override starts no rest. Active Workout, Progress, and Home render each exercise's effective unit, archived exercises keep theirs, and volume, body weight, and height stay global. No Room schema, DataStore key, or backup-format change.

### Phase 13 - Active workout exercise reorder

**Outcome:** Exercises can be reordered during an active workout, and the new order survives finish and process death without changing the template.

**Prerequisites:** Phase 10. Phase 12 is not a prerequisite, but both touch `ActiveWorkoutScreen.kt`; land them serially.

**Work**

- [x] Add DAO reads and position updates for a session's exercises. Add `reorderSessionExercises(sessionId, orderedIds)` to the repository inside `sessionWriteMutex` and one transaction.
- [x] Validate that the session is ACTIVE and that `orderedIds` is exactly the session's exercise IDs with no duplicates. Move positions to negatives, then write 1..N.
- [x] Add "Edit exercise order" to the Active overflow menu. Open a dialog listing the session's exercises with up/down buttons. Save on each move; disable the arrows at the ends and while a write is in flight; keep the selected exercise selected.
- [x] Add test tags such as `edit-order`, `order-up-<name>`, `order-down-<name>`, and `close-order`.
- [x] Tests: live reorder, finish order, process death, logged sets stay attached, template unchanged, one exercise, invalid ID list rejected.

**Acceptance checks**

- Moving the third exercise to first updates the dialog and chip order immediately.
- Finishing stores the new order and past workouts show it. The source template keeps its original order unless the Phase 18 finish prompt chooses Update template.
- Killing the app after a reorder restores the new order.
- Logged sets stay under their exercise, and a running rest is unaffected.
- Reordering one exercise is a no-op with disabled arrows.
- Unit and device suites pass.

**Result:** 2026-11-09. Full E2E suite passes: 113 unit tests and 205 device tests, 0 failed. `reorderSessionExercises` validates ACTIVE and an exact ID set under `sessionWriteMutex`, then rewrites positions to negatives and 1..N in one transaction; failure rolls back every position and finish/discard serialize with it. The Active overflow menu opens an "Edit exercise order" dialog with 48dp up/down buttons that save each move, stay disabled at the ends and during writes, and keep the selected exercise, logged sets, running rest, and template unchanged. Verified through repository recreation, Activity recreation, and finished history/Home order. Automated restore coverage is Room and Activity recreation, not an actual process kill; the manual check remains in the test catalog.

### Phase 14 - Full validation and release

**Outcome:** A signed update that passes the full suite, upgrades the installed release with data intact, and restores an old backup.

**Prerequisites:** Phases 11-13.

**Work**

- [x] Update the E2E test catalog and `.opencode/skills/e2e-testing` references for exercise settings, lb logging, rest overrides, and reorder.
- [x] Run `.\gradlew.bat testDebugUnitTest --console=plain` and `.\gradlew.bat pixel6api35DebugAndroidTest --rerun`.
- [x] Run manual checks 10-13 from section 4.6 on the test phone.
- [x] Visual check in dark and light themes at 1.0x and 1.3x font scale, long exercise names, mixed units in one list, dialog height, and 48dp targets.
- [x] Bump `versionCode` from 3 to 4 and `versionName` from 1.0.1 to 1.1.0. Build and sign. Install over the current release and confirm data and preferences survive.
- [x] Verify the release manifest has no new permissions and no INTERNET permission.

**Acceptance checks**

- All Phase 11-13 acceptance checks pass on the signed release.
- Installing over v1.0.1 keeps exercises, templates, history, and new preferences.
- A format-1 backup restores on the new release.
- Existing timer, active-session, analytics, export/import, recovery, diagnostics, and visual behavior is unchanged.
- The release verifier passes.

**Result (automated):** 2026-11-10. Full suite passes: 113 unit tests and 205 device tests, 0 failed, no INTERNET permission. The signed v1.1.0 APK passes the release verifier (signer matches the approved key, R8 and resource shrinking ran, versionCode 4 / versionName 1.1.0, no INTERNET). A release-signed install over v1.0.1 on the API 35 emulator kept 1 workout, 3 working sets, 800 lb volume, and the lb preference, and showed the update prompt once. A format-1 backup imported on the release build with 1 exercise, 1 template, 1 workout, and 3 sets restored. On SM-S711W the same release installed over v1.0.1 with the profile, 1 finished workout, the active Push Day A session, and the lb preference intact. Owner-confirmed on 2026-12-19: manual checks 10-13 and the visual pass on SM-S711W passed.

### Phase 15 - Weight display fix

**Outcome:** Converted weights display with at most two decimal places without changing stored values.

**Prerequisites:** None. This is independent of every other new phase.

**Work**

- [x] Round `formatKg` to two decimals half-up, then strip trailing zeros.
- [x] Keep pound formatting at one decimal.
- [x] Add unit tests for long converted kg values, already-short values, zero, and pound round trips.
- [x] Verify the Active workout unit-change path on a device.

**Acceptance checks**

- `formatKg(102.058283...)` returns `102.06`.
- `formatKg(54.884631999999996)` returns `54.88`.
- `80.0`, `82.5`, and `0.0` render as `80`, `82.5`, and `0`.
- Entering 225 lb, switching to kg, and switching back shows `102.06` and then `225` without changing the stored kilogram value.
- `./gradlew test` passes.

### Phase 16 - Schema 4 and backup 3 foundation

**Outcome:** Schema 4 installs over existing data, and backup format 3 round-trips while formats 1 and 2 still restore.

**Prerequisites:** Phase 15.

**Work**

- [x] Add the new entity fields, `SetSide`, and the converter.
- [x] Add migration 3->4 with defaults and the unique import-key index.
- [x] Commit the generated schema 4 JSON.
- [x] Extend backup DTOs to format 3 with backward-compatible patches and validation.
- [x] Map the new fields through repository history models and DAO projections.
- [x] Add migration, backup compatibility, and invalid-field tests.

**Acceptance checks**

- A schema 3 database with exercises, templates, sessions, and sets upgrades with identical counts and values.
- Backup v3 exports and restores every new field.
- Backup v2 restores with new fields defaulting to null or false.
- Backup v1 still restores.
- Invalid side, duplicate import key, overlong note, and a dangling replacement link are rejected.
- Existing unit and device suites pass.

**Result (automated):** 2026-11-14. Full suite passes: 123 unit tests and 238 device tests, 0 failed, no INTERNET permission. `BuhatDatabase` is version 4 with `MIGRATION_3_4` adding every new field with defaults and the unique `importKey` index; `4.json` is committed. Backup format 3 round-trips notes, unilateral flags, session notes, import keys, replacement links, and sides; formats 1 and 2 patch in null and false defaults. `MigrationTest` covers 3->4 and the 1->3 chain, and backup tests cover v1/v2/v3 round trips plus rejection of an invalid side, duplicate import key, overlong note, and dangling replacement link. Real-data device migration and the release install remain in Phase 22.

### Phase 17 - Persistent exercise notes

**Outcome:** One note per exercise, visible during workouts and editable from the library or active workout.

**Prerequisites:** Phase 16.

**Work**

- [x] Extend Exercise settings with a note field and 2,000-character validation.
- [x] Extend `saveExercisePreferences` and the DAO update for the note and unilateral flag.
- [x] Show nonblank notes on the active exercise card.
- [x] Add persistence, premade-edit, clearing, and backup tests.

**Acceptance checks**

- A note set on a premade or custom exercise survives restart and appears in the next workout.
- Clearing the note removes it from the active card.
- Premade name, muscle group, and equipment remain read-only.
- 2,000 characters are accepted and 2,001 are rejected.
- The note survives a backup round trip.

**Result (automated):** 2026-11-14. Full suite passes: 123 unit tests and 215 device tests, 0 failed, 0 skipped, no INTERNET permission. Tests cover premade/custom notes from Library and Active, Activity/repository recreation, next-workout visibility, clearing, 2,000/2,001-character bounds, failed-write retry, backup restore, and exercise identity during draft restoration and pending Room reads. Tests were observed failing before implementation. Both review findings have passing regression tests. Physical-phone process-kill and release checks remain in Phase 22.

### Phase 18 - Mid-workout exercise changes and template save-back

**Outcome:** Add, edit, replace, remove, or reorder exercises during a workout. Finish offers a template update only when the structure changed.

**Prerequisites:** Phase 16. Phase 17 is independent but shipped first for notes in the new dialogs.

**Work**

- [x] Add repository operations for add, edit, replace, remove, and dirty marking.
- [x] Add the replacement link and template-draft exclusion.
- [x] Add active-workout UI for add, edit, replace, and remove.
- [x] Add the finish dialog and transactional template save-back.
- [x] Handle custom update, premade copy, missing template, and validation failure.
- [x] Add process-death, replacement, premade, and rollback tests.

**Acceptance checks**

- Logging two sets of A, replacing with B, and logging more keeps the first two sets under A and the later sets under B.
- "This workout only" leaves the template unchanged.
- "Update template" replaces the custom template with the session's current exercises and order.
- Updating a premade creates a uniquely named custom copy and leaves the premade unchanged.
- Reorder-only changes also trigger the prompt and can update the template order.
- Changing a session exercise from 3 × 8-12 to 4 × 6-8 updates the target range, triggers the prompt, and persists through "Update template".
- An exercise added but never logged is included when updating the template.
- An unlogged exercise can be removed. An exercise with sets cannot.
- No prompt appears when only sets or notes changed.
- Process death after an edit still prompts on finish.
- A failed template write leaves the workout active with a visible error.

**Result (automated):** 2026-11-14. Full suite passes: 123 unit tests and 238 device tests, 0 failed, 0 skipped, no INTERNET permission. Tests cover add, edit, replace, remove, and reorder with position renumbering; logged sets staying under the performed exercise; replacement links; duplicate and inactive-session rejection; the persisted dirty flag through repository recreation; this-workout-only; custom update in session order; premade copy names `(copy)` and `(copy 2)`; recreation of a deleted template and the `(copy)` fallback when its name was reused; replaced-row exclusion; repeated finish as a no-op; and rollback of a failed save-back with the workout still active. Tests were observed failing before implementation. Review findings on double finish, reused template names, and hidden finish errors have passing regression tests. Physical-phone process-kill and release checks remain in Phase 22.

### Phase 19 - Unilateral tracking

**Outcome:** Left and Right are logged and progressed independently. Each side is one set, rest runs after each side, and history and analytics keep the side.

**Completed:** 2026-11-14. Exercise settings enables unilateral logging. Manual side selection resumes alternation after saving, both sides must finish their prescriptions, and targets/prefill/RIR stay per-side. Progress and Home have independent side charts and statistics. Expanded history retains legacy unsided rows and shows L1/R1/L2 positions for sided working/failure sets. Set editing preserves an untouched null side and allows explicit correction. Archived template rows retain per-side labels. Schema 4 and backup format 3 are unchanged.

**Verification:** `.opencode/skills/e2e-testing/scripts/run-e2e.ps1` passed with 133 unit tests and 254 managed-device tests, 0 failed or skipped. New feature and review regressions were observed failing before their fixes. Mutation checks caught dropped sides, incorrect progression lookup, shared PR keys, missing chart filters, and missing SQL side grouping. Existing backup round-trip and migration suites passed. The first full run hit a Compose layout exception in `SettingsScreenTest.exportAndImportAreDisabledWhileASessionIsActive`; its isolated rerun and the final full run passed.

**Prerequisites:** Phase 16. Phase 17 is independent. Phase 18 is complete; this phase continues in the same screen.

**Work**

- [x] Add the unilateral switch to Exercise settings.
- [x] Add side selection, alternating default, side-aware target and prefill, and L/R labels.
- [x] Add per-side progression positions and source filtering.
- [x] Add side-aware PR, e1RM, stats, and trend handling.
- [x] Add side filters to Progress and Home for unilateral exercises.
- [x] Add "per side" prescription labeling.
- [x] Add unit and device tests for side selection, rest, analytics, and backup.

**Acceptance checks**

- Three prescribed sets produce six logged sets, alternating Left and Right by default.
- Rest starts after Left and again after Right.
- Right-side targets read Right history. Left history never supplies a Right target.
- Left and Right PRs and charts are separate.
- Each side adds one working set and its own weight times reps to volume.
- An exercise switched to unilateral with only old unsided sets starts both sides at first-time targets. Old volume and set counts are unchanged.
- Switching back to bilateral ignores side-specific sets for targets.
- Exercise history shows L/R labels.
- Sides survive a backup round trip.

### Phase 20 - Whole-workout history

**Outcome:** Progress can show every finished workout without choosing an exercise.

**Completed:** 2026-11-15. Progress has an Exercise/History mode control saved with `rememberSaveable`. History loads complete finished sessions newest first and shows a card per workout with its name, date, session note, and on expand each exercise occurrence in position order with its note, effective unit, every set, L/R labels, and PR badge. Replaced exercises stay as separate occurrences. Delete reuses the existing confirmation and removes the workout from both modes.

**Verification:** `.opencode/skills/e2e-testing/scripts/run-e2e.ps1` passed with 133 unit tests and 256 managed-device tests, 0 failed or skipped. New tests and the empty state were observed failing before implementation. A mutation check on the per-exercise unit lookup was caught by the lb assertion. The first full run hit an unrelated Compose layout exception in `ActiveWorkoutTest.setEditDialogUsesTheSameFourPlusSelector`; its isolated rerun and the final full run passed. No schema or backup-format change.

**Prerequisites:** Phases 16, 17, and 19 for notes and side labels. Phase 18 for replaced-exercise display.

**Work**

- [x] Add the Progress mode control and state.
- [x] Load complete finished sessions for Workout history.
- [x] Add a whole-session card with session notes, exercise notes, side labels, and repeated exercise occurrences.
- [x] Reuse deletion, formatting, and unit resolution.
- [x] Add mode, deletion, mixed-unit, imported, and empty-state tests.

**Acceptance checks**

- A workout that does not contain the selected progress exercise still appears in Workout history.
- Mode selection survives rotation and process death.
- Replaced exercises appear as separate occurrences with their own sets.
- Imported notes appear on the correct exercise occurrence.
- Imported unsided sets show no L/R label. Side-labelled native sets show L/R labels.
- Mixed-unit workouts format each exercise in its effective unit.
- Deleting a workout removes it from both modes.

### Phase 21 - Strong CSV import

**Outcome:** A Strong export imports offline with preview, exercise mapping, duplicate skipping, notes, and RPE conversion.

**Prerequisites:** Phases 16, 17, 19, and 20.

**Work**

- [x] Add the CSV parser and parser tests.
- [x] Add the Strong parser, validator, row mapper, identity, and RPE conversion.
- [x] Add repository preview and transactional append with duplicate skipping.
- [x] Add the Settings entry and import screen with file picker, preview, mapping, and confirm.
- [x] Add import tests for the supplied layout, notes, duplicate imports, unsupported rows, and rollback.

**Acceptance checks**

- The supplied export parses 33 workouts across its date range.
- Rest Timer and Note rows never become sets.
- Warmups, working sets, and failure sets map correctly. A failure does not add a rep.
- RPE 6 through 10 in half steps maps to the RIR table. Blank RPE stays null. A numeric RPE-10 set stays a working set.
- Imported exercise notes stay with their original workouts. A blank note never inherits an earlier note.
- Reimporting the same file reports 0 new and all workouts skipped.
- An overlapping export adds only new workout identities.
- Mapping two source names to one exercise keeps both occurrences' sets and notes in one round-trippable exercise card.
- A new custom exercise requires name, muscle group, and equipment.
- Populated distance or an unknown set tag blocks the import with a row-level message and writes nothing.
- Import during an active workout is blocked.
- The import is one transaction. A forced failure leaves no new exercises or sessions.
- Imported data survives a backup round trip and appears in Workout history.

**Decision gate:** Confirm the real export's encoding, line endings, date meaning, row coverage, and blank-weight semantics. If no local copy of the original file is available, use a sanitized fixture matching the supplied schema and run the real file before release.

**Result (automated):** 2026-11-15. Full suite passes: 157 unit tests and 273 device tests, 0 failed, 0 skipped. The CSV reader handles quoted semicolons, escaped quotes, multiline fields, BOM, and CRLF, and rejects files over 100,000 rows. The Strong parser groups by workout, maps warmup/working/failure sets, excludes Rest Timer and Note rows, converts RPE 6..10 half-steps to RIR 4,4,3,3,2,2,1,1,0, keeps blank RPE null, preserves exercise and workout notes, and blocks unknown tags, populated distance, missing reps, duplicate identities, disagreeing date/name/duration, names that would not fit a backup, nonpositive start times, and durations over 24 hours with row numbers. Error reports cap at 20 rows and truncate echoed values. Preview and import skip identities already stored in `WorkoutSession.importKey`, write in one transaction, and use `templateIdSnapshot = "strong-import"`. Source names that resolve to one exercise merge into one session exercise so the session passes backup validation; every set, note, and working index is kept. Archived exercises are never auto-matched. Backup validation accepts the sentinel so imported sessions round-trip; no DTO, schema, or format change. Settings opens the import screen, which maps unmatched names to an existing exercise or a new one requiring name, muscle group, and equipment. Tests were observed failing before implementation, including the merge and archived-match cases, and the UI test failed when the imported exercise note was removed on purpose. The fixture is sanitized, not captured: 33 workouts from 2026-06-24 through 2026-08-30. The real Strong export, including its encoding, line endings, and blank-weight semantics, remains the Phase 22 release gate.

### Phase 22 - Verification and release

**Outcome:** All new features hold on a real device and in a release build.

**Prerequisites:** Phases 15-21. Phase 14 manual checks 10-13 and the visual pass must also be complete before release.

**Work**

- [x] Run the full unit and device suites.
- [x] Run the new manual checks 14-19 on a device.
- [x] Complete the pending Phase 14 manual checks 10-13 and visual pass.
- [x] Test the schema 3 to 4 upgrade on a device with real data.
- [x] Install over the current release build and verify data survives.
- [x] Run the release verification script and signed build.
- [x] Update the roadmap status only after verification.

**Acceptance checks**

- Unit suite and device suite pass with no regressions.
- Upgrade from the current release preserves exercises, templates, sessions, sets, and preferences.
- Every acceptance check above passes on the release build.
- The merged manifest still has no INTERNET permission.
- Release build installs and launches.
- New preferences, notes, sides, import keys, and replacement links survive a backup round trip.

**Result (automated and emulator):** 2026-11-15. The version gate failed first against the shipped `4`/`1.1.0` build (`Wrong package or release version`), then passed after the smallest bump to `5`/`1.2.0`; no other code changed. Full E2E suite passes: 157 unit tests and 273 device tests, 0 failed, 0 skipped, INTERNET permission absent. The first full run failed `ScreenTest.customExerciseMenuKeepsItsActionsAndAddsSettings` on a 5-second Compose wait; its isolated rerun passed and the second full run was clean. `scripts/verify-release.ps1` passes all nine signing-failure cases, the approved signer, R8 and resource shrinking, versionCode 5 / versionName 1.2.0, backup disabled, non-debuggable, and no INTERNET permission. APK SHA-256 `9EE6D57D6FEC118F235277FFAF7539BCE7F01882111EB4523954DD1CACFA3DFC`. On the API 35 emulator, a same-key install of `5`/`1.2.0` over the preserved `4`/`1.1.0` release showed the update prompt once and preserved the profile (`Bonje`, 80 kg / 176.4 lb), the lb preference, light theme, 1 finished session, its `135 lb × 8` set, and the 171 lb e1RM; the schema 3 to 4 migration ran and a new exercise note saved and survived a process kill. The sanitized Strong fixture imported 33 workouts and 198 sets with Bench Press matched and Seated Row (Cable) mapped to Seated Cable Row; history shows converted RIR and unsided sets, and a reimport reported 0 new and 33 skipped. A format-3 backup round trip on the release build then proved the new fields: the export carried 2 non-null exercise notes, 33 import keys, 1 LEFT and 1 RIGHT set, 2 unilateral exercises, and 1 weight-unit override; after `pm clear` the restore reported 57 exercises, 6 templates, 35 workouts, and 201 sets, the history showed `L1` and `R1` set labels with PR badges, and Bench Press reopened with its lb override, unilateral switch, and note intact. The same APK installed on SM-S711W over the installed v1.1.0 with `Success`, launched cold in 173 ms with no crash-buffer entries, and kept the real data behind the one-time update prompt: `Bonje`, 127.9 lb, 5'6", 4 sessions, and the Unilateral Cable Raise 3M trend at 45.5 lb to 46.8 lb. Owner-confirmed on 2026-12-19: manual checks 10-13 and 14-19, the visual pass, the physical-phone process kill/rest/vibration checks, and the real Strong export passed. The populated replacement link was not created in that November run; `BackupTest` covers the field.

### Phase 23 - Active last-session reference

**Detail:** `planning/active-last-session-reference.md`.

**Outcome:** The Active screen shows a read-only reference of the selected exercise's sets from the same finished session that supplies the next target. Warmup and working weights can be chosen from last session's actual values.

**Prerequisites:** Phase 22. Uses the existing history flow; no data-layer change.

**Work**

- [x] Extract `sourceSessionFor` in `domain/Progression.kt` and make `sourceSetForPosition` delegate to it. Target behavior stays identical.
- [x] Add `exerciseSetsInSession` to flatten every occurrence of the exercise in the source session, including warmups, failure sets, and both sides, sorted by completion time.
- [x] Add unit tests for `Any workout`, `Same template`, the template fallback, and set flattening.
- [x] Add a collapsible "Last session" card below the target card in `ui/screens/ActiveWorkoutScreen.kt`, expanded by default, with the source date and template name in the header.
- [x] Show each row with the set-type badge, weight × reps in the exercise's effective unit, RIR when present, and `L1`/`R1`-style labels for sided sets.
- [x] Keep rows read-only. Promote `workoutDate` and `workingPositions` in `ui/screens/ProgressScreen.kt` from private to internal and reuse them.
- [x] Add device tests for content, source agreement, no history, lb display, unilateral labels, collapse, and read-only behavior.
- [x] Add the new tests to `.opencode/skills/e2e-testing/references/test-catalog.md`.

**Acceptance checks**

- A previous session of a 40 kg × 10 warmup and 80 kg × 8, 80 kg × 8, 80 kg × 7 working sets shows all four rows in order with RIR, plus the source date and template name.
- The card uses the same session as the target under both Previous-set settings.
- No card appears for an exercise with no logged sets in the source session.
- The exercise's effective unit formats every row. Unilateral rows show both sides with `L1`/`R1` labels; unsided rows show none.
- Collapse hides rows, expand restores them, and the state survives Activity recreation.
- Tapping a row does not change the logging form.
- Full unit and device suites pass with no regressions. No schema, DAO, DataStore, or backup change.

**Result (automated):** 2026-12-08. Full E2E suite passes: 166 unit tests and 281 device tests, 0 failed, 0 skipped, INTERNET permission absent. Phase 23 adds 5 unit tests for source-session selection and set flattening and 8 device tests for card content, source agreement, the empty state, effective units, side labels, collapse and recreation, exercise switching, and read-only rows. The other 4 new unit tests cover the separate Strong CSV raw-quote and long-duration fix. No schema, DAO, DataStore, or backup change.

**Decision gate:** None. Visual check at 1.0x and 1.3x font scale in dark and light themes before release; owner-confirmed passed on 2026-12-19.

### Phase 24 - Finished-workout summary

**Outcome:** Finish opens the exact saved workout's detailed summary, and History can reopen it later.

**Prerequisites:** Phase 23 source baseline and a fresh automated baseline run. The unfinished Phase 14/22 phone checks remain release gates, not a reason to repeat their implementation.

**Work**

- [x] Read `AGENTS.md`, section 4.9, the cited finish/navigation/history code, and the relevant existing tests. Use Graphify first when available and verify results against the local checkout.
- [x] Add the pure totals helper and hand-expected tests using section 4.9.6, including warmups, failure, both sides, zero weight, zero reps, repeated IDs, and empty exercise rows.
- [x] Add the selected FINISHED-workout DAO/repository flow using existing relations, including timestamps and occurrence identities. Verify ACTIVE, missing, and deleted IDs never produce another workout.
- [x] Add the summary screen, using snapshot names, frozen duration, existing formatting, all set records, and imported notes. Add loading/error/missing states.
- [x] Wire the root route and History action. Retain History mode on return and return to Workouts after the auto-opened summary.
- [x] Move finish completion ownership above `ActiveSession` so the Room transition cannot cancel the navigation callback. Keep dirty-template choices, no-working-set behavior, and rest cancellation.
- [x] Cover commit failure versus post-commit rest-cleanup failure, repeated taps, Activity recreation, and history recovery after process death.
- [x] Add/extend unit tests and `HistoryRepositoryTest`, `ActiveWorkoutTest`, `ProgressScreenTest`, and navigation tests. Add a focused `WorkoutSummaryScreenTest` if separate screen coverage is clearer.
- [x] Update the test catalog and run the required unit/device suites.

**Acceptance checks**

- The section 4.9.6 fixture produces exactly 3 exercises, 6 sets, 61 reps, 1,940 kg, and 45:00, with all eight performed records readable.
- Both successful finish-prompt branches open that workout once. A failed transaction, cancelled prompt, or discard opens no summary.
- A persisted FINISHED session remains accessible even if timer cleanup fails. The user sees the cleanup error rather than a false “workout not saved” message.
- Opening a different saved/native/imported workout from History displays that ID's data and duration. Renamed/deleted templates do not change snapshot names.
- Rotation preserves the route. A deleted workout has an explicit missing state. No new schema or backup version is introduced.
- Dark/light themes, mixed units, long names, and 1.3x text scaling remain readable.

**Decision gate:** If a surviving parent scope cannot reliably deliver completion under the real navigation lifecycle, use a lifecycle owner already supported by the app's stack and prove it with the finish-emission regression test before continuing. Do not add a permanent pending-summary database field as a workaround.

**Result (automated):** 2026-12-09. Full E2E suite passes: 171 unit tests and 293 device tests, 0 failed, 0 skipped, INTERNET permission absent. Phase 24 adds 5 unit tests for totals and 12 device tests: 6 for the summary screen, 3 for selected finished-workout reads, and 3 for finish navigation. No schema, entity, DataStore, or backup change. Manual process-death recovery and 1.3x text-scale checks remain release gates, not automated claims.

### Phase 25 - Duplicate custom templates

**Outcome:** Custom templates can be duplicated from their card menu using existing copy behavior.

**Prerequisites:** Existing Phase 2 template functionality. Independent of Phase 24 production files.

**Work**

- [x] Expose Duplicate template on custom cards in `WorkoutsScreen.kt`, retaining Edit and Delete.
- [x] Reuse `duplicateTemplate`; keep unique naming, immediate save, current filter, and existing error presentation. Guard overlapping copy requests from one card.
- [x] Extend `ContentRepositoryTest` and the existing Workouts coverage in `ui/ScreenTest.kt` for a custom source with reordered exercises and varied prescriptions.
- [x] Check repeated duplication naming, new IDs, source independence, failed-save rollback, and normal premade duplication.
- [x] Update the test catalog and run the required suites.

**Acceptance checks**

- Duplicate a custom template twice: `(copy)` and `(copy 2)` are editable custom templates with the source order, exercise references, sets, rep ranges, and target RIR.
- Edit and delete a copy; the source and its finished/active workouts are unchanged.
- Both All and My templates expose the action and show the copy. Premade copy behavior still works.

**Result (automated):** 2026-12-10. Full E2E suite passes: 171 unit tests and 300 device tests, 0 failed, 0 skipped, INTERNET permission absent. Phase 25 adds 2 repository tests and 3 screen tests: `(copy)`/`(copy 2)` naming, copied order, prescriptions, RIR, and IDs, source/history/active independence after editing and deleting a copy, Duplicate from All and My templates, same-card overlap blocking, failed-copy rollback and retry with the error cleared, and preserved premade duplication. Default-GPU reruns hit pre-existing `ActiveWorkoutTest` timing and rendering flakes; the recorded run used `swiftshader_indirect`, and the failing test passed in isolation on the default GPU. No schema, entity, DataStore, or backup change. Manual process-death recovery and 1.3x text-scale checks remain release gates, not automated claims.

### Phase 26 - Workout-specific exercise notes

**Outcome:** Native workouts preserve separate notes for each exercise occurrence alongside persistent cues.

**Prerequisites:** Existing schema 4 and backup 3. Phase 24 for the final summary integration. Land serially with Phase 24 because both change Active and history-facing code.

**Work**

- [x] Add the mutex-guarded ACTIVE-only repository note operation using `SessionExercise.note`, with the existing length limit and blank normalization.
- [x] Add the keyed Add/Edit workout note dialog and clearly distinguish it from the persistent Exercise settings note.
- [x] Preserve saved/draft identity on exercise switching and recreation, retain text on save failure, and block finish while a note save is in flight.
- [x] Keep notes on reorder and prescription edit. Keep the original note after replacement with sets and start the replacement blank.
- [x] Implement Q8's confirmation before replacing a noted exercise with no sets. Clear the note atomically only on confirmed replacement, and guard the repository against unconfirmed destructive calls.
- [x] Include the session note in an unlogged exercise's removal confirmation. Keep current removal restrictions for rows with sets.
- [x] Verify summary and whole-workout history display the stored native note. Note edits must not set `structureDirty` or enter template save-back.
- [x] Cover note isolation, failed saves, read-only history/summary and backup restore in `SessionRepositoryTest`, `ActiveWorkoutTest`, and `BackupRepositoryTest`.
- [x] Update the test catalog and run the required suites. Keep schema/backup versions unchanged.

**Acceptance checks**

- Two exercise notes differ within a session, survive finish/restart/backup restore, and do not change either persistent cue or another workout.
- A fresh session starts with blank workout notes. Existing recurring cues remain visible.
- 2,000 characters saves; 2,001 is rejected without data loss; clearing stores null. A failed write leaves the editor retryable.
- Cancel replacement of an unlogged noted exercise: identity and note stay unchanged. Confirm: replacement has a null session note, and no extra historical row is created.
- Replace after sets: original sets/note stay under the original exercise, and the new exercise starts blank.
- Notes alone do not cause a template update prompt. A stale save after Finish is rejected. Finished/imported notes remain read-only.

**Result:** Merged in `563ef99`. Native occurrence notes use the existing schema 4 and backup format 3. The Phase 27 full run includes the repository, UI and backup regression tests for these notes.

### Phase 27 - Compact and Full record image sharing

**Outcome:** Any saved workout can produce readable Compact or Full record PNG pages and hand them to Android's share sheet.

**Prerequisites:** Phase 24 summary data/formatting and Phase 26 note handling to verify image exclusions. No dependency on Phase 25.

**Work**

- [x] Implement one measured, paginated image renderer using section 4.9.5's content contract and fixed 1080 × 1350 export size.
- [x] Add Compact/Full preview, page count/navigation, generation state, and the Share action. Preview and send the same generated files.
- [x] Add the cache-only FileProvider manifest entry and XML path. Generate PNG content URIs with narrow read grants.
- [x] Implement single/multiple image intents, ordered streams/ClipData, chooser cancellation, unavailable receiver, I/O failures, and safe cache retention.
- [x] Test the saved-summary preview against hand-calculated totals and expected records. Check note exclusions, PNG dimensions, ordered content URIs, MIME type and read-only grant flags.
- [x] Verify one-page and multipage previews with long names, many sets, mixed units, RIR, both sides, warmups, and imported workouts.
- [x] Update the test catalog and run the required suites.

**Acceptance checks**

- Compact and Full use identical summary totals. Full contains every performed set exactly once across its ordered pages.
- Page boundaries do not clip headings/records or shrink text to an unreadable size. Long compact lists also paginate.
- Notes and profile data do not enter the export content, filename, or share text. They remain visible only where intended in-app.
- A one-page export uses `ACTION_SEND`; multipage uses `ACTION_SEND_MULTIPLE`. Actual PNG streams can be opened with the granted content URIs.
- Choosing/cancelling a receiver leaves the workout and summary intact. Failure permits retry without a partial share.
- Generation runs without network access or new runtime permissions and does not retain a full-size bitmap per page.

**Result (automated):** `38d5ee1`. Five new `WorkoutSummaryScreenTest` cases cover both modes, long names and continuation pages, the captured Strong import, cache eviction and retry, and restoring the preview during receiver lookup. The managed Pixel 6/API 35 suite passed on 2026-12-12: 171 unit tests and 316 device tests, 0 failed, 0 skipped. The tests intercept the chooser and open the PNG content URIs as Buhat; they do not establish that a separate app received the images.

**Signed APK:** `scripts/verify-release.ps1` passed for version `1.2.0` (code `5`): approved signer, non-debuggable, no INTERNET permission. APK SHA-256: `3E123B83C4904396EA5A01134836D9B8DEB6ACBBDAA238E31A696C0F2E22E292`.

**Release check:** Owner-confirmed on 2026-12-19: both modes passed with a real installed social app, including every multipage page arriving in order and readable.

### Phase 28 - Integrated validation and release readiness

**Outcome:** The four features work together with preserved data and a documented release-ready result.

**Prerequisites:** Phases 24-27. Existing unresolved Phase 14/22 checks and the Phase 23 visual check must pass before a release is declared ready.

**Work**

- [x] Run the full isolated unit + Room + Compose suite via the existing runner. Record fresh counts and failures, not the historical baseline counts.
- [x] Exercise the real path: duplicate custom template, start it, write distinct notes, log warmup/working/failure and both sides, finish through each template-prompt choice, inspect summary, share both modes, reopen from History.
- [x] Compare the section 4.9.6 totals and image content with the hand calculations. Use an additional valid native-note workout for backup round-trip verification.
- [x] Check process kill after saving a note, during an active workout, and after finishing. Verify saved notes/workouts survive and History can reopen the finished result. Tested on the QA emulator; the physical-phone check was owner-confirmed on 2026-12-19.
- [x] Verify dark/light screens at 1.0x and 1.3x text scale, long names, readable preview pages, 48dp controls, and real recipient readability after sharing.
- [x] Complete the outstanding release gates recorded under Phases 14, 22, and 23. Do not relabel historical unrun checks as passing.
- [x] When a release is authorized, select the next version, use the existing signing/release verifier, install over the prior release with data intact, and confirm no INTERNET or broad storage permission.
- [x] Update phase results and the test catalog with actual evidence. Leave failed/unrun checks open.

**Acceptance checks**

- All four new success criteria and the regressions above pass on the current code, with fresh full-suite evidence.
- Existing persistent notes, imported notes, template save-back, progression, rest, analytics, and backups still work.
- Summary totals and exported totals agree in kg and lb. Native workout notes survive backup restore without a format bump.
- A real receiving app opens every handed-off page in order at a readable size.
- Release readiness is not claimed until the remaining historical manual gates and new device-sharing gate pass.

**Integration evidence:** The section 4.9.6 fixture gives 3 exercises, 6 working/failure sets, 61 reps and 1,940 kg in 45:00. Full record lists all eight performed sets, including the two warmups. A separate native workout exercises both choices at Finish. Its copy has 4 sets, 36 reps and 1,340 kg (`80×8 + 80×6 + 10×12 + 10×10`). Both notes and the persistent cue survived export, deletion and restore. History reopened the copy, the source kept its prescription, and neither share mode included the notes.

**Earlier full runs:** Before the Phase 28 changes, 171 unit tests passed and 1 of 316 device tests failed in the template duplication dialog; it passed alone. With the new tests, 2 of 319 device tests failed (note removal and backup export); both passed alone. The next run had 3 of 319 failures (note removal, active-workout export guard and expired share cache). After synchronizing those checks, the four affected device cases passed together. One later full run was cancelled. The December 13 restart reached the managed-device tests but has no surviving verdict.

**Emulator QA:** On the pre-fix debug APK, two active-session force-stops and a post-finish force-stop each produced a new process. Both notes and the 705 kg summary were present after reopening from History. The Summary, share preview and Phase 23 last-session card were inspected in dark and light themes at 1.0x and 1.3x. QA-001 was the dark page counter: its rendered contrast measured 1.15:1 before the color fix and passed the 4.5:1 regression check afterward. A follow-up pass on the fixed APK measured the counter at 16.75:1 in dark and 16.12:1 in light, with a 131-character template name wrapping without overlap at all four modes. The last-session header stayed 77 dp at 1.0x and 155 dp at 1.3x, and the 20-row list collapsed, reopened and scrolled to the final failure row and the logging form. Full record paginated to two pages; the hand-checked totals were 19 sets, 187 reps and 15,082.5 kg. Local evidence: `qa-runs/2026-12-13-090308/report.md` and `qa-runs/2026-12-15-131438/report.md`.

**Release verification (2026-12-19):** Full isolated runner: 171 unit tests and 319 device tests, 0 failed, 0 skipped, INTERNET permission absent, `RESULT: PASS`. `scripts/verify-release.ps1` passed all nine signing-failure cases, the approved signer, R8 and resource shrinking, versionCode 6 / versionName 1.3.0, minSdk 26 / targetSdk 35, backup disabled, non-debuggable, and no INTERNET permission. Packaged permissions are POST_NOTIFICATIONS, VIBRATE, USE_EXACT_ALARM, SCHEDULE_EXACT_ALARM (maxSdk 32), and the app's signature-level dynamic-receiver permission; no broad storage permission. APK SHA-256 `609D95572A9EC7CACDCDBBA9D3FA7F4F8054911B83984472DE63F8E3A57B538C`, exported to `C:\Users\Admin\Downloads\buhat-1.3.0.apk`.

**Upgrade check (2026-12-19):** On the API 35 emulator, `adb install -r` of the signed release over a same-key versionCode 5 / versionName 1.2.0 build succeeded and showed the one-time update prompt. After dismissing it, profile `ReleaseUpgrade` and weight `72 kg` were unchanged, and the prompt did not return after relaunch. The code 5 APK was rebuilt from the pre-Phase-28 tree at `545c548` because the original shipped 1.2.0 APK was not retained. Evidence: `qa-runs/2026-12-19-release-upgrade/report.md`.

**Release gates:** Closed on 2026-12-19. The owner reported all manual checks passed, including Phase 14 checks 10-13 and the visual pass, Phase 22 checks 14-19, the Phase 23 visual check, physical-phone process kill/rest/vibration, the real Strong export, and single-/multipage receipt and readability in a real installed social app. No gate remains open for 1.3.0.

### Phase 29 - Preserve gyms and training level across upgrades

**Outcome:** A 1.3.0 install upgrades without losing data. A saved level and gym assignments survive JSON export and restore.

**Prerequisites:** Phase 28 baseline. Before any real-data upgrade, export and retain a verified 1.3.0 backup. Use isolated fixtures first.

**Work**

- [x] In `data/MigrationTest.kt`, add `migrate4To5KeepsSessionsAndDefaultsGym` and `migrate1To5RunsTheWholeChain`. Seed active, finished and Strong rows with notes, overrides, sides and import keys. Assert identical IDs, timestamps, values and indexes, null gym references and empty new tables.
- [x] In `data/BuhatDatabaseTest.kt` cover duplicate gym names, missing gym references, duplicate pending positions and deletion cascades. Run the targeted migration test after generating the schema and before accepting the migration.
- [x] Add the two entities and one nullable column from 4.10.1. Register `MIGRATION_4_5` in `AppContainer.kt` and retain schemas 1–4. Generate `app/schemas/com.buhat.tracker.data.local.BuhatDatabase/5.json` through Room. Verify fresh and migrated databases match. Do not use destructive fallback.
- [x] In `data/ProfileSettingsStoreTest.kt` and `ui/ScreenTest.kt` cover unset, set, change, clear and recreation. Extend `ProfileStore`, `ProfileEditorScreen` and their constructors without erasing other profile fields.
- [x] Extend `data/BackupTest.kt`, `data/BackupRepositoryTest.kt` and `ui/BackupScreenTest.kt` before changing `Backup.kt` and repository mappings. Keep genuine v1–3 fixtures. Change future-version tests that currently reject 4 to use `BACKUP_FORMAT_VERSION + 1`. Update the current export expectation from 3 to 4.
- [x] Test v4 round trips including an unused gym. Reject missing keys, malformed IDs, unknown level, duplicate normalized names and dangling gym references before replacement. Retest active export/import guards, Strong duplicate skipping and recovery.

**Acceptance:** Both upgrade paths pass. Legacy sessions stay Unassigned, level stays unset, a named session resolves to its original gym after restore, and invalid imports leave local data intact. Block the next phase if either migration or backup validation fails. Older app builds cannot read v4 exports.

**Result (automated):** `bb01ff6` implements schema 5, backup format 4 and Profile training level. The pre-Phase 30 isolated run passed 176 unit tests and 327 device tests, 0 failed, 0 skipped. Migration, validation, rollback and format 1–4 restore tests passed. No real-device 1.3.0 upgrade or restore was run.

### Phase 30 - Choose a gym and correct workout history

**Outcome:** New and reassigned workouts use the intended gym. The Active reference, prefill and targets use only that gym.

**Prerequisites:** Phase 29.

**Work**

- [x] Add cross-gym fixtures to `data/ExerciseHistoryQueryTest.kt`, `data/SessionRepositoryTest.kt` and `data/HistoryRepositoryTest.kt`. Include a newer workout at B, an older one at A, a different template at A, and an Unassigned workout. Test both previous-set settings before updating DAO projections, repository mappings and candidate selection.
- [x] Implement `observeGyms()`, `createGym(name: String): String`, the start contract and `assignGym` from 4.10.2. Retain explicit null for Unassigned in fixtures. Serialize session writes. Validate and update selected IDs atomically, including selections exceeding a single SQLite bind limit.
- [x] Add the same picker to both start paths and History correction. Show the current assignment in Active, History and Summary. Preserve resume, cancel, discard, retry, and both template-save choices. Update start helpers in `ui/ActiveWorkoutTest.kt`, `ProgressScreenTest.kt`, `RestTimerTest.kt`, `SettingsScreenTest.kt`, `ScreenTest.kt` and `WorkoutSummaryScreenTest.kt` to choose a gym explicitly.
- [x] In `data/StrongImportRepositoryTest.kt` and `ui/ProgressScreenTest.kt`, assign two imported workouts, correct one, then repeat the import. Check the same identities and no duplicates. Exercise stale selection, cancellation and failed-write rollback.

**Acceptance:** A's 80 kg × 10 in a 6–10 range yields 82.5 kg × 6 even if B logged 100 kg more recently. A new gym gets a blank first weight. Unassigned never supplies A or B. Canceling a replacement start preserves the active workout and rest. Assigning a gym changes no performed values.

**Result (automated):** Full isolated runner on 2026-12-21: 176 unit tests and 339 device tests, 0 failed, 0 skipped, INTERNET permission absent, `RESULT: PASS`. Phase 30 adds 12 net new device tests: A's 80 kg × 10 yields 82.5 kg × 6 despite a newer 100 kg B workout, first-visit and Unassigned isolation, both previous-set settings and tied session IDs, gym validation and last-use order, explicit start and correction pickers, 1,001-workout atomic correction, stale/active rejection, cancellation and failed-commit rest preservation, Summary labels, and Strong reimport identity. No schema or backup change. No physical-phone UI check was run.

### Phase 31 - Open the active lift and isolate gym records

**Outcome:** Active → Progress lands on the right exercise, side and gym. All lift records use the same scope.

**Prerequisites:** Phase 30. Keep Phases 30–31 together for user-facing delivery to avoid mixed charts.

**Work**

- [x] Add a direct tab-switch case in `TabNavigationTest.kt` and `ui/ProgressScreenTest.kt`. Select a non-first exercise, choose Right, visit Progress from Active and return. Cover no history, replacement in place, removal, recreation, finish, no active session, and manual picker changes.
- [x] Wire `BuhatApp`, `ActiveWorkoutScreen`, `HomeScreen` and `ProgressScreen` per 4.10.2. Scope selection to the active session. Ensure stale asynchronous results for another gym cannot appear while loading. Keep the selected date range.
- [x] Extend `domain/AnalyticsTest.kt`, `data/HomeDashboardTest.kt` and `data/PrRecomputeTest.kt` with a prior best outside Home's window at A and a lighter first set at B. Update the PR key, SQL grouping, map types, chart inputs, history badges and gym picker. Keep the existing bounded Home queries.
- [x] Verify deletion, reassignment and backup restore recompute PRs in both affected gyms. Check History → Summary → Back and Home → Progress still work.

**Acceptance:** A heavier A record cannot suppress B's first PR. Selecting B shows only B's lift stats. Home totals and whole history still include both. A direct tab switch selects the active lift even when its chart is empty, and subsequent manual selection sticks.

**Result (automated):** `206e407` passed the full isolated runner on 2026-12-23: 178 unit tests and 351 device tests, 0 failed, 0 skipped, INTERNET permission absent, `RESULT: PASS`. All 14 new tests failed before their fixes. At South, 60 kg × 6 earned a first PR of 72 kg despite North's 120 kg record. Home counted both workouts and both PRs. Active → Progress kept the selected exercise, Right side, gym and date range even with an empty chart. No physical-phone check was run.

**Earlier runs:** The baseline passed 176 unit tests and failed 1 of 339 device tests. The failing test name was unavailable. Two later full runs had 2 and 3 device timeouts respectively. All five passed unchanged in focused reruns.

### Phase 32 - Preload and calculate warm-ups

**Outcome:** A reusable warm-up list is ready on entry, and the calculator can change the remaining sets without changing the workout record.

**Prerequisites:** Phase 30 and the Phase 29 pending table. Preserve Phase 31's active exercise and side selection.

**Work**

- [x] Add `domain/WarmupsTest.kt` for source ordering, merged historical occurrences without duplication, matching sides, units, rounding, duplicate loads, invalid inputs and no usable steps. Add `domain/Warmups.kt` with the pure `warmupRamp(workingKg: Double, stepInUnit: Double, unit: WeightUnit): List<WarmupStep>` returning weight in kg and integer reps per step.
- [x] In `data/SessionRepositoryTest.kt` and `data/RestTimerRepositoryTest.kt` test seed-once, exact-ID consumption, rollback, duplicate taps, edit/skip, replacement, recreation, finish and discard. Implement the queue lifecycle in 4.10.3. Share validation and timer handling with `logSet`.
- [x] In `ui/ActiveWorkoutTest.kt` verify the pending list and preview. Add the controls in Active. Keep logged rows, manual warm-ups, the read-only reference card and working-set form separate. Verify a changed queue cannot be overwritten by a stale calculator preview.
- [x] Check 100 kg with a 2.5 kg step gives **40 × 8, 60 × 5, 80 × 3**. Check 135 lb with a 5 lb step gives **55 × 8, 80 × 5, 110 × 3**. Verify the kg/lb override, edited step, single side, bodyweight and first-visit paths.

**Acceptance:** Two preloaded warm-ups yield zero logged sets and no timer. Logging one and skipping one yields exactly one performed warm-up and one rest start. Reopening never duplicates it. Applying a ramp changes no logged sets. Working position 1, volume and PRs are unchanged.

**Result (automated):** `77ac88d` passed the full isolated runner on 2026-12-26: 186 unit tests and 367 device tests, 0 failed, 0 skipped, INTERNET permission absent, `RESULT: PASS`. Phase 32 added 8 unit tests and 16 device tests. Logging one of two pending sets started one 45-second rest. Skipping the other left the deadline unchanged. After activity recreation, Active showed one logged warm-up and no pending rows. The calculator rejected stale previews and a 135 lb warm-up at a 135 lb target. `ui/RestTimerTest.kt` verified alarm scheduling and cancellation after leaving Active during a log. Physical-phone and process-kill checks remain open for Phase 35.

**Earlier runs:** The baseline RIR selector test passed unchanged on retry. The first full run after implementation exposed an exercise-note test that tried to open exercise settings before the button appeared. The test now waits for the button. A later run had three device failures in note recovery, the custom exercise menu and template creation. All three passed unchanged in focused reruns and the final full suite.

### Phase 33 - Show progress and plateaus during a workout

**Outcome:** The user can see what improved and when several comparable workouts have stalled.

**Prerequisites:** Phases 29–31. Phase 32's changes to Active and its tests are complete. Preserve pending warm-ups and working-set drafts.

**Work**

- [x] In `domain/ProgressionTest.kt` pin the existing 10/9/8 target fixture and add exact-position comparisons: after 80 × 10, `82.5 × 6` earns weight, `80 × 11` earns reps, `82.5 × 11` earns both, `75 × 12` earns neither. Test missing positions, failure sets, bodyweight, zero reps, side isolation and unit conversion.
- [x] Add pure comparison and consecutive-stall calculations beside `nextTarget` in `domain/Progression.kt`. Use `data/ExerciseHistoryQueryTest.kt` to prove the gym-scoped history reaches the fifth valid visit despite intervening unrelated workouts. Keep target lookup separate from exact comparisons.
- [x] At identical loads and reps within one gym, assert `Push B → Push A → Push A` gives **one** stall for Push A under “Same template” and **two** under “Any workout”. Verify the first Push A can still borrow a target from B. Assert `Left → Left → Right → Right` gives **one** stall, and an intervening workout without the lift has no effect.
- [x] In `ui/ActiveWorkoutTest.kt` cover no level, all three levels, an improved second set, undo, retyping to warm-up, a switched gym, and failed logging. Add field-specific arrow semantics and a single exercise-level plateau message to Active. Do not change PR criteria or target arithmetic.

**Acceptance:** A baseline plus one repeat shows no beginner warning. Two repeats trigger it on the next visit. Intermediate and Advanced need four repeats. An improved logged set clears it immediately. Changing Profile level recalculates the threshold. No warning appears without a level.

**Result (automated):** `f901718` passed the full isolated runner on 2026-12-27: 192 unit tests and 371 device tests, 0 failed, 0 skipped, INTERNET permission absent, `RESULT: PASS`. Phase 33 added 6 unit tests and 4 device tests. Exact position, side and gym comparisons marked only improved fields. Beginner warned after 2 repeats and Intermediate and Advanced after 4, with no warning without a level. An improved logged set cleared the warning immediately, and undo, retyping to a warm-up, switching gyms and failed logging kept the expected state. The gym-scoped history reached the fifth valid visit despite intervening workouts. No physical-phone check was run.

**Earlier runs:** The focused device run had 7 failing tests before implementation. A deliberate mutation of arrow progress failed its focused test. The first full run hit an unrelated `HomeBackupReminderTest#activeWorkoutDisablesExportAndShowsTheHint`; it passed in isolation and in the full rerun.

### Phase 34 - Review a calendar month and muscle distribution

**Outcome:** Progress explains how training was split across muscle groups and how the month compares with the previous one.

**Prerequisites:** Phase 31 PR grouping. No dependency on the calculator or plateau arithmetic.

**Work**

- [x] Add `domain/MonthlyReportTest.kt` for the 4.10.5 fixture, a prior record outside both months, empty months, bodyweight, repeated exercises, both sides, unclassified rows, leap February, December → January and a local midnight boundary.
- [x] Add `domain/MonthlyReport.kt` with pure `monthlyReport(history: List<HistorySession>, muscleByExercise: Map<String, String>, month: YearMonth, zone: ZoneId, nowMillis: Long): MonthlyReport`. Return current totals, prior totals for completed months and group counts. Use the existing PR calculation and derive percentages from unrounded counts.
- [x] Extend `ui/ProgressScreenTest.kt` for month switching, current-month labeling, recreation, error/retry, empty history and changes after deletion or reassignment. Add the Month view from 4.10.5. Keep History and Exercise selection independent of month navigation.

**Acceptance:** The fixture shows 2 workouts, 5 sets, 1,920 kg, 3 PRs and 60% Chest / 40% Back. Moving the B workout to A changes only the PR total to 2. No invalid percentage appears for a zero denominator. Existing Home and Exercise date windows still pass.

**Result (automated, 2026-12-27):** The full isolated runner passed 196 unit tests and 376 device tests, 0 failed, 0 skipped, INTERNET permission absent, `RESULT: PASS`. Phase 34 added 4 unit and 5 device tests. Progress showed 1,920 kg against 640 kg (+1,280 kg), 60.0% Chest and 40.0% Back. Reassignment reduced PR sets from 3 to 2. Completed months show signed differences, including against zero. The current month shows totals to date. Physical-phone validation remains for Phase 35.

**Test evidence:** The baseline passed 192 unit tests and 370 of 371 device tests. `ActiveWorkoutTest#rirSelectorOffersExactlyZeroThroughFourPlus` failed during Compose layout and passed unchanged on retry. Four monthly unit tests failed against empty totals and four device tests failed before Month existed. After implementation, reversing warm-up eligibility failed all four unit tests and supplying empty history failed all four device tests.

**Earlier runs:** Both runs passed 196 unit tests. Review tests reproduced a lost History selection on recreation, stale month at midnight and a Month error blocking Exercise. All five Month scenarios passed after the fixes. The following device failures passed unchanged on focused reruns:

- Before review (372/375): `ActiveWorkoutTest#unloggedExerciseCanBeRemovedAndALoggedOneCannot`, `SettingsScreenTest#doubleTappingSaveProfileStaysOnHome`, `SettingsScreenTest#profileTextOverTheBackupLimitIsRejected`.
- After review (373/376): `ActiveWorkoutTest#secondSetImprovementClearsBeginnerWarningOnlyWhileLoggedAsWork`, `ProgressScreenTest#archivedBodyweightHistoryRemainsSelectableAfterTemplateDeletion`, `ScreenTest#customExerciseMenuKeepsItsActionsAndAddsSettings`.

### Phase 35 - Validate the complete workout flow

**Outcome:** Evidence covers upgrade, a workout at each gym, recovery, reports, privacy and backup restore.

**Prerequisites:** Phases 29–34.

**Work**

- [x] Run the isolated suite. Exercise a populated 1.3.0 upgrade on an isolated device. Verify an existing active workout survives as Unassigned without manufacturing warm-ups. Assign old and imported sessions, choose a level, then start at A and B.
- [x] Interrupt a workout after editing, skipping and logging warm-ups. Reopen, visit Progress, return, improve one set, finish, reopen Summary and inspect Month. Check counts against 4.10.5 and verify both previous-set settings, mixed units, both sides, rest and template save-back.
- [x] Export v4 and restore on an isolated install. Compare gyms, assignments, level, histories, recomputed records and report totals. Verify invalid restores preserve the previous data. Retest v1–3 and Strong duplicate imports.
- [x] Check dark and light themes, 1.0× and 1.3× text, long gym names, 48 dp controls, screen-reader labels and non-color cues. Verify private gym names and level never enter shared workout PNGs or diagnostics. Verify no new location, Internet or broad storage permission.
- [x] Record fresh evidence for each phase. Leave failures and unrun checks open. Build signing, publishing and release numbering require separate authorization.

**Acceptance:** All seven criteria have passing evidence, including restart, upgrade and backup checks. Earlier release results remain historical.

**Result (emulator + automated, 2026-12-27):** The final full isolated runner passed 196 unit tests and 376 device tests, 0 failed, 0 skipped, INTERNET permission absent, `RESULT: PASS`. Three existing device tests were extended first. Against deliberate image/diagnostics leaks and the unfixed picker, the focused run failed 3 of 3: missing `Gym: South` content description, leaked gym ID and leaked `Intermediate`. After the picker label fix, the same focused run passed 3 of 3. The first full run failed one unrelated `ActiveWorkoutTest#logsAWorkingSetAndShowsTheNextPositionTarget` startup wait; it passed unchanged in a 27 s focused rerun, and the full rerun passed.

**Upgrade and recovery:** On the disposable API 35 QA emulator, debug 1.3.0 (`5d08639`) imported 33 Strong workouts and 198 sets, then started Push Day A and saved 90 kg × 6. In-place debug install of Phase 34 (`2a42f25`) kept the active workout as Unassigned with rest running, the set intact and no pending warm-up despite prior 40 kg × 10. Finished summary showed 540 kg. The completed native workout and Aug 30 Strong workout were assigned to `North Athletics and Strength Training Centre Riverside Annex`; the other Strong imports stayed Unassigned. Profile Alex (age 30, 80 kg, 175 cm) and Beginner level were saved. North target was 90 kg × 7. Calculator at 90 kg produced 35 kg × 8, 55 kg × 5 and 72.5 kg × 3; editing the third to 70 kg, skipping the second and logging the first survived force-stop and cold launch with rest still running and the 70 kg row still pending. Direct Active → Progress showed Bench Press, North, 108 kg best and 2 sessions. Returning logged 90 kg × 7 as an improvement. North summary showed 630 kg, 1 working set, 7 reps, the warm-up and no pending rows.

**Gyms, reports and save-back:** South's first visit showed no target. Bench 60 kg × 10 and unilateral Incline 10 kg × 10 Left and Right were logged; Incline working sets changed from 3 to 4 and `Update template` created `Push Day A (copy)` with 4 sets while the premade stayed at 3. South summary showed 800 kg, 3 working sets and 30 reps with separate L/R rows. December Month showed 3 workouts, 5 working sets, 1,970 kg, 5 PR sets and Chest 100.0%; History showed South, North and Unassigned records. The 4.10.5 fixture remained 2 workouts, 5 sets, 1,920 kg, 3 PR sets, Chest 60.0% and Back 40.0%; reassignment gave 2 PR sets. Both previous-set settings, mixed units, rest and both sides passed the suite.

**Backup, accessibility and privacy:** v4 export contained 57 exercises, 7 templates, 36 finished workouts, 204 sets, 2 gyms, the BEGINNER profile and gym assignments. Invalid JSON showed `This file is not a Buhat backup.` and preserved Home, Month and state. After `pm clear`, restore showed 57/7/36/204; re-export matched the original except `exportedAt`; Home, Progress, Month and History matched. Strong reimport of `phase35.csv` reported no new workouts and skipped 33. Existing v1–3 fixture tests passed. Dark/light, 1.0×/1.3× text, long gym names, non-color PR/L/R/arrow cues and 48 dp controls were checked. The picker now exposes `Gym: South`, `Gym: North Athletics and Strength Training Centre Riverside Annex` and `Gym: Unassigned`; measured heights were 126–148 px at 420 dpi. Compact and Full PNG checks and diagnostics reject gym name, gym ID and training level. Final debug APK permissions are notifications, vibration, exact alarms and the internal receiver only; no Internet, location or broad storage.

**Unrun:** Physical-phone two-gym/process-death validation, signed-release 1.3.0 upgrade/restore, release signing and publishing remain open. v4 restore and `Gym:` label verification ran on the API 35 debug emulator.

### 5.1 Traceability

| Requirement | Planned work | Acceptance evidence |
|---|---|---|
| Offline, local, no accounts | Phases 1, 7 | Fresh install in airplane mode; no INTERNET permission |
| Profile fields | Phases 2, 5, 6 | Profile persists, appears on Home, survives export/import |
| Seeded and custom exercises | Phase 2 | Search, create, edit, archive, delete rules pass |
| Premade and custom templates | Phase 2 | 6 seeds visible; custom create/edit/duplicate/delete pass |
| Sets, rep range, target RIR | Phases 1, 2 | Editor validation and saved values pass |
| Exercise order in session | Phases 3, 13 | Session snapshot keeps order after template edits; active reorder persists to history |
| Weight, reps, RIR, set type | Phase 3 | Logged list, edit, retype, warmup exclusion pass |
| Rest timer and defaults | Phase 4 | Lock-screen alert within ±2s; skip/cancel pass |
| Per-set double progression | Phases 1, 3 | 10/9/8 fixture yields 82.5×6, 80×10, 80×9 |
| Five designs | Phases 2, 3, 5, 6, 7 | Side-by-side visual check dark and light |
| Dashboard, e1RM, PRs, history | Phase 5 | Hand-calculated fixture matches |
| Units, theme, previous source, rest settings | Phases 4, 6, 12 | Changes apply live and persist; per-exercise unit and rest override pass |
| Export/import | Phase 6 | Round trip on phone; invalid files rejected |
| Signed APK distribution | Phase 7 | Release APK installs on phone and a friend's device |
| Physical-phone validation | Phases 0, 7 | ADB device listed; full E2E checklist passes |
| Backup age and reminder | Phase 8 | Reminder appears after a finished workout, export clears it, 7-day snooze works |
| Local diagnostics and crash reports | Phase 8 | Crash notice appears, diagnostics export contains no training data |
| Recovery and rollback | Phase 8 | Higher-version database shows recovery screen, reset and import restore data |
| Update backup prompt | Phase 8 | Prompt appears once after versionCode change, not on fresh install |
| Recovery DataStore safety | Phase 9 | Reset and recovery reopen the same DataStore without a collision |
| Visible recovery failures | Phase 9 | A failed post-reset import shows a message and keeps the backup |
| Backup reminder guard | Phase 9 | Export is disabled during an active workout |
| Diagnostics privacy | Phase 9 | Export after a workout contains no exercise or profile values |
| Per-exercise unit | Phase 12 | Bench lb and leg kg render correctly; storage stays kg; aggregates stay global |
| Per-exercise working rest | Phase 12 | Override starts after working sets; warmup and failure fall back; 0 means no rest |
| Active workout reorder | Phase 13 | Order persists to history; template unchanged unless the finish prompt chooses Update template |
| Schema 3 and backup 2 compatibility (shipped) | Phase 11 | v2 database upgrades; v1 backup defaults; v2 round trip |
| Weight display rounding | Phase 15 | 225 lb to kg shows at most two decimals and returns to 225 lb |
| Schema 4 and backup 3 | Phase 16 | `MigrationTest` covers 3->4 and the 1->3 chain; `BackupTest` and `BackupRepositoryTest` cover format 1, 2, and 3 round trips and reject invalid new fields. Real-data upgrade remains in Phase 22 |
| Persistent exercise note | Phase 17 | Unit and device tests cover restart, next-workout visibility, clearing, 2,000/2,001 bounds, failed-write retry, and backup round trips |
| Mid-workout exercise changes | Phase 18 | `SessionRepositoryTest` and `ActiveWorkoutTest` cover add, edit, replace, remove, and reorder; set retention; prompt branches; unique copy names; repeated finish; and save-back rollback |
| Unilateral tracking | Phase 19 | Left and Right targets, PRs, charts, rest, set counts, and volume are independent |
| Whole-workout history | Phase 20 | `ProgressScreenTest` covers a workout without the selected exercise, mode survival, session and exercise notes, mixed units, PR badges, repeated occurrences with side labels, deletion, and the empty state |
| Strong CSV import | Phase 21 | Preview, mapping, notes, RPE conversion, duplicate skip, and transactional rollback pass |
| New feature release | Phase 22 | Full suites, real-data migration, release install, and backup round trip pass |
| Active last-session reference | Phase 23 | `ActiveWorkoutTest` covers source agreement, warmup and working rows, hidden empty state, effective unit, side labels, collapse, and read-only behavior; full suite passes |
| Automatic/reopenable workout summary, including every set | Phase 24 | `WorkoutSummaryTest` covers the hand-calculated totals; `WorkoutSummaryScreenTest` covers both history entry and back, recreation, deletion, units, read retry, and cleanup retry; `ActiveWorkoutTest` covers both finish choices, commit confirmation, repeated taps, and return to Workouts; full suite passes |
| Duplicate custom templates | Phase 25 | `ContentRepositoryTest` and `ScreenTest`: copy naming, prescriptions/order, distinct IDs, source independence and failed-copy retry |
| Separate workout-specific exercise notes | Phase 26 | `SessionRepositoryTest`, `ActiveWorkoutTest` and `BackupRepositoryTest`: note isolation, replacement confirmation, read-only history and backup restore |
| Compact and Full record social images | Phase 27 | `WorkoutSummaryScreenTest`: expected content, pagination, PNGs, chooser intents and cache recovery. Real receiving-app handoff owner-confirmed on 2026-12-19 |
| Integrated new-feature verification | Phase 28 | `WorkoutSummaryScreenTest`: both Finish choices, Compact/Full share and restored notes. Emulator QA: process death, History reopen and code 5 to 6 upgrade. See Phase 28 for release evidence |
| 26. Gym selection, assignment and persistence | 29–30, 35 | Upgrade, user confirmation, rollback, correction, Strong and backup tests. Phase 35 emulator: debug 1.3.0 upgrade kept the active workout as Unassigned; assignment corrections survived v4 restore; Strong reimport skipped all 33 |
| 27. Independent gym histories | 30–31, 35 | Two gyms, Unassigned, both source settings, prior PRs and combined totals. Phase 35 emulator: North 630 kg and South 800 kg summaries, first-visit isolation, shared Progress and December Month 3 workouts / 5 sets / 1,970 kg / 5 PR sets |
| 28. Active → Progress | 31, 35 | Selected exercise, side and gym, empty state and return. Phase 35 emulator: Active → Progress opened Bench Press at North with 108 kg best and 2 sessions; return logged 90 kg × 7 |
| 29. Pending historical warm-ups | 32, 35 | `SessionRepositoryTest`, `RestTimerRepositoryTest`, `ActiveWorkoutTest` and `RestTimerTest`: edit, skip, single log, rest, totals and activity recreation. Phase 35 process restart: 35 kg × 8 stayed logged, edited 70 kg × 3 stayed pending, rest remained, and no queue was re-seeded |
| 30. Warm-up calculator | 32, 35 | `WarmupsTest` and `ActiveWorkoutTest`: kg/lb rounding, editable previews, cancel, stale changes and replacement on one side. Phase 35 emulator: 90 kg produced 35 × 8, 55 × 5, 72.5 × 3; editing to 70 kg and skipping one row survived process death |
| 31. Arrows and plateaus | 29, 33, 35 | Exact matched sets, baseline + 2/4, correction and unchanged targets. Phase 35 emulator: 90 kg × 7 showed improvement after 90 kg × 6; full suite covers the plateau thresholds |
| 32. Month and muscle distribution | 34–35 | `MonthlyReportTest` and `ProgressScreenTest`: local calendar boundaries, prior records, the 1,920 kg fixture, muscle shares and live corrections. Phase 35 emulator Month showed 3 workouts / 5 sets / 1,970 kg / 5 PR sets / 100.0% Chest after restore |

## 6. Dependencies, remaining uncertainties, and next step

### Dependencies and parallel work

- **Phases 29–35:** Phase 34 uses Phase 31's gym-specific PRs and the existing finished history and exercise library. Phase 35 validated the combined flow on the API 35 emulator with debug builds. Physical-phone and signed-release upgrade checks remain open.

**Release 1.3.0 dependencies**

- All four Phase 28 prerequisites are implemented: summary (24), duplication (25), occurrence notes (26) and image sharing (27).
- Release 1.3.0 is complete: Phase 28, the Phase 14/22 manual checks, the Phase 23 visual check, and the Phase 27 real-receiver check passed. See Phase 28 for evidence.
- Phase 20 depends on notes, sides, and replacement display. Phase 21 depends on the data model and whole-workout history. Phase 22 follows all new phases. Phase 23 shares `domain/Progression.kt` and `ui/screens/ActiveWorkoutScreen.kt` with Phases 3, 12, 13, and 19; it landed after Phase 22, so the release verification stays valid.
- Shared contracts to freeze before parallel work: the side-aware domain signatures, the import identity string, and the new dialog and screen test tags. The schema 4 fields, `SetSide`, the note cap, `BACKUP_FORMAT_VERSION = 3`, and the finish prompt states are implemented and frozen.

### New-work uncertainty map (Phases 29–35)

- **Settled facts:** Release 1.3.0 uses Room 4 and backup 3. Phases 29–30 implement Room 5, backup 4, saved gyms, explicit assignment and gym-scoped references, prefill and targets. Phase 31 groups records by gym, exercise and side. Progress keeps an explicit gym choice, including Unassigned, across exercise changes. Without a choice, it uses each exercise's latest logged gym. Phase 32 seeds pending warm-ups once from the same session as the working target and last-session reference. Applying a calculator preview changes only pending rows. Phase 33 compares exact working-set positions per side and gym without changing target arithmetic and warns only when the Profile level's repeat threshold is reached. Room and backup versions are unchanged. A single muscle group per exercise and separate Home/Progress history paths remain. File references in section 4.10 come from local inspection.
- **Settled decisions:** The Phases 29–35 table in section 3 records Q1–Q14. Arrows and plateaus supplement the existing double-progression rule. Both monthly review and muscle distribution are included.
- **Questions:** No product decisions remain open. Section 3 distinguishes implementation assumptions from confirmed decisions.
- **Still unchecked:** Physical-phone use with two gyms and process death, a signed-release 1.3.0 upgrade and restore, and signed build publication remain open. The API 35 debug emulator flow, v4 restore, invalid restore preservation, Strong duplicate import, v1–3 fixtures and picker accessibility passed. Performance with a large imported history remains unmeasured. If monthly review stalls on a large import, measure before switching to bounded month queries seeded with per-gym prior bests. Keep the same fixture as the acceptance gate.
- **Excluded:** Implementation and release during planning. See section 2 for product exclusions.

### Release 1.3.0 uncertainty map (Phases 24–28)

- **Settled facts:** Schema 4 and backup 3 store session notes and timestamps. Custom menus offer Duplicate. Finish and History open the saved workout summary, where Share offers both image modes.
- **Settled user decisions:** Q1-Q8 are recorded in section 3. No recommendation or unanswered option is treated as agreement.
- **Questions:** None blocking the planned product behavior. Implementation choices labeled Assumption may be refined within the confirmed scope.
- **Still unchecked:** None for 1.3.0. The owner confirmed the real social-app receipt/readability, physical-phone, visual, and real Strong export checks on 2026-12-19.
- **Excluded:** Product implementation during this planning session. For future implementation, direct social posting/accounts, editable finished notes, whole-workout note editing, image customization, and gallery export remain excluded.

### Remaining uncertainties and assumptions

**Blocking environment items**

None. Temurin JDK 21 is installed and `JAVA_HOME` points at it.

**Product assumptions already in the shipped baseline, none blocks Phases 19-22**

- Premade template list and exercise library contents in section 4.7.
- Epley formula, PR = strictly greater e1RM, and "new PRs" counts PR sets rather than distinct exercises.
- Bodyweight exercises log external weight only; e1RM is omitted at weight 0.
- Height stays in centimeters when units are pounds.
- Default RIR is 2 when there is no history; target RIR is advisory.
- Rest increment is 15 seconds; per-type defaults are 1:00, 2:00, 3:00.
- In 1.3.0 finished workouts can be deleted but not edited. Phase 30 adds gym assignment and correction only.
- Home shows total finished workouts instead of the design's "sessions per lift" wording, which is ambiguous.
- Delta colors use improvement green and decline muted/orange. The design's green negative volume number is treated as a mockup artifact.
- Default theme is Dark, default unit is kg, default previous-set source is Any workout, and Progress defaults to the 3M range.
- The rest card shows Skip only while a rest is running. The design's always-visible Skip has no action when idle.
- The Settings copy for "Previous set" says the same set number from the most recent session, not the design's "most recent set", because progression is per position.
- The Settings data section and the Active "Use target" action are additions needed by the agreed export/import and per-set progression behavior.
- JSON backups are unencrypted and manual; a lost phone loses data since Android auto-backup is disabled.

**New feature assumptions to confirm during review, none blocks Phase 19**

- The finish prompt appears only when the session structure changed. A persisted dirty flag records add, edit, replace, remove, reorder, or prescription changes. Set logging and note edits do not trigger it.
- A replacement row links to the exercise it replaced. Template save-back excludes replaced rows but keeps them in workout history.
- Template prescriptions are per side for unilateral exercises. Three prescribed sets means three Left and three Right.
- Volume sums each logged side's weight times reps with no extra multiplier.
- Unilateral sets alternate sides by default. The user can change the side before saving a set.
- Progression positions are counted per side. The stored global working index stays a completion-order index.
- Side-specific PRs, e1RM, and charts are separate. Unsided sets do not seed either side and are excluded from side-filtered charts. Side-specific filtering in Home and Progress is part of this work.
- The persistent note appears on the active exercise card. History shows saved occurrence notes, including native notes after Phase 26, never the current persistent cue.
- Imported sessions use the sentinel template id `strong-import` and the Strong workout name as their display name. They do not create templates.
- An imported workout is identified by source app, raw exported date-time, and workout name. `Workout #` alone is not trusted as stable.
- Strong dates represent the workout start. Finish time is start plus duration. This needs confirmation against the user's Strong history before release.
- Unsupported Strong rows block the entire import with row-level messages. Partial-skip can be added later if a real export needs it.
- Exact-name exercise matches are reused and prior custom entries are reused on later imports. Persisting source-name mappings is deferred.
- A small in-repo CSV parser is used instead of a dependency. It must handle quoted separators, escaped and unescaped quotes in notes, multiline fields, BOM, and CRLF.
- Strong exports can carry an unescaped quote at the end of a note and durations longer than a day for forgotten workouts; accept both, up to the one-year duration cap.
- Format 3 is one-way for backups. Friends on older builds reject it as newer, so the release note must say to update first.

**Phase 23 assumptions**

- The last-session card is hidden when the source session has no sets for the selected exercise.
- The card is expanded by default and resets to expanded when the selected exercise changes.
- Rows are read-only; no tap fills the logging form.
- Both sides are shown for unilateral exercises. Unsided legacy and imported sets show no side label.
- The source date and template name make the reference session identifiable.

**Validation gates for Phases 19-23**

- **Original Strong file:** Encoding, BOM, line endings, the meaning of `Date`, and whether a blank weight means bodyweight or missing data are unverified. Obtain the real file or confirm these assumptions against Strong's history before release.
- **Overlapping export:** Duplicate identity is validated against one export so far. Verify with a second overlapping export before relying on skip behavior.
- **Device migration:** The schema 3 to 4 upgrade must be tested on a device with real data, not only an in-memory database.
- **Unilateral history:** Confirm side-specific charts and PRs feel right with real Left/Right data before release.

**Technical risks**

- Schema and backup changes touch every stored feature. Phase 16 carries the highest regression risk.
- Replacement rows and repeated exercise occurrences break existing assumptions in history and progression. Fix the shared domain and DAO paths, not individual screens.
- Import fidelity depends on undocumented Strong behavior. Fail closed rather than silently dropping rows.
- Unilateral mode adds a second dimension to progression, PRs, and charts. Partial handling would produce misleading numbers.
- The finish prompt changes existing reorder behavior. The "This workout only" option keeps it safe.
- The Room migration must be tested over the installed release, not only on a fresh test database.
- Mixed units make screenshots and support questions harder; every weight string must include its unit.
- Format 4 is one-way for backups. Friends on older builds cannot import new files, so the release note must say to update first.
- Phase 19 continues in `ActiveWorkoutScreen.kt`; keep the existing finish prompt and structure-dirty paths intact.
- OEM battery management may delay or suppress the alarm on some phones. Phase 4 tests this; foreground service is the fallback.
- Per-set progression can produce different weights across sets in one session. This is intentional, but confirm it feels right after the first real workout.
- Room schema changes after v1 need migrations. Export before installing a schema-changing update.
- Losing the release keystore forces friends to uninstall and lose local data unless they export first.

### Next step

**Next:** Run the remaining Phase 35 physical-phone and signed-release upgrade/restore checks when a phone and signing authorization are available. The debug emulator evidence in Phase 35 is the reference for those checks. Leave unrun release gates open.

Release 1.3.0 is complete and exported at `C:\Users\Admin\Downloads\buhat-1.3.0.apk` (SHA-256 `609D95572A9EC7CACDCDBBA9D3FA7F4F8054911B83984472DE63F8E3A57B538C`).

For future changes, run the full isolated runner before and after each phase:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .opencode/skills/e2e-testing/scripts/run-e2e.ps1
```
