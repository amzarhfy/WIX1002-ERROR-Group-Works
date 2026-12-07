# WP08-01 — Feature 3 Requirement Traceability Matrix

**Project:** Smart Student Budget Tracker — Feature 3 — Financial Advisor
**Task:** WP08-01 (read-only audit)
**Date:** 2026-12-07 (Revision 1: 2026-12-07; Revision 1.1: 2026-12-07; Revision 1.2: 2026-12-07)
**Revision:** 1.2 — consistency with the dependency register's sharpened C-4/I-3 distinctions (independent scoring verification vs full FA verification incl. snapshot capture). Revision 1.1 §D correction (V0 CLOSED; limitations due to outstanding implementation and missing verification evidence) and Revision 1 counts unchanged.
**Status:** SUBMITTED FOR HUMAN REVIEW — NOT SELF-APPROVED

**Baseline:** `docs/specifications/FEATURE_3_FINANCIAL_ADVISOR.md` v1.0 APPROVED (97 component IDs across 8 groups, spec §2/§23), plus approved designs and accepted WP04–WP07 deliverables. All implementation columns reflect source inspection performed 2026-12-07 under WP08-01 ([INSPECTED]); test-result columns marked [REPORTED] cite historical execution (last: WP07-03 full suite 615/615), not re-executed by this task.

**Legend (spec §15.1 vocabulary):** IMPLEMENTED / PARTIALLY IMPLEMENTED / NOT IMPLEMENTED / NOT VERIFIED / BLOCKED / NOT APPLICABLE.
**Compliance legend:** COMPLIANT / PARTIALLY COMPLIANT / NON-COMPLIANT / NOT VERIFIED / BLOCKED BY EXTERNAL DEPENDENCY.

---

## A. Component-group coverage (spec §2/§23 group ranges; the spec defines groups by ID range — individual IDs are enumerated only where cited in §12)

| Spec group (IDs) | Spec sections | Implementation status | Compliance | Implementation evidence [INSPECTED] | Test evidence |
|---|---|---|---|---|---|
| **FA-01..FA-08** Financial Assessment | §3, 3.1–3.9 | PARTIALLY IMPLEMENTED (evidence half) | PARTIALLY COMPLIANT | Implemented: `EvidenceAssembler` (acquire→validate→sufficiency, §16.2 steps 1–4; D-6 never-synthetic), `AssessmentStatusMapper` (never-zero statuses), `AssessmentInput`+Builder (slot statuses incl. INSUFFICIENT/MISSING/STALE semantics), `SupplementalEvidence` (BUR ratio, D-1 frequencies, D-7 AME state preserved for scoring). NOT implemented: metric calculations (§3.2), project-defined scoring functions (§3.3), DM aggregation w/ ODTI gate (§3.4), coverage statuses/FHS ≥2-domain rule (§3.5), two-level weighting (§3.6), adaptive/risk indicators (§3.7), versioning/immutable history (§3.8), snapshot capture (§19.3 fields exist in `AssessmentSnapshot` carrier; never populated), `FinancialAssessmentResult` (carrier only). | WP06-04 assembly tests, WP06-03 adapter tests, WP07-03 (A/B/C) [REPORTED green]. §3.9 scoring test categories: NOT IMPLEMENTED. |
| **FI-01..FI-14** Financial Insights | §4, 4.1–4.7 | NOT IMPLEMENTED — OUTSTANDING (Full-Spec Completion) | NON-COMPLIANT (gap) | No insight classes exist (grep-verified). Trigger types, families, baseline/anomaly limits, severity, lifecycle, cooldown — absent. | None (nothing to test). |
| **FG-01..FG-11** Financial Guidance | §5, 5.1–5.2 | NOT IMPLEMENTED — OUTSTANDING | NON-COMPLIANT (gap) | No guidance/knowledge-base classes; DR-08 retrieval rules absent. | None. |
| **FAP-01..FAP-15** Financial Action Planning | §6, 6.1–6.5 | NOT IMPLEMENTED — OUTSTANDING | NON-COMPLIANT (gap; re-included in scope by the Full-Spec Completion decision) | No `ActionRequest`/`ResponseCode`/`ExecutionStatus`/plan classes. Integration contract types (§17) absent. | None. |
| **PM-01..PM-10** Progress Monitoring | §7 | NOT IMPLEMENTED — OUTSTANDING | NON-COMPLIANT (gap) | No monitoring classes; three-measure separation (BR-18) absent. | None. |
| **AM-01..AM-13** Advisory Management | §9 | NOT IMPLEMENTED — OUTSTANDING | NON-COMPLIANT (gap) | No session/conversation/feedback/retention classes; `ai_log.txt` handling exists only inside F1-owned `AIHelper` (no F3 consumer). | `AIHelperTest` covers the helper itself [REPORTED green]; no F3-side tests. |
| **GM-01..GM-14** Financial Goal Management | §8, 8.1–8.3 | NOT IMPLEMENTED — OUTSTANDING | NON-COMPLIANT (gap) | No goal classes; F1 savings targets surface only as read-only evidence (`F1SavingsPayload`). | None. |
| **CF-01..CF-12** Cross-Cutting | §10, App. C | PARTIALLY IMPLEMENTED | PARTIALLY COMPLIANT | COMPLIANT-in-slice: CF-01 (no formulas in F3; F1/F2 values consumed verbatim), CF-02 (AI absent — boundary trivially intact), CF-03 (never-zero, B01/B02/B03), CF-06 (no F1/F2 persistence access; verified by imports), CF-07 (retrieval contract frozen; action half absent), CF-08 (no double counting — single capture per request), CF-10 (graceful fail-closed: `AdvisoryResult` failure contract, `StateIntegrityException`), CF-11 (WP04 immutable history/durability, unexercised). NOT APPLICABLE yet: CF-04/CF-05/CF-12 (no AI/conversation/confirmation surface). CF-09: no false execution — trivially intact (no execution surface). | WP05/WP06/WP07-03 tests [REPORTED green]. |

**Coverage summary (Revision 1):** the implemented slice substantially serves the evidence half of FA (part of the 8 FA IDs at the §16.2 acquisition boundary) and the in-slice cross-cutting invariants. The six non-FA groups (FI 14 + FG 11 + FAP 15 + PM 10 + AM 13 + GM 14) contain exactly **77 component IDs**, all OUTSTANDING under the owner's Full-Spec Completion decision — none is waived. A **rough estimate** of ≈10–12% implemented coverage is retained for orientation only and has explicit limitations: the approved specification defines component groups by ID range (§2/§23) and provides **no per-ID implementation dictionary**, so per-ID coverage cannot be measured precisely; the estimate reflects the implemented evidence-foundation slice against the 97-ID total and must not be cited as a precise figure. Status is reported by functional group with supporting evidence (§A), which is the authoritative form.

## B. Business rules BR-01..BR-24 (spec §26)

| Rule (abridged) | Status | Evidence |
|---|---|---|
| BR-05 AI advisory-only | TRIVIALLY COMPLIANT (AI not integrated) | No `AIHelper` reference in advisor [INSPECTED] |
| BR-06 missing ≠ zero | COMPLIANT (implemented slice) | `AssessmentStatusMapper`, adapter MISSING/INSUFFICIENT disclosures; WP06 tests [REPORTED] |
| BR-14 ActionID idempotency | NOT IMPLEMENTED | No action classes |
| BR-15 ResponseCode vs ExecutionStatus | NOT IMPLEMENTED | Absent (owner-deferred) |
| BR-18 three progress measures | NOT IMPLEMENTED | No monitoring |
| BR-19 no automatic commitment change | NOT IMPLEMENTED (N/A — no goal surface) | — |
| BR-22 AI Log separate from history | PARTIALLY — helper-level only | `AIHelper.logReply`; no F3-side separation |
| BR-23 no silent overwrite | COMPLIANT (WP04) | Repositories/WAL/durability tests [REPORTED] |
| Remaining BRs | Mostly NOT IMPLEMENTED / N-A in current slice | See spec §26 vs inventory §A |

## C. Acceptance criteria (spec §28, 30 criteria) — verification coverage status

| AC group | Criteria | Status |
|---|---|---|
| FA-AC-01..07 | FHS eligibility, never-zero, boundary values (ETIR 100%→1.00, >100%→0) | **NOT VERIFIABLE — scoring absent** (FA-AC-03/05 partially exercised by assembly tests [REPORTED]) |
| FI-AC-01..06 | Insight dedup/recurrence/dismissal/cooldown | NOT VERIFIABLE — absent (OUTSTANDING under Full-Spec Completion) |
| AP-AC-01..06 | Action idempotency/stale-state/partial-success | NOT VERIFIABLE — absent (OUTSTANDING) |
| GM-AC-01..04 | Goal linkage/debt-goal math/feasibility/terminal states | NOT VERIFIABLE — absent (OUTSTANDING) |
| AI-AC-01..05 | Log-before-display, logging failure, sanitisation, availability | Helper-level mechanics exist [INSPECTED]; **F3 integration absent — NOT verified end-to-end; these criteria have not passed** |
| INT-AC-01..04 | Cross-module confirmation, no false success, stale rejection, persistence failure | PARTIALLY: stale-source discipline exists in F2 revision provenance (WP06); action half absent; persistence-failure honesty exists at WP04 level [REPORTED] |

## D. Release gates (spec §15) and §23 implementation-acceptance requirements

- §23 "every component ID mapped, every rule has a test, no silent TBD": **NOT SATISFIED** — the 77 non-FA group IDs plus the FA scoring body are unmapped to implementation (this matrix is the evidence; all are formally outstanding under the Full-Spec Completion decision, none waived).
- §3.9 five mandatory scoring test categories: NOT IMPLEMENTED (no scoring).
- §15 gates (formula review, failure handling, GUI integration, etc.): mostly NOT VERIFIABLE — the limitations are the **outstanding implementation and missing verification evidence** (V0 is CLOSED: Full-Spec Completion is decided; no scope decision is pending).

*End of matrix. Companion to `WP08-01_FEATURE_3_READINESS_ASSESSMENT_REPORT.md`.*
