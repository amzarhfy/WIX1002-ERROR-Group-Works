# G-02 — Financial Assessment Scoring & FHS Engine — Implementation Plan

**Project:** Smart Student Budget Tracker — Feature 3
**Work Package:** WP08-02 / Finding G-02
**Work order:** WP08-02-G02-01 (Stage A deliverable — no source changes made in this stage)
**Date:** 2026-12-08
**Status:** SUBMITTED FOR OWNER REVIEW — Stage B implementation proceeds on authorisation implicitly granted by the work order (Stage B is authorised; this plan is submitted alongside it)

---

## 1. Pre-Work Protocol Record

- Repository root verified; branch `feat/f3-core-foundation`; HEAD `87e31f089cffbfa4aea7035c52a3847f7f1f9253` (`87e31f0`) — matches expected.
- Working tree inspected: **new parallel-agent changes discovered and preserved** — 4 modified files (`Feature3ApplicationLifecycle`, `AssessmentSnapshotRepository`, `AssessmentTransactionCoordinator`, `WriteAheadJournal`) + 2 new reports (`G-19_IMPLEMENTATION_REPORT.md`, `G-19_G20_VERIFICATION_CLOSEOUT_REPORT.md`), produced by the Gemini Neon agent under an authorised G-19 work order (non-snapshot persistence wiring, WAL locking, snapshot-store delegation; fresh 697/0/0/0 suite). These are **not** touched by G-02; the scoring core has no file overlap with them.
- All 5 superseded WP08-01 deletions and other untracked documents preserved. No Git writes.

## 2. Source-to-Requirement Mapping

| Spec requirement | Implementation locus (proposed) |
|---|---|
| §3.2 A ETIR = Net Expenses / Total Income × 100% (TI=0 → INSUFFICIENT_DATA) | `FinancialMetricCalculator.etir(AssessmentInput)` |
| §3.2 B BUR (F2 eligibility contract; SupplementalEvidence.burRatio verbatim — D-5) | `FinancialMetricCalculator.bur(...)` — consumes `SupplementalEvidence.burRatio()`; availability from `burAvailableToScoring()` |
| §3.2 C BOF = Overrun Category-Months / Eligible Budgeted Category-Months (min 3 obs) | `FinancialMetricCalculator.bof(...)` — consumes `overrunCategoryMonths`/`eligibleBudgetedCategoryMonths` slots (both currently `MISSING` per v0.3 — honestly INSUFFICIENT_DATA until F2 exposes them) |
| §3.2 D ESC = Liquid Emergency Savings / AME (months; AME valid required) | `FinancialMetricCalculator.esc(...)` |
| §3.2 E ESA = Actual Emergency Savings / Emergency Savings Target (context only) | `FinancialStabilityContextBuilder.esa(...)` → `ContextualEvidence` |
| §3.2 F DCRI = Monthly Debt Commitments / MNRI × 100% | `FinancialMetricCalculator.dcri(...)` — MNRI available-and-positive required; valid zero commitments → DCRI 0% (not missing) |
| §3.2 G PAS = arithmetic mean of current-overdue obligation severity scores | **Cannot be computed from `AssessmentInput`**: F1's evidence contract exposes no obligation-level DPD/overdue-structure (v0.3: `F1_DEBT_ACCOUNTS` payloads carry status/outstanding only; the payLater DPD evidence is disclosed INSUFFICIENT; `F1_PAYLATER_INSTALLMENTS` is retrieved-but-unmapped per v0.3 §3.3). PAS is therefore **INSUFFICIENT_DATA with the disclosure reason** — the debt-aggregation rules handle this truthfully (PAS eligible-count 0). Documented as a carrier/evidence limitation, not a fabricated value. |
| §3.2 H ODTI = Total Outstanding Debt / (12 × MNRI) × 100% (mandatory) | `FinancialMetricCalculator.odti(...)` |
| §3.2 I NCF = TI + Refunds − Gross Expenses (context) | `FinancialStabilityContextBuilder.ncf(...)` |
| §3.2 J ABC = Available Balance / AME (context) | `FinancialStabilityContextBuilder.abc(...)` |
| §3.2 Spending Trend = current vs previous complete-month ETIR (context) | `FinancialStabilityContextBuilder.spendingTrend(...)` — consumes `getCurrentMonthEtir`/`getPreviousMonthEtir` slots |
| §3.3 scoring functions §6.1–§6.7 of the work order (ETIR 100−0.99x w/ discontinuity; BUR binary; BOF 100−BOF; ESC min(100, x/6×100); DCRI piecewise; ODTI piecewise; PAS DPD bands) | `ScoringFunctions` — pure static functions, BigDecimal, no intermediate rounding, clamp 0–100 |
| §3.4 Debt aggregation (ODTI mandatory; NOT_APPLICABLE when no applicable active debt; ≥2-of-3; all-3→ASSESSED; ODTI+1→PROVISIONAL; ODTI-only→INSUFFICIENT_DATA; mean of eligible; equal weight) | `DebtDomainAggregationPolicy` |
| §3.5 domain statuses + coverage display | `AssessmentDomainResult` construction via `DomainAssessmentAggregator` |
| §3.5/§3.6 FHS eligibility (≥2 domains; 4→ASSESSED, 2–3→PROVISIONAL) + two-level equal weighting | `FinancialHealthScoreAggregator` (note: `FinancialAssessmentResult` constructor already validates exactly this status relationship) |
| §3.8 Metric/Scoring Rule Versions; immutability; FINANCIAL/METHODOLOGY/COMBINED_CHANGE support | Versions as constants `METRIC_RULE_VERSION "MRV-1.0"`, `SCORING_RULE_VERSION "SRV-1.0"` on the engine; change-classification supported as an engine utility for evidence-permitted cases |
| §3.9 five mandatory test categories | Five new test classes (§6) |
| §28 FA-AC-01..07 | Covered by the §3.9 tests + FHS eligibility tests |

## 3. Proposed Classes and Responsibilities (all in `advisor/domain/assessment` — pure domain layer)

| Class | Responsibility |
|---|---|
| `FinancialMetricCalculator` | Computes raw `MetricResult`s for the 7 calibrated indicators from `AssessmentInput`/`SupplementalEvidence`, preserving availability semantics (never zero for non-AVAILABLE) |
| `ScoringFunctions` | Pure static BigDecimal scoring functions per §3.3 (one method per indicator), clamped 0–100, internal precision |
| `DebtDomainAggregationPolicy` | Implements §3.4 exactly: eligibility counting, ODTI mandatory gate, NOT_APPLICABLE/ASSESSED/PROVISIONAL/INSUFFICIENT_DATA/STALE selection, equal-weight mean |
| `DomainAssessmentAggregator` | Builds each `AssessmentDomainResult` (SPENDING: ETIR + Spending Trend context; BUDGET: BUR+BOF; SAVINGS: ESC + ESA context; DEBT: via policy) with coverage display and exclusion reasons |
| `FinancialStabilityContextBuilder` | Builds `ContextualEvidence` for Spending Trend, ESA, NCF, ABC (context-only, never scored) |
| `FinancialHealthScoreAggregator` | Two-level equal weighting: domain means → FHS mean; eligibility per §3.5 (the `FinancialAssessmentResult` ctor re-validates independently) |
| `FinancialAssessmentEngine` | The single public entry point: `assess(AssessmentInput, SupplementalEvidence)` → `FinancialAssessmentResult`; orchestrates the above; supplies rule versions and generation timestamp; immutable/stateless |

No Java Collections in production storage; plain arrays + counters throughout; BigDecimal only; no intermediate rounding; deterministic.

## 4. Data Flow

```
AssessmentInput (17 slots + MnriResult) ─┐
SupplementalEvidence (BUR, D-1, D-7) ────┤
                                         ▼
            FinancialMetricCalculator ──► MetricResult[7 calibrated]
                                         ▼
            ScoringFunctions (per §3.3) ─► scores / exclusions
                                         ▼
            FinancialStabilityContextBuilder ─► ContextualEvidence[≤4]
                                         ▼
            DomainAssessmentAggregator ──► AssessmentDomainResult[4]
                    (DEBT via DebtDomainAggregationPolicy §3.4)
                                         ▼
            FinancialHealthScoreAggregator ─► FHS value + FhsStatus
                                         ▼
            FinancialAssessmentEngine.assess ─► FinancialAssessmentResult
```

## 5. Key Design Resolutions (Stage A findings — no blocking ambiguity)

1. **PAS:** the F1 evidence contract exposes no obligation-level DPD structure usable by F3 (`F1_DEBT_ACCOUNTS` has no per-obligation overdue evidence; `F1_PAYLATER_INSTALLMENTS` retrieved-but-unmapped; v0.3 documents this). PAS is therefore computed as INSUFFICIENT_DATA with the truthful disclosure — per §3.4 rule 6 this means DEBT can reach PROVISIONAL only via ODTI+DCRI. **This is a carrier/evidence limitation recorded per work order §12/§9, not a scope change.**
2. **BOF slots:** `overrunCategoryMonths`/`eligibleBudgetedCategoryMonths` are currently `MISSING` from assembly (F2 exposes no category-month aggregation) → BOF honestly INSUFFICIENT_DATA. BUDGET still ASSESSED via BUR (1 applicable scored indicator, all applicable scored — §3.5-consistent).
3. **BUR:** consumed verbatim from `SupplementalEvidence.burRatio()` (D-5 — no recomputation); availability via `burAvailableToScoring()`.
4. **MNRI zero vs insufficient:** `MnriResult` javadoc + F3-TD-01 §2.2 state absent-or-zero MNRI makes DCRI/ODTI INSUFFICIENT_DATA (never zero-ratio) — implemented exactly.
5. **ESCAPE zero-commitment rule:** valid zero monthly commitments → DCRI 0% → score 100 (per §6.5 "A valid zero commitment gives DCRI = 0%, not missing data") — requires `monthlyDebtCommitments` AVAILABLE with value 0.
6. **FHS status validation:** `FinancialAssessmentResult` already enforces §3.5 status relationships — the aggregator must produce consistent values or the carrier throws; tests exploit this double-check.
7. **No facade/result contract change:** the engine produces `FinancialAssessmentResult`; exposing it through `AdvisoryFacade`/`AdvisoryResult` is **stopped before implementation** per work order §12.2 (owner decision proposal to be prepared separately).

## 6. Test-Class Plan (5 mandatory §3.9 categories + aggregation/acceptance)

| Test class | Covers |
|---|---|
| `ScoringFunctionsBoundaryTest` | §10.1 exact boundary values: DCRI 0/20/20.01/40/40.01/60/60.01; ODTI 0/25/25.01/50/50.01/75/75.01; PAS DPD bands 0/1/30/31/60/61/90/91; ETIR 100→1.00/>100→0; TI=0→INSUFFICIENT; BUR 100/100.01; ESC 6/>6; BOF 0/100; zero aggregate budget |
| `ScoringFunctionsMonotonicityTest` | §10.2 direction tests across intervals and discontinuities |
| `ScoringFunctionsExtremeValueTest` | §10.3 saturation, clamping, huge values, tiny denominators, precision |
| `ScoringMissingDataTest` | §10.4 all non-AVAILABLE flows, MNRI zero/insufficient, PAS/D-1/D-7 truthfulness, DM ODTI gate |
| `FinancialAssessmentRegressionTest` | §10.5 golden values, rule versions, immutability, change classification |
| `DebtDomainAggregationPolicyTest` | §3.4 rules 1–11 exhaustively |
| `FhsEligibilityAndWeightingTest` | FA-AC-01..07, §3.5/§3.6 eligibility + equal weighting |

## 7. Public API Impact

**Zero changes** to `AdvisoryFacade`, `AdvisoryResult`, `AIHelper`, or any reflection-pinned contract. All new classes are additive in `advisor/domain/assessment`. `FinancialAssessmentResult` is consumed as-is (its constructor's §3.5 validation is reused, not modified).

## 8. Unresolved Decisions (carried, not blocking)

- PAS obligation-level evidence (carrier/evidence limitation — disclosed, INSUFFICIENT_DATA until F1 exposes the structure).
- BOF category-month slots (F2 evidence limitation — disclosed).
- Facade/result exposure — separate owner decision after G-02 core acceptance (work order §12.2).

## 9. Explicit Exclusions

G-19 persistence/snapshot writes; C-4; F1/F2 changes; facade contract changes; G-03/G-15; GUI/bootstrap; JCF usage; Git writes.
