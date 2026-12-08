# WP08-02-COMBINED-01 — Combined Implementation Report
## G-03 Remaining Integration & G-19 Assessment Persistence

**Project:** Smart Student Budget Tracker — Feature 3 (Backend only)
**Work order:** WP08-02-COMBINED-01 (Authorised for implementation)
**Submitted by:** Feature 3 backend implementation agent
**Submitted to:** Khairul — Feature 3 Owner / Backend & Integration Lead
**Date:** 2026-12-08
**Branch:** `feat/f3-g03-insight-integration` @ `87e31f0` (verified before and after; no commit/push/merge/rebase performed)
**Status of this document:** SUBMITTED FOR OWNER REVIEW — nothing herein is self-accepted.

---

## 1. Executive Summary

Both workstreams were advanced within the authorised scope and the strict constraints:

| Workstream | Deliverable | Disposition |
|---|---|---|
| G03-A1 Assessment-result integration | `InsightEvaluationService.evaluateFromAssessmentResult(...)` + lifecycle wiring | **IMPLEMENTED AND VERIFIED** |
| G03-A2 Lifecycle manager verification | Full-chain test through `InsightDetectionOrchestrator` → `InsightLifecycleManager` → `InsightPersistenceService` | **IMPLEMENTED AND VERIFIED** |
| G03-A3 FSI monthly evidence source | No production F1 monthly NCF aggregation exists; caller-supplied observations remain explicitly identified as externally supplied | **NOT IMPLEMENTED — EXTERNAL DEPENDENCY PRECISELY DOCUMENTED** |
| G-19(b) Post-scoring publication | `AssessmentPersistenceStartupService.publishAssessment(...)` boundary + validation + C-4 fail-closed gate | **IMPLEMENTED AND VERIFIED (boundary); full end-to-end write verified only in the C-4-resolved test variant** |
| G-19(c) Snapshot capture & status wiring | Snapshot identity allocation blocked by C-4; status-update transaction path remains covered by accepted WP04 tests | **BLOCKED BY EXTERNAL DEPENDENCY (C-4)** |
| Cross-workstream isolation | 2 dedicated isolation tests | **IMPLEMENTED AND VERIFIED** |

**Verification result (fresh, this session):** `./mvnw test` after a forced `target/` clear (OneDrive lock workaround — see §7):
**Tests run: 946, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS.**
82 surefire report sets under `target/surefire-reports/`. `git diff --check`: **clean (exit 0)**; only line-ending notices, no whitespace errors.

---

## 2. Source Change Inventory

Production (all changes additive or corrective within authorised scope; no accepted contract changed):

1. `advisor/application/InsightEvaluationService.java`
   - G03-A1: new public `evaluateFromAssessmentResult(FinancialAssessmentResult, AssessmentInput, DataPeriod, Instant, String insightId, BigDecimal[] monthlyNetCashFlow)` extracting validated `MetricResult`s (BUR, ESC) from a genuine engine result via private `metricOf(...)` and running the BPI/SPI metric paths plus DPPI (input debt slots) and FSI (caller-supplied NCF array). Plain-array accumulation throughout (no JCF).
   - G03-A1 corrective: `evaluateSavingsProgressThresholdFromMetric` now evaluates the **low-side** 1-month ESC crossing directly. Root cause: the accepted `InsightDetector.thresholdTrigger(value, boundary, crossed)` contract requires `value > boundary` (high-side only, per `InsightDetectorTest.thresholdTriggerRequiresValueAboveBoundary`), so the SPI low-coverage direction could never fire through it. **Owner decision required (see §6 O-1):** the same limitation exists in the accepted input-based `evaluateSavingsProgressThreshold`, which was left untouched because it is accepted Batch-02 work.
2. `advisor/storage/repository/AssessmentTransactionCoordinator.java`
   - No functional change this work order beyond the previously accepted recovery-only constructor; `createAssessment` retains its C-4 fail-closed guard verbatim.
3. `advisor/application/AssessmentPersistenceStartupService.java`
   - G-19(b): new public `publishAssessment(FinancialAssessmentResult, AssessmentSnapshot candidate, String purpose)`:
     - Rejects null result/candidate (`IllegalArgumentException`).
     - Rejects a result whose overall `FhsStatus` is `NOT_PRODUCED` or null — failed/incomplete assessments are never published as successful snapshots.
     - Requires completed startup recovery (`StateIntegrityException` otherwise).
     - Delegates under the service's `persistenceLock` to `AssessmentTransactionCoordinator.createAssessment(...)` — which allocates `F3_ASSESSMENT`/`F3_SNAPSHOT` via the shared `IdCounterManager` (C-4) and **fails closed with `IllegalStateException` ("blocked pending C-4 shared ID counter contract")** while no `IdCounterManager` is wired. No WAL PREPARED record is written before the gate, so a blocked publication leaves zero partial state.
   - Previously added package-private `getCoordinator()` retained for the readiness seam.
4. `advisor/application/Feature3ApplicationLifecycle.java` — unchanged this work order (already carries the additive `InsightEvaluationService` wiring created at RUNNING composition and cleared at SHUTDOWN).

Test additions (all new files unless noted):

| Test file | Tests | Covers |
|---|---|---|
| `advisor/insight/G03AssessmentResultIntegrationTest.java` | 4 | G03-A1 (real engine result drives BPI/SPI), spec-formula check (BUR 160% → 0; ESC 0.6 → 10), FSI skip reason disclosure, G03-A2 full chain detect → manager.transition → persist → reload |
| `advisor/application/G19PostScoringPublicationTest.java` | 4 | Incomplete-result rejection, recovery-gating, C-4 fail-closed gate with zero side effects, full successful publication + reload in the C-4-resolved variant |
| `advisor/application/CrossWorkstreamIsolationTest.java` | 2 | Insight failure does not corrupt a valid assessment; assessment persistence failure not hidden by successful insight evaluation |

No Feature 1 or Feature 2 source or contract was touched. No accepted scoring rules, trigger thresholds, DPPI evidence rules, duplicate/lifecycle policies, TXT schemas, or `AIHelper` contract were modified.

---

## 3. Workstream A — G-03 Disposition per Gap

### G03-A1 — FinancialAssessmentResult Integration — IMPLEMENTED AND VERIFIED
- Inspection confirmed the G-02 engine (`FinancialAssessmentEngine.assess(...)`) produces a genuine `FinancialAssessmentResult` from a validated `AssessmentInput` + `SupplementalEvidence`, and that this result carries per-indicator `MetricResult`s reachable by the insight evaluator.
- `evaluateFromAssessmentResult` consumes that result directly; no fabricated results, no conversational/AI content, no F1/F2 modification.
- Proof test: `realAssessmentResultDrivesBpiAndSpiInsightDetection` runs the production engine on a fixture (BUR 160%, ESC 0.6 months) and asserts a BPI insight and an SPI insight are generated from the result's own metrics. Verified engine outputs asserted against actual behaviour: overall FHS ASSESSED, BUDGET domain PROVISIONAL (BOF excluded at 3 eligible category-months, spec §3.2 C).

### G03-A2 — Lifecycle Manager Verification — IMPLEMENTED AND VERIFIED
- `lifecycleChainPersistsDetectionAndManagerTransition` exercises `InsightEvaluationService → InsightDetectionOrchestrator → InsightLifecycleManager → InsightPersistenceService`: detection persists a NEW record; transition is executed via `orchestrator.transitionAndPersist(...)` (which calls `InsightLifecycleManager.transition`, **not** `InsightRecord.transitionTo` directly); the VIEWED state survives `loadAll()` reload.
- The pre-existing `G03InsightIntegrationTest.lifecycleTransitionAndPersistenceWorkThroughIntegratedFlow` retains its manual `transitionTo` usage unchanged (accepted Batch-02 behaviour); the new test supersedes it as the G03-A2 proof.

### G03-A3 — FSI Monthly Evidence Source — NOT IMPLEMENTED (dependency documented)
- Inspection confirmed **no production F1 monthly NCF aggregation exists** in the repository that could safely feed `evaluateFinancialStabilityTrend`.
- Per the work order: no monthly NCF observations were fabricated; F1 was not modified; the caller-supplied `BigDecimal[] monthlyNetCashFlow` parameter remains and every record/skip reason produced from it is labelled **"assessment-result metric / externally supplied"** evidence, never "verified production F1 aggregation".
- Smallest required future integration step: an F1-side (or F3 adapter-side, with owner approval) monthly Net Cash Flow aggregator over the validated transaction history, exposing per-month NCF for ≥ 3 eligible comparable months, wired into the `evaluateFromAssessmentResult` / `evaluateAll` monthly-NCF parameter through the existing validated evidence boundary.

### G-03 Completion Conditions — status
1. Assessment-result integration implemented and tested — **met**.
2. Lifecycle-manager transition + persistence through the integrated chain — **met**.
3. FSI sourcing — **external dependency precisely documented** (above).
4. Existing BPI/SPI/DPPI/FSI trigger behaviour intact — **met** (full suite green; the only behavioural change is inside the *new* metric-path method, justified in §6 O-1).
5. Focused tests + full suite pass — **met** (946/946).

---

## 4. Workstream B — G-19 Dispositions (reported separately)

### G-19(b) — Post-Scoring Publication — IMPLEMENTED AND VERIFIED (boundary); full write path verified in C-4-resolved test variant
- Production wiring: `AssessmentPersistenceStartupService.publishAssessment(...)` is the single post-scoring publication boundary. Publication occurs only after a completed assessment (produced overall FHS) and completed startup recovery; the coordinator drives the full PREPARED → COMMITTED → destination-persist → COMPLETED → publish WAL transaction.
- Failure handling: incomplete/failed assessments are rejected before any write; persistence failures after COMMITTED surface as `IllegalStateException` and must complete through recovery (never silently aborted, per I-6); a degraded journal refuses mutations (`StateIntegrityException`).
- Duplicate publication / identity: IDs are allocated inside the coordinator per transaction; the existing WP04 accepted tests cover uniqueness and 1:1 pairing; `updateSnapshotSourceStatus` remains the only status-mutation path.
- Tests (`G19PostScoringPublicationTest`, all green):
  - `publicationRejectsIncompleteAssessment` — NOT_PRODUCED FHS rejected, zero writes.
  - `publicationRequiresStartupRecoveryFirst` — `StateIntegrityException` before recovery.
  - `publicationFailsClosedWhenC4Unresolved` — `IllegalStateException` disclosing the C-4 gate verbatim; **no destination files created, published count stays 0**.
  - `successfulPublicationPersistsAndReloadsWhenIdManagerWired` — with a **test-supplied** `IdCounterManager` (registered `F3_ASSESSMENT`/`F3SNP` counters, mirroring the accepted WP04 test fixture style), the full publication persists `F3ASM-*`/`F3SNP-*`, and a fresh `AssessmentPersistenceStartupService` over the same files reloads the record by AssessmentID with a matching SnapshotID, ASSESSED FHS, and a 1:1 paired published snapshot.
- **Important honesty note:** production wiring of an `IdCounterManager` into the coordinator is NOT done (C-4). In production today the boundary fails closed. The successful-write behaviour is verified through the test-only wiring, which does not modify any accepted contract and touches only test-scoped temp files.

### G-19(c) — Snapshot Capture and Status Wiring — BLOCKED BY EXTERNAL DEPENDENCY (C-4)
- Snapshot **identity allocation** is the blocked core: `createAssessment` requires `IdCounterManager.nextId("F3_ASSESSMENT")` and `nextId("F3_SNAPSHOT")`; without C-4 there is no approved snapshot identity policy, so snapshot capture cannot be claimed complete.
- What IS implemented and verified for G-19(c): the snapshot **status-update transaction** path (`updateSnapshotSourceStatus`) remains fully covered by the accepted WP04 coordinator tests (D-6 transition legality, stale-state rejection, aggregate recomputation, WAL lifecycle, in-place replacement, recovery replay) — unchanged.
- Not implemented (blocked): wiring a production `IdCounterManager` into the startup service's coordinator, and any production snapshot-capture caller (facade/composition-root wiring is additionally blocked by the owner-contract extension decision documented in `G-19_IMPLEMENTATION_REPORT.md`).

### C-4 Dependency Status and Evidence
- **Status: UNRESOLVED** (as of this submission). Evidence:
  - `AssessmentTransactionCoordinator.createAssessment` throws `IllegalStateException("Assessment and snapshot creation requires an IdCounterManager (blocked pending C-4 shared ID counter contract).")` when `idManager == null` — reproduced verbatim by `publicationFailsClosedWhenC4Unresolved`.
  - `G-19_G20_VERIFICATION_CLOSEOUT_REPORT.md` §"Outstanding" records C-4 as required before wiring `IdCounterManager` (`F3_ASSESSMENT`, `F3_SNAPSHOT`) into production, with the shared `id_counters.txt` schema/allocation-recovery protocol "PARTIALLY RESOLVED" cross-feature (Feature 1 design doc, 2026-12-02) but no F3-approved counter contract.
- **No local counter substitute was invented**, per the work order's explicit prohibition. The test variant reuses the already-accepted WP04 fixture pattern (`F3ASM`/`F3SNP`, width 6) against temp files only; this is test evidence, not a production policy.

---

## 5. Cross-Workstream Integration — Verification

1. **Insight evaluation does not publish an incomplete assessment** — structurally guaranteed: insight evaluation reads a `FinancialAssessmentResult`; publication requires a produced FHS at the `publishAssessment` boundary and never happens inside insight evaluation. Proven by `insightFailureDoesNotCorruptValidAssessment` (no assessment persistence files created by a failing insight path).
2. **Ownership boundaries respected** — insight persistence (`f3_insights.txt` chain) and assessment persistence (`f3_assessments.txt` / `f3_assessment_snapshots.txt` / journal) are entirely separate services, repositories, files and locks; no shared persistence architecture was introduced.
3. **No circular dependency** — `AssessmentPersistenceStartupService` depends on the coordinator/repositories/journal; `InsightEvaluationService` depends on the orchestrator chain; neither depends on the other.
4. **Insight failure does not corrupt a valid assessment** — proven: an insight-persistence write failure (parent path is a regular file → atomic rewrite fails) surfaces with its message while the assessment result's FHS is unchanged.
5. **Assessment persistence failure not hidden by insight success** — proven: insight evaluation succeeds while `publishAssessment` fails closed with the C-4 gate surfaced verbatim; published count stays 0.

---

## 6. Owner Decisions Required / Outstanding Limitations

| # | Item | Exact owner action |
|---|---|---|
| O-1 | `InsightDetector.thresholdTrigger` is high-side only (`value > boundary`). The **new** G03-A1 metric-path SPI method evaluates the low-side ESC < 1 crossing directly against the approved threshold (documented in-code). The **accepted** input-based `evaluateSavingsProgressThreshold` has the same limitation (an ESC below 1 month produces only a skip reason, no insight) but was left untouched as accepted Batch-02 work. | Decide whether the accepted input-based SPI path may be corrected in the same way (requires a Batch-02 corrective work order). |
| O-2 | C-4 remains unresolved; production publication fails closed. | Resolve the shared `data/id_counters.txt` contract (F3 counters `F3_ASSESSMENT`/`F3_SNAPSHOT`, schema, recovery protocol) and authorise wiring an `IdCounterManager` into `AssessmentPersistenceStartupService`. |
| O-3 | G-19(b) full end-to-end production write requires O-2 **and** the owner-approved `AdvisoryFacade`/`AdvisoryResult` contract extension documented in `G-19_IMPLEMENTATION_REPORT.md` (reflection-pinned contracts). | Authorise the facade/composition-root contract extension work order, or confirm the `publishAssessment` boundary is the approved final surface for the next stage. |
| O-4 | FSI monthly NCF production aggregation does not exist (G03-A3). | Approve the smallest integration step in §3 G03-A3 (F1-side or F3-adapter-side monthly NCF aggregation) as a future work item. |
| O-5 | `./mvnw clean test` fails only at the `maven-clean-plugin` step due to a transient OneDrive lock on `target/` (reproduced twice this session). Workaround used: PowerShell `Remove-Item -Recurse -Force target`, then `./mvnw test` — 946/946 green from a clean state. | Acknowledge the workaround as acceptable verification evidence, or run the clean build outside the OneDrive-synced path. |

---

## 7. Verification Evidence (fresh, this session)

| Check | Result |
|---|---|
| Focused: `G03AssessmentResultIntegrationTest` | 4 run, 0 failures, 0 errors, 0 skipped |
| Focused: `G19PostScoringPublicationTest` | 4 run, 0 failures, 0 errors, 0 skipped |
| Focused: `CrossWorkstreamIsolationTest` | 2 run, 0 failures, 0 errors, 0 skipped |
| Full: `./mvnw test` (after forced `target/` clear) | **946 run, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS** |
| Surefire report sets | 82 files under `target/surefire-reports/` |
| `git diff --check` | exit 0 — no whitespace errors (CRLF notices only, informational) |
| Git state | Branch `feat/f3-g03-insight-integration` @ `87e31f0` unchanged; no commit/push/merge/rebase; all authorised uncommitted work preserved |

---

## 8. Submission

This report and the working tree (source ZIP to accompany it per the work order's deliverable list) are submitted for Khairul's review. **G-03 and G-19 are NOT self-accepted.** Per the stop conditions, no GUI, PSVM, release packaging or unrelated work was begun. No Git history operations were performed.
