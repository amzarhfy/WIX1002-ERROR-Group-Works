# WP08-05 — Branch Migration + Implementation Report

**Owner:** Khairul · **Date:** 2026-12-08 · **Authorisation:** OWNER-APPROVED consolidated
work order (branch migration + WP08-05A–D) · **Baseline:** `WP08_05_IMPLEMENTATION_PACKAGE.md` R1

---

## 1. Branch migration outcome

- **Discovery:** `feat/f3-g03-insight-integration` and `feat/f3-core-foundation` pointed to
  the **identical commit `87e31f0`** (divergence 0/0; merge-base = both HEADs). No merge or
  conflict resolution was needed.
- **Migration:** switched the working tree to `feat/f3-core-foundation` — all 116 uncommitted
  authorised paths carried over intact (verified: same count and content before/after).
  No reset, clean, stash, discard, or overwrite was used at any point.
- The uncommitted authorised work (WP08-02/03/pre-finalisation implementation, tests, and
  reports) is branch-independent working-tree state and is fully preserved. **Khairul retains
  manual commits** (none performed).

## 2. Source branch retirement

`feat/f3-g03-insight-integration` deleted locally with `git branch -d` (safe delete — it was
fully contained in the target). No force deletion. Remaining local branches:
`feat/f3-core-foundation` (active), `main` (3 behind origin — not touched; remote
`origin/main` advanced to `b5d8a8f` during this session, integration is Khairul's call).

## 3. Final Git state

- Active branch: `feat/f3-core-foundation` (HEAD `87e31f0`).
- Working tree: 116 uncommitted paths (the preserved authorised baseline **plus** the new
  WP08-05 files below).
- `git diff --check`: exit 0 (no whitespace errors).

## 4. Foundation verification (pre-implementation)

Clean `test-compile` + full suite on the migrated branch: **1039 tests, 0 failures, 0 errors,
0 skipped, BUILD SUCCESS** — the pre-WP08-05 baseline.

## 5. Files created / modified / migrated / deleted

**WP08-05A (migrated/deleted):**
- `src/test/java/com/errorocc8/smarttudentbudgettracker/advisor/integration/Wp08FullLifecycleTest.java`
  copied byte-identical (diff-verified) to `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/integration/Wp08FullLifecycleTest.java`,
  legacy file removed, empty legacy directory tree removed. No other tests existed under the
  legacy root; nothing unrelated was touched. Discovery verified: 8/8 tests pass from the
  canonical root; full-suite count equality holds (1039 baseline → 1057 after adding new
  suites = +18, exactly the new tests).

**WP08-05B (created):** `advisor/goal/GoalFileStore.java`, `advisor/goal/GoalManagementService.java`,
`advisor/goal/F1SavingsTargetAdapter.java`.

**WP08-05C (created):** `advisor/action/ActionPlanFileStore.java`,
`advisor/action/ActionPlanPersistenceAdapter.java`, `advisor/action/TriggerPolicyEvaluator.java`,
`advisor/action/ActionPlanTriggerIntegration.java`, `advisor/action/F1ActionExecutorPort.java`,
`advisor/action/F2ActionExecutorPort.java`.

**Composition wiring (modified, additive):** `Feature3ApplicationLifecycle.java` — Goal/Action
services composed at startup with fail-closed `IllegalStateException` on corrupt stores;
RUNNING-gated accessors `getGoalManagementService()`, `getActionPlanPersistenceAdapter()`,
`getActionPlanTriggerIntegration()` (same pattern as `getInsightEvaluationService()`).
`Feature3CompositionRoot` was **not** modified (the lifecycle composes these directly alongside
the existing insight composition; the approved facade creation path is untouched).

**Tests (created):** `advisor/goal/GoalManagementVerificationTest.java` (7 tests),
`advisor/action/ActionPlanVerificationTest.java` (11 tests).

## 6. WP08-05A/B/C/D implementation results

- **05A:** legacy test root eliminated; byte-identical migration; clean discovery; test-count
  equality verified.
- **05B (GM-01..05):** `GoalFileStore` — `#F3_GOALS|schemaVersion=1`, GOAL + append-only
  PROGRESS + **STATE transition-history records**; dual lock + `force(true)`; header validated
  on every open; fail-closed on malformed records. `GoalManagementService` — create/retrieve/
  transition/progress via the model's own validated APIs; SAVINGS one-to-one linked-target
  rule; null-vs-zero semantics preserved (GM-03/04). `F1SavingsTargetAdapter` — Level-1
  unavailable (returns null / not-linked; never simulates availability).
- **05C (AP-01..07):** `ActionPlanFileStore` — `#F3_ACTION_PLANS|schemaVersion=1`, IDENTITY
  (family+period) / REQUEST (all 8 fields) / RESPONSE (all 4 fields) records; registry state
  fully reconstructable after restart (F-01). `ActionPlanPersistenceAdapter` — restart
  restoration (completed responses re-registered for verbatim replay; crash-window attempts
  restored as in-flight/UNRESOLVED, never re-dispatched — F-02); `recordDispatchAttempt`
  persists PENDING **before** dispatch; identity key `(InsightFamilyID, assessmentPeriod)`
  used consistently in persistence, active-key reconstruction, and suppression (F-05).
  `TriggerPolicyEvaluator` — CR11-A (InsightRecord-only input), CR11-E allowlist with FGI
  permanently excluded, CR11-I dismissed/resolved never regenerate, **R-01 mappings empty ⇒
  automatic generation disabled for every category**. `ActionPlanTriggerIntegration` —
  Draft-only creation (CR11-B) after the evaluation outcome; no query/AI path. Ports
  F1/F2ActionExecutorPort keep owner execution behind boundaries (AP-03; doubles only).
- **05D:** full regression below.

**Defects found and fixed during implementation (self-caught by the new tests):**
1. Header loss on full-file rewrite in both stores (recreated on every persist).
2. GOAL decode column misalignment for `targetAmount`.
3. Null progress note round-trip canonicalised to the model's own `""` form (test corrected
   to assert the model's actual canonical behaviour).
4. Action REQUEST/RESPONSE records keyed by family alone were ambiguous when one family had
   two periods — identity association now uses family+period (F-05 consistency).
5. Reflection-based lifecycle reconstruction replaced with persisted STATE transition
   history replayed through the model's validated `transitionTo` (F-04 condition satisfied
   honestly: the transition history IS persisted).
6. UNKNOWN responses restore into the unresolved state (PENDING *or* UNKNOWN).

## 7. Test results (all actually executed)

| Run | Result |
|---|---|
| Foundation baseline (post-migration) | 1039 tests, 0 F/0 E/0 S, BUILD SUCCESS |
| `Wp08FullLifecycleTest` (canonical root) | 8/8 pass |
| Composition/lifecycle after wiring (`Wp0904BApplicationLifecycleTest`, `Wp0702`, `Wp0703`, `G03InsightIntegrationTest`) | 52 tests, 0 F/0 E/0 S |
| `GoalManagementVerificationTest` | **7/7 pass** |
| `ActionPlanVerificationTest` | **11/11 pass** |
| **Full suite (final)** | **1057 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS** |

## 8. F-02 / F-04 / F-05 condition verification

- **F-02 (verified):** `crashWindowRestoresUnresolvedNotCompleted` proves a PENDING-before-
  dispatch attempt restores as in-flight/UNRESOLVED after restart, and a duplicate dispatch
  reservation returns `IN_FLIGHT` (no duplicate financial execution). UNKNOWN outcomes restore
  unresolved (`unknownOutcomeFieldsRoundTrip`). Resolution does **not** replay dispatch —
  the owner-side semantics remain unverified, so the UNKNOWN state persists until the owner
  resolves it (work-order condition honoured; no API invented).
- **F-04 (verified):** transition history IS persisted (STATE records) and reconstruction
  replays only recorded transitions through `GoalLifecycleState.validateTransition` —
  `lifecycleTransitionsAndTerminalRestrictionsPersisted` proves DRAFT→ACTIVE→COMPLETED
  round-trips and terminal-state refusal. No un-persisted replay is claimed.
- **F-05 (verified):** the key `(InsightFamilyID, assessmentPeriod)` is identical across PLAN
  persistence, restart reconstruction, and duplicate suppression
  (`duplicateLogicalTriggerIsSuppressedAcrossRestart`: same family different period allowed,
  same key suppressed across restart). No contradictory identity columns exist.

## 9. Remaining F1/F2 dependencies (Level 2 = PENDING DEPENDENCY)

| Dependency | Owner | Level-1 state |
|---|---|---|
| F1 Custom Saving Target API | Amzar | `F1SavingsTargetAdapter` reports unavailable (null, never zero) |
| F1 Action execution contract | Amzar | `F1ActionExecutorPort` unimplemented (no double masquerades as production) |
| F2 Action execution contract | Fawwaz | `F2ActionExecutorPort` unimplemented |
| F1/F2 production read adapters | Amzar/Fawwaz | existing approved read paths used where wired |

## 10. Level-1 and Level-2 acceptance status

- **Level 1 (F3 subsystem): ACHIEVED.** F-C1 resolved; goal persistence/service/wiring
  operational; action persistence/wiring operational; CR01-11 infrastructure integrated
  safely with generation disabled for all categories (R-01 empty); lifecycle, confirmation
  (CA-21 Option C), stale-state and idempotency rules preserved (verified through the
  existing `ActionPlanningService` logic in the new tests); ownership boundaries intact
  (adapters still provably read-only: zero file-write calls); plain arrays/counters only
  (grep-clean in all new production code); full regression green.
- **Level 2 (cross-feature production integration): PENDING DEPENDENCY** on the four
  registered contracts above. No production-integration claim is made from test doubles.

## 11. Outstanding limitations

1. Level-2 external contracts pending (owners listed above).
2. Action Plan file retention: still no approved window (consistent with WP08-04 F-C4);
   goal history is never deleted by design (spec §8.2).
3. AI conversation history / rejected-request logs unaffected; no purge changes.
4. Deferred GUI/bootstrap scope untouched.
5. `main` is 3 commits behind `origin/main`; remote integration and manual commits remain
   with Khairul.
