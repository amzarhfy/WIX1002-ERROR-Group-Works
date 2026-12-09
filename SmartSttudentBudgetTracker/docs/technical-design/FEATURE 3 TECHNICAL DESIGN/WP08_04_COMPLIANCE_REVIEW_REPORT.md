# WP08-04 — Feature 3 Compliance Review Report

**Work Package:** WP08-04 · **Owner:** Khairul · **Date:** 2026-12-08
**Nature:** AUDIT-ONLY. No source, test, configuration or documentation was modified; no Git
history-changing operation was performed. Only non-mutating inspection commands and existing
test executions were used.

---

## 1. Executive summary

Overall the Feature 3 implementation is **substantially compliant** with the approved
specification, contracts, architecture and constraints, with several important confirmations
achieved during the recent WP08 pre-finalisation batch:

- AME no longer treats summary availability or transaction existence as month completeness
  (`EvidenceAssembler` fail-safe), and MNRI no longer treats `TransactionRole.STANDARD` as
  recurrence evidence — both fail safe to `INSUFFICIENT` with the upstream dependency recorded.
- The five-component AI architecture and FAC-AI-API are intact, with structural tests proving
  no financial mutation service references in any approved component (including `AdvisoryFacade`).
- No F3 production code writes to F1/F2 files; adapters are read-only by construction.
- Plain arrays/counters are enforced across `advisor/` production code (verified by grep and
  by the standing test `productionAiSourcesUseZeroJavaCollectionsFramework`).

Key residual risks (detailed in the findings register):

- **F-C1 (HIGH):** the legacy test source directory `src/test/java/com/errorocc8/smarttudentbudgettracker/`
  (misspelled package root) produces stale-class discovery failures unless `clean` is run; a
  hygiene issue with real CI risk.
- **F-C2 (MEDIUM):** F3 financial goal records (`advisor/goal/GoalRecord`) have no production
  persistence service or GUI/application wiring; the subsystem is modelled but inert.
- **F-C3 (MEDIUM):** the F3 action subsystem (`advisor/action/*`) is similarly unwired in the
  application/lifecycle composition.
- **F-C4 (MEDIUM):** `data/f3_insights.txt` has **no approved retention policy**: the
  unresolved question is the retention/growth-management policy itself (owner decision), and
  because no policy exists, runtime long-term retention behaviour cannot be verified against
  one. The absence of a policy is not a confirmed runtime failure.

Live provider connectivity, Web Search (D-D), D-C finish_reason handling, F3 goal mutation
isolation, and the CR01-11 guidance-hook triggering question remain NOT VERIFIED / deferred
exactly as carried forward from WP08-03; they are not defects. Note on CR01-11, split into
its two behaviours: **query-trigger prevention** (conversational queries alone cannot trigger
insights) is implemented, tested and COMPLIANT; only the **guidance-hook triggering
behaviour** remains an owner-review item (see F-C7).

## 2. Scope and methodology

Audit-only; evidence gathered from (a) targeted source inspection with file/line references,
(b) approved specification/decision documents, (c) existing executed test suites cited by name
and by what they actually prove, (d) three non-mutating confirmation test runs performed during
this audit (`Wp0903RetentionPurgeServiceTest`, `Sg12CorpusEvaluationTest`,
`Wp0803AiIntegrationVerificationTest` — 18 tests, 0 failures). The full WP08-03 suite was not
repeated (no new compliance reason); the most recent full-suite execution on this working tree
remains 1039 tests / 0 failures (2026-12-08, WP08-03 patch verification).

## 3. Repository and working-tree baseline

- Branch: `feat/f3-g03-insight-integration` (verified, unchanged).
- Working tree: 112 uncommitted/untracked/deleted paths — the authorised uncommitted batch from
  WP08 pre-finalisation, WP08-02, WP08-03 and their reports — **preserved untouched**.
- Project scope: `SmartStudentBudgetTracker/` only.
- No reset, clean, stash, discard, branch switch, commit, push, merge or rebase performed.

## 4. Authority documents reviewed

1. `docs/specifications/FEATURE_3_FINANCIAL_ADVISOR.md` (approved spec; §3.1–3.6 indicators,
   §8 goals, §10/§26 authority, §13 insights, §20 AI, §28 acceptance).
2. `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/WP09-01_DECISION_REGISTER.md` (owner
   approvals: PROP-ARCH, FAC-AI-API, PROP-SESSION, PROP-BOUND, PROP-PROHIB, SG-09/SG-12-THRESH,
   SG-10-BOUND, PROP-PATH, PROP-SCHEMA, D-A, D-B, D-C, D-E, D-E-PURGE).
3. WP09-01 AI design/policy/validator/logging design documents.
4. Cross-feature contracts: `docs/integration/CROSS_FEATURE_DATA_CONTRACTS.md`,
   `INTEGRATION_ARCHITECTURE.md`; F1/F2 read boundaries (`F2ReadAdapter`, `F1EvidenceAdapter`,
   `F2EvidenceAdapter`).
5. `docs/specifications/WIX1002_PROJECT_GUIDELINES.md` (§4.2 arrays; §5 AIHelper contract).
6. Accepted WP08-03 verification report (+ Work F patch supplement §12).
7. Current source and tests as evidence of actual behaviour.

Conflicts between documents: none material found. One clarification recorded: the WP09-01
register's C-4 row ("no shared counter allocation permitted") predates the owner-approved C4-WP02
activation (`AssessmentPersistenceStartupService` shared-counter constructor, javadoc
"activated by C4-WP02"); the later, owner-approved C-4 integration supersedes it. Not treated
as a violation; recorded to prevent future mis-reconciliation.

## 5. Compliance matrix

See `WP08_04_COMPLIANCE_MATRIX.md` (Deliverable 2). Summary — verified by recounting every
requirement row in the matrix: **64 requirements assessed (A 15, B 9, C 6, D 11, E 6, F 9,
G 8) — 52 COMPLIANT, 3 PARTIALLY COMPLIANT, 1 NON-COMPLIANT (F-C1, test-tree hygiene), 5
NOT VERIFIED, 3 PENDING DEPENDENCY, 0 NOT APPLICABLE.** (An earlier draft of this report
stated 39 assessed requirements and the matrix draft stated 41 rows; both were miscounts —
the verified count is 64. The four qualified COMPLIANT entries — "deferred by decision",
"static + unit" ×2, "as deferred" — count as COMPLIANT with qualification notes.)

## 6. Detailed findings

See `WP08_04_FINDINGS_REGISTER.md` (Deliverable 3) for the consolidated register. Key findings
are summarised here with evidence.

### F-C1 — Stale test-source root causes flaky test discovery (HIGH)

- Workstream: E/F (build hygiene, data integrity of verification evidence).
- Evidence: `src/test/java/com/errorocc8/smarttudentbudgettracker/advisor/integration/Wp08FullLifecycleTest.java`
  lives under a misspelled package root; during the WP08-03 patch, surefire failed with
  `NoClassDefFoundError: F1EvidenceAdapter` until `./mvnw clean test-compile`.
- Expected: a single canonical test root. Impact: intermittent CI/test discovery failure —
  not a production defect but a real reliability risk for verification evidence. The finding
  concerns **test-discovery/build hygiene only**; production behaviour is unaffected.
- Confirmed (observed during WP08-03). The HIGH severity is retained as assessed; if the
  owner considers a severity reassessment warranted, that decision remains with Khairul.
- Resolution: migrate the legacy-root test tree to the correct package path (WP08-05
  candidate; test-only, not performed in this audit).

### F-C2 — Goal subsystem modelled but not wired (MEDIUM)

- Workstream: A (spec §8 Goal Management).
- Evidence: `advisor/goal/GoalRecord.java` (five approved GoalTypes, spec-§8.1 javadoc,
  lifecycle `transitionTo`, SAVINGS-linked `readLinkedBalance(SavingsTargetBoundary)`) — but
  no production class outside `advisor/goal/` references `GoalRecord`; no goal persistence
  store/service; no composition-root or lifecycle wiring.
- Expected: spec §8 requires goal lifecycle, progress and history. Impact: Goal Management is
  NOT functional in production; no data-integrity risk (inert), but the spec area is
  unimplemented. Partially verified (model layer only). Resolution: WP08-05+ implementation
  work package or explicit owner deferral.

### F-C3 — Action subsystem unwired (MEDIUM)

- Evidence: `advisor/action/` (`ActionPlanningService`, `OwnerActionDispatcher`,
  `ActionIdempotencyRegistry`, `ResponseCode`) is referenced only within its own package;
  `AdvisoryGuidanceService`'s CR01-11 hook documents that evidence-based triggering remains
  outstanding. Impact: Action Plans are not reachable from the running application. Partially
  verified. Resolution: same as F-C2.

### F-C4 — `data/f3_insights.txt` has no approved retention policy (MEDIUM)

- Evidence: `InsightPersistenceService.DEFAULT_INSIGHTS_PATH = data/f3_insights.txt`
  (`InsightPersistenceService.java:38`); `RetentionPurgeService` covers exactly `ai_log.txt`
  (30 d), `f3_conversation_history.txt` (30 d), `f3_rejected_requests.txt` (90 d)
  (`RetentionPurgeService.java:22–34`).
- Two distinct facts, deliberately separated: **(1)** no approved retention window exists
  for the insight file — an unresolved policy/ownership question for the owner; **(2)** as a
  direct consequence, runtime long-term retention behaviour cannot be verified against any
  approved policy. Fact (2) is an evidence limitation, not a confirmed runtime failure: the
  file persists indefinitely today, and whether that is wrong cannot be judged without a
  policy to compare against.
- Impact: unbounded growth of insight records; no data loss or integrity risk; file format
  and location otherwise compliant. Matrix status: NOT VERIFIED (no approved policy exists
  to verify against). Resolution: owner decision on an insight retention window and growth
  management — do not invent a period or purge requirement.

### F-C5 — `ai_log.txt` purge implemented; Amzar coordination evidence NOT VERIFIED (MEDIUM)

- Evidence: `RetentionPurgeService.java:87` (`purgeAiLog(AI_LOG_RETENTION_DAYS)`), javadoc
  line 22 ("coordinated with Amzar's AIHelper entry format").
- Governing decision: `D-E-PURGE` Option A — "Any cleanup affecting shared `ai_log.txt`
  requires Amzar coordination."
- Two distinct facts, deliberately separated: **(1) technical implementation** — the purge
  exists, follows the approved startup-purge mechanism, parses Amzar's timestamp-block format
  and fails safely on malformed blocks (static + unit evidence, compliant); **(2) coordination
  evidence** — whether the required Amzar coordination actually occurred is not evidenced
  in-repo and is explicitly **NOT VERIFIED**. The implementation is NOT claimed to be
  technically defective; the gap is process-evidence only.
- Impact: process-compliance gap; technical risk only if Amzar's format expectations diverge.
  Resolution: owner records confirmation (or performs the coordination). Purge behaviour not
  modified in this audit, and Amzar not contacted during it.

### F-C6 — Insight file format shares codec but retention/size bound absent (LOW)

- Evidence: `InsightPersistenceService` uses `TxtRecordCodec` (compliant format) but exposes
  no size bound or rotation. Impact: maintainability only. Observation-grade.

### F-C8 — Shutdown-cancellation limitation of in-flight AI requests is documented but inherent (OBSERVATION)

- Evidence: `AdvisorySessionManager.closeOnShutdown` javadoc (Option A graceful shutdown
  limitation). Compliant with the approved decision; recorded so the limitation is not later
  misread as a defect.

## 7. Known limitations and unresolved dependencies (carried forward accurately)

1. Live ILMU provider connectivity: **NOT VERIFIED** (config unavailable at WP08-03).
2. Web Search: **PENDING EXTERNAL VERIFICATION (D-D)**; not implemented.
3. D-C `finish_reason` handling: **DEFERRED** (approved v1 limitation).
4. F3 financial-goal mutation isolation: **NOT VERIFIED** (WP08-03 §12.7 — no wired goal
   persistence service in the fixture).
5. CR01-11 guidance-hook triggering behaviour: **PENDING OWNER REVIEW** — distinct from
   query-trigger prevention, which is implemented and tested (COMPLIANT). The hook is wired
   but its intended triggering behaviour awaits the owner decision; queries never generate
   insights (compliant by design).
6. `ai_log.txt` purge: technical implementation compliant (static + unit); **Amzar
   coordination evidence NOT VERIFIED** (see F-C5).

## 8. Risk assessment

- **Data integrity / ownership:** LOW residual risk. F3 adapters are provably read-only
  (zero `Files.write`/`FileChannel.open` in `F1EvidenceAdapter`/`F2EvidenceAdapter`);
  assessment persistence is F3-owned; shared counter integration is owner-activated and
  fail-closed when absent.
- **Fabrication risk:** LOW after the pre-finalisation corrections — unsupported evidence
  (AME completeness, MNRI recurrence, DCRI vocabulary, PAS DPD) yields `INSUFFICIENT` with
  recorded dependencies, verified by `Wp0604EvidenceAssemblyTest` (36 tests) and
  `Wp08FullLifecycleTest` (8 tests).
- **Architecture:** LOW. Structural tests + source inspection confirm five-component
  boundaries; `AiTransportPort` is invoked only inside `case IN_SCOPE`.
- **Operational/CI:** MEDIUM — F-C1 flaky discovery is the most likely near-term disruption.
- **Scope gaps:** MEDIUM — goals and actions unimplemented (F-C2/F-C3) but inert; honest
  disclosure rather than silent non-compliance.

## 9. Recommended WP08-05 resolution priorities

1. F-C1 — canonicalise the test tree (mechanical, high CI-value).
2. F-C5 — obtain/record Amzar coordination confirmation for `ai_log.txt` purge (documentation).
3. F-C4 — owner decision on insight retention window.
4. F-C2/F-C3 — owner prioritisation: implement or formally defer Goal Management and Action
   Plans (spec §7/§8 scope decision).
5. Retain (do not reopen): C-4 integration, DCRI/PAS deferrals, D-C, D-D, CR01-11.

## 10. Overall compliance assessment

**SUBSTANTIALLY COMPLIANT.** No CRITICAL findings. One HIGH finding is test-tree hygiene, not
production behaviour. Core obligations — ownership boundaries, read-only consumption, fail-safe
eligibility, four-domain FHS with 2-of-4 threshold, mandatory-ODTI discipline, AI advisory-only
architecture, WIX1002 constraints, persistence durability/locking — are implemented and
evidenced. Remaining gaps are disclosed scope gaps (goals/actions) and carried-forward external
dependencies, not silent non-compliance.

## 11. Explicit list of requirements that could NOT be verified

1. Live provider connectivity and real `finish_reason` behaviour (needs configured key; D-C).
2. Web Search capability (needs D-D external verification).
3. Runtime durability/locking under concurrent processes beyond the executed lock/purge unit
   tests (G-20 lock test passes; OS-level contention beyond test scope).
4. F3 goal record persistence and mutation isolation (no production wiring/fixture access).
5. Amzar coordination status for `ai_log.txt` purge (out-of-repo fact).
6. Insight record long-term retention behaviour (no approved window specified).
7. GUI-layer integration of F3 (no GUI production code in audited scope).
