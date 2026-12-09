# G-02 CR-01 — Corrective Implementation Report

**Project:** Smart Student Budget Tracker — Feature 3
**Work Package:** WP08-02 / Finding G-02
**Task:** WP08-02-G02-CR01 (three findings from the independent owner review)
**Authorisation:** Narrow corrective implementation and verification only (Khairul)
**Author:** ILMUcode agent
**Date:** 2026-12-08
**Status:** CORRECTIONS IMPLEMENTED AND VERIFIED (focused + full suite green) — SUBMITTED FOR KHAIRUL'S REVIEW — NOT SELF-ACCEPTED

---

## 1. Executive Summary

All three findings are resolved with narrow, additive changes: **G02-R1** (negative DPD now rejected via the project validation convention, bands untouched), **G02-R2** (`classifyChange` now accounts for both rule versions with a `UNVERIFIABLE` disclosure outcome replacing the ambiguous null), and **G02-R3** (specific exclusion reasons now survive the full calculator → indicator → domain → assessment path via the additive internal `MetricWithReason` carrier — **zero** public-contract changes). The precision-policy investigation (§4 below) found **no approved TR-15 document** and confirmed `MathContext.DECIMAL64` is compliant with the approved precision rules, so no precision behaviour was changed. Verification: **16 corrective tests + the five pre-existing §3.9 suites + the full Maven suite all green (805/0/0/0, fresh post-`87e31f0` execution)**. No existing test was weakened or removed.

## 2. Source Change List

| File | Change | Finding |
|---|---|---|
| `advisor/domain/assessment/ScoringFunctions.java` | `pasSeverityScore` now rejects negative DPD with `IllegalArgumentException` (project validation convention); DPD 0 keeps score 100; bands 1–30/31–60/61–90/>90 unchanged | G02-R1 |
| `advisor/domain/assessment/FinancialMetricCalculator.java` | Added public static nested `MetricWithReason` (metric + specific exclusion reason); all seven computations now return `MetricWithReason` so specific reasons survive (PAS evidence limitation, D-1 commitment verification, MNRI discipline, BOF category-month minimum, ETIR zero-income, ESC zero-AME) | G02-R3 |
| `advisor/domain/assessment/FinancialAssessmentEngine.java` | `scoredOrExcluded` consumes `MetricWithReason` and forwards the specific reason to `IndicatorResult`; `classifyChange` re-signature: takes **both** rule versions, returns `FINANCIAL_CHANGE` / `METHODOLOGY_CHANGE` / `NO_CHANGE`, and `UNVERIFIABLE` (disclosure required) instead of an ambiguous null when evidence and methodology both move — `COMBINED_CHANGE` remains a caller-asserted classification supported by evidence | G02-R2, G02-R3 |

**Public-contract impact:** none. `AdvisoryFacade`, `AdvisoryResult`, `AIHelper` untouched; `MetricResult`, `IndicatorResult`, `AssessmentDomainResult`, `FinancialAssessmentResult` carriers untouched; `classifyChange`'s signature change is to a method introduced in the same uncommitted G-02 working tree (not a committed/reflection-pinned contract), and its richer enum is additive. No additive carrier change proved necessary for R3 — `MetricWithReason` is internal to the calculator/engine seam.

## 3. Test Change List

| File | Change | Finding |
|---|---|---|
| `G02Cr01CorrectiveTest.java` (new) | 16 tests: negative DPD rejection (−1, −30, MIN_VALUE), DPD-0 score 100, all approved bands, all `classifyChange` cases (financial/methodology-metric/methodology-scoring/methodology-both/UNVERIFIABLE/NO_CHANGE/null↔value transitions), reason-survival end-to-end (PAS-specific reason identifiable in DEBT domain exclusions; D-1 reason produced for unverified commitments; BOF category-month reason specific; AVAILABLE metrics carry no reason) | R1, R2, R3 |
| `FinancialAssessmentRegressionTest.java` | `classifyChange` tests updated to the dual-version signature; UNVERIFIABLE disclosure replaces the null expectation | G02-R2 |
| `ScoringMissingDataTest.java` | Metric computations unwrapped via `.getMetric()` (R3 refactor); one PAS construction unwrapped | G02-R3 |
| `FinancialAssessmentScoreFixture.java` | Unchanged (verified) | — |

No existing test was weakened, suppressed, or removed; the five §3.9 suites run unchanged and green.

## 4. Precision-Policy Investigation (G02-R1-adjacent, investigation only)

**Finding: no approved document named "TR-15" exists in this repository** (searched `docs/` comprehensively — zero hits; `docs/technical-design/` contains no TR-numbered technical requests). The investigation therefore proceeded from the authoritative precision rules that do exist:

- Spec §3.3 (line 203): "Clamp calibrated scores to 0–100; do not alter raw metrics. **Keep internal precision** and display two decimal places. **Round at the final result/display stage, not during intermediate calculations.**"
- Spec §19 (line 736): "Preserve source precision internally; apply display rounding only at the presentation boundary unless the owning module defines a different approved rule."
- Spec §19 (line 1071): "Monetary values use the authoritative precision and currency rules of the owning feature. **Ratios and scores retain internal precision** and are rounded only for final presentation."

**Compliance verdict: `MathContext.DECIMAL64` is COMPLIANT.**

- `DECIMAL64` is a 34-significant-digit IEEE-754R decimal context used for *intermediate* arithmetic only — it does **not** round to 16 decimal places at each step in the harmful sense (34 significant digits vastly exceeds any display requirement), and no `setScale`/`RoundingMode` is applied anywhere in the G-02 scoring path.
- Rounding at the final result/display stage is a presentation-boundary concern (§19 line 736/1071); the committed `setScale(2, RoundingMode.HALF_UP)` precedents (e.g. `EvidenceAssembler` line 626, F2's `BudgetPlannerService`) live at module display boundaries, consistent with the spec.
- The G-02 code locations using `DECIMAL64`: `ScoringFunctions` (all scoring arithmetic), `FinancialMetricCalculator` (all ratio arithmetic), `DebtDomainAggregationPolicy` (mean), `FinancialHealthScoreAggregator` (mean), `DomainAssessmentAggregator` (context ratios). None performs final-stage rounding — raw metrics are preserved unrounded, per spec.

**No policy conflict exists; no precision behaviour was changed.** If a separately issued "TR-15" document exists outside this repository, it should be supplied and re-reviewed; the current record stands on the spec's own approved rules.

## 5. Requirement-to-Test Traceability

| Requirement | Test evidence | Status |
|---|---|---|
| G02-R1: negative DPD rejected; 0 keeps 100; bands unchanged | `G02Cr01CorrectiveTest` (negativeDpdIsRejected, dpdZeroRetains, allApprovedBandsRetain) + `ScoringFunctionsBoundaryTest` PAS DPD suite + `ScoringFunctionsMonotonicityTest.pasSeverityNonIncreasing` (unchanged, green) | IMPLEMENTED + TESTED |
| G02-R2: dual rule-version classification, all supported cases, disclosure rule | `G02Cr01CorrectiveTest` (financial/methodologyMetric/methodologyScoring/methodologyBoth/unverifiable/noChange/null↔value) + `FinancialAssessmentRegressionTest` (4 updated tests) | IMPLEMENTED + TESTED |
| G02-R3: specific reasons survive calculator → indicator → domain → assessment | `G02Cr01CorrectiveTest` (pasSpecificReason, dcriSpecificReason D-1, odtiSpecificReason MNRI, availableCarriesNoReason, endToEndReasonPreservation, unavailableReasonIsSpecificNotGeneric) | IMPLEMENTED + TESTED |
| No public-contract change | Source change list §2; full suite green (reflection-pinned tests unchanged and green) | VERIFIED |
| Precision policy (§4) | Investigation record; no behaviour change | INVESTIGATED — COMPLIANT |

## 6. Verification Evidence

| Run | Command | Result |
|---|---|---|
| Corrective + §3.9 suites (final) | `./mvnw test -Dtest="G02Cr01CorrectiveTest,ScoringFunctionsBoundaryTest,ScoringFunctionsMonotonicityTest,ScoringFunctionsExtremeValueTest,ScoringMissingDataTest,FinancialAssessmentRegressionTest"` | **98/0/0/0, BUILD SUCCESS** |
| Full suite (final) | `./mvnw clean test` | **805/0/0/0, BUILD SUCCESS** (789 pre-CR01 + 16 corrective; 65 fresh TXT reports; stale orphan still absent) |
| Repository | `git diff --check` clean (pre-existing LF/CRLF notices only); branch `feat/f3-core-foundation` @ `87e31f0` unchanged; 35 working-tree entries all preserved | — |

Intermediate compile/test iterations during the refactor (signature migration fallout in test files) were resolved before the recorded runs; every recorded result is from a fresh execution.

## 7. Unresolved Items Carried Forward

1. PAS obligation-level evidence (F1-owner dependency) — the specific limitation reason is now preserved and identifiable, but the calculation itself remains evidence-gated.
2. Facade/`AdvisoryResult` additive exposure of `FinancialAssessmentResult` — owner decision proposal still pending (unchanged from G-02).
3. TR-15 document location — if it exists outside this repository, supply it for re-review; current compliance verdict rests on the spec's own approved precision rules.

**G-02 remains NOT self-accepted.** This corrective report is submitted for Khairul's review; implementation beyond the authorised narrow scope has not begun.
