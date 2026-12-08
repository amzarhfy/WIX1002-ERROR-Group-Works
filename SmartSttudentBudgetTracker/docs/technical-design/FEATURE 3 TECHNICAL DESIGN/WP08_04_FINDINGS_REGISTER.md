# WP08-04 — Findings Register (sorted by severity)

Audit-only batch. No fixes applied. Finding IDs are referenced from
`WP08_04_COMPLIANCE_REVIEW_REPORT.md` and `WP08_04_COMPLIANCE_MATRIX.md`.

---

## F-C1 — HIGH — Stale test-source root causes intermittent test-discovery failure

- **Workstream:** E/F (build/verification hygiene).
- **Governing requirement:** accurate, reproducible verification evidence (general
  engineering obligation; DEVELOPMENT_WORKFLOW DoD — tests must run reliably).
- **Evidence:** `src/test/java/com/errorocc8/smarttudentbudgettracker/advisor/integration/Wp08FullLifecycleTest.java`
  exists under a misspelled package root (directory `smarttudentbudgettracker`, declared
  package `smartsttudentbudgettracker`). During the WP08-03 patch this produced a surefire
  `TestEngine 'junit-jupiter' failed to discover tests` → `NoClassDefFoundError:
  F1EvidenceAdapter`, resolved only by `./mvnw clean test-compile`.
- **Actual behaviour:** stale classes from the legacy root can shadow discovery; builds are
  clean-sensitive.
- **Expected behaviour:** one canonical test root; no stale-class shadowing.
- **Impact/risk:** intermittent CI/verification failure; risk of misreporting build results.
  No production impact.
- **Confirmed.** Observed once under specific compile-order conditions (reproduced
  reliably before clean; cleared after clean).
- **Resolution direction (WP08-05):** migrate the legacy-root test tree to the canonical
  `smartsttudentbudgettracker` path; mechanical, test-only.

## F-C2 — MEDIUM — Financial Goal Management modelled but not wired (spec §8)

- **Workstream:** A (spec compliance).
- **Governing requirement:** spec §8 — goal lifecycle, progress, history, SAVINGS-goal
  one-to-one integration with F1 Custom Saving Targets.
- **Evidence:** `advisor/goal/GoalRecord.java` (five spec-§8.1 `GoalType`s at line 159;
  `transitionTo`; `readLinkedBalance(SavingsTargetBoundary)`) — grep shows **no production
  reference to `GoalRecord` outside `advisor/goal/`**; no goal persistence store/service;
  absent from `Feature3CompositionRoot`/`Feature3ApplicationLifecycle`.
- **Actual:** model layer only; no runtime goal functionality or persistence.
- **Expected:** functional goal subsystem per spec §8.
- **Impact:** spec-area scope gap; users cannot manage goals through F3. No data-integrity
  or fabrication risk (inert code, no persistence, no GUI claims).
- **Partially verified** (model inspection complete; runtime behaviour absent by
  construction).
- **Resolution direction:** owner decision — implement in a future WP or record formal
  deferral; do not treat as a runtime defect until wiring is attempted.

## F-C3 — MEDIUM — Action Plan subsystem unwired (spec §7)

- **Workstream:** A.
- **Governing requirement:** spec §7 Action Plans (execution registry, idempotency, dispatch).
- **Evidence:** `advisor/action/` (`ActionPlanningService`, `OwnerActionDispatcher`,
  `ActionIdempotencyRegistry`, `ResponseCode`) referenced only within its own package; the
  guidance CR01-11 hook documents evidence-based triggering as outstanding.
- **Impact:** Action Plans unreachable in production; inert, no integrity risk.
- **Partially verified.**
- **Resolution direction:** same as F-C2.

## F-C4 — MEDIUM — No approved retention policy for `data/f3_insights.txt`

- **Workstream:** F (retention), D (D-E/D-E-PURGE).
- **Governing requirement:** D-E defines retention only for `ai_log.txt` (30 d),
  `f3_conversation_history.txt` (30 d), `f3_rejected_requests.txt` (90 d); no insight-file
  window is approved.
- **Evidence:** `InsightPersistenceService.java:38–39` (`DEFAULT_INSIGHTS_PATH =
  data/f3_insights.txt`); `RetentionPurgeService.java:22–34` covers exactly the three
  approved files.
- **Two distinct facts (separated deliberately):** (1) no approved retention window exists
  for the insight file — an unresolved policy/growth-management question for the owner;
  (2) as a direct consequence, runtime long-term retention behaviour cannot be verified
  against any approved policy. Fact (2) is an evidence limitation, NOT a confirmed runtime
  failure: the file persists indefinitely today, and whether that is wrong cannot be judged
  without a policy to compare against.
- **Impact:** unbounded insight-record growth; no integrity loss; format and location
  otherwise compliant.
- **Status:** evidence limitation — matrix primary status NOT VERIFIED (no approved policy
  exists to verify against).
- **Resolution direction:** owner decision on an insight retention window and growth
  management; do not invent a period or introduce a purge requirement.

## F-C5 — MEDIUM — `ai_log.txt` purge implemented; Amzar coordination evidence NOT VERIFIED

- **Workstream:** D (D-E-PURGE).
- **Governing decision:** D-E-PURGE Option A — "Any cleanup affecting shared `ai_log.txt`
  requires Amzar coordination."
- **Evidence:** `RetentionPurgeService.java:87` (`aiRemoved = purgeAiLog(AI_LOG_RETENTION_DAYS)`),
  javadoc line 22 notes coordination with Amzar's entry format; purge fails safely on
  malformed timestamp blocks (lines 120–144).
- **Two distinct facts (separated deliberately):** (1) **technical implementation** — the
  purge exists, follows the approved startup-purge mechanism, parses Amzar's timestamp-block
  format and fails safely on malformed blocks (static + unit evidence, compliant); (2)
  **coordination evidence** — whether the required Amzar coordination actually occurred is
  not evidenced in-repo and is explicitly **NOT VERIFIED**.
- **Impact:** process-compliance gap rather than a technical defect; risk only if Amzar's
  `ai_log.txt` format expectations diverge. The implementation is NOT claimed to be
  technically defective.
- **Status:** partially verified — technical implementation compliant (static + unit);
  coordination sub-status NOT VERIFIED.
- **Resolution direction:** owner records confirmation (or performs the coordination); no
  code change indicated; Amzar was not contacted during this audit.

## F-C6 — LOW — Insight persistence lacks size bound / rotation

- **Workstream:** F.
- **Evidence:** `InsightPersistenceService` (TXT codec compliant) exposes no record-count
  bound; related to F-C4.
- **Impact:** maintainability only. **Confirmed (static).**
- **Resolution direction:** bundle with F-C4 decision.

## F-C7 — OBSERVATION — CR01-11 guidance-hook triggering behaviour pending owner review

- **Two distinct behaviours (separated deliberately):**
  1. **Query-trigger prevention** — conversational queries alone cannot trigger insights.
     This is implemented and tested (`G03InsightIntegrationTest.conversationalQueryAloneCannotTriggerInsight`)
     and is **COMPLIANT** in the matrix (spec §4.1/CF-02 row). It is NOT pending.
  2. **Evidence-based triggering via the CR01-11 guidance hook** — the hook is wired
     (`AdvisoryGuidanceService` constructor, CR01-11 owner-review note) but its intended
     triggering behaviour remains an **owner-review item**; evidence-based insight detection
     already flows through `InsightEvaluationService.evaluateFromAssessmentResult`
     (COMPLIANT row, spec §4).

## F-C8 — OBSERVATION — Graceful-shutdown limitation of in-flight AI requests

- **Evidence:** `AdvisorySessionManager.closeOnShutdown` javadoc (Option A): a request that
  already passed entry validation may complete; shutdown-closed session may complete
  gracefully once. Approved decision; documented so it is not later misread as a defect.

## F-C9 — OBSERVATION — WP09-01 register C-4 row predates owner-approved C4-WP02 activation

- **Evidence:** register §2 C-4 ("no shared counter allocation permitted") vs
  `AssessmentPersistenceStartupService` constructor javadoc ("C-4 integration point,
  activated by C4-WP02") and `CrossFeatureCounterIntegrationTest`.
- **Status:** later owner-approved activation supersedes the register row; recorded so the
  documents are not silently reconciled. Not a violation.

## Evidence limitations (NOT VERIFIED categories — not defects)

1. Live provider connectivity (config unavailable; D-C bounds real finish_reason behaviour).
2. Web Search capability pending D-D (Khairul + Amzar).
3. OS-level runtime concurrency/durability beyond executed lock/purge unit tests
   (`G20WriteAheadJournalLockingTest`, `Wp0903RejectedRequestLoggerTest`,
   `ConversationHistoryReadLockTest` — all passing; static + unit evidence only).
4. F3 goal-record mutation isolation (no wired goal persistence; WP08-03 §12.7 limitation).
5. Amzar coordination status for `ai_log.txt` purge (out-of-repo fact).
6. GUI-layer integration of F3 (no GUI production code in audit scope).

## Test evidence cited during the audit (executed, non-mutating)

| Test | What it actually proves |
|---|---|
| `Sg12CorpusEvaluationTest` (4 tests, run in audit, 0 failures) | Curated corpus ≥95% accuracy, 0 mandatory F-03 false rejections, 0 missed prohibited cases |
| `Wp0903RetentionPurgeServiceTest` (2 tests, run in audit, 0 failures) | 90-day rejected-request purge removes expired entries safely, keeps recent ones |
| `Wp0803AiIntegrationVerificationTest` (12 tests, run in audit, 0 failures) | Transport failure modes; both log-before-display boundaries; F1+F2+F3 mutation isolation across 4 facade scenarios; five-component structural isolation |
| `Wp0604EvidenceAssemblyTest` (36 tests, prior run) | AME/MNRI fail-safe eligibility; status translation; no fabrication |
| `Wp08FullLifecycleTest` (8 tests, prior run) | Historical lifecycle: FHS 2-of-4, NCF ordering, insight path, future-date rejection |
| Full suite (1039 tests, prior run, WP08-03 patch) | Whole-project regression health at audit time |
