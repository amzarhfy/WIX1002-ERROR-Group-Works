# WP08-02-BATCH-02 — Consolidated Implementation Plan (G-03, G-15, G-11 + D/E/F)

**Project:** Smart Student Budget Tracker — Feature 3
**Work order:** WP08-02-BATCH-02
**Date:** 2026-12-08
**Pre-work protocol:** verified — branch `feat/f3-core-foundation` @ `87e31f0`; 38 working-tree entries preserved (G-02/G-19/G-20/G-21 changes untouched); no branch switch; no Git writes.

---

## 1. Spec inspection record (completed)

- §4 (Insights: 4 trigger types, 7 categories, ≥3-month trend, ≥6-observation MAD, severity LOW/MEDIUM/HIGH/CRITICAL, lifecycle NEW/VIEWED/ACKNOWLEDGED/RESOLVED/DISMISSED, detection/notification separation, FPR/FNR/DIR test terms).
- §13.3 (11 identity fields: InsightID, InsightFamilyID, PreviousInsightID, OccurrenceNumber, TriggerFingerprint, TriggerTimestamp, EvidenceReference, LifecycleStatus, SeverityHistory, ResolutionTimestamp, RecurrenceReason).
- §6 (FAP: 8 lifecycle states, 5 execution statuses, 8 ResponseCodes, §17.1 8-field ActionRequest, CA-21, idempotency, stale-state, partial execution).
- §7 (PM: three measures, reassessment triggers, review cadence).
- §8/§27.6 (GM: 5 goal types, 5-state lifecycle, formulas, capacity/feasibility, F1 integration).
- §17.1/§17.2 (ActionRequest 8 fields; ResponseCode ≠ ExecutionStatus).

## 2. Proposed classes

### Package A — G-03 (`advisor/insight/`)

| Class | Responsibility |
|---|---|
| `InsightTriggerType` | Enum: EVENT, THRESHOLD, TREND, PATTERN |
| `InsightCategory` | Enum: SBI, BPI, SPI, FGI, UFAI, DPPI (7 labels incl. FSI) |
| `InsightLifecycle` | Enum: NEW, VIEWED, ACKNOWLEDGED, RESOLVED, DISMISSED + valid-transition validation |
| `InsightSeverity` | Enum: LOW, MEDIUM, HIGH, CRITICAL |
| `TriggerFingerprint` | Project-defined trigger identity: category + trigger type + trigger definition + affected entity + metric/condition |
| `InsightRecord` | §13.3 11-field immutable record carrier (plain arrays for history) |
| `InsightDetector` | Pure Java detection engine: EVENT/THRESHOLD/TREND/PATTERN evaluation against assessment/monitoring inputs; baseline rules (≥3 months trend, ≥6-obs MAD); never fabricates from insufficient evidence |
| `InsightLifecycleManager` | Valid transition enforcement; severity history; resolution evidence; recurrence linking (new InsightID, same family) |

### Package B — G-15 (`advisor/action/`, `advisor/monitoring/`, `advisor/goal/`)

| Class | Responsibility |
|---|---|
| `action/ResponseCode` | Enum (8 values, §17.2) |
| `action/ExecutionStatus` | Enum (5 values, §17.2) |
| `action/ActionRequest` | §17.1 8-field immutable record |
| `action/ActionResponse` | ResponseCode + ExecutionStatus + known result payload |
| `action/ActionPlanLifecycle` | 8-state plan lifecycle (DRAFT..SUPERSEDED) |
| `action/ActionIdempotencyRegistry` | One ActionID = one execution; repeated ID returns original result |
| `action/OwnerActionDispatcher` | Interface — F3-side dispatch boundary (owner module executes; test doubles for tests) |
| `monitoring/ProgressMeasures` | Goal/Action/Financial progress as three distinct calculations (BR-18) |
| `monitoring/ReassessmentTrigger` | Material-change triggers, review cadence model |
| `goal/GoalType`, `goal/GoalLifecycleState`, `goal/GoalRecord` | GM carriers (§8.1/§8.2) |
| `goal/GoalProgressCalculator` | §27.6 formulas (savings %, debt reduction, spending reduction, cash-flow streak) |
| `goal/FeasibilityCalculator` | MC/Portfolio-Gap math, feasibility states |
| `goal/SavingsTargetBoundary` | F1 integration boundary interface (owner API unavailable — interface only) |

### Package C — G-11 (extends `advisor/ai/ConversationHistoryStore`)

Read/query methods (append/purge/locking untouched): `readAllTranscripts()`, `readTranscriptsForSession(String)`, `countTranscripts()` — safe against missing/empty/malformed records; defensive copies.

## 3. ID strategy (C-4 compliant)

Insight/Action/Goal IDs use **F3-local UUID strings** (same pattern as WP09 session IDs — AdvisorySessionManager), avoiding the unresolved C-4 shared-counter contract entirely. No `IdCounterManager` or `id_counters.txt` access.

## 4. Persistence

Insight records: `data/f3_insights.txt` via `TxtRecordCodec` + dual locking (same pattern as `RejectedRequestLogger`). Action/goal state: in-memory with carrier records this batch (persistence wiring of actions/goals is not required by FI/FAP/PM/GM acceptance criteria; insight persistence is, per A7).

## 5. Data flow

```
AssessmentInput/SupplementalEvidence/FinancialAssessmentResult (G-02 output)
        │
        ▼
InsightDetector (triggers, baselines, MAD) ──► InsightRecord[identified]
        │                                        │
        ▼                                        ▼
InsightLifecycleManager ──────────────► InsightPersistence (f3_insights.txt)
```

```
ActionRequest (8 fields) ─► ActionIdempotencyRegistry ─► OwnerActionDispatcher (test doubles)
        │                                                        │
        ▼                                                        ▼
ActionResponse (ResponseCode ≠ ExecutionStatus) ──► Plan lifecycle (8 states)
```

## 6. Test plan (new classes)

- `InsightDetectorTest` (trigger types, categories, baselines, MAD, insufficient evidence)
- `InsightLifecycleTest` (transitions, invalid transitions, severity history, recurrence)
- `InsightPersistenceTest` (TXT schema, recovery)
- `ActionPlanningTest` (AP-AC-01..06, idempotency, stale-state, ResponseCode≠ExecutionStatus)
- `ProgressMonitoringTest` (three measures, separation, triggers)
- `GoalManagementTest` (GM-AC-01..04, formulas, feasibility, lifecycle)
- `ConversationHistoryQueryTest` (G-11)
- `G02Cr02PrecisionAndApiTest` additions (G-24: EvidenceRequirement, AdvisoryPromptBuilder, AIHelperTransportAdapter, facade guidance methods, AIHelper HTTP paths)
- `Sg12CorpusEvaluationTest` (G-25 standalone corpus report generator)

## 7. Unresolved decisions carried (not blocking A/B/C implementation)

- F1 savings-target integration contract unavailable → `SavingsTargetBoundary` interface + test doubles.
- Owner-module dispatch APIs unavailable → `OwnerActionDispatcher` interface + test doubles; INT-AC production evidence outstanding.
- C-4 → UUID IDs, no counter access.
