# WP08-04 — Feature 3 Compliance Matrix

Statuses: `COMPLIANT` · `PARTIALLY COMPLIANT` · `NON-COMPLIANT` · `NOT VERIFIED` ·
`NOT APPLICABLE` · `PENDING DEPENDENCY`. Finding IDs reference
`WP08_04_FINDINGS_REGISTER.md`.

## A. Feature 3 Specification Compliance

| Requirement / Decision | Expected Compliance | Implementation Evidence | Status | Finding ID |
|---|---|---|---|---|
| Financial Assessment pipeline: assemble → score → gate → snapshot | Pipeline present; no score fabrication | `EvidenceAssembler`, `FinancialAssessmentEngine`, `Feature3ApplicationLifecycle`; `Wp08FullLifecycleTest` (8 tests) | COMPLIANT | — |
| Metric definitions ETIR/BUR/BOF/ESC/DCRI/ODTI/PAS per spec §3.2 | Approved formulas only | `FinancialMetricCalculator`, `ScoringFunctions`; `ScoringFunctions*Test` suites | COMPLIANT | — |
| Four-domain FHS, 2-of-4 eligibility (spec §3.5/§3.6) | <2 eligible → NOT_PRODUCED; 2–3 → PROVISIONAL; 4 → ASSESSED | `FinancialHealthScoreAggregator` (javadoc + logic); verified in `Wp08FullLifecycleTest` | COMPLIANT | — |
| ODTI mandatory for Debt Management (spec §3.2 H) | Incomplete ODTI evidence → domain INSUFFICIENT_DATA | `DomainAssessmentAggregator`; `FinancialMetricCalculator.odti*` fail-safe | COMPLIANT | — |
| AME = complete eligible months only (F1 §9.3, D-7) | No completeness → INSUFFICIENT | `EvidenceAssembler` fail-safe (`averageMonthlyExpensesEligibility(false,0)`); `Wp0604EvidenceAssemblyTest.ameFailsSafeWithoutExplicitCompletenessEvidence` | COMPLIANT | — |
| MNRI excludes one-off/refund/interest; no recurrence fabrication (spec §3.2/§19.1) | No authoritative recurrence → INSUFFICIENT, 0 observations | `EvidenceAssembler` MNRI fail-safe; `Wp0604…mnriFailsSafeWithoutAuthoritativeRecurrenceEvidence` | COMPLIANT | — |
| DCRI/PAS deferred pending F1 vocabulary/DPD evidence | INSUFFICIENT preserved, dependency recorded | `AssessmentStatusMapper.unverifiedFrequency`; adapter DPD disclosure issue (`F1EvidenceAdapter` payLaterInstallments) | PENDING DEPENDENCY | — |
| Insight lifecycle: CII fingerprint, family recurrence, severity history (spec §13) | Category match alone insufficient | `TriggerFingerprint` (5-component equality), `InsightLifecycleManager` (detect/transition/recordRecurrence) | COMPLIANT | — |
| Insights from evidence only, never queries (spec §4.1/CF-02) | No query-triggered insights | `AdvisoryGuidanceService` CR01-11 comment; `G03InsightIntegrationTest.conversationalQueryAloneCannotTriggerInsight` | COMPLIANT | — |
| Evidence-based insight triggering from assessment evidence (spec §4) | Detection from assessment evidence via the wired evaluation path | `InsightEvaluationService.evaluateFromAssessmentResult`; lifecycle wiring (`Feature3ApplicationLifecycle:312`); `Wp08FullLifecycleTest` insight-path test | COMPLIANT | — |
| Financial Goal Management (spec §8) | Lifecycle, progress, history, persistence | `GoalRecord` (5 types, lifecycle, linked-balance read) exists; **no persistence service or application wiring found** | PARTIALLY COMPLIANT | F-C2 |
| Advisory guidance scope validation (SG-06/SG-12-THRESH) | Deterministic classification, ≥95% corpus, 0 F-03 false rejections, 0 missed prohibited | `RequestScopeClassifier`; `Sg12CorpusEvaluationTest` (4 tests, executed in audit: 0 failures); `Wp0903RequestScopeClassifierTest` (9) | COMPLIANT | — |
| Session lifecycle / invalid-session fail-closed (PROP-SESSION) | Single active UUID session; closed/unknown rejected | `AdvisorySessionManager`; `Wp0903AdvisorySessionManagerTest` (4) | COMPLIANT | — |
| AI response handling, logging, fallback (spec §20.4) | Log-before-display both boundaries; fallback outcomes | `AIHelper.logReply` before return; `AdvisoryGuidanceService.handleInScope`; `Wp0803AiIntegrationVerificationTest` (12) | COMPLIANT | — |
| Action Plans (spec §7) | Execution registry, idempotency, dispatch | `advisor/action/*` exists; **no wiring outside the package** | PARTIALLY COMPLIANT | F-C3 |

## B. Cross-Feature Contracts and Ownership

| Requirement / Decision | Expected Compliance | Implementation Evidence | Status | Finding ID |
|---|---|---|---|---|
| F1/F2 evidence via approved read interfaces only | No direct store access | `F1EvidenceAdapter` (service reads only), `F2EvidenceAdapter` (F2ReadAdapter only) | COMPLIANT | — |
| F3 never writes F1/F2 financial records | Zero file writes in adapters | grep: 0 `Files.write`/`FileChannel.open` in both adapters | COMPLIANT | — |
| No `STANDARD` as recurring-income evidence | MNRI fail-safe (post pre-finalisation) | `EvidenceAssembler` MNRI block; `Wp0604…` tests | COMPLIANT | — |
| No completeness inference from AVAILABLE summary | AME fail-safe (post pre-finalisation) | `EvidenceAssembler` AME block; `Wp0604…` tests | COMPLIANT | — |
| Month-scoped retrieval, month-key discipline (CR-03) | Single-month enforcement; caller-owned keys | `F1EvidenceAdapter.retrieve` / `F2EvidenceAdapter.retrieve` single-month guards; assembler B07 validation | COMPLIANT | — |
| Java authoritative for calculations; AI advisory-only | No AI-computed financials | `AdvisoryPromptBuilder` advisory-only header; spec CF-02 tests | COMPLIANT | — |
| Shared ID counter via approved `IdCounterManager` (C-4 as activated) | Allocation through shared counter; fail-closed when absent | `AssessmentPersistenceStartupService` constructor javadoc ("activated by C4-WP02"); `CrossFeatureCounterIntegrationTest` | COMPLIANT | — |
| Session IDs not from shared counter (PROP-SESSION) | F3-local UUIDs | `AdvisorySessionManager.startSession` (`UUID.randomUUID`) | COMPLIANT | — |
| Guidance frequency vocabulary not invented (D-1) | INSUFFICIENT with raw text preserved | `F1EvidenceAdapter.debtCommitments` CP01-05; `Wp0604…rawFrequencyTextsPreserved` | COMPLIANT | — |

## C. Architecture Compliance

| Requirement / Decision | Expected Compliance | Implementation Evidence | Status | Finding ID |
|---|---|---|---|---|
| Five-component architecture (PROP-ARCH) | Exact components and responsibilities | All five present; structural test `aiComponentsHoldNoFinancialServiceReferences` | COMPLIANT | — |
| No financial mutation deps in AI components | Zero mutation-service references | Same structural test (post Work F-2 correction incl. `AdvisoryFacade`) | COMPLIANT | — |
| FAC-AI-API additive methods | `startGuidanceSession/endGuidanceSession/requestGuidance` on facade | `AdvisoryFacade.java:330,342,354`; `Wp0903AdvisoryGuidanceIntegrationTest` | COMPLIANT | — |
| `requestAssessment`/`AdvisoryResult` preserved (FAC-1..4) | Backward compatible | `AdvisoryFacade.requestAssessment` unchanged; `Wp0605AdvisoryFacadeTest` | COMPLIANT | — |
| `AdvisoryPromptBuilder` supporting only | Not a replacement component | Listed separately in structural test; no approved role assigned | COMPLIANT | — |
| Transport invoked only for IN_SCOPE | Rejected/clarification/invalid never reach AI | `AdvisoryGuidanceService` switch; `Wp0903AdvisoryGuidanceIntegrationTest` (aiCalls=0) | COMPLIANT | — |

## D. Technical Design and Decision Compliance

| Requirement / Decision | Expected Compliance | Implementation Evidence | Status | Finding ID |
|---|---|---|---|---|
| PROP-PROHIB mixed safe+prohibited whole rejection | REJECTED_OUT_OF_SCOPE + audit | `Wp0903RequestScopeClassifierTest.mandatoryProhibited…ZeroMisses`; guidance integration test | COMPLIANT | — |
| PROP-BOUND input boundary (4,000 chars, no silent truncation) | `INPUT_BOUND_EXCEEDED` audit for >4,000 non-blank | `RequestScopeClassifier.MAX_INPUT_CHARS`; classifier tests | COMPLIANT | — |
| SG-10-BOUND context bounds (6 exchanges/6,000 chars) | Oldest-first eviction, no truncation | `AdvisorySessionManager` constants + `Wp0903AdvisorySessionManagerTest` boundary test | COMPLIANT | — |
| D-B `AILoggingException` limited to ai_log failures | Separate catch, no string matching | `AIHelper.logReply` (only throw site); `AdvisoryGuidanceService` distinct catch | COMPLIANT | — |
| D-C finish_reason deferral | Known limitation, ask(String) unchanged | Source comment in `handleInScope`; `AIHelper` untouched | COMPLIANT (deferred by decision) | — |
| PROP-SCHEMA 4-column rejected-request audit | eventTimestamp/eventType/reasonCode/ruleVersion only | `RejectedRequestLogger` encode; `Wp0903RejectedRequestLoggerTest.writesHeaderAnd4ColumnRecord…` | COMPLIANT | — |
| PROP-PATH runtime path + dual lock + single-channel force | `data/f3_rejected_requests.txt(.lock)` | `RejectedRequestLogger` implementation + tests incl. fail-closed test | COMPLIANT | — |
| D-E retention 30/30/90 | Constants enforced | `RetentionPurgeService` constants (lines 33–34 area); purge tests | COMPLIANT | — |
| D-E-PURGE startup purge, safe cleanup | Purge implemented for the three approved files, format-fail-safe | `RetentionPurgeService` incl. `purgeAiLog` fail-safe parsing; purge tests | PARTIALLY COMPLIANT (technical implementation compliant static+unit; Amzar coordination evidence NOT VERIFIED) | F-C5 |
| PROP-SESSION shutdown closes active session | Graceful Option A | `AdvisorySessionManager.closeOnShutdown`; lifecycle `shutdown()` delegation | COMPLIANT | F-C7 (documented limitation) |
| CR01-11 guidance-hook triggering behaviour (owner review outstanding) | Distinct from query-trigger prevention (COMPLIANT above): the hook is wired but its intended triggering behaviour remains an owner-review item | `AdvisoryGuidanceService` CR01-11 comment; hook not wired to evidence source | PENDING DEPENDENCY | F-C7 |

## E. WIX1002 Development Constraints

| Requirement / Decision | Expected Compliance | Implementation Evidence | Status | Finding ID |
|---|---|---|---|---|
| No Java Collections for production object storage (§4.2) | Arrays + counters only in `advisor/` | grep: zero production matches; standing test `productionAiSourcesUseZeroJavaCollectionsFramework` | COMPLIANT | — |
| Custom exception classes | AdvisoryValidation/RejectedRequestLogging/StateIntegrity/PersistenceFormat/AIService/AILogging | `advisor/exception/*`, `storage/codec/PersistenceFormatException`, `service/AI*Exception` | COMPLIANT | — |
| TXT file persistence, UTF-8 | Approved codec | `TxtRecordCodec` (escape/null-token round-trip documented); `Wp04StoresAndRepositoriesTest` decode round-trips | COMPLIANT | — |
| Inheritance/polymorphism where required | `FinancialRecord` abstract polymorphic base (F2, consumed not owned); F3 `MnriResult`/records | Observed; F3 uses records/classes appropriately | COMPLIANT | — |
| Input validation and error handling | Boundary validation, fail-closed | Facade boundary checks; mapper non-AVAILABLE reason requirement; B07 validation | COMPLIANT | — |
| Test-tree hygiene (single canonical test root) | No duplicate/mistyped roots | `src/test/java/com/errorocc8/smarttudentbudgettracker/` legacy root with stale-class discovery failure observed | NON-COMPLIANT | F-C1 |

## F. Persistence, Data Integrity and Security

| Requirement / Decision | Expected Compliance | Implementation Evidence | Status | Finding ID |
|---|---|---|---|---|
| UTF-8 record encoding/decoding | Round-trip safe | `TxtRecordCodec` encode/decode contract + tests | COMPLIANT | — |
| Pipe escaping + null representation | Escape rules + distinct null token | `TxtRecordCodec` (`NULL_TOKEN "\\N"`, escape switch) | COMPLIANT | — |
| Durability: WAL dual lock + force | Assessed append durability | `WriteAheadJournal` (dual lock, `force(true)`); `G20WriteAheadJournalLockingTest` | COMPLIANT (static + unit) | — |
| Rejected-request same-channel write + durability | Single FileChannel + force under lock | `RejectedRequestLogger` + tests | COMPLIANT (static + unit) | — |
| ID allocation non-reuse | Counter-managed, duplicate rejected | `IdCounterManager`, snapshot repository duplicate rejection (I-2); coordinator tests | COMPLIANT | — |
| API key not hardcoded / not in F3 | Key only in AIHelper via config.txt | grep `advisor/`: no key handling; classifier treats key terms as sensitive targets | COMPLIANT | — |
| No sensitive data in prompts/logs | Reply-only ai_log; minimal prompt evidence | D-A tests (`ai_log` reply-only vs history query+reply); prompt builder minimal summary | COMPLIANT | — |
| Retention of `data/f3_insights.txt` | Defined window | No approved retention policy exists for the insight file, so runtime long-term retention behaviour cannot be verified against a policy; growth unbounded | NOT VERIFIED (no approved policy exists to verify against) | F-C4 |
| Runtime concurrency beyond unit tests | OS-level contention | Unit/lock tests only; no multi-process runtime evidence | NOT VERIFIED | — |

## G. AI Integration Compliance

| Requirement / Decision | Expected Compliance | Implementation Evidence | Status | Finding ID |
|---|---|---|---|---|
| `AIHelper.ask(String)` unchanged & backward compatible | Signature intact, F1 callers unaffected | Source unchanged in this batch; `AIHelperTest` | COMPLIANT | — |
| AI advisory-only; no financial mutation via AI | Structural + behavioural proof | `Wp0803…aiGuidancePathsCannotMutateFinancialState` (F1+F2+F3 snapshots, 4 facade scenarios) | COMPLIANT | — |
| Goal-record mutation isolation | Verified | No wired goal persistence → unverifiable | NOT VERIFIED | F-C2 / WP08-03 limitation 4 |
| Live provider connectivity | Verified | config unavailable | NOT VERIFIED | — |
| Web Search (D-D) | Pending external verification | Not implemented | PENDING DEPENDENCY | — |
| D-C finish_reason | Deferred v1 | Recorded limitation | COMPLIANT (as deferred) | — |
| `ai_log.txt` purge coordination (Amzar) | Coordination evidenced | Purge implemented; coordination status unknown | NOT VERIFIED | F-C5 |
| Consent gating (CF-04) | Education level only with consent | `AdvisoryPromptBuilder` + guidance integration test | COMPLIANT | — |

## Summary counts (verified recount of every requirement row above)

Requirement rows by section: A 15 · B 9 · C 6 · D 11 · E 6 · F 9 · G 8 — **total 64**.

Primary status counts (the four qualified COMPLIANT entries — "deferred by decision",
"static + unit" ×2, "as deferred" — are COMPLIANT with a qualification note):

- COMPLIANT: **52**
- PARTIALLY COMPLIANT: **3** (D-E-PURGE coordination evidence F-C5; Goal Management F-C2; Action Plans F-C3)
- NON-COMPLIANT: **1** (test-tree hygiene F-C1 — non-production)
- NOT VERIFIED: **5**
- PENDING DEPENDENCY: **3**
- NOT APPLICABLE: 0
- **Total: 64**

Note: an earlier draft of this matrix's summary line stated 41 rows/28 COMPLIANT and the
review report stated 39 assessed requirements; both were miscounts. The verified count is 64..
