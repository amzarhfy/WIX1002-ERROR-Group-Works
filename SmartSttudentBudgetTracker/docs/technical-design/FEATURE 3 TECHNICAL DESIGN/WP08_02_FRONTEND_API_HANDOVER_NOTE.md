# Feature 3 Backend — Frontend API Handover Note (For Nizar)

**Project:** Smart Student Budget Tracker — Feature 3 (Financial Advisor)  
**Prepared for:** Nizar (Frontend / GUI Lead)  
**Approved Scope:** `WP08-02-CORRECTION-02` (`O-1` & `O-3`) — Backend API Handover Only  
**Owner / Backend Contact:** Khairul (Feature 3 Owner / Backend & Integration Lead)  
**Date:** 8 December 2026

---

## 1. Obtaining the `RUNNING` `AdvisoryFacade`

Application/GUI code must **never** instantiate `AdvisoryFacade` directly for production runtime workflows. Obtain it exclusively from `Feature3ApplicationLifecycle` (`com.errorocc8.smartsttudentbudgettracker.advisor.application.Feature3ApplicationLifecycle`) after synchronous startup recovery completes:

1. Construct `Feature3ApplicationLifecycle lifecycle = new Feature3ApplicationLifecycle();` (uses standard `data/` paths for AI retention cleanup and assessment WAL recovery).
2. Call `Feature3ApplicationLifecycle.StartupResult startup = lifecycle.start(f1Services, f2Adapter);` **once** after Feature 1 services are initialized/loaded and the Feature 2 `F2ReadAdapter` is ready.
   - `f1Services` is `Feature3CompositionRoot.F1AdapterServices` (4 required non-null F1 services: `transactions`, `summaryService`, `accountBook`, `adjustments`; 6 optional F1 services may be `null` until wired).
3. Obtain the facade while `RUNNING`:
   - `AdvisoryFacade facade = lifecycle.getAdvisoryFacade();`
   - Calling `getAdvisoryFacade()` before `start()`, after a startup failure (`FAILED`), or after `shutdown()` (`SHUT_DOWN`) throws `IllegalStateException`.
4. On application exit, call `lifecycle.shutdown();` (idempotent; closes active AI guidance sessions and permanently disables `publishAssessment(...)` on any retained facade reference).

---

## 2. Assessment Publication API (`O-3`)

### Method Signature (`AdvisoryFacade`)

```java
public PersistedAssessmentRecord publishAssessment(
        FinancialAssessmentResult result,
        AssessmentSnapshot candidateSnapshot,
        String snapshotPurpose)
```

### Parameter Requirements & Preconditions

| Parameter / Precondition | Requirement |
|---|---|
| Lifecycle state | `Feature3ApplicationLifecycle` must be `RUNNING` (startup WAL recovery completed and `shutdown()` not yet called) and journal must not be in `DEGRADED_READ_ONLY` mode. |
| `result` (`FinancialAssessmentResult`) | Required non-null output of `FinancialAssessmentEngine.assess(input, supplemental, noApplicableActiveDebt, generatedAt)`. Its `result.getFhsStatus()` **must** be `FhsStatus.ASSESSED` or `FhsStatus.PROVISIONAL` (`FhsStatus.NOT_PRODUCED` is rejected — incomplete assessments are never persisted as snapshots). |
| `candidateSnapshot` (`AssessmentSnapshot`) | Required non-null candidate snapshot carrying the assembled `RelevantValues`, `DataPeriod`, rule version, and `SourceReference[]` provenance (placeholder snapshot/assessment IDs on the candidate are replaced by coordinator-allocated IDs during WAL preparation). |
| `snapshotPurpose` (`String`) | Required non-blank purpose string (e.g., `"POST_ASSESSMENT"`). |

### Expected Successful Return Value (Once `C-4` Is Wired)

- Returns an immutable `PersistedAssessmentRecord` (`com.errorocc8.smartsttudentbudgettracker.advisor.storage.persistence.PersistedAssessmentRecord`) providing:
  - `getAssessmentId()` — allocated `F3ASM-*` identifier
  - `getSnapshotId()` — paired 1:1 `F3SNP-*` snapshot identifier
  - `getResult()` — the persisted `FinancialAssessmentResult`
- Once published, records are also readable via `lifecycle.getPublishedAssessments()` and `lifecycle.findPublishedAssessmentById(assessmentId)` while `RUNNING`.

---

## 3. Validation, Lifecycle & Persistence Exceptions

| Exception Type | When Thrown | GUI Handling Guidance |
|---|---|---|
| `IllegalArgumentException` | `result` or `candidateSnapshot` is `null`; `result.getFhsStatus()` is `null` or `FhsStatus.NOT_PRODUCED`; or `snapshotPurpose` is blank/invalid. | Prevent publishing incomplete assessments; surface validation feedback without retrying unchanged invalid inputs. |
| `IllegalStateException` | **(1) Current `C-4` fail-closed gate** (message cites `C-4` / `IdCounterManager`); **(2)** called on a retained facade after `lifecycle.shutdown()` or on a standalone non-lifecycle facade; **(3)** post-commit destination file write failure. | Catch `IllegalStateException`: still display the computed in-memory `FinancialAssessmentResult` to the student, and show a non-crashing notice that persistent snapshot saving is currently unavailable pending shared ID counter wiring (or lifecycle shutdown). |
| `StateIntegrityException` | Startup WAL recovery has not completed, paired persistence files failed integrity verification at startup, or the WAL journal entered `DEGRADED_READ_ONLY` mode due to a torn tail. | Treat persistence as read-only / unavailable and surface the integrity disclosure message clearly. |
| `AdvisoryValidationException` | Malformed `AdvisoryRequest` (`requestAssessment`) or invalid/closed/blank AI guidance `sessionId` (`requestGuidance`, `endGuidanceSession`). | Prompt user/session flow to start a fresh guidance session or supply a valid period. |

---

## 4. Current `C-4` Fail-Closed Limitation (Important for GUI Integration)

- **Cross-feature dependency `C-4` (`data/id_counters.txt` shared counter contract for `F3_ASSESSMENT` and `F3_SNAPSHOT`) remains pending joint approval by Amzar (F1) and Fawwaz (F2).**
- Until `C-4` is approved and wired in a follow-up backend patch, calling `facade.publishAssessment(...)` on the production `RUNNING` facade **intentionally fails closed** by throwing `IllegalStateException` (`"Assessment and snapshot creation requires an IdCounterManager (blocked pending C-4 shared ID counter contract)."`), writing **zero** partial WAL, assessment history, snapshot, or counter state.
- **Recommended GUI pattern today:** Compute and render the full `FinancialAssessmentResult` in-memory immediately; if the UI invokes `facade.publishAssessment(...)` (e.g., behind a "Save Snapshot" action or post-assessment hook), catch `IllegalStateException` cleanly so the assessment view itself never crashes.

---

## 5. Existing Assessment, Scoring, Insight & AI Guidance APIs Available Now

1. **Evidence Assembly (`AdvisoryFacade`):**
   - `AdvisoryResult requestAssessment(AdvisoryRequest request)` — validates `DataPeriod` and caller-supplied month-to-F2-period-ID mapping (`Function<YearMonth, String>`), returning `AdvisoryResult` (`successful()`, `input()`, `supplemental()`, `failedStage()`, `failureReason()`, `aggregateReason()`).
2. **Deterministic Financial Scoring (`FinancialAssessmentEngine`):**
   - `FinancialAssessmentResult FinancialAssessmentEngine.assess(AssessmentInput input, SupplementalEvidence supplemental, boolean noApplicableActiveDebt, String generatedAt)` — computes all 4 domain scores (`SPENDING`, `BUDGET`, `SAVINGS`, `DEBT`), contextual indicators (`NCF`, `ABC`, `SPENDING_TREND`, `ESA`), and overall `FHS` (`ASSESSED`, `PROVISIONAL`, or `NOT_PRODUCED`).
3. **AI Advisory Guidance (`AdvisoryFacade`):**
   - `String startGuidanceSession()` — opens a new F3-owned UUID session (closing any prior active session).
   - `AdvisoryGuidanceResult requestGuidance(AdvisoryGuidanceRequest request)` — runs deterministic scope classification, consent-gated education-level framing, bounded multi-turn context, `AIHelper` transport, and transcript/rejection logging (`GuidanceOutcome`: `ANSWERED`, `OUT_OF_SCOPE_REJECTED`, `AI_UNAVAILABLE`, `AUDIT_LOG_FAILURE`).
   - `void endGuidanceSession(String sessionId)` — explicitly closes the active session.
   - `void shutdownGuidanceSessions()` — invoked automatically by `lifecycle.shutdown()`.
4. **Read-Only History & Evidence-Based Insights (`Feature3ApplicationLifecycle` while `RUNNING`):**
   - `PersistedAssessmentRecord[] getPublishedAssessments()` and `PersistedAssessmentRecord findPublishedAssessmentById(String assessmentId)` — read recovered assessment records (`RecoveryOutcome` inspectable via `getLastPersistenceRecoveryOutcome()`).
   - `InsightEvaluationService getInsightEvaluationService()` — evaluates `BPI`, `SPI` (now including corrected `O-1` low-side `ESC < 1` month parity across both input and assessment-result paths), `DPPI`, and `FSI` triggers and persists `InsightRecord`s to `data/f3_insights.txt`.

---

## 6. GUI Integration Readiness Matrix

| Capability | Status for GUI Wiring | Notes |
|---|---|---|
| `Feature3ApplicationLifecycle` startup, retention purge, WAL recovery & shutdown | **READY NOW** | Call `start(f1Services, f2Adapter)` once at startup and `shutdown()` on close. |
| `AdvisoryFacade.requestAssessment(...)` + `FinancialAssessmentEngine.assess(...)` | **READY NOW** | Full deterministic scoring, domain breakdowns, and missing-data disclosures work in-memory. |
| `AdvisoryFacade` AI guidance (`startGuidanceSession`, `requestGuidance`, `endGuidanceSession`) | **READY NOW** | Requires user's local `config/config.txt` API key for live `AIHelper` replies; degrades cleanly to `AI_UNAVAILABLE` offline. |
| `InsightEvaluationService` (`evaluateAll`, `evaluateFromAssessmentResult`) | **READY NOW** | Both input-based and metric-based SPI low-side (`ESC < 1` month) paths now behave identically (`O-1`). (`FSI` monthly NCF array remains externally supplied pending F1 monthly NCF aggregation.) |
| Read-only recovered assessment history (`lifecycle.getPublishedAssessments()`) | **READY NOW** | Returns empty array on clean first-time startup; returns recovered records when `data/f3_assessments.txt` exists. |
| `AdvisoryFacade.publishAssessment(...)` API signature & exception contract | **API READY / WRITE GATED ON `C-4`** | Method signature and types are final (`O-3`) so GUI code can compile and bind against it today; live persistent snapshot creation remains fail-closed (`IllegalStateException`) until `C-4` (`IdCounterManager`) is approved and wired. |
| Production `F1ReadAdapter` implementation for F2 (`C-2`), full F1 debt/monthly-NCF feeds (`C-3`), and `main()` bootstrap (`I-1`) | **DEFERRED / CROSS-FEATURE** | Owned outside Feature 3 backend scope (`C-2` Amzar/Fawwaz, `C-3` Amzar, `I-1` application integration milestone). |
