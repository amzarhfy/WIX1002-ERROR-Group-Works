# WP08-05 — Consolidated Technical Implementation Package (PLANNING ONLY)

**Project:** Smart Student Budget Tracker · **Workstream:** Feature 3 — Financial Advisor
**Owner:** Khairul · **Status:** PLANNING PACKAGE — PREPARED FOR OWNER REVIEW
**Nature:** Technical implementation planning only. No source, test, configuration, or Git
changes were made. Implementation begins only after Khairul's explicit authorisation.

---

## 1. Technical implementation plan (WP08-05A → WP08-05D)

### WP08-05A — F-C1 test hygiene (test-only, first)

1. Inventory: list every file under `src/test/java/com/errorocc8/smarttudentbudgettracker/`
   and its declared `package` line (expected: the legacy root contains at least
   `advisor/integration/Wp08FullLifecycleTest.java` declaring package
   `...smartsttudentbudgettracker.advisor.integration`).
2. For each legacy file: create the identical file at the canonical path
   `src/test/java/com/errorocc8/smartsttudentbudgettracker/...` (content copied verbatim —
   the declared package already matches the canonical root, so **no package/reference edits
   are needed**; the defect is purely the misplaced directory).
3. Delete only the legacy-root files verified as byte-identical to their canonical copies
   (file-by-file `diff` confirmation; no broad `clean`/`git clean` commands).
4. Remove the now-empty legacy directory tree.
5. Verify: `./mvnw clean test-compile` then a full `./mvnw test` run; confirm no
   `NoClassDefFoundError` discovery failures and that test counts match the pre-migration
   baseline (currently 1039 tests / 0 failures).

### WP08-05B — Goal Management (GM-01…GM-06)

Ordered: GM-01 persistence → GM-02 service → GM-03 boundary wiring (isolated interface) →
GM-04 progress integration → GM-05 composition wiring → GM-06 tests. Sequence details in
§11.

### WP08-05C — Action Plan (AP-01…AP-07)

Ordered: AP-01 persistence → AP-02 service wiring → AP-04 confirmation gate (verify existing)
→ AP-05 idempotency (verify existing) → AP-06 stale-state revalidation → AP-03 dispatch
boundary (interface + doubles) → CR01-11 trigger integration (§6) → AP-07 tests.

### WP08-05D — Consolidated verification

Focused tests per §5, then full suite; per-brief verification matrix in the test plan (§9).

---

## 2. Existing-class reuse and change-impact matrix

| Existing class | Reuse verdict | Change impact |
|---|---|---|
| `GoalRecord` (advisor/goal) | **Reuse unchanged** | Pure model: 5 GoalTypes, lifecycle transition, progress history arrays, `readLinkedBalance(SavingsTargetBoundary)`. Persistence layer will serialise its state, not modify it. |
| `GoalLifecycleState` | **Reuse unchanged** | `validateTransition` already enforces lifecycle + terminal states. |
| `GoalProgressCalculator` | **Reuse unchanged** | Static, evidence-driven; already distinguishes available vs insufficient (`isAvailable()`/`getInsufficiencyReason()`). |
| `SavingsTargetBoundary` | **Reuse unchanged** | Existing F3-owned interface; `readLinkedBalance(f1TargetId)` returns null on unknown (never zero). GM-03 supplies a production adapter later. |
| `GoalManagementTest` (12 tests) | **Reuse; extend** | Model-level tests remain valid; new persistence/service tests added alongside. |
| `ActionRequest` / `ActionResponse` / `ResponseCode` / `ExecutionStatus` | **Reuse unchanged** | Records/enums are contract-complete. |
| `ActionPlanLifecycle` | **Reuse unchanged** | `validateTransition` covers the approved lifecycle. |
| `ActionIdempotencyRegistry` | **Reuse unchanged** | Reservation/outcome/replay logic proven by `ActionIdempotencyConcurrencyTest` (7 tests). Persistence adapter will snapshot/restore its state, not alter it. |
| `ActionPlanningService` | **Reuse; additive wiring** | `dispatch(ActionRequest)` coordinates reservation → dispatcher → response. Needs an injected persistence hook for restart durability (constructor addition or composition-layer wrapper — decided at implementation, minimal signature impact). |
| `OwnerActionDispatcher` | **Reuse unchanged** | Existing F3-owned interface; AP-03 adds production F1/F2 adapter implementations only when owner contracts land. |
| `InsightEvaluationService` / `InsightDetectionOrchestrator` / `InsightLifecycleManager` / `TriggerFingerprint` / `InsightRecord` | **Reuse unchanged** | CR01-11 trigger integration consumes `evaluateFromAssessmentResult` output; zero changes to detection/lifecycle. |
| `Feature3CompositionRoot` / `Feature3ApplicationLifecycle` | **Additive wiring** | New GoalService/ActionPersistence registrations in composition; no lifecycle state-machine changes; no bootstrap/GUI scope touched. |
| `TxtRecordCodec` | **Reuse unchanged** | Shared encode/decode with escape + null-token rules. |
| WIX1002 arrays/counters pattern (`RetentionPurgeService`, `ConversationHistoryStore`) | **Pattern reuse** | New stores copy the dual-lock + single-channel `force(true)` + header-validation conventions. |

No existing class is rebuilt; there are no identified defects in any of them.

---

## 3. Proposed class/interface responsibilities

New production classes (all under `com.errorocc8.smartsttudentbudgettracker.advisor.*`;
plain arrays + counters; no Collections):

| New class | Responsibility |
|---|---|
| `advisor/goal/GoalFileStore` | TXT persistence of Goal records + progress history entries; header `#F3_GOALS|schemaVersion=1`; dual-lock; append/update via full-file rewrite (records are small); malformed record → fail-closed load error, never fabricated values. |
| `advisor/goal/GoalManagementService` | Facade over store: create/retrieve/transition/progress-history append; enforces `GoalLifecycleState.validateTransition`, terminal-state restrictions, and SAVINGS-goal one-to-one linked-target rule (exactly one F1 target id, immutable after creation). |
| `advisor/goal/F1SavingsTargetAdapter` (implements `SavingsTargetBoundary`) | Production adapter: **stubbed at Level 1** (returns null = unavailable, never zero); replaced with the real Amzar-contract implementation at Level 2. Isolated so the swap is one class. |
| `advisor/action/ActionPlanFileStore` | TXT persistence of Action Requests/Responses/lifecycle state + execution history; header `#F3_ACTION_PLANS|schemaVersion=1`; preserves ActionID identity across restarts; malformed record → fail-closed. |
| `advisor/action/ActionPlanPersistenceAdapter` | Bridges `ActionIdempotencyRegistry` in-memory state to `ActionPlanFileStore` (restore at startup; record after each completed execution). |
| `advisor/action/TriggerPolicyEvaluator` | CR01-11 gate: consumes an eligible `InsightRecord`; evaluates allowlist (BPI, SPI, FSI, DPPI, UFAI, SBI — FGI excluded), approved category→Action mapping (initially empty ⇒ all categories non-operational, R-01), one-active-plan-per-fingerprint (CR11-H), dismissed/resolved lifecycle rules (CR11-I). Returns a decision record; **never generates a Draft for unmapped categories**. |
| `advisor/action/ActionPlanTriggerIntegration` | Orchestrates flow §3.2 steps 2–4: eligible Insight → `TriggerPolicyEvaluator` → Draft creation + persistence (Draft only, CR11-B). Wired where `InsightEvaluationService.evaluateFromAssessmentResult` completes — composition-level, no change to the evaluation service itself. |

Interfaces added (F3-owned, minimal):

| Interface | Purpose |
|---|---|
| `advisor/action/F1ActionExecutorPort` (AP-03) | F1 owner-side financial execution seam. Contract pending (Amzar). Level 1: controlled test doubles only. |
| `advisor/action/F2ActionExecutorPort` (AP-03) | F2 owner-side seam. Contract pending (Fawwaz). Level 1: doubles only. |

---

## 4. TXT persistence design (Goal + Action Plan records)

Both stores follow the established conventions exactly (`TxtRecordCodec`, dual
`FileLock`+`FileChannel` with `force(true)`, header validation on every open, fail-closed on
malformed records, UTF-8):

**`data/f3_goals.txt`** — `#F3_GOALS|schemaVersion=1`
- Goal record: `goalTimestamp | GOAL | goalId | type | title | state | createdAt | linkedF1TargetId|null-token | baselineValue|null-token | targetAmount`
- Progress-history record: `goalTimestamp | PROGRESS | goalId | progressValue | recordedAt | note` (append-only; history never erased — spec §8.2).
- Update strategy: state transitions rewrite the Goal record line (full-file rewrite under lock; record count is small); history is append-only.
- Malformed line: load aborts with a persistence exception (fail-closed; no fabricated values). Restart reload: full state reconstructed from file.

**R1/F-04 — complete GoalRecord-to-TXT round-trip mapping (all five Goal types).**
`GoalRecord`'s full field surface (source-verified: `goalId, type, title, targetAmount,
state, linkedF1TargetId, createdAt, progressTimestamps[], progressValues[], progressNotes[]`)
maps to the two record kinds. The mapping is type-independent — the five GoalTypes share
one schema; type-specific rules are enforced at validation, not in the format:

| GoalRecord field | TXT column | Round-trip rule / validation |
|---|---|---|
| `goalId` | GOAL.goalId | Non-blank (ctor-validated); identity key of the record |
| `type` | GOAL.type | Enum name of `GoalType` (SAVINGS, DEBT_REPAYMENT, SPENDING_REDUCTION, CASH_FLOW, FINANCIAL_HABIT); unknown name → fail-closed load |
| `title` | GOAL.title | Non-blank (ctor-validated); codec-escaped |
| `targetAmount` | GOAL.targetAmount | Positive BigDecimal (ctor-validated); plain decimal string, no exponent |
| `state` | GOAL.state | Enum name of `GoalLifecycleState`; on reload, validated as reachable: stored state must equal DRAFT (initial) or the load replays stored PROGRESS entries chronologically and re-applies stored transition steps — infeasible states fail closed |
| `linkedF1TargetId` | GOAL.linkedF1TargetId or null-token | **SAVINGS:** mandatory non-blank (ctor rule: one-to-one F1 Custom Saving Target); **all other types:** must be null-token (a non-null value on a non-SAVINGS goal → fail-closed); null-token never decoded to empty string (distinct null, spec/codec rule) |
| `createdAt` | GOAL.createdAt | Instant ISO-8601; required |
| `progressTimestamps[i]` | PROGRESS.recordedAt (one PROGRESS record per entry, chronological) | Instant ISO-8601; count must equal PROGRESS record count for the goalId on reload |
| `progressValues[i]` | PROGRESS.progressValue | BigDecimal; may represent insufficient-data markers only as an explicit unavailable marker agreed in implementation — **never silently zero**; value semantics per `GoalProgressCalculator` (percent/remaining/availability preserved) |
| `progressNotes[i]` | PROGRESS.note | Nullable → null-token; ctor stores null notes as "" — round-trip maps "" back to "" (the model's own canonical form), preserving observable equality |

Baseline fields: `DEBT_REPAYMENT` (baseline outstanding) and `SPENDING_REDUCTION` (locked
baseline average) baselines are **not yet fields of `GoalRecord`** (source-verified — the
model carries none). The GOAL record reserves two nullable columns
(`baselineValue|null-token`) so the owner-approved baseline extension can be added without a
schema break; at Level 1 both columns are always null-token for every type, and no baseline
behaviour is implemented or claimed. Type-specific validation at load: SAVINGS one-to-one
rule; positive targetAmount for all types; progress array length equality across the three
parallel arrays (reconstructed from PROGRESS records). Round-trip property to be tested
(GM-06): decode(encode(record)) reproduces a record equal in every observable field, for a
fixture instance of each of the five types, including a SAVINGS goal with linked target and
a non-SAVINGS goal with null-token linked id.

**`data/f3_action_plans.txt`** — `#F3_ACTION_PLANS|schemaVersion=1`
- Plan record: `actionTimestamp | PLAN | actionId | insightFamilyId|null-token | category | actionType | lifecycleState | confirmationState | createdAt | confirmedAt|null-token`
- Execution-history record: `actionTimestamp | EXECUTION | actionId | responseCode | executionStatus | dispatchTimestamp | resultDetail`
- Restart: registry state (reserved/completed ActionIDs + fingerprints + completed responses) restored from PLAN+EXECUTION records so idempotency survives restart.
- Reversal = a new Action record with a new ActionID referencing the original (never a mutation of history).

**R1/F-01 — complete ActionRequest/ActionResponse field mapping.** The PLAN/EXECUTION
schemas above are extended so the original eight-field `ActionRequest` (spec §17.1:
`actionId, ownerModule, actionType, sourceReference, expectedState, proposedChange,
userConfirmation, impactSummary`) and the four-field `ActionResponse` (spec §17.2:
`responseCode, executionStatus, knownResultReference, detail`) are fully reconstructable
after restart. Field-by-field mapping (all strings codec-escaped; null-token for nullable
fields; `userConfirmation` persisted as `true`/`false`):

| ActionRequest field | TXT column (REQUEST record) | Reconstruction notes |
|---|---|---|
| `actionId` | REQUEST.actionId | Identity key (F-05); never null (record ctor validates) |
| `ownerModule` | REQUEST.ownerModule | Verbatim ("F1"/"F2"); validated non-blank by ctor |
| `actionType` | REQUEST.actionType | Verbatim owner-recognised type |
| `sourceReference` | REQUEST.sourceReference | May contain pipes → codec escape handles |
| `expectedState` | REQUEST.expectedState | Verbatim; stale-state revalidation compares against live state (AP-06) |
| `proposedChange` | REQUEST.proposedChange | Verbatim owner-interpreted change |
| `userConfirmation` | REQUEST.userConfirmation (`true`/`false`) | CA-21 Option C gate evidence; a Draft persisted pre-confirmation stores `false` and cannot dispatch |
| `impactSummary` | REQUEST.impactSummary | Verbatim user-readable text |

| ActionResponse field | TXT column (RESPONSE record) | Reconstruction notes |
|---|---|---|
| `responseCode` | RESPONSE.responseCode | Enum name round-trip (8 values, `ResponseCode`) |
| `executionStatus` | RESPONSE.executionStatus | Enum name round-trip (5 values, `ExecutionStatus`) |
| `knownResultReference` | RESPONSE.knownResultRef or null-token | Mandatory when status is UNKNOWN (ctor enforces); preserved verbatim so UNKNOWN resolution survives restart |
| `detail` | RESPONSE.detail or null-token | Verbatim failure/rejection disclosure |

Record shapes: one `REQUEST` record per ActionRequest (persisted at Draft creation and
updated on confirmation/stale-revalidation), one `RESPONSE` record per dispatch attempt
(append-only execution history; replays read, never rewrite). After restart the
`ActionPlanPersistenceAdapter` reconstructs `ActionRequest` objects verbatim (all eight
fields present) and the latest `ActionResponse` per ActionID into the
`ActionIdempotencyRegistry`, so replay resolution (AP-05) has the full original request and
the recorded outcome — no field is unrepresentable.

**R1/F-02 — durable execution states and crash recovery.** Execution states are made
durable by recording every state transition before and after the owner call:

- **States:** `DRAFT` (no dispatch legal) → `IN_PROGRESS` (dispatch authorised, confirmation
  recorded, stale-revalidation passed) → terminal `COMPLETED` (with RESPONSE) / `CANCELLED`.
  The dispatch attempt itself is recorded as a RESPONSE with `executionStatus=PENDING`
  **before** the owner call, updated to SUCCESS/FAILED afterwards.
- **Crash window (response persisted after owner execution succeeds but before local
  persistence completes):** on restart, any ActionID whose last RESPONSE is `PENDING` is in
  the window — the owner may or may not have executed. F3 does **not** guess. The ActionID
  is surfaced with `ExecutionStatus.UNKNOWN` and `knownResultReference = actionId` (the
  existing `ActionResponse` invariant, spec §6.4), and the plan moves to
  `ExecutionStatus=PENDING, responseCode=STATUS_UNAVAILABLE` disclosure: the user is told
  the result is unresolved and must query/refresh, not re-execute.
- **UNKNOWN resolution without duplicate execution:** resolution uses only the
  `OwnerActionDispatcher` port's existing single method — `dispatch(ActionRequest)`.
  Resolution is a **status query by replaying the identical, persisted ActionRequest** under
  the registry's existing idempotency reservation: the registry recognises the ActionID as
  already reserved for the same fingerprint and returns the recorded outcome; it never
  re-invokes the owner for a completed ActionID. If the owner port's response for the
  replayed request reports the original outcome (F1/F2 validate by their own ActionID
  semantics), the stored RESPONSE is updated; if the owner cannot determine the outcome, the
  response is `STATUS_UNAVAILABLE`/UNKNOWN again and the UNKNOWN state persists — the user
  resolves through the owning module, per spec §6.4 ("do not create a new action because a
  response was lost"). **No new external API is invented**: F-02's protocol is entirely
  expressible with the existing `dispatch(ActionRequest) → ActionResponse` contract plus
  local durable state, and its adequacy against real owner semantics is registered as a
  Level-2 verification item (§8), not assumed.
- Ordering guarantee: local PENDING record written before dispatch ⇒ a crash can only leave
  "PENDING locally, outcome unknown", never "executed but locally unknown-to-exist".

Both paths live in `data/` (F3-owned namespace, D-A convention). **Retention:** not in the
D-E-PURGE list; goal history must never be deleted (spec §8.2), so no purge for goals; Action
Plan retention is recorded as an owner question (consistent with WP08-04 F-C4 discipline —
no invented window).

---

## 5. Composition wiring design

`Feature3CompositionRoot` additions (additive; existing signatures preserved):
- `GoalManagementService` constructed with `GoalFileStore` + `SavingsTargetBoundary` (the
  Level-1 unavailable adapter); published via a new getter.
- `ActionPlanningService` + `ActionIdempotencyRegistry` restored from `ActionPlanFileStore`
  at composition time; `OwnerActionDispatcher` seam injected (Level-1: a fail-closed
  dispatcher returning UNKNOWN/pending until owner contracts arrive — never simulating
  success).
- `ActionPlanTriggerIntegration` receives the existing `InsightDetectionOrchestrator` output
  path and the `TriggerPolicyEvaluator`.
- `Feature3ApplicationLifecycle`: publish the Goal/Action accessors on RUNNING only (same
  pattern as `getInsightEvaluationService()`); shutdown closes nothing extra (no sessions
  involved). Deferred bootstrap/GUI milestones untouched.

Identifier rule: Goal/Action IDs are F3-local UUIDs (PROP-SESSION convention); **no** new
entries in the shared counter registry absent a separate owner decision (per brief §4).

---

## 6. CR01-11 trigger integration design

**R1/F-03 — exact production invocation point, ordering, retries and duplicate suppression.**

- **Available orchestration seam (evidence):** `InsightEvaluationService` (7 call sites, e.g.
  lines 159/218/293/364/511/544) invokes `InsightDetectionOrchestrator.detectAndPersist(...)`,
  which persists the full insight record set (`persistenceService.persistAll(manager.getAllRecords())`,
  `InsightDetectionOrchestrator.java:56–62`) **before returning** the `InsightRecord` to the
  evaluation service. `evaluateFromAssessmentResult` (`InsightEvaluationService.java:384+`)
  accumulates the returned records into `EvaluationOutcome.getGenerated()`.
  `AdvisoryFacade.requestFullAssessment` (step 4 of the full-assessment flow) calls
  `evaluateFromAssessmentResult` and receives the outcome — this is the production seam.
- **Invocation point (design):** after `evaluateFromAssessmentResult` returns, inside the
  facade's full-assessment flow (composition-level `ActionPlanTriggerIntegration` called by
  `AdvisoryFacade.requestFullAssessment` immediately after insight evaluation and before the
  outcome is returned). At that point the eligible `InsightRecord`s are already **persisted**
  (orchestrator's write-before-return ordering) and lifecycle-final.
- **Ordering guarantee:** insight persistence completes before trigger evaluation starts
  (write-before-return in `detectAndPersist`), so a Draft Action Plan can never reference an
  unpersisted Insight; if insight persistence throws, evaluation surfaces the failure
  (CF-10) and trigger evaluation never runs.
- **Retries:** trigger evaluation itself is deterministic and idempotent — it either creates
  a Draft (once per logical trigger, see F-05) or records skip reasons. A failed Draft
  persistence aborts the Draft creation (fail-closed; no in-memory-only Draft); a retried
  assessment re-evaluates the same Insight and the duplicate-suppression key (F-05) prevents
  a second active plan.
- **Duplicate suppression:** enforced by the logical identity key (F-05) checked against
  both the in-memory registry (restored at startup) and the persisted PLAN records.
- **Distinguishing seam from verified evidence-trigger path:** the seam above is *available
  and evidenced* in source. What is **NOT yet verified** is the production evidence-trigger
  path for each specific category — that depends on (a) real assessment evidence actually
  producing eligible Insights in each allowlisted category (BPI/SPI verified via BUR/ESC
  metric paths; FSI verified via NCF trend in the full-lifecycle test; DPPI/UFAI/SBI have
  their evaluation methods but their production evidence paths are exercised only where the
  required slots are AVAILABLE), and (b) the R-01 category mappings, which are not approved.
  Automatic generation therefore remains disabled for all categories at Level 1 (§7); the
  invocation point becomes operative per category only after owner approval. This distinction
  is carried into the test plan (§9: "Draft eligibility per mapping" tests use controlled
  eligible Insights; no claim is made that production evidence already triggers each
  category).

Flow mapping (brief §3.2 → components):

1. Evidence evaluation — existing `InsightEvaluationService.evaluateFromAssessmentResult`
   (unchanged).
2. Eligible Insight — existing `InsightDetectionOrchestrator`/`InsightLifecycleManager`
   (unchanged).
3. `TriggerPolicyEvaluator` gates, in order:
   - CR11-A: trigger source = the Insight's evidence reference only (never query/AI text —
     structurally impossible: the evaluator accepts `InsightRecord` only).
   - CR11-E allowlist: BPI, SPI, FSI, DPPI, UFAI, SBI; **FGI rejected unconditionally**.
   - R-01: category→Action-type mapping table (static, owner-editable, initially empty ⇒
     **every category is non-operational for automatic generation at Level 1**).
   - R-02: category-specific conditions table (empty; nothing invented).
   - CR11-H: one active plan per fingerprint/family (check via registry + store).
   - CR11-I: dismissed/resolved Insights never regenerate; recurrence = new fingerprint
     occurrence handled by the lifecycle manager, re-entering the same gate.
   - CR11-J: optional Goal linkage validated against `GoalManagementService` (must exist,
     be relevant to the category; otherwise omitted).
4. Draft creation + persistence (CR11-B) — Draft lifecycle state; cannot be dispatched.
5–9. Confirmation gate (CR11-C, CA-21 Option C), stale-state revalidation (CR11-K: financial
   state refresh before dispatch; stale Draft requires reconfirmation — AP-06),
   `ActionPlanningService.dispatch` through `F1/F2ActionExecutorPort`; F1/F2 return the
   authoritative result.

Unresolved gates R-01…R-05 handled exactly per brief §3.4: configuration tables, safe
defaults (one-to-one, no invented expiry — Draft expiry field persisted but unset/none
until approved), automatic generation **disabled until a mapping is owner-approved**.

---

## 6a. R1/F-05 — Logical Action Plan identity key and restart-safe duplicate suppression

**Identity key definition.** The logical Action Plan identity key is the
**InsightFamilyID + assessment period** pair:

- `ActionPlanIdentityKey = ( insightFamilyId, assessmentPeriod(YearMonth) )`

`InsightFamilyID` is already carried by every `InsightRecord` (`getInsightFamilyId()`,
derived deterministically from `TriggerFingerprint` — source-verified), so all insights that
represent the same underlying trigger/context (CR11-H's "same logical trigger") share one
family identity regardless of occurrence number or recurrence.

**Relationship to TriggerFingerprint and Insight family.** `TriggerFingerprint` (category,
trigger type, trigger definition, affected entity, metric/condition) defines *when contexts
are the same*; `InsightFamilyID` is its persisted, deterministic derivation. The Action Plan
key does **not** re-derive equality from fingerprint components (avoiding any divergence if
fingerprint text is ever refined); it consumes the family ID the lifecycle manager already
assigns. Consequences: a *recurrence* within the same family (new occurrence, same family)
maps to the **same** identity key; a genuinely new trigger context produces a new family and
thus a new key. CR11-I is enforced by lifecycle, not by the key: a DISMISSED/RESOLVED
insight's family is only re-eligible when the lifecycle manager itself creates a new active
insight in that family (recurrence-after-RESOLVED rule), at which point the existing plan
for that key must be SUPERSEDED/terminal before a new Draft may be created (CR11-H).

**Period component rationale.** A metric-threshold trigger (e.g. BPI) is period-scoped
evidence; binding the period prevents a stale plan for one assessment month from suppressing
a legitimate plan for a materially later month while still collapsing duplicate evaluations
*within* the same period. Period comes from the `DataPeriod` of the evaluation that produced
the Insight (already threaded through `evaluateFromAssessmentResult`).

**Restart-safe duplicate suppression.** The identity key is persisted on every PLAN record
(`PLAN.identityFamilyId | PLAN.identityPeriod` columns added to the §4 schema), and at
composition startup the `ActionPlanPersistenceAdapter` rebuilds the active-key set from
persisted records (keys of plans in non-terminal lifecycle states). Suppression check order:
(1) in-memory registry reservation state (covers live replays), (2) persisted active-key set
(covers restarts), (3) CR11-I lifecycle eligibility. A Draft creation is rejected with a
skip reason when the key already has an active (non-terminal) plan; concurrency between
concurrent evaluations is handled by the registry's existing reservation semantics
(`ActionIdempotencyRegistry.reserve`), which the check consults before creating. Because the
key is persisted *before* the Draft is durably written (key-insert and Draft-write in one
locked store transaction), a crash cannot create a half-suppressed duplicate: either both
exist or neither does.

---

## 6b. R1 correction log

| ID | Finding | Resolution (where in this document) |
|---|---|---|
| F-01 | PLAN schema did not demonstrate eight-field ActionRequest reconstruction | §4 R1/F-01 tables: REQUEST/RESPONSE record columns map every ActionRequest and ActionResponse field verbatim with codec escaping and null-token handling; reconstruction into the registry specified |
| F-02 | No durable execution states / crash recovery for the post-execution pre-persistence window | §4 R1/F-02: PENDING-before-dispatch ordering, UNKNOWN + knownResultReference disclosure on restart, resolution by identical-request replay under existing registry idempotency using only the existing `dispatch(ActionRequest)` contract; adequacy vs real owner semantics registered as Level-2 item; no external API invented |
| F-03 | Invocation point for trigger integration not identified; seam vs verified path conflated | §6 R1/F-03: invocation after `evaluateFromAssessmentResult` returns in the full-assessment flow, after orchestrator's write-before-return persistence; ordering/retry/duplicate-suppression rules; explicit distinction — orchestration seam is source-evidenced, per-category production evidence-trigger paths and R-01 mappings are NOT verified and generation stays disabled |
| F-04 | GoalRecord-to-TXT mapping incomplete for optional fields and five types | §4 R1/F-04: field-by-field table for all ten GoalRecord fields incl. parallel progress arrays, SAVINGS-only linked-id rule, null-token distinct-null handling, reserved baseline columns (no invented baseline behaviour), round-trip test property for all five types |
| F-05 | Action Plan identity key undefined | §6a: key = (InsightFamilyID, assessment period); relationship to TriggerFingerprint/family specified; CR11-H/I enforcement; restart-safe suppression via persisted active-key set + registry reservation + locked key-insert/Draft-write transaction |

No scope, decision, allowlist, acceptance-level, or architecture change was made in R1;
all five corrections are additive planning detail on the existing package.

---

## 7. Category mapping and unresolved-policy register

| Category | Automatic generation at Level 1 | Required owner approval before activation |
|---|---|---|
| BPI | DISABLED | R-01 Action-type mapping (+ any R-02 conditions) |
| SPI | DISABLED | R-01 (+R-02) |
| FSI | DISABLED | R-01 (+R-02) |
| DPPI | DISABLED | R-01 (+R-02) |
| UFAI | DISABLED | R-01 (+R-02) |
| SBI | DISABLED | R-01 (+R-02) |
| FGI | **PERMANENTLY EXCLUDED** (CR11-E) | n/a |

| ID | Item | Handling |
|---|---|---|
| R-01 | Template/type mapping per category | Mapping table empty; activation per category on owner approval |
| R-02 | Category-specific eligibility conditions | Empty table; nothing invented |
| R-03 | Multi-plan per Insight | One-to-one default (CR11-H) unless owner approves otherwise |
| R-04 | Recurrence-to-plan behaviour | Follow fingerprint/family lifecycle rule; no duplicate plans |
| R-05 | Draft expiry | Field persisted as unset/none; no invented duration |

---

## 8. F1/F2 dependency register

| Dependency | Owner | Affected work | Status at Level 1 | Verification needed for Level 2 |
|---|---|---|---|---|
| F1 Custom Saving Target API | Amzar | GM-03 | `SavingsTargetBoundary` adapter returns unavailable (null, never zero) | Real API connected; linked-balance reads verified against F1 |
| F1 Action execution contract | Amzar | AP-03 | `F1ActionExecutorPort` test doubles only | Contract confirmed; dispatch verified end-to-end against F1 |
| F2 Action execution contract | Fawwaz | AP-03 | `F2ActionExecutorPort` test doubles only | Same for F2 |
| F1/F2 production financial read adapters | Amzar/Fawwaz | GM-04, AP-06 | Existing approved read paths where wired; otherwise unavailable-evidence states | Read adapters confirmed for progress feeds and stale-state revalidation |

Test doubles never establish production integration; Level 2 remains `PENDING DEPENDENCY`
until these are connected and verified.

---

## 9. Test plan (traceability to acceptance criteria)

All new tests under the canonical test root. Existing suites reused, not duplicated.

| Acceptance criterion (brief §5/§6) | Test (new unless noted) |
|---|---|
| F-C1 canonical discovery, no stale-class errors, no test loss | Migration verification: pre/post full-suite test-count equality; `./mvnw clean test` green |
| Goal creation/retrieval | `GoalManagementServiceTest.createAndRetrieve` |
| Persistence + restart reload (goals, history) | `GoalFileStoreTest.persistenceSurvivesRestart`, `…malformedRecordFailsClosed` |
| Lifecycle transitions + terminal restrictions | Extend existing `GoalManagementTest` transitions with service-layer paths |
| Progress-history preservation | `GoalFileStoreTest.historyAppendOnlyPreserved` |
| SAVINGS one-to-one consistency | `GoalManagementServiceTest.linkedTargetImmutableAndRequired` |
| F1 API unavailable → null, never zero | `GoalManagementServiceTest.unavailableTargetIsNotZero` |
| Insufficient-data progress preserved | `GoalProgressCalculator` existing coverage + service pass-through test |
| AP persistence + restart reload (idempotency survives) | `ActionPlanFileStoreTest.restartRestoresRegistryState` |
| Draft eligibility per mapping | `TriggerPolicyEvaluatorTest.allowlistedMappedCategoryGeneratesDraft`, `…unmappedCategoryDisabled`, `…fgiNeverTriggers` |
| Query/AI text can never trigger | Structural: evaluator accepts `InsightRecord` only; `…noPathFromQueryText` |
| Duplicate logical triggers | `TriggerPolicyEvaluatorTest.oneActivePlanPerFingerprint` |
| Dismissed/resolved lifecycle rule | `TriggerPolicyEvaluatorTest.dismissedInsightDoesNotRegenerate` |
| Draft not dispatchable without confirmation (CA-21 Option C) | Extend `ActionPlanningTest` (12 existing) with Draft-state rejection |
| Stale-state rejection + reconfirmation | `ActionPlanningServiceTest.staleStateRequiresRefreshAndReconfirmation` |
| Idempotent replay / different-change rejection / UNKNOWN | Extend `ActionIdempotencyConcurrencyTest` with persistence-restored replays |
| Concurrent execution | Existing `ActionIdempotencyConcurrencyTest` (7 tests) |
| Owner dispatch boundary; no F3 financial mutation | Dispatcher-port test doubles assert F3 never touches F1/F2 stores; source-level check (grep) |
| ResponseCode vs ExecutionStatus distinction | Existing enum contract tests + AP persistence round-trip |
| Regression | Focused suites → full suite (record counts/failures/errors/skipped) |

---

## 10. Risk and failure-handling analysis

| Risk | Mitigation |
|---|---|
| Malformed/corrupt goal or action records | Fail-closed load (persistence exception), never fabricated values; header validation on every open |
| Concurrent access | Dual lock + single-channel `force(true)` (established G-20/WP04 conventions); registry concurrency already proven |
| Idempotency lost across restart | Registry state restored from persisted PLAN/EXECUTION records at composition; replay tests cover the restored path |
| Premature financial execution | Draft-only generation; explicit confirmation gate (CA-21 Option C); stale-state revalidation (CR11-K); dispatch seam returns UNKNOWN/pending until owner contracts exist — never simulating success |
| Fabricated progress from missing evidence | `SavingsTargetBoundary` null-unavailable semantics preserved; `GoalProgressCalculator` insufficient-data states never zero-substituted |
| Unauthorised automatic generation | Mapping table empty at Level 1; FGI hard-excluded; evaluator accepts InsightRecord only (no query/AI path) |
| WIX1002 violation | Plain arrays/counters; grep check + existing standing test pattern extended to new packages |
| Test migration losing coverage | Byte-identical copy + diff verification + test-count equality before/after |

---

## 11. Implementation sequence and parallelisation

1. **WP08-05A** (independent, first — restores reliable verification for everything else).
2. **GM-01 + AP-01** (parallel — both follow the same store conventions).
3. **GM-02 → GM-04** and **AP-02 → AP-05/AP-06** (parallel tracks after stores exist).
4. **GM-05 + AP-02 composition wiring** (after services; single integration step).
5. **CR01-11 trigger integration** (needs AP wiring + insight components; independent of GM).
6. **GM-06 + AP-07 tests** (continuous; consolidated in WP08-05D).
7. **WP08-05D** full verification → report both acceptance levels.

Strictly necessary changes are: the two stores + two services + adapter/ports + trigger
evaluator/integration + composition wiring + the WP08-05A migration. Everything else reuses
existing components unchanged. Work blocked by external contracts: GM-03 production adapter,
AP-03 real dispatchers, GM-04/AP-06 production read adapters — all isolated behind F3-owned
interfaces with controlled doubles at Level 1. Automatic-trigger behaviour remains disabled
for every category pending owner-approved mapping (§7).

---

## 12. Files expected to be created or modified

**Created (production, 7):** `advisor/goal/GoalFileStore.java`, `advisor/goal/GoalManagementService.java`,
`advisor/goal/F1SavingsTargetAdapter.java`, `advisor/action/ActionPlanFileStore.java`,
`advisor/action/ActionPlanPersistenceAdapter.java`, `advisor/action/TriggerPolicyEvaluator.java`,
`advisor/action/ActionPlanTriggerIntegration.java`, plus ports
`advisor/action/F1ActionExecutorPort.java`, `advisor/action/F2ActionExecutorPort.java` (9 total).

**Created (tests, ~6–8):** `GoalFileStoreTest`, `GoalManagementServiceTest`,
`ActionPlanFileStoreTest`, `TriggerPolicyEvaluatorTest`, plus extensions to existing
`ActionPlanningTest` / `ActionIdempotencyConcurrencyTest` / `GoalManagementTest`.

**Modified (production, 1–2, additive):** `Feature3CompositionRoot.java` (wiring);
possibly `Feature3ApplicationLifecycle.java` (accessor publication). No signature removals.

**Moved (tests, WP08-05A):** legacy-root test files → canonical package paths (byte-identical
copies; legacy files then removed file-by-file after diff verification).

**Not modified:** F1/F2 code, approved specifications, Decision Register, AI integration,
assessment pipeline, persistence codecs, GUI/bootstrap scope.

---

## 13. Acceptance levels (per brief §6)

- **Level 1 (F3 subsystem):** achievable within this package — F-C1 resolved, goal/action
  persistence + services + wiring operational, CR01-11 infrastructure integrated safely with
  generation disabled, focused + full regression green, ownership boundaries intact.
- **Level 2 (cross-feature production integration):** `PENDING DEPENDENCY` on the four
  registered F1/F2 contracts (§8). No production-integration claims will be made from test
  doubles.

**End of WP08-05 planning package. Awaiting Khairul's review and explicit implementation
authorisation before any code is written.**
