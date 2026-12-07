# WP06-04 Implementation Report — Evidence Assembly (WP06-04-01 + WP06-04-02)
**Task:** WP06-04 · **Status:** COMPLETE (scope-limited), NOT self-accepted · **Branch:** `feat/f3-core-foundation`
**Scope honoured:** WP06-04-01 and WP06-04-02 only. D-3 Option B approved: **no scoring, no snapshot capture, no coordinator invocation** — the pipeline stops after successful `AssessmentInput` construction.

---

## 1. Implementation Summary

Three production classes in the new `advisor/application` package implement the assembly layer over the accepted WP06-02B/02C/03 retrieval contracts:

- **`EvidenceRequirement`** (record) — the minimum-retrieval specification: the approved full-assessment requirement set (9 entries: 8 REQUIRED + 1 CONTEXTUAL) mapping each family to its owner and the indicators/domains it serves, plus `requiredFamilies()` extraction. No "everything" requirement exists.
- **`AssessmentStatusMapper`** (static utility) — the single authorised retrieval→domain status translation: `SourceAvailability` → `AvailabilityStatus` with reason preservation (MISSING never zero; UNAVAILABLE → MISSING-with-reason, never AVAILABLE; STALE stays STALE; NOT_APPLICABLE distinct; INSUFFICIENT keeps reason); `RetrievalIssue` → MISSING with verbatim reason; D-1 `unverifiedFrequency()`; D-7 `averageMonthlyExpensesEligibility()`.
- **`EvidenceAssembler`** — the pipeline: period validation → minimum-evidence determination → retrieval (F1 non-scoped once; F1 month-scoped per month; F2 once with the caller's month-keyed period id) → ownership validation → mapping into the `AssessmentInput.Builder` → build. Returns `AssemblyOutcome(input | failedStage+reason)`. Holds ONLY the two retrievers — no coordinator, no repositories, no persistence.

## 2. Files Created and Modified

**Created (4):**
- `src/main/java/.../advisor/application/EvidenceRequirement.java`
- `src/main/java/.../advisor/application/AssessmentStatusMapper.java`
- `src/main/java/.../advisor/application/EvidenceAssembler.java`
- `src/test/java/.../advisor/application/Wp0604EvidenceAssemblyTest.java` (26 tests)

**Modified: none.** No F1/F2 source, no WP02/WP04/WP05 contract, no WP06-02B/02C/03 file, no approved document. Two incidental defects found and fixed during development (both mine, pre-report): a typo'd package directory (`errorcc8`) removed before any compile; an early draft using `ArrayList`/`HashMap` in production replaced with plain arrays + counters before the first test run.

## 3. Evidence-to-AssessmentInput Mapping (as implemented)

| Evidence | Slot(s) | Behaviour |
|---|---|---|
| F1 period summary (AVAILABLE) | `totalIncome`, `grossExpenses`, `netExpenses`, `refundsReceived` = AVAILABLE, verbatim F1 values | contract-following |
| Summary MISSING (no rows/pre-opening/all-interest) | same slots = MISSING/INSUFFICIENT, null | never zeroed |
| AME (D-7) | `averageMonthlyExpenses` = INSUFFICIENT null | conservative: completeness unestablished; zero-expense months not counted; months-with-rows still not provably complete; 1–2 months = provisional INSUFFICIENT |
| F1 savings | `liquidEmergencySavings`, `actualEmergencySavings` = AVAILABLE (emergency balance verbatim); target slots MISSING (no F1 evidence — never fabricated) | targets contribute SourceReferences |
| F1 debt accounts | `totalOutstandingDebt`: verified OPEN balances summed (AVAILABLE); any unverified OPEN (payload or NoPayload-reason) ⇒ INSUFFICIENT null; no OPEN accounts ⇒ AVAILABLE **RM0** (explicit valid zero, spec §3.3); no accounts ⇒ MISSING | accounts contribute SourceReferences |
| F1 commitments (D-1) | `monthlyDebtCommitments` = INSUFFICIENT null whenever commitments exist (every frequency unverified; text preserved in adapter payload; no monthly amount inferred) | — |
| F2 BUR (D-5, verbatim) | `aggregateEligibleMonthlyBudgets` = INSUFFICIENT null even when the BUR ratio is AVAILABLE — F2 does not expose the denominator; never fabricated, never zero | BUR ratio itself consumed verbatim by the future scorer |
| F2 aggregate NE basis | `aggregateEligibleNetExpenses` = INSUFFICIENT null (F2-internal eligibility basis not exposed) | — |
| BOF inputs | `overrunCategoryMonths`, `eligibleBudgetedCategoryMonths` = MISSING (BLOCKED definition — truthful) | — |
| MNRI | mandatory `MnriResult(INSUFFICIENT, 0 observations, reason)` with the observed income-transaction count embedded in the exclusions text (WP-02 invariant: non-AVAILABLE MNRI carries no observations; classification pending Amzar) | never null (Builder rule) |
| Sources | every identity-bearing consumed item → `SourceReference(id, owner, CURRENT)`; **zero sources ⇒ assembly fails** at `source-validation` ("none may be fabricated") — no synthetic references | plain array + counter |

## 4. Test Results (exact)

**Focused:** `Wp0604EvidenceAssemblyTest` — **26 tests, 0 failures, 0 errors, 0 skipped.** Coverage per the work order: mapper rules (7 — missing-not-zero, insufficient-reason, unavailable→missing-never-available, stale, not-applicable, retrieval-issue verbatim, unverified-frequency text, AME eligibility ×3 incl. zero-expense month); requirement set (2 — minimal ownership + defensive copy); pipeline (17 — successful assembly; minimum retrieval with call-count proofs (2 F1 + 1 F2 calls; no unrequested families); multi-month per-month retrieval + reference-month slots + D-7 AME INSUFFICIENT; all-missing → source-validation failure; explicit-zero debt (CLOSED accounts); unverified-OPEN poisons aggregate; D-1 INSUFFICIENT null; BUR verbatim without fabricated denominator; unavailable→missing; ownership violation aborts; mid-assembly exception propagates (no swallowing); no-coordinator surface; MNRI explicit non-available with reason; null arguments). Stub retrievers record requested families — proving "family omitted when not required" via call inspection.

**Full suite** (after `target/` purge + `mvnw clean test`): **BUILD SUCCESS — 577 tests, 0 failures, 0 errors, 0 skipped** (551 before WP06-04; +26). All prior suites (WP-02..03, 02B/02C, CP-01) pass unchanged.

**Compliance:** production greps over `advisor/` AND specifically `advisor/application/` for all Collections types, `Map`/`List` imports, `Arrays.copyOf`, `.stream()`, `.toList()` — **zero matches**. Plain arrays, `System.arraycopy`, explicit counters. (The one `ArrayList` occurrence is in the test stub's request-log — test code, matching F2's own boundary-test convention.)

## 5. Known Limitations and Unresolved Dependencies

1. **D-1 (frequency):** all commitments INSUFFICIENT until an owner/Amzar vocabulary decision — preserved, not resolved.
2. **D-7 (AME completeness):** F1 exposes no completeness mechanism; AME is INSUFFICIENT even for months with evidence. The rule's full form (zero-expense months count only when completeness is established) is implemented and will activate when F1 provides the mechanism.
3. **MNRI:** classification pending (Amzar) — always INSUFFICIENT; observation basis in the reason text.
4. **BUR denominator / aggregate-NE basis:** not exposed by F2 — slots INSUFFICIENT (the verbatim BUR ratio is available to the future scorer).
5. **BOF:** BLOCKED (category-month definition) — slots MISSING.
6. **D-2 (revision capture):** not implemented (work-order restriction) — currentness remains retrieval-time only.
7. **D-4 (composition root):** not implemented (restriction) — tests wire adapters manually; production wiring is a later package.
8. Multi-month F2 retrieval: currently only the period-start month's F2 request is issued (BUR/BOF are per-period metrics and BOF is BLOCKED); full per-month F2 aggregation activates with BOF's definition.

## 6. Scoring and Snapshot Confirmation

**Not implemented, by approved decision D-3 Option B:** no scoring code, no `FinancialAssessmentResult` construction (synthetic or otherwise), no `AssessmentTransactionCoordinator` reference anywhere in the application package, no snapshot creation, no persistence writes. `EvidenceAssembler` holds exactly two `Feature3EvidenceRetriever` fields. The pipeline stops at `AssessmentInput.Builder.build()` and returns the outcome. FHS scoring and snapshot tests are deferred as ordered.

## 7. Scope Confirmation

- No F1/F2 source modified; no approved contract changed; no specification edited.
- No revision persistence, no composition root, no scoring/snapshot, no WP06-05/06 or WP07/08 work.
- No Git operations (working tree preserved: WP-03/04 uncommitted deliverables untouched).
- All production code: plain arrays, counters, no Collections/streams/`Arrays.copyOf`.

---
*WP06-04 (parts 01+02) is not declared accepted. Stopping per the work order — awaiting Feature 3 Owner review.*

---
---

# WP06-04-CP-01 Addendum — Evidence Assembly Corrective Pass

## 1. Findings and resolutions

| # | Finding | Resolution |
|---|---|---|
| B01 | Status translation not consistently through the mapper | All slot mapping now routes through `AssessmentStatusMapper`; all six retrieval states stay distinct; UNAVAILABLE → MISSING-with-reason only; non-AVAILABLE slots stay null (`checked()`). Tests: `allSixAvailabilityStatesPreserved`, `nonAvailableStatusesStayDistinctNotCollapsed`, `retrievalIssuesReachAssemblyOutcomeVerbatim`. |
| B02 | Balance discarded; savings duplicated emergencyBalance into actual; BUR lost | Balance mapped into `availableBalance` slot (test: `availableBalanceMappedIntoSlotNotDiscarded`); savings `actualEmergencySavings` = MISSING (payload exposes no emergency-specific actual — no duplication; test: `savingsSlotsMappedFromCorrespondingValuesOnly`); **new `SupplementalEvidence`** carries the verbatim BUR ratio to the future scorer (tests: `burRatioSurvivesAssemblyVerbatimForScoring`, `burNotComputablePreservedAsNullWithNoteNeverZero`). The aggregate-budget slot is INSUFFICIENT even when the ratio is available (denominator F2-internal — never fabricated). |
| B03 | Only `perMonth[0]` used | Period-level slots aggregate across ALL retrieved months (test asserts exact two-month totals: income 2000, gross 800, net 800 — `multiMonthAggregatesAcrossAllRequestedMonths`); a missing essential month downgrades the aggregate to INSUFFICIENT-null with the reason (`multiMonthWithMissingEssentialMonthIsNotComplete`); observation counts aggregate (2+3=5 in the MNRI reason — `observationCountsAggregateAcrossAllMonths`). MNRI invariant preserved (0 observations). |
| B04 | Fixed 16-slot buffer silently truncated | `SourceBuffer` with dynamic growth via `System.arraycopy` (`provenanceGrowsDynamicallyNoTruncation` — 21 sources from 20 accounts + 1 target); all consumed identity-bearing items collected incl. non-AVAILABLE ones (`provenancePreservesNonAvailableIdentityAndLifecycle`); provenance's own lifecycle status preserved (never forced CURRENT); duplicates collected once (`duplicateSourcesCollectedOnce`); D-6 unchanged — zero sources fails assembly. |
| B05 | D-7 provisional rule redefined | The accepted rule is PRESERVED: `SupplementalEvidence` distinguishes NO_ELIGIBLE_MONTHS / PROVISIONAL (1–2 established) / FULL_BASIS (3) — tests `ameRulePreservesProvisionalAndFullStatesForFutureUse`; today's condition honestly stays INSUFFICIENT (completeness unestablishable — `ameStaysInsufficientWhileCompletenessUnestablished`), `provisionalReachableToday()` = false. Documented: `AssessmentInput` cannot represent a provisional AME — no status misused; the supplemental carrier is the smallest F3-owned representation. |
| B06 | Frequency only via NoPayload test | Real `F1DebtCommitmentPayload.frequency()` texts preserved verbatim in SupplementalEvidence (test: `rawFrequencyTextsPreservedFromRealPayloads` — "MONTHLY" and "weekly-ish" both preserved unnormalised); slot INSUFFICIENT-null; NoPayload fallback extracts the quoted text. |
| B07 | `validateRetrieval` ignored expectedFamilies | Full validation: unrequested-family rejection (`unrequestedFamilyRejected` — via a stub `emitUnrequested` hook), wrong owner (`wrongOwnerRejected`), exact-month alignment for period-scoped families per-family scoping (`wrongMonthRejected`), no artificial period on non-scoped items (contract-level: `nonScopedItemWithArtificialPeriodRejected`), family accounting items-or-issue (`requestedFamilyWithoutEvidenceOrIssueRejected` — via a raw non-accounting stub), duplicate single-valued rejection (`duplicateSingleValuedItemsRejected`), correct multi-month accepted (`correctMultiMonthRetrievalAccepted`). No exception swallowing. |
| Debt applicability | Inconsistent with ODTI rule | Four distinct cases implemented and tested: verified-OPEN RM0 ⇒ AVAILABLE RM0; verified-OPEN positive ⇒ AVAILABLE aggregate (550 = 300+250); any unverified OPEN ⇒ INSUFFICIENT (no partial aggregate); no OPEN accounts (empty or CLOSED-only) ⇒ **MISSING** — an empty collection is never proof of a verified zero; the ODTI NOT_APPLICABLE decision belongs to scoring. |

## 2. Files created/modified in CP-01

**Created (1):** `advisor/application/SupplementalEvidence.java`.
**Modified (2):** `advisor/application/EvidenceAssembler.java` (rewritten — B01..B07 + debt applicability + `SourceBuffer` dynamic growth); `src/test/.../advisor/application/Wp0604EvidenceAssemblyTest.java` (rewritten — 26 → 32 tests). No F1/F2/WP02/WP04/WP05/WP06-02B/02C/03 file touched.

## 3. Final evidence-to-AssessmentInput mapping

As §3 of the original report, with these CP-01 changes: `availableBalance` now mapped (verbatim F1 value or mapped non-AVAILABLE status); `actualEmergencySavings`/`emergencySavingsTarget` = MISSING (no corresponding source value — no duplication); `aggregateEligibleMonthlyBudgets` = INSUFFICIENT even with an available ratio (denominator unexposed); period-level slots aggregate across all months with incomplete-period INSUFFICIENT downgrade; debt per the four applicability cases. The BUR ratio, D-1 frequency texts and D-7 AME state travel in `SupplementalEvidence` alongside the input.

## 4. D-1 / D-7 behaviour

Unchanged in substance, corrected in mechanism: D-1 texts now come from real payloads; D-7's provisional/full distinction is preserved for future use while today's AME stays INSUFFICIENT (completeness unestablishable — an F1 completeness mechanism remains the external dependency, Amzar).

## 5. Test results (exact)

- **Focused:** `Wp0604EvidenceAssemblyTest` — **32 tests, 0 failures, 0 errors, 0 skipped** (26 before CP-01; +6 net).
- **Full suite** (after `target/` purge + `mvnw clean test`): **BUILD SUCCESS — 583 tests, 0 failures, 0 errors, 0 skipped** (577 before; +6). All WP06-02B/02C/03 suites pass unchanged.
- **Compliance:** zero Collections/Map/List/streams/`Arrays.copyOf` across all advisor production code (grep exit 1). The test stubs use `ArrayList`/`HashMap` (test code, consistent with F2's boundary-test convention).

## 6. D-3 Option B confirmation

Preserved throughout CP-01: no scoring, no `FinancialAssessmentResult`, no coordinator reference, no snapshot, no persistence writes. The assembler holds exactly two retrievers; the pipeline stops after `AssessmentInput` construction plus the in-memory `SupplementalEvidence`.

## 7. Remaining owner decisions

- D-1 vocabulary (Amzar/owner) — unchanged.
- D-7 completeness mechanism (F1, Amzar) — unchanged; the PROVISIONAL state activates when it exists.
- The `SupplementalEvidence` carrier is F3-owned and additive (no approved contract modified); confirm its shape is acceptable for the future scoring increment (WP06-04-03 when authorised).

---
*CP-01 is not declared accepted. Stopping per the work order — awaiting Feature 3 Owner review.*
