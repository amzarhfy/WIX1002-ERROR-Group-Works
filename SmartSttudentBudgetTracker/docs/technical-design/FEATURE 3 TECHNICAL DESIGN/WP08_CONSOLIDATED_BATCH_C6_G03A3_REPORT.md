# WP08 — Consolidated Implementation Batch Report
## F1 Readiness (C-6) & Monthly NCF Lifecycle Integration (G-03-A3)

**Submitted to:** Khairul — Project Leader, Feature 3 Owner, Backend & Integration Lead
**Date:** 2026-12-08
**Status:** SUBMITTED FOR OWNER REVIEW — nothing self-accepted.

---

## 1. Files Modified

**Production (3 files):**
1. `advisor/integration/F1EvidenceAdapter.java` — C-6 1.1/1.2: readiness() restructured.
2. `advisor/application/AdvisoryFacade.java` — G-03-A3: new production seam `requestFullAssessment(...)` + `FullAssessmentOutcome` record; boundary validation refactored into a shared `validateRequest` helper (requestAssessment behaviour unchanged).
3. *(no other production files)*

**Tests (1 file):**
4. `advisor/integration/Wp08ReadinessAndNcfLifecycleTest.java` (new, 8 tests).

## 2. C-6 Changes and Test Evidence

**1.1 Exception classification:** the `readiness()` loop now catches `StateIntegrityException` **before** its superclass `IllegalStateException` (documented in-code: "the SPECIFIC handler must precede its superclass — StateIntegrityException extends IllegalStateException"). Integrity failures classify `INVALID`; ordinary not-ready `IllegalStateException` classifies `UNAVAILABLE`. To make the distinction real, the private `probe` now invokes the read **directly** instead of through `guardReady` (which converts ordinary not-ready ISEs into SIEs and would have collapsed both classifications). No integrity check weakened; retrieval paths still use `guardReady` unchanged.

**1.2 Mandatory-service coverage:** readiness probes now cover all three mandatory services — `TransactionService.getAll()`, `FinancialSummaryService.calculate(YearMonth.now(), EMPTY_TRANSACTIONS)` (existing public read-only API; the adapter already treats it as mandatory in its constructor), and `AccountBookService.getOpeningBalance()`. The optional `FinancialAdjustmentService` is **not** probed. No financial records are mutated (all probes are reads; the summary probe uses an empty transaction array).

**1.3 Focused tests (5, all green):**

| Test | Scenario → result |
|---|---|
| `allMandatoryServicesReadyYieldsReady` | full wired bundle → READY |
| `unreadySummaryServiceIsNotReady` | unready mandatory summary (via an uninitialised account-book supplier on the summary path) → **not** READY (UNAVAILABLE) |
| `unreadyTransactionServiceClassifiesUnavailable` | ordinary not-ready ISE → UNAVAILABLE |
| `optionalAdjustmentServiceAbsenceDoesNotInvalidateReadiness` | optional adjustments absent → still READY |
| `stateIntegrityFailureClassifiesInvalidNotUnavailable` | genuine `StateIntegrityException` (injected via `AccountBookService`'s public supplier constructor — the supported seam) → **INVALID**, proving specific-before-superclass handling |

## 3. G-03-A3 Lifecycle Integration and Test Evidence

**Trace result:** before this batch, no production code invoked `FinancialAssessmentEngine.assess(...)` or `InsightEvaluationService.evaluateFromAssessmentResult(...)` — the lifecycle created an `InsightEvaluationService` but nothing connected `AssemblyOutcome` to it. The missing seam was the complete assess-and-evaluate flow.

**Implementation:** `AdvisoryFacade.requestFullAssessment(AdvisoryRequest, InsightEvaluationService, Instant detectedAt, String insightId)` runs the production flow in order:
1. **Assemble** — the same `EvidenceAssembler.assemble(...)` outcome `requestAssessment` uses (no duplicate evaluation path).
2. **Score** — `FinancialAssessmentEngine.assess(input, supplemental, false, generatedAt)` (G-02 engine, Java authoritative).
3. **Gate** — a result whose overall FHS is `NOT_PRODUCED` is disclosed at the `scoring` stage and is **never** evaluated or published (failed/incomplete assessments are never treated as successful).
4. **Evaluate** — through the **exact existing** `evaluateFromAssessmentResult(result, input, period, detectedAt, insightId, monthlyNetCashFlow)` signature and argument order, passing `outcome.monthlyNetCashFlow()` — the assembler-produced, F1-computed per-month NCF arrays. No caller-supplied financial evidence enters this path.
5. **Isolate** — an insight-side failure (I/O, persistence format, or runtime) is disclosed in `insightFailure` without corrupting the scored result/input; never swallowed.

`FullAssessmentOutcome` carries `result`, `input`, `failedStage`, `failureReason`, `insightFailure`, `insightOutcome`, and the NCF arrays with their period association preserved (F1-computed values verbatim; no fabrication, no zeroing of incomplete months — the assembler emits only AVAILABLE months' values, and the FSI trigger's own eligibility/skip rules apply unchanged).

**Focused tests (3, all green):**

| Test | Verifies |
|---|---|
| `fullAssessmentFlowPassesAssemblerNcfToInsightEvaluation` | NCF reaches the outcome (1 observation, month `2026-12`, F1-computed value **1154.50** = 1200.00 income + 0 refunds − 45.50 expenses, verified verbatim); lifecycle invariants: either the incomplete assessment is disclosed at the scoring stage (by the accepted WP08-02 assembler slot decisions, ETIR/BUR/MNRI/debt slots are INSUFFICIENT/MISSING so a production assessment scores NOT_PRODUCED — insight evaluation is then skipped by design) or insights were evaluated through the existing signature |
| `emptyHistoryProducesNoFabricatedNcfAndNoInsightEvaluation` | empty history → zero NCF observations, failure disclosed, no evaluation over incomplete evidence |
| `insightFailureDoesNotCorruptTheScoredAssessment` | branch-invariant: either scoring-stage disclosure (failing service never used) or disclosed insight failure — result object intact in both branches |

## 4. Full Maven Test Results

`./mvnw test`: **Tests run: 1015, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** (up from 1007; net +8).

## 5. `git diff --check`

Clean (exit 0; no whitespace errors; only informational CRLF notices).

## 6. Remaining Blockers / Owner Actions

| # | Item |
|---|---|
| B-1 | Production assessment scoring currently yields `NOT_PRODUCED` because the accepted assembler leaves ETIR/BUR/MNRI/debt slots INSUFFICIENT/MISSING (F1 category-mapping classification, AME completeness, F2 budget-period wiring are the underlying evidence gaps — all pre-existing register items, out of this batch's scope). The lifecycle seam correctly discloses this and skips evaluation; scoring will produce FHS once those upstream evidence gaps close. |
| B-2 | Automatic (unsolicited) invocation of `requestFullAssessment` at lifecycle composition remains deferred to the composition/PSVM work package (unchanged hold point). |
| B-3 | G-17/G-18 external actions unchanged (Web Search entitlement; ILMU API key installation) — explicitly out of this batch. |

## 7. Git Branch and Working-Tree Status

Branch: `feat/f3-g03-insight-integration` @ `87e31f0` — unchanged; no commit/push/merge/rebase/reset/stash. Working tree: 104 uncommitted entries (72 pre-existing authorised + C-4 chain + WP08 batches). Branch switch to `main` remains blocked by the pre-existing authorised uncommitted work (protocol deviation reported; nothing discarded). The final diff was inspected: only the three production/test files above plus the report.

## 8. Source ZIP Location

**`C:\Users\HP\OneDrive\Desktop\DEGREE FOLDER\WIX1002 FoP\VIVAS AND PROJECTS\WP08_BATCH_ZIP\WP08_CONSOLIDATED_BATCH_SOURCE_20261208_1804.zip`** (≈1.3 MB)

Contents: `src/` (main + test), `docs/`, `pom.xml`, Maven wrapper — **excluding** `.git/`, `target/`, `data/` runtime files, and sensitive configuration. `config/` contains only `config.txt.example` (no credentials).

**Submitted for owner review. Do not self-accept.**
