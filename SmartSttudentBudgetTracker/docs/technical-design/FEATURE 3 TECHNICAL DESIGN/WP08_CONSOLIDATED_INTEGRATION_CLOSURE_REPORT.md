# WP08 — Consolidated Cross-Feature Integration Closure Report

**Project:** Smart Student Budget Tracker — Feature 3 (Financial Advisor)
**Owner:** Khairul — Project Leader, Feature 3 Owner, Backend & Integration Lead
**Date:** 2026-12-08
**Status:** SUBMITTED FOR OWNER REVIEW — nothing self-accepted.

---

## 1. Executive Summary

Workstream A: all five financial-evidence dependencies audited; the adapter boundaries (C-2, C-3) were **verified sufficient as-is** (reused, not duplicated), month-key discipline (C-5) verified enforced at the facade/assembler boundaries, a supported F1 readiness accessor (C-6) was implemented, and production monthly Net Cash Flow (A5/G-03-A3) now flows from F1's own computed summaries into the FSI insight path — removing caller-supplied NCF from production.

Workstream B: a **live** ILMU connectivity probe was executed (G-18). Outcome: `CONFIG_UNAVAILABLE` — no ILMU API key is configured in this workspace, so end-to-end connectivity could not be verified here; the probe records that outcome as execution evidence, distinguishing unavailability from implementation defects. G-17 (Web Search entitlement) has **no backend surface at all** (no Web Search mechanism exists in `AIHelper`/`AiTransportPort`); live entitlement verification remains a Khairul+Amzar action per the register.

Workstream C: integrated tests pin the cross-feature contracts — full suite **1007/1007 green**, `git diff --check` clean.

## 2. Consolidated Dependency and Source Audit

| Dependency | Audit finding (evidence) | Disposition |
|---|---|---|
| **C-2 F1ReadAdapter** | `budgetplanner/integration/F1ReadAdapter.java`: single F2 dependency surface on F1; explicit `RecordStatus` per record (missing ≠ zero); sole production consumer is `BudgetPlannerService` (ctor-injected, `f1.getTransactions/getTransactionById` at lines 697/709/747); F2 never imports F1 storage classes (grep-verified). Status: PROPOSAL per javadoc, but behaviour matches the approved contract properties. | **REUSED — verified sufficient** |
| **C-3 F2ReadAdapter / DefaultF2ReadAdapter** | `budgetplanner/integration/F2ReadAdapter.java` (records: MonthlyBudgetInfo, IncomeAllocationInfo, UtilisationInfo, AggregateBURInfo, CategoryInfo, ChangeNotification — all carry `SourceStatus`); `DefaultF2ReadAdapter` is the sole implementation; F3 consumers (`F2EvidenceAdapter`, `EvidenceAssembler`) compile against the interface. | **REUSED — verified sufficient** |
| **C-5 Month-key** | `AdvisoryRequest` is a documented passive carrier; `AdvisoryFacade.requestAssessment` rejects null period/key-function (`AdvisoryValidationException`); `EvidenceAssembler.assemble` re-validates (null key function → fail before retrieval) and drives F1 month retrieval and the F2 budget-period id lookup from the **same** `YearMonth` (`singleMonth(month)`, `f2BudgetPeriodIds.apply(...)`) — one month identity end-to-end. | **VERIFIED — no change needed** |
| **C-6 F1 readiness** | F1 services use internal `ready` guards (throw `IllegalStateException` when unready); F3's `F1EvidenceAdapter.guardReady` converts to `StateIntegrityException`. There was no supported read-only accessor for downstream consumers. | **IMPLEMENTED** (see §4 A4) |
| **A5/G-03-A3 monthly NCF** | F1 computes NCF itself (`FinancialSummaryService.java:50` — `income + refunds − expenses`, BigDecimal); `F1EvidenceAdapter` carries the F1-computed value verbatim in `F1PeriodSummaryPayload.netCashFlow` per month. The FSI trigger previously depended on caller-supplied `BigDecimal[]`. | **IMPLEMENTED** (see §4 A5) |
| **G-17/G-18 AI** | `AIHelper` (ILMU endpoint, Bearer auth from `config/config.txt`, log-before-return, `AIServiceException` fail-closed); no Web Search mechanism anywhere; `config/` contains only `config.txt.example` (no real key). | **LIVE PROBE EXECUTED** (see §5) |

## 3. Adapter and Data-Flow Contract Assessment

- Data-flow direction is strictly F3 → adapters → F1/F2; neither F1 nor F2 imports F3.
- Sufficiency semantics are explicit at both boundaries (per-record/per-slot statuses); no adapter defaults absence to zero.
- Provenance (record id, owner feature, period, lifecycle) is carried on both boundaries, satisfying snapshot evidence requirements.
- Both interfaces are already consumed in production code with no known incompatible gaps; introducing duplicate contracts was rejected (work order rule 3).

## 4. Workstream A Implementation

**A1/A2/A3 (C-2/C-3/C-5):** verified, reused, no source change. Evidence: audit table §2; month-key enforcement pinned by `IntegratedEvidenceFlowTest.monthKeyRecordIsPassiveAndAssemblerEnforces` and `assemblerRejectsNullMonthKeyFunction`.

**A4 (C-6) — files changed:** `advisor/integration/F1EvidenceAdapter.java` — new `F1Readiness` enum (`READY`, `UNAVAILABLE`, `INVALID`) and public `readiness()` accessor probing the wired mandatory F1 services read-only through the existing `guardReady` path; `UNAVAILABLE` is explicitly documented as never to be interpreted as zero-valued evidence. Probe methods use existing read APIs only (`transactions::getAll`, `accountBook::getOpeningBalance`); no lifecycle mutation.

**A5 (G-03-A3) — files changed:** `advisor/application/EvidenceAssembler.java` — `AssemblyOutcome` extended with `monthlyNetCashFlow` / `monthlyNetCashFlowPeriods` arrays (backward-compatible 4-field constructor retained); during aggregation each AVAILABLE month's **F1-computed** `netCashFlow` (from `F1PeriodSummaryPayload`, consumed verbatim — Java authoritative, precision untouched) is recorded; incomplete months contribute nothing and the aggregate disclosure reason is preserved. Production callers now obtain monthly NCF from assembly output instead of supplying arbitrary arrays; `InsightEvaluationService.evaluateFromAssessmentResult(..., monthlyNetCashFlow, ...)` receives production evidence. Insufficient evidence yields no fabricated FSI result (the existing skip-reason path is unchanged).

## 5. Workstream B — Live Capability Verification

**G-18 (live ILMU connectivity)** — executed for real by `AIHelperLiveCapabilityProbeTest.liveRequestOutcomeIsClassifiedAndFailsClosed` against the default `https://api.ilmu.ai/v1/chat/completions` endpoint:

- **Recorded outcome: `CONFIG_UNAVAILABLE` — "ILMU API configuration is missing. Create config/config.txt."** (execution evidence, not assumption)
- Classification states exercised and verified: SUCCESS / EMPTY_REPLY / CONFIG_UNAVAILABLE / NETWORK_UNAVAILABLE / SERVICE_ERROR — the probe records whichever materialises and never asserts success.
- Fail-closed verified: an unreachable endpoint + missing config raises explicit `AIServiceException` (never silent success, never a core-operation blocker).
- Credentials: no `Bearer`/key material in failure messages (asserted); the API key is read from `config/config.txt` only and never logged.
- **Limitation:** end-to-end authenticated connectivity and provider/model availability could not be verified in this workspace because no API key is configured; a rerun after installing `config/config.txt` with a real key is required for a SUCCESS-class record. AI unavailability does not disable core operations (asserted structurally + at runtime).

**G-17 (Web Search entitlement)** — the backend has **no Web Search surface** (grep over `AIHelper`/`AiTransportPort`/advisory AI package: no web/search mechanism; `sourceAttributions` always empty per the register). Live entitlement verification therefore cannot be executed from this codebase and remains the Khairul+Amzar action recorded in `WP08-01_IMPLEMENTATION_GAP_AND_DISCREPANCY_REGISTER.md`. **Disposition: BLOCKED BY EXTERNAL DEPENDENCY (entitlement check + product capability); not an implementation defect.** The disclosed-fallback behaviour for AI unavailability is verified (B suites).

## 6. Workstream C — Integrated Test Report

New tests (`IntegratedEvidenceFlowTest`, 4; `AIHelperLiveCapabilityProbeTest`, 2):

| Test | Verifies |
|---|---|
| `monthKeyRecordIsPassiveAndAssemblerEnforces` | C-5 carrier semantics |
| `assemblerRejectsNullMonthKeyFunction` | C-5 enforcement before retrieval |
| `assemblyOutcomeCarriesProductionMonthlyNcfArrays` | A5 record contract (production NCF arrays + backward compat) |
| `f1ReadinessAccessorDistinguishesStates` | A4 accessor contract |
| `liveRequestOutcomeIsClassifiedAndFailsClosed` | G-18 live probe (recorded `CONFIG_UNAVAILABLE`) |
| `aiUnavailabilityFailsClosedWithoutTouchingCoreState` | AI failure isolation (AI-AC-05) |

Cross-feature flows previously covered and rerun green: F1→F2 (`Wp0602CF2EvidenceAdapterTest`, 35), F1→F3 (`Wp0603F1EvidenceAdapterTest`, 29), F2→F3 budget evidence, insight generation/publication (`G03*`, `G19*` suites), readiness/incomplete-evidence handling (adapter + assembler suites). **No new critical defects found**; one transient compile issue during A4 (wrong probe method reference) was fixed at its own checkpoint.

## 7. Exact Files Changed and Test Results

**Production (2 files):**
1. `advisor/application/EvidenceAssembler.java` — A5 monthly NCF arrays on `AssemblyOutcome` + collection during aggregation.
2. `advisor/integration/F1EvidenceAdapter.java` — A4 `F1Readiness`/`readiness()` accessor.

**Tests (3 files):** `IntegratedEvidenceFlowTest.java` (new), `AIHelperLiveCapabilityProbeTest.java` (new), `Wp0603F1EvidenceAdapterTest`-adjacent probes unchanged (suite rerun green).

**Results:** `./mvnw test` — **1007 run, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS** (up from 1001; net +6). `git diff --check` clean.

## 8. Remaining Limitations and Deferred Items

| # | Item | Disposition |
|---|---|---|
| L-1 | G-17 Web Search entitlement: no backend surface; live check requires Khairul+Amzar | BLOCKED BY EXTERNAL DEPENDENCY (register-mandated sequence unchanged) |
| L-2 | G-18 authenticated connectivity: requires `config/config.txt` with a real ILMU API key; rerun probe after key installation | OWNER ACTION |
| L-3 | Adapter interfaces remain marked PROPOSAL in javadoc | Joint-review formality; behaviour matches approved properties — owner may promote status |
| L-4 | AME completeness mechanism still absent on F1 side (pre-existing, out of WP08 scope) | Pre-existing register item |
| L-5 | `evaluateFromAssessmentResult`'s `monthlyNetCashFlow` parameter is now production-fed at the assembler level; wiring it into the lifecycle's insight auto-invocation remains composition work | Deferred to the composition/PSVM work package (consistent with prior hold points) |

## 9. Git Branch and Working-Tree Status

Branch `feat/f3-g03-insight-integration` @ `87e31f0` — unchanged. Working tree: 98 uncommitted entries (72 pre-existing authorised + WP02/C4 chain + this WP08). Branch switch to `main` remains blocked by the uncommitted authorised work (protocol deviation reported each package; nothing discarded). No Git history operations performed.

**Submitted for owner review. Do not self-accept.**
