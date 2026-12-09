# WP08-02-CORRECTION-03 — Publication Pre-Allocation Validation

**Project:** Smart Student Budget Tracker — Feature 3 (backend)  
**Date:** 8 December 2026  
**Branch:** `feat/f3-g03-insight-integration` @ `87e31f0` (unchanged; no Git history operations)  
**Status:** SUBMITTED FOR FEATURE 3 OWNER REVIEW — not self-accepted. O-1 and O-3 remain as approved.

## 1. Finding and root cause

`AssessmentTransactionCoordinator.createAssessment(...)` called `idManager.nextId("F3_ASSESSMENT")` and `nextId("F3_SNAPSHOT")` before the effective `snapshotPurpose` was validated. Validation only happened implicitly in the `AssessmentSnapshot` constructor, after allocation. A blank or whitespace-only purpose therefore incremented counters and then failed before WAL PREPARED, burning IDs.

## 2. Correction

`AssessmentTransactionCoordinator.createAssessment(...)` now, in order:

1. rejects null `result`/`candidateSnapshot` (unchanged);
2. applies the existing C-4 gate when `idManager == null` (unchanged, still `IllegalStateException`);
3. **resolves the effective purpose**: `snapshotPurpose == null` → `candidateSnapshot.getSnapshotPurpose()`, else the supplied value;
4. **rejects a null/blank effective purpose with `IllegalArgumentException`**;
5. only then runs the degraded-journal check, allocates IDs, and continues unchanged.

The resolved `effectivePurpose` is also what is passed to the new `AssessmentSnapshot`, so behaviour for valid inputs is identical.

Note on ordering: the C-4 gate still precedes the purpose check, which preserves the existing fail-closed behaviour exactly (with no `IdCounterManager`, nothing is allocated or written regardless of purpose).

## 3. Files changed

Production:
- `advisor/storage/repository/AssessmentTransactionCoordinator.java` — pre-allocation purpose validation.
- `advisor/application/AdvisoryFacade.java` — Javadoc only (null = candidate's purpose; supplied value must be non-blank; rejection before any ID/WAL/history/snapshot write). Signature unchanged.
- `advisor/application/AssessmentPersistenceStartupService.java` — Javadoc only (same alignment).

Tests (new): `advisor/application/C03PublicationPurposeValidationTest.java` (4 tests).

Not touched: O-1 SPI code, C-4 contract/production wiring, WAL/recovery/lifecycle code, Feature 1, Feature 2.

## 4. New tests (all use a `@TempDir` `IdCounterManager` via the package-private C-4 seam)

| Test | Verifies |
|---|---|
| `nullPurposeUsesCandidateSnapshotPurpose` | `null` purpose publishes successfully using candidate's purpose; IDs `F3ASM-000001`/`F3SNP-000001`; counters = 1 |
| `emptyPurposeRejectedWithoutAllocationOrWrites` | `""` → `IllegalArgumentException`; counters 0; no journal/history/snapshot files; published count 0 |
| `whitespaceOnlyPurposeRejectedWithoutAllocationOrWrites` | `" \t "` → `IllegalArgumentException`; same zero-effect checks |
| `countersUnchangedAfterInvalidInputAndNextValidPublicationGetsFirstIds` | after two invalid attempts, counters still 0 and the next valid publication receives the first IDs (no gaps) |

## 5. Verification

- Focused (`C03PublicationPurposeValidationTest`, `O3AdvisoryFacadePublicationTest`, `O1SpiLowSideThresholdCorrectionTest`, `G19*`, `Wp04*` storage/coordinator/WAL/ID suites, `Wp0605AdvisoryFacadeTest`, `Wp0702CompositionRootTest`): **146 run, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS**.
- Full `.\mvnw.cmd clean test` (clean and test goals both completed; run outside the loopback-restricted sandbox because several suites open local HTTP servers): **963 run, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS** (baseline 959 + 4 new).
- `git diff --check`: see submission message (exit 0 expected; CRLF notices informational).

## 6. Disposition

Targeted correctness fix only; no architecture change. Public `AdvisoryFacade.publishAssessment(...)` signature, O-1, C-4 contract/wiring, WAL/recovery/lifecycle behaviour are unchanged. **Not self-accepted.**
