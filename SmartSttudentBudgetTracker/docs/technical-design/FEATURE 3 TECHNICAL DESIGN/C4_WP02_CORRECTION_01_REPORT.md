# C4-WP02-CORRECTION-01 — Installation State and Counter History Enforcement Report

**Project:** Smart Student Budget Tracker
**Correction Type:** Implementation Correction (parent: C4-WP02)
**Submitted to:** Khairul — Shared Component Maintainer
**Date:** 2026-12-08
**Status:** SUBMITTED FOR OWNER REVIEW — nothing self-accepted.

---

## 1. Root Causes of the Corrected Defects

| Defect | Root cause (WP02 implementation as reviewed) |
|---|---|
| Silent zero on missing counter file | `IdCounterManager.loadLastUsed` returned `0L` whenever the shared counter file did not exist, with no installation-state check — an existing installation with lost counter history would have allocated from 1 again (ID reuse). |
| Silent zero on missing counter row | The same method returned `0L` when a registered counter had no row in an existing file — a missing row was treated as proof of an unused sequence. |
| No explicit installation state | WP02 relied on journal/marker files for migration bookkeeping but had no authoritative, allocation-gating record of whether the installation was new, migrated, interrupted, or unresolved; constructors and `nextValue`/`latestValue` never verified any state. |
| `confirmedNewInstallation` under-enforced | `migrate(..., true)` wrote only the counters found in evidence (often none) and marked completion without initialising all 12 counters, without verifying the new-claim against entity evidence, and without zero-provenance validation; `migrate(..., false)` silently assigned 0 to unevidenced sequences. |
| No complete-state validation | The migration marked completion before validating that the persisted file was complete, canonical, duplicate-free and provenance-consistent. The journal was written *after* validation in the first corrected draft (order corrected during implementation). |
| Migration/allocation race | Migration ran without holding the allocation lock; a concurrent `nextValue` could allocate between reconcile and replace. |

## 2. Files Changed and Purpose

**Production:**
1. `advisor/storage/id/InstallationState.java` (NEW) — C1: the persisted installation-state record (`<counterFile>.installation-state`, atomic write with forced durability) with four states: `CONFIRMED_NEW`, `MIGRATED`, `MIGRATION_IN_PROGRESS`, `UNRESOLVED_HISTORY`. Read is fail-closed (null = not established). Nothing infers a state from absent files.
2. `advisor/storage/id/IdCounterManager.java` — C2/C3: `requireMigrationReadiness` gate at the head of both `nextValue` and `latestValue` (only `CONFIRMED_NEW`/`MIGRATED` permit operation); `loadLastUsed` now fails closed on missing file/empty file/missing row **unless** the installation is positively `CONFIRMED_NEW`; C6: `acquireMigrationLock()` exposes the allocation lock file for the migration flow.
3. `advisor/storage/id/SharedCounterMigrator.java` — C4: confirmed-new path verifies the claim (no legacy file; every entity-scan target resolves to no matching IDs) and initialises all 12 counters at 0 with `new-installation` provenance; unconfirmed path fails closed naming every sequence without legacy/scan evidence, and treats a scan over an existing record file with no matching IDs as proven-unused provenance (case 9); C5: `validateCompleteCounterState` (canonical header, all 12 names exactly once, non-negative values, zero-provenance consistency with the journal) runs **after** the journal is written and **before** any completion marker or state record; C6: the whole operation holds the exclusive OS migration lock; C7: `recoverInterruptedMigration` (validated file → `MIGRATED` with values untouched; no file → `UNRESOLVED_HISTORY`, allocation stays blocked), in-progress marker + `MIGRATION_IN_PROGRESS` state persisted at start and never cleared on failure.
4. No feature source changed — F1 (`F1SharedCounterFactory`), F2 (`F2SharedCounterAdapter`/`IdCounterRepository`) and F3 (`AssessmentTransactionCoordinator`) all allocate through the shared manager and inherit the gate; **no feature can bypass readiness** (proven by cases 22–24).

**Tests:**
5. `InstallationReadinessTest.java` (NEW, 15 tests) — the §5 mandatory cases, focused on the readiness boundary (cross-references to the adapted suites below).
6. Adapted for the readiness gate (state established via the explicit migration/initialization path, never by bypassing it): `Wp04IdCounterManagerTest`, `IdCounterRepositoryTest`, `ReviewRegressionTest`, `SharedCounterMigrationTest`, `CrossFeatureCounterIntegrationTest`, `F1SharedCounterFactoryTest`, `Wp04TransactionCoordinatorTest`, `Wp04DurabilityHardeningTest`, `Wp04CorrectiveVerificationTest`, `G20WriteAheadJournalLockingTest`, `G19PostScoringPublicationTest`, `G19NonSnapshotPersistenceWiringTest`, `C03PublicationPurposeValidationTest`, `O3AdvisoryFacadePublicationTest`, `G03InsightIntegrationTest`, `Wp0703CompositionVerificationTest`, `Wp0602CF2EvidenceAdapterTest`, `F2F3IntegrationBoundaryTest`, `BudgetPlannerServiceTest`, `BudgetPlannerEdgeAndIntegrationTest`. No assertion was weakened; fixtures now establish installation state the way production must (explicit initialization/migration).

## 3. Installation-State and Migration-Readiness Enforcement

`InstallationState` is a persisted marker beside the counter file, written only by the explicit migration/initialization flow (and recovery). Both manager operations begin with `requireMigrationReadiness`: `CONFIRMED_NEW`/`MIGRATED` proceed; missing state, `MIGRATION_IN_PROGRESS` and `UNRESOLVED_HISTORY` fail closed with an explicit reason. Constructors and feature adapters cannot and do not bypass it — they hold no allocation path of their own. The state file is written atomically (unique tmp → forced durability → ATOMIC_MOVE) so state and counter file can never disagree about authority.

## 4. How Zero Initialization Is Proven Safe

Zero is written only by `migrate(..., confirmedNewInstallation=true)`, which (a) rejects the claim if a legacy counter file exists, (b) rejects it if any declared entity-scan target finds matching IDs, (c) initialises **all 12** counters at 0 with `new-installation` provenance recorded in the journal, (d) validates the complete canonical file including per-counter journal provenance for every zero (C5), and only then persists `CONFIRMED_NEW`. Without that state, zero is never returned: missing files, empty files and missing rows all fail closed.

## 5. How Missing or Uncertain History Is Handled

Unconfirmed migration enumerates every registered sequence lacking both a legacy row and entity-scan evidence and fails closed naming them (`cannot establish a safe high-water mark for: …`). Reconciliation is raise-only: a legacy row is the floor, entity-scan maxima raise it, nothing lowers. An entity scan over an existing record file that finds no matching IDs independently proves the sequence unused and records `entity-scan-proven-unused` provenance. Interrupted migration and recovery-without-file both land in `UNRESOLVED_HISTORY`, which blocks allocation until explicit recovery.

## 6. Migration/Allocation Concurrency Protection

`migrate` holds the same exclusive OS lock file that `nextValue`/`latestValue` use, for the entire reconcile-replace-validate-mark operation (C6). A concurrent allocation either blocks on the lock or, if it arrives before the migrated state is persisted, is rejected by the readiness gate. Migration cannot modify state mid-allocation; allocation cannot begin mid-migration. Parent-directory creation precedes the lock-channel open (first-run safe).

## 7. Test Names and Results

`InstallationReadinessTest` (15): `nextValueBeforeMigrationReadinessIsRejected_case1`, `latestValueBeforeMigrationReadinessIsRejected_case2`, `missingSharedFileInExistingInstallationFailsClosed_case3`, `missingRegisteredRowInExistingInstallationFailsClosed_case4`, `emptySharedFileInExistingInstallationFailsClosed_case5`, `unconfirmedInstallationWithoutEvidenceNeverBecomesReady_case6`, `confirmedNewInitializesAllTwelveCountersToZero_case7`, `confirmedNewEnablesAllocationOnlyAfterSuccessfulPersistence_case8`, `provablyNewSequenceInExistingInstallationInitializesSafely_case10`, `uncertainSequenceInExistingInstallationFailsClosed_case10b`, `completionMarkerWithInvalidFileDoesNotEnableAllocation_case16`, `recoveryAfterInterruptedMigrationRestoresControlledStates_case17`, `f1FactoryCannotBypassReadiness_case22`, `f2AdapterCannotBypassReadiness_case23`, `f3CoordinatorCannotBypassReadiness_case24`. Cases 11–15 and 18–21 are covered by the adapted `SharedCounterMigrationTest` (8), `CrossFeatureCounterIntegrationTest` (5, incl. concurrency) and `IdCounterRepositoryTest` (7); cases 25–26 by the existing concurrency/restart/atomic-persistence suites (all green).

## 8–9. Full Maven Test Result and git diff --check

- `./mvnw test`: **Tests run: 1000, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** (fresh run; 89 surefire report sets; up from 985 pre-correction).
- `git diff --check`: **exit 0** (no whitespace errors; CRLF notices only).

## 10. Remaining Limitations / Deferred Work

1. Production composition still does not invoke the initialization/migration flow (PSVM stub; WP07-04 deferral stands) — **all production entry points therefore remain fail-closed until that wiring lands**, exactly as §4 requires. The seams are `SharedCounterRegistry.registerAll` + `SharedCounterMigrator.migrate` + the public `AssessmentPersistenceStartupService` C-4 constructor.
2. The runtime regression baseline (Ruling 3, WP02) still cannot detect manual rollbacks made while the application is stopped; the persisted installation state narrows the window (a stopped-app edit leaves state/file mismatch detectable only via external evidence), documented on `trustedHighest`.
3. Journal-based zero-provenance validation trusts the journal file; a forged journal + forged state would be needed to defeat it — attacker model is operator error, not adversary.

## 11–12. Source ZIP and Git State

- Source ZIP (excluding `.git/`, `target/`, `data/` runtime files, no config/credentials) to accompany this report on submission.
- Branch: `feat/f3-g03-insight-integration` @ `87e31f0` — unchanged; 96 uncommitted entries (72 pre-existing authorised + WP02 + this correction). Branch switch to `main` remains blocked by the uncommitted authorised work (§7 deviation, reported, nothing discarded). No commit/push/merge/rebase performed.

**Submission status:** Returned for review. C4-WP02 is NOT marked accepted and the C-4 publication/allocation gate semantics are unchanged pending your approval.

**End of Report.**
