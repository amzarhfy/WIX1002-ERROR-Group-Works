# TEMP_AI_INTEGRATION_F3_READINESS_REPORT.md

**Project:** Smart Student Budget Tracker — AI Service Integration ↔ Feature 3 (Financial Advisor)
**Task:** Read-only source-level investigation (no implementation authorised)
**Date:** 2026-12-07
**Status marker at end of report:** INVESTIGATION COMPLETE — IMPLEMENTATION NOT AUTHORISED

**Evidence classes:** **OBSERVED** = directly supported by cited source lines; **INFERENCE** = interpretation; **RISK** = potential consequence; **RECOMMENDATION** = proposed action. No tests were executed; no Git commands were run; no file other than this report was created or modified.

---

## 1. Executive Summary

`AIHelper` is a small, self-contained, spec-conformant HTTP client (`service/AIHelper.java`, 249 lines) with a solid log-before-return contract and good failure hygiene. It implements the shared-component contract (`String ask(String)`, externalised credentials, `AIServiceException`, no JSON library, no financial mutation) exactly as Feature 3's specification §20.1 requires, and its five existing tests map directly onto the implementation with a real in-process HTTP server.

**The Feature 3 integration surface, however, does not exist.** Every F3-side responsibility — minimum-context selection, consent, sanitisation, prompt construction, orchestration, response validation, display-gating, fallbacks — is absent (only an advisor `package-info.java` doc-comment references AIHelper, and no advisor class calls it). **All nine C-area responsibilities are NOT IMPLEMENTED on the F3 side.** The logging contract satisfies log-before-**return** and therefore supports log-before-**display** provided F3 callers do not display before `ask()` returns — a caller discipline, not an enforced mechanism.

**Readiness verdict: AIHelper itself is READY (no changes strictly required for F1 compatibility); F3 integration is NOT READY (0 of 9 responsibilities implemented).** Minimum-change path: build the F3-side integration layer without touching `AIHelper` (zero regression risk to F1); one small optional F1-side change (metadata in the log record) is deferred unless the owner wants it.

---

## 2. Investigation Scope and Evidence Sources

| Evidence source | Path | Status |
|---|---|---|
| AIHelper implementation | `src/main/java/com/errorocc8/smartsttudentbudgettracker/service/AIHelper.java` (249 lines) | Fully read |
| Exception type | `src/main/java/com/errorocc8/smartsttudentbudgettracker/service/AIServiceException.java` (15 lines) | Fully read |
| Test source | `src/test/java/com/errorocc8/smartsttudentbudgettracker/service/AIHelperTest.java` (126 lines, 5 `@Test` methods) | Fully read, NOT executed |
| Setup documentation | `docs/technical-design/AIHELPER_SETUP.md` | Read |
| Credential template | `config/config.txt.example` (`ILMU_API_KEY=replace-with-your-ilmu-api-key`) | Read |
| Caller survey | `grep -rln AIHelper` over `src/main/java` and `src/test/java` | Executed (read-only) |
| F3 advisor tree | `src/main/java/com/errorocc8/smartsttudentbudgettracker/advisor/**` (50 classes) | Surveyed for AI references |

**Evidence limitation:** `config/config.txt` (real credentials) does not exist in this working tree — only the `.example` template. Its runtime parsing behaviour could therefore not be exercised (and was not to be exercised under this task's restrictions); findings on it are code-read observations of `loadApiKey()`.

---

## 3. Existing AI Architecture

- **Observed:** `AIHelper` (public, `service` package) is the single AI access point; `ask(String)` is the only public method besides the no-arg constructor; a package-private 6-arg constructor exists **for tests only** (endpoint/model/config/log/timeouts injected). Callers: **none in production** — grep finds `AIHelper` referenced only by `advisor/package-info.java` (doc comment) and its own test.
- **Observed:** stack = `java.net.HttpURLConnection` (line 67), String-built JSON (lines 130–134, 226–248), String-parsed response (148–210), file-append log (212–224). No external JSON library — compliant with spec §20.1.
- **Observed:** `AIHelper` performs no financial calculation and holds no financial state (class javadoc line 18; no such code exists).
- **Inference:** the component is deliberately F3-agnostic; all feature-specific AI behaviour (context, consent, prompts) is the caller's job by design — which is why the entire F3 integration surface is still to be built.

---

## 4. AIHelper Method-Level Findings

### 4.1 `public String ask(String prompt) throws AIServiceException` (lines 59–105)

| Aspect | Finding | Class |
|---|---|---|
| Null/blank guard | Rejects `null`/`isBlank()` prompt with `AIServiceException("An AI prompt is required.")` **before** any I/O | OBSERVED (60–62) |
| API key | Loaded per call via `loadApiKey()` (64) — re-read from disk each invocation | OBSERVED |
| Connection | `POST`, `setConnectTimeout(10_000)`, `setReadTimeout(30_000)`, `setDoOutput(true)`, `setUseCaches(false)`; `Authorization: Bearer <key>`, `Content-Type: application/json; charset=UTF-8`, `Accept: application/json` (67–75) | OBSERVED |
| Body | `setFixedLengthStreamingMode(length)` then stream-write (77–81) | OBSERVED |
| Status check | Non-2xx → `AIServiceException("...HTTP status " + status + ".")` (83–86) | OBSERVED |
| Response read | Full-body read into a String (88–91, 136–146) | OBSERVED |
| Reply extraction | `extractReply` (93, 148–210): locates `"choices"` → `"message"` → `"content"` by `indexOf` scanning, then a hand-written JSON-string scanner handling all standard escapes incl. `\uXXXX`; rejects missing content, malformed JSON, non-string reply, empty reply, invalid/unterminated escapes — each with a distinct `AIServiceException` message | OBSERVED |
| Logging | `logReply(reply)` at line 94, **before** `return reply` at line 95 | OBSERVED |
| Exception policy | `AIServiceException` rethrown as-is; `IOException | RuntimeException` wrapped in `AIServiceException("The AI service is unavailable or returned an invalid response.", cause)` (96–99); `finally { connection.disconnect(); }` (100–104) | OBSERVED |

**Inference:** the blanket `RuntimeException` wrap means a programming error inside `ask` (e.g. NPE) surfaces as `AIServiceException` — good for the spec's "AI failure must not break core features" (AI-AC-05), but it also masks internal bugs as service failures.
**Risk:** low for F3; worth noting during any future F1-side revision.

### 4.2 `private String loadApiKey()` (107–128)

- **OBSERVED:** config file must be a regular file (`Files.isRegularFile`), else "configuration is missing" (108–110). Parses `ILMU_API_KEY=` lines (trim → filter → first non-empty); missing key → "ILMU_API_KEY is missing from config/config.txt." (111–124). `IOException` → wrapped (125–127).
- **OBSERVED:** only the API key is configurable from the file — endpoint and model are compile-time constants (22–23). The spec's config surface is satisfied for credentials; endpoint/model override requires the test constructor.

### 4.3 `private String createRequestBody(String prompt)` (130–134)

- **OBSERVED:** minimal chat-completions payload — `model`, single `user` message, `stream:false`. **No system message, no temperature, no history, no Web Search fields.**
- **Inference:** single-turn, stateless design; conversation memory (spec §9 AM) must be assembled by the caller into the prompt string. Adequate as a transport; no change needed for that transport role.

### 4.4 `private String extractReply(String json)` (148–210)

- **OBSERVED:** takes the **first** content string; no `finish_reason` check, no multi-choice handling, no truncation detection.
- **Risk (INFERENCE):** a truncated or `length`-finish response is silently accepted. For F3's "validate AI output before display" (spec §16.2 step 8), caller-side validation must be robust; a future `finish_reason` check would be a justified (small) F1-side change — deferred to §11.

### 4.5 `private void logReply(String reply)` (212–224)

- **OBSERVED:** record format = `"[<Instant.now()>]\n" + reply + "\n\n"`, UTF-8, parent dirs created, options `CREATE, WRITE, APPEND` (atomicity: none — plain append).
- **OBSERVED:** log failure → `AIServiceException("The AI reply could not be saved, so it cannot be displayed.")` — the reply is **never returned** when logging fails.

---

## 5. AIServiceException Findings

- **OBSERVED** (`AIServiceException.java`): checked exception, two constructors `(String)` and `(String, Throwable)`; no severity/category field; no error codes.
- **OBSERVED** distinct failure categories by message string (all in `AIHelper`): blank prompt; config file missing; key missing; config read failure; HTTP status; unavailable/invalid response (wrapper); response missing reply; malformed; non-text reply; empty reply; invalid/Unicode escape; unterminated reply; **logging failure ("...cannot be displayed")**.
- **Inference:** categories are distinguishable only by message text — sufficient for F3's disclosed-fallback UX (F3 can show the message), but **programmatic** distinction (e.g. "logging failed" vs "service down") requires string matching.
- **Recommendation (deferred, optional):** if F3 later needs to branch differently for log-failure vs service-failure (e.g. spec §20.5 mapping), add a lightweight category enum or dedicated subclass — a compatible change (existing constructors untouched, `instanceof`/category checks additive). Not required for the minimum F3 integration.

---

## 6. AI Logging Contract Assessment

| Question | Finding |
|---|---|
| Method & sequence | `logReply(reply)` invoked at `AIHelper.java:94`, immediately after successful `extractReply` and before `return reply` (95) — OBSERVED |
| Before or after return | **Before** `ask()` returns — guaranteed by control flow; `ask`'s javadoc states it ("returns the reply only after the reply is logged") — OBSERVED |
| What is logged | Timestamp (`Instant.now()`) + the reply text only. **Not logged:** the prompt, the model, the caller/feature, the session, or any correlation id — OBSERVED (212–224) |
| Destination & format | `ai_log.txt` at project root (`DEFAULT_LOG_PATH`, line 27), UTF-8, append, one `[timestamp]\n reply\n\n` block per call — OBSERVED |
| Log-write failure | Throws `AIServiceException("...cannot be displayed")`; reply withheld — OBSERVED (221–223); test `withholdsReplyWhenLoggingFails` (AIHelperTest:92–101) exercises exactly this |
| Satisfies log-before-display? | **Yes, conditionally** — the helper enforces log-before-**return**; "display" is a caller act. If the F3 caller displays only what `ask()` returns (which it can only obtain after the log write), log-before-display is satisfied **provided F3 never caches/echoes prompts-to-display ahead of the call and never displays raw prompt content independently**. The mechanism is helper-enforced; the display discipline is caller-enforced — INFERENCE + RISK (R-1, §9) |

**Corresponding F3 requirements:** spec §20.4 five-step order (receive → validate → append to ai_log.txt → confirm write → display) — steps 1–2 and 3–4 are inside the helper (validation = reply extraction; append + confirm = successful `writeString` return); **step 5 (display) and the F3-side logging of context are caller responsibilities — not yet implemented** (§8).
**Gap noted:** the log does not record the prompt; spec §9 (AM) requires `ai_log.txt` with minimal Web Search evidence and a log distinct from Conversation History (BR-22). Whether prompt-side logging belongs in the helper or the F3 layer is an owner decision (§13) — the minimum-change path records F3-side context in F3's own persistence, leaving `AIHelper` untouched.

---

## 7. Existing Test Coverage Assessment (source-read; NOT executed)

| Test (AIHelperTest) | What it verifies | Maps to implementation |
|---|---|---|
| `sendsPromptAndLogsReplyBeforeReturningIt` (59–69) | Reply returned verbatim incl. newline escape; `Bearer test-secret` header; model name in body; prompt in body; reply present in log file | ask() full happy path; auth header; body builder; extractReply escape handling; logReply append |
| `escapesQuotesAndNewlinesInPrompt` (72–78) | Prompt JSON escaping (`\"`, `\n`) | `escapeJson` (226–248) |
| `failsClearlyWhenConfigIsMissing` (81–89) | Missing config → clear message; **no log file created** | `loadApiKey` early exit before any logging |
| `withholdsReplyWhenLoggingFails` (92–101) | Log path inside a file (not dir) → `AIServiceException` "cannot be displayed"; reply withheld | `logReply` failure path — the AI-AC-02 mechanism |
| `rejectsMalformedResponseWithoutWritingALog` (104–111) | `{"choices":[]}` → exception; **no log written** | `extractReply` rejection before `logReply` |

**Observed strengths:** the tests use a real in-process `HttpServer` (not a mock framework) and exercise auth, body, escaping, config, logging-failure and malformed-response paths — high-fidelity coverage of what exists.
**Missing coverage (each OBSERVED as untested in source):**
1. Blank/null prompt rejection (line 60–62) — untested.
2. Non-2xx HTTP status path (84–86) — untested.
3. Connection-refused / timeout path (the wrapper catch, 98–99) — untested (timeouts are injected but never exercised).
4. Escape-decoding variants in `extractReply` (`\uXXXX`, invalid escapes, unterminated string, non-text content, empty reply) — only the success escape and the missing-content case are tested.
5. Multi-choice / `finish_reason` behaviour — no test (and no implementation).
6. Config file present but key line absent (121–123) — untested.
7. Log append mode across multiple calls (second call appends, not overwrites) — untested.

**No claim is made that any test passes** — tests were not executed (restriction §6).

---

## 8. Feature 3 Integration Readiness Matrix (C-area responsibilities)

| # | Responsibility (spec source) | Status | Evidence | Gap / requirement |
|---|---|---|---|---|
| 1 | Minimum-context selection (spec §20.2) | **NOT IMPLEMENTED** | No advisor class constructs any prompt; no advisor reference to AIHelper except a doc comment (`advisor/package-info.java:35`) | F3 must select only the minimum evidence/context per request; no unrestricted persistence access |
| 2 | Consent verification incl. education level (§20.2, §21, CF-04) | **NOT IMPLEMENTED** | No consent storage, check, or gate anywhere in advisor or service | Required before any AI interaction; owner data (spec §21) |
| 3 | Personal/financial data minimisation | **PARTIALLY supported by infrastructure, NOT implemented as a behaviour** | Helper sends exactly the caller's prompt (OBSERVED); `AIHELPER_SETUP.md` instructs callers to include minimum info; no F3-side minimisation code | F3 must build prompts from minimum fields; helper transmits verbatim |
| 4 | Web Search query sanitisation (§20.3, AI-AC-04) | **NOT IMPLEMENTED** | No sanitisation routine anywhere in source | Required for any Web Search feature (AI-AC-03/04) |
| 5 | Prompt construction | **NOT IMPLEMENTED** (transport exists: helper's single-turn `user` message, OBSERVED) | Body builder takes one string | F3 must own prompt content, including optional conversation memory (§9) |
| 6 | AI request orchestration (§16.1) | **NOT IMPLEMENTED** | No advisor orchestration of `ask()`; no retry/fallback orchestration | F3 calls `ask()` once per advisory need; failures must not block core features (AI-AC-05) |
| 7 | Response validation (§16.2 step 8, §16.3) | **NOT IMPLEMENTED** (helper validates JSON shape only — OBSERVED 148–210) | No F3-side validation of reply content; helper accepts any non-empty text | F3 must validate/sanitise reply before display; AI output never authoritative (CF-02/BR-05) |
| 8 | Logging before display (§20.4, AI-AC-01/02) | **IMPLEMENTED at helper level** (log-before-return, OBSERVED 94–95, 221–223; tested 59–69, 92–101); **caller discipline NOT yet implemented** | See §6 | F3 must display only post-`ask()` replies; F3-side log content requirements (prompt/feature context) undecided (§13) |
| 9 | Fallback handling when AI or logging fails (§20.5, AI-AC-02/05) | **PARTIALLY: exception contract exists; F3 fallback absent** | `AIServiceException` raised for all failure categories (§5); no F3 catch/fallback code exists | F3 must catch `AIServiceException` and show disclosed fallbacks; core features must continue (AI-AC-05) |

**Score: 0 fully implemented, 2 partial (3, 9-infrastructure, 8-helper-level), 6 absent** — all at the F3 layer. No F1/F2 code changes are implicated.

---

## 9. Compatibility and Regression Risks

| ID | Risk | Class | Mitigation |
|---|---|---|---|
| R-1 | Log-before-display is caller discipline: a future F3 caller that renders AI-derived content obtained outside `ask()` (e.g. from conversation history) could bypass the guarantee | RISK (INFERENCE from §6) | F3 integration layer must route **all** AI display through `ask()` returns; verify in F3 tests |
| R-2 | `AIHelper` is stateless w.r.t. callers — concurrent `ask()` calls append to one log file concurrently (`Files.writeString` APPEND, no lock) | RISK (OBSERVED no synchronisation) | Interleaved entries possible under concurrency; F3 (single-user GUI) unlikely to hit it; note in F3 design |
| R-3 | Log file grows unboundedly at project root; contains financial info (setup doc warns, `.gitignore` per doc) | RISK (OBSERVED append-only, no rotation) | Owner decision on retention (spec §21); not an integration blocker |
| R-4 | Changing `AIHelper` could regress F1's contract (the shared component) | RISK (mitigated by design) | Minimum-change path touches `AIHelper` **zero times** (§11) — no regression surface |
| R-5 | Blanket `RuntimeException` wrap (98–99) may mask F3-side caller bugs as "service unavailable" | RISK (INFERENCE) | Accept for now; document in F3 fallback design |
| R-6 | API key in memory per call; key material never logged (only replies are) | OK (OBSERVED) | None needed |

**Existing contracts preserved (work order F mandate — verified against source):** centralised access via `AIHelper` (sole AI class), `public String ask(String)` (only public method), externalised credentials (`config/config.txt`, template provided, real file absent from tree), `AIServiceException` (checked, 2 ctors). **All four are intact and untouched by the minimum-change path.**

---

## 10. Identified Gaps and Blockers

**Blockers for F3 AI verification (in order):**
1. **B-1 — No F3 integration layer** (matrix items 1,2,4,5,6,7,8-caller,9): consent gate, context selection, sanitisation, prompt construction, orchestration, validation, display gating, disclosed fallbacks. All unimplemented.
2. **B-2 — AM/FG functional scope:** conversation/advisory history, session memory, feedback adaptation (spec §9, §5) — prerequisite packages per the WP08-01 plan (Phase V3/V4).
3. **B-3 — Web Search capability:** `AIHelper` has no Web Search mechanism (OBSERVED — no search fields in request); AI-AC-03/04 verification is impossible until an owner-approved design adds it (helper change or external service — owner decision).
4. **B-4 — Finish-reason blindness** (minor): truncated replies accepted (§4.4) — caller-side validation mitigates; optional helper change.

**Non-blockers:** log format enrichment (owner decision), exception categorisation (optional), log rotation (owner decision).

---

## 11. Minimum-Change Recommendations

**Principle: build the F3 integration layer; leave `AIHelper` untouched.** This achieves the full minimum scope with **zero changes** to shared-component source and therefore **zero F1 regression risk**.

1. **F3-owned AI integration layer** (e.g. `advisor/application/` advisory-AI service — naming/package per an authorised design TP): consent check → context selection (minimum evidence from `AdvisoryResult`/supplemental — already available) → data minimisation → (if Web Search: sanitised query) → prompt construction → `ask()` → reply validation (Java-side, per §16.3) → display (only post-log replies) → disclosed fallback on `AIServiceException` (AI-AC-02/05).
2. **F3-side persistence:** any prompt/context logging F3 needs lives in F3-owned storage (existing TXT conventions), keeping `AIHelper`'s log contract untouched.
3. **No changes now to:** `AIHelper.java`, `AIServiceException.java`, `AIHelperTest.java`. Preserve the package-private test constructor (test-only surface, OBSERVED).
4. **Deferred optional helper changes (each requires F1-owner approval and its own work package):** (a) `finish_reason` awareness in `extractReply` (B-4); (b) optional caller/model metadata in log records (if the owner wants richer audit trails); (c) exception category enum (if F3 needs programmatic failure branching). All are additive and backward-compatible; none is required for the minimum integration.
5. **Web Search (B-3):** separate owner-approved design before any implementation; sanitisation (matrix item 4) belongs to that design.

---

## 12. Proposed Implementation Sequence (PROPOSED — requires owner authorisation)

1. **TP: F3 AI integration design** — consent model, context selection rules, prompt templates, validation rules, fallback UX, log-content decision (F3-side vs helper-side), Web Search scope decision.
2. **Implementation package 1:** consent + context selection + prompt construction + orchestration + validation + display gating + fallbacks (helper untouched) + unit tests with a stubbed `ask` seam (F3 owns the seam; no helper changes).
3. **Implementation package 2 (AM):** conversation/advisory history, session memory, feedback adaptation, retention.
4. **Optional helper revision package (only if the owner approves §11.4):** finish-reason/log-metadata/exception-category changes, F1-owner reviewed, full `AIHelperTest` suite re-run.
5. **Web Search package** (if approved): sanitisation + AI-AC-03/04 implementation and tests.
6. **Verification:** fold into WP08-01 plan Phase V4 (AI-AC-01..05, INT rules) — AI-AC-01..05 remain **unverified** until then.

## 13. Outstanding Technical Decisions (owner)

| # | Decision |
|---|---|
| D-A | Log content: does `ai_log.txt` need prompt/context metadata (helper change), or is reply-only logging plus F3-side history sufficient? (BR-22, §21 retention rules interact) |
| D-B | Exception categorisation: message-string matching vs additive category enum in `AIServiceException` |
| D-C | `finish_reason` handling: caller-side only, or helper change (F1-owner approval needed) |
| D-D | Web Search: in scope for F3 completion at all? If yes, mechanism and sanitisation design (AI-AC-03/04 currently unverifiable) |
| D-E | Log retention/rotation policy (spec §21) |

## 14. Overall Readiness Assessment

- **AIHelper (shared component): READY.** Spec §20.1-conformant transport, robust failure hygiene, working log-before-return contract, high-fidelity test suite (unexecuted under this task). No change required for the minimum F3 integration.
- **AI logging contract: COMPATIBLE** with Feature 3's log-before-display requirement via the log-before-return guarantee plus a mandatory F3 caller discipline (R-1) — explicitly assessed per the work order.
- **F3 integration readiness: NOT READY** — 0 of 9 responsibilities implemented; every AI-AC criterion unverifiable today; this is consistent with (and now source-confirmed rather than inferred from) the WP08-01 audit's finding.
- **F1 compatibility: NO RISK under the minimum-change path** (zero shared-source changes); conditional F1-owner permission for future helper rewriting is noted and NOT exercised.

**Status: INVESTIGATION COMPLETE — IMPLEMENTATION NOT AUTHORISED**
