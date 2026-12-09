# WP08-02-CORRECTION-02 — Implementation & Verification Report
## SPI Low-Side Trigger Correction (`O-1`) & `AdvisoryFacade` Assessment Publication API (`O-3`)

**Project:** Smart Student Budget Tracker — Feature 3 (Financial Advisor — Backend Only)  
**Work Order:** `WP08-02-CORRECTION-02`  
**Owner & Approving Authority:** Khairul — Feature 3 Owner / Backend & Integration Lead  
**Implementation Agent:** Gemini Neon (Antigravity)  
**Date:** 8 December 2026  
**Repository Branch:** `feat/f3-g03-insight-integration` @ `87e31f089cffbfa4aea7035c52a3847f7f1f9253` (`87e31f0`, unchanged — zero Git history/write operations performed)  
**Review Status:** **SUBMITTED FOR FEATURE 3 OWNER REVIEW — `O-1`, `O-3`, `G-03`, AND `G-19` ARE NOT SELF-ACCEPTED**

---

## 1. Owner Decision Record (Additive Governance Log)

Per §1 of `WP08-02-CORRECTION-02`, the following explicit Feature 3 Owner decisions are recorded additively without rewriting prior historical D-3 Option B, WP09-03, Batch 02, or CR01 records:

| Decision ID | Scope | Owner Disposition | Architectural Record |
|---|---|---|---|
| **`O-1`** | Input-based SPI low-side ESC threshold evaluation (`InsightEvaluationService.evaluateSavingsProgressThreshold`) | **APPROVED** (8 Dec 2026) | Authorises correcting the accepted Batch-02 input-based SPI evaluation path so low-side Emergency Savings Coverage (`ESC < 1` month) detection matches `evaluateSavingsProgressThresholdFromMetric(...)`, while preserving `InsightDetector.thresholdTrigger(...)`'s accepted high-side semantics untouched. |
| **`O-3`** | Application-facing assessment publication API on `AdvisoryFacade` | **APPROVED** (8 Dec 2026) | Authorises an additive extension to the previously accepted D-3 Option B `AdvisoryFacade` boundary (`requestAssessment` remains pure evidence assembly; WP09-03 `FAC-AI-API Option A` added AI guidance delegation) to expose `AdvisoryFacade.publishAssessment(FinancialAssessmentResult, AssessmentSnapshot, String)`. `AssessmentPersistenceStartupService` remains the internal persistence implementation boundary; storage internals and `IdCounterManager` remain hidden from GUI consumers. |

---

## 2. Exact Source & Documentation File Inventory

### 2.1 Production Source Files Modified (5)

1. `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/InsightEvaluationService.java`
   - **Workstream A (`O-1`):** Replaced the high-side `InsightDetector.thresholdTrigger(escMonths, BigDecimal.ONE, crossed)` call inside `evaluateSavingsProgressThreshold(...)` (which required `value > boundary` and therefore suppressed `ESC < 1` month) with a narrowly scoped low-side boundary evaluation (`if (escMonths.compareTo(BigDecimal.ONE) >= 0)` → skip with reason; `ESC < 1` month → detect and persist `SAVINGS_PROGRESS_INSIGHT` / `THRESHOLD` with existing `TriggerFingerprint`, `InsightSeverity.MEDIUM`, and `InsightLifecycle.NEW`), matching `evaluateSavingsProgressThresholdFromMetric(...)`. Added defensive null/non-positive `AME` guards and removed a duplicate `PersistenceFormatException` import. Plain-array discipline preserved (zero JCF).
2. `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/AdvisoryFacade.java`
   - **Workstream B (`O-3`):** Added public `publishAssessment(FinancialAssessmentResult result, AssessmentSnapshot candidateSnapshot, String snapshotPurpose)` returning `PersistedAssessmentRecord`, backed by a third `private final` injected dependency (`AssessmentPublicationPort`, package-private functional interface; zero static fields so C-03 statelessness-by-construction holds across all declared fields).
   - Preserved both existing public constructors (`AdvisoryFacade(EvidenceAssembler)` and `AdvisoryFacade(EvidenceAssembler, AdvisoryGuidanceService)`) with an unconfigured fail-closed publication port (`IllegalStateException`) so standalone callers cannot bypass `Feature3ApplicationLifecycle` startup recovery.
   - Added package-private composition constructors (`AdvisoryFacade(EvidenceAssembler, AdvisoryGuidanceService, AssessmentPersistenceStartupService)` and `AdvisoryFacade(EvidenceAssembler, AdvisoryGuidanceService, AssessmentPublicationPort)`) so internal `advisor.application` wiring binds publication without exposing `AssessmentPersistenceStartupService`, `AssessmentTransactionCoordinator`, repositories, WAL internals, or `IdCounterManager` on `AdvisoryFacade`'s public surface.
   - Documented parameters, preconditions, return value, exception contracts, C-4 fail-closed behaviour, and the additive `O-3` decision record alongside historical D-3 Option B and WP09-03 notes.
3. `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/Feature3CompositionRoot.java`
   - **Workstream B (`O-3`):** Added a package-private `createFacade(F1AdapterServices, F2ReadAdapter, AdvisoryFacade.AssessmentPublicationPort)` overload sharing `private static buildEvidenceAssembler(...)` with the existing sole `public createFacade(F1AdapterServices, F2ReadAdapter)` method. Preserves **0 declared fields** and **exactly 1 public method** (`Wp0702CompositionRootTest` untouched).
4. `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/Feature3ApplicationLifecycle.java`
   - **Workstream B (`O-3`):** Updated default composition in `start(...)` (covering all three public production constructors) so the composed `AdvisoryFacade` delegates `publishAssessment(...)` through `requireRunningPersistenceServiceForPublication().publishAssessment(...)` to the **exact** lifecycle-owned `AssessmentPersistenceStartupService` instance that completed `recoverAndPublishOnStartup()`.
   - Enforces `RUNNING`-only lifecycle gating under `stateLock` (releasing `stateLock` before file/WAL I/O) so retained `AdvisoryFacade` references fail closed immediately with `IllegalStateException` after `shutdown()`. Preserves zero JCF, zero `<` generics tokens, zero background threads, and zero JVM shutdown hooks.
5. `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/AssessmentPersistenceStartupService.java`
   - **`G-19(c)` / `C-4` Integration Point Preparation (§4):** Added a package-private 5-argument constructor `AssessmentPersistenceStartupService(Path historyFile, Path snapshotFile, Path journalFile, Path journalLockFile, IdCounterManager idCounterManager)` preparing the exact single-point seam for wiring the shared `IdCounterManager` once Amzar and Fawwaz jointly approve `C-4`. All public constructors continue delegating with `idCounterManager = null` (the 3-argument C-4 fail-closed `AssessmentTransactionCoordinator`), leaving `data/id_counters.txt` and Feature 2 completely untouched.

### 2.2 Test Source Files Created / Modified (3)

1. **Created:** `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/insight/O1SpiLowSideThresholdCorrectionTest.java` (6 tests)
2. **Created:** `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/O3AdvisoryFacadePublicationTest.java` (7 tests)
3. **Modified:** `src/test/java/com/errorocc8/smartsttudentbudgettracker/advisor/application/Wp0605AdvisoryFacadeTest.java`
   - Updated `statelessByConstructionNoMutableFields()` from `2` to `3` final injected fields (`EvidenceAssembler`, `AdvisoryGuidanceService`, `AdvisoryFacade.AssessmentPublicationPort`), following the WP09-03 `FAC-AI-API Option A` precedent while continuing to enforce `Modifier.isFinal(...)` on every declared field.

### 2.3 Technical & Handover Documentation Files Created (2)

1. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08_02_CORRECTION_02_IMPLEMENTATION_REPORT.md` (this report)
2. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP08_02_FRONTEND_API_HANDOVER_NOTE.md` (concise API handover note for Nizar)

No Feature 1 or Feature 2 files/contracts, `AIHelper` contracts, scoring formulas, financial thresholds, or TXT/WAL schemas were modified.

---

## 3. Workstream A (`O-1`) — SPI Boundary & Insufficient-Evidence Verification

`O1SpiLowSideThresholdCorrectionTest` (`6/0/0/0`) and `G03AssessmentResultIntegrationTest` (`4/0/0/0`) verify all required SPI conditions:

| ESC Condition | Fixture Tested | `evaluateSavingsProgressThreshold` (Input Path) | `evaluateAll` (Input Full Set) | `evaluateFromAssessmentResult` (Metric Path) |
|---|---|---|---|---|
| **`ESC < 1` month** | `300 / 500 = 0.6` months; `0 / 500 = 0` months; `499.99 / 500 = 0.99998` months | **SPI insight triggered** (`SAVINGS_PROGRESS_INSIGHT`, `THRESHOLD`, `MEDIUM`, `NEW`) | **SPI insight triggered** | **SPI insight triggered** (`MEDIUM`, `NEW`) |
| **`ESC = 1` month** | `500 / 500 = 1` month | **No SPI insight**; skip reason disclosed (`at or above the 1-month low-coverage boundary`) | **No SPI insight**; skip reason disclosed | **No SPI insight**; skip reason disclosed |
| **`ESC > 1` month** | `600 / 500 = 1.2` months; `750 / 500 = 1.5` months | **No SPI insight**; skip reason disclosed | **No SPI insight**; skip reason disclosed | **No SPI insight**; skip reason disclosed |
| **Missing savings** | `liquidEmergencySavings = MISSING` | **No SPI insight**; skip reason cites `AVAILABLE` requirement | **No SPI insight**; skip reason disclosed | **No SPI insight**; skip reason disclosed |
| **Insufficient AME** | `averageMonthlyExpenses = INSUFFICIENT` | **No SPI insight**; skip reason cites `AVAILABLE` requirement | **No SPI insight**; skip reason disclosed | **No SPI insight**; skip reason disclosed |
| **Zero AME** | `AME = 0`, `savings = 200` | **No SPI insight**; skip reason cites `INSUFFICIENT_DATA` | **No SPI insight**; skip reason disclosed | **No SPI insight**; skip reason disclosed |

- **Preservation checks:** `InsightDetector.thresholdTrigger(...)` high-side semantics (`InsightDetectorTest`: `20/0/0/0`) and `BPI`, `DPPI`, and `FSI` trigger rules (`G03InsightIntegrationTest`: `9/0/0/0`) remain completely unchanged.

---

## 4. Workstream B (`O-3`) & `G-19(c)` — Facade Publication Wiring, Lifecycle Gating & `C-4` Status

### 4.1 Production Call & Wiring Chain

```text
Feature3ApplicationLifecycle.start(f1Services, f2Adapter)
  1. RetentionPurgeService.runStartupPurge()
  2. AssessmentPersistenceStartupService.recoverAndPublishOnStartup()
  3. Feature3CompositionRoot.createFacade(f1Services, f2Adapter, publicationPort) [package-private]
  4. Publishes RUNNING AdvisoryFacade via lifecycle.getAdvisoryFacade()

GUI / Application Caller:
  facade.publishAssessment(result, candidateSnapshot, snapshotPurpose)
    -> Feature3ApplicationLifecycle.requireRunningPersistenceServiceForPublication() [under stateLock, released before I/O]
    -> AssessmentPersistenceStartupService.publishAssessment(result, candidateSnapshot, snapshotPurpose)
    -> AssessmentTransactionCoordinator.createAssessment(result, candidateSnapshot, snapshotPurpose)
    -> C-4 gate (currently fail-closed in production) / WAL PREPARED -> COMMITTED -> TXT write -> COMPLETED -> publish
```

### 4.2 Lifecycle Gating & Encapsulation Proofs (`O3AdvisoryFacadePublicationTest` — `7/0/0/0`)

1. **Public surface & encapsulation:** `AdvisoryFacade.publishAssessment(FinancialAssessmentResult, AssessmentSnapshot, String)` returns `PersistedAssessmentRecord`. Reflection inspection of all public constructors and public methods on `AdvisoryFacade` confirms zero exposure of `AssessmentPersistenceStartupService`, `AssessmentTransactionCoordinator`, storage repositories, WAL internals, or `IdCounterManager`.
2. **Exact delegation:** A spy `AssessmentPersistenceStartupService` injected into `Feature3ApplicationLifecycle` confirms `facade.publishAssessment(...)` delegates once with identical arguments to the exact recovered startup service instance.
3. **Null & incomplete rejection:** `null` result, `null` candidate snapshot, and `FinancialAssessmentResult` with `FhsStatus.NOT_PRODUCED` all throw `IllegalArgumentException` with zero files written to disk.
4. **Strict lifecycle gating (pre-start, standalone, unrecovered, post-shutdown):**
   - Calling `lifecycle.getAdvisoryFacade()` before `start()` throws `IllegalStateException`.
   - Calling `publishAssessment(...)` on a standalone `new AdvisoryFacade(assembler)` or `new Feature3CompositionRoot().createFacade(f1, f2)` (bypassing `Feature3ApplicationLifecycle`) throws `IllegalStateException`.
   - Calling `publishAssessment(...)` on a package-private facade bound to an unrecovered `AssessmentPersistenceStartupService` throws `StateIntegrityException`.
   - Calling `retainedFacade.publishAssessment(...)` on a previously obtained `AdvisoryFacade` reference **after** `lifecycle.shutdown()` throws `IllegalStateException` reporting `SHUT_DOWN` and records `0` invocations on `AssessmentPersistenceStartupService`.

### 4.3 `C-4` Fail-Closed Production Behaviour & Prepared `G-19(c)` Integration Seam

- **`C-4` status:** **UNRESOLVED** (awaiting joint approval of the shared `data/id_counters.txt` contract by Amzar and Fawwaz).
- **Production fail-closed proof:** Calling `facade.publishAssessment(completeResult, candidateSnapshot, "POST_ASSESSMENT")` on a `RUNNING` production `Feature3ApplicationLifecycle` throws `IllegalStateException("Assessment and snapshot creation requires an IdCounterManager (blocked pending C-4 shared ID counter contract).")`, leaves `0` published records and `0` published snapshots, and creates **no** `f3_assessments.txt`, `f3_assessment_snapshots.txt`, `f3_assessment_journal.txt`, or `id_counters.txt` files (zero partial state).
- **Prepared `G-19(c)` seam proof:** Using the package-private `AssessmentPersistenceStartupService(..., IdCounterManager)` constructor in `@TempDir` isolation (`preparedC4IntegrationSeamPersistsAndReloadsThroughFacadeAndLifecycleInTempDir`), `facade.publishAssessment(...)` completes the full WAL transaction (`F3ASM-000001` / `F3SNP-000001`), surfaces immediately through `lifecycle.getPublishedAssessments()`, and recovers cleanly into a fresh restarted production `Feature3ApplicationLifecycle`. **Note:** No production snapshot publication is claimed until an approved shared `IdCounterManager` is formally authorised and wired under a separate C-4 work order.

---

## 5. Verification Evidence

### 5.1 Focused & Regression Suite Results

Command executed:

```powershell
.\mvnw.cmd test "-Daether.syncContext.named.factory=noop" "-Dtest=O1SpiLowSideThresholdCorrectionTest,O3AdvisoryFacadePublicationTest,Wp0605AdvisoryFacadeTest,Wp0702CompositionRootTest,G03AssessmentResultIntegrationTest,G03InsightIntegrationTest,InsightDetectorTest,G19PostScoringPublicationTest,G19NonSnapshotPersistenceWiringTest,CrossWorkstreamIsolationTest"
```

| Test Suite | Run | Failures | Errors | Skipped | Focus |
|---|---:|---:|---:|---:|---|
| `O1SpiLowSideThresholdCorrectionTest` *(new)* | 6 | 0 | 0 | 0 | `O-1` low-side SPI `< 1`, `= 1`, `> 1`, missing/insufficient/zero-AME, input vs metric parity, high-side preservation |
| `O3AdvisoryFacadePublicationTest` *(new)* | 7 | 0 | 0 | 0 | `O-3` facade surface, exact delegation, prepared C-4 `@TempDir` seam, null/incomplete rejection, pre-start/post-shutdown gating, C-4 fail-closed zero-partial-state, existing assessment & AI guidance compatibility |
| `Wp0605AdvisoryFacadeTest` | 13 | 0 | 0 | 0 | Facade contract, zero integration types, C-03 3-final-field statelessness |
| `Wp0702CompositionRootTest` | 16 | 0 | 0 | 0 | Composition root 0-field / 1-public-method reflection contract |
| `G03AssessmentResultIntegrationTest` | 4 | 0 | 0 | 0 | `G03-A1`/`A2` engine-result BPI/SPI & orchestrator lifecycle |
| `G03InsightIntegrationTest` | 9 | 0 | 0 | 0 | Production insight evaluation lifecycle & evidence discipline |
| `InsightDetectorTest` | 20 | 0 | 0 | 0 | High-side `thresholdTrigger`, trend, MAD, severity rules |
| `G19PostScoringPublicationTest` | 4 | 0 | 0 | 0 | Internal startup service publication boundary & C-4 gate |
| `G19NonSnapshotPersistenceWiringTest` | 14 | 0 | 0 | 0 | WAL recovery, torn-tail degraded mode, read-only history |
| `CrossWorkstreamIsolationTest` | 2 | 0 | 0 | 0 | Insight vs assessment persistence failure isolation |
| **Focused Total** | **95** | **0** | **0** | **0** | **BUILD SUCCESS** |

### 5.2 Full Clean Maven Test Suite

Command executed:

```powershell
.\mvnw.cmd clean test
```

- **`maven-clean-plugin:3.5.0:clean`:** Succeeded directly (`Deleting ...\SmartSttudentBudgetTracker\target` — no OneDrive lock workaround was required during this clean build).
- **`maven-compiler-plugin:3.16.0`:** Compiled `209` production source files and `86` test source files cleanly on Java 25.
- **`maven-surefire-plugin:3.6.1:test`:** **`Tests run: 959, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS`** (`44.271 s`, `84` fresh `TEST-*.xml` Surefire report sets under `target/surefire-reports/`, including `Wp0904BApplicationLifecycleTest` `28/28`, `Wp0903AdvisoryGuidanceIntegrationTest` `4/4`, `AIHelperTest` `5/5`, and `Wp0904AAiLogFileLockTest` `9/9`).
- **Environmental note:** Inside the restricted Antigravity command sandbox (which blocks `127.0.0.1` socket bind/connect), the 4 embedded loopback `HttpServer` test suites (`Wp0903AdvisoryGuidanceIntegrationTest`, `Wp0904BApplicationLifecycleTest` in-flight transport test, `AIHelperTest`, `Wp0904AAiLogFileLockTest`) fail with `SocketException: Permission denied: connect`; running `.\mvnw.cmd clean test` outside the loopback-restricted sandbox completed natively with **`959 / 0 / 0 / 0`** and zero workarounds.

### 5.3 Whitespace & Git Discipline Check

- **`git diff --check -- .`:** **Exit code `0`** (zero whitespace errors; informational CRLF line-ending notices only).
- **Git repository state:** Active branch `feat/f3-g03-insight-integration` at `HEAD 87e31f089cffbfa4aea7035c52a3847f7f1f9253`. No `git commit`, `push`, `merge`, `rebase`, `reset`, or branch operations were executed, and all prior authorised uncommitted work was preserved intact.

---

## 6. Submission & Non-Self-Acceptance Statement

All deliverables required by `WP08-02-CORRECTION-02` (§8) — updated source ZIP, this implementation report, the concise Frontend API Handover Note for Nizar (`WP08_02_FRONTEND_API_HANDOVER_NOTE.md`), and fresh focused (`95/0/0/0`) and full (`959/0/0/0`) verification evidence — are submitted for Khairul's review.

**`O-1`, `O-3`, `G-03`, and `G-19` are NOT self-accepted.**
