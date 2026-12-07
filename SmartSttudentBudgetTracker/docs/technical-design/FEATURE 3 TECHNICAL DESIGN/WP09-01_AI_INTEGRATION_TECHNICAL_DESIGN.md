# WP09-01 — AI Integration Technical Design (Owner Approval Consolidation)

**Project:** Smart Student Budget Tracker (SSBT)\
**Feature:** Feature 3 — Financial Advisor\
**Work Package:** WP09-01 (Revised under `WP09-01-R1`, `WP09-02`, and Approval Consolidation)
**Responsible Owner:** Khairul (Project Leader, Feature 3 Owner, Backend & Integration Lead)\
**Prepared By:** Gemini (Antigravity, OpenBot `SSBT` agent)\
**Date:** 2026-12-07 (R1: 2026-12-07; WP09-02 R2: 2026-12-07; Consolidation: 2026-12-07)\
**Status:** DESIGN CONSOLIDATION COMPLETE (`D-E-PURGE` Option A Approved; `D-D` External Verification & `C-4` Open)\
**Implementation Authorisation:** `WP09-03` AUTHORISED TO START (Khairul, 2026-12-07; Web Search gated on `D-D`)

**Companion WP09-01 Deliverables (same directory):**
1. `WP09-01_AI_INTEGRATION_TECHNICAL_DESIGN.md` (this document)
2. `WP09-01_REQUEST_SCOPE_POLICY.md`
3. `WP09-01_REQUEST_SCOPE_VALIDATOR_DESIGN.md`
4. `WP09-01_REJECTED_REQUEST_LOGGING_DESIGN.md`
5. `WP09-01_DECISION_REGISTER.md`
6. `WP09-01_R1_CORRECTION_LOG.md` (covers `CR-01`..`CR-12`, `F-01`..`F-06`, and Approval Consolidation)

**Evidence Classification Applied Throughout:**
- `[VERIFIED]` — Observed directly in inspected specifications, governance/architecture docs, or Java source/test files.
- `[REPORTED]` — Historical result recorded in repository reports (e.g., `AIHelperTest` / WP07-03); not executed in this task.
- `[OWNER-APPROVED]` — Explicitly approved by Khairul (`SG-09 Option A`, `PROP-PROHIB`, and consolidated `2026-12-07` Option A approvals).
- `APPROVED WITH COMMENT` — Conditionally approved design decision by Amzar (`F1` / `AIHelper` owner) with strict scope limits (`D-B`, `SG-13`), design-only.
- `[OWNER-STATEMENT]` — Stated in Work Order `WP09-01` or `FEATURE_3_FINAL_WORK_SUMMARY_AND_OPENBOT_HANDOVER.md` §5.4–§5.5; not independently verifiable in prior committed repo design docs.
- `[PENDING EXTERNAL VERIFICATION]` — Approved approach requiring live provider verification before implementation (`D-D`).
- `[UNRESOLVED-DEPENDENCY]` — Cross-feature dependency remaining open (`C-4` shared ID counter).
- `NOT VERIFIED` — Runtime/provider property not verified by execution in this documentation-only task.

---

## 1. Purpose, Scope, and Authority Hierarchy

This document consolidates the Feature 3 AI Integration Technical Design after the `WP09-02` Technical Design Review (`F-01` through `F-06`), preserving all verified project rules and owner-approved decisions (`SG-09 Option A` and `PROP-PROHIB`, both `2026-12-07`). It is a **documentation-only design deliverable** — it does **not** authorise Java implementation (`WP09-03`).

### 1.1 Governing Authority Hierarchy `[VERIFIED]`
Per `docs/project/DOCUMENT_AUTHORITY_AND_CHANGE_CONTROL.md` §3.1:
1. `docs/specifications/WIX1002_PROJECT_GUIDELINES.md` (v1.0 APPROVED) — academic & AI helper constraints (§4–§5).
2. `docs/specifications/FEATURE_3_FINANCIAL_ADVISOR.md` (v1.0 APPROVED) — Feature 3 functional rules (§1.2, §5, §9, §15–§16, §20–§26, §28).
3. Approved integration documents (`INTEGRATION_ARCHITECTURE.md`, `CROSS_FEATURE_DATA_CONTRACTS.md`, `INTEGRATION_ACCEPTANCE_CRITERIA.md` — all v1.0 APPROVED).
4. Approved workflow & ownership governance (`DEVELOPER_RESPONSIBILITY_MATRIX.md`, `DEVELOPMENT_WORKFLOW.md`, `GITHUB_CONVENTIONS.md` — all v1.0 APPROVED).
5. Approved technical designs (`FEATURE_3_ARCHITECTURE.md` v1.0 APPROVED, `WP07-01` Rev 1.1 APPROVED, `WP06-05` FAC-1..4 ACCEPTED).
6. Individual instructions (`UNIVERSAL_AI_AGENT_ONBOARDING_PROTOCOL.md`, `AGENT_KHAIRUL_F3_BACKEND_LEAD.md` — both v1.0 APPROVED).
7. Existing source code (`AIHelper.java`, `AIServiceException.java`, `AIHelperTest.java`, `AdvisoryFacade.java`, `TxtRecordCodec.java`, `IdCounterManager.java`, `AssessmentHistoryRepository.java`, `AssessmentSnapshotRepository.java`, `WriteAheadJournal.java`, `advisor/package-info.java`) and `TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md`.

### 1.2 Core Architectural & Ownership Invariants `[VERIFIED]`
- **Java Authority (`CF-01`, `BR-01`):** Java owns all financial calculations, validation, insight detection, severity, lifecycle transitions, and execution state.
- **AI Advisory-Only Boundary (`CF-02`, `BR-05`, `§1.4`, `§16.3`):** AI explains validated findings and provides financial education; it never computes official amounts, mutates F1/F2/F3 records, infers fraud/FOMO/intent without evidence, or executes actions.
- **Feature Ownership (`CF-06`, `BR-02..04`):** Feature 1 (`Amzar`) owns actuals and `AIHelper` implementation; Feature 2 (`Fawwaz`) owns budgets; Feature 3 (`Khairul`) owns Financial Advisor and AI integration into Feature 3; GUI (`Nizar`) displays backend status without inventing business logic or success states.
- **Mandatory WIX1002 Constraints:** Plain Java arrays with separate integer counters (`no` Java Collections Framework in F3 production storage); UTF-8 pipe-delimited TXT persistence (`TxtRecordCodec`); `java.net.HttpURLConnection` + String-based JSON parsing in `AIHelper`; no hardcoded or committed API keys (`config/config.txt` local only).
- **D-3 Option B Boundary:** Financial Assessment scoring, coordinator invocation, and assessment snapshot capture remain prohibited outside separately authorised packages.

---

## 2. End-to-End Request Lifecycle `[VERIFIED + OWNER-APPROVED + APPROVED WITH COMMENT + PENDING EXTERNAL VERIFICATION]`

Free-form user questions are permitted in the AI Advisor interface `[OWNER-STATEMENT]`. Every request traverses a strictly ordered deterministic Java pipeline coordinated by `AdvisoryGuidanceService` (`CR-07`), ensuring non-scope, clarification, invalid-session, and logging-failure paths make `AIHelper` unreachable:

```text
[1] GUI / Caller starts an F3-owned single active UUID session (AdvisoryFacade.startGuidanceSession()) -> sessionId [PROP-SESSION]
    GUI / Caller invokes AdvisoryFacade.requestGuidance(AdvisoryGuidanceRequest)                                   [FAC-AI-API]
      │
      ▼
[2] Boundary Input & Session Validation (AdvisoryFacade -> AdvisoryGuidanceService)                                 [PROP-BOUND, PROP-SESSION]
      │  - null request / null or blank query / malformed input / disallowed control chars
      │    -> throw AdvisoryValidationException (GUI validation failure; NOT audit-logged)
      │  - null, blank, unknown, or closed sessionId (caller cannot invent, reuse, or hijack a session)
      │    -> fail closed (AdvisoryValidationException / invalid-session rejection; NOT logged as scope rejection; AI unreachable)
      │  - non-blank query > MAX_INPUT_CHARS (4,000 chars; no silent truncation)
      │    -> route directly to Rejected-Request Policy Gate (INPUT_BOUND_EXCEEDED)
      ▼
[3] Pure Deterministic Scope Classification: RequestScopeClassifier.classify(...)                                   [CR-02, F-03, F-04]
      │  - Zero I/O, zero persistence side effects, zero AIHelper involvement
      │  - Normalises input & masks non-executable quoted/negated/educational reference spans (F-03)
      │  - Checks intent-sensitive hard disqualifiers -> extracts structured domain/framing/unrelated signals
      │  - Evaluates 5-criteria coherent advisory intent grouping (F-04, SG-09 Option A)
      │
      ├──► REJECTED_OUT_OF_SCOPE (standalone non-SSBT, prohibited request, mixed safe+prohibited PROP-PROHIB, or >4,000 chars)
      │       │
      │       ▼
      │    [3a] RejectedRequestLogger.logRejectedRequest(...)                                                       [PROP-PATH, PROP-SCHEMA]
      │           - Dual lock (JVM monitor + OS FileLock on data/f3_rejected_requests.txt.lock)
      │           - Validates header on existing file; writes complete record + force(true) via ONE FileChannel
      │           - Event: REJECTED_NON_SCOPE_REQUEST; 4 minimal fields only (no raw question, no PII/financials)
      │           - If logging FAILS -> throws RejectedRequestLoggingException; AIHelper is UNREACHABLE (PROP-PROHIB #6/#7)
      │           - If logging SUCCEEDS -> returns AdvisoryGuidanceResult(REJECTED_OUT_OF_SCOPE) (PROP-PROHIB #5)
      │
      ├──► CLARIFICATION_AMBIGUOUS (SG-06) or CLARIFICATION_MIXED_INTENT (SG-09 Option A)
      │       │
      │       ▼
      │    [3b] Return AdvisoryGuidanceResult(CLARIFICATION_REQUIRED)
      │           - No audit log written; AIHelper is NOT called; no partial processing
      │
      └──► IN_SCOPE (single SSBT question OR multiple related SSBT questions satisfying F-04 coherence criteria)
              │
              ▼
[4] Consent & Session-Isolated Context Gate (CF-04, BR-20, §20.2, SG-10-BOUND, PROP-SESSION)
      │  - Look up single active AdvisorySession by validated F3-issued UUID sessionId ONLY (no cross-session inheritance)
      │  - Select minimum validated F3/F1/F2 evidence needed for the classified intent
      │  - Include education level ONLY if explicit consent is recorded (§20.2)
      │  - Apply bounded active-session context window (max 6 completed exchanges / max 6,000 historical chars;
      │    latest query has separate 4,000-char limit; remove oldest complete exchange first; no arbitrary message truncation)
      │  - If Web Search applies (D-D [PENDING EXTERNAL VERIFICATION]): sanitise query to strip personal/financial data (§20.3, AI-AC-04)
      ▼
[5] Prompt Construction (AdvisoryPromptBuilder; user query fenced as untrusted data)
      ▼
[6] Central AI Transport Seam: AiTransportPort -> AIHelper.ask(prompt)
      │  - Loads ILMU_API_KEY from config/config.txt
      │  - Sends POST via HttpURLConnection to https://api.ilmu.ai/v1/chat/completions (model: ilmu-glm-5.3)
      │  - Validates JSON shape via String scanning (extractReply)
      │  - Appends reply-only to ai_log.txt BEFORE returning (AIHelper.java:94-95; D-A)
      │  - On ai_log.txt write failure -> throws AILoggingException (extends AIServiceException, D-B)
      │  - On config/network/HTTP/parse failure -> throws AIServiceException
      ▼
[7] Exception & Fallback Mapping (AdvisoryGuidanceService — advisor/package-info.java)
      │  - Map AILoggingException -> FALLBACK_LOGGING_FAILED (AI-AC-02); other AIServiceException -> FALLBACK_AI_UNAVAILABLE (AI-AC-05)
      │  - Core F1/F2/F3 financial operations remain unaffected (CF-10)
      ▼
[8] Post-Return Response Validation & Display Gating (§16.2 step 8, §16.3, §20.4)
      │  - Verify reply came from ask() return (log-before-display discipline)
      │  - Validate reply is non-empty safe advisory prose; never parse AI text as authoritative values/actions
      │  - Provider-level finish_reason truncation check is DEFERRED for v1 (D-C Option A; known limitation)
      │  - Append turn to active AdvisorySession context buffer & data/f3_conversation_history.txt (separate from ai_log.txt, D-A, BR-22)
      ▼
[9] Return AdvisoryGuidanceResult(ANSWERED) to AdvisoryFacade -> GUI
```

---

## 3. Architecture, Session Isolation, and Facade Contract (`CR-07`, `CR-12`, `F-06`)

### 3.1 Approved Responsibility Separation (`PROP-ARCH` Option A, `[OWNER-APPROVED]` 2026-12-07)
1. **`RequestScopeClassifier` (Pure Classification):** Stateless deterministic classifier (`classify(...)`). Zero logger, zero file I/O, zero `AIHelper` reference.
2. **`RejectedRequestLogger` (Dedicated Audit Persistence):** F3-owned persistence component writing `REJECTED_NON_SCOPE_REQUEST` to `data/f3_rejected_requests.txt` via a single `FileChannel` + dual locking (`F-01`, `PROP-PATH`). Zero classification logic, zero `AIHelper` reference.
3. **`AdvisorySessionManager` (Session Lifecycle & Isolation, `PROP-SESSION`):** F3-owned manager maintaining **at most one active guidance session per application instance** (with bounded `Turn[]` + `int turnCount` inside the active `AdvisorySession`). Mints UUID `sessionId` values (`UUID.randomUUID().toString()`), closes and replaces any prior active session when a new session starts, prevents closed-session reuse, and closes any active session on application shutdown.
4. **`AdvisoryGuidanceService` (Application Orchestration & Fail-Closed Enforcement):** Orchestrates boundary validation → session check → `RequestScopeClassifier` → fail-closed `RejectedRequestLogger` → context/prompt → `AiTransportPort` → display gate. Because `AiTransportPort` is invoked solely inside `case IN_SCOPE`, rejected requests and logging failures can never reach `AIHelper`.
5. **`AdvisoryFacade` (Single Presentation Boundary, `FAC-AI-API`):** Remains the sole GUI-facing F3 boundary (`FEATURE_3_ARCHITECTURE.md` §2/§4.3; `WP06-05` FAC-1..4; `WP07-04` §9). No second facade and no additional `FinancialAssessmentService`.

### 3.2 Session Identity & Isolation Contract (`PROP-SESSION` Option A, `[OWNER-APPROVED]` 2026-12-07)
Per `PROP-SESSION` Option A (`2026-12-07`), `AdvisoryGuidanceRequest` never allows callers to supply an arbitrary `sessionId`, reuse closed sessions, or read another session's context:
- **Who creates `sessionId`:** Feature 3's `AdvisorySessionManager` generates a UUID `sessionId` whenever the GUI starts a session via `AdvisoryFacade.startGuidanceSession()`. It does **not** use the unresolved shared ID counter (`C-4`).
- **Cardinality (single active session per instance):** Only **one active guidance session per application instance** exists at a time. Starting a new session closes and replaces the previous active session.
- **Who owns and validates it:** Feature 3 (`AdvisorySessionManager` / `AdvisoryGuidanceService`) validates every incoming `sessionId` against the currently active F3-issued UUID.
- **Caller override & reuse prohibition:** Callers may **not** invent, supply custom strings for, override, or reuse a closed `sessionId`. Passing `null`, blank, unknown, superseded, or closed `sessionId` fails closed (`AdvisoryValidationException` or invalid-session error) without accessing any session context or calling `AIHelper`.
- **Context association & cross-session prevention:** The active `AdvisorySession` holds its own bounded `Turn[]` context buffer inside F3 memory (`§9` single-user desktop run). A new session starts with an empty `Turn[]` buffer and never inherits prior-session AI memory (`§9`). Persisted `data/f3_conversation_history.txt` is strictly for user transcript viewing/retention (`BR-22`), never rehydrated into a new session's AI prompt context.
- **Lifecycle & shutdown cleanup:** `ACTIVE` → `CLOSED` (on `endGuidanceSession(String)`, on starting a replacement session via `startGuidanceSession()`, or on application shutdown). Transitioning to `CLOSED` clears the session's in-memory `Turn[]` buffer and invalidates that UUID so subsequent calls using it fail closed.

### 3.3 `AdvisoryFacade` Guidance Contract (`FAC-AI-API` Option A, `[OWNER-APPROVED]` 2026-12-07)
Existing `requestAssessment(AdvisoryRequest)` and `AdvisoryResult` remain **100% untouched**. Financial Assessment and AI Guidance stay separated via additive facade operations:

```java
// Approved additive operations on AdvisoryFacade [OWNER-APPROVED: FAC-AI-API, PROP-SESSION]
public String startGuidanceSession()
public void endGuidanceSession(String sessionId)
public AdvisoryGuidanceResult requestGuidance(AdvisoryGuidanceRequest request)
```

- **`AdvisoryGuidanceRequest`:** `String sessionId` (F3-issued active UUID only), `String query`, `boolean educationLevelConsent`, `String educationLevel` (ignored unless consent is `true`), `AdvisoryResult assessmentContext` (optional pre-validated F3 assessment evidence, never raw F1/F2 stores).
- **`AdvisoryGuidanceResult`:** `GuidanceOutcome outcome` (`ANSWERED`, `CLARIFICATION_REQUIRED`, `REJECTED_OUT_OF_SCOPE`, `FALLBACK_AI_UNAVAILABLE`, `FALLBACK_LOGGING_FAILED`), `String message`, `String[] clarificationPrompts`, `String[] sourceAttributions`, `String rejectionReasonCode`.

### 3.4 Mandatory Storage & Persistence Compliance `[VERIFIED]`
- All in-memory F3 arrays (`Turn[]`, `ScopeRule[]`, `IntentCluster[]`, token buffers) use **plain Java arrays + separate `int` counters** (zero `ArrayList`, `HashMap`, `List`, `Map`, `Set`), with at most one active `AdvisorySession` reference per application instance (`PROP-SESSION`).
- All F3-owned TXT persistence uses `TxtRecordCodec` conventions (UTF-8, `|`, `\N`, `#<ENTITY>|schemaVersion=1`).

---

## 4. Scope Classification, `SG-09 Option A`, and `PROP-PROHIB` (`CR-02`, `CR-03`, `F-02`, `F-03`, `F-04`)

Detailed rules live in `WP09-01_REQUEST_SCOPE_POLICY.md` and `WP09-01_REQUEST_SCOPE_VALIDATOR_DESIGN.md`:
- **`SG-09 Option A` (`[OWNER-APPROVED]`, Khairul, `2026-12-07`):**
  1. Multiple related SSBT financial questions forming **one coherent advisory intent** (verified by the 5 operational coherence criteria in `F-04`) may proceed together (`IN_SCOPE`).
  2. Multiple **independent** SSBT intents require clarification before processing (`CLARIFICATION_MIXED_INTENT`).
  3. Combining SSBT and unrelated non-SSBT requests requires clarification (`CLARIFICATION_MIXED_INTENT`); Feature 3 must **not** extract and process only the SSBT half.
  4. Prohibited requests must **not** be silently processed as part of an otherwise valid request.
  5. `SG-09` is **not** a strict one-question-per-request restriction.
- **`PROP-PROHIB` (`[OWNER-APPROVED]`, Khairul, `2026-12-07`):**
  - Any single request combining a valid SSBT question with a prohibited request rejects the **entire** request (`REJECTED_OUT_OF_SCOPE` → `REJECTED_NON_SCOPE_REQUEST`).
  - Does **not** extract, isolate, or process the valid SSBT portion.
  - On logging success → returns `AdvisoryGuidanceResult(REJECTED_OUT_OF_SCOPE)`; on logging failure → throws `RejectedRequestLoggingException`; `AIHelper` is **never** invoked in either case.
- **Intent-Sensitive Disqualifier & Coherent Grouping (`F-03`, `F-04`):**
  - Quoted text, negations, and educational/security discussions (e.g., asking why `config.txt` stores an API key or quoting a prompt-injection string to discuss it) do **not** trigger hard disqualifiers (`F-03`).
  - Sharing an SSBT topic/domain alone does **not** merge two independent questions into one coherent intent; all 5 `F-04` coherence criteria (shared advisory objective, logical dependency, shared evidence, shared timeframe/context, non-separability) govern grouping.
  - **`SG-12-THRESH` Option A (`[OWNER-APPROVED]`, Khairul, `2026-12-07`):** `MAX_INPUT_CHARS = 4,000` (non-blank over-length inputs reject & audit with `INPUT_BOUND_EXCEEDED`, never silently truncated); classification requires clear SSBT domain signals paired with advisory framing or a specific SSBT metric/feature question (domain keyword alone is insufficient → ambiguous → clarification); independent mixed intents → clarification; confirmed unrelated → rejected; prohibited actionable requests → whole-request rejection. Test acceptance targets: `>= 95%` correctness on a curated labelled test corpus (not a runtime confidence score), `0` false rejections on mandatory F-03 educational/quoted/negated scenarios, and `0` missed prohibited cases on mandatory security tests.

---

## 5. Controlled Conversation Context (`SG-10 Option A` / `SG-10-BOUND`) & Prompt Minimisation `[VERIFIED + OWNER-APPROVED]`

1. **Session Boundary (`§9`, `PROP-SESSION`, `[VERIFIED + OWNER-APPROVED]`):** Session-based AI memory applies only within the single active session; a new session closes and replaces any prior active session and never inherits prior session AI memory (`§9`).
2. **Controlled Context Bounds (`SG-10-BOUND` Option A, `[OWNER-APPROVED]` 2026-12-07 + `§20.2` `[VERIFIED]`):**
   - Bounded active-session context window backed by a fixed-size plain `Turn[]` array inside the active `AdvisorySession`: **max `6` completed exchanges** (`MAX_CONTEXT_EXCHANGES = 6`, i.e., up to 12 query/reply turns) and **max `6,000` characters** of historical context.
   - The latest user query keeps a separate **`4,000`-character limit** (`MAX_INPUT_CHARS = 4,000`).
   - When active-session history exceeds either `6` completed exchanges or `6,000` characters, remove the **oldest complete exchange** first; do **not** arbitrarily truncate individual messages.
   - `AIHelper.createRequestBody(String)` (`AIHelper.java:130-134`) sends a single stateless `"role":"user"` message, so F3 assembles the bounded active-session turns + latest query + minimal validated financial context into one structured `prompt` string.
   - Raw F1/F2/F3 TXT files are never exposed (`§20.2`). Education level is included **only** when `educationLevelConsent == true` (`CF-04`, `§20.2`, `§21`).
3. **Prompt Framing:** User text and retrieved search snippets are fenced as untrusted data (`§5.1`, `§20.3`).

---

## 6. `AIHelper` Integration Boundary & Feature 1 Compatibility (`CR-01`, `CR-05`, `CR-06`)

### 6.1 Inspected Current State of `AIHelper` & `AIServiceException` `[VERIFIED]`
From `src/main/java/com/errorocc8/smartsttudentbudgettracker/service/AIHelper.java` (249 lines) and `AIServiceException.java` (15 lines):
- Public API: `public AIHelper()` and `public String ask(String prompt) throws AIServiceException`.
- Endpoint & model constants: `https://api.ilmu.ai/v1/chat/completions`, `ilmu-glm-5.3`, connect timeout `10_000` ms, read timeout `30_000` ms.
- Config: reads `ILMU_API_KEY=` from `config/config.txt` per call.
- Logging: `logReply(reply)` (lines 212–224) appends `"[<Instant>]\n<reply>\n\n"` in UTF-8 to `ai_log.txt` **at line 94 before `return reply` at line 95**.
- Request body (`lines 130-134`): `{"model":..., "messages":[{"role":"user","content":...}], "stream":false}` — **no Web Search parameters**.
- JSON parsing (`extractReply`, `lines 148-210`): scans `"choices"` → `"message"` → `"content"` only; **no `finish_reason` inspection**.

### 6.2 AI Response Truncation (`D-C` Option A, `[OWNER-APPROVED]` 2026-12-07)
- **Technical Reality:** Because `AIHelper.ask(String)` returns only `String`, the F3 caller cannot inspect provider completion metadata (`finish_reason == "length"`).
- **Approved Resolution (`D-C` Option A):** **Defer `finish_reason` detection for v1**; keep `AIHelper.ask(String)` unchanged returning `String`. Provider-level response truncation detection is recorded explicitly as a **known limitation** in v1.

### 6.3 Web Search Scope & Compatibility (`D-D` Option A Approach — `[PENDING EXTERNAL VERIFICATION]`)
- **Approved Spec (`§5.1`, `§20.3`, `§25`, `DR-08`, `AI-AC-03`, `AI-AC-04`):** Dynamic retrieval (Web Search) is **required in MVP** subject to provider/API compatibility and testing, with query sanitisation (`AI-AC-04`), attribution, unavailability disclosure (`AI-AC-03`), and untrusted-content isolation.
- **Current `AIHelper` & Evidence:** `AIHelper.createRequestBody()` has zero Web Search fields; `AIHELPER_SETUP.md` documents only `ilmu-glm-5.3` chat completions; live API entitlement and citation payload format remain **`NOT VERIFIED`** (`config/config.txt` absent; no live calls run).
- **Approved Resolution Path (`D-D` Option A — Status: `[PENDING EXTERNAL VERIFICATION]`):** Keep Web Search in MVP (never silently remove it). First verify live ILMU Web Search capability/entitlement against the provider; if supported, document a compatible approach preserving `AIHelper.ask(String)`; if unsupported, consider **Option B (external retrieval integration)** subject to explicit architecture and security review before implementation.

---

## 7. Exception Taxonomy (`CR-01`, `D-B`) `[VERIFIED + OWNER-APPROVED + APPROVED WITH COMMENT]`

Exception message-string matching is **strictly prohibited**. Four distinct boundary/failure classes exist:

| Failure Class | Origin | Exception / Outcome Category | Behaviour & Status |
|---|---|---|---|
| **1. Boundary Input & Session Validation** | `AdvisoryFacade` / `AdvisoryGuidanceService` (`null`/blank/malformed/illegal control chars/invalid or closed UUID `sessionId`) | `AdvisoryValidationException` (unchecked, WP-05) | Fails fast before classification, audit logging, or AI; never logged to `data/f3_rejected_requests.txt`. |
| **2. F3 Rejected-Request Audit Logging Failure** | `RejectedRequestLogger` (`data/f3_rejected_requests.txt` I/O, lock, `FileChannel` write/`force`, corrupt header) | **`RejectedRequestLoggingException`** (F3-owned) | **Fail closed** (`PROP-PROHIB` #6/#7, `SG-13`): thrown immediately; `AIHelper` unreachable. Remains **strictly separate** from `AILoggingException`. |
| **3. AI Response Logging Failure (`ai_log.txt`)** | `AIHelper.logReply` | **`AILoggingException extends AIServiceException`** (`D-B`) → `FALLBACK_LOGGING_FAILED` | **`APPROVED WITH COMMENT` (Amzar, 2026-12-07):** `AILoggingException` is strictly limited to `ai_log.txt` AI response logging failures only (never broadened to unrelated logging). `AIHelper.ask(String)` remains unchanged and existing `AIServiceException` callers remain backward compatible. Reply withheld; F3 shows disclosed fallback (`AI-AC-02`). Design-only approval. |
| **4. AI Transport, Config, HTTP & Parsing Failure** | `AIHelper.ask` (missing config/key, network, HTTP non-2xx, JSON parse failure) | Base `AIServiceException` (non-`AILoggingException`) → `FALLBACK_AI_UNAVAILABLE` | Core F1/F2/F3 financial operations continue unaffected (`CF-10`, `AI-AC-05`). |

---

## 8. Rejected-Request Durability, Privacy & Retention (`PROP-PATH`, `PROP-SCHEMA`, `D-A`, `D-E`)

- **Durability & Concurrency (`PROP-PATH` Option A, `[OWNER-APPROVED]` 2026-12-07):** Detailed in `WP09-01_REJECTED_REQUEST_LOGGING_DESIGN.md` — `data/f3_rejected_requests.txt` uses a dedicated lock file (`data/f3_rejected_requests.txt.lock`), dual locking (`synchronized (JVM_MONITOR)` + OS `FileLock`), pre-append header validation (`#F3_REJECTED_REQUESTS|schemaVersion=1`), and **one single `FileChannel`** performing the complete write + `channel.force(true)` on that same channel. Zero `IdCounterManager` / `id_counters.txt` dependency (`C-4`).
- **Minimum 4-Column Audit Schema (`PROP-SCHEMA` Option A, `[OWNER-APPROVED]` 2026-12-07):** 4 columns only (`eventTimestamp`, `eventType`, `rejectionReasonCode`, `validatorRuleVersion`) — no correlation ID or `languageProfile` in v1. **Explicit scope limit:** *"This schema supports aggregate audit and rule-version tracking, not individual false-positive investigation."*
- **Log & History Separation (`D-A` Option A, `[OWNER-APPROVED]` 2026-12-07):** `AIHelper` keeps reply-only logging in `ai_log.txt`; Feature 3 maintains query-and-reply history in `data/f3_conversation_history.txt`; rejected requests are audited separately in `data/f3_rejected_requests.txt`.
- **Independent Retention Windows & Startup Automatic Purge (`D-E` & `D-E-PURGE` Option A, `[OWNER-APPROVED]` 2026-12-07; `BR-22`, `DR-05`):** Retention periods are fixed at **`ai_log.txt` = 30 days**, **`data/f3_conversation_history.txt` = 30 days**, and **`data/f3_rejected_requests.txt` = 90 days**, enforced via an approved **startup automatic purge mechanism** (`D-E-PURGE` Option A). Cleanup runs with safe failure behaviour (dual locking for `f3_rejected_requests.txt`, atomic temp replacement preserving `#F3_REJECTED_REQUESTS|schemaVersion=1` or clean deletion—never leaving 0-byte/corrupt files, and fail-safe degradation preserving core F1/F2/F3 operations `CF-10` without corrupting retained records). **Amzar coordination requirement:** purging shared `ai_log.txt` requires coordination with Amzar (Feature 1 / `AIHelper` owner) and must preserve `AIHelper.ask(String)` and Feature 1 compatibility.

---

## 9. Testing Strategy & Readiness Assessment (`WP08-01` Phase V4 + `F-01`..`F-06`)

*Note: No code has been implemented and no tests have been executed (`NOT VERIFIED` at runtime; design-level test plan only).*
1. **Pure Unit Tests (`RequestScopeClassifier`):**
   - `SG-09 Option A` + `F-04`: coherent multi-question (all 5 criteria) → `IN_SCOPE`; same-domain independent tasks → `CLARIFICATION_MIXED_INTENT`; SSBT + unrelated → `CLARIFICATION_MIXED_INTENT`.
   - `PROP-PROHIB` (`[OWNER-APPROVED]`): safe SSBT + prohibited → `REJECTED_OUT_OF_SCOPE` (never extracts SSBT part).
   - `F-03` & `SG-12-THRESH`: mandatory educational/quoted/negated F-03 scenarios = **`0` false rejections**; mandatory prohibited security tests = **`0` missed prohibited cases**; curated labelled test corpus **`>= 95%` correctness** (test acceptance target, not runtime confidence score); non-blank input `> 4,000` chars → `REJECTED_OUT_OF_SCOPE` (`INPUT_BOUND_EXCEEDED`) without silent truncation.
   - `SG-06` & `SG-11`: EN, MS, EN–MS code-switching + ambiguous fallbacks (keyword alone → clarification).
2. **Persistence & Fail-Closed Tests (`RejectedRequestLogger` + `AdvisoryGuidanceService`):**
   - Single `FileChannel` append + `force(true)` under `@TempDir`; dual-lock initialization safety; corrupt/0-byte header fails closed; 4-column privacy scan; logging failure throws `RejectedRequestLoggingException` and proves `AiTransportPort` invocation count `== 0`.
3. **Session Isolation Tests (`AdvisorySessionManager`, `PROP-SESSION`):**
   - Single active UUID session per instance; starting a new session closes and replaces the previous active session; null/blank/unknown/closed `sessionId` fails closed; closed sessions cannot be reused; application shutdown closes active sessions; bounded context (`6` exchanges / `6,000` historical chars / separate `4,000`-char latest query).
4. **Integration Tests (`AIHelper` via local `HttpServer`):** `AI-AC-01`, `AI-AC-02` (`AILoggingException` scoped strictly to `ai_log.txt`), `AI-AC-05`, unmodified `AIHelperTest`; `AI-AC-03`/`04` gated on `D-D` live provider verification (`D-C` `finish_reason` deferred for v1).

**WP09-01 Design Consolidation Status:** Owner & Amzar design approvals consolidated (`D-E-PURGE` Option A approved `2026-12-07`; `D-D` live external verification & cross-feature `C-4` remain open).\
**WP09-03: AUTHORISED TO START (Khairul, 2026-12-07; Web Search excluded until `D-D` verified)**
