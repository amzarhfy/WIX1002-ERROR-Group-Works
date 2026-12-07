# WP08-01 — Feature 3 Verification Plan

**Project:** Smart Student Budget Tracker — Feature 3 — Financial Advisor
**Task:** WP08-01 (read-only audit deliverable)
**Date:** 2026-12-07 (Revision 1: 2026-12-07; Revision 1.1: 2026-12-07; Revision 1.2: 2026-12-07)
**Revision:** 1.2 — consistency with the dependency register's sharpened C-4 boundary and precise §D blocking sequence (C-4 gates snapshot ID allocation/capture only; independent scoring implementation/verification proceeds under its own D-3 authorisation without C-4 if no snapshot IDs are needed). Revision 1.1 C-4 boundary clarification unchanged.
**Status:** SUBMITTED FOR HUMAN REVIEW — NOT SELF-APPROVED, NOT STARTED (WP08-02 has NOT begun)

**Purpose:** a condition-gated plan from the current state (evidence foundation implemented and verified; FI/FG/FAP/PM/AM/GM — 77 component IDs — outstanding; FA scoring body outstanding; bootstrap deferred) to formal Feature 3 completion verification. **Revision 1:** the Feature 3 Owner has selected **V0 Option A — Full-Spec Completion** (all 97 component IDs; the six non-FA groups total exactly 77). Nothing in this plan is authorised for execution yet — each phase requires Khairul's explicit work order, per the established governance. **Application Bootstrap Integration is OUT OF WP-08 SCOPE** (deferred per WP-07 closure, to a separate future package after Feature 3 and GUI completion): no phase of this plan modifies the production application entry point; verification uses the approved composition boundary and test harnesses.

**Baseline distinction (work order R1 mandate):** the requirement baseline is the approved `FEATURE_3_FINANCIAL_ADVISOR.md` v1.0. If the owner ever formally approves a change to that baseline, it will be recorded as a new authorised baseline decision — this plan does not treat any unimplemented requirement as waived. Under Full-Spec Completion, every one of the 97 IDs remains in scope, and all five mandatory §3.9 scoring test categories must be verified.

---

## Phase V0 — Completion-Scope Decision: CLOSED (owner decision, 2026-12-07)

**Resolution:** the Feature 3 Owner selected **Option A — Full-Spec Completion**: all 97 functional component IDs across the eight groups (FA 8, FI 14, FG 11, FAP 15, PM 10, AM 13, GM 14, CF 12) are in scope. No reduced-scope alternative exists for this completion path; an evidence-only slice cannot be declared complete against the full approved specification. The Revision 1.0 options (b)/(c) are recorded as superseded.

**Exit criterion:** SATISFIED — owner decision record (work order WP08-01 Revision 1, §1).

## Phase V1 — Foundation Regression Re-baseline (execution: future authorised package)

1. Re-run the full suite on a clean checkout of the committed baseline (today the WP06/WP07 deliverables are still **uncommitted** on `feat/f3-core-foundation` [INSPECTED] — commit/PR must precede any verification baseline; owner's Git authority).
2. Confirm 615/615 (or explain any delta) and record execution evidence as a *new* verified data point (all current results are historical [REPORTED]).
3. **Bootstrap integration: REMOVED from this phase** — Application Bootstrap Integration is deferred per WP-07 closure and is a separate future work package; WP-08 verification uses the approved composition boundary and test harnesses (real F1/F2 constructor chains per the WP07-03 pattern). The production entry point is not modified by WP-08.
4. Re-inspect coverage of the data-sufficiency acceptance criteria (FA-AC-03/05) and D-6 against the re-baselined suite.

**Exit criteria:** committed baseline; freshly executed green suite.

## Phase V2 — Financial Assessment Verification (mandatory)

The spec's own verification obligations (§3.9, five **mandatory** test categories — all five must be verified; this is not optional under Full-Spec Completion):

1. **Boundary tests:** the named spec boundary values — DCRI and ODTI and PAS boundary values cited in §3.9; ETIR exactly 100% → score 1.00 and >100% → score 0 (FA-AC-06/07); zero total income → ETIR INSUFFICIENT_DATA, no division by zero (FA-AC-05).
2. **Monotonicity tests:** score direction as each metric improves/worsens.
3. **Extreme-value tests:** saturations and caps.
4. **Missing-data tests:** every non-AVAILABLE slot status flows to the correct indicator/domain coverage status — never zero (BR-06/CF-03; the assembly layer already guarantees the input side).
5. **Regression tests:** versioned scoring functions — old assessments immutable, FINANCIAL_CHANGE vs METHODOLOGY_CHANGE vs COMBINED_CHANGE explanations (§3.8; WP04 persistence already supports the storage half).

Also in V2: FHS eligibility (FA-AC-01/02: <2 eligible domains → no FHS; ≥2 → FHS with coverage display), DM aggregation with mandatory ODTI and min-2-of-3 (§3.4), snapshot capture through `AssessmentTransactionCoordinator` with §19.3 minimum fields, coverage statuses (§3.5), two-level weighting (§3.6).

**Scope boundary (D-3 Option B):** scoring, `FinancialAssessmentResult` construction for actual assessments, coordinator invocation, snapshot capture and assessment persistence remain **prohibited until the V2-scoped implementation package is separately authorised**. V2 verification covers them only after that authorisation. **C-4 boundary (Revision 1.1):** C-4 (shared counter policy) blocks **snapshot ID allocation and snapshot capture only** — it does not automatically prohibit independent scoring calculation, metric tests, or scoring-function verification that do not require snapshot ID allocation. Snapshot capture additionally requires **C-4 to be resolved first** (snapshot IDs require counter allocation; see the dependency register).

**Entry:** FA scoring implementation accepted (an authorised implementation package). **Exit:** all five §3.9 categories green with execution evidence; FA acceptance subset satisfied.

## Phase V3 — Non-FA Functional Groups Verification (all 77 IDs in scope)

Under Full-Spec Completion, every one of these is verified — none is waived: FI (dedup/recurrence/dismissal/cooldown — FI-AC-01..06; anomaly baselines §4.3), FG (knowledge base, source attribution, DR-08 retrieval, scope/safety §5.2), FAP (ActionID idempotency, stale-state conflict, partial multi-step success — AP-AC-01..06; ResponseCode vs ExecutionStatus discipline), PM (three-measure separation BR-18; reassessment triggers; review cadence), GM (goal linkage, debt-goal math GM-AC-02, feasibility states, terminal-state history). Each group needs its own accepted implementation package before this phase can verify it; D-3 Option B lifts only per authorised package.

## Phase V4 — Integration and AI-Boundary Verification

1. **F3↔AIHelper integration** (AM/FG scope): log-before-display order (AI-AC-01 — helper-level mechanics exist [INSPECTED]); logging failure blocks display with disclosed fallback (AI-AC-02); Web Search unavailability disclosed, no fabricated citation (AI-AC-03); personal-data sanitisation or no search (AI-AC-04); AI unavailable → core financial features continue (AI-AC-05); Java authority: AI output never parsed as an authoritative amount/state/result (§16.3) — structural review plus tests. **AI-AC-01..05 are NOT verified today** and will be verified only in this phase.
2. **Cross-module integration** (FAP): owner validation/confirmation flow (INT-AC-01), no false success on SUCCESS+PENDING (INT-AC-02), stale proposal rejection (INT-AC-03), persistence failure honesty (INT-AC-04).
3. **Production end-to-end** — gated by C-2/C-3 (register): these gate production end-to-end claims only, not every form of Feature 3 testing; until resolved, integration verification is stub-qualified and must be labelled as such (WP07-03 precedent).

## Phase V5 — Final Acceptance Sweep and Closure

1. Execute the **complete** §28 acceptance set (all 30 criteria — Full-Spec Completion leaves none waived; each mapped to a test or an explicit spec-deferred justification — no silent gaps; spec §23 "no silent TBD").
2. Compliance re-audit (CF-01..12, BR register, WIX1002 constraints, persistence/data-integrity, exception, AI-security rules) against the final source.
3. Documentation set finalisation (per the documentation gap register).
4. Production-readiness statement distinguishing: composition slice / end-to-end readiness (C-2/C-3/C-5) / GUI (Nizar's, separate). **Application bootstrap remains a separate future package** — the completion record must state that Feature 3 completion is verified at the composition boundary, with bootstrap integration deferred.
5. Final closure review report and owner acceptance.

## Cross-phase rules

- **No execution without a per-phase owner work order**; this plan is not self-authorising.
- Every claimed result must carry fresh execution evidence (command, counts, exit status); historical [REPORTED] results (e.g. 615/615) are never re-claimed as new.
- Stub-backed results are always labelled; production end-to-end claims stay gated on C-2/C-3 (which do not gate unit-level or composition-boundary testing).
- D-3 Option B lifts **only** for implementation packages explicitly authorised to implement scoring — never silently.
- The production application entry point is never modified within WP-08.
- External-dependency dispositions (register) are re-checked at every phase gate.

*End of verification plan. Companion to `WP08-01_FEATURE_3_READINESS_ASSESSMENT_REPORT.md`.*
