# WP06-03-TP-01 — F1 Integration Readiness & Contract Inspection Report
**Task:** READ-ONLY inspection & planning (ACCEPTED; §8 owner decisions APPROVED; clarifications A/B resolved in addendum) · **Feature:** 3 — Financial Advisor · **Prepared for:** Khairul — Feature 3 Owner
**Branch:** `feat/f3-core-foundation` @ `9fd6f62` (working tree: WP06-02C deliverables untracked, preserved; one modified report — owner's own file states, untouched). No source modified, no implementation, no Git operations.

---

## 1. Executive Verdict

**READY WITH CONDITIONS.** F1 exposes everything F3's evidence families need through public, read-safe service methods — no F1 modification is required for reads. The structural weaknesses are known and bridgeable: **F1 has no status/availability vocabulary, no revision tracking, and no change notifications** (except the debt-account audit trail); absence is represented by empty arrays/nulls and "not loaded" by `IllegalStateException`. The F1 adapter must therefore construct availability and currentness evidence itself from structural facts (service readiness, record presence, verification dates), without fabricating statuses, and must **not claim currentness for F1 evidence** — matching the F2 precedent where currentness is likewise not fully provable.

## 2. Actual F1 Public API Inventory (verified in source, working tree)

**Read methods relevant to F3 evidence** (all return defensively-copied arrays/immutable objects; none write files; all except AccountBookService/RefundService guard with `requireReady()` → `IllegalStateException` with per-service messages):

| Service | Public read signature | Notes |
|---|---|---|
| `TransactionService` | `Transaction[] getAll()`; `Transaction findById(String)` | 7-dependency constructor; ready-guard `"Load existing data or confirm a new empty history first."` |
| `AccountBookService` | `OpeningBalance getOpeningBalance()`; `BigDecimal currentAvailableBalance(Transaction[])`; overload with `FinancialAdjustment[]`; `AccountBookEntry[] getStatement(...)`; `YearMonth[] getAvailableMonths(YearMonth)`; `AccountBookPage getPage(...)` | No ready-guard; ctor `(Supplier<OpeningBalance>)` gives live view; `OpeningBalanceService.accountBookService()` (L52) is the sanctioned factory |
| `SavingsService` | `getEmergencyBalance()`, `getUnallocatedBalance()`, `getTargetBalance(String)`, `getTargetRemaining(String)`, `getTargetAchievementPercent(String)`, `getTotalActualSavings()`, `SavingsTarget[] getTargets()`, `SavingsMovement[] getMovements()` | Balance getters trigger in-memory `refreshBalances()` (no file writes); ready-guard `"Load existing savings or confirm initial savings setup first."` |
| `DebtAccountService` | `DebtAccount[] getAll()`; `DebtHistoryEntry[] getHistory()` | The **only** family with an audit trail (see §5) |
| `DebtCommitmentService` | `DebtCommitment[] getAll()` | Validated against referenced accounts at load |
| `DebtPaymentAllocationService` | `DebtPaymentAllocation[] getAll()` | |
| `SubscriptionService` | `Subscription[] getAll()`; `SubscriptionReminder[] reminders(LocalDate today, int leadDays)` | `reminders` is forward-looking only (ACTIVE subs, `[today, today+leadDays]`); no overdue concept |
| `FinancialSummaryService` | `FinancialSummary calculate(YearMonth, Transaction[])` | **Throws `IllegalArgumentException("Savings Interest is not yet supported in this summary slice.")` on ANY SAVINGS_INTEREST transaction in the input array** — even outside the period; F3 must filter the role before calling. Period filter skips pre-opening and out-of-period rows silently. `availableBalance`/`totalActualSavings` are current-position, not period values. |
| `OpeningBalanceService` | `OpeningBalance loadExisting()`; `getOpeningBalance()`; `accountBookService()` factory | Guard `"Opening balance has not been initialized."` |
| `RefundService` | **No read API.** Write-only (add/edit/delete refund transactions) | Refunds must be derived by F3 from `TransactionService.getAll()` filtering `role == REFUND` + `getRelatedTransactionId()` |
| `PayLaterInstallmentService` | `PayLaterInstallment[] getAll()`; `ArrearsAssessment assessArrears(String id, LocalDate asOf, LocalDate paymentsCompleteThrough)` | Pure read; BNPL-only; INSUFFICIENT_EVIDENCE gating (see §4) |
| `CategoryService` | **No public read methods.** Reads live on `CategoryStore` (`getIncomeCategories/getExpenseCategories/getCustomCategories`) — but CategoryStore is not part of the service surface | F3 gets transaction categories from `Transaction.categoryId` strings; category detail would need CategoryService read access (§8 decision) |
| `FinancialAdjustmentService` | `FinancialAdjustment[] getAll()`; `BigDecimal currentAvailableBalance(Transaction[])`; `currentSavingsBalance(bucket, targetId)` | |

**Composition root status:** `SmartSttudentBudgetTracker.java` (the only `main`) **does not wire the services** — wiring exists only in tests. WP06-03's adapter will need the caller (future application layer) to pass already-constructed, already-loaded services; the adapter itself must never call `loadExisting`/`initializeEmpty` (those write files).

## 3. Evidence-Family-to-F1-Source Mapping

New F1 evidence families will be needed (the WP06-02B `EvidenceFamily` enum covers F2 scope; F1 families are additive — enum extension is an F3-owned contract change requiring owner approval per "Do not modify WP06-02B"):

| Proposed F1 family | F1 public source | F3 evidence slots served | Availability semantics |
|---|---|---|---|
| TRANSACTIONS | `TransactionService.getAll()` (filter type/role/period in adapter) | ETIR (TI, GE, R), AME, NCF context | Array presence = AVAILABLE; SAVINGS_INTEREST rows must be filtered by the adapter before any `FinancialSummaryService` use |
| AVAILABLE_BALANCE | `AccountBookService.currentAvailableBalance(Transaction[], FinancialAdjustment[])` | ESC context, ABC context | Current-position value; requires transactions+adjustments arrays supplied (snapshot semantics, see §5) |
| SAVINGS | `SavingsService.getEmergencyBalance/getTotalActualSavings/getTargets/getMovements` | ESC (liquid ES, actual ES), ESA | Balance getters require ready SavingsService; movements have no IDs → identityless provenance |
| DEBT_ACCOUNTS | `DebtAccountService.getAll()` (+ `getHistory()` for audit) | ODTI (outstanding per account, CLOSED/ARCHIVED excluded per F1 §22.7), DCRI scope | Record presence = AVAILABLE; `currentOutstanding` may be null (with `balanceContext`) → INSUFFICIENT, not zero |
| DEBT_COMMITMENTS | `DebtCommitmentService.getAll()` | DCRI (monthly commitments) | Free-string frequency + nullable dueDate — see §6 transformations |
| DEBT_PAYMENT_ALLOCATIONS | `DebtPaymentAllocationService.getAll()` | PAS payment evidence, ODTI reconciliation | Dangling transactionId possible after physical transaction deletes (§5) |
| PAYLATER_INSTALLMENTS | `PayLaterInstallmentService.getAll()` + `assessArrears(...)` | PAS DPD evidence for BNPL (BLOCKED basis decision pending, ARCHITECTURE §7) | `assessArrears` returns INSUFFICIENT_EVIDENCE unless `paymentsCompleteThrough == asOf` AND `outstandingVerifiedAsOf == asOf` — a built-in sufficiency gate F3 must surface, not bypass |
| SUBSCRIPTIONS | `SubscriptionService.getAll()` | D9 guidance context (recurring-commitment forecast) | ACTIVE/PAUSED/CANCELLED statuses; forward-looking reminders only |
| OPENING_BALANCE | `OpeningBalanceService.getOpeningBalance()` / `AccountBookService.getOpeningBalance()` | Period start boundary, ESC baseline | Guard = not-initialized → UNAVAILABLE with reason |

Aggregate evidence (total income/expenses for a period) is served through TRANSACTIONS + adapter-side period filtering, **or** `FinancialSummaryService.calculate` after the adapter removes SAVINGS_INTEREST rows — using F1's own aggregation where possible is preferable (contract-following); the adapter must document which path it takes (§8 decision).

## 4. Available Data vs Unavailable Data (F1 semantics, precisely)

- **No availability vocabulary exists in F1.** Absence of records = empty array / null; missing file = `IOException` at load time; service not loaded = `IllegalStateException` (ready-guards). The adapter must map: ready-guard failure → `UNAVAILABLE` retrieval issue (reason preserved — per WP06-02C pattern, this is an integrity/setup fault, so `StateIntegrityException` is the candidate for guard violations, or a `RetrievalIssue` for "service not wired"); empty array → **MISSING** (family genuinely empty), never zero; null `find` result → MISSING item.
- **Null-within-record is meaningful:** `DebtAccount.currentOutstanding == null` (both outstanding fields null together) = no verified balance → INSUFFICIENT, never 0.00; `DebtCommitment.dueDate == null` = missing due date (PAS cannot compute DPD for that obligation); `PayLaterInstallment.outstandingVerifiedAsOf == null` = unverified outstanding.
- **Completeness gating is built into one place only:** `assessArrears` returns `INSUFFICIENT_EVIDENCE` with strict same-date verification — F3 must propagate this as INSUFFICIENT, never as NO_ARREARS.
- **`FinancialSummaryService.calculate`** silently skips pre-opening and out-of-period rows — the adapter cannot use it blindly for period evidence without acknowledging the skip semantics.

## 5. Source Ownership, Lifecycle & Currentness Capabilities/Limitations

**Ownership:** all families above are F1-owned; F3 reads only through public services; store classes (`com.errorocc8...store`) are NOT accessed (category detail being the one open seam, §8).

**Lifecycle (verified per family):**
- Transactions: **physical delete** (blocked when refunds/allocations linked) — a referenced transaction can disappear; snapshot provenance must tolerate dangling IDs.
- Savings targets: logical archive (`active=false` + residual-balance movement).
- Custom categories: logical archive; standard categories immutable.
- Debt accounts: logical OPEN/CLOSED/ARCHIVED via confirmed status change.
- Payment allocations: **physical delete**.
- Subscriptions: logical PAUSED/CANCELLED.
- Commitments/installments/adjustments: no delete.

**Revision/currentness — the core limitation (verified by exhaustive grep):** F1 has **no revision counters, no lastModified (except `DebtAccount.lastUpdatedDate`), no listeners/notifications anywhere.** The only real currentness evidence:
1. `DebtAccount.lastUpdatedDate` + append-only `DebtHistoryEntry` audit (`CREATED/DETAILS_UPDATED/OUTSTANDING_UPDATED/STATUS_CHANGED`, per-account monotonic sequence) — **debt accounts only**.
2. Pull-based freshness by design: `TransactionService` consults `Supplier` snapshots at every validation; `SavingsService` recomputes on each query. So values are always computed from current in-memory state — but there is **no way for F3 to detect that a transaction changed since capture**.

**Consequence for the adapter:** for F1 evidence, capture-time revision IDs are unavailable except for debt accounts (where `lastUpdatedDate` can serve as a change token). Every other F1 item's provenance will be **identityless-revision** (entity ID present, revisionId null = "currentness unproven"), exactly the honest posture the F2 CR-04-FINAL correction established. No completeness of staleness detection is claimable. This matches ARCHITECTURE §8 D5/D6/D7 (evidence-completeness attestation and notification mechanism both `PENDING_CONFIRMATION`/TBD with Amzar).

## 6. Required F3 Transformations (all inside the F1 adapter, no F1 changes)

1. **Transaction role/type filtering and period slicing** from raw `getAll()` arrays (the only sanctioned read) — including refund linkage derivation (`role == REFUND && relatedTransactionId`), since RefundService has no read API.
2. **SAVINGS_INTEREST filtering** before any `FinancialSummaryService.calculate` call (it throws otherwise).
3. **Outstanding-debt aggregation** (sum of `currentOutstanding` over OPEN accounts; CLOSED/ARCHIVED excluded) — no aggregate API exists; F3 must sum and mark INSUFFICIENT if any OPEN account lacks a verified balance (Contracts §5.3: no partial ODTI).
4. **Monthly-commitment aggregation** with free-string `frequency` parsing — the vocabulary is undefined (values like "MONTHLY"?); the adapter must either treat unparseable frequencies as INSUFFICIENT or receive an owner-approved vocabulary (§8 decision; do not guess silently).
5. **Availability mapping:** ready-guard `IllegalStateException` → `UNAVAILABLE` + reason (or `StateIntegrityException` for guard violations during retrieval — pattern decision, §8); empty arrays → MISSING; null-within-record → INSUFFICIENT with the record's null field named.
6. **DPD derivation for BNPL obligations** (F3 computes DPD itself per ARCHITECTURE §7) from `PayLaterInstallment.dueDate` + `assessArrears` outputs, honouring the INSUFFICIENT_EVIDENCE gate.

## 7. Proposed F1 Adapter Architecture (PROPOSED — no implementation)

`F1EvidenceAdapter implements Feature3EvidenceRetriever` in `advisor/integration/` (the existing empty `advisor/integration/feature1/` placeholder can host it or be removed — owner's call):

- **Constructor:** takes only the already-loaded F1 service objects it needs (per-family, minimal): `TransactionService`, `AccountBookService` (or `OpeningBalanceService`), `SavingsService`, `DebtAccountService`, `DebtCommitmentService`, `DebtPaymentAllocationService`, `SubscriptionService`, `PayLaterInstallmentService` (nullable-optional per scope, since not every assessment needs all). The adapter **never** calls `loadExisting`/`initializeEmpty` (write paths). Null-service = that family's retrieval is UNAVAILABLE-with-reason.
- **Follows the accepted WP06-02C patterns:** verbatim consumption (no recomputation of F1-owned values — with the noted exception that aggregates F1 does not expose, like outstanding-debt sums, are computed by F3 with explicit disclosure), typed `EvidencePayload` records per family (new payload types alongside the F2 set), CR-03-style single-month enforcement for period-scoped F1 families, CR-01-style empty-family disclosure, CR-02-style `StateIntegrityException` on integrity faults, provenance all-or-nothing identity with revisionId present **only** for debt accounts (lastUpdatedDate as change token — semantics to be owner-confirmed, §8).
- **No Java Collections; plain arrays; exact-size copies.**

## 8. Contract Incompatibilities and Unresolved Decisions (owner)

1. **EvidenceFamily extension (BLOCKING for implementation):** the WP06-02B enum lists F2 families only. F1 families (TRANSACTIONS, SAVINGS, DEBT_ACCOUNTS, DEBT_COMMITMENTS, DEBT_PAYMENT_ALLOCATIONS, PAYLATER_INSTALLMENTS, SUBSCRIPTIONS, AVAILABLE_BALANCE, OPENING_BALANCE…) are additive enum values — technically an F3-owned contract change; work order says "Do not modify WP06-02B", so **owner approval for the enum extension is required before WP06-03 implementation**.
2. **Payload types for F1 families** (new `EvidencePayload` records) — same approval stream.
3. **Category detail access:** `CategoryService` has no public reads; the category list lives on `CategoryStore`. Options: (a) F3 works with `Transaction.categoryId` strings only (category *names* not needed by any current F3 indicator — recommendation); (b) Amzar adds a read method. Recommendation: (a).
4. **Aggregate computation ownership:** for period income/expense totals, use `FinancialSummaryService.calculate` (F1's own aggregation, after SAVINGS_INTEREST filtering — recommendation) vs adapter-side summation. For outstanding debt and monthly commitments, F3 must aggregate (no F1 API) — disclosed as F3-computed.
5. **Frequency vocabulary** for DebtCommitment/Subscription (free strings): owner/Amzar confirmation of the legal values, or INSUFFICIENT-on-unparseable policy.
6. **Debt `lastUpdatedDate` as change token:** F3 may treat a change in `lastUpdatedDate` (or a new `DebtHistoryEntry` sequence) as staleness evidence for debt-account evidence. Semantics owner-confirmed? (Recommended: yes, use it, documented.)
7. **Ready-guard failure representation:** `RetrievalIssue` (service-not-wired is a retrieval-level condition) vs `StateIntegrityException`. Recommendation: `RetrievalIssue` when the service reference is absent by design; `StateIntegrityException` when a wired service throws its ready-guard mid-retrieval (an integrity fault).
8. **Composition root:** someone must wire and load F1 services before F3 retrieval. Currently only tests do this. This is an application-layer (WP06-04+) obligation; flagged, not solved.

## 9. Exact Files Inspected (evidence base)

Services (14): `service/{TransactionService, AccountBookService, SavingsService, DebtAccountService, DebtCommitmentService, DebtPaymentAllocationService, SubscriptionService, FinancialSummaryService, OpeningBalanceService, RefundService, FinancialAdjustmentService, PayLaterInstallmentService, CategoryService, TransactionValidator}.java`
Models (33): `model/{Transaction, TransactionType, TransactionRole, PaymentMethod, Category, StandardCategory, CustomCategory, SavingsTarget, SavingsMovement, SavingsMovementType, SavingsTargetOpeningAllocation, DebtAccount, DebtAccountStatus, DebtCategory, DebtHistoryEntry, DebtCommitment, DebtPaymentAllocation, PayLaterInstallment, ArrearsAssessment, ArrearsStatus, Subscription, SubscriptionStatus, SubscriptionReminder, OpeningBalance, FinancialAdjustment, AdjustmentEntry, AdjustmentBucket, FinancialSummary, AccountBookEntry, AccountBookFilter, AccountBookPage, QuickAddKeywordMapping, QuickAddPreview}.java`
Stores (18): `store/{TransactionStore, SavingsStore, DebtAccountStore, DebtCommitmentStore, DebtPaymentAllocationStore, PayLaterInstallmentStore, SubscriptionStore, FinancialAdjustmentStore, CategoryStore, TransactionFileStore, SavingsFileStore, DebtAccountFileStore, DebtCommitmentFileStore, DebtPaymentAllocationFileStore, PayLaterInstallmentFileStore, SubscriptionFileStore, CategoryFileStore, FinancialAdjustmentFileStore, OpeningBalanceFileStore}.java`
Plus: `SmartSttudentBudgetTracker.java` (composition root), `advisor/integration/*` (existing contracts), `budgetplanner/integration/F2ReadAdapter.java` (pattern reference), and the WP06-02C deliverables for pattern continuity. Two read-only exploration agents performed the sweeps; their quoted line numbers back every conclusion above.

## 10. Readiness Verdict

**READY WITH CONDITIONS.** The F1 public surface suffices for every F3 evidence family without F1 changes. Conditions before implementation: (1) owner approval of the `EvidenceFamily`/payload extension (decision §8.1–2); (2) decisions §8.3–7 (category access, aggregate ownership, frequency vocabulary, debt change-token, guard representation); (3) acknowledgement that F1 currentness detection is limited to debt accounts — F1 evidence currentness is otherwise unproven by design, to be disclosed truthfully rather than masked. No blocker requires modifying F1.

---
*Inspection and planning only — no F1/WP06-02B/WP06-02C files modified, no implementation begun, no Git operations. Stopping per the stop condition: awaiting Khairul's review and approval before any WP06-03 implementation.*

---
---

# Addendum — Owner Decisions (APPROVED) and Targeted Clarifications

## Owner decisions on §8 (all APPROVED by Khairul)

| # | Decision (as approved) | Implementation consequence |
|---|---|---|
| 1 | Additive F1 `EvidenceFamily` and typed payload extensions approved; every existing WP06-02B/F2 contract preserved unchanged | New enum values + new payload records; no F2 value renamed or removed |
| 2 | Transaction category ID strings only; no CategoryStore/CategoryService changes | No category-name resolution in the adapter; `Transaction.categoryId` carried verbatim |
| 3 | `FinancialSummaryService.calculate()` used for period income/expense, with ALL SAVINGS_INTEREST transactions filtered before the call; original transaction evidence preserved separately | Adapter filters by role first, retains the unfiltered capture for provenance; the throw condition is never reached |
| 4 | F3 may aggregate outstanding debt and monthly commitments (no F1 aggregate API); any unverified OPEN debt balance ⇒ outstanding-debt aggregate INSUFFICIENT | Aggregation disclosed as F3-computed; verified = `currentOutstanding != null`; one unverified OPEN account poisons the whole aggregate (Contracts §5.3 no-partial-ODTI) |
| 5 | Unknown/unverified `DebtCommitment.frequency` values ⇒ INSUFFICIENT; no invented vocabulary | The adapter treats any frequency it cannot confirm as INSUFFICIENT-with-reason; never guesses |
| 6 | Per-account latest `DebtHistoryEntry.sequence` used as a debt change token **only if** all relevant mutations are demonstrably recorded; `lastUpdatedDate` corroborating only; no universal F1 revision-tracking claim | Debt provenance carries the sequence as the revision value, documented as family-scoped; all other F1 families stay revision-null (currentness unproven) |
| 7 | Missing optional service reference ⇒ RetrievalIssue/UNAVAILABLE; a wired service failing its ready guard ⇒ `StateIntegrityException`; no broad `IllegalStateException` swallowing | Exactly the WP06-02C pattern; `IllegalStateException` propagates unless it is a recognised ready-guard from a wired service |
| 8 | Composition root constructs and loads F1 services; the adapter receives ready services and NEVER calls `loadExisting`/`initializeEmpty` | Adapter constructor takes ready services; readiness failures of wired services are integrity faults (per 7) |

## Clarification A — FinancialAdjustment dependency (RESOLVED: supporting dependency, not a family)

**Verified role:** `FinancialAdjustmentService.getAll()` returns confirmed manual balance/savings corrections (`FinancialAdjustment` records with `AdjustmentEntry` deltas in `AdjustmentBucket` groups). Their **only** effect on F3-relevant evidence is through `AccountBookService.currentAvailableBalance(Transaction[], FinancialAdjustment[])` — adjustments with `AdjustmentBucket.AVAILABLE_BALANCE` entries participate in the running balance; savings-bucket adjustments affect `currentSavingsBalance` (a method F3 does not currently consume). They do not affect transactions, savings base balances, debt, or subscriptions.

**Recommendation: AVAILABLE_BALANCE is a separate EvidenceFamily, and FINANCIAL_ADJUSTMENTS is NOT a separate family — it is an explicitly represented supporting dependency of AVAILABLE_BALANCE.** Rationale:

1. Adjustments are consumed only as an input to F1's own `currentAvailableBalance` computation; exposing them as independently retrievable F3 "evidence" would invite recomputation of F1-owned balance semantics (Contracts §6.3/§10.3 analogues) and create a second truth surface.
2. The F1_AVAILABLE_BALANCE family payload therefore carries: the authoritative balance value, the capture facts, and a **supporting-dependency block** — adjustment count and the consumed adjustment record IDs (from `FinancialAdjustmentService.getAll()`) — so provenance is complete without granting F3 recomputation authority.
3. **Provenance:** each consumed adjustment carries its real record ID (`FinancialAdjustment.id`) → identity-bearing provenance captured at retrieval; the balance fact itself is computed by F1 from transactions + adjustments + opening balance, so the balance item's own provenance is identityless-revision with dependency IDs disclosed in the payload.
4. **Currentness:** adjustments are add-only with no revision fields (verified grep) — consumed-adjustment provenance is captured-at-retrieval; the balance is always computed from current in-memory state (pull freshness), so the value is current as of retrieval but no cross-capture change detection exists. Currentness-unproven across captures, disclosed as such.

## Clarification B — PayLater DPD completeness (RESOLVED: no authoritative evidence exists)

**Verified findings:**

1. `assessArrears(id, asOfDate, paymentsCompleteThrough)` (PayLaterInstallmentService, L20) treats `paymentsCompleteThrough` as a **caller-supplied attestation** — the gate demands `paymentsCompleteThrough.equals(asOfDate)` AND `item.outstandingVerifiedAsOf().equals(asOfDate)`.
2. **No F1 source produces `paymentsCompleteThrough` evidence.** Exhaustive search: `DebtPaymentAllocation` (id, transactionId, debtAccountId, installmentId, amount) has **no date field**; there is no payment-event ledger, no "payments recorded through" record, and no derived completeness signal anywhere in F1's model/store/service layers. `assessArrears` has **zero production callers** (grep: only tests invoke it). The parameter exists for a future F1 capability consistent with the model's "payment events do not change balances automatically" design.
3. Therefore any F3 use of `asOf` as `paymentsCompleteThrough` would fabricate the completeness attestation — prohibited by the owner's instruction and by the no-fabrication rules.

**Adapter design (per the owner's instruction):**

- PAYLATER_INSTALLMENTS remains a supported family: `PayLaterInstallmentService.getAll()` provides the full instalment records (amounts, dueDate, verified outstanding, verification date, note) — real evidence, real IDs, identity-bearing provenance.
- DPD/arrears **assessment** is returned as INSUFFICIENT with the precise reason: "F1 exposes no authoritative paymentsCompleteThrough evidence; arrears assessment requires owner-feature capability not yet available (ARCHITECTURE §7 BLOCKED item)." `assessArrears` is **not called** with fabricated inputs.
- The instalment record carries the honest `outstandingVerifiedAsOf` — F3 can use verification dates as corroboration and compute nothing beyond what the evidence supports.
- When F1 later exposes payment-completeness evidence (Amzar), the adapter can call `assessArrears` truthfully; the payload shape anticipates this without change.

## Updated proposed family/payload inventory (post-decision, PROPOSED for implementation)

| Family (new enum values) | Payload record (new) | Provenance | Key semantics |
|---|---|---|---|
| F1_TRANSACTIONS | `F1TransactionPayload(id, date, description, amount, type, role, categoryId, relatedTransactionId)` | id = `TXN-…` identity-bearing; revisionId null | Filtered views (period/type/role incl. refund linkage) from one verbatim capture; SAVINGS_INTEREST preserved in capture, excluded from summary calls (decision 3) |
| F1_AVAILABLE_BALANCE | `F1AvailableBalancePayload(balance, asOfCapturedAt, adjustmentIds[], adjustmentCount)` | identityless-revision + dependency IDs in payload | Supporting dependency per Clarification A; value from `currentAvailableBalance(transactions, adjustments)` |
| F1_SAVINGS | `F1SavingsPayload(emergencyBalance, totalActualSavings, targetIds[], movementCount)` | target ids identity-bearing; movements identityless (no IDs in F1) | Balances from `SavingsService` getters (in-memory refresh, no writes) |
| F1_DEBT_ACCOUNTS | `F1DebtAccountPayload(id, category, status, baselineOutstanding, currentOutstanding, balanceContext, lastUpdatedDate)` | id identity-bearing; revision = latest `DebtHistoryEntry.sequence` (decision 6, family-scoped token) | CLOSED/ARCHIVED excluded from aggregates; null outstanding ⇒ INSUFFICIENT, never zero |
| F1_DEBT_COMMITMENTS | `F1DebtCommitmentPayload(id, debtAccountId, amount, frequency, dueDate, effectiveFrom, effectiveTo)` | id identity-bearing; revisionId null | Unverified/unknown frequency ⇒ INSUFFICIENT (decision 5); nullable dueDate preserved |
| F1_DEBT_PAYMENT_ALLOCATIONS | `F1DebtPaymentAllocationPayload(id, transactionId, debtAccountId, installmentId, amount)` | id identity-bearing; revisionId null | Dangling transactionId tolerated (physical deletes), disclosed |
| F1_PAYLATER_INSTALLMENTS | `F1PayLaterInstallmentPayload(id, debtAccountId, amount, dueDate, outstandingAmount, outstandingVerifiedAsOf, verificationNote)` | id identity-bearing; revisionId null | DPD assessment INSUFFICIENT with reason (Clarification B); no fabricated paymentsCompleteThrough |
| F1_SUBSCRIPTIONS | `F1SubscriptionPayload(id, name, expectedAmount, frequency, nextRenewalDate, status, trialEndDate)` | id identity-bearing; revisionId null | Guidance context (D9); ACTIVE/PAUSED/CANCELLED preserved |

All payloads: plain records, no Collections, verbatim F1 values, nullability preserved (null = not supplied, never zero). Provenance follows the WP06-02B all-or-nothing identity rule; revisionIds are populated only where a demonstrable, family-scoped change token exists (debt accounts only, per decision 6).

## Source references supporting this addendum

- `service/PayLaterInstallmentService.java` L20 (`assessArrears` gate — caller-supplied completeness attestation); `model/DebtPaymentAllocation.java` L8 (no date field); zero production callers of `assessArrears` (grep across src/main and src/test); no `paymentsCompleteThrough` evidence source anywhere in model/store/service.
- `service/FinancialAdjustmentService.java` L14–16 (`currentAvailableBalance` delegation, `currentSavingsBalance`); `model/FinancialAdjustment.java` (id-bearing, add-only, no revision fields); `service/AccountBookService.java` L41–52 + private `statement()` L176–229 (adjustments affect the balance only via AVAILABLE_BALANCE entries).
- Decision 6 evidence: `service/DebtAccountService.java` (history recorded on every mutation: CREATED / DETAILS_UPDATED / OUTSTANDING_UPDATED / STATUS_CHANGED), `model/DebtHistoryEntry.java` (monotonic per-account sequence). Caveat recorded: history rows exist only in schema v2 files (legacy v1 lacks them) — the change token applies to v2-loaded data.

---
---

# Addendum 2 — Final Inventory Alignment (OPENING_BALANCE and FinancialSummary output)

## Decision 1 — OPENING_BALANCE: EXCLUDED as an EvidenceFamily

**Decision:** OPENING_BALANCE is **not** an F1 EvidenceFamily, and is not represented as a supporting dependency of another family. It is excluded, with the following rationale.

**Evidence-requirement analysis (against the verified F3 evidence slots and F1 API):**

1. No F3 indicator consumes the opening balance record itself. Every F3 slot that could plausibly need it is served by F1's own **computed** outputs:
   - Available Balance → `AccountBookService.currentAvailableBalance(...)` → family `F1_AVAILABLE_BALANCE` (F1 applies the opening balance internally in its running-balance computation, `statement()` L176–229).
   - Liquid Emergency Savings / Actual Savings → `SavingsService.getEmergencyBalance()` / `getTotalActualSavings()` → family `F1_SAVINGS` (the opening emergency/unallocated allocations are baked into F1's in-memory balance recomputation, `refreshBalances()`).
   - Period income/expense evidence → `FinancialSummaryService.calculate(...)` → new family `F1_PERIOD_SUMMARY` (the summary's period filter uses `OpeningBalance.startDate` internally).
2. Exposing the raw opening record would hand F3 the *inputs* of F1-owned balance computations. Under the contract-following principle (F2 precedent: never recompute owner-owned values), giving F3 the opening balance invites exactly the second-truth-surface recomputation the owner has prohibited. F3 consumes computed authoritative values, never their inputs.
3. The one informational property F3 does need — the period boundary below which F1 ignores transactions (`OpeningBalance.startDate`) — is documented as a **retrieval-scope caveat** on `F1_PERIOD_SUMMARY` and `F1_AVAILABLE_BALANCE` payloads (a note field), not as retrievable evidence. It describes F1's computation semantics; it is not a financial fact F3 assesses.

**Consequence:** if a future F3 requirement legitimately needs opening-balance facts (none in the approved specification today — spec §3.1–3.6 consume computed balances only), the family can be added additively without contract churn. Exclusion today prevents speculative evidence (WP06-02A: no fetch-everything; minimum retrieval).

**Source references:** `service/AccountBookService.java` `statement()` (opening balance consumed internally, pre-opening rows skipped); `service/SavingsService.java` `refreshBalances()` (opening savings allocations consumed internally); `service/FinancialSummaryService.java` `calculate()` (pre-opening rows silently skipped, `opening.getStartDate()` boundary); `model/OpeningBalance.java` (input record to those computations).

## Decision 2 — FinancialSummary output: new family `F1_PERIOD_SUMMARY`

**Decision:** `FinancialSummaryService.calculate()` output is represented as a new, separate family **`F1_PERIOD_SUMMARY`** with a typed payload carrying **only the period-scoped values** of the F1 summary. It is period-scoped (single F3 month per request, CR-03 rules apply).

**Exact F1 summary values exposed** (from `model/FinancialSummary.java` — the five period-scoped fields):

- `totalIncome` (period total income)
- `grossExpenses` (period gross expenses)
- `refundReceived` (period refunds received)
- `netExpenses` = max(0, gross − refunds) (F1-computed, consumed verbatim)
- `netCashFlow` = income + refunds − expenses (F1-computed, consumed verbatim)

**Explicitly NOT exposed in this payload:** `availableBalance` and `totalActualSavings` — the record's remaining two fields are **current-position values, not period values** (verified: `calculate()` fills them from live balance/savings state). Serving them through a period payload would misrepresent their semantics; they are served truthfully by `F1_AVAILABLE_BALANCE` and `F1_SAVINGS` respectively. The payload records this exclusion so no consumer mistakes the period family as providing them.

**Payload:** `F1PeriodSummaryPayload(period, totalIncome, grossExpenses, refundReceived, netExpenses, netCashFlow, sourceTransactionCount, excludedSavingsInterestCount)` — the last two fields are provenance-completeness disclosures (how many transactions fed the summary, how many were filtered out), not financial values.

**SAVINGS_INTEREST filtering (decision 3, applied here):** before calling `calculate(YearMonth, Transaction[])`, the adapter filters ALL `TransactionRole.SAVINGS_INTEREST` transactions out of the period's captured set — `calculate` throws `IllegalArgumentException("Savings Interest is not yet supported in this summary slice.")` on any such row (verified L41–42, checked before the date filter). The excluded count is disclosed in the payload; the **original unfiltered transaction evidence remains separately available through `F1_TRANSACTIONS`** (one verbatim capture feeds both families — no second retrieval, no divergence).

**Unavailable / unsupported handling:**
- A period whose filtered transaction set is **empty** yields a **MISSING** summary item with the reason "no F1 transaction evidence for period" — **not** the zeroed `FinancialSummary` F1 would return. Returning F1's zeroed output for an evidence-free month would violate "missing data is not zero" (BR-06): absence of transactions is missing evidence, not zero income/expenses. F3's assessment layer then handles MISSING per the normal sufficiency rules.
- The `calculate` throw condition is unreachable after filtering (no SAVINGS_INTEREST row remains). Any **other** `IllegalArgumentException` from a wired F1 service propagates unchanged per decision 7 (no broad swallowing); an unready service is a `StateIntegrityException` per decision 7.
- Provenance: identityless-revision (the summary is F1-computed, no record ID exists — none fabricated), with the source-transaction disclosures above.

**Source references:** `service/FinancialSummaryService.java` `calculate()` L32–53 (period filter, SAVINGS_INTEREST throw, classification, computed fields), `model/FinancialSummary.java` L8 (8-field record: five period-scoped + two current-position + period key), `model/TransactionRole.java` (SAVINGS_INTEREST).

## Revised complete F1 family/payload inventory (nine families)

| Family | Payload | Provenance | Availability/insufficiency semantics |
|---|---|---|---|
| F1_TRANSACTIONS | `F1TransactionPayload(id, date, description, amount, type, role, categoryId, relatedTransactionId)` | id = `TXN-…` identity-bearing; revisionId null | One verbatim capture; filtered views derived; refund linkage derived (no RefundService read API); SAVINGS_INTEREST rows present in capture, excluded from summary calls |
| F1_PERIOD_SUMMARY | `F1PeriodSummaryPayload(period, totalIncome, grossExpenses, refundReceived, netExpenses, netCashFlow, sourceTransactionCount, excludedSavingsInterestCount)` | identityless-revision + source-count disclosures | SAVINGS_INTEREST pre-filtered; empty period ⇒ MISSING (never zeroed output); current-position values deliberately excluded (served by the two families below) |
| F1_AVAILABLE_BALANCE | `F1AvailableBalancePayload(balance, asOfCapturedAt, adjustmentIds[], adjustmentCount, periodScopeNote)` | identityless-revision + dependency IDs | Supporting dependency: FinancialAdjustments (Clarification A); periodScopeNote discloses F1's opening-balance boundary semantics (Decision 1) |
| F1_SAVINGS | `F1SavingsPayload(emergencyBalance, totalActualSavings, targetIds[], movementCount)` | target ids identity-bearing; movements identityless | Balances via F1 getters (in-memory refresh, no writes) |
| F1_DEBT_ACCOUNTS | `F1DebtAccountPayload(id, category, status, baselineOutstanding, currentOutstanding, balanceContext, lastUpdatedDate, historySequence)` | id identity-bearing; revision = latest `DebtHistoryEntry.sequence` (decision 6; v2-schema caveat) | CLOSED/ARCHIVED excluded from aggregates; null outstanding ⇒ INSUFFICIENT, never zero |
| F1_DEBT_COMMITMENTS | `F1DebtCommitmentPayload(id, debtAccountId, amount, frequency, dueDate, effectiveFrom, effectiveTo)` | id identity-bearing; revisionId null | Unknown frequency ⇒ INSUFFICIENT (decision 5); nullable dueDate preserved |
| F1_DEBT_PAYMENT_ALLOCATIONS | `F1DebtPaymentAllocationPayload(id, transactionId, debtAccountId, installmentId, amount)` | id identity-bearing; revisionId null | Dangling transactionId tolerated and disclosed |
| F1_PAYLATER_INSTALLMENTS | `F1PayLaterInstallmentPayload(id, debtAccountId, amount, dueDate, outstandingAmount, outstandingVerifiedAsOf, verificationNote)` | id identity-bearing; revisionId null | DPD assessment INSUFFICIENT with reason (Clarification B); no fabricated paymentsCompleteThrough |
| F1_SUBSCRIPTIONS | `F1SubscriptionPayload(id, name, expectedAmount, frequency, nextRenewalDate, status, trialEndDate)` | id identity-bearing; revisionId null | Guidance context (D9); ACTIVE/PAUSED/CANCELLED preserved |

**Excluded (documented non-family):** OPENING_BALANCE — no F3 requirement consumes the record (Decision 1); its effects arrive inside F1's computed outputs. FINANCIAL_ADJUSTMENTS — supporting dependency of F1_AVAILABLE_BALANCE (Clarification A).

All nine families: additive enum values and payload records (owner decision 1); plain records; no Collections; verbatim F1 values; null = not supplied, never zero; WP06-02B/F2 contracts untouched.
