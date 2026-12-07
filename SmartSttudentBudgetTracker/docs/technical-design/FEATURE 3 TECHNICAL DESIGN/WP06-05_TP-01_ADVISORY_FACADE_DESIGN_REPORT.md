# WP06-05-TP-01 — AdvisoryFacade Technical Design & Readiness Report
**Task:** READ-ONLY design · **Feature:** 3 — Financial Advisor · **Prepared for:** Khairul — Feature 3 Owner
**Branch:** `feat/f3-core-foundation` · **Labelling:** EXISTING = implemented & verified · APPROVED = owner decision in force · PROPOSED = needs owner approval.

---

## 1. Executive Verdict

**READY WITH CONDITIONS.** The facade is the smallest component in the feature so far: one class, one public method, one result type — a translation boundary between `EvidenceAssembler`'s engineering-shaped outcome and a stable GUI-facing contract. ARCHITECTURE §2/§4.3 already names it (EXISTING design intent): "one F3 service façade … returns result objects carrying status, coverage, errors; no business rules; no status fabrication." Everything the facade needs exists and is tested (583-test suite green at CP-01 close). The single condition is the owner decision on the result-contract shape (§3.3, decision FAC-1) — the design recommends a minimal explicit-outcome record; scoring/snapshot stay out (D-3 Option B binding).

## 2. Current Architecture Findings (inspected this task)

| Component | Status | Facts shaping the design |
|---|---|---|
| `EvidenceAssembler` | EXISTING | `assemble(DataPeriod, Function<YearMonth,String>): AssemblyOutcome`. `AssemblyOutcome(input, supplemental, failedStage, failureReason)`; `isSuccess()`. Constructor `(Feature3EvidenceRetriever f1, Feature3EvidenceRetriever f2)` — the facade must NOT duplicate its responsibilities (validation of request/period, retrieval, mapping, build are all inside). |
| `AssessmentInput` + `SupplementalEvidence` | EXISTING | The two success payloads the facade must preserve unchanged. SupplementalEvidence carries BUR ratio (verbatim), D-1 frequency texts, D-7 AME state for the future scoring stage. |
| `AssessmentStatusMapper` / `EvidenceRequirement` | EXISTING | Internal to assembly; the facade does not touch them (no abstraction duplication). |
| ARCHITECTURE §2/§4.3 facade row | APPROVED (design intent) | "Presentation boundary … one service façade … returns result objects carrying status, coverage, errors. No business rules; no status fabrication; GUI must not manufacture success." Layer-count discipline: the facade is a thin translation, not a new abstraction. |
| Composition root | **DOES NOT EXIST** (verified: `SmartSttudentBudgetTracker.main` does not wire services; only tests do) | The facade receives an already-constructed `EvidenceAssembler` — construction/wiring is D-4, explicitly out of scope. |
| Error conventions | EXISTING | WP05: `AdvisoryValidationException` (external input at the boundary), `StateIntegrityException` (integrity faults), checked `AIServiceException`/`PersistenceFormatException` untouched; outcome-vs-exception separation per the advisor package-info propagation contract. |

## 3. Proposed Facade Design

### 3.1 Responsibilities (and non-responsibilities)

The facade does exactly four things:
1. Accept an application-level request and validate its shape (external input → `AdvisoryValidationException` per WP05).
2. Delegate to the injected `EvidenceAssembler` (single call; no re-retrieval, no re-mapping, no re-validation of evidence).
3. Translate `AssemblyOutcome` into the stable GUI-facing result contract, preserving `AssessmentInput`, `SupplementalEvidence`, failure stage and reason verbatim.
4. Expose nothing of the integration layer: no `EvidenceRequest`/`EvidenceItem`/retriever types in the public API; no mutation surface.

It does NOT: score, snapshot, call AI, persist, wire dependencies, aggregate months, fabricate values, or add status vocabulary (all EXISTING assembler/WP06-04 semantics pass through unchanged).

### 3.2 Public API (PROPOSED — decision FAC-1)

```java
package com.errorocc8.smartsttudentbudgettracker.advisor.application;

/** The application boundary for the Financial Advisor workflow (ARCHITECTURE
 *  §4.3 presentation boundary). Thin translation: no business rules, no
 *  status fabrication, no integration types exposed. */
public final class AdvisoryFacade {

    /** @param assembler the fully wired assembler (D-4 wiring is external) */
    public AdvisoryFacade(EvidenceAssembler assembler) { ... }

    /** Runs one advisory assessment-evidence request. */
    public AdvisoryResult requestAssessment(AdvisoryRequest request) { ... }
}
```

**Stateless:** yes — the only field is the final `EvidenceAssembler` reference; no per-request state, no caches, thread-safe by construction (PROPOSED, consistent with ARCHITECTURE §4.3 "one façade keeps the GUI contract stable").

### 3.3 Request contract (PROPOSED)

```java
/** One application-level advisory request.
 *  @param period the F3 domain period (single or multi-month)
 *  @param f2BudgetPeriodIds the F2 period id per month key — the GUI/caller
 *         supplies the month-keyed mapping (CR-03 Option A rule 2) */
public record AdvisoryRequest(DataPeriod period,
        java.util.function.Function<YearMonth, String> f2BudgetPeriodIds) { }
```

Rationale: exactly the two `assemble` parameters, elevated to a named type so the GUI contract is stable while internals evolve. The month-key function stays a caller responsibility (the facade cannot invent F2 period ids — CR-03). No speculative fields (no operation-kind enum, no options map) — those arrive with WP06-06/WP07 operations.

### 3.4 Result contract (PROPOSED — the core decision)

```java
/** The stable application-facing outcome. Preserves the assembler's
 *  payloads verbatim; never manufactures success. */
public record AdvisoryResult(
        boolean successful,           // assembly succeeded — nothing more
        AssessmentInput input,        // null unless successful
        SupplementalEvidence supplemental, // null unless successful
        String failedStage,           // assembler stage verbatim, null on success
        String failureReason,         // assembler reason verbatim, null on success
        String aggregateReason) {     // non-fatal disclosure (incomplete-period
                                      // notes), null when nothing to disclose
}
```

Design points (all preserving EXISTING semantics):
- `successful` means exactly "a validated `AssessmentInput` was produced" — **not** that an assessment is complete or that evidence was AVAILABLE (no status fabrication; the input's slot statuses carry the truth).
- Non-fatal disclosures (the assembler's `aggregateReason` — e.g. incomplete multi-month periods) travel separately from failures, so the GUI can show them without treating the request as failed.
- `SupplementalEvidence` is exposed to the caller **as-is** — it is the preservation vehicle for the future scoring stage (B02/B05/B06). WP06-06's scoring step will consume it; the GUI may ignore it. Alternative considered: hiding it behind accessor methods — rejected as speculative until the scoring consumer exists.
- Failure reasons are the assembler's verbatim strings (B01 preservation) — no rephrasing, no lossy translation.

### 3.5 Failure taxonomy (how the facade distinguishes failures)

| Condition | Representation | Where handled |
|---|---|---|
| Malformed external request (null period, null month-key function, malformed `DataPeriod`) | `AdvisoryValidationException` (unchecked, WP05) — the facade's own validation | Facade, before delegation |
| Assembly-stage failure (retrieval-validation, source-validation, input-build) | `failedStage` + verbatim `failureReason` in `AdvisoryResult` (value semantics, not exceptions — these are expected operational outcomes) | Assembler → facade pass-through |
| Retrieval-level non-availability (MISSING/UNAVAILABLE/INSUFFICIENT/STALE) | **Not a failure at all** — carried inside the `AssessmentInput` slot statuses (EXISTING) | Assembler (already done) |
| Integrity faults (`StateIntegrityException` from a wired service) | Propagates unchanged (WP05: exceptions keep identity to the application boundary) | Pass-through, not caught |
| Any other runtime exception | Propagates unchanged (no swallowing — WP06-04 CP-01 convention) | Pass-through |

This keeps the three axes distinct: validation failures (exception, caller's fault), assembly failures (result value, operational), evidence insufficiency (statuses inside the input, truthful domain state).

### 3.6 Dependency injection

Constructor injection of the fully built `EvidenceAssembler` — the same pattern every layer in this feature uses (coordinator ← repositories ← stores; assembler ← two retrievers). No factory, no locator, no new abstraction (ARCHITECTURE §4.3 layer-count discipline). The **composition root** (constructing F1 services + F2 adapter + retrievers + assembler + facade at startup) remains D-4, explicitly deferred — the facade's constructor is the seam where it will eventually plug in. Null assembler ⇒ `IllegalArgumentException` at construction.

## 4. Scope Boundaries — Deferred Responsibilities

| Deferred to | Item |
|---|---|
| WP06-06 (scoring increment, if authorised) | Consuming `SupplementalEvidence` (BUR ratio, D-7 state); constructing `FinancialAssessmentResult`; FHS 2-of-4 evaluation |
| WP06-06+ | Snapshot capture via the coordinator (D-3 Option B currently binding) |
| WP07 | ResponseCode/ExecutionStatus vocabularies; action-request operations; AI advisory generation (`AIHelper` invocation, log-before-display) |
| D-4 | Composition root wiring |
| D-1/D-7 | External limitations remain explicit: the facade neither hides nor resolves them — the input's INSUFFICIENT slots and the supplemental carrier disclose them |

## 5. Test Strategy (minimum)

**Unit (focused, stub `EvidenceAssembler` outcomes):**
1. Successful outcome → `successful=true`, both payloads non-null, stages null; input/supplemental are the **same instances** (no copying, no wrapping — pass-through verified by identity).
2. Each assembler failure stage (retrieval-validation, source-validation, input-build) → `successful=false`, stage+reason verbatim, payloads null.
3. Non-fatal aggregate reason → successful with `aggregateReason` populated, distinct from failure.
4. Null request / null period / null month-key function → `AdvisoryValidationException`; null assembler at construction → `IllegalArgumentException`.
5. State integrity exception from the assembler → propagates unchanged (not caught, not converted).
6. Public-surface reflection test: no integration-layer types (`EvidenceRequest`, `EvidenceItem`, retriever interfaces) appear in the facade's public API; no mutation-shaped methods.
7. Facade statelessness: same facade instance serves two requests without cross-talk.

**Integration (real `EvidenceAssembler` over the F1/F2 stub stacks from the WP06-04 tests):** one happy-path end-to-end (request → facade → validated input + supplemental) and one failure path (unwired F2 → failedStage preserved) — reusing the existing stub conventions, no new fixtures.

**Compliance:** the standard source-scan test (no Collections/streams in `advisor/application` production).

## 6. Implementation Breakdown (PROPOSED)

**WP06-05-01 (single increment — the component is small):**
- `AdvisoryFacade`, `AdvisoryRequest`, `AdvisoryResult` (three files, `advisor/application`).
- The seven unit tests + two integration tests + compliance scan.
- Full Maven suite + report.

Estimated surface: ~60 lines of production code + tests. One increment is sufficient; splitting into more would be artificial.

## 7. Open Decisions for the Owner

| # | Decision | Recommendation |
|---|---|---|
| FAC-1 | Result-contract shape: explicit record (above) vs. accessor-method class | Record — smallest, immutable, matches WP06-02B conventions |
| FAC-2 | Expose `SupplementalEvidence` directly on the result vs. hide until WP06-06 | Expose now — it is the preservation contract; hiding adds indirection with no consumer yet |
| FAC-3 | Request type now vs. raw parameters | Named `AdvisoryRequest` — stabilises the GUI contract per ARCHITECTURE §2 |
| FAC-4 | Whether the facade should also expose a "capabilities" query (which families/slots are currently retrievable) for GUI display | Defer — speculative until the GUI team asks; not in any approved requirement |

## 8. Readiness Verdict

**READY WITH CONDITIONS.** Conditions: FAC-1 (result shape) is the only gating decision — FAC-2..FAC-4 have clear recommendations and default to the smallest option. D-3 Option B, D-1, D-7, and D-4 remain binding/deferred as specified; no contract modification, no F1/F2 change, no scoring, no snapshot — all enforced by the single-method design that has nowhere to put them.

---
*Read-only design task complete: no source/test changes, no builds, no Git operations, no implementation begun. Stopping per the stop condition — awaiting Khairul's review and the FAC-1..FAC-4 decisions.*
