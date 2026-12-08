# WP08-03 — AIHelper ↔ Feature 3 Integration Verification Report

**Work Package:** WP08-03 · **Feature:** Feature 3 — Financial Advisor · **Owner:** Khairul
**Date:** 2026-12-08 · **Nature:** Verification-only batch (no production-code changes)
**Supplement:** WP08-03 FINAL WORK F MUTATION-ISOLATION VERIFICATION PATCH (test-only) — see §12.

---

## 1. Branch and working-tree preservation

- Branch: `feat/f3-g03-insight-integration` (unchanged throughout).
- The pre-existing authorised uncommitted working state (110 untracked/modified paths from
  prior WP08 batches) was preserved exactly: no reset, clean, stash, discard, commit, push,
  merge, rebase, or any history-changing operation was performed.
- Git pre-work protocol constraint: branch creation/switching was not possible over the
  authorised uncommitted state; per the work order the state was preserved and the batch
  executed on the current branch.

## 2. Files inspected (source)

- `service/AIHelper.java`, `service/AIServiceException.java`, `service/AILoggingException.java`
- `advisor/ai/AiTransportPort.java`, `AIHelperTransportAdapter.java`, `AdvisoryGuidanceService.java`,
  `AdvisorySessionManager.java`, `AdvisoryPromptBuilder.java`, `RequestScopeClassifier.java`,
  `RejectedRequestLogger.java`, `ConversationHistoryStore.java`, `RetentionPurgeService.java`,
  `ScopeClassificationResult.java`, `ScopeDecision.java`, `RejectionReasonCode.java`, `GuidanceTurn.java`
- `advisor/application/AdvisoryFacade.java`, `AdvisoryGuidanceRequest.java`,
  `AdvisoryGuidanceResult.java`, `GuidanceOutcome.java`
- Approved designs: `WP09-01_AI_INTEGRATION_TECHNICAL_DESIGN.md`,
  `WP09-01_REQUEST_SCOPE_POLICY.md`, `WP09-01_REQUEST_SCOPE_VALIDATOR_DESIGN.md`,
  `WP09-01_REJECTED_REQUEST_LOGGING_DESIGN.md`, `WP09-01_DECISION_REGISTER.md`

## 3. Test files added/modified (test-only)

| File | Change |
|---|---|
| `advisor/ai/Wp0803AiIntegrationVerificationTest.java` | **Added** — 12 tests filling the AI-01/05/09 coverage gaps (transport failure modes, F3 history log-before-display, mutation isolation) |
| `advisor/integration/Wp08FullLifecycleTest.java` | **Modified (Work G)** — historical fixture transactions now validate against `ASSESSMENT_TODAY` (2027-04-08); new negative future-date test through the production validation path |

Existing suites reused without duplication: `AIHelperTest`, `Wp0903AdvisoryGuidanceIntegrationTest`,
`Wp0903RequestScopeClassifierTest`, `Wp0903AdvisorySessionManagerTest`,
`Wp0903RejectedRequestLoggerTest`, `Wp0903RetentionPurgeServiceTest`,
`Sg12CorpusEvaluationTest`, `ConversationHistoryQueryTest`, `ConversationHistoryReadLockTest`,
`Wp0904AAiLogFileLockTest`, `AIHelperLiveCapabilityProbeTest`.

## 4. AI-01 … AI-10 verification matrix

| ID | Requirement | Test class/method | Result |
|---|---|---|---|
| AI-01 | HTTP POST construction, endpoint/model config, auth header from `config/config.txt` (never hardcoded), UTF-8 handling | `AIHelperTest.sendsPromptAndLogsReplyBeforeReturningIt`, `.escapesQuotesAndNewlinesInPrompt`; `Wp0803…utf8PromptAndReplyRoundTripPreservesMultilingualCharacters` | **PASS** |
| AI-01 | Successful reply extraction; reply returned only after successful `ai_log.txt` logging | `AIHelperTest.sendsPromptAndLogsReplyBeforeReturningIt`; `Wp0803…answeredExchangePersistsQueryAndReplyBeforeReturningOutcome` | **PASS** |
| AI-01 | HTTP non-2xx handling | `Wp0803…httpNonSuccessStatusIsRejectedWithoutLogOrReply` (HTTP 500 → `AIServiceException`, no log) | **PASS** |
| AI-01 | Connect/read timeout | `Wp0803…readTimeoutProducesServiceUnavailableException` (deterministic 200 ms read timeout vs 3 s delayed local server) | **PASS** |
| AI-01 | Connection/network failure | `Wp0803…connectionRefusedProducesServiceUnavailableException` (stopped local server) | **PASS** |
| AI-01 | Malformed response / unexpected shape | `AIHelperTest.rejectsMalformedResponseWithoutWritingALog`; `Wp0803…malformedAndEmptyRepliesAreRejectedBeforeLogging` | **PASS** |
| AI-01 | Missing config / missing key | `AIHelperTest.failsClearlyWhenConfigIsMissing`; `Wp0803…missingKeyInsideConfigIsDistinctFromMissingFile` | **PASS** |
| AI-01 | Logging failure withholds reply (`AILoggingException`) | `AIHelperTest.withholdsReplyWhenLoggingFails`; `Wp0903AdvisoryGuidanceIntegrationTest.mapsAiLoggingExceptionSeparately…` (no string matching; distinct catch blocks) | **PASS** |
| AI-02 | Prompt: latest query, untrusted fencing, advisory-only instruction, minimal evidence, no silent truncation, 4,000-char latest-query boundary | `Wp0903AdvisoryGuidanceIntegrationTest.orchestratesEndToEndSessionIsolationConsentGatingAndSeparateLogs` (prompt inspection); `Wp0903RequestScopeClassifierTest.overLength…`, `.exact4000CharValidQueryRemainsEvaluatedNormally`; `AdvisoryPromptBuilder` source review (BEGIN/END UNTRUSTED fencing; advisory-only rules header; assessment context = summary counts/status only, never raw stores) | **PASS** |
| AI-03 | Education-level consent gating | `Wp0903AdvisoryGuidanceIntegrationTest` (consent=false omits level; consent=true includes; new session → no inherited consent) | **PASS** |
| AI-03/SG-10-BOUND | Session bounds: single active UUID session, replace-on-start, closed/unknown fail closed, 6 exchanges / 6,000 chars, oldest-first removal, no message truncation, shutdown closes | `Wp0903AdvisorySessionManagerTest` (4 tests, incl. boundary at 6/6,000 and reservation commit boundary); source constants `MAX_CONTEXT_EXCHANGES=6`, `MAX_CONTEXT_CHARS=6_000` | **PASS** |
| AI-04 | Response handling: null / empty / whitespace / malformed / exception → approved `GuidanceOutcome` fallbacks, no stack traces/keys to GUI | `Wp0803…nullReplyFromTransportProducesAiUnavailableFallbackWithoutHistoryWrite`, `.malformedAndEmptyRepliesAreRejectedBeforeLogging`; `Wp0903AdvisoryGuidanceIntegrationTest` (AI-unavailable, logging-failed outcomes) | **PASS** |
| AI-05 | AIHelper log-before-display: reply written before `ask()` returns; logging failure → `AILoggingException`, no reply; distinct from `AIServiceException` without string matching | `AIHelperTest`; `Wp0903AdvisoryGuidanceIntegrationTest.mapsAiLoggingExceptionSeparately…` (source-verified separate `catch (AILoggingException)` before `catch (AIServiceException)`) | **PASS** |
| AI-05 | F3 history log-before-display: query+reply persisted before `ANSWERED`; persistence failure → `FALLBACK_LOGGING_FAILED`, reply not returned, session not completed; rejected requests never in history | `Wp0803…historyPersistenceFailureWithholdsAnsweredOutcomeAndSkipsSessionCompletion`, `.answeredExchangePersistsQueryAndReplyBeforeReturningOutcome`; `aiGuidancePathsCannotMutateFinancialState` asserts history contains no rejected query | **PASS** |
| AI-06 | AI unavailable → approved fallback; core F1/F2 operations unaffected | `Wp0903AdvisoryGuidanceIntegrationTest`; `AIHelperLiveCapabilityProbeTest` (CONFIG_UNAVAILABLE fallback path) | **PASS** |
| AI-06 | Missing config, missing key, invalid config, connection refused, non-2xx, timeout, malformed, missing/empty reply, `AILoggingException`, `RejectedRequestLoggingException`, history failure — all deterministic, no real key | `Wp0803AiIntegrationVerificationTest` (12 tests) + `AIHelperTest` (5) + `Wp0903AdvisoryGuidanceIntegrationTest` | **PASS** |
| AI-07 | Audit failure fails closed; no rejected request reaches transport | `Wp0803…rejectedRequestAuditFailureThrowsAndNeverInvokesTransport` (counter-verified 0 transport calls); `Wp0903AdvisoryGuidanceIntegrationTest.rejectedAndClarifiedRequestsNeverReachAiHelperAndFailClosedOnAuditFailure` | **PASS** |
| AI-08 | Invalid session / clarification / non-scope paths never reach `AiTransportPort` | `Wp0903AdvisoryGuidanceIntegrationTest` (aiCalls counter: 0); source-verified single `aiTransport.ask` inside `case IN_SCOPE` only | **PASS** |
| AI-09 | Scope gate pipeline: in-scope→transport; ambiguous→clarification; independent mixed→clarification; unrelated→rejected+audited; prohibited→rejected; mixed safe+prohibited→whole rejection; quoted/negated no false rejection; >4,000→`INPUT_BOUND_EXCEEDED` | `Wp0903RequestScopeClassifierTest` (9 tests incl. F-03 zero false rejections, zero prohibited misses); `Sg12CorpusEvaluationTest` (≥95% corpus, 0 false rejections, 0 missed prohibited); `Wp0903AdvisoryGuidanceIntegrationTest` (PROP-PROHIB whole-request rejection with 4-column audit) | **PASS** |
| AI-09 | Java financial authority / mutation isolation | `Wp0803…aiGuidancePathsCannotMutateFinancialState` (authoritative state snapshot identical before/after ANSWERED, REJECTED, FALLBACK paths); `.aiComponentsHoldNoFinancialServiceReferences` (structural proof: five PROP-ARCH components hold no F1/F2 service references); `AdvisoryPromptBuilder` sends only summary counts/status, never raw stores | **PASS** |
| AI-10 (live) | Live provider connectivity | `AIHelperLiveCapabilityProbeTest` → **CONFIG_UNAVAILABLE** (`config/config.txt` absent in this environment) | **NOT VERIFIED** |
| D-D | Web Search | Pending external verification (Khairul + Amzar); not implemented, not tested | **NOT VERIFIED (pending D-D)** |

## 5. Commands executed and results

1. `./mvnw test-compile` — success.
2. `./mvnw test -Dtest=Wp08FullLifecycleTest` — **8/8 pass** (incl. new future-date negative test).
3. `./mvnw test -Dtest=Wp0803AiIntegrationVerificationTest` — **12/12 pass**.
4. `./mvnw test -Dtest=Wp0803AiIntegrationVerificationTest,AIHelperTest,AIHelperLiveCapabilityProbeTest,Wp0903*Test,Sg12CorpusEvaluationTest,ConversationHistory*Test,Wp08FullLifecycleTest,Wp0904AAiLogFileLockTest` — **87 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS**.
5. **Full suite: `./mvnw test` — Tests run: 1039, Failures: 0, Errors: 0, Skipped: 0, BUILD SUCCESS** (2026-12-08).

Note: one transient test-discovery failure occurred after editing `Wp08FullLifecycleTest`
(`NoClassDefFoundError` from a stale compiled class left by the mistyped legacy source
directory `src/test/java/com/errorocc8/smarttudentbudgettracker/...`); resolved by
`./mvnw clean test-compile`. No production impact; recorded for transparency.

## 6. Live provider status (separate from mock/local results)

- **Live ILMU provider connectivity: NOT VERIFIED.** `config/config.txt` is absent in this
  environment (`AIHelperLiveCapabilityProbeTest` reports `CONFIG_UNAVAILABLE`). No API key
  was requested, printed, or stored. All transport results above are from a deterministic
  local `com.sun.net.httpserver.HttpServer` (mock/local transport, explicitly not the real provider).
- **Web Search: NOT VERIFIED — pending `D-D` external verification** (Khairul + Amzar). Not
  implemented or enabled in this batch, per constraint.
- **D-C** provider `finish_reason` detection: deferred for v1 by owner decision — recorded as
  an approved known limitation (source comment `AdvisoryGuidanceService.handleInScope`), not a defect.

## 7. Production defects found

**None.** No production code was modified in this batch. The Work G future-date issue was a
known deferred test-code item and was corrected test-only, exactly as authorised. Production
`TransactionValidator` behaviour matched expectations in both the positive (historical rows
accepted) and negative (future-dated row rejected, no state mutation) cases.

## 8. Known limitations recorded

- D-C `finish_reason` truncation detection deferred (approved known limitation).
- D-D Web Search pending external verification (not claimed, not implemented).
- Live provider connectivity unverified (no local configuration available).
- `AdvisoryGuidanceService` CR01-11 insight hook is wired but intentionally not triggered from
  user queries (owner-review note in source; evidence-based triggering outstanding) — unchanged.
- D-E-PURGE shared `ai_log.txt` purge behaviour untouched (requires Amzar coordination).

## 9. `git diff --check`

Exit code 0 — no whitespace errors (only pre-existing LF→CRLF advisory warnings).

## 10. Git operations confirmation

No Git history-changing operation (commit, push, merge, rebase, reset, clean, stash) was
performed. The authorised uncommitted working state remains preserved on
`feat/f3-g03-insight-integration`.

## 11. Stop condition

WP08-03 verification is complete and ready for owner acceptance review. This batch stops
here: WP08-04 … WP08-07 were **not** started, and WP08-03 acceptance is not declared on
behalf of Khairul.

---

## 12. Supplement — FINAL WORK F MUTATION-ISOLATION VERIFICATION PATCH (test-only)

This section records the authorised final test-only patch resolving the two Work F
evidence gaps identified in owner review.

### 12.1 Test files changed (this patch)

| File | Change |
|---|---|
| `advisor/ai/Wp0803AiIntegrationVerificationTest.java` | `aiGuidancePathsCannotMutateFinancialState` rewritten to capture F1+F2+F3 authoritative state across four `AdvisoryFacade` scenarios; `aiComponentsHoldNoFinancialServiceReferences` corrected to the exact five PROP-ARCH components (with `AdvisoryPromptBuilder` retained as a separately identified supporting component); new `F2Stack`/`F3State` fixtures and `fullFinancialStateSnapshot` helper added |

No production source file was modified by this patch. No Git history-changing operation
was performed; the authorised uncommitted working state on
`feat/f3-g03-insight-integration` remains preserved.

### 12.2 F1 snapshot coverage (fully verified)

Authoritative F1 state rendered from the production services: all transactions
(id/date/amount/type/category/role), all savings movements (date/type/source/amount), all
financial adjustments (id + entry count), and the opening balance (start date + available
balance) via `AccountBookService.getOpeningBalance()`.

### 12.3 F2 snapshot coverage (fully verified)

Authoritative F2 state rendered from the production `BudgetPlannerService` stores, all
reachable through the service's public accessors: budget categories (`getCategories().all()`
— id/name/type/parent/active), budget periods (`getPeriods().all()` — id/yearMonth/status),
category budgets (`getBudgets().all()` — id/period/category/plannedAmount), income
allocations (`getAllocations().all()`), category mappings (`getMappings().all()` —
transaction→budget category/activeFrom), budget alerts (`getAlerts().all()`), and budget
revisions (`getRevisions().all()` — id/entityType/entityId/changeType — the persisted
audit trail of F2 planning mutations). The fixture's F2 stack uses the real production
service with a real budgeted category, active 2027-01 period, budget row and F1 mapping —
not arbitrary mock state.

### 12.4 F3 snapshot coverage (partially verified — one inaccessible category)

- **Verified:** the persisted assessment snapshot register (production
  `AssessmentSnapshotRepository` over a temp-dir file) — snapshot count and all snapshot
  IDs asserted unchanged across every scenario.
- **Inaccessible category:** F3 financial goal records (`advisor/goal/GoalRecord`) are
  modelled in F3 but no production goal persistence service is wired in this fixture, so
  goal state cannot be snapshot-verified here. Reported as an UNVERIFIED state category;
  no coverage is claimed for it.
- AI conversation history (`f3_conversation_history.txt`), `ai_log.txt` and the
  rejected-request audit log are deliberately EXCLUDED from the financial snapshot: they
  are communication/audit artefacts expected to change on answered/rejected paths, and
  their expected behaviour is asserted separately (answered exchange present in history;
  rejected query absent from history but present in the audit log).

### 12.5 Guidance scenarios exercised (all via the GUI-facing `AdvisoryFacade`)

Yes — the production `AdvisoryFacade` presentation-boundary constructor is used
(`EvidenceAssembler` + `AdvisoryGuidanceService`), and all four scenarios go through
`facade.startGuidanceSession()` / `facade.requestGuidance(...)`:

1. ANSWERED (in-scope ESC question, lambda transport reply) — F1+F2+F3 state identical.
2. REJECTED_OUT_OF_SCOPE (non-SSBT query) — state identical; audited; history untouched.
3. FALLBACK_AI_UNAVAILABLE (transport exception) — state identical.
4. CLARIFICATION_REQUIRED (ambiguous "How am I doing?") — state identical.

Each scenario captures the combined snapshot immediately before and after and asserts
byte-identical equality; a final assertion re-checks against the scenario-1 baseline.

### 12.6 Five-component structural test coverage (corrected)

`aiComponentsHoldNoFinancialServiceReferences` now inspects the exact five PROP-ARCH
components — `RequestScopeClassifier`, `RejectedRequestLogger`, `AdvisorySessionManager`,
`AdvisoryGuidanceService`, **`AdvisoryFacade`** (previously `AdvisoryPromptBuilder` was
incorrectly listed as the fifth). The forbidden list covers the financial **mutation**
services (`TransactionService`, `SavingsService`, `AccountBookService`,
`FinancialSummaryService`, `FinancialAdjustmentService`, `OpeningBalanceService`,
`BudgetPlannerService`); read-only dependencies (e.g. the facade's `EvidenceAssembler`,
an evidence reader) are deliberately not classified as mutation authority. The test also
asserts the facade declares its permitted `AdvisoryGuidanceService` delegation.
`AdvisoryPromptBuilder` remains inspected as a separately identified supporting
component. The test fails if any mutation-service reference is introduced into any of the
five approved components.

### 12.7 Classification of mutation-isolation evidence

- **Fully verified:** F1 state (transactions, savings movements, adjustments, opening
  balance) and F2 state (categories, periods, budgets, allocations, mappings, alerts,
  revisions) unchanged across all four facade scenarios; F3 persisted assessment-snapshot
  register unchanged; five-component structural isolation including `AdvisoryFacade`.
- **Partially verified:** F3 as a whole — the snapshot register is verified; F3 goal
  records are not (no wired goal persistence service in the fixture).
- **Structural verification only:** absence of mutation-service references inside the five
  approved components (type-level proof; complements, not replaces, the state snapshots).
- **Unverified state categories:** F3 financial goal records (inaccessible — no
  production goal persistence service wired in the fixture); live provider behaviour
  (CONFIG_UNAVAILABLE, unchanged from the main report).

### 12.8 Patch verification results

1. `./mvnw test-compile` — success.
2. `./mvnw test -Dtest=Wp0803AiIntegrationVerificationTest` — **12/12 pass**.
3. `./mvnw test -Dtest=Wp0803AiIntegrationVerificationTest,Wp0903AdvisoryGuidanceIntegrationTest,F2F3IntegrationBoundaryTest,Wp08FullLifecycleTest,Wp0602CF2EvidenceAdapterTest,Wp0604EvidenceAssemblyTest` — **104 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS**.
4. **Full suite: `./mvnw test` — Tests run: 1039, Failures: 0, Errors: 0, Skipped: 0, BUILD SUCCESS** (2026-12-08).
5. `git diff --check` — exit 0 (no whitespace errors; only pre-existing LF→CRLF advisories).

No production source was modified by this patch (the 31 modified production paths in
`git status` are the pre-existing authorised uncommitted batch from earlier work
packages, untouched). No Git history-changing operation was performed.
