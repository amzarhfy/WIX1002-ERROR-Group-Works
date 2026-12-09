# WP07-TP-01 — Application Foundation Readiness & Scope Review (Revision 1.2, Micro-Correction)

**Project:** Smart Student Budget Tracker
**Feature:** Feature 3 — Financial Advisor
**Review Task:** WP07-TP-01 (READ-ONLY TECHNICAL REVIEW)
**Implementation Package Identifier (proposed):** WP09 — Application Foundation (see §4; verified unique)
**Reviewer:** ILMUcode assistant (acting under work order WP07-TP-01)
**Feature 3 Owner / Project review:** Khairul
**Revision:** 1.2 — micro-correction per project-owner instructions dated 2026-12-06 (documentation-only). All accepted technical findings and decisions from Revision 1.1 are preserved.
**Status:** SUBMITTED FOR PROJECT-OWNER REVIEW — NOT SELF-APPROVED, NOT FORMALLY ACCEPTED

**Revision history:**
- v1.0 (2026-12-06): initial readiness review.
- v1.1 (2026-12-06): correction-only revision — WP06 closure traceability confirmed and recorded as CLOSED; F1 readiness-validation contract clarified (no public readiness accessor exists — verified in source); `id_counters.txt` policy clarifications; unique work-package identifier research (WP09 proposed); external-dependency ownership assigned from authoritative records (C-2, C-3 redefined); composition-verification scope clarified; breakdown renumbered to WP09-01..WP09-04.
- v1.2 (2026-12-06): micro-correction — C-2 ownership confirmed by the project owner (Amzar/Fawwaz/Khairul all CONFIRMED; implementation itself remains outstanding); §1.3 restructured to distinguish governance preconditions from technical/external conditions; counter registration (F3ASM/F3SNP) removed from WP09-02 and deferred to a future separately authorised package; C-4 retained as an unresolved policy dependency for future counter integration. No other findings changed.

---

## 1. Executive Summary and Readiness Verdict

### 1.1 Verdict

**READY WITH CONDITIONS** for a bounded implementation package — proposed identifier **WP09, Application Foundation** — limited to Feature 3 application-layer dependency wiring (the D-4 composition responsibility). The verdict is not unconditional because several cross-feature dependencies and one owner decision (the package identifier) remain outstanding; it is not NOT-READY because everything inside Feature 3's own ownership boundary is implemented, tested and correctly layered for a composition root to consume.

### 1.2 One-Paragraph Basis (unchanged findings, v1.0)

Source inspection confirms that Feature 3's application layer currently consists of a thin, stateless presentation boundary (`AdvisoryFacade` → `EvidenceAssembler` → two `Feature3EvidenceRetriever` adapters) that is complete and self-contained for the D-3 Option B scope: no scoring, no snapshot, no persistence writes, no AI. The application entry point `SmartSttudentBudgetTracker.main` is still a Hello-World stub; nothing anywhere in production source constructs the facade, the adapters, or any F1/F2 service — wiring exists only in test code against stubs. The proposed `FinancialAssessmentService` orchestration class is **not currently necessary**: every responsibility it would hold beyond the existing facade chain depends on the deferred scoring/persistence pipeline, and adding it now would either duplicate the facade or require placeholder scoring (explicitly forbidden). The implementable core is therefore narrow: define and implement the Feature 3 composition root at the facade's existing constructor seam, plus the minimal project-bootstrap decisions needed to feed it ready services. Two external dependencies — the missing production implementation of F2's `F1ReadAdapter` interface (C-2), and F2-side confirmation of `DefaultF2ReadAdapter`'s status (C-3) — bound what can be verified end-to-end and are routed to their owning features, not solved by F3.

### 1.3 Condition Status: Resolved vs Outstanding

**Resolved by this revision:**

| # | Item | Resolution source |
|---|---|---|
| R-1 (was Risk #1) | WP06 closure traceability | Project owner confirms WP06-06 approved; WP06 recorded CLOSED (§2) |
| — | WP06-05 accepted and closed status | Preserved unchanged (§2) |
| — | Package identifier ambiguity | WP09 verified unused in all project documentation (§4) |
| — | External-dependency ownership | C-2/C-3 owners confirmed (§5): Amzar, Fawwaz, Khairul |

**Governance preconditions (owner decisions — NOT technical dependencies):**

These are approval authorities reserved to the project owner. They are not engineering constraints, and their absence does not indicate any technical blocker in this report's findings.

| # | Governance precondition | Authority |
|---|---|---|
| G-1 | Owner acceptance of the composition design (WP09-01 output) | Khairul |
| G-2 | Confirmation of WP09 identifier adoption | Khairul |
| G-3 | Explicit implementation authorisation (work-order issuance) | Khairul |
| G-4 | Approved scope boundary (composition wiring only; no F1/F2 construction or lifecycle control by F3) | Khairul |

**Technical/external conditions (each gates a specific step, not the whole package):**

| # | Condition | Owner | Gates |
|---|---|---|---|
| C-2 | F2 needs a production `F1ReadAdapter` implementation; F3 cannot supply it. **Ownership CONFIRMED** (Amzar — F1 contract agreement; Fawwaz — F2 production implementation; Khairul — coordination). The implementation itself remains OUTSTANDING. | Amzar + Fawwaz (Khairul coordinating) | Production end-to-end verification only |
| C-3 | F2-side confirmation that `DefaultF2ReadAdapter` (and its PROPOSAL-status documentation) is the approved production implementation | Fawwaz | Production end-to-end verification only |
| C-4 | Shared `id_counters.txt` policy unresolved (incompatible F2/F3 header formats) | Khairul + Amzar + Fawwaz | Future counter integration only (deferred package); Application Foundation wiring unaffected |
| C-5 | Production month-key / `f2BudgetPeriodIds` derivation (caller-owned per CR-03 Option A rule 2) has no designated production caller | Khairul / Nizar (GUI owner) | Production invocation only |
| C-6 | F1 exposes **no public readiness accessor** (verified in source); a readiness API/contract change is an F1-owner dependency requiring approval | Amzar | Composition-root readiness claims only (§3.2) |

---

## 2. Accepted WP01–WP06 Baseline (CONFIRMED; WP06 CLOSED)

Per the review work order and the project owner's confirmation in the correction instructions, the following are completed and accepted:

- **WP-01** — Package and source preparation.
- **WP-02** — Shared domain foundation.
- **WP-03** — Array storage foundation.
- **WP-04** — TXT persistence foundation.
- **WP-05** — Validation and exception foundation.
- **WP-06 — Integration Boundaries: CLOSED.** The closure record referenced by this report is `WP06-06_TP-01_INTEGRATION_CLOSURE_READINESS_REPORT.md` (verdict "READY TO CLOSE WP06 — CONDITIONAL on COND-A or COND-B (owner's election)", "READY WITH CONDITIONS" executive verdict, no BLOCKER classifications). The project owner confirms **WP06-06 is approved**; this report therefore records WP06 as formally closed following that approval and does not describe WP06-06 as pending, proposed, or unverified. **WP06-05's accepted and closed status is preserved unchanged.** Closure scope confirmed: F1 and F2 evidence adapters, shared retrieval contract, evidence assembly pipeline, `AdvisoryFacade`, `AdvisoryRequest`, `AdvisoryResult`, accepted COND-A for the `RetrievalIssue` reason-preservation limitation.
- Administrative report harmonisation and outstanding Git/project-tracker updates do **not** reopen WP06 technical scope.

Previously reported (NOT independently re-executed in this review): cumulative suite at WP06-05 close of 596 tests / 0 failures per the WP06-05 and WP06-06 reports. This review performed no builds and no test execution.

---

## 3. F1 Readiness Validation Contract (corrected per instruction 2)

### 3.1 Mandatory composition-root readiness contract (CONFIRMED, unchanged)

The Feature 3 composition root **must**:

1. **Reject null dependencies** — fail-fast `IllegalArgumentException` for every supplied dependency, matching the existing constructor convention in `AdvisoryFacade` and `EvidenceAssembler` (source-inspected).
2. **Never call F1 `loadExisting()` or `initializeEmpty()`** from F3 code — decision 8 (WP06-03), enforced in adapter source and re-confirmed.

### 3.2 Readiness verification: source-inspected fact (corrected finding)

**F1 does NOT expose a public, non-I/O readiness accessor.** Source inspection of `service/*.java` (2026-12-06) verified: every F1 service that gates reads (e.g. `TransactionService`, `SavingsService`, `DebtAccountService`, `FinancialAdjustmentService`, `DebtCommitmentService`, `DebtPaymentAllocationService`, `PayLaterInstallmentService`, `SubscriptionService`, `CategoryService`) holds `ready` as a **private field with no public getter**; readiness manifests only as an `IllegalStateException` ("Load existing data or confirm a new empty history first") thrown from the first unready read. `F1EvidenceAdapter.guardReady` converts that exception to `StateIntegrityException` (decision 7). `AccountBookService`, `FinancialSummaryService` carry no ready flag at all.

Consequences, recorded as binding constraints:

- The composition root **must not claim to verify F1 readiness during construction**. No such verification is possible through F1's current public surface, and no readiness check may be simulated (e.g. by probing a read) — that would be an unauthorised I/O side effect and an invented contract.
- F1 readiness is therefore guaranteed **contractually** (owner guarantee that supplied services are loaded) and observed **defensively** (a not-ready service fails at first use via `StateIntegrityException`, message preserved — decision 7). This is honest and fail-closed, but it is not construction-time verification, and no WP09 acceptance criterion may state otherwise.
- **A public readiness accessor (e.g. `boolean isReady()`) or an equivalent readiness contract on F1 services is recorded as an F1-owner dependency requiring Amzar's approval** (condition C-6). If approved in a future F1 work package, WP09 may adopt it and document its exact contract; until then it remains out of scope for F3.

### 3.3 Remaining accepted findings (preserved from v1.0 §4–§6)

Preserved unchanged: presentation-boundary adequacy of `AdvisoryFacade` (thin, stateless, single delegation; no second facade); `FinancialAssessmentService` assessed as DEFERRED (would duplicate the facade or require placeholder scoring); no dependency injection beyond constructor injection anywhere in the chain; the full construction chain mapping; the Hello-World entry point; the ownership split between the Feature 3 composition slice and the project-level bootstrap responsibility.

---

## 4. Unique Work-Package Identifier (corrected per instruction 4)

**Finding: WP07 is NOT cleanly available.** Source used: repository-wide inspection of all Markdown documentation under `docs/` (executed 2026-12-06, case-sensitive identifier sweep). Results:

- **`WP07` / `WP-07`** appears in three authoritative WP06 documents — `WP06-05_TP-01_ADVISORY_FACADE_DESIGN_REPORT.md`, `WP06-06_TP-01_INTEGRATION_CLOSURE_READINESS_REPORT.md`, `WP06-TP-01_INTEGRATION_BOUNDARIES_READINESS_REPORT.md` (plus `WP06-02A` and `WP06-04` passing references) — always attached to **action contracts, ResponseCode/ExecutionStatus vocabularies and AI advisory generation**. Reusing WP07 for Application Foundation would collide with those recorded deferrals (the v1.0 Risk R-1 label collision).
- **`WP08`** appears in no authoritative document (only a passing "WP07/08" phrase in WP06-04 and the v1.0 report itself).
- **`WP09` and `WP10`** appear **nowhere** in any project documentation.

**Proposal (requires owner confirmation — governance precondition G-2):** adopt **`WP09 — Application Foundation`**, preserving the descriptive name required by the instructions, with sub-packages WP09-01..WP09-04 (§6). WP09 was selected over WP08 to leave a gap after the WP07 references already recorded in the WP06 documents, avoiding ambiguity with their action-contract/AI deferral semantics. WP10 remains reserved as an alternative should the owner prefer a different allocation.

**No implementation work order is issued under any identifier in this task.** Work-order issuance under WP09 (or another owner-selected identifier) is governed by precondition G-2 (adoption confirmation) and G-3 (explicit implementation authorisation).

---

## 5. External Dependencies and Ownership (corrected per instruction 5)

Ownership is taken from the authoritative record `docs/project/DEVELOPER_RESPONSIBILITY_MATRIX.md` (feature ownership table, lines 41–61: Amzar — Feature 1; Fawwaz — Feature 2; Khairul — Feature 3 and backend coordination; Nizar — frontend). No ownership is invented; where the records do not assign an owner, it is marked UNASSIGNED / TO BE CONFIRMED.

### C-2 — Production `F1ReadAdapter` implementation (EXTERNAL DEPENDENCY)

F2's `BudgetPlannerService(IdCounterRepository, F1ReadAdapter)` requires an implementation of F2's `F1ReadAdapter` interface; none exists in production source (test stubs only). The interface javadoc (`budgetplanner/integration/F1ReadAdapter.java`) states its method set "must be agreed with Amzar (Feature 1 side) and Khairul (coordination) before integration".

- **Contract agreement:** Amzar (Feature 1 owner) — **CONFIRMED** (named in the interface's own javadoc; ownership established in the earlier work-package assignment).
- **Production implementation:** F2 side — Fawwaz (Feature 2 owner) — **CONFIRMED** (ownership established in the earlier work-package assignment; not pending). The **implementation itself remains outstanding** — ownership confirmation and implementation completion are distinct: ownership is settled, the work is not yet done.
- **Coordination:** Khairul (Project Leader) — **CONFIRMED**.
- **F3 action:** none. F3 must not implement this interface (inventing a cross-feature contract is forbidden).

### C-3 — F2-side confirmation of `DefaultF2ReadAdapter` (EXTERNAL DEPENDENCY)

`DefaultF2ReadAdapter`'s javadoc still reads "Implementation status: PROPOSAL supporting the proposed F2ReadAdapter interface; subject to joint review with the Feature 3 owner."

- **Responsible owner:** Fawwaz (Feature 2 owner) — the class lives in F2's integration package and F2 owns its implementation status. (The "joint review with the Feature 3 owner" it names is Khairul, acting as F3 owner.)
- **F3 action:** none beyond awaiting confirmation; F3 treats `F2ReadAdapter` (the frozen interface, WP06-01 Q1) as its only dependency.

### Other external dependencies (preserved from v1.0 §10, ownership now explicit)

| Item | Owner | Status |
|---|---|---|
| Shared `id_counters.txt` policy (C-4) | Khairul to convene; Amzar (F1 counters), Fawwaz (F2 `IdCounterRepository`) as affected owners | UNRESOLVED — gates future counter integration only; see §5.1 |
| Readiness accessor / readiness contract (C-6) | Amzar | NOT EXPOSED — awaiting F1-owner approval |
| Month-key / `f2BudgetPeriodIds` production derivation (C-5) | Khairul / Nizar (GUI owner) | UNASSIGNED in production |
| GUI implementation | Nizar | Deferred, unscheduled in reviewed documents |
| D-1 frequency vocabulary, D-7 AME completeness, MNRI classification, BOF definition, F2 alert fix | Amzar / Fawwaz per WP06-06 | Open, honestly disclosed in results |

### 5.1 Shared `id_counters.txt` policy — clarifications (per instruction 3)

The finding stands: F3's `IdCounterManager` writes header `#ID_COUNTERS|schemaVersion=1`; F2's `IdCounterRepository` writes `#SCHEMA_VERSION=1` / `#ENTITY=id_counter` — incompatible expectations over the same `data/id_counters.txt` (source-inspected). Clarified constraints:

1. **Application Foundation composition wiring may proceed without counter registration.** The evidence-stage workflow allocates no IDs; counter registration is decoupled and separately gated.
2. **Neither F1 nor F2 implementation may be changed unilaterally by F3.** The policy must be resolved by the affected owners (F2's `IdCounterRepository` format, F1's counter expectations, F3's `IdCounterManager` registry as F3's own component).
3. **No startup counter registration and no shared-file writes may be enabled until the shared-file policy is explicitly resolved and approved by the relevant owners.** WP09-02 (§6) enforces this: counter registration is entirely outside Application Foundation scope (see §6, WP09-02).

---

## 6. Corrected Application Foundation Work-Package Breakdown (WP09 — PROPOSED, requires owner authorisation)

The four-package breakdown is preserved from v1.0 with the corrections applied. Sub-package numbering follows the proposed WP09 identifier (§4); all sub-package identifiers inherit its unconfirmed status until governance precondition G-2 (identifier adoption) is resolved.

### WP09-01 — Composition-Root Ownership and Bootstrap Design (TP, design only)

1. **Objective:** owner-approved design of the boundary between project-level bootstrap and the Feature 3 composition slice; resolution routing for C-2, C-3, C-4, C-5, C-6 to their owners.
2. **Production components:** none (design report).
3. **Dependencies:** this report; Architecture §1.3/§3; WP06-05 design §3.6; WP06-06 §10.
4. **Public API:** n/a.
5. **Ownership boundaries:** F3 proposes only its own slice; F1/F2 bootstrap designs remain with their owners.
6. **Preconditions:** owner acceptance of this report (or amendments).
7. **Acceptance criteria:** owner-approved composition design stating which objects F3 constructs, which it receives, and the startup readiness contract (per §3.2: contractual guarantee, no construction-time readiness verification claim unless C-6 is approved first).
8. **Exclusions:** any code; any F1/F2 construction policy decided unilaterally by F3.

### WP09-02 — Feature 3 Composition Root Implementation

1. **Objective:** implement the D-4 F3 composition root at the facade's constructor seam.
2. **Required production components:** one F3-owned class (e.g. `advisor/application/Feature3CompositionRoot` — exact name a WP09-01 design decision) that: (a) rejects every null dependency; (b) constructs `F1EvidenceAdapter`, `F2EvidenceAdapter`, `EvidenceAssembler`, `AdvisoryFacade`; (c) performs **no** F1 readiness verification beyond the contractual requirement (C-6 outstanding) and **no** F1 `loadExisting`/`initializeEmpty` calls; (d) performs **no counter registration and no startup writes to `id_counters.txt`** — F3ASM/F3SNP registration is NOT part of Application Foundation and is deferred to a future separately authorised package that requires ID allocation (C-4 retained there as an unresolved policy dependency).
3. **Dependencies:** WP06 production classes; ready F1 services and an `F2ReadAdapter` supplied as parameters by the project bootstrap/caller.
4. **Expected public API:** roughly `AdvisoryFacade createFacade(F1ServicesBundle, F2ReadAdapter)` — constructor-injected, fail-fast, no statics.
5. **Ownership boundaries:** F3 constructs F3-owned integration and assembly components **from dependencies supplied by F1/F2**; F3 does **not** take over F1/F2 service construction or lifecycle; never calls F1 loading methods (decision 8); never constructs F2 internals; no counter/ID-allocation responsibilities.
6. **Preconditions:** WP09-01 accepted (G-1); scope boundary approved (G-4); C-2/C-3 dispositions recorded (they bound verification, not construction).
7. **Acceptance criteria:** facade produced by the root passes existing WP06 facade contract behaviour unchanged; null dependency → fail-fast exception (WP05 convention); **zero counter-file writes and zero counter registrations at any point**; D-3 Option B audit clean (consistent: the evidence-stage workflow allocates no IDs).
8. **Exclusions:** `FinancialAssessmentService` (not implemented at this stage); month-key derivation; GUI code; F1/F2 construction; any new cross-feature contract; scoring, `FinancialAssessmentResult` construction, assessment coordinator invocation, snapshot capture, assessment persistence (D-3 Option B binding).

### WP09-03 — Composition Verification (tests only; scope clarified per instruction 6)

1. **Objective:** verify the root's wiring with real constructor chains as far as ownership allows.
2. **Production components:** none.
3. **Dependencies:** WP09-02; F1 service real constructors (in-memory/temp-dir fixtures per existing F1 test conventions); F2 chain via `DefaultF2ReadAdapter` + `BudgetPlannerService` with the existing test-stub `F1ReadAdapter`.
4. **Public API:** n/a.
5. **Ownership boundaries:** test-only construction of F1/F2 objects is the established D-4 pattern; production boundaries unchanged; verification stays within the approved F3 boundary.
6. **Preconditions:** WP09-02 complete.
7. **Acceptance criteria:** a request through the root-built facade returns a successful/failed `AdvisoryResult` per the WP06 contract; unready-service injection produces `StateIntegrityException` semantics (decision 7); full suite remains green; **test naming/comments explicitly mark stub-backed tests as such** and no test is described as full production end-to-end verification.
8. **Exclusions:** **full production end-to-end verification is explicitly excluded** — it is conditional on C-2 (and C-3) and must not be claimed on the basis of test doubles; scoring tests.

### WP09-04 — Application Foundation Closure Review (TP, read-only)

1. **Objective:** owner-facing closure verification against this report's conditions.
2. **Components:** closure report; verdict.
3. **Acceptance criteria:** G-1..G-4 and C-2..C-6 dispositions recorded; D-4 closed or consciously re-scoped; production-readiness claims qualified by outstanding C-2/C-3/C-4/C-5/C-6; deferral list (including future counter registration under C-4) carried forward.
4. **Exclusions:** self-approval.

**Explicitly excluded from all of WP09:** scoring pipeline, FHS, `FinancialAssessmentResult` construction, `AssessmentTransactionCoordinator` invocation, snapshot capture, assessment persistence, AI advisory generation, `FinancialAssessmentService`, GUI implementation, verification work outside the approved F3 boundary.

---

## 7. Preserved Design Constraints (per instruction 7, restated)

- No additional `FinancialAssessmentService` at this stage (DEFERRED to the scoring/persistence package).
- `AdvisoryFacade` remains the presentation boundary; no second facade.
- The F3 composition root constructs F3-owned integration and assembly components **from dependencies supplied by F1/F2**.
- F3 does not take over F1/F2 service construction or lifecycle.
- D-3 Option B remains binding: no scoring, no `FinancialAssessmentResult` construction, no assessment coordinator invocation, no snapshot capture, no assessment persistence.
- Java 25 LTS / Maven / release 25 / no preview features / plain arrays with separate counters / no Collections in advisor production storage / existing exception and TXT conventions — all preserved; no `pom.xml` or build changes.

---

## 8. Risks (updated)

| # | Risk | Severity | Mitigation / status |
|---|---|---|---|
| R-1 | ~~WP07 label collision~~ | **RESOLVED** | WP09 proposed with documented identifier evidence (§4); adoption pending G-2 |
| R-2 | `id_counters.txt` dual-writer conflict | High if enabled | Eliminated from Application Foundation: no counter registration or startup writes in WP09-02; counter integration deferred to a future separately authorised package, where C-4 must be resolved first (§5.1) |
| R-3 | Missing `F1ReadAdapter` tempts over-claiming readiness | Medium | Verification scope restricted (§6 WP09-03); production claims conditional on C-2 |
| R-4 | Unassigned project-bootstrap ownership | Medium | WP09-01 decides the ownership boundary |
| R-5 | Month-key derivation without a production owner | Medium | C-5 recorded as a GUI/caller contract decision |
| R-6 | Uncommitted WP06 baseline deliverables on `feat/f3-core-foundation` | Low | Owner-authorized commit/PR per conventions |
| R-7 | No F1 readiness accessor — a not-ready service fails only at first use | Low | Contractual guarantee + defensive `StateIntegrityException` (fail-closed); permanent fix is C-6 via Amzar |

---

## 9. Final Readiness Recommendation

**READY WITH CONDITIONS** for the proposed **WP09 — Application Foundation** package (WP09-01..WP09-04), conditioned on the governance preconditions G-1..G-4 and the outstanding technical/external conditions C-2..C-6 in §1.3.

Concrete basis (preserved from v1.0, all source-inspected): the facade constructor seam admits a composition root without modifying any existing production class; the existing application layer needs no additional orchestration; D-3 Option B is intact in source; WP06 is CLOSED per the owner's confirmation of WP06-06 and its closure record. The corrections in this revision narrow the verification claims honestly: F1 readiness cannot be verified at construction time today (no public accessor — C-6), composition verification is stub-qualified rather than production end-to-end (C-2/C-3, ownership confirmed, implementation outstanding), and counter registration is entirely outside Application Foundation scope, deferred to a future separately authorised package behind the C-4 policy decision.

This revised report does not self-approve the breakdown, the WP09 identifier, or any implementation work order, and is not declared formally accepted. No implementation, source modification, build, test, or Git operation was performed in this correction task.
