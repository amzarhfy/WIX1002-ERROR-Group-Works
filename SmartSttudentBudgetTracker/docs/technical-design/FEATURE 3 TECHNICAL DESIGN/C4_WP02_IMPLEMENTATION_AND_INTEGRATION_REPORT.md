# C4-WP02 — Shared Counter Implementation, Migration & Feature Integration Report

**Project:** Smart Student Budget Tracker
**Work Package:** C4-WP02 (Implementation & Migration — AUTHORISED)
**Predecessor:** C4-WP01 (accepted); approved C-4 contract (v1.1) + seven owner rulings
**Submitted to:** Khairul — Project Leader
**Date:** 2026-12-08
**Status:** SUBMITTED FOR OWNER REVIEW — nothing self-accepted.

---

## 1. Executive Summary

All ten work-order steps were executed in sequence, each checkpoint green before proceeding. The shared `IdCounterManager` now exposes the approved numeric-only API (`long nextValue(String)` / `long latestValue(String)`), the formatted-ID API is removed (Ruling 5), one dedicated initializer registers the 12 canonical counters (Ruling 7, `F3ASM` per Ruling 1), counter-regression detection and first-run directory creation are implemented, the explicit migration/recovery component covers the legacy F2 format and entity-scan reconciliation, and all three features are integrated over the single authoritative writer.

**Final verification:** `./mvnw test` — **Tests run: 985, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** (was 946 before WP02; net +39 tests). 88 surefire report sets. `git diff --check`: clean. No Git commit/push/merge/rebase performed.

## 2. Git and Working-Tree

- Branch rechecked at start per §11: `feat/f3-g03-insight-integration` @ `87e31f0`; working tree 72 uncommitted entries (now 85 including WP02's own changes). **Deviation reported:** `git switch main` is blocked by the uncommitted authorised work (protocol hard gate — nothing discarded/stashed). `origin/main`'s advance since the branch's merge-base (`c2d7dec…`) touches no `src/main/java` code, so the task branch already carries the full integration state; work continued on it. No conflicts occurred.
- All pre-existing uncommitted work preserved untouched. No commits made (not authorised by this work order).

## 3. Files Changed / Created

**Modified (production):**
1. `advisor/storage/id/IdCounterManager.java` — `nextId(String)` → `long nextValue(String)` (numeric-only, Ruling 5); `latestValue` unchanged in contract but now regression-checked; counter-regression detection (`trustedHighest` runtime baseline, Ruling 3); first-run parent-directory creation before lock-channel open and before temp-file creation (§5.3); all prior safety mechanisms preserved verbatim (dual locking, reload-before-increment, atomic persist with forced durability + candidate round-trip validation, tmp cleanup, fail-closed).
2. `advisor/storage/repository/AssessmentTransactionCoordinator.java` — `createAssessment` allocates numerics via `nextValue("F3_ASSESSMENT"/"F3_SNAPSHOT")` and formats feature-side via `FeatureIdFormatter.f3Assessment/f3Snapshot` (§8.2). Uniqueness validation, WAL lifecycle, C-4 null-manager fail-closed guard: unchanged.
3. `advisor/application/AssessmentPersistenceStartupService.java` — the prepared package-private C-4 wiring constructor is now **public** (the authorised integration point, §8.2): passing a registered `IdCounterManager` makes allocation operational; passing `null` retains the recovery-only fail-closed coordinator. Fail-closed behaviour never weakened.
4. `budgetplanner/store/IdCounterRepository.java` — rewritten as the F2 boundary over the shared manager (§8.1): allocates numerics through `F2SharedCounterAdapter`, formats F2-side (6-digit), **no file writes** (legacy writer retired from production, one-writer rule). Constructor shape preserved so the 7 `BudgetPlannerService` call sites and all service fixtures keep working unchanged.
5. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/C-4_SHARED_ID_COUNTER_CONTRACT_AND_MIGRATION_PLAN.md` — status → APPROVED v1.1; `F3_ASSESSMENT` prefix corrected `F3ASSEMB` → `F3ASM` (Ruling 1); implementation authorisation recorded.

**Created (production):**
6. `advisor/storage/id/SharedCounterRegistry.java` — Ruling 7 initializer: all 12 canonical counters, approved prefixes/widths, exact-once semantics via the manager's duplicate fail-closed checks. Independently testable (static `registerAll`).
7. `advisor/storage/id/FeatureIdFormatter.java` — feature-side formatting outside the manager: F1 `txn/incomeCategory/expenseCategory` (width 4), F2 seven formatters (width 6), F3 `f3Assessment` (F3ASM)/`f3Snapshot` (width 6); padding-not-maximum; refuses unallocated values (≤ 0).
8. `advisor/storage/id/SharedCounterMigrator.java` — the explicit migration/recovery component (§7): legacy F2 header recognition (3-header grammar), `key|value|timestamp` parsing with timestamp dropped, all seven legacy-key mappings plus identity-preserving canonical-name imports, fail-closed on malformed rows/duplicates/negative values, entity-scan high-water reconciliation (raise-only, per-prefix regex over UTF-8 lines), backup creation (`.pre-migration.bak`), atomic shared-schema write with forced durability, migration journal + completion marker, in-progress marker for interrupted-state detection, re-import prevention, legacy-file retirement only after verified shared state + retained backup, source preservation on any failure.
9. `advisor/storage/id/F2SharedCounterAdapter.java` — F2 allocation boundary: legacy key → canonical name/prefix mapping with prefix mismatch fail-closed, numeric allocation through the shared manager, F2 formatting.
10. `advisor/storage/id/F1SharedCounterFactory.java` — F1 integration boundary (§8.3): adapts shared numeric allocation into `Supplier<String>` (transactions, `TXN-%04d`) and `Function<TransactionType,String>` (categories, `INC-CAT-%04d`/`EXP-CAT-%04d`); built-in `STD-*` IDs and Ruling-6 non-registry IDs untouched.

**Modified / created (tests):**
11. `Wp04IdCounterManagerTest.java` — adapted to the numeric API; all 9 original scenarios preserved; 3 new (regression on nextValue, regression on latestValue, nested first-run).
12. `IdCounterRepositoryTest.java` — adapted: duplicate-key fail-closed now asserted at both the migrator (legacy parse) and shared-manager (shared schema) levels; new scenarios: legacy-format rejection by ordinary allocation (Ruling 2), explicit migration → allocation continuation → re-import prevention, unknown-key F2 exception type.
13. `ReviewRegressionTest.java` — counter scenarios adapted (registered key in the concurrency test; Ruling-2 expectation in the corrupted-legacy test); all 9 scenarios still pass.
14. `SharedCounterMigrationTest.java` (new, 8) — §9.5 suite: header recognition, 7 mappings + timestamp drop, backup/retire/journal, entity-scan raise-only (both directions), confirmed-new zero-start, interrupted-migration detection, failed-migration source preservation, F3ASSEMB foreign-prefix stop-not-reinterpret (§7.4).
15. `CrossFeatureCounterIntegrationTest.java` (new, 5) — §9.6: initializer exact-once + unknown rejection + duplicate rejection, 12-counter single-file coexistence with independent sequences, formatter prefix/width compliance, one-writer rule across F1+F2 boundaries, no bypass path.
16. `F1SharedCounterFactoryTest.java` (new, 4) — §9.4: TXN/INC-CAT/EXP-CAT formats, supplier integration, sequence independence + natural expansion, built-in category exclusion.

## 4. Implementation Summary (per work-order objective)

1. **Numeric-only allocation and lookup** — `nextValue`/`latestValue`; no prefix/format logic remains in the manager (the now-unused private `format` method was removed by the API replacement; formatting lives solely in `FeatureIdFormatter`). ✅
2. **All 12 registered counter sequences** — `SharedCounterRegistry.registerAll`, verified by `initializerRegistersAllTwelveCountersExactlyOnce` and the coexistence test. ✅
3. **Concurrency safety and atomic persistence** — inherited verbatim from the F3 manager base (dual locking, reload-before-increment, unique-tmp + ATOMIC_MOVE + force); verified by the adapted cross-instance and same-JVM concurrency tests. ✅
4. **Explicit legacy migration** — `SharedCounterMigrator`; ordinary allocation fails closed on any legacy-format file (`legacyAllocationRequiresExplicitMigration_first`). ✅
5. **Entity-ID reconciliation without lowering** — `entityScanRaisesHighWaterMarkNeverLowers` proves raise and no-lower in both directions. ✅
6. **F1/F2/F3 integration** — §3 items 4, 9, 10 + coordinator/startup changes; verified by feature test suites (all green). ✅
7. **One authoritative writer** — F2's legacy writer retired; `featureBoundariesShareOneAuthoritativeWriter` and `noFeatureCanBypassTheManagerToWriteCounterState` verify. ✅
8. **Unrelated behaviour preserved** — full suite 985/985 including all F1 service/store, F2 planner, F3 coordinator/publication stacks. ✅
9. **Regression tests pass** — see §5. ✅

## 5. Test Commands and Actual Results (fresh, this session)

| Command | Result |
|---|---|
| `./mvnw test -Dtest="Wp04IdCounterManagerTest,Wp04TransactionCoordinatorTest,IdCounterRepositoryTest,ReviewRegressionTest"` (checkpoint) | 37 run after first adaptation; final: 28 run, 0 failures (suite trimmed/merged per adaptations) — BUILD SUCCESS |
| `./mvnw test -Dtest="SharedCounterMigrationTest,CrossFeatureCounterIntegrationTest"` | 13 run, 0 failures, 0 errors — BUILD SUCCESS |
| `./mvnw test -Dtest="F1SharedCounterFactoryTest"` | 4 run, 0 failures — BUILD SUCCESS |
| `./mvnw test` (final full suite) | **985 run, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS** |
| Surefire reports | 88 report sets under `target/surefire-reports/` |
| `git diff --check` | exit 0 (no whitespace errors; CRLF notices only) |
| Git state | `feat/f3-g03-insight-integration` @ `87e31f0`; 85 uncommitted entries; no history operations |

Checkpoints 1–9 were each verified with focused runs before proceeding; intermediate failures (first-run directory ordering, F2 exception-type expectations, 12-row coexistence fixture, F1 canonical-name import) were diagnosed and corrected at their own checkpoints rather than bypassed.

## 6. Migration and Recovery Design

- **Detection:** `isMigrationInterrupted` (`.migration-in-progress`) and `isMigrationCompleted` (`.migration-done`) markers beside the shared file.
- **Sources:** legacy F2 counter file (3-header, `key|value|timestamp`); canonical-name rows (identity-preserving, for F1/backup evidence); entity-scan targets (`CANONICAL|PREFIX|PATH` triples).
- **Safety:** backup before any write (retained after success); atomic forced-durability shared-schema write; journal records processed sources + per-counter source classification; in-progress marker survives any failure; retirement of the legacy active file happens only after the shared state is written and verified, and the backup always remains; re-invocation after completion fails closed.
- **Reconciliation rule:** saved value is the floor; entity-scan maximum raises it; nothing ever lowers; unparseable suffixes fail closed; the limitation that a stopped-application manual rollback needs external evidence is documented on the manager's `trustedHighest` baseline and in the migrator (Ruling 3).
- **Confirmed-new installations:** zero-start only under the explicit `confirmedNewInstallation` flag (§7.7); a missing file alone is never treated as proof of new.

## 7. Remaining Limitations / Blockers

1. **No production composition point invoked the initializer yet** (deliberate): the F1 PSVM is a stub and WP07-04 defers counter registration from Application Foundation. `SharedCounterRegistry` + the public startup-service constructor are the authorised seams; the actual application-level wiring belongs to the composition/PSVM work package (outside WP02's scope exclusions: "Do not redesign the entire application composition root").
2. **Runtime regression baseline scope** (Ruling 3, documented in-code): detects rollbacks visible to the running manager only; stopped-application manual edits require migration/backup evidence.
3. **F2 `IdCounterUnavailableException` semantics narrowed:** the adapter throws it only for its own argument failures (unknown key, prefix mismatch, null manager); file-level failures now surface as the shared manager's `IllegalStateException`. Test expectations were updated accordingly — no behaviour was weakened (fail-closed in both cases).
4. **Out-of-repo data** (Ruling 4): the migrator supports existing data directories, but no real collaborator data files were available to exercise; all migration tests use synthetic files in temp directories.

## 8. Confirmation

- All seven owner rulings implemented as binding; no re-confirmation rounds requested.
- Existing uncommitted work preserved throughout; the only pre-existing files modified are those enumerated in §3 (plus their tests).
- Scope exclusions respected: no subscription/debt counter additions, no built-in-ID changes, no shared-schema change, no automatic legacy import, no backup removal, no fail-closed weakening, no JCF in production storage paths (migrator uses plain arrays/counters), no second writer.
- Full-suite result honestly reported from a fresh run: **985/985 green, BUILD SUCCESS**.

**End of Report — Submitted for Khairul's review and acceptance.**
