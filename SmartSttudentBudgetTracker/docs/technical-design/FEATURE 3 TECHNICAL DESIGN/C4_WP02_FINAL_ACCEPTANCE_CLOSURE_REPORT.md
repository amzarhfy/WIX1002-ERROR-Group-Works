# C4-WP02 — Final Acceptance Closure Report
## Three Source-Review Findings

**Submitted to:** Khairul — Owner
**Date:** 2026-12-08
**Status:** SUBMITTED FOR FINAL OWNER ACCEPTANCE — nothing self-accepted.

---

## 1. Files Changed

| File | Change |
|---|---|
| `advisor/storage/id/SharedCounterMigrator.java` | F1: confirmed-new coverage enforcement; F3: post-lock revalidation; helpers `canonicalCounterNames()` / `isCanonicalCounterName()` |
| `advisor/storage/id/IdCounterManager.java` | F2: runtime complete-state validation in `loadLastUsed`; unknown-row rejection; seed-missing-canonical-rows on persist for `CONFIRMED_NEW` installations |
| `advisor/storage/id/InstallationReadinessTest.java` | F1 evidence-coverage test; F2 missing-row test strengthened; F3 two-migration concurrency test; full-coverage helper |
| `Wp04IdCounterManagerTest.java` | rollback fixtures use complete canonical files; foreign-counter seed file completed to 12 rows; whitespace cleanup |
| `SharedCounterMigrationTest.java`, `IdCounterRepositoryTest.java`, `ReviewRegressionTest.java`, `CrossFeatureCounterIntegrationTest.java`, `F1SharedCounterFactoryTest.java`, coordinator/WAL/application test fixtures | confirmed-new call sites updated to `fullCoverageTargets(...)` explicit evidence |

No unrelated business logic touched; registry, numeric-only API, formats, locking, atomicity, recovery, backups and no-ID-reuse all preserved.

## 2. Findings and Closure

**Finding 1 — Confirmed-new evidence coverage.** `migrate(..., true)` now requires `entityScanTargets` to cover **all 12** registered sequences: an array whose length differs from 12 fails closed; each target must be well-formed (`CANONICAL|PREFIX|PATH`, no blanks), name a canonical counter (unknown names rejected) and be unique (duplicates rejected). Each target file is then scanned — any matching ID contradicts the new-claim and fails closed. An absent entity file is still not proof of an unused sequence (unchanged). Legacy-file rejection for confirmed-new is unchanged. A scan over an existing file with no matches yields `entity-scan-proven-unused` provenance (value 0).

**Finding 2 — Complete-state runtime validation.** `loadLastUsed` now, on every call: validates the canonical header (existing), rejects rows for unknown/non-canonical names (new), rejects duplicates/negative/malformed values (existing), and **after the row loop** verifies that all 12 registered counters are present — failing closed with the named missing set before any value is returned or allocated. A valid row can no longer remain usable while another registered row is missing. The readiness gate (`requireMigrationReadiness`) is untouched and runs first. Supporting change: `persistAtomically` on a `CONFIRMED_NEW` installation seeds any missing canonical rows at 0 before writing, so allocation itself can never create or perpetuate a partial counter file (already-allocated rows are preserved untouched).

**Finding 3 — Post-lock migration revalidation.** After acquiring the exclusive migration lock, `migrate` re-reads the installation state, in-progress marker, completion marker/state and the shared counter file's existence, and fails closed — without overwriting anything — if another process completed or started migration while this process waited. All four re-checks mirror the pre-lock checks but run on the post-acquisition state.

## 3. New and Adapted Tests

New/adapted in `InstallationReadinessTest`: `confirmedNewInitializesAllTwelveCountersToZero_case7` and `confirmedNewEnablesAllocationOnlyAfterSuccessfulPersistence_case8` (now use `fullCoverageTargets`); `missingRegisteredRowInExistingInstallationFailsClosed_case4` (strengthened: asserts the otherwise-present row is **also** rejected, and that `latestValue` enforces the same rule); `twoConcurrentMigrationAttemptsOnlyOneSucceeds_f3` (new: contending threads, one winner, loser rejected post-lock, winner's state intact and authoritative). New helper `fullCoverageTargets(evidenceDir)` builds explicit header-only evidence files for all 12 sequences (existing file + no matching IDs = proven unused). All confirmed-new call sites across the seven affected test files updated to the helper; `Wp04IdCounterManagerTest` rollback fixtures now roll back values within complete canonical files (a one-row file would be rejected by F2 before the regression check fires — that new behaviour is itself covered by `missingRegisteredRowInExistingInstallationFailsClosed_case4`).

## 4–6. Evidence

| Check | Result |
|---|---|
| Focused: `InstallationReadinessTest` | 16 run, 0 failures, 0 errors |
| Focused: counter suites (`Wp04IdCounterManagerTest`, `SharedCounterMigrationTest`, `CrossFeatureCounterIntegrationTest`, `F1SharedCounterFactoryTest`, `IdCounterRepositoryTest`, `ReviewRegressionTest`) | all green |
| Full `./mvnw test` | **Tests run: 1001, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** |
| Surefire reports | 89 report sets |
| `git diff --check` | clean (no output; all whitespace errors fixed) |

## 7–8. ZIP and Git State

- Source ZIP excluding `.git/`, `target/`, `data/` runtime files and sensitive configuration: ready to package on submission.
- Branch: `feat/f3-g03-insight-integration` @ `87e31f0` — unchanged, no commit/push/merge/rebase/reset. Working tree: 97 uncommitted entries (72 pre-existing authorised + WP02 + CORRECTION-01 + this closure). Branch switch to `main` remains blocked by the uncommitted authorised work — deviation reported per protocol; no work discarded.

**Completion status:** Submitted for final owner acceptance. Not self-accepted.
