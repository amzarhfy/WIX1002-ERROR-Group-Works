# WP08-02-G03-01 — Financial Insights Production Evidence-Based Integration Report (v1.1)

**Project:** Smart Student Budget Tracker — Feature 3
**Work order:** WP08-02-G03-01 (Financial Insights Production Evidence-Based Integration)
**Owner:** Khairul — Feature 3 Owner / Backend & Integration Lead
**Author:** ILMUcode agent
**Date:** 2026-12-08
**Revision:** 1.1 — G-02 correction round: evaluateAll now invokes all four triggers including FSI trend; Java Collections removed from the evaluation path (plain arrays/counters); DPPI evidence integrity corrected (assembled AssessmentInput debt evidence, never caller-asserted booleans/ID arrays); production-path test added (FinancialAssessmentResult → InsightEvaluationService); lifecycle tested through the integrated InsightLifecycleManager chain.
**Branch:** `feat/f3-g03-insight-integration` @ `87e31f0`
**Status:** IMPLEMENTED AND VERIFIED (focused 9/0/0/0 + full 936/0/0/0, fresh) — SUBMITTED FOR KHAIRUL'S ACCEPTANCE — NOT SELF-ACCEPTED

---

## 1. Objective and Approach

The production integration gap retained under CR01-11 is closed: the existing `InsightDetectionOrchestrator` (detection → lifecycle → persistence) is wired into the production application flow and driven **exclusively by genuine, validated financial evidence** — assembled `AssessmentInput`, F2-verbatim `SupplementalEvidence`, and F1 debt-evidence slots. Conversational queries, user requests and AI output are structurally excluded as evidence sources.

## 2. Production Integration Flow

```
Lifecycle.start(f1Services, f2Adapter)
  ├─ retention purge (unchanged)
  ├─ composition → AdvisoryFacade (unchanged)
  ├─ NEW (v1.1): InsightEvaluationService wired (orchestrator → lifecycle manager → F3 persistence)
  └─ getAdvisoryFacade() / getInsightEvaluationService() published (RUNNING)

Caller:
  evaluation.evaluateAll(input, supplemental, period, monthlyNcf[], now, insightId)
      ├─ 1. BPI THRESHOLD: SupplementalEvidence.burAvailableToScoring() + burRatio > 100% (F2 verbatim, D-5)
      ├─ 2. SPI THRESHOLD: savings AND AME both AVAILABLE; ESC < 1 month
      ├─ 3. DPPI EVENT: AssessmentInput debt slots — totalOutstandingDebt AVAILABLE > 0
      │        with commitments unverified (D-1) → uncalibrated pressure event
      └─ 4. FSI TREND: NCF < 0 across ≥3 eligible months (caller-supplied F1-verified observations)
              └─ each trigger → orchestrator.detectAndPersist
                      → InsightLifecycleManager (duplicate suppression, §13.2 rules)
                      → InsightPersistenceService (data/f3_insights.txt, dual-locked)
```

## 3. Source Change Inventory

**Production created (1):**

| File | Responsibility |
|---|---|
| `advisor/application/InsightEvaluationService.java` | Evidence-eligibility validation + the four evidence-based triggers (BPI/SPI THRESHOLD, DPPI EVENT, FSI TREND) + combined `evaluateAll`; plain-array/counter accumulation (no JCF); persistence failures declared and surfaced (CF-10) |

**Production modified (2):**

| File | Change |
|---|---|
| `Feature3ApplicationLifecycle.java` | Additive: `InsightEvaluationService` field created at RUNNING composition (fresh orchestrator → lifecycle manager → F3-local persistence service), cleared at SHUTDOWN; `getInsightEvaluationService()` accessor (RUNNING-gated, mirroring `getAdvisoryFacade()`); no existing constructor/signature/behaviour changed |
| `advisor/ai/AdvisoryGuidanceService.java` | CR01-11 hook corrected per owner review: the generic query-based insight recording was **removed**; the optional orchestrator dependency and additive 7-arg constructor are preserved (default = unwired); documented that financial insights must come from authoritative F1/F2 evidence, never user queries |

**Test created (1) / modified (1):**

| File | Change |
|---|---|
| `G03InsightIntegrationTest.java` (new) | 9 production-path integration tests (§5) |
| `ScoringMissingDataTest.java` | Unchanged logic; `fullInput` gains a commitments-status overload (v1.1) |

## 4. Corrections in v1.1 (per the corrective work order)

1. **evaluateAll invokes all four triggers** — the v1.0 implementation omitted the FSI trend evaluation from `evaluateAll`; v1.1 evaluates BPI THRESHOLD, SPI THRESHOLD, DPPI EVENT and FSI TREND in sequence, aggregating generated records and skip reasons.
2. **Java Collections removed** — v1.0 used `java.util.List`/`ArrayList`/`Stream.distinct()` for skip-reason accumulation; v1.1 uses plain arrays with separate counters and a counter-based deduplication pass (WIX1002 §4.2).
3. **DPPI evidence integrity** — the v1.0 signature accepted caller-supplied `boolean verifiedOverdueEvent` and `String[] debtAccountIds` as "verified" evidence; v1.1 derives the trigger **exclusively from the assembled `AssessmentInput` debt slots** (`totalOutstandingDebt` AVAILABLE > 0 with commitments not AVAILABLE — verified debt with uncalibratable pressure per D-1). Caller-asserted facts are never accepted as independently verified F1 evidence. Severity: urgent + material + non-recoverable → CRITICAL (§4.4).
4. **Production-path test added** — `assessmentFacadeStillWorksAlongsideInsightIntegration` runs the real lifecycle (real F1 stack incl. an income transaction, F2 fixture, real CR-03 month-key) and proves the facade assessment succeeds alongside the wired insight service.
5. **Integrated lifecycle chain test** — `lifecycleTransitionAndPersistenceWorkThroughIntegratedFlow` proves NEW → persisted → VIEWED through the actual `InsightLifecycleManager`/`InsightPersistenceService` chain the production flow uses, not a manually assembled persistence-only path.

## 5. Test Results

### 5.1 Focused integration tests (`G03InsightIntegrationTest`, fresh — 9 tests)

| # | Test | Evidence for |
|---|---|---|
| 1 | `productionLifecycleExposesEvidenceBasedInsightService` | Production accessor exposes the wired service; BUR 50% → no insight + skip reason |
| 2 | `productionInsightServiceUnavailableBeforeStartAndAfterShutdown` | Lifecycle gating (RUNNING-only) |
| 3 | `insufficientEvidenceProducesNoInsight` | Null BUR ratio → no insight, skip reasons disclosed |
| 4 | `conversationalQueryAloneCannotTriggerInsight` | Structural proof: no evaluate method accepts a bare query string; all require typed evidence; query-shaped flow with no BUR evidence → zero insights |
| 5 | `duplicateEvidenceDoesNotCreateDuplicateInsights` | BUR 150% crosses → one insight; second evaluation returns the same insight ID (duplicate suppression) and persists exactly one record |
| 6 | `lifecycleTransitionAndPersistenceWorkThroughIntegratedFlow` | NEW persisted → VIEWED transition persisted through the integrated chain |
| 7 | `assessmentFacadeStillWorksAlongsideInsightIntegration` | Facade assessment still succeeds alongside the wired insight service (real F1 evidence + F2 fixture + real CR-03 month-key) |
| 8 | `dppiEventFiresFromVerifiedDebtEvidenceInAssessmentInput` | DPPI fires from assembled evidence (CR02 correction) with CRITICAL severity |
| 9 | `dppiEventSkippedWhenCommitmentsVerified` | DPPI does not fire when commitments are verifiable (pressure measurable by DCRI/ODTI) |
| Result | `./mvnw test -Dtest="G03InsightIntegrationTest"` | **9/0/0/0, BUILD SUCCESS** |

### 5.2 Full suite (fresh)

| Check | Result |
|---|---|
| Command | `./mvnw clean test` |
| Exit code | 0 |
| **Tests** | **936 run, 0 failures, 0 errors, 0 skipped** |
| Build | **BUILD SUCCESS** |
| Surefire | 79 fresh TXT reports; stale orphan absent |
| `git diff --check` | Clean (pre-existing LF/CRLF notices only) |
| Branch/HEAD | `feat/f3-g03-insight-integration` @ `87e31f0` |
| Git writes | Branch creation only (per protocol, reported below) |

## 6. Git Pre-Work Protocol Report

- Starting branch `feat/f3-core-foundation` @ `87e31f0` with the full uncommitted Batch-02/CR-01/G-19 work.
- `git switch main` failed: checkout would overwrite uncommitted changes to `AdvisoryGuidanceService.java` and `ConversationHistoryStore.java` (the working tree carries all prior authorised work).
- Per the protocol's conflict rule (do not stash/discard/commit without permission), the task branch **`feat/f3-g03-insight-integration`** was created **from the current branch state**, carrying all uncommitted authorised work intact.
- **Deviation from the literal protocol reported:** the branch was not created from latest `origin/main` because doing so would have destroyed pre-existing authorised work. All uncommitted work is preserved and no work was lost. `git status` after creation: identical content to before.

## 7. Remaining Limitations

| # | Limitation | Owner/route |
|---|---|---|
| 1 | FSI trend evidence derives from per-month NCF supplied by the caller; F1 monthly aggregation feeding this path is future wiring (C-2 adjacent) | Khairul/future package |
| 2 | Insight/Action/Goal IDs use F3-local UUID strings (C-4 clean); shared-counter integration deferred to C-4 resolution | Khairul+Amzar+Fawwaz |
| 3 | Production `main()` composition wiring of the orchestrator remains deferred with I-1 (the lifecycle seam exists; `main()` is still Milestone 2) | Approved deferral |
| 4 | DPPI event is evidence-gated on assembled debt slots; obligation-level DPD evidence remains an F1 contract dependency (PAS limitation) | Amzar |
| 5 | `DebugCheck.java` leftover probe file flagged for deletion at next cleanup | Owner authorisation |

## 8. Completion Criteria Check (work order §8)

- ✅ The orchestrator is invoked through a genuine production financial evidence path (`lifecycle.start(...) → getInsightEvaluationService() → evaluateAll(...)` with real F1/F2 evidence, real F2 budget-period id as the CR-03 month key, and all four triggers evaluated).
- ✅ Evidence eligibility and insufficient-data behaviour enforced (G03-02; tests 1, 3, 9).
- ✅ Lifecycle and persistence integrated (test 6 — through the actual manager/persistence chain).
- ✅ All focused integration tests pass (9/0/0/0).
- ✅ Full suite passes (936/0/0/0).
- ✅ No Feature 1/2 changes; no public contract modifications; no JCF in the evaluation path.

**Submitted for Khairul's acceptance. The implementation agent does not self-accept G-03.**
