# G-19 / G-20 — WAL Locking Verification Closeout Report (`WP08-02-G19-VC01` & `WP08-02-G19-VC01-R1`)

**Project:** Smart Student Budget Tracker (SSBT) — WIX1002 Fundamentals of Programming  
**Work Package:** WP08-02 — Final Testing & Verification  
**Work Orders:** `WP08-02-G19-VC01` (Initial Closeout) & `WP08-02-G19-VC01-R1` (Cross-JVM Direct Lock-State Evidence Strengthening & Report Clarification)  
**Repository Branch:** `feat/f3-core-foundation`  
**Verified HEAD Commit:** `87e31f089cffbfa4aea7035c52a3847f7f1f9253` (`87e31f0`)  
**Execution Agent:** Gemini Neon (Antigravity)  
**Implementation & Acceptance Owner:** Khairul  
**Revision:** `R1` (2026-12-08 — preserves all `VC01` historical execution results verbatim while adding direct cross-JVM OS `tryLock()` / kernel-lock-entry evidence, updated `707/0/0/0` counts, corrected `target/` Git-status wording, and explicit implementation-vs-verification completion separation)  
**Status:** SUBMITTED FOR KHAIRUL'S INDEPENDENT REVIEW — NOT SELF-ACCEPTED  

---

## 1. Executive Summary

This report records the narrowly scoped verification closeout (`WP08-02-G19-VC01`) and its strengthening revision (`WP08-02-G19-VC01-R1`) for the **G-20 Write-Ahead Journal (`WriteAheadJournal`) dual-layer locking** implementation introduced in the uncommitted G-19 working tree.

1. **Implementation Completion vs. Verification Completion (Explicit Distinction):**
   - **Implementation completion** establishes that production code exists and conforms structurally to the approved design contract in `src/main/java`.
   - **Verification completion** independently establishes—through executed, deterministic automated evidence—that the runtime behaviour holds across all required concurrency, durability, failure, and process boundaries. Implementation completion never implies verification completion.
   - For **`G-20`**, *implementation* was completed during G-19 (`WriteAheadJournal.java`), while *verification* was only partial at G-19 (same-JVM multi-thread only) and only timing-inferred for cross-JVM blocking in `VC01` initial; with the `VC01-R1` direct separate-JVM OS `FileChannel.tryLock()` probes and deterministic kernel-lock-entry hooks, **both implementation and verification of `G-20` (within its single-operation WAL lock scope) are now complete and evidenced**.
2. **Source Audit Findings (`WriteAheadJournal.java`):** Direct line-by-line inspection confirmed that `WriteAheadJournal.java` enforces two-layer exclusive serialization (`private static final Object JVM_MONITOR` + OS-level `FileChannel.lock()` on `lockFile`) across the full critical sections of `append(...)` (including `journalChannel.force(true)` prior to channel and lock closure), standalone `force()`, and `scan()`, with deterministic `try-with-resources` lock release on normal and exceptional exits. **Zero production code changes were made in either `VC01` or `VC01-R1`.**
3. **Verification Gap Closed (`VC01` + `VC01-R1` in `G20WriteAheadJournalLockingTest.java`):**
   - All **7 initial `VC01` tests** and every assertion in them are preserved verbatim.
   - **`VC01-R1` added 3 direct OS lock-state probe tests** (10 tests total in `G20WriteAheadJournalLockingTest`) using a separate child JVM running non-blocking `FileChannel.tryLock()` (`MODE_PROBE_TRY_LOCK`, never catching or masking same-JVM `OverlappingFileLockException`) combined with deterministic `ObservingFileChannel.lock(...)` kernel-entry/acquisition markers (`beforeLock()` / `afterLock()`). This directly proves at the OS kernel level—without relying on a 350 ms negative completion wait—that another process cannot acquire `f3_assessment_journal.txt.lock` while Process A holds it (during `append`, during `append`'s `force(true)` step, during standalone `force()`, during `scan()`, and during external recovery hold), that Process B deterministically reaches `FileChannel.lock(...)` and blocks there, and that the lock immediately becomes acquirable (`tryLock()` returns a valid exclusive `FileLock`) after release.
4. **Execution Evidence Summary (Historical Preserved + Fresh `R1`):**
   - *Previous Execution Evidence (`VC01` initial, preserved):* Focused G-20 `21/0/0/0` (`06:42:42+08:00`); G-19/WP04 regression `124/0/0/0` (`06:44:13+08:00`); Full `.\mvnw.cmd clean test` `704/0/0/0` (`06:46:31+08:00`, 59 TXT + 59 XML).
   - *Current Fresh Execution Evidence (`VC01-R1`):*
     - **Focused G-20 suite (`G20WriteAheadJournalLockingTest,Wp04WriteAheadJournalTest`):** `24 run / 0 failures / 0 errors / 0 skipped` (`BUILD SUCCESS`, `06:55:08+08:00`).
     - **G-19 & WP04 persistence regression suite (9 classes):** `124 run / 0 failures / 0 errors / 0 skipped` (`BUILD SUCCESS`, `06:56:19+08:00`).
     - **Full fresh Maven suite (`.\mvnw.cmd clean test`):** **`707 run / 0 failures / 0 errors / 0 skipped`** (`BUILD SUCCESS`, `06:58:25+08:00`, 59 fresh TXT + 59 fresh XML Surefire reports; `683` `G-01` baseline + `14` `G-19` + `7` `VC01` + `3` `VC01-R1` = `707`).
5. **Status Summary:**
   - **`WP08-02-G19-VC01` / `R1` (`G-20` WAL Locking Verification Closeout):** Recommended **`COMPLETE`** (`VC01`–`VC11` all satisfied with direct OS lock-state proof).
   - **Overall `G-19` (Assessment Persistence Wiring):** Remains **`PARTIAL`** (`G-19(a)` startup WAL recovery & read-only history publication implemented and verified; `G-19(b)` post-scoring `AdvisoryFacade` assessment write integration and `G-19(c)` snapshot capture/status integration remain unimplemented and blocked on `G-02`, `C-4`, and owner contract approval).
   - **Overall `G-21` (Store/Repository Divergence):** Remains **`PARTIAL`** (`G-21(a)` `AssessmentSnapshotRepository` → `AssessmentSnapshotStore` delegation implemented and regression-verified; `G-21(b)` `AssessmentHistoryStore` vs `AssessmentHistoryRepository` carrier distinction preserved/deferred pending owner decision).

---

## 2. Pre-Work Repository State & Corrected `target/` Git-Status Wording

Verified prior to `VC01` and re-verified prior to `VC01-R1`:

| Check | Verified Value |
|---|---|
| Project root | `C:\Users\HP\OneDrive\Desktop\DEGREE FOLDER\WIX1002 FoP\VIVAS AND PROJECTS\SmartSttudentBudgetTracker` (`pom.xml` and `mvnw.cmd` confirmed present) |
| Active branch | `feat/f3-core-foundation` (matches required branch) |
| Full HEAD commit | `87e31f089cffbfa4aea7035c52a3847f7f1f9253` (short: `87e31f0`) |
| Pre-existing tracked deletions (`D`, 5 files — preserved) | `WP08-01_DOCUMENTATION_GAP_REGISTER.md`, `WP08-01_EXTERNAL_DEPENDENCY_AND_RISK_REGISTER.md`, `WP08-01_FEATURE_3_READINESS_ASSESSMENT_REPORT.md`, `WP08-01_REQUIREMENT_TRACEABILITY_MATRIX.md`, `WP08-01_VERIFICATION_PLAN.md` under `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/` |
| Pre-existing tracked modifications (`M`, 4 G-19 files — preserved) | `Feature3ApplicationLifecycle.java`, `AssessmentSnapshotRepository.java`, `AssessmentTransactionCoordinator.java`, `WriteAheadJournal.java` |
| Authentic untracked files (`??` prior to `VC01`, preserved) | 6 technical-design docs (`G-01_FRESH_VERIFICATION_REPORT.md`, `G-19_IMPLEMENTATION_REPORT.md`, `TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md`, `WP08-01_IMPLEMENTATION_GAP_AND_DISCREPANCY_REGISTER.md` v1.2, `WP08-01_IMPLEMENTATION_INVENTORY.md` v0.3, `WP08-02_BACKEND_VERIFICATION_BASELINE.md` v1.1), `AssessmentPersistenceStartupService.java`, and `G19NonSnapshotPersistenceWiringTest.java` |
| **Git-ignored directories (`target/`, `.agents/`) — Clarification (`R1`)** | **`target/` is Git-ignored** by `.gitignore:170:/SmartSttudentBudgetTracker/target/` (and `.agents/` is likewise Git-ignored by the root `.gitignore`) and **does NOT appear as an untracked (`??`) entry in authentic `git status --short -- .`**. *(Historical note preserved: in the initial `VC01` draft, `target/` and `.agents/` were listed under `??` only because that read-only `git status` ran inside a subdirectory sandbox that lacked read permission on `../.gitignore`, emitting `warning: unable to access '.gitignore': Permission denied`. Direct `git status --short -- .` with root `.gitignore` access confirms `target/` is ignored build output, not untracked repository state.)* |

---

## 3. Exact Files Inspected

### Authoritative Documents & Skills
1. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-01_IMPLEMENTATION_INVENTORY.md` (v0.3)
2. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-01_IMPLEMENTATION_GAP_AND_DISCREPANCY_REGISTER.md` (v1.2)
3. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-02_BACKEND_VERIFICATION_BASELINE.md` (v1.1)
4. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/G-19_IMPLEMENTATION_REPORT.md`
5. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/G-01_FRESH_VERIFICATION_REPORT.md`
6. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/G-19_G20_VERIFICATION_CLOSEOUT_REPORT.md` (`VC01` initial submission, inspected for `R1`)
7. `.agents/skills/git-prework-protocol/SKILL.md` (consulted as operational reference; work-order branch-preservation and zero-Git-write rules strictly obeyed)

### Production Source Files
8. `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/wal/WriteAheadJournal.java` (lines 1–647, full inspection)
9. `src/main/java/com/errorocc8/smartsttudentbudgettracker/service/AILogFileLock.java` (lines 1–94, reference two-layer locking contract from WP09-04-A)
10. `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/id/IdCounterManager.java` (lines 1–120, reference WP04 dual-locking pattern)
11. `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/ai/ConversationHistoryStore.java` & `RejectedRequestLogger.java` (reference F3 dual-locking patterns)
12. `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/repository/AssessmentTransactionCoordinator.java` (lines 1–792, WAL `scan()` and `append()` call sites during `recoverAndLoad()`)
13. `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/AssessmentPersistenceStartupService.java` (startup recovery invocation path)

### Test Files
14. `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/wal/Wp04WriteAheadJournalTest.java` (lines 1–264)
15. `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/G19NonSnapshotPersistenceWiringTest.java` (lines 1–1015, specifically §8 lines 674–755)
16. `src/test/java/com/errorocc8/smartsttudentbudgettracker/service/Wp0904AAiLogFileLockTest.java` (lines 1–502, reference `ProcessBuilder` cross-JVM locking pattern)
17. `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/wal/G20WriteAheadJournalLockingTest.java` (inspected in full prior to `R1` additive test strengthening)

---

## 4. Existing Implementation Findings (Task A)

### Exact Locking Sequence in `WriteAheadJournal.java`
- **Constructor (`lines 62–71`):** Rejects `null` `journalFile` or `lockFile`, and rejects `journalFile.toAbsolutePath().normalize().equals(lockFile.toAbsolutePath().normalize())` with `IllegalArgumentException` so lock acquisition never collides with the journal data channel on Windows NTFS.
- **`append(long, long, String, String)` (`lines 107–145`):**
  1. Enters `synchronized (JVM_MONITOR)` (`line 108`).
  2. Checks `if (degraded)` and fails closed (`lines 109–112`).
  3. Encodes payload via `TxtRecordCodec`, computes UTF-8 byte length and CRC32C (`lines 113–120`).
  4. Ensures parent directories for `lockFile` and `journalFile` (`lines 122–123`).
  5. Opens `lockChannel = FileChannel.open(lockFile, CREATE, WRITE)` and acquires `ignoredLock = lockChannel.lock()` (`lines 124–126`).
  6. Inside the active `FileLock` scope, opens `journalChannel = FileChannel.open(journalFile, CREATE, WRITE, APPEND)`, loops `journalChannel.write(buffer)` until zero bytes remain, and calls **`journalChannel.force(true)`** (`lines 129–136`).
  7. Closes `journalChannel` first (inner `try-with-resources`), then releases `ignoredLock` (`FileLock.close()`) and closes `lockChannel` (outer `try-with-resources` in reverse declaration order per JLS §14.20.3), then exits `synchronized (JVM_MONITOR)`.
- **`force()` (`lines 148–160`):** Acquires `synchronized (JVM_MONITOR)` → opens `lockChannel` + `lockChannel.lock()` → opens `journalFile` (`WRITE`) and executes `channel.force(true)` → closes `channel`, `ignoredLock`, `lockChannel`, and exits `JVM_MONITOR`.
- **`scan()` (`lines 176–197`):** Acquires `synchronized (JVM_MONITOR)`. If `!Files.exists(journalFile) && !Files.exists(lockFile)`, returns an empty `JournalScan` without creating a stray `.lock` file. Whenever either `journalFile` or `lockFile` exists (including while another JVM is mid-`append` on the very first record after creating `lockFile` at `line 124`), `scan()` acquires `lockChannel.lock()`, re-checks `Files.exists(journalFile)` and `Files.isRegularFile(journalFile)`, reads all bytes while holding the OS lock, parses and validates framing/CRC32C, then releases `ignoredLock`, `lockChannel`, and `JVM_MONITOR`.

### Task A1–A4 Implementation vs. Verification Assessment
- **A1 (Same-JVM locking):** Implemented via `static final JVM_MONITOR` serializing threads before `FileChannel.lock()`. Pre-`VC01` tests checked absence of `OverlappingFileLockException`; `VC01` added direct concurrent channel-holder invariant counting (`maxConcurrentHolders == 1`).
- **A2 (Cross-JVM locking):** Implemented via OS `FileChannel.lock()` on `lockFile`. Pre-`VC01` had zero cross-JVM tests; `VC01` added a two-process test using a 350 ms wait; `VC01-R1` added direct separate-JVM `FileChannel.tryLock()` OS lock-availability probes and deterministic `FileChannel.lock(...)` kernel-entry markers.
- **A3 (Critical-section coverage across `append`, `force(true)`, and `scan`):** Implemented via nested `try-with-resources` keeping `FileLock` open until `journalChannel.force(true)` and `journalChannel.close()` complete. Verified in `VC01` (blocking child JVM) and strengthened in `VC01-R1` (direct separate-JVM `tryLock()` probe returning `null` while paused inside `force(true)` and inside `scan()`'s `Files.readAllBytes(...)`).
- **A4 (Lock release):** Implemented via `try-with-resources` + OS kernel handle cleanup on process exit. Verified in `VC01` and `VC01-R1` across normal completion, mid-write `IOException`, mid-force `IOException`, missing-file `force()` `IOException`, mid-scan runtime failure, and forcible child-JVM crash (`destroyForcibly()`).

---

## 5. Cross-JVM Test Design and Direct Lock-State Evidence (Task B & `R1` — `VC03`)

### 5.1 Preserved `VC01` Cross-JVM Blocking Test
- **Test:** `G20WriteAheadJournalLockingTest.crossJvmProcessBBlocksWhileProcessAHoldsWalLockAndCompletesAfterRelease` (preserved verbatim).
- **Evidence:** Process A holds `f3_assessment_journal.txt.lock` inside `WriteAheadJournal.append(1, ...)`; Process B starts and attempts `append(2, ...)`, remaining alive/incomplete during a 350 ms window until Process A is signaled to finish, after which both processes exit `0` and `scan()` validates ordered records `[seq=1, seq=2]`.

### 5.2 Strengthened `VC01-R1` Direct OS Lock-State & Kernel-Lock-Entry Test (No Sleep Reliance)
- **Test:** `G20WriteAheadJournalLockingTest.directCrossJvmTryLockProbeAndKernelLockEntryProveContentionAndPostReleaseAcquirability`
- **Technical Mechanism:**
  1. **Separate-JVM OS `FileChannel.tryLock()` Probe (`CrossJvmWalWorker.MODE_PROBE_TRY_LOCK`):** Spawns a dedicated child JVM opening a single `FileChannel` on `lockFile` and calling `probeChannel.tryLock()`.
     - *Anti-false-positive safeguard:* Never catches `OverlappingFileLockException` (a same-JVM `IllegalStateException`); any same-JVM overlap defect would terminate the probe JVM with a non-zero exit code and fail the test.
     - *Platform `tryLock()` handling:* On Windows OpenJDK 25 (`LockFileEx` with `LOCKFILE_EXCLUSIVE_LOCK | LOCKFILE_FAIL_IMMEDIATELY` → `ERROR_LOCK_VIOLATION` → `IOStatus.UNAVAILABLE`), `tryLock()` returns **`null`** immediately without sleeping when another OS process holds the lock (`TRY_LOCK_CONTENDED_NULL`), and returns a valid non-shared `FileLock` (`probeLock.isValid() && !probeLock.isShared()`, immediately released via `probeLock.release()`) when free (`TRY_LOCK_ACQUIRED_EXCLUSIVE`).
  2. **Deterministic Kernel-Lock-Entry Hook (`MODE_APPEND_OBSERVING_KERNEL_LOCK`):** Process B wraps `lockFile` in `ObservingFileSystem` so `ObservingFileChannel.lock(0L, Long.MAX_VALUE, false)` writes `processB_at_kernel_lock.marker` immediately *before* calling `delegate.lock(...)` and writes `processB_acquired_kernel_lock.marker` immediately *after* `delegate.lock(...)` returns.
  3. **Verified Sequence:**
     - Process A holds the WAL lock inside `WriteAheadJournal.append(1, ...)` (`processA_acquired.marker`).
     - Separate Probe JVM #1 runs `tryLock()` → returns **`TRY_LOCK_CONTENDED_NULL`**.
     - Process B starts and deterministically writes `processB_at_kernel_lock.marker` (proving Process B reached `FileChannel.lock(...)`), while `processB_acquired_kernel_lock.marker` and `processB_completed.marker` are both proven **`false`** (absent), and Probe JVM #2 runs `tryLock()` → returns **`TRY_LOCK_CONTENDED_NULL`**.
     - Process A is released → Process A exits `0` → Process B unblocks from `delegate.lock(...)`, writes `processB_acquired_kernel_lock.marker` and `processB_completed.marker`, and exits `0`.
     - Separate Probe JVM #3 runs `tryLock()` after completion → returns **`TRY_LOCK_ACQUIRED_EXCLUSIVE`**, and `WriteAheadJournal.scan()` validates both CRC32C records (`seq=1`, `seq=2`).
- **Result:** **PASSED** (both tests passed in focused G-20 and full `.\mvnw.cmd clean test` runs).

---

## 6. Append/Force Verification Results (Task C & `R1` — `VC04`)

1. **Preserved `VC01` Tests (verbatim):**
   - `appendHoldsOsLockAcrossCompleteWriteAndForceStepBlockingOtherJvmUntilForceReturns`: Pauses on a `CountDownLatch` inside `ObservingFileChannel.force(true)` after `write()` has flushed record 1 (`Files.size(realJournal) > 0`), verifies ordered events `["CHANNEL_OPEN", "WRITE_COMPLETED", "FORCE_ENTERED", "FORCE_COMPLETED", "CHANNEL_CLOSED"]`, and verifies a child JVM attempting `append(2, ...)` completes only after `force(true)` returns. (**PASSED**)
   - `standaloneForceHoldsOsLockAcrossForceExecutionBlockingOtherJvm`: Pauses inside standalone `WriteAheadJournal.force()` and verifies a child scanner JVM completes only after `force(true)` returns. (**PASSED**)
2. **Strengthened `VC01-R1` Direct OS `tryLock()` Probe Test:**
   - **`directCrossJvmTryLockProbeProvesOsLockHeldThroughoutAppendForceAndStandaloneForce`:**
     - **Part A (`append` mid-`force(true)`):** Pauses inside `journalChannel.force(true)` after record 1's bytes are on disk (`Files.size(realJournal) > 0`); a separate Probe JVM executes `FileChannel.tryLock()` on `lockFile` and deterministically observes **`TRY_LOCK_CONTENDED_NULL`**. Once `force(true)` finishes and `append(...)` returns, a second Probe JVM executes `tryLock()` and deterministically observes **`TRY_LOCK_ACQUIRED_EXCLUSIVE`**.
     - **Part B (standalone `force()` mid-`force(true)`):** Pauses inside standalone `WriteAheadJournal.force()`; a separate Probe JVM observes **`TRY_LOCK_CONTENDED_NULL`** during `force(true)` and **`TRY_LOCK_ACQUIRED_EXCLUSIVE`** immediately after `force()` returns.
   - **Result:** **PASSED**.

---

## 7. Scan/Recovery and Lock-Release Verification (`VC02`, `VC05`, `VC06`)

| Test Method in `G20WriteAheadJournalLockingTest` | Suite | Criterion | Evidence & Why Sufficient | Result |
|---|---|---|---|---|
| `sameJvmConcurrentAppendForceAndScanEnforceStrictMutualExclusionWithoutOverlappingLock` | `VC01` (preserved) | `VC02`, `VC04`, `VC05` | Directly measures active open journal channels via `AtomicInteger` (`maxConcurrentHolders == 1`, `activeHolders == 0` on exit, `forceCount >= 48`) across 10 racing `append`/`force`/`scan` threads using canonical and non-normalized lock paths. Already non-timing-based; no redundant `R1` duplicate needed. | **PASSED** |
| `startupRecoveryScanAndReplayBlockOnCrossJvmWalLockAndCompleteAfterRelease` | `VC01` (preserved) | `VC05` | Seeded committed-incomplete WAL; child JVM holds `f3_assessment_journal.txt.lock`; `AssessmentPersistenceStartupService.recoverAndPublishOnStartup()` blocks until release, then replays destinations and appends `COMPLETED` (`RECOVERED`, count `1`). | **PASSED** |
| `directCrossJvmTryLockProbeProvesOsLockHeldDuringScanAndStartupRecovery` | **`VC01-R1` (new)** | `VC05`, `VC06` | **Part A:** Pauses `WriteAheadJournal.scan()` inside `Files.readAllBytes(journalFile)` (`onOpenByteChannel`); separate Probe JVM `tryLock()` proves **`TRY_LOCK_CONTENDED_NULL`** during active scan read and **`TRY_LOCK_ACQUIRED_EXCLUSIVE`** after `scan()` returns. **Part B:** Separate Probe JVM confirms **`TRY_LOCK_CONTENDED_NULL`** while external JVM holds `runtimeLock` prior to startup recovery completion, and **`TRY_LOCK_ACQUIRED_EXCLUSIVE`** after `recoverAndPublishOnStartup()` replays and exits. | **PASSED** |
| `locksAreReleasedAfterSuccessWriteIoErrorForceIoErrorMissingForceAndMidScanCorruption` | `VC01` (preserved) | `VC06` | Directly proves OS lock release via separate child-JVM `FileChannel.lock()` acquisition after: (1) missing-file standalone `force()` `IOException`; (2) mid-write `IOException` in `append()`; (3) mid-`force(true)` `IOException` in `append()`; (4) mid-scan sequence-gap `IllegalStateException`. Already deterministic and process-verified; no redundant `R1` duplicate needed. | **PASSED** |
| `osFileLockIsReleasedByKernelWhenHoldingChildJvmTerminatesUnexpectedly` | `VC01` (preserved) | `VC06` | Forcibly kills lock-holding child JVM (`destroyForcibly()`); parent JVM immediately acquires lock, appends, and scans 1 valid CRC32C record (`isDegraded() == false`). Already deterministic and kernel-verified. | **PASSED** |

**Documented Architectural Scope Boundary (Remaining Limitation of `G-20`):**  
`WriteAheadJournal` serializes each individual WAL file operation (`append`, `force`, `scan`) atomically across its full file I/O and durability-force critical section. During `AssessmentTransactionCoordinator.recoverAndLoad()`, `journal.scan()` and each subsequent `journal.append(COMPLETED)` acquire and release the WAL lock per operation rather than holding one multi-file distributed lock across destination repository writes, consistent with SSBT's single-user desktop architecture.

---

## 8. Focused and Regression Test Results (Historical `VC01` Preserved + Fresh `VC01-R1`)

### 8.1 Previous Execution Evidence (`VC01` Initial — Historical Record Preserved)
- **Focused G-20 (`06:42:42+08:00`, `14.100 s`, exit `0`):** `.\mvnw.cmd test "-Dtest=G20WriteAheadJournalLockingTest,Wp04WriteAheadJournalTest" "-Daether.syncContext.named.factory=noop"` → `Tests run: 21, Failures: 0, Errors: 0, Skipped: 0` (`G20WriteAheadJournalLockingTest`: 7; `Wp04WriteAheadJournalTest`: 14) — `BUILD SUCCESS`.
- **G-19/WP04 Regression (`06:44:13+08:00`, `01:13 min`, exit `0`):** `.\mvnw.cmd test "-Dtest=G19NonSnapshotPersistenceWiringTest,Wp04*Test,AssessmentHistoryStoreTest" "-Daether.syncContext.named.factory=noop"` → `Tests run: 124, Failures: 0, Errors: 0, Skipped: 0` — `BUILD SUCCESS`.

### 8.2 Current Fresh Execution Evidence (`VC01-R1`)
1. **Focused G-20 WAL Locking Tests (`R1`):**
   - **Command:** `.\mvnw.cmd test "-Dtest=G20WriteAheadJournalLockingTest,Wp04WriteAheadJournalTest" "-Daether.syncContext.named.factory=noop"`
   - **Completed:** `2026-12-08T06:55:08+08:00` (Total time: `17.543 s`)
   - **Exit Code:** `0`
   - **Counts:** `Tests run: 24, Failures: 0, Errors: 0, Skipped: 0` (`G20WriteAheadJournalLockingTest`: **10**; `Wp04WriteAheadJournalTest`: **14**)
   - **Result:** **`BUILD SUCCESS`**
2. **Relevant G-19 & WP04 Persistence Regression Tests (`R1`):**
   - **Command:** `.\mvnw.cmd test "-Dtest=G19NonSnapshotPersistenceWiringTest,Wp04*Test,AssessmentHistoryStoreTest" "-Daether.syncContext.named.factory=noop"`
   - **Completed:** `2026-12-08T06:56:19+08:00` (Total time: `50.963 s`)
   - **Exit Code:** `0`
   - **Counts:** `Tests run: 124, Failures: 0, Errors: 0, Skipped: 0` across 9 classes
   - **Result:** **`BUILD SUCCESS`**

---

## 9. Full Maven Test Results (Historical `VC01` Preserved + Fresh `VC01-R1`)

### 9.1 Previous Full-Suite Execution Evidence (`VC01` Initial — Historical Record Preserved)
- **Command:** `.\mvnw.cmd clean test` (following verified removal of Git-ignored OneDrive-locked `target/` at `06:45:10+08:00`).
- **Window:** `2026-12-08T06:45:33+08:00` → `2026-12-08T06:46:31+08:00` (`57.457 s`), exit code `0`.
- **Counts:** `Tests run: 704, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, 59 TXT + 59 XML reports).

### 9.2 Current Fresh Full-Suite Execution Evidence (`VC01-R1`)

#### OneDrive Build-Directory Lock Handling Disclosure
1. **Initial `R1` clean attempt (`06:56:28+08:00` → `06:56:45+08:00`, exit code `1`):** `maven-clean-plugin:3.5.0:clean` failed to delete `target\classes\com\errorocc8\smartsttudentbudgettracker\advisor\ai` due to OneDrive reparse-point directory locking.
2. **Pre-cleanup verification:** Re-verified `git check-ignore -v target` (`.gitignore:170:/SmartSttudentBudgetTracker/target/	target`) and `Get-ChildItem -LiteralPath "target"` (only standard Maven build subdirectories `classes`, `generated-sources`, `generated-test-sources`, `maven-status`, `surefire-reports`, `test-classes` with reparse attribute `l`; zero user files), then removed `target/` only (`Remove-Item -LiteralPath "target" -Recurse -Force`).

#### Clean `VC01-R1` Full-Suite Metrics
| Metric | Verified `VC01-R1` Value |
|---|---|
| Exact command | `.\mvnw.cmd clean test` |
| Start time | `2026-12-08T06:57:39+08:00` (45.745 s elapsed) |
| End time | `2026-12-08T06:58:25+08:00` |
| Exit code | **`0`** |
| Total tests run | **`707`** |
| Failures | **`0`** |
| Errors | **`0`** |
| Skipped | **`0`** |
| Build result | **`BUILD SUCCESS`** |
| Fresh Surefire reports (`target/surefire-reports/`) | **`59` `.txt` + `59` `.xml`** (1:1 with all 59 live test classes; timestamps `06:57:49+08:00`–`06:58:25+08:00`; 0 stale orphans) |
| Test count reconciliation | `683` (`G-01` baseline) + `14` (`G19NonSnapshotPersistenceWiringTest`) + `7` (`VC01` initial G-20 tests) + `3` (`VC01-R1` direct OS `tryLock()` probe tests) = **`707`** |
| Workspace `data/` items after full run | **`0`** |

---

## 10. Exact Source and Test Files Changed (`VC01` + `VC01-R1`)

| Path | Type | Description |
|---|---|---|
| `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/wal/G20WriteAheadJournalLockingTest.java` | **New in `VC01`, Additively Extended in `VC01-R1` (Test Only)** | 10 focused G-20 WAL locking verification tests: all 7 `VC01` tests preserved verbatim + 3 new `VC01-R1` direct separate-JVM OS `FileChannel.tryLock()` probe & kernel-lock-entry tests (`MODE_PROBE_TRY_LOCK`, `MODE_APPEND_OBSERVING_KERNEL_LOCK`). |
| `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/G-19_G20_VERIFICATION_CLOSEOUT_REPORT.md` | **New in `VC01`, Updated in `VC01-R1` (Report)** | Verification closeout report preserving `VC01` historical evidence and adding `VC01-R1` direct lock-state evidence, `707` test counts, corrected `target/` Git-status wording, and implementation-vs-verification distinction. |

- **Production Java files modified in `VC01` or `VC01-R1`:** **`0`** (none).
- **`G-19_IMPLEMENTATION_REPORT.md`:** Preserved untouched as historical G-19 implementation evidence.

---

## 11. Git State After Execution (`VC01-R1`)

Verified directly via `git rev-parse` and `git status --short -- .` with root `.gitignore` access:

- **Active branch:** `feat/f3-core-foundation` (unchanged)
- **HEAD commit:** `87e31f089cffbfa4aea7035c52a3847f7f1f9253` (`87e31f0`, unchanged)
- **Exact `git status --short -- .` entries (19 entries total; `target/` and `.agents/` are Git-ignored and absent):**
  - **5 tracked deletions (`D`, pre-existing accepted WP08-01 consolidation — preserved):**
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-01_DOCUMENTATION_GAP_REGISTER.md`
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-01_EXTERNAL_DEPENDENCY_AND_RISK_REGISTER.md`
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-01_FEATURE_3_READINESS_ASSESSMENT_REPORT.md`
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-01_REQUIREMENT_TRACEABILITY_MATRIX.md`
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-01_VERIFICATION_PLAN.md`
  - **4 tracked modifications (`M`, pre-existing G-19 working tree — unchanged `298 insertions(+), 98 deletions(-)`):**
    - `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/Feature3ApplicationLifecycle.java`
    - `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/repository/AssessmentSnapshotRepository.java`
    - `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/repository/AssessmentTransactionCoordinator.java`
    - `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/wal/WriteAheadJournal.java`
  - **10 untracked files (`??`):**
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/G-01_FRESH_VERIFICATION_REPORT.md`
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/G-19_G20_VERIFICATION_CLOSEOUT_REPORT.md`
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/G-19_IMPLEMENTATION_REPORT.md`
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md`
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-01_IMPLEMENTATION_GAP_AND_DISCREPANCY_REGISTER.md`
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-01_IMPLEMENTATION_INVENTORY.md`
    - `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08-02_BACKEND_VERIFICATION_BASELINE.md`
    - `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/AssessmentPersistenceStartupService.java`
    - `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/G19NonSnapshotPersistenceWiringTest.java`
    - `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/storage/wal/G20WriteAheadJournalLockingTest.java`
- **`git diff --check -- .`:** Exit code **`0`** (zero whitespace or formatting defects).

---

## 12. G-19 / G-20 / G-21 Status Matrix (Implementation vs. Verification Distinguished — `VC09`)

| Finding / Sub-Item | Implementation Completion Status | Verification Completion Status | Overall Disposition | Notes & Governing Dependencies |
|---|---|---|---|---|
| **G-19 (Overall Assessment Persistence Wiring)** | **PARTIAL** (1 of 3 sub-flows implemented) | **PARTIAL** (only `G-19(a)` verified) | **OUTSTANDING (`PARTIAL`)** | Must **not** be marked `COMPLETE` until `G-19(b)` and `G-19(c)` are both implemented and verified. |
| ↳ **G-19(a)** Startup WAL `recoverAndLoad()` invocation & read-only history publication | **COMPLETE** (`AssessmentPersistenceStartupService`, `Feature3ApplicationLifecycle`, 3-arg `AssessmentTransactionCoordinator`) | **COMPLETE** (`G19NonSnapshotPersistenceWiringTest`, `G20WriteAheadJournalLockingTest`, `Wp0904BApplicationLifecycleTest`) | **Implemented & Verified** | Zero `IdCounterManager` or `id_counters.txt` access; clean empty startup, replay, torn-tail disclosure, and fail-closed `StateIntegrityException` verified. |
| ↳ **G-19(b)** Post-scoring assessment write integration through `AdvisoryFacade` | **NOT IMPLEMENTED** | **NOT VERIFIED** (only recovery-only fail-closed guard verified) | **OUTSTANDING / BLOCKED** | Blocked on **`G-02`** (FA scoring producing `FinancialAssessmentResult`), **`C-4`** (`F3_ASSESSMENT` + `F3_SNAPSHOT` ID allocation), and owner approval to extend reflection-pinned `AdvisoryFacade` / `Feature3CompositionRoot` / `AdvisoryResult` contracts. |
| ↳ **G-19(c)** Snapshot capture & snapshot status-update application wiring | **NOT IMPLEMENTED** | **NOT VERIFIED** (isolated WP04 repo/coordinator tests only) | **OUTSTANDING / BLOCKED** | Blocked on **`G-02`** and **`C-4`**. |
| **G-20 (`WriteAheadJournal` Exclusive `lockFile` Locking)** | **COMPLETE** (`JVM_MONITOR` + OS `FileChannel.lock()` on `lockFile`, path collision guard) | **COMPLETE** (`VC02` same-JVM direct holder count, `VC03`/`R1` cross-JVM 2-process + direct separate-JVM `tryLock()` + kernel-lock-entry proof, `VC04`/`R1` append+`force(true)` & standalone `force()` direct `tryLock()` proof, `VC05`/`R1` scan/recovery direct `tryLock()` proof, `VC06` normal/error/crash release) | **COMPLETE** (within single-operation WAL lock scope) | Both implementation completion and verification completion are now established via direct non-sleep OS lock-state probes; multi-step recovery remains single-writer per SSBT architecture (§7). |
| **G-21 (Overall Store vs Repository Array Divergence)** | **PARTIAL** (snapshot half implemented; history half deferred) | **PARTIAL** (snapshot delegation verified; history store regression-verified on existing contract) | **PARTIAL / DEFERRED** | Do **not** mark all of `G-21` complete. |
| ↳ **G-21(a)** `AssessmentSnapshotRepository` delegation to `AssessmentSnapshotStore` | **COMPLETE** | **COMPLETE** (reflection + functional + WP04 durability regression tests) | **Implemented & Verified** | Duplicate raw `AssessmentSnapshot[]` eliminated from `AssessmentSnapshotRepository`. |
| ↳ **G-21(b)** `AssessmentHistoryStore` (`FinancialAssessmentResult[]`) vs `AssessmentHistoryRepository` (`PersistedAssessmentRecord[]`) | **NOT IMPLEMENTED (Preserved Unchanged)** | **N/A — Existing Contract Regression-Verified** (`AssessmentHistoryStoreTest` — 28 tests) | **DEFERRED (Pending Owner Decision)** | Carrier types differ by design (`D-3` ID-paired persistence record vs domain result); modifying or retiring `AssessmentHistoryStore` requires owner API authorization. |

---

## 13. Remaining Blockers and Dependencies

1. **`G-02` (Financial Assessment Scoring & FHS Engine):** Required before `AdvisoryFacade.requestAssessment(...)` produces a `FinancialAssessmentResult` to persist under `G-19(b)`.
2. **`C-4` / `G-04` (Shared `data/id_counters.txt` Contract — Khairul, Amzar, Fawwaz):** Required before wiring `IdCounterManager` (`F3_ASSESSMENT`, `F3_SNAPSHOT`) into production assessment creation and snapshot capture (`G-19(b)`, `G-19(c)`).
3. **Owner Facade / Composition Contract Extension Decision (`WP08-02` §4.1–§4.2):** Required before adding fields or methods to reflection-pinned `AdvisoryFacade` (`Wp0605AdvisoryFacadeTest`) and `Feature3CompositionRoot` (`Wp0702CompositionRootTest`).
4. **External Cross-Feature Acceptance Dependencies:** `C-2` / `G-05` (production `F1ReadAdapter`, Fawwaz/Amzar) and `C-3` / `G-06` (`F2ReadAdapter` / `DefaultF2ReadAdapter` confirmation + C1 alert fix, Fawwaz).

---

## 14. Recommendation & Updated Acceptance Criteria (`VC01` + `VC01-R1`)

- **Closeout Work Order `WP08-02-G19-VC01` (as strengthened by `WP08-02-G19-VC01-R1`):** **`COMPLETE`** — All acceptance criteria `VC01`–`VC11` and all `R1` direct lock-state evidence and report-clarification requirements are satisfied with fresh execution evidence (`707/0/0/0`).
- **Parent Finding `G-19` (Overall Assessment Persistence Wiring):** Remains **`PARTIAL`** (awaiting `G-02`, `C-4`, and facade contract extension for `G-19(b)` and `G-19(c)`).
- **Companion Finding `G-21`:** Remains **`PARTIAL`** (`G-21(a)` complete; `G-21(b)` deferred pending owner carrier/API decision).

### Updated Acceptance Criteria Checklist
- [x] `VC01` — Existing G-20 implementation inspected and accurately documented (§4).
- [x] `VC02` — Same-JVM locking behaviour verified with direct concurrent channel-holder invariant counting (§7).
- [x] `VC03` (`+ R1`) — Cross-JVM two-process locking behaviour verified both via two contending Java processes (7 preserved tests intact) AND via direct separate-JVM non-blocking OS `FileChannel.tryLock()` probes (`TRY_LOCK_CONTENDED_NULL` while held, `TRY_LOCK_ACQUIRED_EXCLUSIVE` after release) plus deterministic `FileChannel.lock(...)` kernel-entry markers without sleep reliance or `OverlappingFileLockException` confusion (§5).
- [x] `VC04` (`+ R1`) — Append-and-force and standalone `force()` critical-section lock retention verified with direct separate-JVM `tryLock()` probes while paused inside `FileChannel.force(true)` (§6).
- [x] `VC05` (`+ R1`) — Scan and startup recovery locking coverage verified with direct separate-JVM `tryLock()` probes during active `scan()` byte-channel reads and external recovery holds (§7).
- [x] `VC06` (`+ R1`) — Lock release behaviour verified across normal completion (`tryLock()` acquirability), write/force/scan failures, and unexpected child-JVM crash (§5–§7).
- [x] `VC07` — Relevant G-19 and WP04 persistence regression tests pass (`124/0/0/0`, §8.2).
- [x] `VC08` — Full Maven suite passes with exact test counts recorded (`707/0/0/0`, 59 TXT + 59 XML, §9.2; previous `704/0/0/0` run preserved in §9.1).
- [x] `VC09` (`+ R1`) — `G-19`, `G-20`, and `G-21` statuses and implementation-vs-verification completion states accurately distinguished (§1, §12).
- [x] `VC10` (`+ R1`) — Zero production Java files, configuration files, or pre-existing user files modified; `target/` Git-ignored status accurately stated (§2, §10, §11).
- [x] `VC11` — Zero Git write operations performed (§15).

---

## 15. Explicit Git Non-Modification & Non-Acceptance Statement

**No `git add`, `git commit`, `git push`, `git merge`, `git rebase`, `git reset`, `git restore`, `git stash`, `git checkout`, `git clean`, or branch creation/switching operation was performed during `WP08-02-G19-VC01` or `WP08-02-G19-VC01-R1`.**

All execution has stopped (`G-02`, `C-4`, `G-19(b)`, and `G-19(c)` have not been started). Only **Khairul** may review and accept these verification results and authorize the next work package.
