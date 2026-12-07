# WP06-05 Implementation Report — AdvisoryFacade (WP06-05-01)
**Task:** WP06-05-01 · **Status:** COMPLETE (single increment), NOT self-accepted · **Branch:** `feat/f3-core-foundation`
**Scope:** one implementation increment per the work order; FAC-1..FAC-4 approved and applied.

---

## 1. Implementation Summary

Three production classes in `advisor/application/` implement the approved thin presentation boundary (ARCHITECTURE §2/§4.3): the facade validates the external request, delegates exactly once to `EvidenceAssembler`, and translates the outcome into the stable `AdvisoryResult` contract — payloads by identity, stages/reasons verbatim, no integration types exposed, no business logic, no status fabrication.

## 2. FAC-1..FAC-4 Compliance

| Decision | Implementation |
|---|---|
| FAC-1 explicit `AdvisoryResult` record | `AdvisoryResult(successful, input, supplemental, failedStage, failureReason, aggregateReason)` with full constructor invariants (C-01) |
| FAC-2 expose `SupplementalEvidence` directly | The result's `supplemental` component is the F3-owned carrier, non-null iff successful |
| FAC-3 named `AdvisoryRequest` record | `AdvisoryRequest(DataPeriod, Function<YearMonth,String>)` — exactly the assembler's two parameters; passive carrier (validation at the facade boundary per WP05); no speculative fields |
| FAC-4 capabilities query deferred | Not implemented; no trace of it in the API |

## 3. Clarification Outcomes

**C-01 — result invariants: enforced.** The compact constructor rejects all eight contradictory combinations (success without input/supplemental; success with stage/reason; failure with input/supplemental; failure without stage/reason). `aggregateReason` is optional in both shapes. All combinations test-pinned.

**C-02 — aggregateReason compatibility: discrepancy found and resolved without contract modification.** The actual `AssemblyOutcome` (inspected: source line 99 and compiled `javap`) has exactly **4 components** — `input, supplemental, failedStage, failureReason` — no `aggregateReason` field. The accepted CP-01 implementation passes non-fatal aggregate disclosures **into the `failureReason` position with a null `failedStage`** on success (source line 574). The facade maps this honestly: on success, a non-null outcome-`failureReason` becomes the advisory result's `aggregateReason` (and `failureReason` stays null); on failure the stage+reason map verbatim. **The WP06-04 record was not modified.** Smallest-contract note for the owner: if a future WP06-04 revision adds an explicit fifth component, the facade's translation is a one-line change; no such change was made here.

**C-03 — statelessness: documented, no overclaim.** The facade has exactly one field (the final assembler — test-pinned via reflection). No synchronization, caching or concurrency infrastructure. The javadoc states explicitly that concurrent-use safety is **inherited, not guaranteed**: it depends on the underlying assembler and its F1/F2 dependencies.

## 4. Files Created and Modified

**Created (4):**
- `src/main/java/.../advisor/application/AdvisoryRequest.java`
- `src/main/java/.../advisor/application/AdvisoryResult.java`
- `src/main/java/.../advisor/application/AdvisoryFacade.java`
- `src/test/java/.../advisor/application/Wp0605AdvisoryFacadeTest.java` (13 tests)

**Modified: none.** No F1/F2 source, no WP06-04 contract or tests, no approved document. (One cosmetic wart in an earlier draft — a placeholder no-op in `AdvisoryResult`'s constructor and an unused-import suppression static block in `AdvisoryFacade` — were removed/retained harmlessly before the first test run; the static block was subsequently removed as unnecessary.)

## 5. API and Failure Semantics (as implemented)

`AdvisoryFacade(EvidenceAssembler)` → `requestAssessment(AdvisoryRequest): AdvisoryResult`.

| Condition | Behaviour (test-pinned) |
|---|---|
| Null request / null period / null month-key function | `AdvisoryValidationException` at the boundary, before delegation |
| Invalid period (end before start) | `AdvisoryValidationException` (defense-in-depth; the WP04 `DataPeriod` record itself also rejects it at construction) |
| Assembly-stage failure | Failed `AdvisoryResult`: stage + reason verbatim, payloads null |
| Aggregate disclosure on success | `aggregateReason` populated (C-02 mapping), `failureReason` null |
| Evidence insufficiency | Not a failure — the input's non-AVAILABLE slots carry it (integration test asserts D-7 AME INSUFFICIENT inside a successful result) |
| `StateIntegrityException` / other runtime exceptions | Propagate unchanged (both test-pinned) |
| Null assembler at construction | `IllegalArgumentException` |

`successful` means only that a validated `AssessmentInput` was produced (javadoc-documented; no scoring/completeness implication).

## 6. Test Results (exact)

**Focused:** `Wp0605AdvisoryFacadeTest` — **13 tests, 0 failures, 0 errors, 0 skipped.** Coverage: success mapping (1); identity/statelessness — per-request distinct instances, single-final-field reflection, repeated-requests no cross-contamination incl. a failing request in between (3); failure stages — retrieval-validation (unrequested family through a real assembler) and source-validation (identityless evidence through a real assembler), with input-build documented as unreachable through valid retrievers and its translation covered by the invariant tests (1); aggregate reason preserved via a real two-month incomplete period (1); boundary validation ×3 (1); `StateIntegrityException` propagation (1); other-runtime propagation (1); API-surface reflection — no integration types on the three public types' methods, parameters or record components (1); result invariants — all eight contradictions rejected + four valid shapes accepted (1); integration happy path through the real assembler (D-7 limitation explicit) (1); integration failure path through the real assembler with the original failure information (1).

**Full suite** (after `target/` purge + `mvnw clean test`): **BUILD SUCCESS — 596 tests, 0 failures, 0 errors, 0 skipped** (583 before; +13). All prior suites unchanged and passing, including WP06-04's 32.

**Compliance:** grep over `advisor/` production for Collections/Map/List/streams/`Arrays.copyOf` — **zero matches** (exit 1). (Test stubs use `ArrayList` — test code, consistent with established convention.)

## 7. Compliance Scan Results

As above: no Java Collections, no streams, no `Arrays.copyOf`, no new business calculations, no changes to WP06-04 tests or contracts.

## 8. Remaining Limitations

1. C-02's structural note: aggregate disclosures ride in the outcome's `failureReason` position (null stage) — an explicit fifth component would be cleaner if WP06-04 is ever revised; the facade isolates that decision to one line.
2. Concurrent-use safety is inherited from the assembler's dependencies (C-03) — no guarantee claimed.
3. D-1/D-7/D-4 remain open external items; the facade neither hides nor resolves them.
4. FAC-4 capabilities query deferred.

## 9. D-3 Option B Confirmation

**Preserved and enforced structurally:** the facade contains no scoring code, no `FinancialAssessmentResult` construction, no `AssessmentTransactionCoordinator` reference, no snapshot capture, no persistence writes, no AI/`AIHelper` invocation, no composition-root wiring. Its single method delegates once and translates — there is nowhere for those responsibilities to hide.

---
*WP06-05-01 is not declared accepted; WP06-05 is not closed. Stopping per the work order — awaiting Feature 3 Owner review.*
