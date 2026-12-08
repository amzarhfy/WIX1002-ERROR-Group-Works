# G-19 — Non-Snapshot Persistence Wiring Implementation & Verification Report

**Project:** Smart Student Budget Tracker (SSBT) — WIX1002 Fundamentals of Programming  
**Workstream:** Feature 3 — Financial Advisor  
**Work Package:** WP08-02 — Final Testing & Verification  
**Task:** G-19 — Non-Snapshot Persistence Wiring (including bundled G-20 and G-21 items)  
**Authorisation:** Explicitly authorised by Khairul (G-19 Implementation Work Order)  
**Author:** Gemini Neon (Java Backend Engineer & Implementation Agent)  
**Date:** 2026-12-08  
**Status:** SUBMITTED FOR KHAIRUL'S INDEPENDENT REVIEW — NOT SELF-DECLARED CLOSED  

---

## 10.1 Executive Summary

### Task Objective
Complete only the approved, independently separable **non-snapshot** Feature 3 persistence wiring gaps traceable to the authoritative WP08-01 / WP08-02 baseline (`G-19`, together with its register-assigned technical-debt companions `G-20` and `G-21`), add focused integration and concurrency tests, verify full-suite regression integrity, and report every dependency or blocker honestly without touching `C-4`, snapshot ID allocation/capture, `G-02` scoring, approved TXT schemas, Feature 1/2 business logic, GUI code, or Git history.

### Implementation Outcome
All **independently separable non-snapshot persistence wiring** items are implemented and freshly verified:

1. **`G-19` (Non-Snapshot Startup WAL Recovery, Publication & Read-Only History Wiring):**
   - Added an additive, C-4-clean recovery-only constructor to `AssessmentTransactionCoordinator` (`(AssessmentHistoryRepository, AssessmentSnapshotRepository, WriteAheadJournal)` with `idManager == null`) that executes `recoverAndLoad()` with zero `IdCounterManager` / `id_counters.txt` access and fails closed if `createAssessment(...)` is invoked.
   - Created `AssessmentPersistenceStartupService` in `advisor.application` to orchestrate synchronous non-snapshot startup recovery, distinguish clean first-time empty startup (zero files created on disk) from partial-missing or corrupt file states (fail closed via `StateIntegrityException`), replay committed-incomplete WAL transactions idempotently, preserve torn tails verbatim in disclosed `DEGRADED_READ_ONLY` mode, atomically publish verified candidates into both `AssessmentHistoryRepository` and `AssessmentSnapshotRepository`, and serve read-only published assessment history queries.
   - Wired `AssessmentPersistenceStartupService` into `Feature3ApplicationLifecycle` (running strictly after retention purge and before `Feature3CompositionRoot` composition and `AdvisoryFacade` publication, preserving `FAILED` startup precedence over concurrent `shutdown()`, preserving `StartupResult` and all existing constructors, and maintaining strict zero-JCF and zero-generics compliance).
2. **`G-20` (`WriteAheadJournal` Exclusive `lockFile` Implementation):**
   - Implemented approved two-layer exclusive locking (`JVM_MONITOR` + OS `FileLock` on `lockFile`) across `append(...)`, `force()`, and `scan()`, rejecting `lockFile == journalFile` fail-fast, avoiding stray lock files on clean empty scans, and preserving exact D-7 CRC32C/LF framing and torn-tail semantics.
3. **`G-21` (`AssessmentSnapshotRepository` Delegation to `AssessmentSnapshotStore`):**
   - Refactored `AssessmentSnapshotRepository` to delegate its in-memory storage, growth, linear lookups, and replacement directly to `AssessmentSnapshotStore`, resolving the zero-production-caller divergence without changing any public API or file schema.
   - Preserved `AssessmentHistoryStore`'s existing `FinancialAssessmentResult`-typed public API (28 passing tests in `AssessmentHistoryStoreTest`) rather than introducing an unapproved carrier/API breaking change (documented transparently in §10.3 and §10.9).
4. **Explicitly Disclosed Blocker (Not Concealed):**
   - Wiring post-scoring assessment writes (`AdvisoryFacade.requestAssessment(...)` → `AssessmentTransactionCoordinator.createAssessment(...)`) is **structurally blocked by both `G-02` and `C-4`**: `AdvisoryFacade.requestAssessment(...)` does not compute `FinancialAssessmentResult` (`G-02`, explicitly forbidden by §5.2); `PersistedAssessmentRecord` and `f3_assessments.txt` schema v1 require both non-blank `assessmentId` and non-blank `snapshotId` paired 1:1 with `f3_assessment_snapshots.txt`; `AssessmentTransactionCoordinator.createAssessment(...)` unconditionally allocates both `F3_ASSESSMENT` and `F3_SNAPSHOT` via `IdCounterManager` (`C-4`, explicitly forbidden by §5.3); and existing accepted reflection tests (`Wp0605AdvisoryFacadeTest`, `Wp0702CompositionRootTest`) pin the current `AdvisoryFacade` (2 final fields) and `Feature3CompositionRoot` (0 fields, 1 public method) contracts pending owner approval of the facade/result contract extension (`WP08-02` §4.1–§4.2).

### Verification Summary
- **Focused G-19 suite (`G19NonSnapshotPersistenceWiringTest`):** `14 run / 0 failures / 0 errors / 0 skipped` (`BUILD SUCCESS`)
- **Targeted F3 regression suite (19 test classes):** `210 run / 0 failures / 0 errors / 0 skipped` (`BUILD SUCCESS`)
- **Fresh full Maven suite (`.\mvnw.cmd clean test`):** **`697 run / 0 failures / 0 errors / 0 skipped`** (`BUILD SUCCESS`, 58 fresh TXT + 58 fresh XML Surefire reports, `+14` over the 683 baseline)

### Recommendation
**`PARTIAL`** — All independently separable non-snapshot persistence wiring (`G-19` startup WAL recovery & read-only history publication, `G-20` WAL exclusive locking, `G-21` snapshot store delegation) is complete and verified with zero regressions; full `G-19` closure remains explicitly blocked on `G-02` (FA scoring), `C-4` (shared `id_counters.txt` contract), and owner approval of the `AdvisoryFacade` / `AdvisoryResult` persistence write contract extension.

---

## 10.2 Repository Baseline (Pre-Implementation Check)

Verified before any file was created or modified:

| Attribute | Verified Value |
|---|---|
| Repository root (project directory) | `C:\Users\HP\OneDrive\Desktop\DEGREE FOLDER\WIX1002 FoP\VIVAS AND PROJECTS\SmartSttudentBudgetTracker` (`pom.xml` and `mvnw.cmd` present) |
| Active branch | `feat/f3-core-foundation` (matches expected) |
| Full HEAD commit | `87e31f089cffbfa4aea7035c52a3847f7f1f9253` (short: `87e31f0` — matches expected) |
| Tracked source/test/config modifications pre-work | `0` |
| Pre-existing accepted tracked deletions (`D`, preserved untouched) | 5 superseded WP08-01 Rev-1.2 docs under `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/`: `WP08-01_DOCUMENTATION_GAP_REGISTER.md`, `WP08-01_EXTERNAL_DEPENDENCY_AND_RISK_REGISTER.md`, `WP08-01_FEATURE_3_READINESS_ASSESSMENT_REPORT.md`, `WP08-01_REQUIREMENT_TRACEABILITY_MATRIX.md`, `WP08-01_VERIFICATION_PLAN.md` |
| Pre-existing untracked docs (`??`, preserved untouched) | 5 docs under `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/`: `G-01_FRESH_VERIFICATION_REPORT.md`, `TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md`, `WP08-01_IMPLEMENTATION_GAP_AND_DISCREPANCY_REGISTER.md` (v1.2), `WP08-01_IMPLEMENTATION_INVENTORY.md` (v0.3), `WP08-02_BACKEND_VERIFICATION_BASELINE.md` (v1.1) |
| Historical pre-G-19 test baseline (`G-01`) | `683 tests / 0 failures / 0 errors / 0 skipped` (57 TXT + 57 XML reports) |

---

## 10.3 Authoritative Scope

### Authoritative Documents Consulted (Following §3.3 Authority Hierarchy)
1. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/FEATURE_3_ARCHITECTURE.md` — v1.0 (§9 Persistence & Assessment Snapshot Design, §9.1.2 store split, §9.3 startup load/validation/fail-closed rules).
2. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP07-01_COMPOSITION_ROOT_OWNERSHIP_AND_BOOTSTRAP_DESIGN.md` — Rev 1.1 (composition root stateless contract, no counter writes in F3 composition).
3. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-01_IMPLEMENTATION_GAP_AND_DISCREPANCY_REGISTER.md` — v1.2 (authoritative finding definitions for `G-19`, `G-20`, `G-21`, `G-02`, `G-04/C-4`, `G-11`).
4. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-02_BACKEND_VERIFICATION_BASELINE.md` — v1.1 (§4.2 Package 2 G-19 scope breakdown, dependencies, open owner design decisions, test strategy).
5. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-01_IMPLEMENTATION_INVENTORY.md` — v0.3 (verified class and test baseline).
6. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/G-01_FRESH_VERIFICATION_REPORT.md` (post-`87e31f0` 683-test baseline and OneDrive `target/` lock notes).

### Mandatory G-19 Scope Extraction Table (§3.4)

| G-19 Finding / Reference | Requirement | Affected Component | Current Status (Pre-Work → Post-Work) | Required Change | Persistence Operation | Snapshot Dependency | C-4 Dependency | Existing Tests | Additional Tests Added |
|---|---|---|---|---|---|---|---|---|---|
| **G-19(a)** (`WP08-01` v1.2 §D; `WP08-02` v1.1 §4.2) | Startup WAL `recoverAndLoad()` invocation point, candidate publication into repositories, and read-only published history access (`FEATURE_3_ARCHITECTURE.md` §9.3) | `AssessmentTransactionCoordinator`, `AssessmentPersistenceStartupService` (new), `Feature3ApplicationLifecycle` | Missing → **Implemented & Verified** | Add recovery-only 3-arg coordinator ctor (no `IdCounterManager`); add startup recovery & read-only query service; wire into `Feature3ApplicationLifecycle.start(...)` between retention purge and composition | Startup read, WAL crash-recovery replay, candidate publication, read-only query | **No** (no snapshot creation or ID allocation; reads/recovers existing paired files only) | **No** (`recoverAndLoad()` never accesses `IdCounterManager` or `id_counters.txt`) | `Wp04TransactionCoordinatorTest`, `Wp04DurabilityHardeningTest`, `Wp04CorrectiveVerificationTest`, `Wp0904BApplicationLifecycleTest` | `G19NonSnapshotPersistenceWiringTest` (11 lifecycle/recovery/C-4 tests) |
| **G-19(b)** (`WP08-01` v1.2 §D; `WP08-02` v1.1 §4.2) | Post-scoring assessment persistence write path through `AdvisoryFacade` / composition root into `AssessmentTransactionCoordinator.createAssessment(...)` | `AdvisoryFacade`, `Feature3CompositionRoot`, `AdvisoryResult`, `AssessmentTransactionCoordinator` | Missing → **BLOCKED BY G-02 & C-4** | Requires `FinancialAssessmentResult` production (`G-02`), `F3_ASSESSMENT` + `F3_SNAPSHOT` ID allocation (`C-4`), and owner approval to extend reflection-pinned `AdvisoryFacade` / `Feature3CompositionRoot` / `AdvisoryResult` contracts | Write (assessment + paired snapshot) | **Yes** (`f3_assessments.txt` v1 requires paired `snapshotId` and 1:1 `f3_assessment_snapshots.txt` row) | **Yes** (`createAssessment` calls `idManager.nextId("F3_ASSESSMENT")` and `nextId("F3_SNAPSHOT")`) | `Wp0605AdvisoryFacadeTest`, `Wp0702CompositionRootTest`, `Wp04TransactionCoordinatorTest` | Recovery-only coordinator fail-closed guard verified in `G19NonSnapshotPersistenceWiringTest` |
| **G-19(c)** (`WP08-02` v1.1 §4.2) | Snapshot capture trigger post-scoring & snapshot status-update wiring | `AssessmentTransactionCoordinator`, `AssessmentSnapshotRepository`, `AdvisoryFacade` | Missing → **EXCLUDED / BLOCKED BY C-4 & G-02** | Deferred until `C-4` and `G-02` resolve per §5.2 and §5.3 | Write / Update (snapshot) | **Yes** | **Yes** | `Wp04TransactionCoordinatorTest`, `Wp04DurabilityHardeningTest` | None (excluded by §5.2 / §5.3) |
| **G-20** (`WP08-01` v1.2 §D L118 — assigned to G-19) | Resolve unused `lockFile` in `WriteAheadJournal` | `WriteAheadJournal` | Technical debt → **Implemented & Verified** | Enforce dual-layer exclusive lock (`JVM_MONITOR` + OS `FileLock` on `lockFile`) across `append`, `force`, `scan`; reject `lockFile == journalFile` | WAL append / force / scan locking | **No** | **No** | `Wp04WriteAheadJournalTest` | `G19NonSnapshotPersistenceWiringTest.writeAheadJournalEnforcesExclusiveLockFileAndSerializesConcurrentAccess` |
| **G-21(a)** (`WP08-01` v1.2 §D L120 — assigned to G-19) | Resolve `AssessmentSnapshotRepository` / `AssessmentSnapshotStore` duplicate array divergence (0 production callers on store) | `AssessmentSnapshotRepository`, `AssessmentSnapshotStore` | Technical debt → **Implemented & Verified** | Replace internal `AssessmentSnapshot[]` + `snapshotCount` + `grow()` in `AssessmentSnapshotRepository` with delegated `AssessmentSnapshotStore` | In-memory snapshot register backing TXT repo | **No** (internal storage refactor only; zero snapshot capture or schema change) | **No** | `Wp04StoresAndRepositoriesTest` | `G19NonSnapshotPersistenceWiringTest.assessmentSnapshotRepositoryDelegatesStorageToAssessmentSnapshotStore` |
| **G-21(b)** (`WP08-01` v1.2 §D L120) | `AssessmentHistoryRepository` (`PersistedAssessmentRecord[]`) vs `AssessmentHistoryStore` (`FinancialAssessmentResult[]`) divergence | `AssessmentHistoryRepository`, `AssessmentHistoryStore` | Divergent carriers → **Preserved / Deferred** | Preserved intentionally: `AssessmentHistoryStore` stores domain `FinancialAssessmentResult` (no IDs, append-only, 28 tests in `AssessmentHistoryStoreTest`), whereas `AssessmentHistoryRepository` stores ID-paired `PersistedAssessmentRecord` (D-3). Unifying requires an owner API/retirement decision (§7.1, §11 Stop Condition 8) | In-memory register | **No** | **No** | `AssessmentHistoryStoreTest` (28), `Wp04StoresAndRepositoriesTest` | Regression-verified unchanged |
| **WP09 AI Persistence** (baseline context, not a G-19 gap) | `ConversationHistoryStore` append/purge, `RejectedRequestLogger` append/purge, `RetentionPurgeService` startup wiring | `AdvisoryGuidanceService`, `RetentionPurgeService`, `Feature3ApplicationLifecycle` | **Already Implemented & Verified** | None (note: conversation history read API is separate finding `G-11`, outside G-19) | Append / startup purge | **No** | **No** | `Wp0903*Test`, `Wp0904*Test` | Regression-verified unchanged |

---

## 10.4 Implementation Inventory

| File Path | Change Type | Reason | Related Requirement | Behaviour Implemented | Verified By |
|---|---|---|---|---|---|
| `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/wal/WriteAheadJournal.java` | **Modified** | `lockFile` was validated in constructor and ignored | `G-20` (bundled in `G-19`) | Implemented dual-layer locking (`JVM_MONITOR` + OS `FileChannel.lock()` on `lockFile`) across `append(...)`, `force()`, and `scan()`. Rejected `lockFile == journalFile` fail-fast; single-channel write+`force(true)` under lock in `append(...)`; zero stray lock-file creation on clean missing-journal `scan()`; fail-closed `IOException` if `journalFile` is not a regular file; synchronized `isDegraded()` / `getDegradedReason()`; added `getLockFile()`. | `Wp04WriteAheadJournalTest` (14), `G19NonSnapshotPersistenceWiringTest` (locking & recovery tests) |
| `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/repository/AssessmentSnapshotRepository.java` | **Modified** | Eliminated duplicate in-memory array logic and gave `AssessmentSnapshotStore` its production caller | `G-21` (bundled in `G-19`) | Replaced private `AssessmentSnapshot[]` / `snapshotCount` / `grow()` / search loops with internal `AssessmentSnapshotStore` delegation. Preserved exact public API, duplicate-ID guard on `append(...)`, exact `replace(...)` semantics, and atomic validated candidate replacement in `publish(...)` (rejects null elements and duplicate IDs without mutating prior state). | `Wp04StoresAndRepositoriesTest` (11), `Wp04TransactionCoordinatorTest` (11), `Wp04DurabilityHardeningTest` (15), `Wp04CorrectiveVerificationTest` (10), `G19NonSnapshotPersistenceWiringTest` |
| `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/repository/AssessmentTransactionCoordinator.java` | **Modified** | Enable WAL startup `recoverAndLoad()` without requiring `IdCounterManager` (`C-4` boundary) | `G-19` (`WP08-02` §4.2, §5.3 C-4 boundary) | Added additive 3-arg constructor `(AssessmentHistoryRepository, AssessmentSnapshotRepository, WriteAheadJournal)` setting `idManager = null`; preserved existing 4-arg constructor unchanged; guarded `createAssessment(...)` to fail closed with `IllegalStateException` before touching disk when `idManager == null`. | `Wp04TransactionCoordinatorTest` (11), `G19NonSnapshotPersistenceWiringTest` |
| `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/AssessmentPersistenceStartupService.java` | **New** | Application-layer coordinator for non-snapshot startup WAL recovery, candidate publication, and read-only published assessment history queries | `G-19` (`WP08-02` §4.2, Architecture §9.3) | Composes `AssessmentHistoryRepository`, `AssessmentSnapshotRepository`, `WriteAheadJournal`, and recovery-only 3-arg `AssessmentTransactionCoordinator` (zero `IdCounterManager`). Handles clean first-time empty startup (`EMPTY_INITIAL_STATE`, 0 files created), normal/replayed recovery (`RECOVERED`), disclosed torn-tail degraded mode (`DEGRADED_READ_ONLY`), fail-closed translation of `IOException`/`PersistenceFormatException`/`IllegalStateException` to `StateIntegrityException`, atomic publication to both repositories, and read-only `getPublishedAssessments()` / `findPublishedAssessmentById(...)` / `getPublishedAssessmentCount()`. Zero JCF, zero background threads. | `G19NonSnapshotPersistenceWiringTest` (14) |
| `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/Feature3ApplicationLifecycle.java` | **Modified** | Wire non-snapshot WAL startup recovery & read-only history retrieval into the Feature 3 startup lifecycle | `G-19` (`WP08-02` §4.2) | Wired `AssessmentPersistenceStartupService` into all public constructors (0-arg, 2-arg, and additive 3-arg injected ctor), while keeping legacy package-private 3-arg test constructor isolated (`persistenceStartupService = null`) and adding a 4-arg package-private ctor. Executes `recoverAndPublishOnStartup()` synchronously after retention purge and strictly before `Feature3CompositionRoot.createFacade(...)`, outside `stateLock`, with `FAILED` precedence over concurrent `shutdown()`. Preserved `StartupResult` unchanged; added lifecycle-guarded `getLastPersistenceRecoveryOutcome()`, `getPublishedAssessments()`, and `findPublishedAssessmentById(String)`. Zero JCF, zero generics (`<` absent outside comments). | `Wp0904BApplicationLifecycleTest` (24), `G19NonSnapshotPersistenceWiringTest` (14) |
| `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/G19NonSnapshotPersistenceWiringTest.java` | **New** | Focused end-to-end verification of non-snapshot G-19 startup persistence wiring, G-20 WAL locking, and G-21 snapshot store delegation | `G-19`, `G-20`, `G-21` (§8.1) | 14 focused tests covering clean startup, exact data reconstruction, startup ordering, WAL crash-recovery replay (creation + status update), torn-tail degraded preservation, partial-missing/corrupt/unsupported-schema/cross-file/I/O fail-closed behaviour, concurrent shutdown vs failure precedence, C-4 boundary enforcement, G-20 dual locking, G-21 store delegation, and structural compliance. | Executed in focused, regression, and full clean suites |

---

## 10.5 Persistence Workflow Verification

### Workflow 1 — Non-Snapshot Startup WAL Recovery & Read-Only Assessment History Retrieval (`G-19`)
- **Entry Point:** `Feature3ApplicationLifecycle.start(F1AdapterServices, F2ReadAdapter)` → `Feature3ApplicationLifecycle.getPublishedAssessments()` / `findPublishedAssessmentById(String)` / `getLastPersistenceRecoveryOutcome()`.
- **Service / Component Flow:** `Feature3ApplicationLifecycle` → `RetentionPurgeService.runStartupPurge()` → `AssessmentPersistenceStartupService.recoverAndPublishOnStartup()` → `AssessmentTransactionCoordinator.recoverAndLoad()` → `WriteAheadJournal.scan()` (+ idempotent WAL replay when committed-incomplete) → `AssessmentHistoryRepository.loadCandidates()` & `AssessmentSnapshotRepository.loadCandidates()` → cross-file 1:1 consistency check → `snapshotRepository.publish(...)` & `historyRepository.publish(...)` → `Feature3CompositionRoot.createFacade(...)` → `LifecycleState.RUNNING`.
- **Persistence Components:** `AssessmentTransactionCoordinator` (3-arg recovery-only), `WriteAheadJournal` (dual-locked), `AssessmentHistoryRepository`, `AssessmentSnapshotRepository` (backed by `AssessmentSnapshotStore`).
- **Files / Schemas Involved (all preserved unchanged):**
  - `data/f3_assessments.txt` — `#F3_ASSESSMENTS|schemaVersion=1` (UTF-8, pipe-delimited, `\N` null token, D-4 nested grammar)
  - `data/f3_assessment_snapshots.txt` — `#F3_ASSESSMENT_SNAPSHOTS|schemaVersion=1` (UTF-8, pipe-delimited, `\N` null token, D-4 nested grammar)
  - `data/f3_assessment_journal.txt` + `data/f3_assessment_journal.txt.lock` — `F3WAL|1|sequence|transactionID|recordType|payloadByteLength|CRC32C|payload` (LF-terminated)
  - `data/id_counters.txt` — **NEVER created, read, or written** by this workflow.
- **Error-Handling Behaviour:**
  - All 3 files absent → `EMPTY_INITIAL_STATE` (0 files created, empty published arrays).
  - Torn tail in WAL → preserved verbatim on disk; valid prefix loaded & published read-only with `DEGRADED_READ_ONLY` + non-blank `degradedReason`.
  - Partial missing files, invalid header, unsupported schema version, malformed record, cross-file mismatch, mid-file WAL corruption, or I/O/directory collision → throws `StateIntegrityException` preserving original cause and leaving original files untouched; lifecycle transitions to terminal `FAILED` (taking precedence over concurrent `shutdown()`), never composes or publishes `AdvisoryFacade` or partial records.
  - Pre-start / initializing / failed / post-shutdown history queries → fail closed with `IllegalStateException`.
- **Test Coverage:** `G19NonSnapshotPersistenceWiringTest` (tests 1–11, 14) + `Wp0904BApplicationLifecycleTest` (24 regression tests).

### Workflow 2 — Write-Ahead Journal Dual-Layer Exclusive Locking (`G-20`)
- **Entry Point:** `WriteAheadJournal.append(...)`, `WriteAheadJournal.force()`, `WriteAheadJournal.scan()`.
- **Component Flow:** `synchronized (JVM_MONITOR)` → parent directory creation → `FileChannel.open(lockFile, CREATE, WRITE)` + `lockChannel.lock()` → single-channel `FileChannel` append + `channel.force(true)` (or validated full read on `scan()`).
- **Files / Schema:** `f3_assessment_journal.txt` + `f3_assessment_journal.txt.lock` (D-7 `F3WAL|1|...` preserved verbatim).
- **Error-Handling Behaviour:** Null or identical `journalFile`/`lockFile` rejected fail-fast (`IllegalArgumentException`); lock/write `IOException` on `append(...)` throws `IllegalStateException` with 0 bytes written; degraded journal rejects appends (`IllegalStateException`); non-regular journal path throws `IOException` on `scan()`; clean non-existent journal returns empty `JournalScan` without creating `.lock`.
- **Test Coverage:** `G19NonSnapshotPersistenceWiringTest.writeAheadJournalEnforcesExclusiveLockFileAndSerializesConcurrentAccess` + `Wp04WriteAheadJournalTest` (14 regression tests).

### Workflow 3 — Snapshot Repository Store Delegation (`G-21`)
- **Entry Point:** `AssessmentSnapshotRepository` (`append`, `replace`, `findBySnapshotId`, `indexOfSnapshotId`, `getAll`, `getSnapshotCount`, `publish`, `persistAll`, `loadCandidates`, `persistCandidateArray`, `replaceRecordLineInPlace`).
- **Component Flow:** `AssessmentSnapshotRepository` → `AssessmentSnapshotStore` (plain `AssessmentSnapshot[]` + `int count` with `System.arraycopy` growth).
- **Files / Schema:** `f3_assessment_snapshots.txt` (`#F3_ASSESSMENT_SNAPSHOTS|schemaVersion=1` preserved verbatim).
- **Error-Handling Behaviour:** Null/duplicate `SnapshotID` rejected (`IllegalArgumentException`); invalid index / mismatched replacement `SnapshotID` rejected (`IndexOutOfBoundsException` / `IllegalArgumentException`); invalid candidate arrays in `publish(...)` leave prior published store intact.
- **Test Coverage:** `G19NonSnapshotPersistenceWiringTest.assessmentSnapshotRepositoryDelegatesStorageToAssessmentSnapshotStore` + `Wp04StoresAndRepositoriesTest` (11), `Wp04TransactionCoordinatorTest` (11), `Wp04DurabilityHardeningTest` (15), `Wp04CorrectiveVerificationTest` (10).

---

## 10.6 Test Evidence

### 1. Focused G-19 Tests
- **Command:** `.\mvnw.cmd test "-Dtest=G19NonSnapshotPersistenceWiringTest" "-Daether.syncContext.named.factory=noop"`
- **Completed:** `2026-12-08T06:13:46+08:00` (Total time: `8.760 s`)
- **Exit code:** `0`
- **Result:** `Tests run: 14, Failures: 0, Errors: 0, Skipped: 0` — **`BUILD SUCCESS`**

### 2. Targeted Feature 3 Regression Tests
- **Command:** `.\mvnw.cmd test "-Dtest=Wp04*Test,AssessmentHistoryStoreTest,Wp0605AdvisoryFacadeTest,Wp0902CompositionRootTest,Wp0703CompositionVerificationTest,Wp0903*Test,Wp0904*Test" "-Daether.syncContext.named.factory=noop"`
- **Attempt 1 (sandboxed, 06:13:55–06:15:18):** `202/202` non-socket tests passed; `8` loopback `HttpServer` tests (`Wp0903AdvisoryGuidanceIntegrationTest` [4], `Wp0904BApplicationLifecycleTest:755` [1], `Wp0904AAiLogFileLockTest` [3]) failed with sandbox `SocketException: Permission denied: connect`.
- **Attempt 2 (unsandboxed for loopback sockets, finished `2026-12-08T06:16:32+08:00`, Total time: `52.872 s`):**
  - **Exit code:** `0`
  - **Result:** `Tests run: 210, Failures: 0, Errors: 0, Skipped: 0` across all 19 targeted test classes — **`BUILD SUCCESS`**
  - Verified zero regressions across WP04 durability/coordinator/WAL/store/ID tests, `AssessmentHistoryStoreTest` (28), `Wp0605AdvisoryFacadeTest` (13, including reflection check), `Wp0902CompositionRootTest` (16, including reflection check), `Wp0703CompositionVerificationTest` (3), `Wp0903*Test` (33), `Wp0904AAiLogFileLockTest` (9), and `Wp0904BApplicationLifecycleTest` (24, including zero-JCF and zero-generics checks).

### 3. Full Fresh Maven Test Suite (`.\mvnw.cmd clean test`)

#### Build Environment Interference Disclosure (§8.4)
| Attempt | Timestamp (+08:00) | Outcome | Cause & §8.4 Handling |
|---|---|---|---|
| 1 | 06:16:55 → 06:17:09 | `BUILD FAILURE` (exit 1) | `maven-clean-plugin:3.5.0:clean` failed to delete `target\classes\com\errorocc8\smartsttudentbudgettracker\advisor\ai` (transient Windows/OneDrive directory lock, identical to `G-01_FRESH_VERIFICATION_REPORT.md` §2). |
| 2 | 06:17:25 → 06:17:41 | `BUILD FAILURE` (exit 1) | Same transient lock on `target\classes\...\advisor\ai`. Verified Git-ignored status via `git check-ignore -v target` → `.gitignore:170:/SmartSttudentBudgetTracker/target/`. Removed ONLY the Git-ignored `target/` build directory (`Remove-Item -LiteralPath "target" -Recurse -Force`); zero source/test/user files touched. |
| 3 | 06:18:23 → 06:19:19 | **`BUILD SUCCESS` (exit 0)** | Clean full compile (`178` main + `59` test sources) and full Surefire execution: **`697 / 0 / 0 / 0`**. |

#### Final Full-Suite Metrics
| Attribute | Verified Value |
|---|---|
| Exact command | `.\mvnw.cmd clean test` |
| Start timestamp | `2026-12-08T06:18:23+08:00` (55.653 s elapsed) |
| Completion timestamp | `2026-12-08T06:19:19+08:00` |
| Maven exit code | **`0`** |
| Total tests run | **`697`** |
| Failures | **`0`** |
| Errors | **`0`** |
| Skipped | **`0`** |
| Final Maven build status | **`BUILD SUCCESS`** |

### 4. Test Count Comparison vs 683 Baseline
| Metric | Pre-G-19 Baseline (`G-01`) | Post-G-19 Full Run | Delta & Exact Explanation |
|---|---|---|---|
| Live test classes | 57 (+ `Wp04Fixtures` helper) | 58 (+ `Wp04Fixtures` helper) | **`+1` test class:** `G19NonSnapshotPersistenceWiringTest` |
| Total `@Test` executed | 683 | 697 | **`+14` tests:** all 14 new focused tests in `G19NonSnapshotPersistenceWiringTest`; zero existing tests modified, removed, weakened, or skipped |
| Failures / Errors / Skipped | 0 / 0 / 0 | 0 / 0 / 0 | Unchanged (all clean) |

### 5. Fresh Surefire Report Inventory
| Check | Verified Value |
|---|---|
| Fresh `.txt` reports in `target/surefire-reports/` | **58** (exact 1:1 with 58 live test classes) |
| Fresh `.xml` reports in `target/surefire-reports/` | **58** (exact 1:1 with 58 live test classes) |
| Report write timestamps | `2026-12-08T06:18:34+08:00` to `2026-12-08T06:19:19+08:00` (all fresh from Attempt 3) |
| Stale orphan XMLs | **0** |
| Workspace `data/` directory items after full suite | **0** (zero stray runtime files created) |

---

## 10.7 C-4 and Other Dependencies

1. **Snapshot Operations Excluded:** No snapshot ID allocation, snapshot capture trigger, or snapshot status-update facade exposure was implemented (§5.2, §5.3). Existing WP04 snapshot repository/coordinator durability code was preserved intact; `AssessmentSnapshotRepository` received only internal storage delegation to `AssessmentSnapshotStore` (`G-21`).
2. **C-4 Untouched:** `IdCounterManager.java` was NOT modified; `data/id_counters.txt` was NOT created, modified, or read during production startup recovery; no alternative ID generator or UUID workaround was introduced for assessment/snapshot writes (§5.3).
3. **Remaining Blocked Operations in G-19:**
   - **Post-scoring assessment write wiring (`AdvisoryFacade.requestAssessment(...)` → `AssessmentTransactionCoordinator.createAssessment(...)`):** **BLOCKED BY `G-02` + `C-4` + Owner API Contract Decision:**
     - `G-02` (FA scoring engine) must first produce `FinancialAssessmentResult` (explicitly forbidden in this task per §5.2).
     - `C-4` (shared `data/id_counters.txt` contract, `G-04` — Khairul/Amzar/Fawwaz) must resolve before allocating `F3_ASSESSMENT` and `F3_SNAPSHOT` IDs inside `createAssessment(...)` (explicitly forbidden per §5.3).
     - `f3_assessments.txt` schema v1 and `PersistedAssessmentRecord` enforce 1:1 pairing with `snapshotId` and `f3_assessment_snapshots.txt`; bypassing that pairing would violate §7.2 (no unapproved schema change).
     - Extending `AdvisoryFacade` (reflection-pinned to 2 final fields in `Wp0605AdvisoryFacadeTest`) or `Feature3CompositionRoot` (reflection-pinned to 0 fields and 1 public method `createFacade` in `Wp0702CompositionRootTest`) requires explicit owner contract approval (`WP08-02` §4.1–§4.2, §11 Stop Condition 8).
4. **External Cross-Feature Dependencies (Unchanged):** `G-05 / C-2` (production `F1ReadAdapter`, Fawwaz/Amzar), `G-06 / C-3` (`DefaultF2ReadAdapter` confirmation + C1 fix, Fawwaz), `G-04 / C-4` (shared counter contract, Khairul/Amzar/Fawwaz).

---

## 10.8 Final Repository State

| Attribute | Verified Value |
|---|---|
| Final branch | `feat/f3-core-foundation` (unchanged) |
| Final HEAD | `87e31f089cffbfa4aea7035c52a3847f7f1f9253` (`87e31f0` — unchanged) |
| Modified tracked source files (4) | `Feature3ApplicationLifecycle.java`, `AssessmentSnapshotRepository.java`, `AssessmentTransactionCoordinator.java`, `WriteAheadJournal.java` |
| New production files (1) | `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/AssessmentPersistenceStartupService.java` |
| New test files (1) | `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/G19NonSnapshotPersistenceWiringTest.java` |
| New deliverable report (1) | `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/G-19_IMPLEMENTATION_REPORT.md` |
| Unrelated source/config changes (`pom.xml`, F1, F2, GUI, existing tests) | **0** |
| Pre-existing working-tree changes preserved | **All preserved untouched:** 5 accepted tracked deletions (`WP08-01_*.md`) + 5 pre-existing untracked docs (`G-01_FRESH_VERIFICATION_REPORT.md`, `TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md`, `WP08-01_IMPLEMENTATION_GAP_AND_DISCREPANCY_REGISTER.md`, `WP08-01_IMPLEMENTATION_INVENTORY.md`, `WP08-02_BACKEND_VERIFICATION_BASELINE.md`) |
| `git diff --check -- .` result | **Exit code `0`** (zero whitespace errors or conflict markers) |
| Git write operations performed | **NONE** (no `add`, `commit`, `push`, `merge`, `rebase`, `reset`, `restore`, `stash`, `checkout`, `clean`, or branch switch) |

---

## 10.9 Limitations and Outstanding Work

### 1. Completed (This Task — Verified)
- **`G-19` non-snapshot startup WAL recovery & publication wiring:** `AssessmentTransactionCoordinator` recovery-only 3-arg ctor, `AssessmentPersistenceStartupService`, and `Feature3ApplicationLifecycle` startup recovery + lifecycle-guarded read-only assessment history retrieval.
- **`G-20`:** Dual-layer exclusive file locking (`JVM_MONITOR` + OS `FileLock` on `lockFile`) in `WriteAheadJournal`.
- **`G-21` (snapshot store half):** `AssessmentSnapshotRepository` delegation to `AssessmentSnapshotStore`.
- **14 new focused automated tests** in `G19NonSnapshotPersistenceWiringTest` + full `697/0/0/0` clean verification.

### 2. Already Implemented and Verified (Prior Checkpoints, Regression-Verified Here)
- WP04 isolated durability, WAL CRC32C/LF framing, crash replay, cross-file verification, and atomic snapshot replacement (`Wp04*Test`).
- WP09 AI persistence wiring (`ConversationHistoryStore`, `RejectedRequestLogger`, `RetentionPurgeService`, `Feature3ApplicationLifecycle` retention startup & graceful shutdown).

### 3. Partially Implemented
- **`G-19` overall:** Startup recovery/read wiring is complete and wired into `Feature3ApplicationLifecycle`; post-scoring assessment write persistence through `AdvisoryFacade` remains blocked by `G-02` + `C-4`.
- **`G-21` overall:** `AssessmentSnapshotRepository` now delegates to `AssessmentSnapshotStore`; `AssessmentHistoryStore` (`FinancialAssessmentResult`) vs `AssessmentHistoryRepository` (`PersistedAssessmentRecord`) carrier distinction is intentionally preserved pending owner decision on whether `AssessmentHistoryStore` remains a domain-level register or is retired after `G-02`.

### 4. Blocked
- **Post-scoring `AdvisoryFacade.requestAssessment(...)` → `AssessmentTransactionCoordinator.createAssessment(...)` persistence write path:** Blocked by `G-02` (no `FinancialAssessmentResult` scoring engine), `C-4` (`id_counters.txt` shared contract), `f3_assessments.txt` v1 mandatory `snapshotId` pairing, and reflection-pinned `AdvisoryFacade` / `Feature3CompositionRoot` contracts.
- **Snapshot capture & `updateSnapshotSourceStatus(...)` application wiring:** Blocked by `C-4` and `G-02`.

### 5. Deferred
- `G-22` (snapshot `revisionId` persistence — approved D-2 deferral).
- `G-03b / I-1` (`main()` PSVM bootstrap and JVM shutdown hooks — deferred to Milestone 2).
- `G-16` (GUI shell, GUI-to-`AdvisoryFacade` wiring, GUI lifecycle — deferred to Milestone 2).
- `G-26` (runtime `data/` file evidence — arrives with I-1).

### 6. Outside Scope (Untouched)
- `G-02` (FA scoring/FHS), `G-03` (Financial Insights), `G-15` (FAP/PM/GM), `G-11` (`ConversationHistoryStore` transcript read/query API), `C-4` / `G-04` (`id_counters.txt`), Feature 1/2 business logic, GUI code, unrelated AI integration.
- **Pre-existing WP04 observation (untouched, reported for awareness only):** In `AssessmentHistoryRepository.decodeIndicator(...)` (lines 378–387), `CALIBRATED` indicators with `score == null` encode `exclusionReason` into field 4 (`encodeIndicator`, lines 268–272), while `decodeIndicator` currently calls `decodeBigDecimal(f[4], ...)` unconditionally for `CALIBRATED` rows. Not triggered by current fixtures and not altered here to avoid unapproved WP04 codec/repository scope expansion; flag for review when `G-02` produces unscored `CALIBRATED` indicators.

---

## 10.10 Recommendation

**Recommendation: `PARTIAL`**

### Acceptance Criteria Review (§12)
- [x] Exact G-19 scope mapped to authoritative documents (§10.3 Scope Extraction Table).
- [x] All independently separable non-snapshot persistence wiring (`G-19` startup WAL recovery & read-only history wiring, `G-20` WAL exclusive locking, `G-21` snapshot store delegation) implemented and verified.
- [ ] Full end-to-end post-scoring assessment write wiring through `AdvisoryFacade` — **explicitly `BLOCKED` by `G-02` + `C-4` + facade/result contract approval** (transparently disclosed, not concealed).
- [x] Approved schemas and contracts preserved unchanged.
- [x] F1/F2 ownership boundaries remain intact.
- [x] C-4 and snapshot operations remain untouched.
- [x] Focused G-19 tests pass (`14/0/0/0`).
- [x] Targeted regression tests pass (`210/0/0/0`).
- [x] Full fresh Maven test suite passes (`697/0/0/0`, 58 TXT + 58 XML reports).
- [x] Test count delta (`683 → 697`, `+14`) fully explained.
- [x] No unrelated production changes introduced.
- [x] All existing user working-tree changes preserved untouched.
- [x] Zero Git write operations performed.
- [x] Implementation report is complete and evidence-backed.

**Non-Self-Closure Statement:** G-19 is **not** declared closed by this agent. This report and the verified working-tree implementation are submitted to **Khairul** for independent review, acceptance of the completed non-snapshot wiring slice (`G-19` startup recovery + `G-20` + `G-21`), and sequencing of the remaining `G-02` / `C-4` / facade-contract write wiring.
