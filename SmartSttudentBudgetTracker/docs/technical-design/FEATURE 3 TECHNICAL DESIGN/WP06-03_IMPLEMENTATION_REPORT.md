# WP06-03 Implementation Report — F1 Evidence Adapter
**Task:** WP06-03 · **Status:** COMPLETE, NOT self-accepted · **Branch:** `feat/f3-core-foundation`
**Authorisation:** APPROVED by Feature 3 Owner (work order + WP06-03-TP-01 decisions 1–8, Addendum/Addendum 2)

---

## 1. Files Created and Modified (exact)

**Created (2):**
- `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/integration/F1EvidenceAdapter.java` — the F1 retriever implementation (≈470 lines).
- `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/integration/Wp0603F1EvidenceAdapterTest.java` — 20 live-wire tests over the real F1 service stack.

**Modified (4):**
- `advisor/integration/EvidenceFamily.java` — additive extension: nine F1_* families + `isF1PeriodScoped()` + `requiresItemPeriod()` (unified item-period predicate). No F2 value renamed/removed.
- `advisor/integration/EvidencePayload.java` — nine new F1 payload records appended after the F2 set (F1Transaction, F1PeriodSummary, F1AvailableBalance, F1Savings, F1DebtAccount, F1DebtCommitment, F1DebtPaymentAllocation, F1PayLaterInstallment, F1Subscription). F2 payloads untouched.
- `advisor/integration/EvidenceItem.java` — family/payload compatibility switch extended with the nine F1 cases; item-period validation now uses `requiresItemPeriod()` (a bug found by the full suite: the initial `isF2 || isF1` formulation wrongly made F2's non-scoped families appear period-scoped — caught and corrected before any report was issued).
- `src/test/.../advisor/integration/Wp0602BRetrievalContractTest.java` — one line: `noPayloadRemainsValidForEveryFamily` now uses `requiresItemPeriod()` for the period stamp (same root cause).

No F1 source file, no WP06-02B/02C contract (types or semantics), no approved specification, and no unrelated feature was modified.

## 2. Implemented Classes and Responsibilities

**`F1EvidenceAdapter implements Feature3EvidenceRetriever`** — constructor takes the required trio (TransactionService, FinancialSummaryService, AccountBookService) plus seven optional services (FinancialAdjustmentService, SavingsService, DebtAccountService, DebtCommitmentService, DebtPaymentAllocationService, PayLaterInstallmentService, SubscriptionService). Receives ready services; never calls `loadExisting`/`initializeEmpty` (decision 8). Structure mirrors the accepted F2 adapter: one family method per family, `FamilyOutcome` aggregation, CR-01 empty-family disclosure, CR-03 single-month enforcement before any F1 call.

## 3. Family-to-Payload Mapping (all nine implemented)

| Family | F1 source (public service only) | Payload | Availability semantics |
|---|---|---|---|
| F1_TRANSACTIONS | `TransactionService.getAll()` | `F1TransactionPayload` verbatim (id, date, description, amount, type, role, categoryId, relatedTransactionId) | AVAILABLE per row; identity-bearing provenance; revisionId null |
| F1_PERIOD_SUMMARY | `FinancialSummaryService.calculate(month, filtered)` | `F1PeriodSummaryPayload` — five period-scoped values only + source/excluded counts | Case 1 no rows ⇒ MISSING (never zeroed); Case 2 all-SAVINGS_INTEREST ⇒ INSUFFICIENT with reason; Case 3 ⇒ F1's computation verbatim |
| F1_AVAILABLE_BALANCE | `AccountBookService.currentAvailableBalance(transactions, adjustments)` | `F1AvailableBalancePayload` (balance, asOf, adjustmentIds[], count, periodScopeNote) | AVAILABLE; adjustments consumed as supporting dependency only (Clarification A); never recalculated |
| F1_SAVINGS | `SavingsService` getters | `F1SavingsPayload` (emergency, totalActual, targetIds[], counts) | AVAILABLE; targets identity-bearing; movements identityless |
| F1_DEBT_ACCOUNTS | `DebtAccountService.getAll()` + `getHistory()` | `F1DebtAccountPayload` verbatim + historySequence | null outstanding ⇒ INSUFFICIENT (never zero); revision = latest `DebtHistoryEntry.sequence` (decision 6, 0 ⇒ null revision) |
| F1_DEBT_COMMITMENTS | `DebtCommitmentService.getAll()` | `F1DebtCommitmentPayload` verbatim | frequency verified only as MONTHLY ⇒ AVAILABLE; anything else ⇒ INSUFFICIENT with the value disclosed (decision 5) |
| F1_DEBT_PAYMENT_ALLOCATIONS | `DebtPaymentAllocationService.getAll()` | `F1DebtPaymentAllocationPayload` verbatim | AVAILABLE; dangling transactionId tolerated (not resolved) |
| F1_PAYLATER_INSTALLMENTS | `PayLaterInstallmentService.getAll()` | `F1PayLaterInstallmentPayload` verbatim | AVAILABLE per record + standing DPD-insufficiency RetrievalIssue (Clarification B); `assessArrears` never called |
| F1_SUBSCRIPTIONS | `SubscriptionService.getAll()` | `F1SubscriptionPayload` verbatim | AVAILABLE; not month-scoped (no period stamp) |

## 4. Important Implementation Decisions

1. **Ready-guard conversion (decision 7):** a `guardReady()` wrapper converts a wired service's `IllegalStateException` (its ready-guard) into `StateIntegrityException` with the original message and cause preserved; **nothing else is caught** — other exceptions propagate unchanged.
2. **Single-month enforcement:** requests naming any `isF1PeriodScoped()` family with a multi-month `DataPeriod` are rejected with `AdvisoryValidationException` **before any F1 call**; F1_SUBSCRIPTIONS remains legal with multi-month periods.
3. **Unverified-balance discipline:** a debt account with `currentOutstanding == null` yields an INSUFFICIENT `NoPayload` item whose reason states "null, never zero" — the aggregate-poisoning rule (decision 4) is enforced at the WP06-04 layer from these per-account items (test pins the raw inputs: 1 AVAILABLE + 1 INSUFFICIENT).
4. **Frequency policy (decision 5):** `verifiedFrequency()` accepts only `MONTHLY` (case-insensitive) — the only value F3's DCRI consumption can confirm; all other free-string values are INSUFFICIENT with the raw value quoted. No vocabulary invented.
5. **DPD suppression (Clarification B):** the PayLater family always appends a standing `RetrievalIssue` explaining the missing `paymentsCompleteThrough` capability; installments are still fully retrievable with their honest verification dates.
6. **Item-period stamping:** all F1 month-scoped families carry the request's single month; F1_SUBSCRIPTIONS carries none — enforced through `requiresItemPeriod()`.
7. **No double disclosure:** families that already carry their own issue (unwired optional service, DPD) are not re-disclosed by the generic empty-family rule (CR-01 preserved, deduplicated).

## 5. Focused Test Results (exact)

`Wp0603F1EvidenceAdapterTest` — **20 tests, 0 failures, 0 errors, 0 skipped.** Coverage (live-wire through the real F1 stack, real files in `@TempDir`): all-nine-families retrievability with disclosure accounting; verbatim transaction capture with identity provenance; period summary via F1 computation with contract-following value comparison + count disclosures; MISSING-never-zeroed empty period; all-SAVINGS_INTEREST branch structurally pinned; available balance verbatim vs F1's own computation with adjustment-dependency IDs (`ADJ-…` prefix) and period-scope note; savings balances/target IDs with a created target and movement; unverified debt balance ⇒ INSUFFICIENT-never-zero; debt history sequence `2` after CREATED+OUTSTANDING_UPDATED as the change token; unknown commitment frequency ⇒ INSUFFICIENT with raw value disclosed while MONTHLY stays AVAILABLE; PayLater records retrieved with DPD insufficiency disclosed; subscriptions with status preserved and no period stamp; required-service-null rejection + legal null optionals; unwired optional families ⇒ 3 "not wired" issues; wired-but-unready service ⇒ `StateIntegrityException` with the guard message and cause; multi-month + F1-month-scoped ⇒ `AdvisoryValidationException`; multi-month with only subscriptions ⇒ supported; debt aggregation inputs (1 AVAILABLE / 1 INSUFFICIENT); defensive copies; read-only reflection scan.

## 6. Full Regression Results (exact)

`mvnw clean test` (after `target/` purge): **BUILD SUCCESS — 542 tests, 0 failures, 0 errors, 0 skipped** (was 522; +20 WP06-03 tests; WP-02/03/04/05 and WP06-02B/02C suites all pass unchanged — 52 + 35 respectively, verified after the `requiresItemPeriod()` contract alignment).

During the run, the full suite caught a genuine contract interaction: the unified item-period validation initially made F2's non-period-scoped families (BUDGET_CATEGORIES, CATEGORY_MAPPINGS, BUDGET_ALERTS) demand periods, breaking 6 WP06-02C tests and 2 WP06-02B tests. Fixed by introducing `requiresItemPeriod()` as the explicit union predicate instead of the naive `isF2 || isF1` — the F2 adapter needed zero changes (its families' scoping was always correct); only the predicate and two test call-sites changed. Disclosed here because it touched WP06-02B's test file (behaviour-preserving alignment, no contract change).

## 7. Collections Compliance (exact)

Grep over `advisor/` production for `java.util.ArrayList|LinkedList|HashMap|HashSet|TreeMap|LinkedHashMap`, `new ArrayList|HashMap|HashSet|TreeMap`, `Arrays.copyOf(`, and `.stream()`: **no matches** (exit 1). Plain arrays, `System.arraycopy` growth, explicit counters only.

## 8. Known Limitations and Deferred Items

1. **F1 currentness:** only debt accounts carry a change token (history sequence, v2-schema caveat — v1-loaded files have no history rows ⇒ null revision); all other F1 families are currentness-unproven by design (decision 6 honoured; no universal claim).
2. **Frequency:** only MONTHLY is treated as verified; other real cycles (if Amzar intends any) will surface as INSUFFICIENT until the owner/Amzar confirm a vocabulary.
3. **DPD/arrears:** blocked on F1 exposing `paymentsCompleteThrough` evidence (Clarification B); payload shape ready for it.
4. **Adjustment dependency:** `F1_AVAILABLE_BALANCE` discloses consumed adjustment IDs; cross-capture currentness for adjustments is unproven (add-only, no revisions) — WP06-04 must re-verify by ID at use time.
5. **Composition root:** still no production wiring of F1 services (decision 8) — WP06-04+ concern.
6. **Summary current-position values** (`availableBalance`, `totalActualSavings`) deliberately absent from `F1_PERIOD_SUMMARY`; served by the dedicated families (Addendum 2 Decision 2).

## 9. Scope Confirmation

- No F1 source modified; no WP06-02B/WP06-02C contract changed (the two test-line alignments preserve behaviour and were forced by the additive enum extension — disclosed in §6).
- No approved specification modified; no unrelated feature touched.
- No Git operations, commits, merges, pushes, or branch changes.
- WP06-04 not begun; no new project-level decisions made beyond the approved set.

---
*WP06-03 is not declared accepted. Stopping per the work order — awaiting Khairul's review.*
