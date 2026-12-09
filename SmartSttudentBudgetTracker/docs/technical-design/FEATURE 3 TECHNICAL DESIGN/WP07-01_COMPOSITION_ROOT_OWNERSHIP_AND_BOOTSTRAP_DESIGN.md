# WP07-01 — Composition-Root Ownership and Bootstrap Design (Revision 1.1)

**Project:** Smart Student Budget Tracker
**Feature:** Feature 3 — Financial Advisor
**Work Package:** WP07 — Application Foundation
**Package:** WP07-01 (Technical Design and Ownership Resolution)
**Author:** ILMUcode assistant (acting under work order WP07-01 / Revision 1.1 instructions)
**Reviewer / Acceptance authority:** Khairul (Project Owner, Feature 3 Owner)
**Date:** 2026-12-06
**Status:** SUBMITTED FOR OWNER REVIEW — NOT SELF-APPROVED

**Revision history:**
- v1.0 (2026-12-06): initial design report under work order WP07-01.
- v1.1 (2026-12-06): correction-only revision per owner instructions — **P1 project-level bootstrap ownership APPROVED by Khairul** (recorded as APPROVED throughout; the approved clarification — bootstrap invokes owner-prescribed public APIs without redesigning feature internals — is incorporated); **counter registration removed from the WP07 bootstrap responsibilities** (no F3 counter registration, no `id_counters.txt` writes, no shared counter initialization/migration, no F1/F2 counter changes; C-4 routed to a future separately authorised package); **`IdCounterRepository` construction side-effect inspection completed** (finding: construction is side-effect-free — §5 Phase B1 note); **`F2ReadAdapter` method surface factually corrected** (7 status-bearing DTO methods; 4 methods return non-status types — §6.2 rewritten from source); owner-decision count corrected (exactly **one** remaining: §4.3 API/record shape). All other design decisions preserved unchanged.

**Basis:** Authorised baseline per work order §2 — `WP07-TP-01_APPLICATION_FOUNDATION_READINESS_REPORT.md` Revision 1.2 (ACCEPTED BASELINE), WP06 CLOSED (including WP06-02B/02C, WP06-03, WP06-04, WP06-05 accepted decisions), existing architecture and responsibility records, D-3 Option B binding. All construction facts below were re-verified in source on 2026-12-06 under this work order's authorised read scope; no builds, tests, source modifications or Git operations were performed.

**Notation:** [FACT] = existing implementation, source-inspected; [ACCEPTED] = accepted architectural decision or contract; [PROPOSED] = new design in this document requiring owner acceptance; [EXTERNAL] = dependency owned outside F3; [OWNER-DECISION] = requires explicit project-owner approval.

---

## 1. Executive Summary

This design establishes that **Feature 3 can be made fully production-constructible with one new class and zero changes to any existing production class, any cross-feature contract, or any F1/F2 implementation.** The seam already exists: `AdvisoryFacade(EvidenceAssembler)` → `EvidenceAssembler(f1, f2)` → two interface-typed adapters, all constructor-injected and fail-fast [FACT].

The ownership resolution (D01) is now settled: F1 service construction/loading/lifecycle to **Amzar**; F2 service/adapter construction/lifecycle to **Fawwaz**; the **project-level bootstrap and application-level orchestration** (constructing and loading all F1/F2 services via their owner-prescribed public APIs and assembling the resulting dependencies at `SmartSttudentBudgetTracker.main`) to **Khairul** — **P1 APPROVED by Khairul** (Revision 1.1; the approval explicitly does not transfer F1/F2 internal construction rules, business logic, initialization policies or lifecycle management); and the **F3 Composition Root** (constructing only F3-owned components from supplied dependencies) to F3. Counter registration is **not** part of the bootstrap's WP07 responsibilities.

The smallest compatible composition-root API is **[PROPOSED]** `AdvisoryFacade createFacade(F1AdapterServices, F2ReadAdapter)` where `F1AdapterServices` is a small F3-owned parameter record matching `F1EvidenceAdapter`'s ten-parameter constructor (4 required, 6 optional) [FACT: constructor inspected]. The v1.2 sketch `createFacade(F1ServicesBundle, F2ReadAdapter)` is compatible in shape; this design defines the bundle's exact members rather than adopting it blindly (work order D02 instruction).

Readiness is honest by design (D04): F1 exposes **no public readiness accessor** [FACT], so the composition root verifies **nothing** about F1 readiness and relies on the contractual guarantee plus the adapter's existing fail-closed `StateIntegrityException` conversion [ACCEPTED, decision 7]. F2 has **no readiness gate at all** [FACT] — its boundary answers in-band via per-fact status carried in most DTOs, so nothing needs verifying at construction (§6.2 corrected for factual accuracy in Revision 1.1: not every interface method returns a status-bearing type).

No counter registration, no `id_counters.txt` writes, no scoring/snapshot/AI, no second facade, no new cross-feature contract. C-2..C-6 are recorded and routed per the accepted baseline; **none of them blocks construction** — they restrict only production end-to-end verification reach and future counter integration.

**Exactly one owner decision remains open from this document:** acceptance of the composition-root API and the `F1AdapterServices` parameter shape (§4.3). P1 bootstrap ownership is **APPROVED** and is no longer an outstanding decision; the §4.3 approval is separate and has not been given.

---

## 2. Design Objectives and Scope

**Objectives:**

1. Assign a construction owner to every component on the path from raw services to `AdvisoryFacade` (work order D01).
2. Define the F3 Composition Root's responsibilities, boundaries, construction order and public API (D02).
3. Define the startup sequence from application launch to facade availability (D03).
4. Establish an honest readiness contract (D04).
5. Route external dependencies C-2..C-6 (D05).
6. Produce an accurate dependency/lifecycle diagram (D06).
7. Derive an implementable WP07-02 scope with acceptance criteria.

**In scope:** design only — construction ownership, the F3 composition slice, startup sequencing, readiness semantics. Revision 1.1 additionally records the source-inspection findings mandated by the owner instructions: `IdCounterRepository` construction side effects (§5 Phase B1 note) and the exact `F2ReadAdapter` method surface (§6.2).

**Out of scope (mandatory constraints, work order §4):** any F1/F2 contract or implementation change; F3 access to F1/F2 persistence; F3 invocation of F1 `loadExisting()`/`initializeEmpty()`; Java Collections in F3 production storage; counter registration or `id_counters.txt` writes; GUI; AI chatbot; `FinancialAssessmentService`; a second facade; scoring, FHS, `FinancialAssessmentResult` construction, coordinator invocation, snapshot capture, assessment persistence, AI advisory generation (D-3 Option B binding [ACCEPTED]).

**Conflict check (work order §2):** no conflict was found between this design and the accepted baseline. One harmonisation note: `WP06-03_TP-01` line 110 once called `SmartSttudentBudgetTracker.java` "composition root" loosely; the accepted WP07-TP-01 v1.2 record supersedes that wording — the class is the application **entry point**, and the composition responsibility is now formally split per §3 below. This report does not modify the accepted baseline.

---

## 3. Construction Ownership Matrix (D01)

[FACT] for all "current state" entries — verified constructors/methods cited. [PROPOSED] for the two new assignments P1/P2.

### 3.1 Feature 1-owned dependencies

| Responsibility | Owner | Current state | Basis |
|---|---|---|---|
| F1 service construction | Amzar | Each service has a public constructor taking its own stores/file-stores/id-suppliers (e.g. `TransactionService(TransactionStore, CategoryStore, …)`, `AccountBookService(OpeningBalance)`, `FinancialAdjustmentService(FinancialAdjustmentStore, FinancialAdjustmentFileStore, Supplier<String>, AccountBookService, SavingsService)`) | [FACT] `service/*.java`; ownership per `DEVELOPER_RESPONSIBILITY_MATRIX.md` |
| F1 service loading / initialization | Amzar | `loadExisting()` / `initializeEmpty(boolean)` per service; sets the private `ready` flag | [FACT]; decision 8 (WP06-03) [ACCEPTED] |
| F1 readiness responsibility | Amzar | No public readiness accessor exists [FACT — WP07-TP-01 v1.2 §3.2]; readiness manifests only as `IllegalStateException` from an unready read | Defensive conversion to `StateIntegrityException` in `F1EvidenceAdapter.guardReady` [ACCEPTED, decision 7] |
| Supply of ready F1 service instances to the application bootstrap | Amzar | Not yet exercised in production (no bootstrap exists) | [PROPOSED] hand-off contract in §5 |

### 3.2 Feature 2-owned dependencies

| Responsibility | Owner | Current state | Basis |
|---|---|---|---|
| F2 service construction | Fawwaz | `BudgetPlannerService(IdCounterRepository, F1ReadAdapter)` | [FACT] |
| F2 service loading / initialization | Fawwaz | **No ready flag, no load/initialize gate** — the service is usable immediately after construction; missing data surfaces in-band as `SourceStatus` values | [FACT] — verified: no `ready` field or load method on `BudgetPlannerService` |
| F2 `F2ReadAdapter` implementation and readiness | Fawwaz | `DefaultF2ReadAdapter(BudgetPlannerService)` exists; its javadoc still reads "PROPOSAL … subject to joint review" → production status pending Fawwaz's confirmation (C-3) | [FACT]; frozen interface `F2ReadAdapter` [ACCEPTED, WP06-01 Q1] |
| Supply of the approved adapter to the application bootstrap | Fawwaz | Not yet exercised in production | [PROPOSED] hand-off contract in §5 |

### 3.3 Feature 3-owned components

| Component | Owner | Current state | Composition-root action [PROPOSED] |
|---|---|---|---|
| `F1EvidenceAdapter` | F3 (Khairul) | IMPLEMENTED; 10-param constructor (4 required, 6 optional-null) [FACT] | Constructed by the composition root |
| `F2EvidenceAdapter` | F3 (Khairul) | IMPLEMENTED; single `F2ReadAdapter` param [FACT] | Constructed by the composition root |
| `EvidenceAssembler` | F3 (Khairul) | IMPLEMENTED; two `Feature3EvidenceRetriever` params [FACT] | Constructed by the composition root |
| `AdvisoryFacade` | F3 (Khairul) | IMPLEMENTED; single `EvidenceAssembler` param, fail-fast null guard [FACT] | Constructed by the composition root and returned |
| F3 Composition Root | F3 (Khairul) | DOES NOT EXIST | **The one new production class** (§4) |

### 3.4 Project-level bootstrap

| Responsibility | Owner assignment | Status / rationale |
|---|---|---|
| P1 — Project-level application bootstrap and orchestration: constructing and loading F1 services, constructing the F2 service and adapter, assembling the resulting dependencies, and invoking the F3 composition root with them — at the application entry point (`SmartSttudentBudgetTracker.main`) | **Khairul** | **APPROVED** (owner decision, Revision 1.1). Scope clarification approved with it: the bootstrap **may invoke owner-prescribed public APIs and assemble the resulting dependencies**; it **must not independently redesign or take over either feature's internal implementation** — F1 internal construction rules, business logic, service initialization policies and lifecycle management remain Amzar's; F2's remain Fawwaz's. |
| P1 exclusion — ID counter registration | **NOT part of the WP07 bootstrap responsibilities** | Counter registration was removed from P1 in Revision 1.1: no F3 counter registration, no `id_counters.txt` writes, no shared counter initialization or migration, no changes to F1/F2 counter implementation. C-4 remains routed to a future separately authorised integration package. |
| P2 — F3-slice invocation: one call into the F3 composition root with the assembled dependencies | Khairul (same bootstrap act) | Consistent with the approved application orchestration responsibility — a mechanical consequence of P1. |
| Distinguish project-level orchestration from feature-specific construction | CONFIRMED boundary: the bootstrap **constructs and loads** F1/F2 components **as their owner-prescribed public APIs dictate**, but implements **no** feature business logic; each feature's internal construction rules remain owned by Amzar/Fawwaz | Approved P1 clarification, restated as a boundary row; work order D01 requirement satisfied |

### 3.5 Unassigned responsibilities remaining after this design

| Item | Disposition |
|---|---|
| Production month-key / `f2BudgetPeriodIds` derivation (C-5) | Remains **caller-owned** [ACCEPTED, CR-03 Option A rule 2]; deliberately NOT resolved here — it belongs to the GUI/invocation contract, not the composition root. Routed, not assigned. |
| F1 readiness API (C-6) | Remains an [EXTERNAL] F1-owner dependency (Amzar). |
| F2 `F1ReadAdapter` production implementation (C-2) | Ownership CONFIRMED (Amzar contract, Fawwaz implementation, Khairul coordination); implementation OUTSTANDING — F2-internal, not addressable by this design. |
| `DefaultF2ReadAdapter` production status (C-3) | Awaiting Fawwaz's confirmation. |

---

## 4. Proposed F3 Composition Root Design (D02)

### 4.1 Design shape: instance-based component

[PROPOSED] The composition root is an **instance-based, stateless class** — not a static factory, not a singleton, not a builder chain:

- **Justification:** every accepted component in the chain is constructor-injected and instance-based [FACT/ACCEPTED]; an instance composition root is uniformly testable (a test constructs it like anything else, per the established D-4 manual-wiring pattern), carries no global state, and can later be constructed itself by the project bootstrap. A static factory would introduce the project's first hidden-global access point in the advisor package, contradicting the accepted no-hidden-singletons principle (Architecture §1.3/§3 [ACCEPTED]). A builder would add orchestration surface with no benefit for a two-step construction.
- Working name: `Feature3CompositionRoot` in `com.errorocc8.smartsttudentbudgettracker.advisor.application` (final name is a WP07-02 implementation detail; package placement is fixed — F3-owned application package [ACCEPTED seam, WP06-05 design §3.6]).

### 4.2 Dependencies received vs components constructed

**Received (never constructed by F3):**

- The four **required** F1 services: `TransactionService`, `FinancialSummaryService`, `AccountBookService`, `FinancialAdjustmentService` — supplied ready by the project bootstrap (Amzar's loading act already performed). [FACT: `F1EvidenceAdapter` rejects null for these three plus treats `adjustments` as a mandatory supporting dependency of `F1_AVAILABLE_BALANCE` (CP01-03).]
- The six **optional** F1 services: `SavingsService`, `DebtAccountService`, `DebtCommitmentService`, `DebtPaymentAllocationService`, `PayLaterInstallmentService`, `SubscriptionService` — may be `null`; each null is disclosed downstream as family-level UNAVAILABLE [FACT/ACCEPTED: existing adapter semantics].
- The approved **`F2ReadAdapter`** — supplied by the project bootstrap from Fawwaz's implementation (C-3 status honestly carried). [ACCEPTED frozen interface]

**Constructed (all F3-owned [FACT ownership via accepted WP06 classes]):**

1. `F1EvidenceAdapter` — from the received F1 services.
2. `F2EvidenceAdapter` — from the received `F2ReadAdapter`.
3. `EvidenceAssembler` — from the two adapters (construction order enforced: adapters before assembler).
4. `AdvisoryFacade` — from the assembler (final construction step; the seam [ACCEPTED]).

**Never performed by the composition root:** F1/F2 construction or loading; counter registration; `id_counters.txt` writes; any readiness probing; month-key derivation; request execution.

### 4.3 Proposed public API (smallest compatible design)

The v1.2 sketch `createFacade(F1ServicesBundle, F2ReadAdapter)` is **compatible in shape but underspecified**. [PROPOSED] concretisation, derived strictly from the actual constructor signatures [FACT]:

```java
public final class Feature3CompositionRoot {

    /**
     * F3-owned parameter carrier mirroring F1EvidenceAdapter's
     * ten-slot constructor (4 required, 6 optional). A record:
     * passive, no behaviour, no F1 types beyond the service classes
     * the adapter already imports.
     */
    public record F1AdapterServices(
            TransactionService transactions,               // required
            FinancialSummaryService summaryService,        // required
            AccountBookService accountBook,                // required
            FinancialAdjustmentService adjustments,        // required (CP01-03)
            SavingsService savings,                        // optional, nullable
            DebtAccountService debtAccounts,               // optional, nullable
            DebtCommitmentService debtCommitments,         // optional, nullable
            DebtPaymentAllocationService debtAllocations,  // optional, nullable
            PayLaterInstallmentService payLaterInstallments, // optional, nullable
            SubscriptionService subscriptions) {           // optional, nullable
        // compact constructor: reject null on the four required slots
    }

    public AdvisoryFacade createFacade(F1AdapterServices f1Services,
            F2ReadAdapter f2Adapter) {
        // (1) validate: f1Services non-null, f2Adapter non-null (record
        //     already enforces the required F1 slots)
        // (2) construct adapters (order: F1 and F2 independent)
        // (3) construct EvidenceAssembler(adapters)
        // (4) construct and return AdvisoryFacade(assembler)
    }
}
```

**Why this is the smallest compatible design:**

- `F1AdapterServices` as a record exactly mirrors `F1EvidenceAdapter`'s ten parameters [FACT] — no mapping, no defaults, no invented vocabulary, no per-service getters beyond what the adapter needs. A `Map`-or-list-of-services shape would require the Collections framework for production storage/iteration semantics [prohibited] and would weaken the compile-time contract.
- The four required slots are validated in the record's compact constructor; the six optional slots stay nullable to preserve the adapter's existing UNAVAILABLE disclosure semantics [ACCEPTED] — the composition root must not "helpfully" reject optional nulls, or it would change accepted adapter behaviour.
- One method, one return type: the caller receives the finished `AdvisoryFacade` [ACCEPTED presentation boundary]. No second facade, no intermediate orchestrator, no factory hierarchy.
- The composition root itself stays stateless: after `createFacade` returns, the instance holds nothing (no fields at all), so it can be constructed once and discarded or kept — both are safe.

### 4.4 Validation, exception and failure behaviour [PROPOSED]

- **Null validation:** `createFacade` rejects a null `F1AdapterServices` or null `F2ReadAdapter` with `IllegalArgumentException` (WP05 fail-fast convention [ACCEPTED]); the record rejects null required services with `IllegalArgumentException` at bundle construction.
- **No other construction-time validation:** the composition root performs **no** behavioural probing of any service (no reads, no readiness inference — D04).
- **Exception propagation:** construction of the four F3 components cannot itself fail beyond the existing null guards [FACT: their constructors only null-check]; therefore no new exception type is introduced and none is swallowed. Any later `StateIntegrityException` (an unready F1 service encountered at first use) propagates unchanged through the facade per the accepted decision-7 semantics [ACCEPTED].
- **No partial facade:** if any validation fails, nothing is constructed — all-or-nothing, matching the accepted result semantics.

### 4.5 Evaluation of `AdvisoryFacade createFacade(F1ServicesBundle, F2ReadAdapter)` (work order D02 mandate)

| Aspect | Verdict |
|---|---|
| Return type `AdvisoryFacade` | **Adopted** [ACCEPTED seam — the facade constructor is the designated plug-in point] |
| Two-parameter shape (F1 bundle, F2ReadAdapter) | **Adopted** — it matches the actual dependency topology [FACT: `EvidenceAssembler(f1, f2)`] |
| Name `F1ServicesBundle` | **Refined to `F1AdapterServices`** — "adapter services" states the truth: these are the services the F1 *adapter* consumes, not F1's full service universe (e.g. `CategoryService` is not on the adapter's dependency list) |
| Single-method instance API vs static | **Instance-based** (§4.1 justification) |
| Anything richer (builders, lifecycle hooks, events) | **Rejected** — unnecessary orchestration layers; no accepted requirement demands them |

---

## 5. Startup and Bootstrap Sequence (D03)

[PROPOSED] sequence, annotated with ownership. Feasibility check: every step invokes only verified public methods [FACT].

```
Application startup (SmartSttudentBudgetTracker.main)  — [P1 APPROVED: Khairul]

  PHASE A — F1 startup  (owner: Amzar; bootstrap executes Amzar's public APIs)
    A1. Construct F1 stores, file stores, id suppliers, OpeningBalance
        (F1-internal wiring, per F1's own constructors)        [FACT ctors]
    A2. For each F1 service: loadExisting() OR initializeEmpty(confirmed)
        — the OWNER's policy decides which; F3 is not involved  [FACT methods]
        → services become ready (private ready flags set)       [FACT]
    A3. F1 hands the ready service instances to the bootstrap   [PROPOSED hand-off]

  PHASE B — F2 startup  (owner: Fawwaz; bootstrap executes F2's public APIs)
    B1. Construct F2 IdCounterRepository — CONSTRUCTION IS SIDE-EFFECT-FREE
        [FACT: constructor at IdCounterRepository.java:48-51 assigns only
        this.file and this.lockFile (lock path derived via
        file.resolveSibling(file.getFileName() + ".lock"); no I/O, no file
        creation, no reads, no writes]. Persistent side effects occur only
        inside nextId(entityKey, prefix) → allocate(): the lock file is
        created/opened there (FileChannel.open with StandardOpenOption.CREATE
        at :84-86), counter data is read there (reload(), :113-158), and the
        counter file is written there (persist(), :176-212, including header
        #FORMAT=budgetplanner-txt / #SCHEMA_VERSION=1 / #ENTITY=id_counter).
        Therefore construction in the bootstrap sequence creates NO files
        and performs NO counter initialization or migration; the first
        nextId() call is the first persistent touch. F3 has no counter
        involvement whatsoever, and the WP07 bootstrap does not call
        nextId(). [FACT — full source inspected, Revision 1.1]
    B2. Construct F1ReadAdapter implementation (C-2: ownership confirmed,
        implementation outstanding — does not block the sequence DESIGN,
        blocks only its production execution)                   [EXTERNAL]
    B3. Construct BudgetPlannerService(ids, f1ReadAdapter)      [FACT ctor]
        — no load step exists; the service is immediately usable [FACT]
    B4. Construct DefaultF2ReadAdapter(budgetPlannerService)    [FACT ctor]
        (production status pending C-3 confirmation)            [EXTERNAL]
    B5. F2 hands the F2ReadAdapter to the bootstrap             [PROPOSED hand-off]

  PHASE C — F3 composition  (owner: F3 composition root)
    C1. Assemble F1AdapterServices from the ready F1 instances  [PROPOSED]
    C2. feature3CompositionRoot.createFacade(f1AdapterServices,
        f2ReadAdapter)                                          [PROPOSED §4]
        → internally: F1EvidenceAdapter → F2EvidenceAdapter
          → EvidenceAssembler → AdvisoryFacade (order enforced) [PROPOSED §4.2]
    C3. The application layer holds the AdvisoryFacade          [P2, consistent
                                                                with approved P1]

  PHASE D — invocation (later work packages / GUI owner)
    D1. Caller supplies AdvisoryRequest(period, f2BudgetPeriodIds)
        — month-key derivation is CALLER-owned (C-5); the composition
        root plays no part                                      [ACCEPTED CR-03]
    D2. facade.requestAssessment(request) → AdvisoryResult      [ACCEPTED]
```

**Sequence guarantees [PROPOSED, except guarantee 0 which is FACT]:**

0. **Phase B1 construction is side-effect-free** [FACT, verified Revision 1.1]: constructing `IdCounterRepository` performs no file reads, no file creation and no writes; all persistent behaviour is deferred to `nextId()` (see the B1 annotation for exact line references). The WP07 bootstrap never calls `nextId()`, so no `id_counters.txt` touch occurs anywhere in the WP07 sequence.
1. **F3 never invokes `loadExisting()`/`initializeEmpty()`** — Phase A belongs to F1; the composition root sees only already-ready instances. This is the accepted decision 8 restated as a sequence property [ACCEPTED].
2. **F3 takes ownership of no F1/F2 lifecycle** — Phases A and B are owned acts (Amzar's and Fawwaz's respectively, per the approved P1 clarification); Phase C consumes their outputs. There is no shutdown/teardown responsibility for F3 (stateless components; nothing to release).
3. **No startup ordering hazard inside Phase C:** the four F3 constructions are pure and synchronous; adapters may be built in either order but the assembler requires both and the facade requires the assembler — the fixed order in §4.2 is the minimal topological order.
4. **Cross-phase ordering requirement:** Phase C must follow A3/B5 (the bootstrap naturally enforces this by control flow). If an F1 service were somehow not loaded, Phase C still **succeeds** (construction-time verification is impossible and not attempted — §6), and the failure surfaces at D2 as `StateIntegrityException` — honest, fail-closed [ACCEPTED decision 7].
5. **Startup failure handling:** if Phases A/B fail (e.g. corrupted TXT data), the application fails at startup under the owning feature's own error policy; the composition root is never reached with a half-ready dependency set — the bootstrap must not proceed past a failed load [P1 responsibility, consistent with the approved orchestration scope].

---

## 6. Readiness Contract (D04)

### 6.1 F1 — no public accessor; contractual + defensive (CONFIRMED, unchanged from accepted baseline)

[FACT] No F1 service exposes a readiness accessor; `ready` is private everywhere it exists. Therefore [PROPOSED, binding on WP07-02]:

- **No simulated readiness check** — no flag, no probe, no reflection.
- **No probing F1 reads during construction** — a read would be an unauthorised I/O side effect and an invented contract.
- **No construction-time readiness claim** — WP07-02 documentation and acceptance criteria must not state that the composition root verifies F1 readiness; it verifies only non-null.
- **Contractual expectation:** F1 services supplied through `F1AdapterServices` are **ready by contract** — the project bootstrap (P1) invokes them only after Amzar's Phase A loading has completed.
- **Defensive fail-closed:** an unready service encountered at first use throws `IllegalStateException`, converted by `F1EvidenceAdapter.guardReady` to `StateIntegrityException` with the guard message preserved [FACT/ACCEPTED decision 7]; `AdvisoryFacade` propagates it unchanged [FACT]. The system fails loudly, never silently.

**Future F1 readiness API:** any public `isReady()`-style accessor or equivalent readiness contract is recorded as [EXTERNAL] C-6, requiring **Amzar's approval** — no unilateral F1 contract change by F3 or this design. If approved later, WP07 (or its successor) may adopt it as an additional validation; until then it stays out of scope.

### 6.2 F2 — no readiness contract exists, and none is needed (source-inspected; corrected for factual accuracy in Revision 1.1)

[FACT] `BudgetPlannerService` has no ready flag, no load gate, and no initialization exception path. F2's readiness model is **in-band status, not out-of-band gating** — but the exact surface must be stated precisely: `SourceStatus` is **not** directly exposed by every interface return type; it is carried **inside** most returned DTOs as a record component, and four interface methods return types that carry **no** status at all.

**Exact `F2ReadAdapter` interface surface** [FACT — full interface inspected, `budgetplanner/integration/F2ReadAdapter.java`]:

| # | Method (exact signature) | Return type | Status bearing? | Status accessor / values |
|---|---|---|---|---|
| 1 | `MonthlyBudgetInfo[] getMonthlyBudgets(String budgetPeriodId)` | `MonthlyBudgetInfo[]` | Yes — inside DTO | `MonthlyBudgetInfo.status()`; `SourceStatus` values |
| 2 | `MonthlyBudgetInfo getMonthlyBudget(String budgetPeriodId, String categoryId)` | `MonthlyBudgetInfo` | Yes — inside DTO | `MonthlyBudgetInfo.status()` |
| 3 | `IncomeAllocationInfo[] getIncomeAllocations(String budgetPeriodId)` | `IncomeAllocationInfo[]` | Yes — inside DTO | `IncomeAllocationInfo.status()` |
| 4 | `IncomeAllocationInfo getIncomeAllocation(String budgetPeriodId, String categoryId)` | `IncomeAllocationInfo` | Yes — inside DTO | `IncomeAllocationInfo.status()` |
| 5 | `UtilisationInfo getUtilisation(String budgetPeriodId, String categoryId)` | `UtilisationInfo` | Yes — inside DTO | `UtilisationInfo.status()` |
| 6 | `AggregateBURInfo getAggregateBUR(String budgetPeriodId)` | `AggregateBURInfo` | Yes — inside DTO | `AggregateBURInfo.status()` |
| 7 | `CategoryInfo[] getActiveBudgetCategories()` | `CategoryInfo[]` | Yes — inside DTO | `CategoryInfo.status()` |
| 8 | `String resolveBudgetCategory(String transactionCategoryId, LocalDate transactionDate)` | `String` | **No** — plain resolved id (or null for unmapped, BR-20); no status | n/a |
| 9 | `String[] getTriggeredAlertIds(String budgetPeriodId)` | `String[]` | **No** — alert ids only | n/a |
| 10 | `String getLatestRevisionId(String entityType, String entityId)` | `String` | **No** — revision id; null means currentness cannot be proven | n/a |
| 11 | `void addChangeListener(java.util.function.Consumer<ChangeNotification> listener)` | `void` | **No** — registration extension point; `ChangeNotification` carries `entityType`/`entityId`/`changeType`/`budgetPeriodId`/`revisionId`/`sequence`, no `SourceStatus` | n/a |

The status-bearing DTOs (methods 1–7) all carry their status as a `SourceStatus status` record component; the enum is declared **inside the interface** (`F2ReadAdapter.SourceStatus`) with exactly the values `AVAILABLE, MISSING, INSUFFICIENT, STALE, UNAVAILABLE, NOT_APPLICABLE` [FACT]. The F3 adapter maps these through `mapStatus` and treats a null status as an integrity fault (`StateIntegrityException`, CR-02) [FACT/ACCEPTED].

- What **can** be verified from F2's public API: non-null adapter; and at request time, per-fact availability via the `status()` accessor of DTOs from methods 1–7 [FACT].
- What **cannot** be verified: whether F2's underlying data was loaded "completely" — F2 expresses data absence as statuses (or plain null/empty returns for methods 8–9), not as an error state, and exposes no completeness accessor. Nothing is invented here (work order D04 mandate).
- Consequence for the composition root: the only F2-side construction validation is the existing null guard (`F2EvidenceAdapter` rejects a null adapter [FACT]; `DefaultF2ReadAdapter` accepts the service by constructor [FACT]). The design adds nothing — correctly.

### 6.3 Summary table

| Feature | Readiness mechanism | Construction-time verification by F3 | Request-time behaviour |
|---|---|---|---|
| F1 | Private `ready` flag; exception on unready read | **None possible, none attempted** — contractual guarantee only | `StateIntegrityException` (fail-closed) [ACCEPTED] |
| F2 | In-band `SourceStatus` per fact | **None needed** — non-null only | Statuses flow into evidence items; never fabricated [ACCEPTED] |

---

## 7. Dependency and Ownership Resolution (D05)

| ID | Dependency | Ownership | Blocks construction? | Restricts |
|---|---|---|---|---|
| C-2 | F2's production `F1ReadAdapter` implementation | Amzar — F1-side contract agreement **CONFIRMED**; Fawwaz — F2-side production implementation **CONFIRMED**; Khairul — coordination **CONFIRMED**. Implementation **OUTSTANDING**. | **No** — WP07-02 constructs against the frozen `F2ReadAdapter` interface; F2-internal wiring is Phases B2–B3, outside F3 | Production end-to-end verification only |
| C-3 | `DefaultF2ReadAdapter` PROPOSAL-status documentation | Fawwaz owns F2-side confirmation. PROPOSAL wording is **not** treated as production approval without confirmation. | **No** — F3 depends only on the interface [ACCEPTED] | Production end-to-end verification only |
| C-4 | Shared `id_counters.txt` policy | Khairul convenes; Amzar (F1 counters), Fawwaz (F2 `IdCounterRepository`) as affected owners | **No** — and permanently irrelevant to WP07: no counter registration, no startup writes are part of WP07 (accepted v1.2 exclusion, work order §4) | Future counter-integration package only |
| C-5 | Month-key / `f2BudgetPeriodIds` derivation | Caller-owned [ACCEPTED CR-03 Option A rule 2]. **Not moved into the composition root** — the root builds the facade; requests come later from the caller (GUI owner's contract, Khairul/Nizar) | **No** | Production invocation only |
| C-6 | F1 public readiness API | F1-owner dependency (Amzar); no unilateral contract change | **No** — defensive fail-closed covers the interim | Composition-root readiness claims only (§6.1) |

**Resolution rule applied throughout:** a dependency **blocks construction** only if a WP07-02 component's constructor cannot be satisfied without it. None qualifies — every constructor input is either already implemented [FACT] or supplied as a parameter. Dependencies that only restrict **verification** or **future integration** are recorded, routed, and never silently resolved.

---

## 8. Dependency and Object Lifecycle Diagram (D06)

```
═════════════════════════ OWNERSHIP BOUNDARIES ═══════════════════════════

┌────────────────────────────┐   ┌───────────────────────────────────────┐
│ FEATURE 1 (Amzar)          │   │ FEATURE 2 (Fawwaz)                    │
│ owns construction+loading  │   │ owns construction+loading             │
│                            │   │                                       │
│ F1 stores/file stores      │   │ IdCounterRepository ──┐               │
│   ↓ constructs             │   │ F1ReadAdapter impl ───┤ (C-2: impl    │
│ F1 services ×10            │   │   ↓ constructs        │  outstanding) │
│   ↓ loads (loadExisting/   │   │ BudgetPlannerService ←┘               │
│      initializeEmpty)      │   │   ↓ constructs                        │
│   ↓ becomes ready (private)│   │ DefaultF2ReadAdapter ──→ as F2Read-   │
│                            │   │                         Adapter (C-3) │
└─────────────┬──────────────┘   └───────────────┬───────────────────────┘
              │  ready F1 services               │ approved F2ReadAdapter
              │  (hand-off, lifecycle STAYS      │ (hand-off, lifecycle STAYS
              │   with F1)                       │  with F2)
              ▼                                  ▼
┌─────────────────────────────────────────────────────────────────────────┐
│ PROJECT-LEVEL BOOTSTRAP (Khairul, Project Leader) — main entry point     │
│  [P1 APPROVED, Revision 1.1]                                            │
│  • executes F1's and F2's OWNER-PRESCRIBED public construction/loading   │
│    APIs (no feature business logic)                                     │
│  • assembles F1AdapterServices from the ready instances                 │
│  • invokes the F3 composition root ONCE                                 │
│  • does NOT own any feature's internal service rules, initialization    │
│    policies or lifecycle                                                │
│  • NO counter registration, NO id_counters.txt writes, NO counter       │
│    initialization or migration (removed from WP07 bootstrap scope)      │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ F1AdapterServices + F2ReadAdapter
                                ▼
┌─────────────────────────────────────────────────────────────────────────┐
│ F3 COMPOSITION ROOT (F3 / Khairul) — Feature3CompositionRoot [PROPOSED] │
│  createFacade(f1AdapterServices, f2Adapter):                            │
│    1 ── constructs ──→ F1EvidenceAdapter(10 F1 services)                │
│    2 ── constructs ──→ F2EvidenceAdapter(F2ReadAdapter)                 │
│    3 ── constructs ──→ EvidenceAssembler(f1Adapter, f2Adapter)          │
│    4 ── constructs ──→ AdvisoryFacade(assembler)                        │
│  stateless; no lifecycle ownership; no counters; no readiness probing   │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ AdvisoryFacade (the only exposed object)
                                ▼
┌─────────────────────────────────────────────────────────────────────────┐
│ CALLER / APPLICATION LAYER (GUI owner: Nizar — later work)              │
│  AdvisoryRequest(period, f2BudgetPeriodIds)  ← month-key is CALLER-owned│
│  facade.requestAssessment(request) → AdvisoryResult                     │
└─────────────────────────────────────────────────────────────────────────┘

  Construction direction: downward arrows (owner → owned component).
  Dependency flow: upward through constructors (each layer depends only on
  what it receives). F3 NEVER reaches into F1/F2 lifecycle — the hand-offs
  at the top arrows are value passing, not control transfer.
```

---

## 9. Risks and Unresolved Decisions

| # | Item | Type | Severity | Handling |
|---|---|---|---|---|
| R-1 | ~~Bootstrap responsibility (P1) unassigned~~ | **RESOLVED — APPROVED** | — | P1 approved by Khairul (Revision 1.1); boundary clarification approved with it (bootstrap invokes owner-prescribed public APIs, no takeover of feature internals) |
| R-2 | Composition-root API/record shape (§4.3) | [OWNER-DECISION — the one remaining] | Low | Awaiting owner acceptance; smallest compatible design, derived from inspected constructors; P1 approval does not constitute §4.3 approval |
| R-3 | C-2 implementation outstanding — F2 chain cannot run against production F1 data | [EXTERNAL] | Medium | Sequence design is unaffected; production execution of Phase B2–B3 and end-to-end verification wait on Fawwaz; stub-backed verification remains clearly labelled (accepted v1.2 scope rule) |
| R-4 | C-3 PROPOSAL documentation could be mistaken for approval | [EXTERNAL] | Low | Recorded: Fawwaz's confirmation is required before production status is claimed |
| R-5 | Unready F1 service surfaces only at first request (no C-6 API) | [EXTERNAL] | Low | Honest and fail-closed [ACCEPTED decision 7]; documented in the readiness contract so no false claim is made |
| R-6 | Bootstrap proceeding past a failed F1/F2 load would hand F3 unusable dependencies | Design gap candidate | Medium | Closed by §5 guarantee 5: the bootstrap must not proceed past a failed owning-feature load [P1 responsibility, consistent with the approved orchestration scope] |
| R-8 | IdCounterRepository's persistent side effects are deferred, not absent — a future F2 integration that calls nextId() writes `#FORMAT=budgetplanner-txt` / `#SCHEMA_VERSION=1` / `#ENTITY=id_counter` headers | [FACT / EXTERNAL] | Low for WP07 (no nextId call in WP07 scope); medium for the future counter-integration package | Recorded in §5 B1; relevant only to C-4 resolution in the future package — no WP07 action |
| R-7 | Naming collision if a future F1 service set changes the adapter's constructor | Design robustness | Low | `F1AdapterServices` mirrors the constructor exactly; any F1-constructor change is an F3-visible integration change and would flow through normal WP06-style contract review — no invention here |

No conflict with the accepted baseline was identified (§2).

---

## 10. Proposed WP07-02 Implementation Scope (derivable without unapproved responsibilities)

Upon owner acceptance of this design, WP07-02 comprises:

1. **One new production class:** `Feature3CompositionRoot` (+ the nested `F1AdapterServices` record) in `com.errorocc8.smartsttudentbudgettracker.advisor.application`, implementing §4 exactly — null validation, four constructions in the fixed order, facade return.
2. **No other production changes:** zero modifications to existing F3 classes, F1/F2 classes, contracts, `pom.xml`, or build configuration.
3. **Tests (per accepted v1.2 WP07-03 scope rules, stub-qualified):** bundle rejects null required services; `createFacade` rejects null arguments; the produced facade satisfies the existing WP06 facade contract behaviour; an unready-service injection yields `StateIntegrityException` semantics at request time (decision 7) — clearly labelled as stub-backed, never as production end-to-end verification (C-2 outstanding).
4. **Explicitly out of WP07-02:** counter registration/`id_counters.txt` writes (C-4, future package); F1/F2 loading or construction; month-key derivation (C-5); readiness API adoption (C-6); GUI; scoring/snapshot/persistence/AI (D-3 Option B); `FinancialAssessmentService`.

---

## 11. Acceptance Criteria

Ready for owner review when — mapped to the work order §6 checklist:

- [x] Every component has an explicit construction owner — §3 matrices (F1 → Amzar, F2 → Fawwaz, F3 components → F3, composition root → F3, bootstrap → Khairul [P1 **APPROVED**, Revision 1.1]).
- [x] F1/F2 service lifecycle remains with the respective owners — §5 guarantees 1–2, §8 diagram hand-off annotations, approved P1 boundary clarification.
- [x] Project-level bootstrap responsibility is explicitly addressed — §3.4 (P1 **APPROVED**; counter registration explicitly excluded; P2 consistent with the approved orchestration scope).
- [x] F3 Composition Root responsibilities are unambiguous — §4 (receives / constructs / never-performs lists, API, validation, exception behaviour).
- [x] Actual constructor dependencies inspected — `F1EvidenceAdapter` (10 params, 4 required), `F2EvidenceAdapter(F2ReadAdapter)`, `EvidenceAssembler(f1, f2)`, `AdvisoryFacade(EvidenceAssembler)`, `BudgetPlannerService(IdCounterRepository, F1ReadAdapter)`, `DefaultF2ReadAdapter(BudgetPlannerService)`, F1 service constructors [FACT, §3/§4/§5 citations].
- [x] Startup sequence complete and technically feasible — §5; every step cites verified public constructors/methods; no step requires a nonexistent API.
- [x] F1 readiness limitations represented honestly — §6.1: no accessor, no simulation, no probing, no construction-time claim; contractual + defensive; C-6 routed to Amzar.
- [x] C-2..C-6 correctly recorded and routed — §7 table with block-vs-restrict classification (none blocks construction).
- [x] No F1/F2 contract modified or assumed — §2 conflict check: none; §4 uses only existing, inspected signatures.
- [x] No counter registration included — §4.2, §5, §7 (C-4), §10 exclusions.
- [x] D-3 Option B intact — §2 constraints restated; the composition chain performs no scoring, `FinancialAssessmentResult` construction, coordinator invocation, snapshot capture, or persistence.
- [x] WP07-02 scope derivable without unapproved responsibilities — §10 derives solely from accepted decisions, the approved P1 assignment, and the one remaining [OWNER-DECISION] (§4.3) this document requests.

---

*End of WP07-01 design report, Revision 1.1. Submitted for Khairul's review; implementation (WP07-02) awaits explicit acceptance of this design, including the **one remaining owner decision** (§4.3 API/`F1AdapterServices` record shape — P1 bootstrap ownership is already APPROVED and no longer open).*
