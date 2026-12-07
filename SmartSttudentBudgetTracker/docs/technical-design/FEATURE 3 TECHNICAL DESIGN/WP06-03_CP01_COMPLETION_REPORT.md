# WP06-03 CP-01 Completion Report — Corrective Pass
**Task:** WP06-03-CP-01 · **Status:** CORRECTIONS COMPLETE, NOT self-accepted · **Branch:** `feat/f3-core-foundation` (no Git operations)

---

## 1. Seven Findings and Correction Status

| # | Finding | Status | How corrected |
|---|---|---|---|
| CP01-01 | Period-scoping semantics wrong (month stamps on current-position/entity evidence; no month filtering of transactions) | **CORRECTED** | See §3 |
| CP01-02 | Independent `getAll()` calls per family | **CORRECTED** | See §4 |
| CP01-03 | Empty-array substitution for missing adjustment service | **CORRECTED** | See §5 |
| CP01-04 | Generic/invented opening-balance note | **CORRECTED** | See §6 |
| CP01-05 | MONTHLY treated as canonical | **CORRECTED** | See §7 |
| CP01-06 | SAVINGS_INTEREST test never created a real interest transaction | **CORRECTED** | See §8 |
| CP01-07 | Array-bearing payloads mutable | **CORRECTED** | See §9 |

## 2. Exact Files Created and Modified

**Modified (5). Nothing created; nothing else touched.**
- `src/main/java/.../advisor/integration/EvidenceFamily.java` — CP01-01: `isF1PeriodScoped()` replaced by `isF1MonthScopedRequest()` (only F1_TRANSACTIONS and F1_PERIOD_SUMMARY) with per-family semantics documented; `requiresItemPeriod()` updated to the corrected union.
- `src/main/java/.../advisor/integration/EvidencePayload.java` — CP01-04: `F1PeriodSummaryPayload` gains `openingBalanceStartDate`; CP01-07: `F1AvailableBalancePayload` and `F1SavingsPayload` gained compact-constructor clones and defensive accessor copies.
- `src/main/java/.../advisor/integration/F1EvidenceAdapter.java` — full CP01-01/02/03/04/05 corrections (rewritten; ~560 lines).
- `src/test/java/.../advisor/integration/Wp0603F1EvidenceAdapterTest.java` — corrected + new tests (20 → 29 tests).
- (No F1 file, no WP06-02B/02C file, no specification, no unrelated file changed. The WP06-02B/02C test files needed no changes this pass — their scoping predicates already used `requiresItemPeriod()`, which preserves F2 behaviour.)

## 3. Corrected Period-Scoping Model (CP01-01)

The semantics now follow each family's actual measurement nature:

| Family | Request scoping | Item period stamp | Filtering semantics |
|---|---|---|---|
| F1_TRANSACTIONS | single-month required | the requested month | **items contain ONLY transactions of the requested month** — other-month rows are filtered out and never leak (new test `otherMonthTransactionsDoNotLeakIntoPeriodScopedEvidence`) |
| F1_PERIOD_SUMMARY | single-month required | the requested month | month + boundary + role filtering per §6 |
| F1_AVAILABLE_BALANCE, F1_SAVINGS, F1_DEBT_ACCOUNTS, F1_DEBT_COMMITMENTS, F1_DEBT_PAYMENT_ALLOCATIONS, F1_PAYLATER_INSTALLMENTS, F1_SUBSCRIPTIONS | **not month-scoped** (current-position or entity-level evidence — not month-specific measurements) | **no period stamp** (new test `currentPositionEvidenceCarriesNoMonthStamp` asserts null periods on all seven, with a positive control that F1_TRANSACTIONS stamps) | none — verbatim entity/current-position retrieval |

The single-month request enforcement (`AdvisoryValidationException` before any F1 call) now applies only when a request names F1_TRANSACTIONS or F1_PERIOD_SUMMARY. Multi-month requests naming only the non-scoped families succeed. **F2 behaviour is byte-for-byte preserved** — `isF2PeriodScoped()` is untouched and `requiresItemPeriod()` returns the same values as before for every F2 family (regression 87/87 proves it).

## 4. One Transaction Capture Per Request (CP01-02)

`retrieve()` performs `TransactionService.getAll()` **exactly once per request**, and only when one of the three transaction-consuming families (F1_TRANSACTIONS, F1_PERIOD_SUMMARY, F1_AVAILABLE_BALANCE) is named. The captured array is passed read-only to each family method; every derived view (month filter, boundary filter, role filter) is a **new exact-size array** built with `System.arraycopy` — the original capture is never modified. Test `oneCaptureSharedAcrossTransactionConsumingFamilies` proves consistency: in one request naming all three families, the summary's `sourceTransactionCount` equals the transaction family's item count, and the balance equals F1's own `currentAvailableBalance` over the same captured rows. (Structural single-invocation proof is inherent: the capture is fetched in `retrieve()` and threaded through; no family method calls `getAll()` itself — verified by source inspection.)

## 5. Adjustment Dependency Handling (CP01-03)

- **Absent service:** `availableBalance()` returns zero items and one `RetrievalIssue` — "UNAVAILABLE: FinancialAdjustmentService (required supporting dependency) is not wired; no authoritative balance is reported". No empty-array substitution, no balance value, no fabricated success (test `missingAdjustmentServiceMakesBalanceUnavailableNotSubstituted`).
- **Present service:** all adjustment records are retrieved; **only records carrying AVAILABLE_BALANCE-bucket entries** (the ones F1's computation actually consumes) are disclosed in `adjustmentIds`/`adjustmentCount` — a savings-bucket adjustment in the same service is retrieved by F1's computation but not disclosed as a balance dependency (test `consumedAdjustmentIdsDiscloseOnlyBalanceDependencies` seeds one of each and asserts count = 1).
- The balance value itself is F1's `currentAvailableBalance(capture, consumed)` verbatim — never recomputed in F3 (asserted against F1's own computation in the same test).

## 6. Opening-Boundary Handling (CP01-04)

- The boundary is read through the sanctioned public API: `accountBook.getOpeningBalance().getStartDate()` (AccountBookService's public read; no store access).
- `F1PeriodSummaryPayload` now carries the **actual** `openingBalanceStartDate` field; `F1AvailableBalancePayload.periodScopeNote` embeds the actual date (test asserts both against `f1.book().getOpeningBalance().getStartDate()`).
- The four summary cases are implemented distinctly: (1) no month rows → MISSING "No F1 transaction evidence for period X"; (2) all rows SAVINGS_INTEREST → INSUFFICIENT with the count; (3) rows exist but all precede the boundary → **MISSING with the explicit boundary reason including the date** (test `preOpeningOnlyPeriodIsMissingNeverZeroed` seeds a pre-boundary transaction and asserts the reason); (4) eligible rows → F1's calculate() verbatim. An evidence-free period is never reported as zero income/expenses.
- OPENING_BALANCE remains excluded as a family.

## 7. Frequency Verification Evidence (CP01-05)

**Evidence inspected:** `DebtCommitmentService.add(...)` accepts frequency as a free `String` (no validation beyond the model's non-blank check); `DebtCommitment` is a record with `String frequency` — no enum; the F1 specification documents "Billing Frequency … weekly, monthly, yearly or **user-defined interval**" and "Monthly Commitment … frequency … retained separately" — i.e., **free-form by design**, with no authoritative value list and no owner-confirmed vocabulary.

**Conclusion:** no frequency is verifiable, including "MONTHLY" — my previous MONTHLY-canonical treatment was a guess from the test fixture. Corrected: every commitment yields INSUFFICIENT with the raw value preserved and quoted in the reason ("frequency \"X\" is unverified: F1 defines no authoritative frequency vocabulary (free string); no value is treated as canonical"). No vocabulary introduced, nothing normalised. The corrected test `everyCommitmentFrequencyIsUnverifiedWithoutAuthoritativeVocabulary` pins both a "MONTHLY" and an "irregular" commitment to INSUFFICIENT with raw values disclosed and identity provenance preserved.

**Limitation for owner:** a frequency vocabulary, if desired for DCRI, needs Amzar's confirmation (carried from the original report §8; still open).

## 8. Corrected SAVINGS_INTEREST Tests (CP01-06)

**Verified fact:** no F1 service can persist a SAVINGS_INTEREST transaction — `TransactionValidator.validateSupportedStandardFlow` throws "Savings Interest requires its dedicated transaction flow", and no dedicated flow exists in F1 yet. The only sanctioned construction is the model constructor, exactly as F1's own `FinancialSummaryServiceTest` does.

The corrected tests seed a real model-constructed SAVINGS_INTEREST transaction into the shared in-memory store (test-only, mirroring F1's own test) and the adapter reads it through the public service:
- `summaryWithOnlySavingsInterestIsInsufficientWithRealEvidence` — one real interest transaction: capture evidence confirms the row exists (`role == "SAVINGS_INTEREST"` via F1_TRANSACTIONS); the summary is INSUFFICIENT; the **exact reason is asserted**: "All 1 transactions in period {month} are SAVINGS_INTEREST; F1 cannot produce a summary slice for them".
- `mixedValidAndSavingsInterestTransactions` — valid + interest: the **original transaction capture preserves the interest row** (asserted), the summary excludes it before `calculate()` (excludedSavingsInterestCount = 1, sourceTransactionCount = 1, income = the valid row only).
- Retained: `summaryWithNoPeriodTransactionsIsMissingNeverZeroed` (no original transactions) and the new `preOpeningOnlyPeriodIsMissingNeverZeroed` (pre-opening-only).

## 9. Defensive-Copy Test Results (CP01-07)

`F1AvailableBalancePayload` and `F1SavingsPayload` now clone in the compact constructor and return clones from their array accessors (matching the WP06-02B `EvidenceResult` convention; null input normalises to an empty array). Audit of all other F1 payload records: **no other F1 payload carries an array field** (the other seven are scalar/BigDecimal/LocalDate/String records).

Tests: `availableBalancePayloadDefendsAgainstCallerMutation` and `savingsPayloadDefendsAgainstCallerMutation` prove all three required properties — (1) caller-array mutation does not change the payload, (2) accessor-array mutation does not change the payload, (3) repeated access returns safe data; plus the null-input normalisation case.

## 10. Test Results (exact)

- **Focused:** `Wp0603F1EvidenceAdapterTest` — **29 tests, 0 failures, 0 errors, 0 skipped** (20 before CP-01; +9 net: real-SAVINGS_INTEREST ×2, pre-opening ×1, month-leak ×1, one-capture ×1, no-month-stamp ×1, adjustment-dependency ×2, defensive copies ×2; the old placeholder interest test and MONTHLY-canonical frequency test replaced).
- **WP06-02B/02C regression:** `Wp0602BRetrievalContractTest` **52/52**, `Wp0602CF2EvidenceAdapterTest` **35/35** — F2 behaviour preserved.
- **Full suite** (after `target/` purge + `mvnw clean test`): **BUILD SUCCESS — 551 tests, 0 failures, 0 errors, 0 skipped** (542 before CP-01; +9).
- **Collections compliance:** grep over `advisor/` production for Collections/`Arrays.copyOf`/`.stream()`: **no matches** (exit 1).

## 11. Scope Restrictions Confirmation

No F1 source modified; no approved contract redesigned (the `F1PeriodSummaryPayload` field addition and payload defensive copies are additive contract corrections within the corrective scope, in the same spirit as the approved WP06-02B-CR pattern); no approved specifications changed; no WP06-04 work; no Git operations; no new project-level decisions (frequency vocabulary remains an open owner item, not decided here); no unrelated refactoring. All nine families, eight owner decisions, and Clarifications A/B are preserved.

One implementation note: the corrected `debtCommitments()` marks **all** commitments INSUFFICIENT (per CP01-05). The commitment records themselves remain retrievable with identity provenance; when an owner-confirmed frequency vocabulary arrives, per-value availability can be restored without contract change.

---
*CP-01 is not declared accepted. Stopping per the work order — awaiting Khairul's review.*
