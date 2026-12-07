# FEATURE_3_FINAL_WORK_SUMMARY_AND_OPENBOT_HANDOVER.md

**Project:** Smart Student Budget Tracker (SSBT)
**Feature:** Feature 3 — Financial Advisor
**Purpose:** Final work summary and handover from the ILMUCode harness to the incoming OpenBot harness
**Prepared by:** ILMUcode agent (outgoing), acting under Khairul's handover work order
**Date:** 2026-12-07
**Evidence rule applied throughout:** every claim below is either [VERIFIED] (source/document inspected in this session), [REPORTED] (historical result recorded in accepted project documents, not re-executed), [OWNER-STATEMENT] (stated in the handover work order but **not** verifiable in the repository — flagged), or **NOT VERIFIED**. Nothing is invented.

---

## 1. Executive Summary

Feature 3 — Financial Advisor is roughly one-quarter implemented against its 97-component approved specification, with the implemented portion (the assessment-evidence foundation) built to a high standard and fully verified: domain model, array storage, TXT persistence with WAL and transaction coordinator, exceptions, the frozen F1/F2 evidence retrieval contract, both adapters, evidence assembly, the `AdvisoryFacade` presentation boundary, and the composition root. Work packages WP01–WP07 are complete and closed (WP-07 closed with conditions; Application Bootstrap Integration deferred). WP08-01 established, by owner decision, that completion scope is **V0 Option A: Full-Spec Completion** — all 97 component IDs, none waived — and produced the readiness assessment, traceability matrix, verification plan, documentation gap register, and dependency/risk register that the incoming agent should treat as its operational baseline. A source-level AI integration investigation (read-only) confirmed `AIHelper` is spec-conformant and requires no mandatory changes, while the entire F3-side AI integration surface is unimplemented.

**Critical discrepancy for the incoming agent:** the handover work order describes a "WP-09-01 AI Integration Technical Design" workstream (TP-01 Request Scope Policy, TP-02 RequestScopeValidator, decisions SG-06..SG-13). **This workstream does not exist anywhere in the repository** — not in docs, source, or any reachable commit on any branch (verified 2026-12-07, §7). The SG decisions are recorded in §5.4 of this handover **as owner statements carried in the handover work order**, not as repository evidence. The incoming agent must independently locate or obtain those source documents before treating them as the working baseline — they may exist outside this repository snapshot (another harness, another machine, or uncommitted material). This report deliberately does not reconstruct or invent them.

**Immediate next action:** obtain/verify the WP-09-01 AI Integration Technical Design documents (or re-issue the design task), then continue per the WP08-01 verification plan Phase V1/V2 authorisations. No implementation is authorised at handover.

---

## 2. Project Identity and Architecture

### 2.1 Project overview [VERIFIED]

- **Project:** Smart Student Budget Tracker — a personal-finance application for the WIX1002 (Fundamentals of Programming) course, Universiti Malaya. Four-feature architecture: Feature 1 — Financial Tracker (Amzar), Feature 2 — Budget Planner (Fawwaz), Feature 3 — Financial Advisor (Khairul), plus a GUI (Nizar). Spec: `docs/specifications/FEATURE_1_FINANCIAL_TRACKER.md`, `FEATURE_2_BUDGET_PLANNER.md`, `FEATURE_3_FINANCIAL_ADVISOR.md` (all v1.0 APPROVED), and `docs/specifications/WIX1002_PROJECT_GUIDELINES.md`.
- **Governance docs [VERIFIED]:** `docs/project/PROJECT_OVERVIEW.md`, `DEVELOPER_RESPONSIBILITY_MATRIX.md`, `DEVELOPMENT_WORKFLOW.md`, `GITHUB_CONVENTIONS.md`, `DOCUMENT_AUTHORITY_AND_CHANGE_CONTROL.md`; `docs/agent-instructions/` contains the onboarding protocol and per-developer agent instructions (including `AGENT_KHAIRUL_F3_BACKEND_LEAD.md` v1.0 APPROVED and `AGENT_AMZAR_F1_OWNER_AIHELPER_PRESENTATION_VIDEO.md`).

### 2.2 Feature 3 objectives and boundaries [VERIFIED — spec]

F3 must provide: Financial Assessment (FHS with four domains, ≥2 eligible for an overall score; Debt Management's three indicators with mandatory ODTI), Financial Insights, Financial Guidance, Financial Action Planning, Progress Monitoring, Advisory Management, Financial Goal Management, and twelve cross-cutting requirements (CF-01..CF-12). Boundaries: Java is authoritative for all calculations and business rules (CF-01); AI is advisory-only and never authoritative (CF-02/BR-05); F3 never modifies F1/F2 records or persistence (CF-06); missing data is never zero (CF-03); user confirmation gates state changes (CF-05); no false success (CF-09/CF-10); the GUI displays backend status and never manufactures success (§16.3).

### 2.3 Mandatory technical constraints [VERIFIED — honoured in source]

- Java 25 LTS, Eclipse Temurin, Maven + Wrapper, `maven.compiler.release=25`, preview features disabled (`pom.xml` line 10).
- **No Java Collections Framework for F3 production storage** — plain arrays with separate counters, `System.arraycopy` growth (honoured across all 50 advisor classes).
- TXT persistence with documented schemas, atomic writes, WAL; custom checked/unchecked exception conventions (WP05).
- Shared ID counters via `data/id_counters.txt` — F3's `IdCounterManager` (schema `#ID_COUNTERS|schemaVersion=1`) vs F2's `IdCounterRepository` (schema `#SCHEMA_VERSION=1`/`#ENTITY=id_counter`) are **incompatible on the same file** — the unresolved C-4 policy dependency.
- API keys only in `config/config.txt` (git-excluded; template `config/config.txt.example`); never hardcoded or committed.

### 2.4 Human project leader's role and authority [VERIFIED]

**Khairul** — Project Leader, Feature 3 Owner, Backend & Integration Lead (`DEVELOPER_RESPONSIBILITY_MATRIX.md`, `AGENT_KHAIRUL_F3_BACKEND_LEAD.md`). Sole authority for: task authorisation, design acceptance, implementation work orders, Git staging/commit/push, PR approval and merge, and closure decisions. The agent is an assistant — never a project authority; it must not invent approvals or self-accept work. Khairul must not implement F1/F2 business logic on behalf of Amzar/Fawwaz, nor Nizar's frontend integration.

### 2.5 The agent's role and previous responsibilities [VERIFIED by work history]

The ILMUCode agent served as Khairul's development assistant across WP06–WP08-01 and the AI integration investigation: read-only readiness reviews, technical designs, authorised implementations (composition root, composition verification), documentation revisions, closure reviews, audits, and the AI readiness investigation — always under explicit per-task work orders with execution restrictions, submitting everything for owner review and never self-approving.

---

## 3. Feature 3 Development History (chronological)

All paths relative to `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/` unless noted.

| # | Package | Objective | Deliverables (paths) | Approval status [VERIFIED unless noted] | Outstanding |
|---|---|---|---|---|---|
| 0 | WP01–WP05 | Package prep; domain model; array storage; TXT persistence (codec, repositories, coordinator, WAL, IdCounterManager); exception foundation | Domain carriers (`FinancialAssessmentResult`, `AssessmentInput`+Builder, `MnriResult`, etc.), storage stack, `AdvisoryValidationException`/`StateIntegrityException` | ACCEPTED (closure recorded in WP06-TP-01 baseline reconstruction; commit `03f9a3b` cited for WP02, `14d8b15` WP04, `2b8b51d` WP05) | None (except D-1/D-7 open owner dependencies — Amzar) |
| 1 | WP06-TP-01 | Integration boundaries readiness | `WP06-TP-01_INTEGRATION_BOUNDARIES_READINESS_REPORT.md` (+TP-01A delta) | ACCEPTED; owner deferrals recorded (action contracts to a later package; A11) | — |
| 2 | WP06-01 | F2 adapter joint review | `WP06-01_F2_ADAPTER_JOINT_REVIEW_REPORT.md`; frozen `F2ReadAdapter` (WP06-01 Q1) | ACCEPTED | C-3 (`DefaultF2ReadAdapter` PROPOSAL status) open — Fawwaz |
| 3 | WP06-02A/B/C | Retrieval contract + F2 evidence adapter | Design + implementation + CR01 corrective reports; `Feature3EvidenceRetriever`, contract types, `F2EvidenceAdapter` | ACCEPTED | COND-A (RetrievalIssue reason-preservation) accepted limitation |
| 4 | WP06-03 (+TP-01, CP01) | F1 evidence adapter | `WP06-03_*`; `F1EvidenceAdapter` (CP-01 corrected; decisions 7/8) | ACCEPTED | D-1 (frequency vocabulary), D-7 (AME completeness) open — Amzar |
| 5 | WP06-04 (+TP-01) | Evidence assembly | `WP06-04_*`; `EvidenceAssembler` (B01–B07), `AssessmentStatusMapper`, `SupplementalEvidence`; **D-3 Option B approved: no scoring/snapshot/coordinator** | ACCEPTED | Scoring body outstanding (Full-Spec Completion) |
| 6 | WP06-05 (+TP-01) | AdvisoryFacade | `WP06-05_*`; `AdvisoryFacade`, `AdvisoryRequest`, `AdvisoryResult` (FAC-1..4) | ACCEPTED | — |
| 7 | WP06-06 (TP-01) | Integration closure | `WP06-06_TP-01_INTEGRATION_CLOSURE_READINESS_REPORT.md` — "READY TO CLOSE WP06, CONDITIONAL on COND-A"; **WP06 formally CLOSED** (owner decision) | CLOSED | Deferred items carried: scoring, snapshot, composition root (D-4), capabilities query, action contracts |
| 8 | WP07-TP-01 (→ Rev 1.2) | Application foundation readiness | `WP07-TP-01_APPLICATION_FOUNDATION_READINESS_REPORT.md`; proposed WP09 identifier (later superseded by authoritative WP-07 numbering) | Rev 1.2 ACCEPTED | — |
| 9 | WP07-01 (Rev 1.1; historical file WP09-01) | Composition-root ownership & bootstrap design | `WP07-01_COMPOSITION_ROOT_OWNERSHIP_AND_BOOTSTRAP_DESIGN.md` — P1 bootstrap ownership APPROVED (Khairul, project-level); counter registration excluded; IdCounterRepository side-effect inspection (construction side-effect-free); F2ReadAdapter method surface verified | **APPROVED AND CLOSED** (owner) | — |
| 10 | WP07-02 (Rev 1.1; historical file WP09-02) | Composition root implementation | `Feature3CompositionRoot` (+`F1AdapterServices` record), `Wp0702CompositionRootTest.java` (contains class `Wp0902CompositionRootTest` — naming inconsistency recorded), `WP09-02_IMPLEMENTATION_REPORT.md`; **612/612 tests [REPORTED]** | **ACCEPTED** (owner) | — |
| 11 | WP07-03 (Rev 1.1) | Composition verification | `Wp0703CompositionVerificationTest.java` (3 tests), `WP07-03_COMPOSITION_VERIFICATION_REPORT.md`; real F1/F2 chains with stub F1ReadAdapter; **3/3 focused, 615/615 full [REPORTED]**; D-6 assertions hardened; date race fixed | **ACCEPTED AND FORMALLY CLOSED** (owner) | Production end-to-end NOT claimed (C-2/C-3) |
| 12 | WP07-04 (Rev 1.0) | Application foundation closure review | `WP07-04_APPLICATION_FOUNDATION_CLOSURE_REVIEW_REPORT.md`; verdict **READY TO CLOSE WP-07 WITH CONDITIONS**; bootstrap gap recorded as outstanding integration responsibility | **WP-07 CLOSED WITH CONDITIONS; Application Bootstrap Integration DEFERRED** (owner decisions) | Bootstrap = separate future package after F3 + GUI completion |
| 13 | WP08-01 (Rev 1.2) | Readiness audit & verification planning | Five deliverables: `WP08-01_FEATURE_3_READINESS_ASSESSMENT_REPORT.md`, `WP08-01_REQUIREMENT_TRACEABILITY_MATRIX.md`, `WP08-01_VERIFICATION_PLAN.md`, `WP08-01_DOCUMENTATION_GAP_REGISTER.md`, `WP08-01_EXTERNAL_DEPENDENCY_AND_RISK_REGISTER.md`; verdict **NOT READY** (≈10–12% rough-estimate coverage; 77 non-FA IDs + FA scoring body outstanding); **V0 Option A: Full-Spec Completion** selected by owner; plan phases V1–V5 defined | Deliverables REVISED to Rev 1.2 per owner instructions; **WP08-01 NOT self-accepted — owner acceptance NOT VERIFIED in repo** | Owner acceptance of WP08-01 |
| 14 | AI integration investigation | Read-only AIHelper↔F3 readiness | `TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md` — AIHelper READY (no mandatory changes); F3 integration surface 0/9 implemented; log-before-return verified; minimum-change path = build F3 layer, leave AIHelper untouched | Investigation COMPLETE — IMPLEMENTATION NOT AUTHORISED (status marker in report) | F3 AI integration layer (design + implementation, unauthorised) |
| 15 | **WP-09-01 AI Integration Technical Design** | Per handover work order: TP-01 Request Scope Policy; TP-02 RequestScopeValidator design; SG-06..SG-13 decisions | **NOT FOUND IN REPOSITORY** — see §5.4 and §13 | [OWNER-STATEMENT] — see §5.4 | Location/verification of the actual documents |

**Current test baseline [REPORTED]:** 615/615 (last executed during WP07-03; not re-executed since by any agent task).

---

## 4. Approved Specifications and Decisions

### 4.1 Authoritative documents [VERIFIED paths & status]

| Document | Path | Version / status | Notes |
|---|---|---|---|
| Feature 3 functional specification | `docs/specifications/FEATURE_3_FINANCIAL_ADVISOR.md` | v1.0 APPROVED — authoritative functional baseline | 97 component IDs (§2/§23), BR-01..24 (§26), CF-01..12 (§10/App.C), 30 acceptance criteria (§28), AI rules (§20), formulas (§27) |
| Feature 3 architecture | `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/FEATURE_3_ARCHITECTURE.md` | v1.0 APPROVED (approved as technical-design baseline; internal PROPOSED labels retained by design) | Layering; §4.3 component table |
| Financial Assessment design | `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/FEATURE_3_FINANCIAL_ASSESSMENT_DESIGN.md` | F3-TD-01 v1.0 APPROVED (approval commit `bc963ef` on `origin/docs/f3-technical-design`: "docs(f3): approve financial assessment technical design v1.0") | |
| Cross-feature contracts | `docs/integration/CROSS_FEATURE_DATA_CONTRACTS.md`, `INTEGRATION_ARCHITECTURE.md`, `INTEGRATION_ACCEPTANCE_CRITERIA.md` | Approved (per project docs) | F2ReadAdapter family derives from these |
| Agent instructions | `docs/agent-instructions/UNIVERSAL_AI_AGENT_ONBOARDING_PROTOCOL.md`; `AGENT_KHAIRUL_F3_BACKEND_LEAD.md` (v1.0 APPROVED); `AGENT_AMZAR_F1_OWNER_AIHELPER_PRESENTATION_VIDEO.md` | APPROVED | **Incoming OpenBot agents must read the universal protocol and their developer's instruction file; do not read other developers' individual instructions beyond what governance permits** |
| AIHelper setup | `docs/technical-design/AIHELPER_SETUP.md` | Operational doc (endpoint `https://api.ilmu.ai/v1/chat/completions`, model `ilmu-glm-5.3`, key handling, log/privacy rules) | |
| Shared counter contract | `docs/technical-design/SHARED_ID_COUNTER_CONTRACT_DRAFT.md` | **DRAFT — not approved** (C-4 unresolved) | |
| WP06/WP07/WP08-01 reports | Paths in §3 | Accepted/closed historical record; **do not rewrite**; historical WP09-01/WP09-02 identifiers preserved inside filenames | Owner renamed the WP09-01 design file to `WP07-01_...`; the WP09-02 implementation report file retains its historical name |
| Temporary investigation | `docs/technical-design/FEATURE 3 TECHNICAL DESIGN/TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md` | **TEMPORARY** — investigation output; not an approved design | Convert/supersede via an authorised design task |

### 4.2 Key approved decisions register [VERIFIED unless noted]

- **D-1** commitment-frequency vocabulary (Amzar) — open; DCRI stays INSUFFICIENT until resolved. **D-2** revision-capture persistence — PROPOSED, unapproved. **D-3 Option B** — APPROVED and binding through WP-07: no scoring, no `FinancialAssessmentResult` construction for actual assessments, no coordinator invocation, no snapshot capture, no assessment persistence, **until a separately authorised package lifts it per-package**. **D-4** composition root — implemented via WP07-01/02, CLOSED. **D-5** BUR verbatim consumption — ENFORCED. **D-6** no synthetic sources — ENFORCED (zero identity sources abort assembly: `EvidenceAssembler.java:559-560`). **D-7** AME eligible-month criterion (Amzar) — open.
- **CR-01..CR-04** adapter-corrective decisions — enforced in source. **COND-A** RetrievalIssue reason-preservation limitation — accepted.
- **P1** project-level bootstrap ownership — APPROVED (Khairul, at `SmartSttudentBudgetTracker.main`; invokes owner-prescribed public APIs; never owns F1/F2 internals). **Implementation DEFERRED** to a separate future package after F3 + GUI completion (WP-07 closure condition).
- **C-1..C-8 dispositions** — see `WP08-01_EXTERNAL_DEPENDENCY_AND_RISK_REGISTER.md` (Rev 1.2): C-1 satisfied; C-2 (F2's production `F1ReadAdapter` — Amzar contract/Fawwaz implementation, outstanding), C-3 (`DefaultF2ReadAdapter` PROPOSAL status — Fawwaz), C-4 (shared-counter policy — unresolved; gates snapshot ID allocation/capture only), C-5 (month-key caller — routed to the future bootstrap package), C-6 (F1 readiness accessor — accepted limitation, fail-closed verified), C-7 superseded (authoritative numbering WP-07/WP-08), C-8 governance in force.
- **V0 Option A: Full-Spec Completion** — APPROVED (owner, during WP08-01 Revision 1): all 97 component IDs in scope; six non-FA groups = exactly 77 IDs; unimplemented requirements remain OUTSTANDING, never waived; any future baseline change requires a formal owner decision.
- **Verification gate rule:** C-2/C-3 gate production end-to-end claims only — not unit-level or composition-boundary testing.

### 4.3 Work-order-referenced design topics — repository status [VERIFIED absence]

The handover work order lists these as subjects of approved material; **none was found in the repository** (searched docs/, src/, and all reachable commits across all branches on 2026-12-07): *AI Integration design; Request Scope Policy; RequestScopeValidator; Rejected Request Logging (as a design document); WP-09-01 as a document workstream*. The only related repository facts: `advisor/package-info.java` documents the AI exception-propagation contract ("`AIHelper` throws `AIServiceException`; the exception identity is preserved until the application layer"), and `AGENT_AMZAR_F1_OWNER_AIHELPER_PRESENTATION_VIDEO.md` establishes Amzar's AIHelper ownership. See §5.4 for the owner-stated decisions.

---

## 5. Current Workstream Status

### 5.1 WP-08 — Verification (the active authorised workstream)

WP08-01 is complete at Revision 1.2 (five deliverables) and **awaiting formal owner acceptance** (not self-accepted; acceptance NOT VERIFIED in repo). **WP08-02 has NOT started.** The verification plan's next executable phases: V1 (committed-baseline regression re-baseline — requires the owner to commit the uncommitted working tree first) and V2 (FA scoring verification — requires an authorised scoring implementation package first, with C-4 resolved before its snapshot-capture portion).

### 5.2 AI integration (investigation complete; design/implementation unauthorised)

`TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md` (temporary) is the current AI-integration evidence baseline: AIHelper verified source-level (§6); F3 integration surface 0/9 responsibilities; minimum-change path defined; five outstanding technical decisions (D-A..D-E: log content, exception categorisation, finish-reason handling, Web Search scope, log retention).

### 5.3 Application bootstrap integration — DEFERRED

Design approved (WP07-01 §5 Phases A–D), implementation deferred to a separate future package after F3 and GUI completion. WP-08 verification uses the composition boundary and test harnesses; the production entry point (`SmartSttudentBudgetTracker.main` — still a Hello-World stub [VERIFIED]) is never modified within WP-08.

### 5.4 WP-09-01 — AI Integration Technical Design [OWNER-STATEMENT; NOT VERIFIED in repository]

The handover work order states that a WP-09-01 AI Integration Technical Design workstream exists with the following content. **This agent could not verify any of it in the repository** (§4.3). It is recorded here verbatim-in-substance as the owner's stated position, explicitly flagged: the incoming agent must obtain the actual documents (or confirm they exist elsewhere) before relying on them.

**TP-01 — Request Scope Policy** [OWNER-STATEMENT]: governs which user requests are in F3's advisory scope. **TP-02 — RequestScopeValidator Technical Design** [OWNER-STATEMENT]: F3-owned validation of requests before any AI involvement. Document statuses of TP-01/TP-02: NOT VERIFIED.

**SG decisions as stated by the owner [OWNER-STATEMENT — approval statuses as given in the handover work order]:**

1. **SG-06 — Hybrid Deterministic Classification with Clarification Fallback.** Requests are classified deterministically first; ambiguous requests fall back to clarification rather than AI guessing.
2. **SG-09 — Mixed-Intent Handling: Clarification Before Processing.** Requests mixing multiple intents are clarified before any processing.
3. **SG-10 — Controlled Conversation Context.** Conversation context carried into AI interactions is bounded and controlled (aligns with spec §9 minimum-context and §20.2).
4. **SG-11 — Malay, English and code-switching support with bounded input tolerance.** The request layer must handle Malay/English/code-switching input within bounded tolerance.
5. **SG-12 — Classification Acceptance Criteria, with numerical thresholds remaining TBD.** Acceptance criteria exist; the numeric thresholds are explicitly TBD (consistent with spec §23's no-silent-TBD rule — they must be resolved before verification).
6. **SG-13 — Rejected Request Logging — APPROVED WITH COMMENT.** The approved decision carries Amzar's conditions, which the incoming agent must preserve exactly:
   - Scope validation remains owned by Feature 3.
   - AIHelper must not classify requests.
   - A dedicated rejected-request logging path is required.
   - Minimum audit information only.
   - No full question and no unnecessary personal/financial data in rejection logs.
   - Separate exception categories for AI service failures and logging failures.
   - Rejected requests must never proceed to external AI if logging fails.
   - Preserve `AIHelper.ask(String)` and Feature 1 behaviour.

**Outstanding technical design questions [OWNER-STATEMENT + this agent's additions from the AI investigation]:** TP-01/TP-02 document location and approval status; SG-12 numeric thresholds; how SG-13's "separate exception categories" reconciles with the existing two-constructor `AIServiceException` (category enum vs subclasses — AI investigation decision D-B); whether rejected-request logging uses F3-owned TXT persistence (per the minimum-change path) or touches AIHelper; interaction of SG-06/09/10 with spec §9 Advisory Management (session memory, conversation history); where the RequestScopeValidator sits architecturally (facade boundary vs new application-layer service) consistent with "AdvisoryFacade remains the presentation boundary" and "no additional `FinancialAssessmentService`" constraints.

**Immediate next task for this workstream:** verify/obtain the TP-01 and TP-02 documents and their true approval statuses; if they cannot be located, request that Khairul re-issue them or re-authorise the design task. **Do not begin designing or implementing from §5.4's summaries alone.**

### 5.5 Amzar's decision concerning AIHelper changes [OWNER-STATEMENT + VERIFIED context]

- [VERIFIED context] Amzar is the Feature 1 owner and AIHelper's owning developer (`DEVELOPER_RESPONSIBILITY_MATRIX.md`; `AGENT_AMZAR_F1_OWNER_AIHELPER_PRESENTATION_VIDEO.md`). The previous AI-integration work order recorded: "Feature 1 owner has conditionally permitted rewriting AI source code if necessary, provided the fundamental shared-component structure is preserved. This is permission for a justified future change, not implementation authorisation." The minimum-change path requires **zero** AIHelper changes, so this permission is currently unused.
- [OWNER-STATEMENT] The handover work order reiterates this conditional permission and the preservation requirements (centralised access, `ask(String)`, externalised credentials, `AIServiceException`, caller compatibility). SG-13's conditions also bind any future AIHelper change.

---

## 6. AIHelper Investigation Findings (from `TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md`; all source-level [VERIFIED] with line citations there)

**Files:** `src/main/java/com/errorocc8/smartsttudentbudgettracker/service/AIHelper.java` (249 lines), `.../service/AIServiceException.java` (15 lines), `src/test/java/com/errorocc8/smartsttudentbudgettracker/service/AIHelperTest.java` (126 lines, 5 tests, real in-process HTTP server), `docs/technical-design/AIHELPER_SETUP.md`, `config/config.txt.example` (real `config/config.txt` absent from tree — evidence limitation).

- **Public contract:** `public String ask(String prompt) throws AIServiceException` — the only public method besides the no-arg constructor; a package-private 6-arg constructor exists for tests only (endpoint/model/config/log/timeouts injected).
- **Lifecycle:** null/blank prompt rejected before I/O → `loadApiKey()` per call (regular-file check; `ILMU_API_KEY=` parsing; missing file/key → distinct messages) → HttpURLConnection POST (connect 10s/read 30s; `Authorization: Bearer`, JSON content-type) → fixed-length streamed String-built body (`escapeJson`, all escapes incl. `\uXXXX`) → non-2xx → exception → full-body read → `extractReply` (indexOf scan for `choices`→`message`→`content` + hand-written string scanner; rejects missing/malformed/non-text/empty/unterminated with distinct messages; **no `finish_reason` check** — truncated replies silently accepted) → `logReply` → return.
- **Logging behaviour:** `logReply` at line 94 before `return` at 95 — log-before-**return** guaranteed by control flow; record = `[Instant]\n reply\n\n`, UTF-8, `CREATE,WRITE,APPEND` to `ai_log.txt` (project root); log failure → `AIServiceException("...cannot be displayed")` and the reply is **withheld** (test-verified mechanism, unexecuted). Prompt/model/caller are **not** logged. Log-before-**display** holds provided F3 callers display only `ask()` returns (caller discipline — risk R-1).
- **Error handling:** `AIServiceException` rethrown as-is; `IOException|RuntimeException` wrapped as "The AI service is unavailable or returned an invalid response." (blanket RuntimeException wrap may mask caller bugs — risk R-5); `finally disconnect()`. Failure categories distinguishable only by message string (13 distinct messages).
- **Verified F3-relevant facts:** AIHelper performs no financial calculation and holds no financial state; **zero production callers** (grep-verified — only `advisor/package-info.java` doc-comment and its test reference it); concurrency: unsynchronised log appends (risk R-2, low for a single-user GUI).
- **Required changes proposed but NOT authorised:** none mandatory. Deferred optional F1-side changes (each needs Amzar's approval + its own work package): finish-reason awareness in `extractReply`; optional caller/model metadata in log records; additive exception-category mechanism (relevant to SG-13's "separate exception categories"). F3-side integration layer (consent → context → minimisation → prompt → ask → validation → display gating → fallback) is the unimplemented work.
- **Verified vs assumption:** all §6 items are code-read observations with line numbers in the TEMP report; the only assumptions flagged are behavioural (e.g. real-config parsing never exercised — no `config/config.txt` in tree; tests not executed under the investigation's restrictions).

---

## 7. WP-09-01 Detailed Handover

**What is verifiable:** nothing of WP-09-01 exists in this repository snapshot (§4.3). What follows is the handover contract for the incoming agent, combining the owner-stated workstream (§5.4) with verified repository state:

1. **State:** TP-01 Request Scope Policy and TP-02 RequestScopeValidator design are [OWNER-STATEMENT] artefacts whose files, versions, and approval statuses are NOT VERIFIED here. The SG decisions (§5.4) are the owner's recorded positions; SG-13 is APPROVED WITH COMMENT with Amzar's eight conditions binding.
2. **Consistency checks the incoming agent must perform first:** (a) locate TP-01/TP-02; (b) check them against spec §16 (GUI/consent/confirmation), §20 (AI boundaries), CF-04/CF-05; (c) reconcile SG-13's "separate exception categories" with `AIServiceException` and the documented exception-propagation contract in `advisor/package-info.java`; (d) reconcile "AIHelper must not classify requests" and "preserve AIHelper.ask(String) and Feature 1 behaviour" with the minimum-change path (zero helper changes — classification and scope validation must be F3-owned); (e) confirm "rejected requests never proceed to external AI if logging fails" interacts correctly with AIHelper's existing withhold-on-log-failure behaviour (it already withholds the *reply*; rejected-request logging is a pre-`ask()` F3-side concern).
3. **Constraints that bind this workstream (all VERIFIED):** D-3 Option B per-package lifting; AdvisoryFacade remains the presentation boundary; no additional `FinancialAssessmentService`; no second facade; no Java Collections in F3 production storage; F1/F2 ownership preserved; credentials never hardcoded; no implementation without explicit authorisation; design approval ≠ implementation authorisation.
4. **Immediate next task:** the verification/location task in §5.4 — read-only. Only after the documents are verified (or re-issued) may a design TP proceed to owner review.

---

## 8. Outstanding Tasks and Dependencies (prioritised)

| ID | Task | Dependencies | Approval required | Deliverable | Type |
|---|---|---|---|---|---|
| T-1 | **Verify/locate WP-09-01 TP-01/TP-02 documents and SG decision records**; reconcile with spec and AIHelper findings | None | Khairul (provision of documents) | Verified document inventory / gap report | Read-only investigation |
| T-2 | **Owner acceptance of WP08-01 deliverables (Rev 1.2)** | None | Khairul | Acceptance record | Governance |
| T-3 | **Commit/PR the uncommitted WP06–WP08 baseline** (owner's Git authority; required before any verification baseline) | T-2 recommended | Khairul | PRs on `main` per `GITHUB_CONVENTIONS.md` | Git (owner-executed) |
| T-4 | **AI Integration Technical Design continuation** (RequestScopeValidator implementation design, rejected-request logging path per SG-13, F3 AI integration layer per TEMP report §12) | T-1; WP08-01 Phase V0 (done) | Khairul design acceptance (design ≠ implementation authorisation) | Design TP(s) | Design-only |
| T-5 | **FA scoring/assessment implementation package** (FA body: metrics, scoring functions §3.3, DM aggregation §3.4, coverage/FHS §3.5, weighting §3.6, versioning §3.8) — D-3 Option B lifted **only** by this package's authorisation | T-2; C-4 resolution needed before its snapshot-capture portion | Khairul work order | Implementation + tests (incl. the five mandatory §3.9 test categories) | Implementation |
| T-6 | **FI/FG/FAP/PM/AM/GM implementation packages** (77 IDs, Full-Spec Completion) | T-4/T-5 sequencing per owner | Khairul work orders | Per-package implementation + tests | Implementation |
| T-7 | **Verification Phase V1** — re-baseline suite on committed tree; fresh execution evidence | T-3 | Khairul work order | Execution report | Test execution (authorised task only) |
| T-8 | **Verification Phase V2–V5** per `WP08-01_VERIFICATION_PLAN.md` (incl. AI-AC-01..05 in V4) | T-5/T-6/T-7; C-2/C-3 gate end-to-end claims | Khairul work orders | Phase reports; final acceptance sweep | Test execution + review |
| T-9 | **C-2/C-3/C-4/C-5/C-6 owner dependencies** (unchanged routing; see §4.2) | Owner channels | Amzar/Fawwaz/Khairul/Nizar | Resolutions or maintained open status | External |
| T-10 | **Housekeeping (optional, test-only pass):** rename class `Wp0902CompositionRootTest` → match file `Wp0702CompositionRootTest.java`; decide historical-identifier note policy | Owner authorisation | Khairul | Small test-only change | Implementation (minor) |
| T-11 | **Application Bootstrap Integration package** — DEFERRED; after F3 + GUI completion; design already approved (WP07-01 §5) | F3 completion; GUI (Nizar) | Khairul work order | Bootstrap implementation | Implementation (future) |

---

## 9. Repository and Git State

**[VERIFIED 2026-12-07, read-only; no Git mutations performed for this report]**

- **Current branch:** `feat/viva3-src-khaifit` (checked out at session start of this handover task). **Note:** this differs from the branch used for all WP06–WP08 work (`feat/f3-core-foundation`); the switch was made by Khairul between agent tasks — the agent did not switch branches.
- **Recent commits on current branch:** `7eb24c3 feat(viva2): Q1 and Q5 source code upload`; `1e3ddfc setting up for viva 2`; `9fd6f62 Merge remote-tracking branch 'origin/main' into feat/f3-core-foundation`; `fde42b3 feat(f3): establish WP06 retrieval contract foundation`; `2b8b51d feat(f3): establish validation and exception foundation`.
- **Branches:** local `feat/f3-core-foundation`, `feat/viva3-src-khaifit`, `main`; remotes `origin/main`, `origin/feat/f3-core-foundation`, `origin/feat/viva3-src-khaifit`, `origin/docs/f3-technical-design` (latest commit there: `bc963ef docs(f3): approve financial assessment technical design v1.0`).
- **Uncommitted changes observed:** modified `WP06-02C_IMPLEMENTATION_REPORT.md`, `EvidenceFamily.java`, `EvidenceItem.java`, `EvidencePayload.java`, `Wp0602BRetrievalContractTest.java`; untracked: the WP06 corrective/implementation reports, `TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md`, and (as of the last full status seen) the WP07/WP08-01 deliverables and the WP06/WP07-02/03 production/test files. **Whether the WP08-01 files were committed on `feat/viva3-src-khaifit` after my last status check is NOT VERIFIED** — the incoming agent must run `git status` first.
- **Recently merged PRs:** PR #21 (docs/feature-3-architecture-proposal → merge commit `5f59330`) observed in `origin/docs/f3-technical-design` history; other merge history NOT VERIFIED in detail.
- **Git pre-work protocol (mandatory):** "No Branch, No Work" — `git status` → inspect uncommitted changes → **stop and report if uncommitted user changes exist** (never discard/overwrite/stash without explicit authorisation) → `git switch main` → `git pull origin main` → `git switch -c <task-branch>` → verify branch → verify clean tree. Branch naming per conventions; all changes flow through PRs to `main`; the agent never stages/commits/pushes/merges without explicit authorisation.
- **Outstanding repository risks:** large uncommitted baseline (risk R-2 in the WP08-01 register); `config/config.txt` must never be committed (git-excluded; template only); `ai_log.txt` git-excluded for privacy; historical identifier mismatches (WP09-02 filename; `Wp0902` class in `Wp0702` file).

---

## 10. Governance and Restrictions (binding on incoming agents)

1. **No implementation without explicit human authorisation** — per-task work orders from Khairul; design approval is **not** implementation authorisation.
2. **No direct work on `main`;** follow the Git pre-work protocol (§9) for every task; all changes via reviewable PRs; the agent never approves or merges its own PR.
3. **No unauthorised changes to approved specifications** — conflicts are reported, never silently resolved; `DOCUMENT_AUTHORITY_AND_CHANGE_CONTROL.md` governs document authority.
4. **Do not modify another developer's assigned files or agent instructions**; read only the individual agent instruction assigned to the current developer.
5. **AI must never become authoritative** for financial calculations, records, state transitions or execution results (CF-01/CF-02/BR-05/§16.3); AI output is validated, logged before display, and never parsed as authoritative.
6. **Feature 3 must preserve F1/F2 ownership boundaries:** no F1/F2 production changes, no `loadExisting()`/`initializeEmpty()` from F3 production code, no direct F1/F2 persistence access, values consumed verbatim through approved contracts only.
7. **D-3 Option B discipline:** scoring/snapshot/coordinator/persistence remain prohibited except within packages that explicitly authorise them.
8. **Security:** API keys and credentials only in `config/config.txt` (git-excluded); never hardcoded, logged, or committed; if ever committed, treat as compromised.
9. **No-JCF production storage; Java 25; TXT conventions; WP05 exception conventions** — all enforced in accepted code.
10. **Honesty rules:** never claim unexecuted tests passed; label stub-backed tests as such; distinguish [VERIFIED]/[REPORTED]/inference; no silent TBDs (spec §23).

---

## 11. OpenBot Migration Context

### 11.1 Previous development workflow (ILMUCode harness)

- Single-agent engagement: Khairul issued per-task work orders (markdown, in-conversation) defining objective, authorised scope, execution restrictions, deliverables, acceptance criteria, and stop conditions; the agent executed within those bounds and submitted everything for review without self-approval.
- Mandatory project skill: **Git pre-work protocol** ("No Branch, No Work") enforced before any file-modifying task (§9). The protocol is documented at `.agents/skills/git-prework-protocol/SKILL.md` in the working tree — **incoming agents should read it; its authority derives from `GITHUB_CONVENTIONS.md` and `DEVELOPMENT_WORKFLOW.md`** (approved docs win over the skill on any conflict).
- Evidence discipline: every finding cited file/line; historical vs fresh results distinguished; execution only when a task authorised it; final reports ended with explicit status/authorisation markers.

### 11.2 Known ILMUCode model and capabilities [VERIFIED by usage]

- The outgoing agent is **ILMUCode's built-in assistant, powered by the model `builtin:ilmu/ilmu-glm-5.3`** (self-identification string; the AIHelper setup doc targets the same ILMU provider with model `ilmu-glm-5.3` — the project's AI feature integrates with this provider).
- Capabilities used: file read/write/edit within authorised scope; read-only Git inspection; Maven Wrapper builds/tests when authorised; subagent research delegation; skills (project Git protocol; document suites).
- **Known API/provider integration facts [VERIFIED from project docs, not from harness internals]:** the ILMU AI service endpoint is `https://api.ilmu.ai/v1/chat/completions` (chat-completions style, Bearer key in `Authorization` header, non-streaming, first text reply consumed); key from `config/config.txt` (`ILMU_API_KEY=`); `ai_log.txt` and `config/config.txt` are git-excluded. **Nothing beyond this is verified about provider quotas, rate limits, or harness configuration.**

### 11.3 Relevant limitations

- The outgoing agent executed **no** WP-09-01 work and cannot attest to SG/TP artefacts (§5.4) — the incoming agent inherits that gap, not the work.
- Test results are [REPORTED] from WP07-03; no fresh execution evidence exists in the handover.
- The GUI does not exist yet (Nizar's, unscheduled in reviewed documents); all "display" requirements are therefore design-facing.
- `config/config.txt` (real credentials) is intentionally absent from the tree; AI-dependent verification cannot run without it (owner-provided).

### 11.4 Instructions for incoming OpenBot agents

1. **Read first, in order:** `docs/agent-instructions/UNIVERSAL_AI_AGENT_ONBOARDING_PROTOCOL.md` → your developer's individual agent instruction → `docs/project/` governance docs → `docs/specifications/FEATURE_3_FINANCIAL_ADVISOR.md` → this handover → the WP08-01 five-deliverable set → `TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md`.
2. **Independently review this handover against the authoritative documents before continuing** (handover work order mandate) — treat nothing here as approval; statuses in §3/§4 are the record to check.
3. **Do not begin WP08-02, WP-09 implementation, or any source change without an explicit Khairul work order.** Design acceptance ≠ implementation authorisation.
4. **Run the Git pre-work protocol before any file-modifying task**; confirm the actual branch/state first — this handover's Git snapshot (§9) may be stale by the time you read it.
5. **Two-agent mode (Gemini/Antigravity and ILMUCode GLM-5.3 via OpenBot ILMU):** both may implement and review, subject to task authorisation, **separate worktrees**, and human governance. Coordinate through Khairul's task assignment; never modify another agent's in-flight worktree; route all approvals through Khairul.
6. **Do not assume the OpenBot harness is configured** — verify tooling (Java 25/Temurin, Maven Wrapper, Git) before any build/test task; report configuration gaps rather than improvising.
7. **Preserve the reporting conventions:** status/authorisation markers at report ends; evidence classes; no invented approvals; historical-identifier preservation (WP09-01/WP09-02 filenames).

---

## 12. Immediate Next Actions (for the incoming agent, in order)

1. **Read and verify:** the onboarding protocol, Khairul's agent instruction, the five WP08-01 deliverables, and this handover against the repository (`git status`, `git log` — read-only).
2. **T-1:** obtain/verify the WP-09-01 TP-01/TP-02 documents and SG decision records (§5.4) — or report them unlocatable and request re-issue from Khairul.
3. **T-2/T-3:** confirm WP08-01 acceptance status and the working-tree commit state with Khairul.
4. **Await authorisation.** The most likely authorised sequence after that: AI Integration design continuation (T-4, design-only) and/or the FA scoring implementation package (T-5, D-3 lift) per the verification plan — but **only on Khairul's explicit work order**.

---

## 13. Known Risks and Unverified Information

| # | Item | Class | Handling |
|---|---|---|---|
| U-1 | **WP-09-01 documents (TP-01/TP-02, SG-06..SG-13 records) not found in the repository** — the largest handover gap | NOT VERIFIED | T-1; do not design from §5.4 summaries alone |
| U-2 | WP08-01 owner acceptance; commit state of WP07/WP08-01 deliverables on `feat/viva3-src-khaifit` | NOT VERIFIED | First `git status`/`git log` by the incoming agent; ask Khairul |
| U-3 | Test results 615/615, 612/612, 3/3 | [REPORTED] | Re-baseline in Phase V1 before relying on them |
| U-4 | Branch state divergence (`feat/viva3-src-khaifit` vs `feat/f3-core-foundation`; viva-2/viva-3 commits by the human) | VERIFIED as observed; intent NOT VERIFIED | Ask Khairul which branch is the working baseline |
| U-5 | OpenBot harness configuration, Gemini/Antigravity setup | NOT VERIFIED | §11.4 item 6 |
| U-6 | Real `config/config.txt` presence on the production machine | NOT VERIFIED (absent in this tree) | Owner-provided; never commit |
| U-7 | SG-12 numeric thresholds | TBD by design (owner-stated) | Must be resolved before classification verification |
| U-8 | C-2/C-3/C-4/C-5/C-6 external dependencies | OPEN (register) | Maintain routing; re-check at every phase gate |
| R-H1 | Two-agent mode introduces concurrent-worktree conflict risk | RISK | Separate worktrees + Khairul coordination (§11.4.5) |
| R-H2 | This handover itself is uncommitted/unreviewed documentation | RISK | Submit via PR per conventions once Khairul authorises |

---

**HANDOVER STATUS: READY FOR OPENBOT REVIEW**

**IMPLEMENTATION AUTHORISATION: NOT GRANTED**

**SOURCE CODE MODIFICATIONS: NONE**

**BUILD/TEST EXECUTION: NONE**

**GIT MUTATIONS: NONE**
