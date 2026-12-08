# WP08-02 — Backend Verification Baseline & Execution Preparation (v1.1)

**Project:** Smart Student Budget Tracker — Feature 3 — Financial Advisor
**Work Package:** WP08-02 (Read-only verification and planning)
**Owner:** Khairul — Feature 3 Owner / Backend & Integration Lead
**Date:** 2026-12-08
**Revision:** 1.1 — owner decision incorporated: the five deleted WP08-01 Rev-1.2 documents are **accepted as intentional documentation consolidation (Option B)**; the deletion-related outstanding owner decision is removed; no other findings changed
**Status:** SUBMITTED FOR OWNER REVIEW — NOT SELF-APPROVED; no implementation begun; no tests or builds executed by this task
**Authoritative inputs:** `WP08-01_IMPLEMENTATION_INVENTORY.md` (v0.3, COR-01..COR-04); `WP08-01_IMPLEMENTATION_GAP_AND_DISCREPANCY_REGISTER.md` (v1.2, G-14 RESOLVED — Option A: Full-Spec Completion of F3 Backend + Essential Backend Cross-Feature Integration); spec `FEATURE_3_FINANCIAL_ADVISOR.md` v1.0

---

## Owner Decision Record — Documentation Consolidation (Option B)

| Attribute | Value |
|---|---|
| Decision | **Option B — Accept Intentional Documentation Consolidation** |
| Decision owner | Khairul (Feature 3 Owner / Backend & Integration Lead) |
| Decision scope | The five tracked working-tree deletions of the WP08-01 Rev-1.2 documents are **accepted as intentional**; **no restoration is required** |
| Rationale | The five documents describe an earlier implementation and verification state — particularly before the WP09 AI integration work and the subsequent WP08-01 inventory/gap-register consolidation |
| Historical recovery | The historical contents remain recoverable through **Git history** (commit `87e31f0` and earlier); the deletions are uncommitted working-tree state only |

**Intentionally superseded documents (5):**

1. `WP08-01_DOCUMENTATION_GAP_REGISTER.md`
2. `WP08-01_EXTERNAL_DEPENDENCY_AND_RISK_REGISTER.md`
3. `WP08-01_FEATURE_3_READINESS_ASSESSMENT_REPORT.md`
4. `WP08-01_REQUIREMENT_TRACEABILITY_MATRIX.md`
5. `WP08-01_VERIFICATION_PLAN.md`

**Continuing reference value (owner-directed):** these historical documents are **not** without reference value — their requirements, acceptance criteria, and historical decisions (e.g. the §28 acceptance criteria catalogue in the traceability matrix, the verification-phase structure in the verification plan, the C-condition register in the dependency/risk register) may still be consulted where relevant via Git history. However, **their old implementation-state claims (pre-WP09 class/test counts, "no AIHelper reference", uncommitted-tree descriptions, etc.) must not override newer evidence** — the v0.3 inventory and the v1.2 register are the authoritative current-state records.

**Accepted current WP08-01 baseline (2 documents):**

1. `WP08-01_IMPLEMENTATION_INVENTORY.md` — v0.3
2. `WP08-01_IMPLEMENTATION_GAP_AND_DISCREPANCY_REGISTER.md` — v1.2

**Confirmation:** the repository deletions of the five superseded documents remain accepted; no restoration is required; the working-tree deletions are therefore a **resolved owner decision**, not an outstanding item (previously action #1 in §5).

---

## 1. WP08-02-A — Repository State Verification

| Attribute | Current verified value | vs recorded checkpoint |
|---|---|---|
| Branch | `feat/f3-core-foundation` | Same |
| HEAD | `87e31f0` — "feat(f3): consolidate application foundation and advisory integration" | **Same** — no new commits |
| Working-tree delta vs `87e31f0` | **5 tracked files deleted** (uncommitted `D` entries): the five WP08-01 Rev-1.2 documents — `WP08-01_DOCUMENTATION_GAP_REGISTER.md`, `WP08-01_EXTERNAL_DEPENDENCY_AND_RISK_REGISTER.md`, `WP08-01_FEATURE_3_READINESS_ASSESSMENT_REPORT.md`, `WP08-01_REQUIREMENT_TRACEABILITY_MATRIX.md`, `WP08-01_VERIFICATION_PLAN.md` — **now accepted as intentional documentation consolidation (Owner Decision Record above; Option B, no restoration required)** | **NEW since the inventory audit; RESOLVED by owner decision** |
| Untracked additions | `WP08-01_IMPLEMENTATION_INVENTORY.md` (v0.3, canonical), `WP08-01_IMPLEMENTATION_GAP_AND_DISCREPANCY_REGISTER.md` (v1.2), `TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md` | Consistent with v0.3's records plus the two accepted WP08-01 outputs |

**Consistency assessment:** the two accepted WP08-01 documents remain **consistent with the current repository** — v0.3's code/test counts (66 production types, 683 `@Test`, 57 live classes) and v1.2's finding register were verified against this same HEAD and nothing in `src/` has changed since. The five deleted Rev-1.2 documents are **accepted intentional consolidation (Option B)**: they are superseded, their contents remain recoverable via Git history, and their historical implementation-state claims do not override the v0.3/v1.2 records. With the owner decision recorded above, **there is no outstanding repository-state decision** — the working-tree state (2 accepted WP08-01 documents untracked, 5 superseded documents deleted, TEMP report untracked) is fully dispositioned.

**Surefire state:** unchanged from v0.3 — 57 current XMLs (23:23, pre-commit `87e31f0` by ~45 min) + 1 stale orphan (`…Wp0903AdvisoryGuidanceAndFacadeIntegrationTest`, 21:16). **No fresh post-commit run exists** — G-01 remains open and is the first verification action (§5).

---

## 2. WP08-02-B — Verification Baseline

### 2.1 Existing test coverage relevant to the four packages

| Package | Existing reusable tests | What they already cover |
|---|---|---|
| **G-02 (FA scoring/FHS)** | `FinancialAssessmentResultTest` (22), `AssessmentDomainResultTest` (37), `IndicatorResultTest` (8), `MetricResultTest` (10), `MnriResultTest` (10), `ContextualEvidenceTest` (8), `IndicatorCodeTest` (6) — all carrier-invariant tests; `Wp0604EvidenceAssemblyTest` (32) proves the input side (statuses, never-zero, D-6) | Value-domain invariants of every scoring output type; `AssessmentInput` slot statuses the scoring engine will consume |
| **G-19 (persistence wiring)** | `Wp04StoresAndRepositoriesTest` (11), `Wp04DurabilityHardeningTest` (15), `Wp04TransactionCoordinatorTest` (11), `Wp04CorrectiveVerificationTest` (10), `Wp04WriteAheadJournalTest` (14), `Wp04IdCounterManagerTest` (9), `Wp04Fixtures` (shared fixture factory) | Full isolated durability/atomicity/WAL-recovery behaviour of the very components to be wired |
| **G-03 (Insights)** | None dedicated. Adjacent: `Wp0604*` (evidence statuses feed insights), WP09 classifier/session tests (pattern reference for pure-deterministic + bounded-state design) | Insight input-side statuses only |
| **G-15 (FAP/PM/GM)** | None dedicated. Adjacent: `F2F3IntegrationBoundaryTest` (9) for F2 contract patterns; WP09 session-manager tests for bounded-lifecycle patterns | Nothing package-specific |

**Test-infrastructure assets to reuse:** `Wp04Fixtures` (persistence fixtures), `@TempDir` + per-instance file naming conventions (WP06-03/WP07-03 patterns), the loopback `HttpServer` pattern (`AIHelperTest`), real-F1-chain fixtures (`Wp0703CompositionVerificationTest.readyStack()`), the stub-`F1ReadAdapter` recording pattern, and plain-array/counter conventions.

### 2.2 Mandatory acceptance criteria → verification evidence mapping (spec §28 + §3.9)

| Criteria group | Verification evidence required (per G-14 scope — all MANDATORY) | Current state |
|---|---|---|
| FA-AC-01..02 (FHS eligibility/coverage) | New scoring tests: <2 eligible domains → no FHS; ≥2 → FHS + coverage | **Absent** (G-02) |
| FA-AC-03/05 (never-zero, no ÷0) | New scoring tests consuming the already-tested input statuses | Partially proven at input level only |
| FA-AC-06/07 (ETIR 100%→1.00, >100%→0) | Boundary tests | **Absent** |
| **§3.9 five categories** | Boundary (DCRI 0/20/20.01/40/40.01/60/60.01%; ODTI 0/25/25.01/50/50.01/75/75.01%; PAS DPD 0/1/30/31/60/61/90/91), monotonicity, extreme-value, missing-data, regression | **Absent — gate: a scoring function cannot contribute to operational FHS until all five pass** (spec §3.9) |
| FI-AC-01..06 | New insight tests | **Absent** (G-03) |
| AP-AC-01..06 | New action tests | **Absent** (G-15) |
| GM-AC-01..04 | New goal tests | **Absent** (G-15) |
| INT-AC-01..04 | New cross-module action tests (C-2-dependent for end-to-end) | **Absent** (G-15) |
| AI-AC-01..05 | Backend AI tests (already partially built: log-before-return, withholding, sanitisation pending D-D) | Partial (G-17/G-18 pending) |
| Persistence integrity (§19.3, CF-11) | Wiring tests through facade; existing WP04 durability tests reusable | **Absent at facade level** (G-19) |

### 2.3 Tests that must be added per package (proposed strategy)

- **G-02:** per §3.9 — five test classes minimum (boundary/monotonicity/extreme/missing-data/regression) with the exact spec boundary values above; plus FHS eligibility tests (FA-AC-01/02); plus wiring tests proving `AdvisoryResult` now carries `FinancialAssessmentResult` when the package authorises that contract extension.
- **G-19:** facade-level persistence tests (assess → coordinator → repos → files under `@TempDir`), WAL recovery-through-facade test, C-4-clean snapshot tests (only after C-4), reuse of `Wp04Fixtures`.
- **G-03:** trigger/family/lifecycle/cooldown unit tests (FI-AC-01..06), baseline/anomaly tests with ≥3-month/6-observation limits, severity/priority tests, detection-vs-notification separation test.
- **G-15:** ActionID idempotency + stale-state tests (AP-AC-01..06), three-measure separation tests (BR-18), goal formula/lifecycle tests (GM-AC-01..04), feasibility-capacity math tests.

---

## 3. WP08-02-C — Dependency Readiness

| Dependency | Current evidence | F3-owned task? | External owner | Readiness for G-02/G-19/G-03/G-15 |
|---|---|---|---|---|
| **G-04 / C-4** shared counter contract | Unresolved; `IdCounterManager` vs `IdCounterRepository` header conflict; WP09 respected it; `SHARED_ID_COUNTER_CONTRACT_DRAFT.md` still DRAFT | No — owner decision (Khairul convenes; Amzar/Fawwaz affected) | Khairul+Amzar+Fawwaz | **Blocks only the snapshot-capture portion of G-19/G-02** (per the C-4 boundary); independent scoring and non-snapshot persistence wiring can proceed without it |
| **G-05 / C-2** production `F1ReadAdapter` | 0 production implementations; PROPOSAL javadoc | No | Fawwaz (impl) / Amzar (contract) | Blocks production end-to-end F1→F2→F3 only; **does not block** G-02/G-03/G-15 backend implementation or their unit/integration tests (stub-backed patterns established) |
| **G-06 / C-3** `F2ReadAdapter`/`DefaultF2ReadAdapter` confirmation + C1 fix | PROPOSAL javadocs; C1 acknowledged-alert defect live | No | Fawwaz | Same as C-2: gates production sign-off, not backend implementation |
| **G-17 / D-D** ILMU Web Search | No mechanism in `AIHelper`/`AiTransportPort`; entitlement unverified | No — verification first | Khairul + Amzar | Blocks AI-AC-03/04 only; **does not block** G-02/G-19/G-03/G-15 |
| **G-18** live ILMU connectivity | Loopback evidence only; `config/config.txt` outside repo | No | Khairul (credentials) | Blocks AI-AC end-to-end demonstration only |

**Key distinction (register v1.2):** none of the five external dependencies blocks the *backend implementation* of G-02/G-19/G-03/G-15; C-4 alone gates the snapshot sub-portion, and C-2/C-3 gate production end-to-end claims. F3-owned work can start immediately.

---

## 4. WP08-02-D — Implementation Readiness

### 4.1 Package 1 — G-02 FA scoring & FHS (P0, first)

- **Required existing components:** `AssessmentInput`+Builder (17 slots, statuses, `MnriResult`, `SourceReference[]`); `SupplementalEvidence` (BUR ratio, D-1 frequencies, D-7 AME state); output carriers (`FinancialAssessmentResult`, `AssessmentDomainResult`, `IndicatorResult`, `MetricResult`, `ContextualEvidence`, enums); `EvidenceAssembler` (input producer); `Wp0604` test patterns.
- **Missing implementation:** the entire calculation engine — §3.2 metrics (ETIR, BUR, BOF, ESC, ESA, DCRI, PAS, ODTI, NCF, ABC), §3.3 scoring functions, §3.4 DM aggregation (ODTI mandatory gate, min-2-of-3), §3.5 coverage statuses + FHS ≥2-domain rule, §3.6 two-level equal weighting, §3.7 adaptive/risk indicators, §3.8 versioning/change explanations; and facade/result-contract extension to carry the outcome.
- **Dependencies/blockers:** none blocking the scoring core; C-4 only if snapshot capture is included (decouple — recommend snapshot capture as a separate follow-on inside the package).
- **Required design decisions (owner):** where scoring lives (`advisor/domain` service vs application layer — no `FinancialAssessmentService` constraint applies only to the *application* orchestration class; a pure domain scoring engine is consistent with accepted architecture); whether the facade result contract extends now or via a new result type; D-1/D-7 unresolved inputs remain INSUFFICIENT (no fabrication).
- **Acceptance criteria:** all five §3.9 categories green with the exact boundary values; FA-AC-01..07 pass; never-zero preserved; fresh execution evidence.
- **Test strategy:** §2.3 row G-02; reuse carrier tests as regression baseline.
- **Complexity:** High. **No blocker to starting.**

### 4.2 Package 2 — G-19 assessment persistence wiring (P0, parallel with or immediately after G-02)

- **Required existing components:** `AssessmentTransactionCoordinator`, `WriteAheadJournal`, `AssessmentHistoryRepository`, `AssessmentSnapshotRepository`, `AssessmentHistoryStore`/`AssessmentSnapshotStore`, `IdCounterManager`, `Wp04Fixtures`, `Feature3CompositionRoot`/`Feature3ApplicationLifecycle` seams.
- **Missing implementation:** the wiring itself (composition root/lifecycle → coordinator; facade/assessment flow → coordinator persistence path); WAL `recoverAndLoad()` startup invocation point; snapshot capture trigger post-scoring.
- **Dependencies/blockers:** **C-4 gates snapshot ID allocation only** — history-side wiring and coordinator mechanics can proceed; recommend splitting the package: non-snapshot wiring first, snapshot capture after C-4.
- **Required design decisions (owner):** counter strategy pending C-4 (F3 `IdCounterManager` vs shared contract vs defer snapshots); persistence file locations (`data/`); lifecycle integration point (composition vs lifecycle post-start).
- **Acceptance criteria:** coordinator-driven persist/verify/recover exercised through the facade path; §19.3 snapshot minimum fields; CF-11 no-silent-overwrite; fresh execution evidence.
- **Test strategy:** §2.3 row G-19; reuse WP04 durability tests as the regression floor.
- **Complexity:** Medium. **Startable now except the snapshot sub-portion.**

### 4.3 Package 3 — G-03 Financial Insights (P0, after G-02 consumes evidence)

- **Required existing components:** `AssessmentInput`/`SupplementalEvidence`/`AssessmentResult` outcomes; WP09 deterministic patterns (`RequestScopeClassifier` pure-class model, `AdvisorySessionManager` bounded-state model) as architectural templates; evidence statuses as inputs.
- **Missing implementation:** everything — trigger detection (EVENT/THRESHOLD/TREND/PATTERN per §4.1), seven category labels (§4.2), baseline/anomaly limits (§4.3: ≥3 months trend, 6-observation MAD), severity (§4.4), lifecycle NEW/VIEWED/ACKNOWLEDGED/RESOLVED/DISMISSED (§4.5), detection/notification separation (§4.6), InsightID/InsightFamilyID identity (§13.3), persistence of insight state.
- **Dependencies/blockers:** G-02 (insights consume assessment outcomes); C-4 if insight persistence needs IDs (decide counter strategy); none external.
- **Required design decisions (owner):** insight identity scheme (spec §13.3 fields; ID generation TBD in spec §24/29 — decide); persistence format/location; how insights read assessment history.
- **Acceptance criteria:** FI-AC-01..06 green; §4.3 limits tested; lifecycle transitions tested.
- **Test strategy:** §2.3 row G-03.
- **Complexity:** High. **Blocked only by G-02 sequencing.**

### 4.4 Package 4 — G-15 FAP + PM + GM (P0, largest surface)

- **Required existing components:** facade patterns; WP09 bounded-session patterns; evidence foundation; (for FAP cross-module actions) owner-feature APIs — currently only stubbed (C-2).
- **Missing implementation:** FAP — ActionRequest representation (8 fields per §17.1), proposal generation, confirmation gating, ResponseCode/ExecutionStatus vocabularies (BR-15), idempotency, stale-state detection (§6.4, CA-21); PM — three measures (BR-18), reassessment triggers, review cadence; GM — goal types (§8.1), lifecycle (§8.2), formulas (§27.6), capacity math, feasibility states, F1 savings-target integration (§8.3).
- **Dependencies/blockers:** FAP end-to-end execution is **blocked by C-2** for the owner-dispatch half (the F3-side contract is implementable now — per WP06-TP-01 A11 analysis); PM/GM depend on assessment outcomes (G-02) and evidence (already built).
- **Required design decisions (owner):** action-contract shape (WP06-TP-01 deferred these to this package — the deferred "WP07 action contracts"); ResponseCode/ExecutionStatus enum placement; goal ID scheme; whether FAP execution dispatch is stubbed behind an interface until C-2 resolves.
- **Acceptance criteria:** AP-AC-01..06, GM-AC-01..04, PM separation tests; INT-AC-01..04 where C-2 permits.
- **Test strategy:** §2.3 row G-15.
- **Complexity:** High (largest surface). **F3-side contract work startable now; execution dispatch gated by C-2.**

### 4.5 Recommended sequence

1. **G-01 verification first** (fresh `mvn clean` + full run) — establishes the post-`87e31f0` baseline this plan requires.
2. **G-19 non-snapshot wiring** (Medium) in parallel with **G-02 scoring** (High) — G-19's non-snapshot half has no external blocker.
3. **C-4 decision (G-04)** during G-02/G-19, before the snapshot sub-portion.
4. **G-03** after G-02 lands.
5. **G-15** after G-02 (FAP contract work can start earlier; execution dispatch waits on C-2).
6. Snapshot capture closes out G-19 once C-4 resolves.

---

## 5. Consolidated Next-Action List

| # | Action | Type | Owner | Gate |
|---|---|---|---|---|
| 1 | ~~Confirm the 5 deleted Rev-1.2 documents (restore or accept consolidation)~~ **RESOLVED — Option B accepted (Owner Decision Record above); no restoration required** | ~~Owner decision~~ **Complete** | Khairul | ~~Before baseline sign-off~~ Closed |
| 2 | Authorise G-01: `mvn clean` + fresh full suite at `87e31f0` | Verification execution | Khairul → agent | §1 finding |
| 3 | Authorise G-19 non-snapshot wiring package | Implementation | Khairul | §4.2 |
| 4 | Authorise G-02 scoring package | Implementation | Khairul | §4.1 |
| 5 | Convene C-4 decision (G-04) | Owner decision | Khairul+Amzar+Fawwaz | Before snapshot capture |
| 6 | Escalate C-2/C-3 to Fawwaz/Amzar | External | Khairul | Milestone acceptance |
| 7 | Sequence G-03, then G-15 | Implementation | Khairul | After G-02 |
| 8 | D-D entitlement check (G-17) + live smoke (G-18) | Verification | Khairul+Amzar / Khairul | AI-AC-03..05 |

---

## 6. Non-Approval Statement

This baseline is a **read-only verification and planning document**. It does not constitute test execution, implementation authorisation, or Feature 3 completion. All §4 packages require separate authorised work orders (D-3 Option B lifts only per authorised package). Formal acceptance rests solely with Khairul.

*End of WP08-02 baseline.*
