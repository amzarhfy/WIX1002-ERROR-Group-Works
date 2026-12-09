# G-02 CR-02 — Precision Policy Compliance & Internal API Encapsulation — Consolidated Report

**Project:** Smart Student Budget Tracker — Feature 3
**Work Package:** WP08-02 / Finding G-02
**Task:** WP08-02-G02-CR02 (predecessor: WP08-02-G02-CR01)
**Authorisation:** Pending Khairul's issuance — executed per the issued CR-02 work order; **not self-accepted**
**Author:** ILMUcode agent
**Date:** 2026-12-08
**Status:** CORRECTIONS IMPLEMENTED AND CONSOLIDATED VERIFICATION GREEN — SUBMITTED FOR KHAIRUL'S ACCEPTANCE

---

## 1. CR-02 Implementation Summary

All three CR-02 objectives are implemented and verified:

1. **CR-02-A (precision compliance):** the G-02 arithmetic path now uses **exact `BigDecimal` arithmetic** (no `MathContext`) for every exact operation (add, subtract, multiply of finite values) and a single documented division context (`FinancialAssessmentEngine.DIVISION_CONTEXT` = `MathContext.DECIMAL128`) **only** for non-terminating ratio divisions. Zero `DECIMAL64` and zero `setScale`/`round` operations remain in the G-02 path.
2. **CR-02-B (API encapsulation):** `MetricWithReason` is now a **package-private nested carrier**; all seven pre-CR-01 public calculator methods are **restored to their original `MetricResult`-returning signatures**; the reason-carrying behaviour is delivered through package-private `*Internal` methods consumed only by `FinancialAssessmentEngine` (same package).
3. **CR-02-C (report correction):** the incorrect DECIMAL64 statement is corrected (§5); the CR-01 report is superseded on the precision point by this document.

**Preserved intact:** G02-R1 (negative DPD validation), G02-R2 (dual rule-version classification), G02-R3 behaviour (specific reasons survive end-to-end — re-proven after encapsulation), all pre-existing G-19/G-20/G-21 parallel-agent work, and both accepted WP08-01 documents.

## 2. Source and Test File Change Lists

**Production (4 modified, 0 created, 0 deleted):**

| File | Changes |
|---|---|
| `FinancialMetricCalculator.java` | Public methods restored to `MetricResult` returns; package-private `*Internal` methods added returning the now package-private `MetricWithReason`; `MetricWithReason` made package-private (was `public static`); `HUNDRED`/`TWELVE` constants retained; `DECIMAL64`/`MC` removed; divisions use `DIVISION_CONTEXT`; exact arithmetic elsewhere |
| `ScoringFunctions.java` | All `MC` (DECIMAL64) overloads removed: exact add/subtract/multiply without context; ESC division uses `DIVISION_CONTEXT`; G02-R1 negative-DPD validation and G02-R3 bands untouched |
| `DebtDomainAggregationPolicy.java` | Domain-mean division uses `DIVISION_CONTEXT`; sum adds exact |
| `FinancialHealthScoreAggregator.java` | Sum adds exact; FHS-mean division uses `DIVISION_CONTEXT` |
| `DomainAssessmentAggregator.java` | BUDGET mean, ESA ratio, ABC months use `DIVISION_CONTEXT`; NCF add/subtract exact; `HUNDRED` constant added; `MathContext` import removed |

**Test (2 modified, 1 created):**

| File | Changes |
|---|---|
| `G02Cr02PrecisionAndApiTest.java` (new) | 10 tests: precision strategy (exact arithmetic, DECIMAL128 non-terminating divisions, boundary values unchanged, aggregation precision, display-vs-internal separation) + API encapsulation (package-private carrier, public return types, internal methods, end-to-end reason preservation after encapsulation) |
| `ScoringMissingDataTest.java` | Calculator calls adapted to the restored public API (plain `MetricResult` returns; internal methods for reason assertions) |
| `G02Cr01CorrectiveTest.java` | Reason-path tests moved to the package-private internal methods; `assertNull` import added |

## 3. TR-15 Arithmetic Audit Table

**TR-15 status:** no document named "TR-15" exists in this repository (CR-01 finding, re-verified). The audit applies the precision rules that **are** approved: spec §3.3 line 203, §19 lines 736/1071 ("ratios and scores retain internal precision and are rounded only for final presentation"; "preserve source precision internally"). TR-15 Option A's four requirements are applied as the governing policy per the work order.

| Location (file:line, post-change) | Operation | Pre-CR-02 behaviour | Post-CR-02 behaviour | Treatment |
|---|---|---|---|---|
| `FinancialMetricCalculator` ETIR (:60) | divide (non-terminating) then multiply ×100 | DECIMAL64 (16 sig. digits) | `DIVISION_CONTEXT` DECIMAL128 (34 sig. digits); ×100 exact | Exact where possible; division context documented |
| `FinancialMetricCalculator` BOF (:111) | divide + ×100 | DECIMAL64 | DECIMAL128 division; ×100 exact | Same |
| `FinancialMetricCalculator` ESC (:149) | divide (may be non-terminating) | DECIMAL64 | DECIMAL128 division | Same |
| `FinancialMetricCalculator` DCRI (:196) | divide + ×100 | DECIMAL64 | DECIMAL128 division; ×100 exact | Same |
| `FinancialMetricCalculator` ODTI (:209–212) | ×12 (exact), divide, ×100 | DECIMAL64 | ×12 exact; DECIMAL128 division; ×100 exact | Same |
| `ScoringFunctions.etirScore` (:59) | ×0.99 then subtract 100 | DECIMAL64 on both | **Exact** (no context) — retains full multiplied digits | Exact arithmetic required (TR-15: no per-op rounding) |
| `ScoringFunctions.bofScore` (:71) | subtract 100 from BOF | DECIMAL64 | **Exact** | Exact |
| `ScoringFunctions.dcriScore`/`odtiScore` (:91–119) | subtract + multiply per band | DECIMAL64 | **Exact** | Exact |
| `ScoringFunctions.escScore` (:77–78) | divide by 6 (may be non-terminating) then ×100 | DECIMAL64 | DECIMAL128 division; ×100 exact | Same as ratios |
| `DebtDomainAggregationPolicy` (:88–96) | adds + mean divide | DECIMAL64 divide | Adds exact; divide DECIMAL128 | Same |
| `FinancialHealthScoreAggregator` (:35–45) | adds + FHS-mean divide | DECIMAL64 divide | Adds exact; divide DECIMAL128 | Same |
| `DomainAssessmentAggregator` (:62–63 BUDGET mean; :183–184 ESA; :203–204 NCF; :226–227 ABC) | mean divide; ESA divide+×100; NCF add/subtract; ABC divide | DECIMAL64 | Mean/ESA/ABC → DECIMAL128 division; NCF exact; ×100 exact | Same |
| `setScale` / `round` in the G-02 path | — | None | **None** (verified by audit) | No final-stage rounding in the scoring path (presentation boundary later) |

## 4. Non-Terminating Division Analysis

**Affected calculations:** ETIR (net expenses ÷ income), BOF (overrun ÷ eligible months), ESC (savings ÷ AME), DCRI (commitments ÷ MNRI), ODTI (debt ÷ 12×MNRI), BUDGET mean, Debt mean, FHS mean, ESA ratio, ABC months — every ratio and mean division where the divisor does not evenly divide the dividend.

**Consequences of exact division:** `BigDecimal.divide(divisor)` without a context throws `ArithmeticException` on non-terminating quotients (e.g. 100/300 = 0.333…). Exact division is therefore **mathematically impossible** for these operations under `BigDecimal`; a finite representation with an explicit precision is mandatory.

**Proposed strategy (implemented):** `DIVISION_CONTEXT = MathContext.DECIMAL128` — 34 significant digits, IEEE-754R decimal128 semantics, HALF_EVEN rounding at the division step only.

**Why sufficient (work order A2.4):**
- The supported input ranges (monetary values to millions, percentages 0–100+) yield ratios whose first 34 significant digits are computed from inputs carrying at most ~20 digits — the 34-digit context adds ≥14 untouched guard digits beyond any input precision.
- Scoring boundaries (§3.9: DCRI 20/20.01, ODTI 25/25.01, ETIR 100, ESC 6, BOF thresholds) are all exact decimal values; a quotient only crosses a boundary if the *mathematical* value crosses it, and a 34-digit approximation cannot flip a strict inequality whose true value differs from the boundary by more than 10⁻³⁰ (any realistic evidence delta).
- The approved display precision is two decimal places — 32 guard digits separate the internal value from any presentation effect.
- Exact operations (add/subtract/multiply of the resulting finite values) remain exact, so later stages never accumulate division error beyond the initial 34-digit representation.

**Owner decision required (A2.5 — explicit, not assumed):** TR-15 Option A requires retaining intermediate precision but **does not fix the significant-digit limit for non-terminating divisions** (and the "illustrative division scale" mentioned in the work order is explicitly not an approved policy). **The choice of DECIMAL128 (34 digits) for division is therefore recorded as a proposed strategy requiring Khairul's confirmation.** Until confirmed, TR-15 compliance is claimed as: *no premature rounding beyond the documented 34-digit division context; all exact operations exact*. If the owner prefers a different limit (e.g. a fixed decimal scale with an explicit rounding mode), it is a one-constant change (`DIVISION_CONTEXT`).

## 5. Public API Before/After Compatibility Table (CR-02-B)

| Method | Pre-CR-01 signature | CR-01 (defect) | Post-CR-02 (restored) |
|---|---|---|---|
| `FinancialMetricCalculator.etir(AssessmentInput)` | `MetricResult` | `MetricWithReason` (public) | **`MetricResult` — restored** |
| `bur(SupplementalEvidence)` | `MetricResult` | `MetricWithReason` | **`MetricResult` — restored** |
| `bof(AssessmentInput)` | `MetricResult` | `MetricWithReason` | **`MetricResult` — restored** |
| `esc(AssessmentInput)` | `MetricResult` | `MetricWithReason` | **`MetricResult` — restored** |
| `dcri(AssessmentInput)` | `MetricResult` | `MetricWithReason` | **`MetricResult` — restored** |
| `odti(AssessmentInput)` | `MetricResult` | `MetricWithReason` | **`MetricResult` — restored** |
| `pas()` | `MetricResult` | `MetricWithReason` | **`MetricResult` — restored** |
| `dcriFromPositiveCommitments(BigDecimal, MnriResult)` | `MetricResult` | `MetricWithReason` | **`MetricResult` — restored** (internal `*Internal` variant added, package-private) |
| `odtiFromVerifiedDebt(BigDecimal, MnriResult)` | `MetricResult` | `MetricWithReason` | **`MetricResult` — restored** (internal variant added) |
| `MetricWithReason` | did not exist | `public static` nested class | **package-private** nested class (`FinancialMetricCalculator$MetricWithReason`), not public API |
| `FinancialAssessmentEngine.classifyChange` | (new in G-02) | 4-arg, 3-value enum | 6-arg (both rule versions), 5-value enum incl. `UNVERIFIABLE`/`NO_CHANGE` — same uncommitted working tree, not a committed contract |
| `AdvisoryFacade` / `AdvisoryResult` / `AIHelper` / `MetricResult` / `IndicatorResult` / `AssessmentDomainResult` / `FinancialAssessmentResult` | unchanged | unchanged | **unchanged** (verified by compilation + full green suite incl. reflection-pinned tests) |

## 6. G02-R3 Reason-Preservation Regression Evidence (post-encapsulation)

| Test | Evidence |
|---|---|
| `pasSpecificReasonSurvivesToIndicatorResult` | PAS-specific "obligation-level due-date/payment-evidence" reason present on the `IndicatorResult` |
| `dcriSpecificReasonSurvivesForUnverifiedCommitments` | D-1 reason produced for unverified commitments (specific, non-null) |
| `odtiSpecificReasonSurvivesForIncompleteDebtEvidence` | MNRI-specific reason preserved |
| `availableMetricsCarryNoExclusionReason` | AVAILABLE metrics carry no reason |
| `endToEndReasonPreservationThroughFullAssessment` | PAS limitation identifiable in DEBT domain exclusions through the full engine run |
| `unavailableMetricReasonIsSpecificNotGeneric` | BOF category-month reason specific |
| `endToEndReasonPreservationStillWorksAfterEncapsulation` (CR-02) | Full engine run with encapsulated carrier: D-1 reason still survives to the domain output |

## 7. Consolidated Verification Evidence

| Step | Command | Result |
|---|---|---|
| 1–2 Compile + focused suites | `./mvnw test -Dtest="G02Cr02PrecisionAndApiTest"` and the six G-02 suites | **CR-02: 10/0/0/0; G-02 suites: 98/0/0/0 (incl. CR-01's 16)** |
| 5–6 Full clean regression | `./mvnw clean test` | **Tests run: 815, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** (fresh post-`87e31f0`; 697 pre-G-02 + 82 G-02 + 16 CR-01 + 10 CR-02 + pre-existing deltas) |
| Surefire inventory | — | **66 fresh TXT reports**; stale orphan (`…AndFacadeIntegrationTest`) **absent** (0 matches) |
| 7 `git diff --check` | — | Clean (pre-existing LF/CRLF notices only) |
| 8 `git status` | — | 37 entries — all pre-existing work preserved (G-19/G-20/G-21 modified files, accepted WP08-01 deletions, untracked docs) + this task's 4 modified production files and 2 modified/1 new test files; nothing lost |
| Branch/HEAD | `feat/f3-core-foundation` @ `87e31f0` | Unchanged; no Git write operations |

Intermediate iterations during this task (transient OneDrive `clean` locks — cleared via `target/`-only removal; test-fixture compile fixes) are disclosed; all recorded results are from fresh executions.

## 8. Remaining Blockers / Owner Decisions

| # | Item | Status |
|---|---|---|
| 1 | **Division-precision policy confirmation** — DECIMAL128 (34 digits, HALF_EVEN) proposed and implemented; requires Khairul's confirmation as the approved limit (TR-15 Option A does not fix it; the illustrative scale was never approved) | **OPEN — owner decision** (one-constant change if altered) |
| 2 | Facade/`AdvisoryResult` additive exposure of `FinancialAssessmentResult` | OPEN — owner decision (unchanged from G-02) |
| 3 | PAS obligation-level evidence | OPEN — F1-owner dependency |
| 4 | BOF category-month slots | OPEN — F2 dependency |
| 5 | TR-15 document location | OPEN — if it exists outside the repo, supply for re-review |

## 9. Acceptance Conditions Check (work order §9)

- ✅ Intermediate arithmetic complies: exact ops exact; single documented division context; audit table §3.
- ✅ Unresolved precision-limit decision explicitly identified (§4, item 1) — not assumed.
- ✅ Incorrect DECIMAL64 statement corrected (§5; the CR-01 report is superseded on that point by this document).
- ✅ `MetricWithReason` no longer public API (package-private; verified by reflection test).
- ✅ Existing public contracts preserved (before/after table §5; full suite incl. reflection-pinned tests green).
- ✅ G02-R1/R2/R3 corrective tests pass (16/0/0/0 within the focused run; full suite 815/0/0/0).
- ✅ Complete regression suite passes (815/0/0/0).
- ✅ No unrelated work or pre-existing changes lost (§7 git state).

**CR-02 is submitted for owner acceptance; G-02 remains not complete until Khairul accepts. Implementation agent does not self-accept.**
