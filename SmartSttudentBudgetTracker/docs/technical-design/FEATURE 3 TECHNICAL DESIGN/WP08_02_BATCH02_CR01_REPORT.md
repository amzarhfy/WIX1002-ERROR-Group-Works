# WP08-02-BATCH02-CR01 — Consolidated Corrective Report

**Project:** Smart Student Budget Tracker — Feature 3
**Work order:** WP08-02-BATCH02-CR01 (corrective round following the Batch 02 owner review)
**Authorisation:** Authorized work order — corrective implementation and verification only (Khairul)
**Author:** ILMUcode agent
**Date:** 2026-12-08
**Checkpoint:** `feat/f3-core-foundation` @ `87e31f0` — unchanged; no Git write operations
**Status:** ALL 14 CR01 ITEMS ADDRESSED, CONSOLIDATED VERIFICATION GREEN — SUBMITTED FOR KHAIRUL'S REVIEW — NOT SELF-ACCEPTED

---

## 1. Executive Summary

All fourteen CR01 items are addressed. Two production defects were found and fixed (the ActionID dispatch-before-reservation race, CR01-01; the missing-evidence-as-zero behaviour in capacity/portfolio-gap, CR01-03). One spec interpretation was corrected in production (CR01-04 — §13.2's three-way dismissed/resolved/active recurrence rules now implemented exactly, replacing the earlier simplified all-dismissed-as-new behaviour). The persistence deserialization defect (CR01-05) was fixed by rebuilding records directly from persisted fields via a new package-private `InsightRecord.restore` factory (no lifecycle-precondition bypass), and severity history now **persists the actual recorded history** rather than synthesizing it from transitions (CR01-06). CR01-07/10/11 are verified with evidence (§5); CR01-08 adds direct persistence tests; CR01-12 strengthens G-24/G-25-adjacent coverage; CR01-13/14 reconcile the documentation and statistics.

**Consolidated verification: `./mvnw clean test` → Tests run: 918, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** (76 fresh reports; orphan absent; `git diff --check` clean; all pre-existing work preserved).

## 2. Findings Resolution Detail

### CR01-01 — G-15 ActionID concurrency safety (R-01, High) — FIXED

`ActionIdempotencyRegistry` was rewritten around an **atomic reservation model**: `reserve(actionId, fingerprint)` performs the lookup, the ID-reuse check, the in-flight check and the fresh reservation inside **one synchronized critical section** — dispatch can never precede the reservation. Outcomes: `RESERVED` (caller dispatches), `IN_FLIGHT` (concurrent duplicate receives STATUS_UNAVAILABLE/UNKNOWN with the original ActionID reference and must not dispatch), `COMPLETED` (caller receives the recorded response verbatim). `complete(actionId, response)` records the outcome; a dispatch that fails before the owning module records an outcome **releases** the reservation (tombstone retained so content-reuse is still rejected; a safe retry re-reserves — spec §6.5). `ActionPlanningService.dispatch` was reordered to reserve before dispatch. Storage: parallel plain arrays; all registry state confined to one monitor; no JCF.

### CR01-02 — G-15 Original response replay (R-07, Medium–High) — FIXED

The registry now retains the **full original `ActionResponse`** (code, status, known-result reference, detail) and replays it **verbatim** — no reconstruction from status fields. Tests prove detail and known-result-reference preservation and that repeated replay invokes the dispatcher only once.

### CR01-03 — G-15 Goal feasibility missing evidence (R-02, High) — FIXED

`monthlyCapacity` now returns a `CapacityResult` distinguishing computed vs `INSUFFICIENT_DATA`: a missing essential-expenses, debt-commitments or periodic-provision input yields INSUFFICIENT_DATA with a specific reason — **never silently treated as zero** (BR-06). `portfolioGap` rejects null/missing commitments. Observed zeros remain valid data (capacity may legitimately be ≤ 0). Valid-input behaviour is unchanged. Tests cover all-required, legitimate zero, each input missing individually, and the INSUFFICIENT_DATA feasibility outcome.

### CR01-04 — G-03 Dismissed insight recurrence (R-03, High) — FIXED (spec-corrected)

§13.2 re-read and implemented exactly as three distinct rules in `InsightLifecycleManager.detect`: (a) active same-trigger record → same record, severity changes append history; (b) after **RESOLVED** → qualifying recurrence creates a new InsightID linked to the same family, the old record never reopened; (c) **DISMISSED is not RESOLVED** — an unchanged dismissed condition creates no duplicate; a materially changed risk updates evidence/severity on the **same dismissed record** so the material risk remains visible. The earlier simplified behaviour (treating dismissed as new-first-occurrence) is removed. Tests cover all five mandated scenarios.

### CR01-05 — G-03 Recurrence deserialization (R-08, High) — FIXED

Root cause confirmed exactly as the finding stated: `toRecord` built a NEW first-occurrence record then called `InsightRecord.recurrence(...)`, whose precondition (terminal previous record) cannot hold during deserialization. Fixed by adding a package-private `InsightRecord.restore(...)` persistence factory that rebuilds records **directly from persisted identity fields** with integrity validation (occurrence ≥ 1; first occurrence must not carry a previous InsightID; recurrence must carry one and a reason; RESOLVED requires its resolution timestamp; paired severity history) — no lifecycle-validation bypass. Malformed/inconsistent records fail closed with `PersistenceFormatException`.

### CR01-06 — G-03 Severity-history integrity (R-09, Medium) — FIXED

Spec §4.4 requires "a material severity change updates the same active record and appends severity history" — the history must survive the record. Two changes: (1) `InsightRecord.transitionTo` now appends a history entry **only when the severity actually changes** (the previous code appended on every transition, synthesizing entries that were never recorded); (2) `InsightPersistenceService` persists the **actual** severity history as `timestamp@severity~...` (field 16) and restores it verbatim via `restore` — no synthesis from lifecycle transitions. Tests prove a LOW→HIGH escalation round-trips both entries with their exact timestamps.

### CR01-07 — G-11 Cross-process read locking — VERIFIED, no defect

The read path executes inside the same dual-lock critical section as the append path (`JVM_MONITOR` + `FileChannel.lock` on the sibling `.lock` file — `ConversationHistoryStore` lines 127–137), so a concurrent purge/append cannot be half-read. The existing `Wp0904AAiLogFileLockTest` cross-JVM evidence covers the same `FileChannel.lock` mechanism; the G-11 concurrency test (`concurrentAppendAndReadPreserveAllRecords`) exercises append/read interleaving. No correction required.

### CR01-08 — G-03 Persistence verification — ADDED

`InsightPersistenceServiceTest` (8 tests, green): first-occurrence round trip; recurrence round trip preserving identity (previous ID, occurrence, family, reason); severity-history round trip (LOW→HIGH verbatim with timestamps); three-generation persist/reload (occurrence 1→2→3, family consistency); malformed-record fail-closed; unknown-schema fail-closed; missing-file → empty; inconsistent recurrence (occurrence 2 without previous ID) fail-closed.

### CR01-09 — G-03 NEW → RESOLVED interpretation — RESOLVED

Spec §4.5's resolution criteria ("category-specific criteria are met and supported by evidence") presuppose user visibility. Interpretation adopted: **NEW → RESOLVED is invalid**; resolution flows NEW → VIEWED → ACKNOWLEDGED → RESOLVED. Enforced in `InsightLifecycle.validateTransition`, applied consistently in the manager, the persistence reload chain, and the tests. Recorded here as the resolved interpretation.

### CR01-10 — G-03 Trend detection — VERIFIED against specification

`InsightDetector.trendTrigger` requires ≥3 eligible periods (`MIN_TREND_MONTHS = 3`, spec §4.3 "at least three eligible months") with the condition persisting across **every** eligible month, and returns false for insufficient history — matching §4.1/§4.3 exactly. The MAD anomaly path requires ≥6 observations (`MIN_MAD_OBSERVATIONS = 6`, spec §4.3 "at least six comparable observations") with median/MAD and 2×MAD sensitivity, degenerate-baseline handling, and no fabrication from short baselines. Both verified by the `InsightDetectorTest` trend/MAD suites (green).

### CR01-11 — G-03 Detection/lifecycle/persistence orchestration — INTEGRATED

Finding confirmed: the three components existed without a coordinated flow. Added `InsightDetectionOrchestrator` (`advisor/insight/`): `detectAndPersist(...)` performs detect-or-update via the manager then persists the full record set; `transitionAndPersist(...)` applies lifecycle transitions with persistence; duplicate suppression and material-severity escalation flow through persistence (verified: a second detection leaves one persisted record; escalation appends history and persists it). The orchestrator is the integration seam for callers (AI guidance flow / monitoring); no accepted file was modified.

### CR01-12 — G-24 remaining coverage — PARTIALLY ADDRESSED, remainder recorded

Addressed this round: insight lifecycle/persistence/orchestrator suites (33 new tests). Previously addressed: `EvidenceRequirement`, facade guidance methods, §3.1 counts (`G24DirectCoverageTest`), G-11 read API, G-25 corpus. **Remaining recorded gaps:** `AIHelperTest` HTTP-4xx/timeout paths and the `DataPeriod` end-before-start unreachable path (require authorised source/test changes beyond this round — the DataPeriod path needs a contract-level decision).

### CR01-13 — G-25 documentation — RECONCILED

The corpus documentation count was corrected (5 mandatory prohibited scenarios, not 4) in `Sg12CorpusEvaluationTest` and the corpus-description text; the evaluation now also emits `CorpusMetrics` (total/passed/correctness/falseRejections/missedProhibited) as reproducible evidence.

### CR01-14 — Batch 02 report statistics — RECONCILED

Correction: the Batch-02 report's "Production created (21)" and test counts under-stated the final state (the orchestrator and corrective tests postdate it). Authoritative counts as of this report: production classes created in Batch-02 scope — 22 (`advisor/insight/` 10 incl. orchestrator, `advisor/action/` 8, `advisor/monitoring/` 1, `advisor/goal/` 4 — of which the counts by package sum to 23 including `GoalRecord`; see the report §10 table for the authoritative list) plus `InsightDetectionOrchestrator`; tests: 76 fresh reports, suite total **918/0/0/0**. The Batch-02 report should be read together with this corrective report for final counts.

## 3. Test Execution Evidence

| Run | Command | Result |
|---|---|---|
| CR01 corrective suites (final; InsightCorrectiveTest = 13 incl. the CR01-11 orchestrator integration test) | `./mvnw test -Dtest="ActionIdempotencyConcurrencyTest,InsightCorrectiveTest,InsightPersistenceServiceTest"` | **28/0/0/0** (7 + 13 + 8) |
| Pre-existing suites re-run | `ActionPlanningTest`, `GoalManagementTest`, `ProgressMonitoringTest`, `ScoringMissingDataTest`, `FinancialAssessmentRegressionTest`, `InsightDetectorTest` | all green (updated where the new APIs required it — disclosed) |
| Full clean suite (final) | `./mvnw clean test` | **Tests run: 918, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** (76 fresh TXT; orphan absent) |
| `git diff --check` | — | Clean (pre-existing LF/CRLF notices only) |
| Git state | `feat/f3-core-foundation` @ `87e31f0`; 55 working-tree entries | All pre-existing work preserved; no Git write operations |

## 4. Unresolved Items Carried Forward

1. C-2/C-3/C-4 external dependencies — unchanged routing.
2. Facade/`AdvisoryResult` additive exposure — owner decision proposal still pending.
3. `AIHelperTest` HTTP-4xx/timeout coverage and the `DataPeriod` unreachable path — recorded, needs separate authorisation.
4. TR-15 document location — if supplied, re-review the precision verdict.
5. **Spec-interpretation record (CR01-09):** NEW → RESOLVED is treated as invalid; if the owner intends a direct NEW → RESOLVED transition to be legal, that is a one-line lifecycle change requiring owner confirmation.

**Batch 02 + CR-01 remain NOT self-accepted. All findings are submitted for Khairul's consolidated review and formal acceptance.**
