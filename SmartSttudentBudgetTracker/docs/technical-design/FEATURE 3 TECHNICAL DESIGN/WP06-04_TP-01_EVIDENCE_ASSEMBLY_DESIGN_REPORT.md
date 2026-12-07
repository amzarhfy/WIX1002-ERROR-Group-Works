# WP06-04-TP-01 — Evidence Assembly Technical Design & Readiness Report
**Task:** READ-ONLY technical design for `advisor/application/EvidenceAssembler` · **Feature:** 3 — Financial Advisor
**Prepared for:** Khairul — Feature 3 Owner · **Branch state:** `feat/f3-core-foundation` @ `9fd6f62`, working tree contains the accepted-but-uncommitted WP06-02C/03 deliverables (adapter sources modified per CP-01; reports untracked). No discrepancy from the accepted baseline found — the uncommitted files ARE the accepted implementations.
**Labelling:** EXISTING = implemented & verified · APPROVED = owner decision in force · PROPOSED = needs owner approval · BLOCKED = external dependency.

---

## 1. Executive Summary

The assembler is the first composition component: it converts retrieved `EvidenceResult`s into a validated `AssessmentInput`, and — in the same transaction — captures a snapshot through the EXISTING WP04 coordinator. The design is fully grounded in inspected source: every stage of the §16.2 pipeline maps onto an existing API (retrievers, Builder, `createAssessment`), and the atomicity boundary already exists (`Builder.build()` all-or-nothing; coordinator's PREPARED→COMMITTED→COMPLETED with in-memory publication only after completion).

**Three findings dominate the design:**

1. **The scoring pipeline does not exist.** `FinancialAssessmentResult` construction is manual (Wp04Fixtures is the only builder); nothing consumes `AssessmentInput` into a result — no scorer, no MnriCalculator (ARCHITECTURE §4.4 classes are PROPOSED). The assembler can therefore produce an `AssessmentInput` + snapshot with captured evidence, but the assessment-score step (spec §3.3) is **out of scope for WP06-04** and must be either deferred or separately authorised (decision D-3 below).
2. **Snapshot capture via the coordinator requires a `FinancialAssessmentResult`, not an `AssessmentInput`.** `createAssessment(FinancialAssessmentResult, AssessmentSnapshot, String)` is the only write path (EXISTING). Without a scorer, an honest snapshot-only capture is not possible through the existing contract — this is the single hard design gap (D-3).
3. **The 3-domain discrepancy is resolved and committed.** IA-F123-08 now reads "at least two eligible domains" in HEAD; only historical audit reports quote the old wording. No action needed (§3 of the matrix discussion).

**Verdict: READY WITH CONDITIONS** — implementable immediately for the assembly half (retrieval→`AssessmentInput`); the snapshot-capture half requires owner decision D-3 (scoring scope).

---

## 2. Source-Code Inventory and API Inspection (verified this task)

| Component | Exact API surface (inspected) | Status |
|---|---|---|
| `Feature3EvidenceRetriever` | `retrieve(EvidenceRequest): EvidenceResult` | EXISTING |
| `EvidenceRequest` | `(EvidenceFamily[], DataPeriod, String f2BudgetPeriodId, CategoryMappingQuery[])` — validated, defensive | EXISTING |
| `EvidenceResult`/`EvidenceItem`/`EvidenceProvenance`/payloads | as accepted (CP-01 semantics: F1_TRANSACTIONS/F1_PERIOD_SUMMARY month-scoped; current-position families unstamped; `SourceAvailability` incl. UNAVAILABLE; revision ids only F2-revisioned entities + F1 debt history sequence) | EXISTING |
| `F1EvidenceAdapter` ctor | `(TransactionService, FinancialSummaryService, AccountBookService, FinancialAdjustmentService, SavingsService, DebtAccountService, DebtCommitmentService, DebtPaymentAllocationService, PayLaterInstallmentService, SubscriptionService)` — 3 required, 7 optional; adjustments REQUIRED for F1_AVAILABLE_BALANCE | EXISTING |
| `F2EvidenceAdapter` ctor | `(F2ReadAdapter)` | EXISTING |
| `AssessmentInput.Builder` | 17 monetary slots × (value, AvailabilityStatus) + `mnri(MnriResult)` REQUIRED + `sources(SourceReference[])` REQUIRED; `checked()`: AVAILABLE⇒non-null/non-negative, non-AVAILABLE⇒null; defaults MISSING | EXISTING |
| `AssessmentTransactionCoordinator` | `createAssessment(FinancialAssessmentResult, AssessmentSnapshot, String): PersistedAssessmentRecord`; `updateSnapshotSourceStatus(...)`; `recoverAndLoad(): RecoveryResult`; ctor `(HistoryRepo, SnapshotRepo, WriteAheadJournal, IdCounterManager)` | EXISTING |
| `AssessmentSnapshot` ctor | 11 args: `(snapshotId, recordType="ASSESSMENT", sourceRecordIds[], generatedTimestamp, RelevantValues, DataPeriod, metricRuleVersion, aggregateSourceStatus, SourceReference[], snapshotPurpose, assessmentId)` — 1:1 sourceRecordIds↔sourceReferences, placeholder IDs overwritten by coordinator | EXISTING |
| `RelevantValues` ctor | `(SpendingEvidence, BudgetEvidence, SavingsEvidence, DebtEvidence, StabilityEvidence)` — all 5 groups mandatory, absences carried inside groups with statuses | EXISTING |
| `IdCounterManager` | `register("F3_ASSESSMENT","F3ASM",6)`, `register("F3_SNAPSHOT","F3SNP",6)` required before coordinator use; **no production registration site exists** (tests only) | EXISTING (registration is a composition-root task, D-4) |
| `FinancialAssessmentResult` ctor | manual 8-arg construction; FHS status derived from eligible-domain count; no scorer/factory exists | **GAP** (see D-3) |
| `advisor/service`, `advisor/validation`, `advisor/application` packages | empty/nonexistent | NOT APPLICABLE (future homes) |

**2-of-4 discrepancy audit (work order §3.A):** verified — the stale 3-domain wording exists nowhere in current document text; `INTEGRATION_ACCEPTANCE_CRITERIA.md:242` (IA-F123-08) is owner-corrected AND committed in HEAD; the only remaining references are historical audit quotes inside my own WP06-TP-01/TP-01A reports (correctly marked as historical). **The approved rule is 2-of-4 everywhere.** No document modification needed or performed.

---

## 3. Proposed Architecture and Component Responsibilities

**Package:** `com.errorocc8.smartsttudentbudgettracker.advisor.application` (matches ARCHITECTURE §4.3 layering; the `advisor/service`/`advisor/validation` empty dirs stay untouched).

**PROPOSED components (minimal — no new classes beyond these):**

| Component | Responsibility | Reuses |
|---|---|---|
| `EvidenceAssembler` | The orchestrator: request → retrieval → interpretation → Builder mapping → build → snapshot capture. Holds one `Feature3EvidenceRetriever` per source (F1 + F2). No formulas, no I/O beyond the retrievers/coordinator. | both adapters, Builder, coordinator |
| `EvidenceRequirement` (record/enumeration of requirements) | The minimum-retrieval specification: for each assessment operation scope, which families are REQUIRED / CONDITIONAL / CONTEXTUAL. Encoded as plain arrays; no per-family classes. | `EvidenceFamily` |
| `AssessmentStatusMapper` (static utility, PROPOSED) | The single authorised translation layer: `SourceAvailability` + retrieval issues → `AvailabilityStatus` per slot, preserving reasons. Pure functions; no state. | both vocabularies |

Deliberately NOT proposed: a second transaction coordinator, new exception types, a DTO layer between retrieval and Builder (the payloads already are the DTOs), any façade/outcome carrier (WP06-05 scope per ARCHITECTURE §4.3), any revision-capture persistence (D-2).

---

## 4. End-to-End Assembly Sequence (every stage names its exact API)

| Stage | Action | API used (exact) | Failure behaviour |
|---|---|---|---|
| 1 | Validate request: single-month DataPeriod (or explicit multi-month plan), non-null scope | `DataPeriod.getStartPeriod()/getEndPeriod()`, `EvidenceRequest` construction-time validation | `IllegalArgumentException` (external input) — nothing retrieved |
| 2 | Determine minimum evidence from the requirement set | `EvidenceRequirement` (PROPOSED) → `EvidenceFamily[]` | n/a (pure) |
| 3 | Build the `EvidenceRequest`s: one per month for month-scoped families; one for non-scoped; F2 request needs `f2BudgetPeriodId` derived from the same month key (CR-03 rule 2, APPROVED) | `new EvidenceRequest(...)` | construction-time validation |
| 4 | Retrieve: `f1Retriever.retrieve(...)` / `f2Retriever.retrieve(...)` (once per source per request) | `Feature3EvidenceRetriever.retrieve` | retrieval-level conditions are values (issues/UNAVAILABLE), NOT exceptions; `StateIntegrityException` only for integrity faults; exceptions propagate per WP05 |
| 5 | Validate identity/ownership: every consumed item's provenance must be `F1`/`F2` with all-or-nothing identity (already enforced by `EvidenceProvenance`); reject unknown owners | `EvidenceItem.provenance()` | `AdvisoryValidationException` (invalid external data at the boundary) |
| 6 | Interpret: `SourceAvailability` → slot statuses; `RetrievalIssue` reasons retained | `AssessmentStatusMapper` (PROPOSED) | statuses map, never fabricate |
| 7 | Sufficiency: per-indicator rule evaluation (§6 mapping) — e.g. MISSING TI ⇒ ETIR INSUFFICIENT_DATA slot | spec §3.3 rules (APPROVED) via mapper | status-level, not exceptions |
| 8 | Currentness: for entities WITH revision ids (F2 CategoryBudget/IncomeAllocation/BudgetCategory; F1 debt accounts) compare against caller-supplied expected revisions if provided (see §9) | provenance `revisionId()` | STALE downgrade; null ⇒ currentness-unproven (APPROVED semantics) |
| 9 | Period alignment (§7) | month-key discipline; current-position families carry no period (EXISTING semantics) | misalignment ⇒ `AdvisoryValidationException` |
| 10 | Map values/statuses into Builder slots | `AssessmentInput.Builder` methods (17 monetary + mnri + sources) | `checked()` rejects any inconsistency at construction |
| 11 | Build | `AssessmentInput.Builder.build()` | `IllegalArgumentException` ⇒ **abort before any snapshot** (atomicity §10) |
| 12 | Snapshot capture: build `RelevantValues` groups from the SAME evidence, placeholder `AssessmentSnapshot`, then `coordinator.createAssessment(result, snapshot, purpose)` — see D-3 for the `result` precondition | `AssessmentTransactionCoordinator.createAssessment` | coordinator's own PREPARED→COMMITTED→COMPLETED + candidate-array publication (EXISTING guarantees) |

Step 12 ordering note (APPROVED by spec §16.2 steps 5–6): calculation precedes persistence; the assembler's snapshot path runs only after build() succeeds.

---

## 5. Minimum Retrieval Matrix (spec §3.1–3.3 authority)

| Indicator / Domain | Required evidence | Owner | Evidence family | Eligibility / limitation |
|---|---|---|---|---|
| **ETIR** (SPENDING, calibrated) | TI, NE for the month | F1 | `F1_PERIOD_SUMMARY` | TI=0 or MISSING ⇒ INSUFFICIENT_DATA (spec §3.3); rows before opening boundary excluded by F1 (CP01-04) |
| **Spending Trend** (SPENDING, context) | current + previous complete-month ETIR | F1 | `F1_PERIOD_SUMMARY` × 2 months | two-month retrieval; both months must be AVAILABLE |
| **BUR** (BUDGET, calibrated) | aggregate eligible NE (F1), aggregate eligible monthly budgets (F2), exclusions | F1+F2 | `F1_PERIOD_SUMMARY` + `F2 AGGREGATE_BUR` | F2's own `computeAggregateBUR` is authoritative (Contracts §6.3); zero aggregate budget ⇒ not computable (INSUFFICIENT, never zero) |
| **BOF** (BUDGET, calibrated) | overrun category-months; eligible budgeted category-months | F2 | `BUDGET_UTILISATION` (+ per-month) | **BLOCKED**: "eligible complete category-month" definition undefined (ARCHITECTURE §8 D4) ⇒ slots stay MISSING ⇒ BOF INSUFFICIENT_DATA truthfully |
| **ESC** (SAVINGS, calibrated) | liquid emergency savings, AME | F1 | `F1_SAVINGS` + AME from NE history (F1_PERIOD_SUMMARY per month, up to 3) | AME = mean NE over up to 3 recent eligible months; eligible-month criterion **PENDING_CONFIRMATION** (Amzar); AME invalid ⇒ ESC not scored |
| **ESA** (SAVINGS, context) | actual emergency savings, emergency savings target | F1 | `F1_SAVINGS` | target evidence availability-dependent; context only |
| **DCRI** (DEBT, calibrated) | monthly debt commitments, MNRI | F1 | `F1_DEBT_COMMITMENTS` + MNRI (income) | **every commitment frequency is INSUFFICIENT per CP01-05** (no authoritative vocabulary) ⇒ DCRI INSUFFICIENT_DATA until owner/Amzar confirm vocabulary — BLOCKED (D-1); MNRI recurring-income mapping also PENDING_CONFIRMATION |
| **PAS** (DEBT, calibrated) | per-obligation DPD evidence (due dates, payment records, completeness) | F1 | `F1_PAYLATER_INSTALLMENTS` + `F1_DEBT_COMMITMENTS` (due dates) | **BLOCKED**: `paymentsCompleteThrough` evidence doesn't exist (Clarification B) ⇒ DPD assessment INSUFFICIENT with reason; non-BNPL coverage pending; no partial average permitted |
| **ODTI** (DEBT, calibrated, **mandatory**) | verified outstanding debt per OPEN account, MNRI | F1 | `F1_DEBT_ACCOUNTS` + MNRI | one unverified OPEN balance poisons the aggregate (APPROVED decision 4) ⇒ ODTI INSUFFICIENT ⇒ **whole DEBT domain INSUFFICIENT** (spec §3.4 rule 2); no active debt accounts ⇒ DEBT NOT_APPLICABLE (rule 1); BNPL basis BLOCKED (Amzar) |
| **NCF / ABC** (context, no domain) | TI, GE, refunds / available balance, AME | F1 | `F1_PERIOD_SUMMARY` + `F1_AVAILABLE_BALANCE` | context only; available balance requires the adjustment dependency (CP01-03) |
| **MNRI** (domain input for DEBT) | recurring income records | F1 | `F1_TRANSACTIONS` (income rows) | recurring-eligibility F3-owned; F1 category→recurring mapping PENDING_CONFIRMATION (Amzar); non-AVAILABLE MnriResult is mandatory in the Builder |
| **FHS** (2-of-4, APPROVED) | domain eligibility from above | — | — | 4 eligible ⇒ ASSESSED; 2–3 ⇒ PROVISIONAL; <2 ⇒ NOT_PRODUCED; DEBT sub-rule: ODTI mandatory + ≥2 of 3 debt indicators |

**Retrieval discipline:** REQUIRED families are those of the indicators in scope; CONDITIONAL = contextual indicators only when their domain is in scope; CONTEXTUAL = NCF/ABC only for full assessments. No operation retrieves everything.

---

## 6. F1/F2 Evidence → Slot Mapping (Status Preservation)

| Source item | Builder slot(s) | Status translation |
|---|---|---|
| `F1PeriodSummaryPayload` (AVAILABLE) | `totalIncome`, `grossExpenses`, `netExpenses`, `refundsReceived` = AVAILABLE | direct |
| Summary MISSING (no rows / pre-opening) | same slots = `MISSING`, null values | never zero (CP01-04; test-pinned) |
| Summary INSUFFICIENT (all-interest) | same slots = `INSUFFICIENT`, null | reason retained in mapping step |
| `F1AvailableBalancePayload` | `availableBalance` = AVAILABLE | balance verbatim; UNAVAILABLE (missing adjustment service) ⇒ slot `MISSING` (retrieval-level reason preserved in mapper state) — never zero |
| `F1SavingsPayload` | `liquidEmergencySavings`, `actualEmergencySavings` = AVAILABLE; target from targets list | emergency ≠ total; ESA context slots |
| `AggregateBurPayload` | `aggregateEligibleNetExpenses` (from F1 summary NE), `aggregateEligibleMonthlyBudgets`... **correction:** BUR is consumed verbatim as the F2-computed ratio — see D-5 | AVAILABLE / INSUFFICIENT(null) per payload |
| Utilisation items | `overrunCategoryMonths`, `eligibleBudgetedCategoryMonths` (BLOCKED pending D-4 BOF definition) | MISSING (truthful) |
| `F1DebtAccountPayload` | aggregate → `totalOutstandingDebt` | sum of verified OPEN balances; any unverified OPEN ⇒ slot INSUFFICIENT (null); CLOSED/ARCHIVED excluded; no active accounts ⇒ DEBT NOT_APPLICABLE |
| `F1DebtCommitmentPayload` | `monthlyDebtCommitments` | INSUFFICIENT (null) for every commitment per CP01-05 until vocabulary decision |
| Debt obligations | PAS inputs | INSUFFICIENT with DPD reason (BLOCKED) |
| Income rows | `MnriResult` | non-AVAILABLE MnriResult mandatory when income evidence unavailable (Builder rule, EXISTING) |
| Provenance | `sources(SourceReference[])` | every consumed item's (entityId, owner, CURRENT) — 1:1 with snapshot `sourceReferences`; identityless items contribute no SourceReference (but the snapshot requires ≥1 source ⇒ if ALL evidence is identityless, assembly reports the limitation honestly: D-6) |

**Vocabulary separation (work order §D):** the six vocabularies never collapse — SourceAvailability (retrieval) → AvailabilityStatus (slot/domain input) → DomainStatus/FhsStatus (assessment) → processing status (not built yet; WP06-05) → exceptions (transport) → outcomes (WP06-05). MISSING≠zero, INSUFFICIENT keeps reason, UNAVAILABLE never becomes AVAILABLE, STALE never scored as current, NOT_APPLICABLE ≠ MISSING, partial ≠ complete — all preserved by the single authorised mapper + `checked()`.

---

## 7. Period-Alignment Rules

1. F3 `DataPeriod` (start/end YearMonth) is the operation's domain period. For a multi-month assessment, the assembler issues **one month-scoped retrieval per month** for `F1_TRANSACTIONS`/`F1_PERIOD_SUMMARY` (single-month enforcement is EXISTING in both adapters) and aggregates at F3 level (e.g. AME over up to 3 months = mean of per-month NEs — PROPOSED reading of F1 §9.3, pending Amzar's eligible-month criterion).
2. F2 period-scoped families: one retrieval per month with the `f2BudgetPeriodId` derived from the same month key (CR-03 Option A rule 2, APPROVED). Multi-month BUR/BOF aggregation is F3-level and per-spec (BUR is per-period; BOF needs category-months — BLOCKED anyway).
3. F1 current-position/entity evidence (balance, savings, debt, subscriptions): retrieved once, **no period stamp, never treated as a month measurement** (EXISTING CP01-01 semantics).
4. F2 non-period-scoped families: usable without period assumptions (EXISTING).
5. Never infer a measurement period from a current-position or entity payload (rule enforced by the unstamped items + mapper).

---

## 8. Provenance and Currentness Design

**Currentness classes (explicitly distinguished in the mapper's output):**

| Class | Applies to | Behaviour |
|---|---|---|
| Verified at retrieval | F2 entities with revision ids; F1 debt accounts (history sequence) | re-query at assessment time when expected revisions are supplied; changed ⇒ STALE downgrade (evidence excluded per FA-AC-04) |
| Unproven | null revision id (F2 utilisation/BUR/mappings; F1 everything except debt) | treated as current-at-retrieval, disclosed unproven; **never claimed current** |
| Subsequently invalidated | verified items whose revision changed | STALE; not scored as current |
| Cannot be monitored | identityless items (no entity id) | currentness not evaluable at all; disclosed |

**Snapshot persistence honesty (work order §E):** the WP04 schema (`AssessmentSnapshot` → `SourceReference` id/owner/lifecycle only) does **not persist revision ids** — cross-restart revision verification is therefore NOT provided, and this design does not claim it. The PROPOSED revision-capture file from WP06-02B (carried, never implemented) remains the owner option (D-2). Within one run, the assembler retains the captured revision map in memory for poll-based re-verification (Q3 APPROVED).

**F1 current-position identity:** balance/savings items are identityless (computed facts) — their provenance enters the snapshot through their constituent SourceReferences (adjustment ids, target ids) where those exist; items with no identity at all contribute no source reference (disclosed).

---

## 9. Atomicity and Snapshot-Capture Design

**All-or-nothing boundary (stages and failure behaviour):**

1. Retrieval failure of a REQUIRED family ⇒ the operation aborts before mapping (no partial input). Retrieval-level values (UNAVAILABLE/issue) do NOT abort — they map to statuses (truthful insufficiency), preserving "no fabricated evidence" over "no assessment".
2. Identity/ownership validation failure ⇒ `AdvisoryValidationException`, abort.
3. `Builder.build()` failure ⇒ `IllegalArgumentException` propagates; **no snapshot exists** — nothing has touched persistence at this point (the coordinator is invoked only afterwards).
4. Snapshot capture: EXISTING coordinator guarantees — PREPARED (WAL) → COMMITTED → destination writes with force+verify → COMPLETED → only then in-memory publication; candidate-array pattern means any pre-COMPLETED failure leaves both files and in-memory state intact. No second coordinator, no repository mutation, no cross-feature transaction (none exists — IA §11.3).

**One precondition gap (D-3):** `createAssessment` requires a `FinancialAssessmentResult`. Options for the owner:
- **(a) PROPOSED — scope WP06-04 to `AssessmentInput` + snapshot capture with a minimal, spec-§3.3-compliant scoring step** (this is effectively WP-06's "domain core scoring" increment from ARCHITECTURE §13, which was always F3-owned; it is NOT a new project-level decision, but its inclusion in WP06-04 vs a later package needs your call);
- **(b) PROPOSED — defer snapshot capture** until the scoring increment is authorised (assembler then returns the built input + captured-evidence report only);
- **(c) NOT RECOMMENDED** — persist a synthetic/placeholder result (violates no-false-success and truthful assessment semantics).

---

## 10. Test Design Matrix (all 20 mandated scenarios)

| # | Test | Design | Blocked? |
|---|---|---|---|
| 1 | Successful minimum-evidence retrieval | fixture adapters (real F1 stack + F2 stub) returning AVAILABLE evidence; assert only requested families retrieved | no |
| 2 | Family omitted when not required | request without savings ⇒ no F1_SAVINGS retrieval (counting stub) | no |
| 3 | MISSING stays MISSING | no-row month ⇒ slot MISSING null | no |
| 4 | Zero ≠ missing | F2 RM0 budget payload ⇒ AVAILABLE with 0.00 vs MISSING null | no |
| 5 | INSUFFICIENT reason preserved | all-interest month ⇒ reason string carried into mapper output | no |
| 6 | UNAVAILABLE no fabrication | unwired adjustment service ⇒ balance slot MISSING + issue retained | no |
| 7 | Stale excluded/downgraded | F2 stub with changed revision ⇒ STALE | no |
| 8 | Null revision = unproven | F1 non-debt evidence ⇒ unproven disclosure, not current | no |
| 9 | F1 no-revision-tracking disclosed honestly | debt-with-history vs savings items | no |
| 10 | Multi-month alignment | 3-month AME retrieval issues 3 month-requests | no |
| 11 | Current-position without month stamps | unstamped items accepted for any period | no |
| 12 | F2 single-month + aggregation | month-keyed F2 requests | no |
| 13 | Invalid identity/owner | forged provenance ⇒ AdvisoryValidationException | no |
| 14 | Retrieval failure midway | one retriever throws ⇒ no input, no snapshot | no |
| 15 | Builder validation failure | inconsistent slot ⇒ IAE | no |
| 16 | No snapshot after failed assembly | coordinator call-count = 0 | no |
| 17 | Success ⇒ exactly one snapshot | coordinator returns record; snapshot count 1 | no |
| 18 | Snapshot consistent with input | RelevantValues/sourceReferences equal assembled evidence | no |
| 19 | FHS 2-of-4 | **requires the scoring step (D-3 option a)** — if scoring is deferred, test asserts NOT_PRODUCED handling only | **D-3** |
| 20 | No Collections/streams | source-scan test (existing pattern) | no |

Tests 19 and the scoring-dependent parts of 17/18 are the only ones gated on D-3.

---

## 11. External Dependencies and Unresolved Decisions (owner)

| # | Decision | Impact |
|---|---|---|
| D-1 | Commitment-frequency vocabulary (Amzar) | DCRI stays INSUFFICIENT until resolved (CP01-05 posture) |
| D-2 | PROPOSED revision-capture persistence (F3-owned file) | cross-restart currentness; currently single-run only — documented, not claimed |
| D-3 | **Scoring scope for WP06-04** (options a/b in §9) | gates snapshot capture & FHS tests |
| D-4 | Composition root: register `F3ASM`/`F3SNP` counters, wire F1 services + F2 adapter + coordinator at startup (decision 8, WP06-03) | production wiring; tests wire manually |
| D-5 | BUR slot semantics: consume F2's aggregate ratio verbatim as the BUR *metric* (recommended — F2 authoritative) vs. recompute from aggregates (forbidden) | affects which Builder slots carry values |
| D-6 | All-identityless evidence: snapshot requires ≥1 SourceReference; if every item is identityless, assembly must abort with a disclosed reason (recommended) vs. synthesize a period-level pseudo-reference (not recommended) | edge case; recommendation included |
| D-7 | AME eligible-month criterion (Amzar, carried) | ESC/ABC insufficiency until resolved |

---

## 12. Risks and Limitations

1. Scoring gap (D-3) is the only structural blocker to full end-to-end operation.
2. Debt domain will truthfully be INSUFFICIENT/NOT_APPLICABLE in first integration (frequency, DPD, BNPL, verification triples all pending with Amzar) — expected and correct per "missing ≠ zero".
3. BOF stays INSUFFICIENT (D-4/GAP) — Budget Performance domain may be PROVISIONAL/INSUFFICIENT; 2-of-4 FHS still reachable via SPENDING+SAVINGS.
4. Single-run currentness until D-2 approved.
5. The assembler adds no mutation surface: read-only over F1/F2 (EXISTING adapters), write only through the coordinator.

## 13. Implementation Readiness Verdict

**READY WITH CONDITIONS.** Conditions: D-3 (scoring scope) is the gating decision; D-5/D-6 are minutes-to-resolve picks; D-1/D-4/D-7 affect content, not structure. All contracts the assembler consumes are EXISTING and tested (551-test suite green at CP-01 close).

## 14. Proposed WP06-04 Implementation Breakdown (PROPOSED)

1. **WP06-04-01:** `EvidenceRequirement` + `AssessmentStatusMapper` + tests (matrix §5/§6, no coordinator).
2. **WP06-04-02:** `EvidenceAssembler` retrieval→`AssessmentInput` half + atomicity tests 1–16 (fixture adapters; real coordinator for 16–18).
3. **WP06-04-03 (conditional on D-3=a):** minimal spec-§3.3 scoring step (`FinancialAssessmentResult` construction) + snapshot capture via `createAssessment` + tests 17–19.
4. **WP06-04-04:** verification & closure report (full suite, compliance greps).

---
*Read-only task complete: no source/test files created or modified, no builds or Git operations run, no implementation begun, no design self-approved. Stopping per the stop condition — awaiting Khairul's review, the D-1..D-7 decisions, and separate WP06-04 implementation authorisation.*
