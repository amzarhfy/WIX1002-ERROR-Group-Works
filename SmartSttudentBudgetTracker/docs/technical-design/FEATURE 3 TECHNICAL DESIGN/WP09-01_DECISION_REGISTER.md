# WP09-01 — AI Integration Decision Register (Owner Approval Consolidation)

**Project:** Smart Student Budget Tracker (SSBT)\
**Feature:** Feature 3 — Financial Advisor\
**Work Package:** WP09-01 (Revised under `WP09-01-R1`, `WP09-02`, and Approval Consolidation)\
**Responsible Owner:** Khairul (Feature 3 Owner)\
**Prepared By:** Gemini (Antigravity, OpenBot `SSBT` agent)\
**Date:** 2026-12-07 (Consolidation: 2026-12-07)\
**Status:** DESIGN CONSOLIDATION COMPLETE (`D-E-PURGE` Option A Approved; `D-D` External Verification & `C-4` Open)\
**Implementation Authorisation:** `WP09-03` AUTHORISED TO START (Khairul, 2026-12-07)

---

## 1. Status Classification Key (`F-02`, `F-05`)

- **`[VERIFIED]`** — Directly observed and confirmed in approved specifications, governance/architecture docs, or Java source/test files.
- **`[OWNER-APPROVED]`** — Explicitly approved by Khairul with approval date (`2026-12-07`) and Option A selection recorded.
- **`APPROVED WITH COMMENT`** — Conditionally approved design decision by **Amzar** (`F1` / `AIHelper` owner) with mandatory design scope limits (`D-B`, `SG-13`), design-only (not implementation authorisation).
- **`[OWNER-STATEMENT]`** — Recorded from Work Order `WP09-01` §3 or `FEATURE_3_FINAL_WORK_SUMMARY_AND_OPENBOT_HANDOVER.md` §5.4–§5.5; not independently verifiable in prior committed repo design docs.
- **`[PENDING EXTERNAL VERIFICATION]`** — Approved architectural approach whose live external provider capability/entitlement has not yet been verified (`D-D`).
- **`[UNRESOLVED-DEPENDENCY]`** — Cross-feature dependency not yet fixed (`C-4` shared ID counter).
- **`NOT VERIFIED`** — Runtime/provider property not verified by execution in this documentation-only task.

---

## 2. Repo-Verified Approved Baseline Decisions (`[VERIFIED]`)

| ID | Decision / Invariant | Status | Authoritative Source |
|---|---|---|---|
| `CF-01` / `BR-01` | Java is authoritative for calculations, validation, insight detection, severity, lifecycle, and execution status. | `[VERIFIED]` | `FEATURE_3_FINANCIAL_ADVISOR.md` §10, §26 |
| `CF-02` / `BR-05` | AI is advisory only; cannot calculate official values, override Java, or mutate financial records. | `[VERIFIED]` | `FEATURE_3_FINANCIAL_ADVISOR.md` §1.2.1, §10, §26 |
| `CF-04` / `BR-20` | Minimum necessary context only; education level used/sent only with explicit user consent. | `[VERIFIED]` | `FEATURE_3_FINANCIAL_ADVISOR.md` §10, §20.2, §21, §26 |
| `CF-10` / `AI-AC-05` | AI failure or unavailability must not disable core Feature 1/2/3 financial operations. | `[VERIFIED]` | `FEATURE_3_FINANCIAL_ADVISOR.md` §10, §20.5, §28 |
| `BR-21` / `§20.4` | Log-before-display: AI reply validated and written to `ai_log.txt` before display; log failure blocks display (`AI-AC-01`, `AI-AC-02`). | `[VERIFIED]` | `FEATURE_3_FINANCIAL_ADVISOR.md` §20.4, §26, §28; `AIHelper.java:94-95,212-224` |
| `BR-22` / `DR-05` | Conversation History and AI Log have separate retention and deletion controls. | `[VERIFIED]` | `FEATURE_3_FINANCIAL_ADVISOR.md` §9, §11, §26 |
| `DR-08` / `§20.3` | Web Search is required in MVP (subject to provider/API compatibility and testing), with query sanitisation (`AI-AC-04`), attribution, unavailability disclosure (`AI-AC-03`), and untrusted-content isolation. | `[VERIFIED]` | `FEATURE_3_FINANCIAL_ADVISOR.md` §5.1, §11, §20.3, §25 |
| `AIHelper` Contract | Central `AIHelper.ask(String)` via `HttpURLConnection`, String JSON parsing (no JSON library), `config/config.txt` (`ILMU_API_KEY`), `AIServiceException`. | `[VERIFIED]` | `WIX1002_PROJECT_GUIDELINES.md` §5; `AIHelper.java`; `AIHELPER_SETUP.md` |
| `FAC-1..4` / `D-4` | `AdvisoryFacade` is the single presentation boundary; existing `requestAssessment(AdvisoryRequest)` and `AdvisoryResult` preserved; no second facade or extra `FinancialAssessmentService`. | `[VERIFIED]` | `WP06-05_TP-01`; `WP07-04` §9; `AdvisoryFacade.java` |
| `WIX1002 §4.2` | Plain Java arrays + separate counters for F3 production storage; zero Java Collections Framework storage. | `[VERIFIED]` | `WIX1002_PROJECT_GUIDELINES.md` §4.2; `README.md` §5.3 |
| `C-4` | Shared `id_counters.txt` policy unresolved (`IdCounterManager` vs `IdCounterRepository` header mismatch); no shared counter allocation permitted. | `[VERIFIED]` | `WP08-01_EXTERNAL_DEPENDENCY_AND_RISK_REGISTER.md` Rev 1.2 |

---

## 3. Owner-Approved & Owner-Stated Decisions (`[OWNER-APPROVED]` / `[OWNER-STATEMENT]`)

| ID | Decision Title | Status & Provenance | Recorded Rule & Exact Scope | Source |
|---|---|---|---|---|
| `SG-09 Option A` | Coherent Multi-Question & Mixed-Intent Handling | **`[OWNER-APPROVED]` (Khairul, 2026-12-07)** | (1) Multiple related SSBT financial questions forming **one coherent advisory intent** (per `F-04` criteria) may proceed together; (2) multiple independent SSBT intents require clarification before processing; (3) SSBT + unrelated requests require clarification (do not extract/process only SSBT part); (4) prohibited requests must not be silently processed as part of an otherwise valid request; (5) `SG-09` is **not** a strict one-question-per-request restriction. | Work Order `WP09-01-R1` §2 |
| `PROP-PROHIB` | Mixed Safe + Prohibited Request Rejection | **`[OWNER-APPROVED]` (Khairul, 2026-12-07)** | Supplements `SG-09 Option A`: (1) single request combining valid SSBT question + prohibited request rejects the **entire** request; (2) do not extract/isolate/process the valid SSBT half; (3) outcome = `REJECTED_OUT_OF_SCOPE`; (4) audit event = `REJECTED_NON_SCOPE_REQUEST`; (5) on logging success, return rejection result; (6) on logging failure, throw `RejectedRequestLoggingException`; (7) `AIHelper` is never invoked (including when logging fails). | Work Order `WP09-02` §2 |
| `WO-01` | Free-Form Questions Permitted | `[OWNER-STATEMENT]` | Free-form natural-language questions are permitted in the AI Advisor interface. | Work Order `WP09-01` §3 |
| `WO-02` | F3 Scope Validation Ownership & SSBT Gate | `[OWNER-STATEMENT]` | Feature 3 owns Java-based request scope validation; `AIHelper` must not classify requests; only SSBT-related requests may reach external AI; non-scope requests rejected before external AI. | Work Order `WP09-01` §3 |
| `WO-03` | Rejected Event Identifier | `[OWNER-STATEMENT]` | Rejected non-scope requests use the dedicated `REJECTED_NON_SCOPE_REQUEST` event. | Work Order `WP09-01` §3 |
| `WO-04` | Amzar Conditional `AIHelper` Permission | `[OWNER-STATEMENT]` | Amzar approved proposed shared `AIHelper` changes **WITH COMMENT** (conditional permission, **not** approval of a specific mechanism or implementation authorisation). Must preserve `AIHelper.ask(String)`, centralised access, externalised credentials, `AIServiceException`, Feature 1 backward compatibility, and SG-13's conditions. | Work Order `WP09-01` §3; Handover §5.5 |
| `SG-06` | Hybrid Deterministic Classification with Clarification Fallback | `[OWNER-STATEMENT]` | Deterministic Java rules classify requests first; ambiguous requests fall back to clarification rather than AI guessing. *(Recovered verbatim from Handover §5.4; `SG-07`/`SG-08` absent from repo and not invented.)* | Handover §5.4; Work Order `WP09-01` §3 |
| `SG-10 Option A` | Controlled Conversation Context | `[OWNER-STATEMENT]` | Conversation context passed into AI interactions is bounded and controlled within the active session (aligned with spec §9 and §20.2). | Work Order `WP09-01` §3; Handover §5.4 |
| `SG-11` | Bilingual & Code-Switching Support with Bounded Input Tolerance | `[OWNER-STATEMENT]` | Request layer handles English, Bahasa Melayu, and EN–MS code-switching within bounded input tolerance. | Work Order `WP09-01` §3; Handover §5.4 |
| `SG-12` | Classification Acceptance Criteria | `[OWNER-STATEMENT]` + **`[OWNER-APPROVED]` (`SG-12-THRESH`)** | Qualitative acceptance criteria paired with approved numerical thresholds (`SG-12-THRESH` Option A, 2026-12-07). | Work Order `WP09-01` §3; Consolidation |
| `SG-13` | Rejected Request Logging — `APPROVED WITH COMMENT` | `[OWNER-STATEMENT]` (with Amzar conditions) | Dedicated rejected-request path; minimum audit info only; no full question or unnecessary personal/financial data; separate exception categories for AI service vs logging failures; rejected requests never proceed to external AI if logging fails; preserve `AIHelper.ask(String)` & F1 compatibility. | Work Order `WP09-01` §3; Handover §5.4 |
| `PROP-ARCH` | 5-Component Architecture Separation (`CR-07`, `F-06`) | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | 5-component separation: `RequestScopeClassifier` (pure), `RejectedRequestLogger`, `AdvisorySessionManager`, `AdvisoryGuidanceService` (fail-closed orchestration), `AdvisoryFacade` (single boundary). | Consolidation Work Order |
| `FAC-AI-API` | Additive `AdvisoryFacade` Guidance Contract (`CR-12`, `F-06`) | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | Add `startGuidanceSession()`, `endGuidanceSession(String)`, `requestGuidance(AdvisoryGuidanceRequest) : AdvisoryGuidanceResult` to `AdvisoryFacade`; preserve existing `requestAssessment(AdvisoryRequest)` and `AdvisoryResult`. | Consolidation Work Order |
| `PROP-SESSION` | Single Active Session & UUID Identity (`F-06`) | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | UUID `sessionId` values; **one active guidance session per application instance**; session context isolated per session; starting a new session closes and replaces the previous active session; closed sessions cannot be reused; application shutdown closes active sessions; do not use shared ID counter (`C-4`). | Consolidation Work Order |
| `PROP-BOUND` | Input Boundary vs Policy Rejection (`CR-08`) | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | `null`, blank, malformed, or invalid control characters throw `AdvisoryValidationException` (unlogged); non-blank input `> MAX_INPUT_CHARS` (4,000 chars) is rejected and audited with `INPUT_BOUND_EXCEEDED`; do not silently truncate input. | Consolidation Work Order |
| `SG-12-THRESH` | Scope Classification Bounds & Acceptance Targets | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | `MAX_INPUT_CHARS = 4,000`; classification considers clear SSBT domain signals paired with advisory framing or a specific SSBT metric/feature question; domain keyword alone insufficient; ambiguous → clarification; independent mixed intents → clarification; confirmed unrelated → rejected; prohibited actionable requests → whole-request rejection; curated labelled test corpus `>= 95%` correctness (test acceptance target, not runtime confidence score); mandatory F-03 educational/quoted/negated scenarios = `0` false rejections; mandatory prohibited security tests = `0` missed prohibited cases. | Consolidation Work Order |
| `SG-10-BOUND` | Active-Session Context Window Bounds | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | Max `6` completed exchanges (`MAX_CONTEXT_TURNS = 6` exchanges / 12 turns); max `6,000` chars historical context; latest user query has separate `4,000`-char limit; remove oldest complete exchange first when limits exceeded; do not arbitrarily truncate individual messages; active-session context only. | Consolidation Work Order |
| `PROP-PATH` | Audit Log Runtime Path & File Durability (`CR-04`, `F-01`) | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | Concrete path `data/f3_rejected_requests.txt` with dedicated lock file `data/f3_rejected_requests.txt.lock`, `#F3_REJECTED_REQUESTS\|schemaVersion=1`, dual locking, pre-append header validation, and single-`FileChannel` complete write + `force(true)`. | Consolidation Work Order |
| `PROP-SCHEMA` | Minimal 4-Column Rejected-Request Audit Schema (`CR-09`, `CR-11`) | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | 4 columns only: `eventTimestamp \| eventType \| rejectionReasonCode \| validatorRuleVersion`; no correlation ID or `languageProfile` in v1. **Explicit scope:** *"This schema supports aggregate audit and rule-version tracking, not individual false-positive investigation."* | Consolidation Work Order |
| `D-A` | Reply-Only `ai_log.txt` & F3 History Separation | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | `AIHelper` keeps reply-only logging in `ai_log.txt`; F3 maintains query-and-reply history in `data/f3_conversation_history.txt`; rejected requests logged separately in `data/f3_rejected_requests.txt`. | Consolidation Work Order |
| `D-E` | Log & History Retention Windows (`CR-10`) | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | Independent retention periods: AI log (`ai_log.txt`) = `30 days`; conversation history (`data/f3_conversation_history.txt`) = `30 days`; rejected-request audit log (`data/f3_rejected_requests.txt`) = `90 days`. Enforced via `D-E-PURGE` Option A. | Consolidation Work Order |
| `D-E-PURGE` | Startup Automatic Purge Mechanism & Safe Cleanup | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | **Startup automatic purge** enforcing the independent `30 / 30 / 90` day windows with safe cleanup failure behaviour (dual-locked header-safe cleanup; atomic temp-file swap or clean delete without leaving 0-byte/corrupt files; cleanup failures fail safe without disrupting core F1/F2/F3 financial operations `CF-10` or silently dropping current retained entries). Any cleanup affecting shared `ai_log.txt` requires **Amzar coordination** and preserves `AIHelper.ask(String)` & F1 compatibility. | Work Order `WP09-03` §3 |
| `D-B` | Separated AI Response Logging Exception (`CR-01`) | **`APPROVED WITH COMMENT` (Amzar, 2026-12-07)** | Add `AILoggingException extends AIServiceException`; limit `AILoggingException` **strictly to AI response logging failures (`ai_log.txt`)** — do not broaden to unrelated logging (`RejectedRequestLoggingException` stays separate); keep `AIHelper.ask(String)` unchanged; preserve backward compatibility for existing `AIServiceException` callers; design-only approval (implementation follows agreed process). | Consolidation Work Order |
| `D-C` | Provider-Level Truncation (`finish_reason`) Handling (`CR-05`) | **`[OWNER-APPROVED]` — Option A (Khairul, 2026-12-07)** | Defer `finish_reason` detection for v1; keep `AIHelper.ask(String)` returning `String`; record provider-response truncation detection as a known limitation. | Consolidation Work Order |

---

## 4. Remaining Open Dependencies & Implementation Details (`[PENDING EXTERNAL VERIFICATION]` / `[OPEN]`) (`F-05`)

Every remaining external verification item, unresolved cross-feature dependency, and unspecified implementation detail has one unique identifier, explicit status, and owner — **zero** item is silently assumed or prematurely closed:

| ID | Item Description | Status | Owner / Authority |
|---|---|---|---|
| `D-D` | Web Search (`DR-08`, `§5.1`, `AI-AC-03/04`): `[OWNER-APPROVED]` approach is Option A — verify live ILMU Web Search API/entitlement capability first; if supported, document compatible approach; if unsupported, consider Option B (external retrieval fallback) subject to architecture and security review. Do **not** silently remove Web Search from MVP. | **`[PENDING EXTERNAL VERIFICATION]`** (Approach approved; live capability still unverified) | **Khairul** + **Amzar** (F1 / `AIHelper` owner) |
| `WP09-03` | Implementation stage authorisation (`WP09-03` work order scope: F3 classifier, logger, session manager, service, facade, `AILoggingException`, startup purge; excludes Web Search until `D-D` verified). | **`[AUTHORISED TO START]` (Khairul, 2026-12-07)** | **Khairul** |

---

**WP09-01 Consolidation: COMPLETE (`D-E-PURGE` Option A Approved; `D-D` External Verification & `C-4` Open)**\
**WP09-03: AUTHORISED TO START (Khairul, 2026-12-07; Web Search excluded until `D-D` verified)**
