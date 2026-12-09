# WP08 PRE-FINALISATION BATCH REPORT — AME, MNRI & VALID HISTORICAL INTEGRATION

Date: 2026-12-08. Branch: `feat/f3-g03-insight-integration`. No Git history-changing
operation was performed (no commit, push, merge, rebase, reset, clean, stash).
The pre-existing authorised uncommitted working state was preserved untouched and
this batch was applied on top of it. The Git pre-work protocol's branch-creation
step could not be executed because the working tree carries authorised uncommitted
work; per the batch instructions the constraint is reported and the current branch
was kept.

## 1. Files modified (this batch only)

| File | Change |
|---|---|
| `src/main/java/.../advisor/application/EvidenceAssembler.java` | AME + MNRI fail-safe corrections (Works A/B) |
| `src/test/java/.../advisor/application/Wp0604EvidenceAssemblyTest.java` | Pinned-test updates + new AME/MNRI evidence test matrix |
| `src/test/java/.../advisor/integration/Wp08FullLifecycleTest.java` | Historical integration fixture rewrite (Work C) |

## 2. Work A — AME (implemented and verified)

Finding confirmed: AME eligibility had been derived from AVAILABLE
`F1_PERIOD_SUMMARY` entries. Verified against the F1 model and services:
`TransactionRole` is `STANDARD/REFUND/SAVINGS_INTEREST` only (no completeness
concept); `OpeningBalance.getStartDate()` bounds only the account's observable
period, never capture completeness; `FinancialSummaryService.calculate()` runs on
whatever rows currently exist. **F1 exposes no authoritative transaction-history
completeness mechanism**, so per instruction 6 of Work A the fail-safe path was
implemented: AME is always `INSUFFICIENT` with the exact dependency recorded, via
the authorised D-7 rule `averageMonthlyExpensesEligibility(false, 0)`.

Upstream dependency recorded: an explicit F1 month-history completeness contract
(month fully inside the observable period AND authoritative history completely
read). The D-7 provisional/full mapping rule remains in
`AssessmentStatusMapper`/`SupplementalEvidence`, ready to activate when F1 ships
that contract. No F1 contract was altered; no completeness was invented.

## 3. Work B — MNRI (implemented and verified)

Finding confirmed: MNRI had treated `INCOME` + `STANDARD` role as recurring
income. Verified: `STANDARD` is the ordinary transaction role (see
`TransactionRole` javadoc); F1 exposes no authoritative recurrence indicator;
description/category inference is forbidden. MNRI now always returns
`INSUFFICIENT` with 0 observations and a reason naming the exact F1 dependency
(an explicit recurring-income classification field/contract) and the approved
exclusions (one-off income, refunds, savings interest, internal transfers).
Expense-only months, `STANDARD` income, refunds and savings interest can no
longer produce MNRI eligibility. No F1 field was invented; the F1 contract is
untouched.

## 4. Work C — Historical integration fixture (implemented and verified)

`Wp08FullLifecycleTest` rewritten as a **controlled integration fixture over
production components** (explicitly not live user data):

- Opening-balance boundary established at account creation: 2027-01-01 (fixed
  clock on the production `OpeningBalanceService`; asserted).
- Assessment date: 2027-04-08 (fixed clock in purge/retention services;
  assessment instant passed explicitly).
- Completed assessment months: January, February, March 2027 — all genuinely
  completed calendar months, after the boundary, before the assessment date.
  Every transaction is dated mid-month within its own month; the production
  `TransactionValidator` future-date rule runs against those dates — no
  transaction is future-dated relative to the fixture clock.
- Production paths: real F1 stack (OpeningBalance/Transaction/FinancialSummary/
  Savings/FinancialAdjustment services), real F1EvidenceAdapter, real
  EvidenceAssembler, real FinancialAssessmentEngine, real FHS aggregator, real
  snapshot persistence startup service, real lifecycle RUNNING/shutdown gating,
  real InsightEvaluationService. F2 uses the real `BudgetPlannerService` +
  `DefaultF2ReadAdapter` with real budget periods for 2027-01/02/03, bridged to
  the real `TransactionService` store via a read-only `F1ReadAdapter` (the
  accepted C-2 bridging seam; documented in the fixture).
- No expected score is hardcoded to force a pass: SPENDING ASSESSED (ETIR),
  BUDGET PROVISIONAL-eligible (real F2 aggregate BUR + BOF: 3 eligible
  category-months, 0 overruns), SAVINGS and DEBT honestly INSUFFICIENT_DATA
  because AME/MNRI now fail safe. 2 eligible domains → FHS PROVISIONAL per the
  approved 2-of-4 rule, so the actual insight-evaluation branch runs on
  assembler-produced NCF (verified: 3 monthly values 1150.00 in JAN/FEB/MAR
  order).

## 5. Upstream dependencies that remain unavailable

1. F1 month-history completeness mechanism (blocks AME eligibility) — recorded
   in the AME INSUFFICIENT reason.
2. F1 authoritative recurring-income classification (blocks MNRI eligibility) —
   recorded in the MNRI INSUFFICIENT reason.
3. F1 debt-commitment frequency vocabulary (D-1) and paymentsCompleteThrough
   (DPD/PAS) — unchanged, preserved as previously deferred.

DCRI/PAS owner decisions and contracts were not touched. C-4 and C-6 were not
reopened; their suites pass.

## 6. Tests executed

Commands (Maven wrapper, project root):
1. `./mvnw -q compile -DskipTests` — success.
2. `./mvnw -q test-compile` — success.
3. `./mvnw test "-Dtest=Wp08FullLifecycleTest"` — 7/7 pass.
4. `./mvnw test "-Dtest=Wp0604EvidenceAssemblyTest,Wp08ReadinessAndNcfLifecycleTest,IntegratedEvidenceFlowTest,G03InsightIntegrationTest,Wp0602CF2EvidenceAdapterTest,Wp0603F1EvidenceAdapterTest"` — 121 tests; 2 fixture bugs in my new tests found and fixed; rerun clean (36/36 in Wp0604).
5. **Full suite: `./mvnw test` — Tests run: 1026, Failures: 0, Errors: 0, Skipped: 0, BUILD SUCCESS** (2026-12-08 21:41).

Coverage confirmed: C-4 shared counter, C-6 readiness, F1/F2 adapters, BOF/BUR/
ETIR/ESC/ODTI/NCF paths, full lifecycle, insight integration, persistence and
loading paths — all green. No test was skipped or unexecuted. The AI live-capability
probe reports CONFIG_UNAVAILABLE (no config/config.txt in the environment) —
expected, offline-safe.

## 7. `git diff --check`

Exit code 0 — no whitespace errors. (Git emitted only pre-existing LF→CRLF
advisory warnings, present before this batch.)

## 8. Classification of outcomes

- Implemented and verified: AME fail-safe; MNRI fail-safe; historical lifecycle
  fixture; new AME/MNRI evidence test matrix; full-suite regression (1026 tests).
- Implemented but not independently verified: nothing beyond the above — all
  changes are covered by executed tests.
- Blocked by upstream contract: AME eligibility (needs F1 completeness contract);
  MNRI eligibility (needs F1 recurrence evidence). Both fail safe with explicit
  reasons in code.
- Deferred by owner decision (unchanged): DCRI (needs verified F1 frequency
  vocabulary), PAS (needs F1 paymentsCompleteThrough evidence).

This fixture is a controlled integration fixture using production components; it
is not live production-user evidence.
