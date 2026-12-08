# C4-WP01 — Repository Inspection & Migration Inventory
## C-4 Shared ID Counter — Cross-Feature Integration

**Project:** Smart Student Budget Tracker
**Work Package:** C4-WP01 (Read-only inspection and analysis — AUTHORISED)
**Submitted to:** Khairul — Project Leader (C-4 contract owner and shared-manager implementer)
**Date:** 2026-12-08
**Status of this document:** SUBMITTED FOR OWNER REVIEW — no implementation performed, nothing self-accepted.

**Evidence classes used:** CONFIRMED (directly established from source code or actual files), INFERRED (supported by evidence but not explicitly implemented/documented), UNKNOWN (cannot be established from repository evidence), RISK (a condition that could compromise ID uniqueness or migration safety).

---

## 1. Executive Summary

The repository contains **two complete, independent, mutually incompatible counter managers plus one F1 design that has no counter implementation at all**:

1. **Feature 1** has **no counter implementation**. Transaction and category IDs are supplied by injected `Supplier`/`Function` lambdas; no production code allocates them, and no counter file is read or written by F1 production code. `data/` today contains no F1 files and no `id_counters.txt`.
2. **Feature 2** has a complete counter manager, `budgetplanner/store/IdCounterRepository`, using the **legacy** format (`#FORMAT=budgetplanner-txt` / `#SCHEMA_VERSION=1` / `#ENTITY=id_counter`, rows `entityKey|counterValue|timestamp`). It is fully functional (dual-locking, reload-before-increment, atomic writes, 5 dedicated tests plus service-level regression coverage) but does **not** implement the approved shared API (`nextValue`/`latestValue` returning numerics); it returns fully formatted IDs (`nextId(entityKey, prefix)`).
3. **Feature 3** has a complete counter manager, `advisor/storage/id/IdCounterManager`, using the **new shared** format (`#ID_COUNTERS|schemaVersion=1`, rows `counterName|lastUsedValue`), already matching the approved contract's file schema and most semantics — but its API returns formatted IDs (`String nextId(counterName)`), not numeric `long nextValue(counterName)`.

**Key discrepancies against the approved C-4 contract** (Section 12 consolidates these):

- **API shape:** neither existing manager implements `long nextValue(String)` / `long latestValue(String)`. F3's manager is closest (numeric-only file, feature-level registry) but formats internally. The contract requires formatting to move out of the manager.
- **F3 prefix mismatch:** the contract specifies `F3_ASSESSMENT` → prefix `F3ASSEMB`; every registration in the codebase and every test uses **`F3ASM`** (documented in WP06-03/WP06-04 as the composition-root decision). This is a direct conflict requiring an owner ruling.
- **Legacy-vs-shared schema collision:** F2's writer emits the legacy header; F3's loader **fails closed** on any file that is not `#ID_COUNTERS|schemaVersion=1`. If both managers were pointed at `data/id_counters.txt` today, first contact fails closed (already identified as finding A9 in WP06-TP-01).
- **No legacy data exists in the working tree:** `data/` contains only `f3_insights.txt` (+ `.lock`). No F2 `id_counters.txt`, no F1 files. Migration is therefore **schema migration, not data migration**, unless feature owners hold data files outside the repository (see §15).
- **High-water marks:** with no persisted entity records in `data/`, every sequence's reconciliation is vacuously SAFE for this repository — but §5.1's caution applies: absence of files in the working tree is not proof no data exists on collaborators' machines.

**Recommendation (detailed in §16):** C4-WP02 is ready to begin **with four owner decisions resolved first** (F3 prefix, legacy-header admission policy, API migration sequencing, and out-of-repo data confirmation).

---

## 2. Git and Working-Tree Inspection

| Item | Observation |
|---|---|
| Active branch | `feat/f3-g03-insight-integration` |
| HEAD | `87e31f0` "feat(f3): consolidate application foundation and advisory integration" |
| Working tree | 71 uncommitted path entries (`git status --porcelain` count) — the authorised WP08-02 work streams (modified F3 sources/tests, new WP08/WP06 reports) plus previously accepted uncommitted work |
| Branch/history operations | None performed; no commit, push, merge, rebase, reset, stash or checkout |
| File modifications by WP01 | None — this package is read-only; the only file created is this report |

All uncommitted work is preserved untouched.

---

## 3. Feature 1 — Financial Tracker: Counter Inspection

### 3.1 Where F1 allocates IDs — CONFIRMED

F1 production code contains **no ID allocator**. IDs arrive through injected functional interfaces:

| Entity | Injection point | Source excerpt |
|---|---|---|
| Transactions | `TransactionService` ctor parameter `Supplier<String> transactionIdSupplier` (`service/TransactionService.java:31`); used at `add()` line 101: `String id = Objects.requireNonNull(transactionIdSupplier.get(), "ID supplier returned no ID.")` | A placeholder `Transaction("TXN-0000", ...)` is validated first, then the real ID is applied |
| Custom categories | `CategoryService` ctor parameter `Function<TransactionType, String> idSupplier` (`service/CategoryService.java:15`); used at line 42 | Type-keyed supplier returns `INC-CAT-*` or `EXP-CAT-*` IDs |
| Debt accounts / commitments / payment allocations / pay-later installments | `DebtAccountService`, `DebtCommitmentService`, `DebtPaymentAllocationService`, `PayLaterInstallmentService` — each takes `Supplier<String> idSupplier` | Test usage shows `"SUB-" + counter` style suppliers |
| Subscriptions | `SubscriptionService` with `Supplier<String> idSupplier` (test: `() -> "SUB-" + ids.incrementAndGet()`) | INFERRED format `SUB-n` (no width/padding contract found) |

The composition root (`SmartSttudentBudgetTracker.java`, the PSVM) is a stub printing "Hello World!" — **no production wiring exists that would supply real ID sequences** (CONFIRMED, `src/main/java/.../SmartSttudentBudgetTracker.java:13`).

### 3.2 F1 counter persistence — CONFIRMED ABSENT

- No F1 production class reads or writes `id_counters.txt`. The only mention is a javadoc contract note in `store/CategoryStore.java:81`: *"The ID must already have been allocated by the shared ID counter service; this class never edits id_counters.txt."*
- This matches the work order's statement that F1 "does not establish a separate legacy shared counter-file format" and the F1 design doc (`docs/technical-design/FEATURE_1_TRANSACTION_MANAGEMENT_DESIGN.md:146`): *"Feature 1 code requests IDs and does not edit id_counters.txt directly… The exact file schema and update protocol remain open."*
- There is a **proposal-only** draft (`docs/technical-design/SHARED_ID_COUNTER_CONTRACT_DRAFT.md`, Amzar, status DRAFT, 68 lines) proposing `String allocateNextId(String prefix)` — explicitly not approved, and superseded by the approved C-4 contract. It defines no persisted schema.

### 3.3 F1 record formats and ID validation — CONFIRMED

| File | Header | ID field | Validation |
|---|---|---|---|
| `transactions.txt` | `PENNY_WISE|2|TRANSACTIONS` (legacy `PENNY_WISE|1|TRANSACTIONS` still accepted — `TransactionFileStore.java:18-19`) | field 1 | `Transaction.java:35` — `id.matches("TXN-\\d{4,}")` → **prefix `TXN`, minimum width 4, natural growth** |
| `categories.txt` (custom only) | `PENNY_WISE|1|CUSTOM_CATEGORIES` (`CategoryFileStore.java:15`) | field 1 | `CategoryStore.java:231-234` — `INC-CAT-` / `EXP-CAT-` prefix + `\\d{4,}` → **width 4, natural growth** |
| `savings.txt` | `PENNY_WISE|2|SAVINGS` (legacy v1 accepted) | — | movements; no counter-format ID contract found |
| `opening_balance.txt` | `PENNY_WISE|1|OPENING_BALANCE` | — | single record |
| debt/subscription/adjustment/pay-later files | `PENNY_WISE|…|<ENTITY>` headers | — | no strict ID regex found (UNKNOWN exact formats; only test-level prefixes `SUB-` observed) |

Built-in category IDs are fixed descriptive constants (`STD-INCOME-ALLOWANCE`, …) seeded by `CategoryStore.seedStandardCategories()` — **CONFIRMED they never touch any counter** and must remain outside migration, as the contract requires.

### 3.4 F1 migration implication

- Migration for F1 = **adding** allocation wiring (three registered counters: `F1_TRANSACTION`/`TXN`/4, `F1_INCOME_CATEGORY`/`INC-CAT`/4, `F1_EXPENSE_CATEGORY`/`EXP-CAT`/4) into whatever composition root supplies the current lambdas. There is no legacy F1 counter file to convert.
- High-water marks for F1 must come from **record scans** of `transactions.txt` / `categories.txt` when those files exist on an installation. RISK: F1's records are user-deletable (edit/delete flows exist), so a scan maximum is not proof that no higher ID was ever allocated — the contract's §7.5 caution applies in full. With no allocation history file, an installation with deleted high-numbered records cannot prove its true high-water mark → classify per §10.

---

## 4. Feature 2 — Budget Planner: Counter Inspection

### 4.1 Existing implementation — CONFIRMED

`src/main/java/com/errorocc8/smartsttudentbudgettracker/budgetplanner/store/IdCounterRepository.java` (213 lines):

- **API:** `public String nextId(String entityKey, String prefix)` — returns the **complete formatted ID** (`prefix + "-" + String.format("%06d", next)`, line 106). No `latestValue` equivalent exists. **Does not match the approved shared API** (numeric-only return; feature-side formatting).
- **Concurrency:** class-level `JVM_LOCK` monitor + exclusive OS `FileChannel.lock()` on `id_counters.txt.lock`; **reload-before-increment** inside the lock (`allocate()` lines 71–110).
- **Atomic persistence:** unique-suffix tmp file (`id_counters.txt.<UUID>.tmp`) → `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)`; failed write preserves the existing file byte-for-byte and cleans the tmp artifact (`persist()` lines 176–212).
- **Fail-closed behaviour:** corrupted line (`LINE` regex `^(\S+)\|(\d+)\|(.+)$` mismatch), duplicate keys (either insertion order), unreadable file → `IdCounterUnavailableException`; the in-memory increment is discarded (no ID returned).
- **First-run:** parent directories created before opening the lock channel (lines 77–80).

### 4.2 Legacy file format — CONFIRMED (from the writer, lines 185–196)

```text
#FORMAT=budgetplanner-txt
#SCHEMA_VERSION=1
#ENTITY=id_counter
category_counter|42|2026-12-08 10:00:00
```

Exactly matches the work order's documented legacy format. Rows: `entityKey|counterValue|timestamp` (timestamp = `yyyy-MM-dd HH:mm:ss`, dropped by the approved shared schema).

### 4.3 All seven counter mappings — CONFIRMED in `BudgetPlannerService` (via `newId(key, prefix)` → `ids.nextId(key, prefix)`)

| Legacy key (code) | Canonical (contract) | Prefix (code) | Call sites |
|---|---|---:|---|
| `category_counter` | `F2_CATEGORY` | `F2CAT` | `BudgetPlannerService.java:186, 204` |
| `period_counter` | `F2_PERIOD` | `F2PRD` | `:277` |
| `budget_counter` | `F2_BUDGET` | `F2BUD` | `:330, 369` |
| `allocation_counter` | `F2_ALLOCATION` | `F2ALC` | `:456` |
| `mapping_counter` | `F2_MAPPING` | `F2MAP` | `:583, 613` |
| `alert_counter` | `F2_ALERT` | `F2ALR` | `:822, 863` |
| `revision_counter` | `F2_REVISION` | `F2REV` | `:115, 121` |

Width is hard-coded `%06d` in `IdCounterRepository.allocate()` — matches the contract's width 6 for all seven. All 7/7 legacy keys, prefixes and widths in the work order's expected tables are verified against actual call sites. No counter beyond these seven is used by F2 (grep over the whole F2 package: no other `newId(` key).

### 4.4 Entity TXT files containing generated IDs — CONFIRMED (`BudgetPlannerRepository` ctor, lines 56–76)

`f2_categories.txt` (`category`), `f2_budget_periods.txt` (`budget_period`), `f2_category_budgets.txt` (`category_budget`), `f2_income_allocations.txt` (`income_allocation`), `f2_category_mappings.txt` (`category_mapping`), `f2_alerts.txt` (`budget_alert`), `f2_alert_threshold_state.txt`, `f2_revisions.txt` (`budget_revision`). Entity files use the `TxtFile` header block (`#FORMAT` / `#SCHEMA_VERSION` / `#ENTITY` / `#FIELDS` — `persistence/TxtFile.java`), distinct from the counter file's 3-line header.

### 4.5 F2's nine counter regression scenarios — CONFIRMED and mapped

The contract §9.2 lists nine scenarios. Their actual code locations and assertions:

| # | Scenario | Actual test(s) | Key assertions | Reuse for C4-WP02 |
|---|---|---|---|---|
| 1 | Cross-instance uniqueness | `IdCounterRepositoryTest.twoInstancesSharingSameFileNeverAllocateSameId` (:24) — interleaved a/b instances; third instance continues monotonically; `F2CAT-000001`…`000005` | Each instance sees the other's persisted increments | **Adapt** (numeric API, shared manager) |
| 2 | 200-thread same-JVM uniqueness | `ReviewRegressionTest.concurrentSameJvmThreads_neverDuplicateIds` (:61) — 2×100? (uses two pools of 50 each with latch start; 100 total allocations recorded, uniqueness asserted) | No duplicate IDs across threads | **Adapt** |
| 3 | Duplicate counter rejection, both orders | `IdCounterRepositoryTest.duplicateKeysRejectedRegardlessOfOrder_failClosed` (:52) | `IdCounterUnavailableException` either order | **Adapt** |
| 4 | Corrupted-file fail-fast | `IdCounterRepositoryTest.corruptedLineFailsFast` (:96) + `ReviewRegressionTest.corruptedRecordFailsClosed_existingFileUntouched` (:173) | Exception; existing file untouched | **Adapt** |
| 5 | Restart monotonicity | `IdCounterRepositoryTest.monotonicAcrossRestart_neverReused` (:84); `ReviewRegressionTest` :101-102 (`fresh` instance continues at `F2CAT-000201` after 200 allocations) | Value survives restart; never reused | **Adapt** |
| 6 | Failed-allocation file preservation | `ReviewRegressionTest.failedAllocation_preservesExistingCounterFile` (:143) — forces persist failure via an invalid lock-file path (a directory substituted for the lock file) | Existing counter file byte-for-byte unchanged; exception thrown | **Adapt** |
| 7 | Nested first-run path | `IdCounterRepositoryTest.nestedCounterPathWithoutParentDir_worksOnFirstRun` (:110) | Directory auto-created; allocation succeeds | **Reuse nearly verbatim** (contract §6.4 requires the same behaviour) |
| 8 | "Existing counter behaviour and migration compatibility" | Covered by `ReviewRegressionTest.noCollectionsStorageInFeature2Sources` (:301, source-level constraint) + `BudgetPlannerEdgeAndIntegrationTest.idsStableAcrossManyAllocations_noReuse` (:618, 30 allocations uniqueness sweep) + legacy-preservation semantics | Uniqueness at service level; no JCF storage | **Adapt/extend** — no true legacy-format-import test exists yet (see §12 risk R-7) |
| 9 | Legacy-to-shared mapping coverage | **NOT PRESENT** — no existing test reads a legacy counter file and maps keys to canonical names | — | **New test required in WP02** |

Supporting service-level counter usage also appears in `BudgetPlannerServiceTest` (:101, :410-419 readonly-failure path) and `F2F3IntegrationBoundaryTest` (indirectly, via service fixtures).

### 4.6 F2 migration implication

- F2's manager must be replaced by (or adapted onto) the shared manager; its seven call sites migrate from `nextId(key, prefix)` to `nextValue("F2_*")` + F2-side formatting (format string `%06d` moves into F2).
- A **legacy import path** is needed only if a legacy `id_counters.txt` exists on an installation. In this repository none exists (see §8).
- F2's writer currently emits the legacy header on every persist; after migration, whatever component owns the file must emit only the shared header — otherwise two schemas would fight over one file.

---

## 5. Feature 3 — Financial Advisor: Counter Inspection

### 5.1 Existing implementation — CONFIRMED

`src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/id/IdCounterManager.java` (392 lines):

- **API:** `public String nextId(String counterName)` (line 105) and `public long latestValue(String counterName)` (line 131). **`latestValue` already matches the contract; `nextId` does not** (returns formatted ID, not numeric).
- **File schema:** `#ID_COUNTERS|schemaVersion=1` + rows `counterName|lastUsedValue` via the F3 `TxtRecordCodec` — **exactly the approved shared schema** (contract §5.1), including no timestamp field.
- **Concurrency:** JVM class monitor + OS lock on `<counterFile>.lock`; reload-before-increment inside the lock (both in `loadLastUsed` and again in `persistAtomically`).
- **Atomic persistence:** `Files.createTempFile` → candidate validation (round-trip through the strict loader, `validateCandidate`) → `channel.force(true)` → `ATOMIC_MOVE` with non-atomic fallback + re-force → tmp cleanup in `finally`. Original file preserved on failure; **no ID returned on persistence failure** (fail closed, line 117-120).
- **Registry:** `register(name, prefix, minWidth)`; duplicate names **and duplicate prefixes** rejected; unknown counter names fail closed (`registrationIndexFor`). Registry is per-instance in plain arrays (capacity 64) — registration must be repeated by whoever constructs the manager.
- **Fail-closed coverage:** missing header, unsupported schema, duplicate keys, non-integer or negative values, malformed records — all throw `IllegalStateException` without reset.
- **Width semantics:** `format()` pads to minimum width, never truncates (lines 382–390) — matches contract §4.4.

### 5.2 F3 allocation sites — CONFIRMED

`AssessmentTransactionCoordinator.createAssessment()` (lines 146-147) calls `idManager.nextId("F3_ASSESSMENT")` and `idManager.nextId("F3_SNAPSHOT")`. Production wiring is **deliberately absent**: the recovery-only coordinator constructor (used by `AssessmentPersistenceStartupService`) has `idManager == null` and `createAssessment` throws `IllegalStateException("…blocked pending C-4 shared ID counter contract…")`. A publication boundary (`publishAssessment`, WP08-02-COMBINED-01) exists but fails closed at this gate. There is **no production registration site** for either counter (CONFIRMED — registration appears only in tests).

### 5.3 F3 registry vs. the approved contract — **DISCREPANCY (RISK R-1)**

| Source | `F3_ASSESSMENT` prefix | `F3_SNAPSHOT` prefix | Width |
|---|---|---|---|
| Approved contract §4.3 | **`F3ASSEMB`** | `F3SNP` | 6 |
| All code + tests (`Wp04TransactionCoordinatorTest:50-51`, `G19PostScoringPublicationTest:261-262`, `C03PublicationPurposeValidationTest:51-52`, `G19NonSnapshotPersistenceWiringTest`, `O3AdvisoryFacadePublicationTest`) | **`F3ASM`** | `F3SNP` | 6 |
| F3 design lineage (WP06-04_TP-01 report:35, WP06-TP-01 report:46, WP07-TP-01 §1.3) | `F3ASM` | `F3SNP` | 6 |

The string `F3ASSEMB` appears **nowhere** in any source, test, or design document except the C-4 contract itself. Either the contract's example is a typo or the codebase's long-standing prefix must change. **Owner ruling required before WP02.** Note the contract's own §4.4 rule ("Prefixes and minimum widths belong to the feature-level registry") means this is a one-line registry change in WP02 — but if any installation ever persisted an `F3ASM-*` assessment ID, changing the prefix would break format consistency, so the ruling must consider persisted data (currently none exists in-repo).

### 5.4 Any earlier shared `ID_COUNTERS` format — CONFIRMED: the F3 manager **is** the origin

The `#ID_COUNTERS|schemaVersion=1` format is not "earlier" — it was introduced by F3's WP04-03D.4 and is the format the C-4 contract adopted. F3 has no legacy counter format of its own. F3 insight IDs (`INS-<UUID>`) and family fingerprints (`INSFAM-<hash>`) are deliberately F3-local UUID/hash based and **never touch `id_counters.txt`** (`InsightRecordIdGenerator.java:21`, `TriggerFingerprint.java:79`, documented "C-4 clean") — they must remain outside migration.

### 5.5 F3 entity files and formats — CONFIRMED

| File | Header | Status in working tree |
|---|---|---|
| `f3_assessments.txt` | `#F3_ASSESSMENTS|schemaVersion=1` | Not present (no production write has ever succeeded — C-4 gated) |
| `f3_assessment_snapshots.txt` | `#F3_ASSESSMENT_SNAPSHOTS|schemaVersion=1` | Not present |
| `f3_assessment_journal.txt` (+`.lock`) | journal records | Not present |
| `f3_insights.txt` (+`.lock`) | `#F3_INSIGHTS|schemaVersion=1` | **Present** (UUID-keyed; no counter IDs) |
| `data/id_counters.txt` | — | **Not present** |

### 5.6 F3 counter tests — CONFIRMED (`advisor/storage/id/Wp04IdCounterManagerTest`, 9 tests)

`allocatesUniqueSequentialIdsWithApprovedFormatting`, `minimumWidthIsPaddingNotAMaximum`, `idsSurviveRestartAndAreNeverReused`, `unknownCounterAndDuplicateRegistrationFailClosed`, `duplicateCounterKeysInFileFailClosed`, `corruptSchemaAndValuesFailClosed`, `latestValueIsReadOnlyAndDoesNotReserve`, `repeatedAllocationUnderSameJvmRemainsUnique`, and `legacyFormattedCountersArePreservedOnMigrationStyleLoad` (writes `F1_TRANSACTION|125` + `F2_CATEGORY|34` rows into the shared-schema file and proves F3 allocation preserves foreign rows verbatim while allocating `TXN-0126`).

**Notable:** the last test already exercises a *shared-schema* multi-feature file with F1/F2 counter names — a direct rehearsal for WP02 — but with `TXN-0126` formatted by F3's manager, confirming formatting must move out of the manager under the approved API.

---

## 6. Cross-Feature Architecture Findings

| Area | Finding | Class |
|---|---|---|
| Shared persistence utilities | None shared. Three separate persistence stacks: F1 `store/*FileStore` (PENNY_WISE headers), F2 `budgetplanner/persistence` (`TxtFile` + `BudgetPlannerRepository`), F3 `advisor/storage` (`TxtRecordCodec`, repositories, WAL). | CONFIRMED |
| File-locking utilities | Three independent implementations: F2 `IdCounterRepository` JVM monitor + `FileChannel.lock`; F3 `IdCounterManager` JVM monitor + `FileChannel.lock` on `.lock` file; F3 `WriteAheadJournal` dual locking (separate `.lock` file + channel lock). F1 entity stores have **no locking** (plain tmp+move). | CONFIRMED |
| Atomic replacement | F1/F2/F3 all use tmp-then-move; only F3's counter manager forces durability (`channel.force`) before returning an ID. F2's counter persist does not `force`. | CONFIRMED |
| Lifecycle | No unified app lifecycle. F3 has `Feature3ApplicationLifecycle` (RUNNING-gated composition, shutdown clears services); F3 `Feature3CompositionRoot` performs **no counter registration and no counter-file writes** (WP07-TP-01 §1.3 decision, CONFIRMED in source). F1's PSVM is a stub; F2 has no standalone composition root in-repo. | CONFIRMED |
| Data directory resolution | F2 takes `Path dataDir` via `BudgetPlannerRepository`; F3 hard-codes `Path.of("data", …)` constants; F1 file paths are constructor-injected (tests use temp dirs; production paths undefined because no composition exists). All converge on `data/` by convention. | CONFIRMED |
| Feature-to-feature dependencies | Direction is strictly F3 → adapters → F1/F2. F2 exposes `F1ReadAdapter`/`F2ReadAdapter` interfaces (PROPOSAL-status per javadoc) for F3's evidence adapters; F2 does not import F3; F1 does not import F2/F3. No feature reads another feature's counter code. | CONFIRMED |
| ID formatting utilities | F2: `String.format("%06d", n)` inside the counter manager (violates the approved "format outside manager" rule). F3: private `format(prefix, minWidth, value)` inside the manager (same). F1: none exists — formatting would be newly created in WP02. | CONFIRMED |
| Direct counter-file writes | Only the two counter managers write counter files. No other class touches any counter file (grep-verified). | CONFIRMED |
| Independent allocation of the same logical sequence | **Yes — structurally possible today.** F2's `IdCounterRepository` and F3's `IdCounterManager` can each be constructed over `data/id_counters.txt` independently; F2 would emit the legacy header (overwriting F3's), and F3 would fail closed on F2's header (RISK R-2). No code currently points both at the same file in production (F3 is C-4-gated; F2's production wiring does not exist in-repo), but nothing structurally prevents it once both are wired. | CONFIRMED (structural), RISK (once wired) |

---

## 7. Consolidated Counter Registry Verification

Work-order registry entries checked against source code:

| Canonical name | Contract prefix/width | Observed in code | Prefix match | Width match | Allocation exists today |
|---|---|---:|---|---|---|
| `F1_TRANSACTION` | TXN / 4 | `TXN-\d{4,}` regex (`Transaction.java:35`); test suppliers `() -> "TXN-0001"` | ✅ | ✅ | ❌ no allocator (supplier-injected) |
| `F1_INCOME_CATEGORY` | INC-CAT / 4 | `INC-CAT-` + `\d{4,}` (`CategoryStore.java:231`) | ✅ | ✅ | ❌ |
| `F1_EXPENSE_CATEGORY` | EXP-CAT / 4 | `EXP-CAT-` + `\d{4,}` (`CategoryStore.java:233`) | ✅ | ✅ | ❌ |
| `F2_CATEGORY` | F2CAT / 6 | `newId("category_counter","F2CAT")` ×2 | ✅ | ✅ (`%06d`) | ✅ via F2 manager |
| `F2_PERIOD` | F2PRD / 6 | `period_counter`/`F2PRD` ×1 | ✅ | ✅ | ✅ |
| `F2_BUDGET` | F2BUD / 6 | `budget_counter`/`F2BUD` ×2 | ✅ | ✅ | ✅ |
| `F2_ALLOCATION` | F2ALC / 6 | `allocation_counter`/`F2ALC` ×1 | ✅ | ✅ | ✅ |
| `F2_MAPPING` | F2MAP / 6 | `mapping_counter`/`F2MAP` ×2 | ✅ | ✅ | ✅ |
| `F2_ALERT` | F2ALR / 6 | `alert_counter`/`F2ALR` ×2 | ✅ | ✅ | ✅ |
| `F2_REVISION` | F2REV / 6 | `revision_counter`/`F2REV` ×2 | ✅ | ✅ | ✅ |
| `F3_ASSESSMENT` | F3ASSEMB / 6 (contract) | `F3ASM` in all registrations | ❌ **MISMATCH** | ✅ | ✅ via F3 manager (C-4-gated) |
| `F3_SNAPSHOT` | F3SNP / 6 | `F3SNP` in all registrations | ✅ | ✅ | ✅ (C-4-gated) |

**12/12 counter names and prefixes verified against code; 1 prefix discrepancy (`F3ASM` vs `F3ASSEMB`) requires an owner ruling.**

Additional observed prefixes outside the canonical registry (must stay outside the shared counter namespace or be explicitly registered later — owner decision not required for WP01, flagged for WP02 completeness): `SUB-` (subscriptions, test-observed, no format contract), `INS-`/`INSFAM-` (F3 UUID/hash, deliberately counter-free), `STD-*` (F1 built-in categories, fixed constants), F3 session IDs (UUID, C-4 clean per `AdvisorySessionManager.java:11`).

---

## 8. Existing Counter File Inventory

| Path | Exists in working tree? | Format | Contents observed |
|---|---|---|---|
| `data/id_counters.txt` | **No** | (would be created by either manager) | — |
| `data/id_counters.txt.lock` | **No** | — | — |
| F2 legacy counter file (any location) | **No** | legacy 3-header + `key|value|timestamp` (writer-verified) | — |
| F1 counter file | **No** | none established | — |
| `data/f3_insights.txt` + `.lock` | **Yes** | `#F3_INSIGHTS|schemaVersion=1` | 1+ insight records; UUID-keyed; no counter values |
| Backups | **None found** (`*.bak`, `*.backup` — none in `data/` or tree) | — | — |
| Temp/interrupted migration artefacts | **None found** (no `*.tmp` in `data/`) | — | — |

RISK R-3: the working tree shows a clean slate, but this is a shared university project; collaborators (Amzar — F1, Fawwaz — F2) may hold `transactions.txt`/`categories.txt`/F2 files locally that were never committed. The contract itself notes "Feature 2 has confirmed that no production files have been created." WP02's migration code must still implement record-scan reconciliation because it cannot rely on the empty working tree as proof of a new installation (contract §3.3: "The absence of a counter file or row alone is never proof that an installation is new").

---

## 9. Entity Record and ID Format Inventory

| Feature | Entity file | ID format (regex) | Width | Generated by | Canonical counter |
|---|---|---|---:|---|---|
| F1 | `transactions.txt` | `TXN-\d{4,}` | 4 | currently: caller supplier | `F1_TRANSACTION` |
| F1 | `categories.txt` | `INC-CAT-\d{4,}` / `EXP-CAT-\d{4,}` | 4 | caller supplier (type-keyed) | `F1_INCOME_CATEGORY` / `F1_EXPENSE_CATEGORY` |
| F1 | built-in categories | `STD-<TYPE>-<NAME>` fixed | — | code constants | none (excluded per contract) |
| F1 | `subscriptions.txt`, debt/adjustment/pay-later files | UNKNOWN (no production format validation found; tests suggest `SUB-n` etc.) | UNKNOWN | caller suppliers | not in registry |
| F2 | `f2_categories.txt` | `F2CAT-\d{6,}` (padded 6, grows) | 6 | F2 manager | `F2_CATEGORY` |
| F2 | `f2_budget_periods.txt` | `F2PRD-…` | 6 | F2 manager | `F2_PERIOD` |
| F2 | `f2_category_budgets.txt` | `F2BUD-…` | 6 | F2 manager | `F2_BUDGET` |
| F2 | `f2_income_allocations.txt` | `F2ALC-…` | 6 | F2 manager | `F2_ALLOCATION` |
| F2 | `f2_category_mappings.txt` | `F2MAP-…` | 6 | F2 manager | `F2_MAPPING` |
| F2 | `f2_alerts.txt` | `F2ALR-…` | 6 | F2 manager | `F2_ALERT` |
| F2 | `f2_revisions.txt` | `F2REV-…` | 6 | F2 manager | `F2_REVISION` |
| F3 | `f3_assessments.txt` | `<F3ASM or F3ASSEMB>-\d{6,}` (pending R-1) | 6 | F3 manager (C-4-gated) | `F3_ASSESSMENT` |
| F3 | `f3_assessment_snapshots.txt` | `F3SNP-\d{6,}` | 6 | F3 manager (C-4-gated) | `F3_SNAPSHOT` |
| F3 | `f3_insights.txt` | `INS-<UUID>` | — | `InsightRecordIdGenerator` | none (excluded) |

---

## 10. High-Water Mark Reconciliation Analysis

For every sequence, per the work order's three-way comparison:

| Counter | Saved counter value (observed) | Highest persisted ID (observed) | Deleted-history possibility | Classification |
|---|---|---|---|---|
| `F1_TRANSACTION` | none (no file) | none (no `transactions.txt` in tree) | Cannot be excluded for out-of-tree installations | **SAFE in this repository**; **REQUIRES RECONCILIATION on any installation with records** (scan `transactions.txt`; deletion history unverifiable → if any records exist, adoption must reconcile; if none exist and the owner confirms fresh install, counter starts at 0) |
| `F1_INCOME_CATEGORY` / `F1_EXPENSE_CATEGORY` | none | none (no `categories.txt` in tree) | same | same as `F1_TRANSACTION`, scanning `categories.txt` split by prefix |
| `F2_*` (all seven) | none (no legacy file in tree) | none (no `f2_*.txt` in tree) | F2 owner states no production files created | **SAFE in this repository**; REQUIRES RECONCILIATION only where a legacy counter file and/or F2 entity files exist (import legacy values, then raise to entity-scan maxima; never lower) |
| `F3_ASSESSMENT` / `F3_SNAPSHOT` | none | none (no assessments ever persisted — C-4-gated; no `f3_assessments.txt`/snapshots file in tree) | Deletion cannot occur (no write path has ever succeeded) | **SAFE** — first allocation will be 1 after WP02 wiring |

No counter is **BLOCKED** in this repository. The only reconciliation machinery that must exist in WP02 is: legacy-key import (F2), entity-scan raise (F1 primarily), and the fail-closed path when evidence is ambiguous (contract §7.5/§7.8).

RISK R-4 (recorded, not blocking WP01): a record scan can never prove deleted IDs never existed. For F1 (records are deletable) the safest migration posture is: if a counter file is absent but entity records exist, reconcile to the entity-scan maximum and mark the installation "reconciled from records" in the migration log, per contract §7.6 ("Record which source files and mappings were processed").

---

## 11. Existing Test Inventory (WP02 disposition)

### 11.1 F2 counter tests

| Test (file:method) | Scenario | Disposition for WP02 |
|---|---|---|
| `IdCounterRepositoryTest.twoInstancesSharingSameFileNeverAllocateSameId` | cross-instance uniqueness | Adapt → shared-manager numeric API; keep formatted-ID assertion at F2 formatter level |
| `IdCounterRepositoryTest.duplicateKeysRejectedRegardlessOfOrder_failClosed` | duplicate rejection, both orders | Adapt (same assertions, shared schema) |
| `IdCounterRepositoryTest.monotonicAcrossRestart_neverReused` | restart monotonicity | Adapt |
| `IdCounterRepositoryTest.corruptedLineFailsFast` | malformed-file handling | Adapt |
| `IdCounterRepositoryTest.nestedCounterPathWithoutParentDir_worksOnFirstRun` | first-run nested directory | Reuse nearly verbatim (contract §6.4) |
| `ReviewRegressionTest.concurrentSameJvmThreads_neverDuplicateIds` | concurrent allocation (same JVM, latched start) | Adapt |
| `ReviewRegressionTest.concurrentInstances_noDuplicateIds` (:106) | cross-instance concurrency (2×50 interleaved) | Adapt |
| `ReviewRegressionTest.failedAllocation_preservesExistingCounterFile` | failed-write preservation | Adapt (lock-path failure injection pattern reusable) |
| `ReviewRegressionTest.corruptedRecordFailsClosed_existingFileUntouched` | corrupted file + byte preservation | Adapt |
| `ReviewRegressionTest.noCollectionsStorageInFeature2Sources` | no-JCF source constraint | Keep (applies to shared manager too — the F3 manager already complies) |
| `BudgetPlannerEdgeAndIntegrationTest.idsStableAcrossManyAllocations_noReuse` | 30-allocation uniqueness sweep at service level | Keep; rerun after integration |
| `BudgetPlannerServiceTest` counter usage (:101, :410-419) | service integration + readonly failure | Keep; rerun after integration |
| **(gap)** | legacy-format recognition / key mapping / prevention of repeated imports | **New tests required in WP02** |

### 11.2 F3 counter tests (`Wp04IdCounterManagerTest`, 9)

| Test | Scenario | Disposition |
|---|---|---|
| `allocatesUniqueSequentialIdsWithApprovedFormatting` | formatting & uniqueness | Adapt — formatter moves out; assertion moves to a per-feature formatter test |
| `minimumWidthIsPaddingNotAMaximum` | natural growth beyond width | Adapt (keep at manager level for numeric growth; formatter-level for padding) |
| `idsSurviveRestartAndAreNeverReused` | restart monotonicity | Adapt |
| `unknownCounterAndDuplicateRegistrationFailClosed` | unknown/duplicate rejection | Reuse (registry semantics unchanged) |
| `duplicateCounterKeysInFileFailClosed` | duplicate keys | Reuse |
| `corruptSchemaAndValuesFailClosed` | corrupt schema/values | Reuse |
| `latestValueIsReadOnlyAndDoesNotReserve` | read-only latest | Reuse — already matches contract §3.2 |
| `repeatedAllocationUnderSameJvmRemainsUnique` | same-JVM instances | Adapt |
| `legacyFormattedCountersArePreservedOnMigrationStyleLoad` | foreign rows preserved on allocation | Reuse — direct rehearsal of shared-file coexistence |

Also affected: `Wp04TransactionCoordinatorTest`, `Wp04StoresAndRepositoriesTest`, `Wp04DurabilityHardeningTest`, `Wp04CorrectiveVerificationTest`, `G19PostScoringPublicationTest`, `C03PublicationPurposeValidationTest`, `G19NonSnapshotPersistenceWiringTest`, `O3AdvisoryFacadePublicationTest` — all register `F3ASM`/`F3SNP` locally; all keep working if the WP02 registry honours the owner's prefix ruling (they would need updating only if the prefix changes to `F3ASSEMB`).

### 11.3 F1 counter tests

None exist (no allocator exists). WP02 must create: format compliance (`TXN-0001`, `INC-CAT-0001`, `EXP-CAT-0001`), supplier→shared-manager wiring tests, and reconciliation tests over synthetic `transactions.txt`/`categories.txt`. Existing F1 service tests (`TransactionServiceTest`, `CategoryServiceTest`, `RefundServiceTest`, etc.) use fixed lambda suppliers and are **reuse without modification** as regression guards.

### 11.4 Contract §9.1 coverage matrix (shared-manager behaviours → existing test today?)

| Behaviour | Existing test? |
|---|---|
| Cross-instance uniqueness | ✅ (F2 #1; F3 `repeatedAllocation…` for same JVM) |
| Concurrent allocation | ✅ (F2 #2/#3; F3 monitor test) |
| Restart monotonicity | ✅ (both) |
| Unknown counter rejection | ✅ (F3) |
| Duplicate counter rejection | ✅ (both) |
| Malformed-file handling | ✅ (both) |
| Counter regression detection (persisted value < previously observed) | ❌ **new** (neither manager explicitly detects a lowered counter file vs. an in-memory prior — F2/F3 reload-and-trust the file) |
| Atomic persistence | ✅ (both) |
| Failed-write preservation | ✅ (F2 explicit; F3 implicitly via fail-closed + finally-cleanup) |
| Temporary-file cleanup | ✅ (F3 finally; F2 best-effort deleteIfExists) |
| First-run nested directory creation | ✅ (F2 explicit; F3 createTempFile requires parent — parent creation is the caller's concern in F3; WP02 should add a first-run test) |
| `latestValue()` returns 0 on confirmed new install | ✅ (F3, via missing-file → 0) |
| No ID reuse after business-op failure | ✅ (contract §8 — F3's coordinator consumes allocated IDs before business outcomes; F2 has no such test — new) |
| Migration/recovery scenarios | ❌ **all new** (legacy import, reconciliation, backup preservation, interrupted-migration detection, no repeated imports) |

---

## 12. Migration and Recovery Risk Register

| # | Risk | Evidence | Severity | Mitigation direction for WP02 |
|---|---|---|---|---|
| R-1 | **F3 prefix conflict:** contract mandates `F3ASSEMB`; all code/tests/design lineage use `F3ASM` | §5.3 table | HIGH (contract-compliance vs. consistency) | Owner ruling before WP02 coding; single registry constant; update tests if changed |
| R-2 | **Schema collision on the shared file:** F2 writer emits legacy header; F3 loader fails closed on it. Two managers pointed at `data/id_counters.txt` cannot coexist | F2 `persist()` lines 185-190; F3 `validateHeaderFailClosed`; WP06-TP-01 finding A9 | CRITICAL (the core reason C-4 exists) | WP02 replaces F2 allocation with the shared manager; F2's `IdCounterRepository` must be retired from production or converted to a legacy-**reader** only; one writer rule enforced |
| R-3 | **Out-of-tree data uncertainty:** empty `data/` here is not proof collaborators hold no data files | §8; contract §3.3 | MEDIUM | WP02 migration code must implement scan-reconciliation and fail-closed on ambiguity regardless of the pristine working tree |
| R-4 | **Deleted-ID history (F1):** record scans can't prove no higher IDs were ever allocated | contract §7.5 | MEDIUM | Reconcile to entity-scan max; log the reconciliation source; never lower |
| R-5 | **API mismatch:** both managers return formatted IDs; contract requires numeric-only + feature-side formatting | §4.1/§5.1 | HIGH | WP02 adds `long nextValue(String)`/`long latestValue(String)`; format helpers move to per-feature code (F2 `%06d`, F3 existing `format`, F1 new `TXN-%04d` etc.) |
| R-6 | **No counter-regression detection:** neither manager detects a lowered counter value in the file | contract §6.3 lists "counter regression" as fail-closed | MEDIUM | WP02: either manager-internal monotonic check needs persisted baseline (e.g., refuse to lower against the highest value ever observed this process) or accept file-as-truth with migration-time guards — owner to specify |
| R-7 | **No legacy-import tests exist** (F2 scenario 9 of the nine is unimplemented) | §11.1 | MEDIUM | WP02 test plan: legacy file recognition, key mapping, timestamp dropping, no-re-import guard, backup retention |
| R-8 | **F1 composition absent:** no production site exists to wire F1 suppliers → shared manager; PSVM is a stub | §3.1 | LOW for WP02 (wiring is a separate composition task per WP07-04) | WP02 delivers the manager + formatters + tests; wiring remains with the PSVM/composition work package |
| R-9 | **Registry is per-instance:** F3's `IdCounterManager` registry lives in the instance; two construction sites could register different widths for the same name | `IdCounterManager` registry arrays | LOW | WP02: single construction site + a shared registration initializer; duplicate-prefix guard already fails closed |
| R-10 | **F3 tmp-file creation requires existing parent:** `persistAtomically` uses `Files.createTempFile(parent, …)` — fails if `data/` doesn't exist; F2 creates parents, F3 does not | `IdCounterManager.java:274`; F2 lines 179-181 | LOW | WP02 first-run directory creation per contract §6.4 |
| R-11 | **Two different lock-file conventions** (F2: `<file>.lock` sibling; F3: explicit lock path) and different durability (F3 forces; F2 doesn't) | §6 | LOW | Unified in WP02's shared manager; legacy lock files retired with their files |
| R-12 | **F3ASSEMB renaming would strand hypothetical persisted `F3ASM-*` IDs** — impossible in-repo (no writes ever succeeded) but possible in principle if a collaborator ran a C-4-resolved experimental build | §5.3 | LOW | Owner ruling should state whether `F3ASM` is retroactively canonical or a format alias is needed |

---

## 13. Required Changes for C4-WP02 (mapped, not authorised)

1. **Shared manager evolution** (`advisor/storage/id/IdCounterManager` is the natural base — already has the approved schema, registry, locking, atomic persist):
   - Add `long nextValue(String)` (numeric return; **no** internal formatting) and align `latestValue`.
   - Add counter-regression detection policy per R-6 decision.
   - Add first-run parent-directory creation (R-10).
   - Decide fate of `String nextId(String)`: remove, or keep as a deprecated test shim (owner decision).
2. **Per-feature formatters** (new, tiny):
   - F1: `TXN-%04d`, `INC-CAT-%04d`, `EXP-CAT-%04d` (+ registration of three counters).
   - F2: `%06d` for the seven `F2_*` counters (+ legacy-key → canonical-name mapping table for import).
   - F3: existing `format` logic moves out; `F3_ASSESSMENT`/`F3_SNAPSHOT` registration per the R-1 ruling.
3. **F2 migration:** replace `IdCounterRepository` usage in `BudgetPlannerService` (7 call sites) and `BudgetPlannerRepository` construction; convert `IdCounterRepository` into a legacy-file **reader** used only by migration (recognize `#FORMAT=budgetplanner-txt`/`#ENTITY=id_counter`, parse `key|value|timestamp`, drop timestamp, map keys) or delete it after import tests are written.
4. **Migration/recovery component** (owner-implemented per contract §10): backup creation, legacy import, entity-scan reconciliation (raise-only), interrupted-migration detection (e.g., marker/backup naming convention), no-repeat-import guard, migration log.
5. **Registration initializer:** one production site registering all 12 counters exactly once (blocked today by WP07-04's "no counter registration in Application Foundation" decision — needs a new authorised composition point or a WP02-owned initializer).
6. **Tests:** per §11 dispositions — adapt 12, reuse 4, create the migration suite + counter-regression test + F1 formatter/wiring tests + no-reuse-after-business-failure tests; rerun F2's full suite and the WP04 coordinator stack.
7. **Docs:** update WP06-TP-01 finding A9 closure note and the WP07-TP-01 C-4 "unresolved" references once WP02 lands.

**Files expected to change (inventory):** `advisor/storage/id/IdCounterManager.java`; new per-feature formatter classes ×3; `budgetplanner/service/BudgetPlannerService.java` (7 call sites); `budgetplanner/store/IdCounterRepository.java` (reader conversion or deletion); new migration component; a registration/initializer class; `AssessmentPersistenceStartupService`/composition (to accept a wired manager); ~20 test files per §11; this contract's companion docs.

---

## 14. Recommended C4-WP02 Implementation Sequence

1. **Owner rulings first** (§15 items 1–4) — none involve code.
2. Registry constants: canonical names + prefixes + widths in one place (resolves R-1, R-9).
3. Shared manager: numeric API + regression policy + first-run dirs (R-5, R-6, R-10); migrate F3 manager tests (§11.2) as the safety net **before** touching F2.
4. F3 formatter extraction + `F3ASM/F3ASSEMB` decision applied; WP04/G19 test stack rerun.
5. Legacy reader + import + reconciliation + backup/no-re-import (the migration component), tested against synthetic legacy files (R-2, R-7).
6. F2 cutover: 7 call sites → shared manager; F2's nine scenarios adapted and the full F2 suite rerun.
7. F1 formatters + reconciliation tests (no production wiring — R-8 documented as a hold point).
8. Cross-feature tests: 12 non-overlapping counters on one file, independence, no direct writes (contract §9.3).
9. Documentation closure (A9, C-4 references).

Each step ends with the full `./mvnw test` suite green before proceeding.

---

## 15. Outstanding Unknowns and Blockers

| # | Unknown / blocker | Needed for | Owner action |
|---|---|---|---|
| U-1 | `F3ASM` vs `F3ASSEMB` (R-1) | WP02 step 2 | Ruling: which prefix is canonical |
| U-2 | Legacy-header admission policy: should the shared manager ever **read** a legacy-format file (auto-import), or must migration be an explicit separate step with the manager refusing legacy headers? | WP02 step 5 | Ruling (contract is silent on auto-import vs explicit migration) |
| U-3 | Counter-regression detection semantics (R-6): manager detects lowering against what baseline? | WP02 step 3 | Ruling |
| U-4 | Out-of-repo data confirmation: do Amzar/Fawwaz hold any production TXT files with allocated IDs outside this repository? | Migration scoping | Confirm per feature owner (F1: Amzar, F2: Fawwaz) |
| U-5 | Fate of `String nextId(...)` APIs after `nextValue` lands | WP02 step 3 | Ruling (remove vs deprecate) |
| U-6 | Exact ID formats for F1 subscriptions/debt/adjustment/pay-later entities (not in the registry; no production validation found) | Not required for the 12-counter registry; flagged to avoid surprise dependencies later | F1 owner (Amzar) to confirm scope exclusion |
| U-7 | Where production registration/wiring lives, given WP07-04's deferral decision | WP02 step 5 wiring | Authorise the composition point in the WP02 work order |

No BLOCKED sequences exist for migration in this repository (§10). WP01 is therefore not invalidated by any blocker; U-1 through U-3 must be resolved before WP02 coding begins, U-4 before migration components are finalised.

---

## 16. Final WP01 Readiness Assessment

**Verdict: READY WITH CONDITIONS.**

WP01's completion criteria are met: all three features inspected; both counter implementations identified with exact formats and locking/atomicity behaviour; the legacy F2 format verified against the actual writer; all 12 registry entries checked against source (11 exact matches, 1 prefix discrepancy); entity files and ID formats inventoried; high-water marks analysed (all SAFE in-repo, with reconciliation requirements correctly scoped for out-of-tree data); the F2 nine-scenario regression suite located and mapped; a full test disposition and a WP02 change map produced. No prohibited modification occurred (working tree untouched except this report).

**Conditions before C4-WP02 begins:** resolve U-1 (F3 prefix), U-2 (legacy import policy), U-3 (regression detection) — all owner decisions with no repository dependency; obtain U-4 confirmations from Amzar and Fawwaz; and authorise in the WP02 work order the composition point for counter registration (U-7).

**Recommendation:** authorise C4-WP02 with the implementation sequence in §14, gated on the four rulings above.

---

## Appendix A — Files Inspected

Source:
- `src/main/java/.../service/TransactionService.java`, `service/CategoryService.java`, `service/DebtAccountService.java`, `service/DebtCommitmentService.java`, `service/DebtPaymentAllocationService.java`, `service/PayLaterInstallmentService.java`, `service/SubscriptionService.java` (ID supplier injection)
- `src/main/java/.../store/TransactionFileStore.java`, `store/CategoryFileStore.java`, `store/CategoryStore.java`, `store/SavingsFileStore.java`, `store/OpeningBalanceFileStore.java` (F1 headers, ID validation, atomic writes)
- `src/main/java/.../model/Transaction.java` (TXN regex)
- `src/main/java/.../SmartSttudentBudgetTracker.java` (stub PSVM)
- `src/main/java/.../budgetplanner/store/IdCounterRepository.java` (full read), `budgetplanner/service/BudgetPlannerService.java` (7 counter call sites), `budgetplanner/persistence/BudgetPlannerRepository.java` + `budgetplanner/persistence/TxtFile.java` (entity formats), `budgetplanner/exception/IdCounterUnavailableException.java`, `budgetplanner/integration/F1ReadAdapter.java`/`F2ReadAdapter.java`/`DefaultF2ReadAdapter.java`
- `src/main/java/.../advisor/storage/id/IdCounterManager.java` (full read), `advisor/storage/repository/AssessmentTransactionCoordinator.java` (allocation sites + C-4 gate), `advisor/application/AssessmentPersistenceStartupService.java` (recovery-only wiring), `advisor/application/Feature3CompositionRoot.java`, `Feature3ApplicationLifecycle.java`, `advisor/storage/repository/AssessmentHistoryRepository.java` (entity header), `advisor/insight/InsightRecordIdGenerator.java`, `TriggerFingerprint.java` (UUID exclusion), `advisor/ai/AdvisorySessionManager.java` (session UUID exclusion)

Tests:
- `budgetplanner/IdCounterRepositoryTest.java`, `budgetplanner/ReviewRegressionTest.java`, `budgetplanner/BudgetPlannerEdgeAndIntegrationTest.java`, `budgetplanner/BudgetPlannerServiceTest.java`, `budgetplanner/F2F3IntegrationBoundaryTest.java`
- `advisor/storage/id/Wp04IdCounterManagerTest.java`, `advisor/storage/repository/Wp04TransactionCoordinatorTest.java`, `advisor/application/G19PostScoringPublicationTest.java`, `C03PublicationPurposeValidationTest.java`, `G19NonSnapshotPersistenceWiringTest.java`, `O3AdvisoryFacadePublicationTest.java`, `advisor/application/G03InsightIntegrationTest.java`, `Wp0703CompositionVerificationTest.java`
- F1 service/store tests: `TransactionServiceTest.java`, `CategoryServiceTest.java`, `RefundServiceTest.java`, `TransactionFileStoreTest.java`, `CategoryFileStoreTest.java`, `AccountBookServiceTest.java`, `SubscriptionServiceTest.java`

Data (working tree): `data/f3_insights.txt`, `data/f3_insights.txt.lock`; confirmed absence of `id_counters.txt`, F1/F2 entity files, backups, tmp artefacts.

Documents:
- `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/C-4_SHARED_ID_COUNTER_CONTRACT_AND_MIGRATION_PLAN.md` (full read — approved registry, schema, migration rules)
- `docs/technical-design/SHARED_ID_COUNTER_CONTRACT_DRAFT.md` (F1's superseded draft)
- `docs/technical-design/FEATURE_1_TRANSACTION_MANAGEMENT_DESIGN.md` (F1 counter boundary, Amzar approvals)
- `docs/technical-design/TECHNICAL_DESIGN_FEATURE_2_BUDGET_PLANNER.md` (F2 ID policy)
- `docs/integration/INTEGRATION_ARCHITECTURE.md` §10–11 (shared counter convention)
- `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP06-TP-01_INTEGRATION_BOUNDARIES_READINESS_REPORT.md` (finding A9), `WP06-04_TP-01_EVIDENCE_ASSEMBLY_DESIGN_REPORT.md`, `WP07-TP-01_APPLICATION_FOUNDATION_READINESS_REPORT.md`, `G-19_IMPLEMENTATION_REPORT.md` (C-4 gating provenance)

## Appendix B — Working-Tree Integrity Confirmation

No Java source, test, TXT data, counter file or configuration file was created, modified, moved, renamed or deleted during C4-WP01. No Git operation of any kind was performed. The sole artifact produced is this report: `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/C4_WP01_REPOSITORY_INSPECTION_AND_MIGRATION_INVENTORY.md`.

**End of Report — Submitted for Khairul's review. Implementation authorisation NOT included.**
