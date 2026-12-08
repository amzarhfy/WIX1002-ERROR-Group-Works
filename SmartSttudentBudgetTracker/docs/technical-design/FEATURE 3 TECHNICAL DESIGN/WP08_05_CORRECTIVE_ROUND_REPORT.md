# WP08-05 — Consolidated Corrective Round Report

**Owner:** Khairul · **Date:** 2026-12-09 · **Branch:** `feat/f3-core-foundation`
**Scope:** corrective round F-01…F-04 per the consolidated corrective work order
**Mode:** implementation + regression verification; no commits/pushes (manual commits remain
with Khairul)

---

## 1. Working-tree protection and pre-work gate

- Branch verified `feat/f3-core-foundation`; recounted **117 uncommitted paths** at round
  start (the pre-existing authorised baseline plus the WP08-05 files). The
  `AssessmentTransactionCoordinator`/`Wp04TransactionCoordinatorTest` diffs and the
  `IdCounterRepository` diff observed mid-round are **pre-existing authorised work** (C-4/C6
  batches), preserved untouched. No reset/clean/stash/discard/branch switch; no Git history
  changes. `git diff --check`: exit 0.

## 2. Files modified/created (this round)

| File | Change |
|---|---|
| `advisor/goal/GoalFileStore.java` | F-01: GOAL/STATE/PROGRESS schema; STATE records now carry the ACTUAL transition history; `loadTransitionHistory(goalId)`; replay through the model's validated `transitionTo`; fail-closed on invalid transitions; removed the synthetic `statePathFromDraft` inference and the reflection approach |
| `advisor/goal/GoalManagementService.java` | F-01/F-03: per-goal `transitionHistory` recorded at each accepted transition; `getTransitionHistory`; F-03 rollback on all mutation paths (create/transition/progress) |
| `advisor/goal/F1SavingsTargetAdapter.java` | `isLinked` implemented (false until contract) |
| `advisor/action/ActionPlanFileStore.java` | F-04: `Snapshot.responseHistory` (all dispatch attempts, append-only); every RESPONSE record persisted in attempt order across rewrites; latest-response unresolved semantics retained |
| `advisor/action/ActionPlanPersistenceAdapter.java` | F-03: rollback on all three mutation paths; F-04: attempts appended to history; restore rebuilds registry + active-key set |
| `advisor/action/ActionPlanTriggerIntegration.java` | made non-final (spy subclassing); logic unchanged |
| `advisor/application/AdvisoryFacade.java` | F-02: additive final `actionPlanTriggerHook` field; hook invoked in the full-assessment flow after insight evaluation returns; failures surfaced (never swallowed); hook may be null (flow unchanged) |
| `advisor/application/Feature3CompositionRoot.java` | F-02: 4-arg `createFacade(f1Services, f2Adapter, publicationPort, triggerIntegration)`; null port = fail-closed unconfigured publication (O-3 gate stays in `publishAssessment`) |
| `advisor/application/Feature3ApplicationLifecycle.java` | F-02: goal/action/trigger composed before the facade; facade factory receives the O-3 port + CR01-11 hook through the shared composition seam; `start(f1, f2, triggerIntegration)` test-observation overload; RUNNING-gated accessors preserved |
| `Wp08ReadinessAndNcfLifecycleTest.java` | date-rollover fixture fix (see §7) |
| `Wp0605AdvisoryFacadeTest.java` | stateless-by-construction count 3→4 (new final hook field) |
| **Created:** `Wp0805TriggerInvocationTest.java`, `GoalManagementVerificationTest.java` (extended), `ActionPlanVerificationTest.java` (extended) | corrective-round tests |

No F1/F2 source files were modified. No Java Collections introduced (grep-clean across
`advisor/goal` and `advisor/action`). No shared Goal/Action counters (F3-local UUIDs).

## 3. F-01 — Actual Goal lifecycle transition history (corrected, verified)

**Root cause:** `appendStateHistory` synthesised a path from the final state
(`statePathFromDraft`), so a real `DRAFT → CANCELLED` was persisted as
`DRAFT → ACTIVE → CANCELLED` and intermediate/repeated transitions were lost.

**Correction:** the service now records each transition the moment the model accepts it
(parallel per-goal history arrays, plain arrays + counters); the store persists exactly that
history as STATE records; restart replays only the persisted transitions through the model's
validated `transitionTo` (an invalid persisted transition fails closed). No inference, no
reflection.

**Tests (all pass):** `draftToCancelledPersistsOnlyTheActualTransition`,
`activePausedActivePreservesBothTransitions` (both transitions preserved in order),
`repeatedPersistenceDoesNotDuplicateTransitions`, `corruptTransitionHistoryFailsClosed`,
plus existing lifecycle/terminal tests still green.

## 4. F-02 — Production trigger invocation (corrected, verified)

**Root cause:** the integration existed but nothing invoked it from the production flow.

**Correction:** `AdvisoryFacade.requestFullAssessment` invokes the hook immediately after
`InsightEvaluationService.evaluateFromAssessmentResult` returns — the orchestrator's
write-before-return ordering guarantees every returned `InsightRecord` is persisted (point 2
confirmed from `InsightDetectionOrchestrator.detectAndPersist`). The hook accepts
`InsightRecord[]` only (no query/AI path); failures surface through the insightFailure
disclosure channel without invalidating the assessment. The lifecycle composes goal/action/
trigger **before** the facade and passes the integration through the composition root's
seam; the empty-Insight case is handled safely (hook applies over an empty array and returns
skip reasons). R-01 generation remains **disabled for every category** — the spy run confirms
zero Drafts.

**Tests (all pass):** `Wp0805TriggerInvocationTest.fullAssessmentFlowInvokesTriggerAfterPersistedInsightEvaluation`
(spy invoked exactly once by the production flow, payload = evaluation's persisted
InsightRecords, zero plans generated), `.emptyInsightResultIsHandledSafelyAndTriggerFailureSurfaced`
(simulated failure surfaced, assessment intact), plus `ActionPlanVerificationTest` policy
tests (allowlisted categories non-operational, FGI excluded, dismissed/resolved never
regenerate, query/AI text structurally unreachable).

## 5. F-03 — In-memory consistency after persistence failure (corrected, verified)

**Root cause:** `GoalManagementService.persist()` (and the Action adapter's three mutation
paths) updated in-memory state before the durable write.

**Correction:** minimal rollback — the pre-mutation in-memory snapshot is restored and the
exception rethrown on any persistence failure (goal create/transition/progress; action
registerDraft/recordDispatchAttempt/recordOutcome). No transactional claims beyond the file
mechanism; fail-closed preserved.

**Tests (all pass):** `persistenceFailureDoesNotExposeUncommittedPlanState` (failed append
rolled back, plan not visible, subsequent operations deterministic),
`goalAndActionPathsStayDeterministicAfterFailedWrite`; the F-01 rollback paths are covered by
the transition tests; existing successful-persistence and restart tests remain green.

## 6. F-04 — RESPONSE history contract (corrected, verified)

**Contract determination:** the approved WP08-05 package (§4) specifies "one RESPONSE record
per dispatch attempt (append-only execution history)" — historical retention is the approved
requirement; the implementation's latest-only write was the defect.

**Correction:** `Snapshot.responseHistory` retains every dispatch attempt across rewrites and
restart; the latest response still drives the F-02 unresolved semantics (an earlier UNKNOWN
resolved by a later SUCCESS is not unresolved).

**Tests (all pass):** `multipleDispatchAttemptsRetainFullResponseHistory` (UNKNOWN then
SUCCESS retained in order; restart resolves correctly), plus the existing PENDING/UNKNOWN
crash-window and identity-key tests (`crashWindowRestoresUnresolvedNotCompleted`,
`duplicateLogicalTriggerIsSuppressedAcrossRestart`, `actionRequestAndResponseRoundTripSurvivesRestart`).

## 7. Additional defect found and fixed during verification

`Wp08ReadinessAndNcfLifecycleTest.fullAssessmentFlowPassesAssemblerNcfToInsightEvaluation`
began failing (NCF length 0) after the calendar rollover to 2026-12-09: the fixture opened
the account with the real system clock (boundary = today) but anchored its transactions to a
hard-coded 2026-12-08, which fell **before** the boundary, making the month summary MISSING.
Root cause was **date-rollover fragility in the test fixture, not a production defect** —
production behaved correctly (pre-boundary rows excluded). Fix: the fixture anchors its
transactions to the actual opening-balance start date. All 8 tests in the suite pass.

## 8. Test execution (all actually executed)

| Run | Result |
|---|---|
| `GoalManagementVerificationTest` | **11/11 pass** (7 prior + 4 new) |
| `ActionPlanVerificationTest` | **14/14 pass** (11 prior + 3 new) |
| `Wp0805TriggerInvocationTest` (new) | **2/2 pass** |
| Composition/publication regression (`Wp0904B`, `G19NonSnapshot`, `G19PostScoring`, `O3AdvisoryFacade`, `Wp0702`, `Wp0703`, `G03InsightIntegration`, `Wp08FullLifecycleTest`) | all green (incl. 60-test and 84-test combined runs during the round) |
| **Full suite (final)** | **1066 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS** |
| `git diff --check` | exit 0 |

## 9. Confirmation statements

- **Production trigger invocation:** verified by the spy test through the production
  lifecycle→composition→facade flow; **R-01 generation gate confirmed disabled** (zero Action
  Plans under empty mappings).
- **Persistence-failure behaviour:** verified — failed writes roll back in-memory state on
  both Goal and Action paths; no uncommitted mutation visible as persisted.
- **RESPONSE history semantics:** append-only per-attempt retention implemented per the
  approved package; documentation and implementation now agree.
- **Constraints:** no F1/F2 modifications; no Java Collections in new/modified production
  code; no shared counters; TXT/codec/locking/force(true) conventions preserved; fail-closed
  startup preserved; CR11-A–K, confirmation gate and stale-state revalidation preserved;
  GUI/bootstrap scope untouched; **Level 2 remains PENDING DEPENDENCY**.

## 10. Remaining limitations

1. Level-2 F1/F2 contracts still pending (Amzar ×2, Fawwaz, production read adapters).
2. Action Plan file retention window still needs an owner decision (WP08-04 F-C4).
3. `origin/main` integration and manual commits remain with Khairul.
