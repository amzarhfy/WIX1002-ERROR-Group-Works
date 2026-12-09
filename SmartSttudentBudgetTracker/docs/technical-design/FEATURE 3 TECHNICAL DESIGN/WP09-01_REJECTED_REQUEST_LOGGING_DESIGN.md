# WP09-01 — Rejected Request Logging Design (`SG-13`, Owner Approval Consolidation)

**Project:** Smart Student Budget Tracker (SSBT)\
**Feature:** Feature 3 — Financial Advisor\
**Work Package:** WP09-01 (Revised under `WP09-01-R1`, `WP09-02`, and Approval Consolidation)\
**Responsible Owner:** Khairul (Feature 3 Owner)\
**Prepared By:** Gemini (Antigravity, OpenBot `SSBT` agent)\
**Date:** 2026-12-07 (R1: 2026-12-07; WP09-02 R2: 2026-12-07; Consolidation: 2026-12-07)\
**Status:** DESIGN CONSOLIDATION COMPLETE (`PROP-PATH`, `PROP-SCHEMA`, `D-A`, `D-E`, `D-E-PURGE`, `D-B` APPROVED)\
**Implementation Authorisation:** `WP09-03` AUTHORISED TO START (Khairul, 2026-12-07)

---

## 1. Purpose & Authority `[OWNER-STATEMENT + OWNER-APPROVED + VERIFIED]`

This document specifies the dedicated Feature 3 audit persistence design for rejected out-of-scope AI Advisor requests, preserving **SG-13 (`APPROVED WITH COMMENT`)**, Amzar's eight conditions, and **`[OWNER-APPROVED]` `PROP-PROHIB` (`2026-12-07`)**:
1. Scope validation remains owned by Feature 3.
2. `AIHelper` must not classify requests.
3. A dedicated rejected-request logging path is required.
4. Minimum audit information only.
5. No full question and no unnecessary personal/financial data in rejection logs.
6. Separate exception categories for AI service failures and logging failures.
7. Rejected requests (including mixed safe + prohibited requests under `PROP-PROHIB`) must never proceed to external AI if logging fails.
8. Preserve `AIHelper.ask(String)` and Feature 1 behaviour.

---

## 2. Concrete Runtime Path, Separation of Logs & Retention (`PROP-PATH`, `D-A`, `D-E` Option A) `[VERIFIED + OWNER-APPROVED]`

### 2.1 Inspected Repository Evidence (`[VERIFIED]`)
- Root `.gitignore` (`/SmartSttudentBudgetTracker/data/*` and `!/SmartSttudentBudgetTracker/data/.gitkeep`) designates `SmartSttudentBudgetTracker/data/` as the runtime TXT data directory (with `**/ai_log.txt` separately excluded because `AIHelper.java:27` defaults to `Path.of("ai_log.txt")` at project root).
- `IdCounterRepository.java:20` (`data/id_counters.txt`) and `TxtFile.java:198` (`data/recovery`) confirm `data/` as the established runtime persistence root.
- `IdCounterManager.java:106-110` establishes the WP04 dual-locking pattern (`synchronized (JVM_MONITOR)` + OS `FileLock` on a dedicated `.lock` file).

### 2.2 Approved File Locations & Independent Retention Windows (`D-A` & `D-E` Option A, `[OWNER-APPROVED]` 2026-12-07)

| File | Owner | Concrete Path | Purpose & Scope | Approved Retention Window (`D-E` Option A) |
|---|---|---|---|---|
| **AI Response Log** | `AIHelper` (`service/`) | `ai_log.txt` (project root, `[VERIFIED]` `AIHelper.java:27`) | Reply-only logging in `AIHelper` (`[Instant]\nreply\n\n`) per `D-A` Option A (`AI-AC-01`). | **`30 days`** (`BR-22`, `DR-05`, `D-E` Option A `[OWNER-APPROVED]`). |
| **Conversation History** | Feature 3 (`advisor/`) | `data/f3_conversation_history.txt` (`D-A` Option A `[OWNER-APPROVED]`) | Query-and-reply valid advisory session history maintained by Feature 3 (`ARCHITECTURE` §9.1). | **`30 days`** (`BR-22`, `D-E` Option A `[OWNER-APPROVED]`). |
| **Rejected-Request Audit Log** | Feature 3 (`advisor/`) | **`data/f3_rejected_requests.txt`** + dedicated lock **`data/f3_rejected_requests.txt.lock`** (`PROP-PATH` Option A `[OWNER-APPROVED]`; injected `Path` for `@TempDir` tests) | Dedicated audit log for `REJECTED_NON_SCOPE_REQUEST` events only. | **`90 days`** (`D-E` Option A `[OWNER-APPROVED]`; never merged into `ai_log.txt` or Conversation History). |

**Retention & Safe Startup Purge Requirements (`CR-10`, `D-E` & `D-E-PURGE` Option A, `[OWNER-APPROVED]` 2026-12-07):**
- All three files retain independent retention windows (`ai_log.txt`: **30 days**; `data/f3_conversation_history.txt`: **30 days**; `data/f3_rejected_requests.txt`: **90 days**) and independent cleanup operations (`BR-22`).
- **Startup Automatic Purge Mechanism (`D-E-PURGE` Option A, `[OWNER-APPROVED]` 2026-12-07):** Expired records older than each file's retention window are pruned during application startup initialisation.
- **Safe Cleanup Failure Behaviour:** Clearing `data/f3_conversation_history.txt` never erases `ai_log.txt` or `data/f3_rejected_requests.txt`. Purging `data/f3_rejected_requests.txt` runs inside the dual lock (`§4.1`) and rewrites atomically (via temp file move/replace preserving `#F3_REJECTED_REQUESTS|schemaVersion=1`, or clean delete when empty)—never leaving a 0-byte headerless file. If a purge encounters malformed headers or an I/O error, cleanup fails safely (preserving existing file contents untouched and surfacing/recording the cleanup error safely without crashing core F1/F2/F3 operations `CF-10` or mutating unrelated logs).
- **Amzar Coordination Requirement (`ai_log.txt`):** Any retention cleanup applied to shared `ai_log.txt` requires coordination with **Amzar** (Feature 1 / `AIHelper` owner) and must preserve `AIHelper.ask(String)` and Feature 1 compatibility.

---

## 3. Minimum Audit Schema & Metadata Necessity (`PROP-SCHEMA` Option A, `[OWNER-APPROVED]` 2026-12-07)

### 3.1 TXT Format & Header (`TxtRecordCodec` `[VERIFIED]`)
- **Encoding:** UTF-8.
- **Record Grammar:** Pipe-delimited `|`, encoded/decoded exclusively through `TxtRecordCodec.encodeRecord` / `decodeRecord` (`\N` null token, deterministic escaping).
- **Mandatory Header:** `#F3_REJECTED_REQUESTS|schemaVersion=1` (`TxtRecordCodec.encodeHeader("F3_REJECTED_REQUESTS", 1)`).

### 3.2 Metadata Necessity & Privacy Audit (`PROP-SCHEMA` Option A)
| # | Field | Type / Values | Operational Purpose | Why Necessary | Privacy Implications | Verdict |
|---:|---|---|---|---|---|---|
| 1 | `eventTimestamp` | ISO-8601 UTC (`Instant.now()`) | Records when rejection occurred. | Required to track audit timelines and apply the 90-day retention policy (`D-E`). | Low (timestamp only; zero prompt/identity). | **KEEP** |
| 2 | `eventType` | Constant `REJECTED_NON_SCOPE_REQUEST` | Identifies the audit event class (`WO` §3, `PROP-PROHIB` #4). | Distinguishes non-scope rejections cleanly. | None (fixed enum/string constant). | **KEEP** |
| 3 | `rejectionReasonCode` | Enum: `NON_SSBT_TOPIC`, `PROHIBITED_REGULATED_ADVICE`, `SECURITY_OR_PROMPT_INJECTION`, `PROHIBITED_MUTATION_BYPASS`, `INPUT_BOUND_EXCEEDED` | Records rejection category without saving prompt text. | Enables coarse rejection breakdown for aggregate audit and rule-version tracking. | Low (coarse category only; zero prompt text or MYR figures). | **KEEP** |
| 4 | `validatorRuleVersion` | String (e.g., `"1.0"`) | Identifies classifier rule revision active at rejection. | Audit traceability across classifier rule updates. | None (rule version). | **KEEP** |
| — | ~~`languageProfile`~~ | *(Removed)* | Language telemetry (`EN`/`MS`/`CODE_SWITCHED`). | Not included in approved 4-column v1 schema (`CR-09`). | Unnecessary profiling telemetry. | **REMOVED** |

### 3.3 Schema Scope & Correlation Identifier Decision (`PROP-SCHEMA` Option A, `[OWNER-APPROVED]` 2026-12-07)
- **Constraint (`C-4` `[VERIFIED]`):** `IdCounterManager` (`data/id_counters.txt`) remains unresolved under `C-4` and **must not** be used.
- **Approved Schema (`PROP-SCHEMA` Option A):** Strictly **4 columns only** (`eventTimestamp | eventType | rejectionReasonCode | validatorRuleVersion`); **no correlation ID** and **no `languageProfile`** in v1 (avoids `C-4`).
- **Explicit Scope Statement (`PROP-SCHEMA` Option A):** **This schema supports aggregate audit and rule-version tracking, not individual false-positive investigation.**
- **Strictly Prohibited Fields (`SG-13`):** Raw user question, prompt substrings, user/student IDs, account balances, transaction amounts, debt figures, or API keys.

---

## 4. Single-`FileChannel` Durability, Dual Locking, Corrupt Headers & Recovery (`PROP-PATH` Option A, `[OWNER-APPROVED]` 2026-12-07)

To eliminate the split-channel durability flaw identified in `F-01` (`Files.write` using an internal channel separate from a later `FileChannel.force(true)`):

### 4.1 Dual Locking & Concurrency Strategy (`F-01`)
- **Locking Pattern (matching `IdCounterManager.java:106-110`):**
  1. `synchronized (JVM_MONITOR)` guards all threads within the JVM.
  2. Inside the JVM monitor, acquire an OS-level exclusive lock via `FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE)` + `lockChannel.lock()` on `data/f3_rejected_requests.txt.lock` (or injected test lock path).
- **Concurrency Assumptions:** SSBT is a single-user local desktop application (`README.md` §1.3); the dual lock protects concurrent background/UI threads inside the JVM **and** concurrent OS processes (subject to OS advisory/mandatory `FileLock` semantics) against interleaved writes or concurrent header initialization races.

### 4.2 Protected Initialization, Header Validation & Single-`FileChannel` Append (`F-01`)
Inside the acquired dual lock (`JVM_MONITOR` + `FileLock`):
1. Ensure parent directory exists (`Files.createDirectories(parent)`).
2. Inspect `filePath`:
   - If `Files.exists(filePath)`:
     - Verify `Files.isRegularFile(filePath)` (if directory or special file → throw `RejectedRequestLoggingException`).
     - Open/read line 1 and validate via `TxtRecordCodec.validateHeader(firstLine, "F3_REJECTED_REQUESTS", 1)`.
     - **Corrupt / Empty Header Handling:** If file is 0 bytes (`firstLine == null`), wrong entity, or unsupported `schemaVersion`, throw `PersistenceFormatException` wrapped in `RejectedRequestLoggingException` — **fail closed; never overwrite, truncate, or auto-reset**.
     - Prepare `byte[] bytes = (encodedRecord + "\n").getBytes(StandardCharsets.UTF_8)`.
   - If `!Files.exists(filePath)`:
     - Prepare `byte[] bytes = (header + "\n" + encodedRecord + "\n").getBytes(StandardCharsets.UTF_8)` atomically inside the lock so concurrent initialization cannot write duplicate headers or omit the header.
3. **Single `FileChannel` Write + Force (`F-01` mandatory fix):**
   - Open **one** `FileChannel` (`FileChannel.open(filePath, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND)`).
   - Wrap `bytes` in `ByteBuffer` and write the **complete** record through that **same** channel (`while (buffer.hasRemaining()) { channel.write(buffer); }`).
   - Invoke **`channel.force(true)` on that exact same `FileChannel`** before closing it.
- **Honest Durability & Recovery Limits:** `channel.force(true)` provides best-effort OS/filesystem flushing of written bytes and metadata on that single channel; hardware power-loss guarantees and multi-file `WriteAheadJournal` rollback are **not** claimed. If a partial/corrupt trailing line ever occurs due to an external crash mid-write, subsequent reads fail closed (`PersistenceFormatException` / `RejectedRequestLoggingException`) while preserving the file intact for inspection (no silent truncation).

---

## 5. Exception Propagation & Separation (`D-B`, `PROP-ARCH`, `PROP-PROHIB`) `[OWNER-APPROVED + APPROVED WITH COMMENT]`

- **F3 Audit Logging Failure:** `RejectedRequestLogger` throws `RejectedRequestLoggingException` (strictly separate from `AIServiceException` and from `AILoggingException`, which applies solely to `ai_log.txt` response logging failures under `D-B`; **zero** message-string matching).
- **Control-Flow Guarantee (`PROP-PROHIB` #6/#7, `CR-07`):** `AdvisoryGuidanceService` invokes `RejectedRequestLogger` exclusively inside `case REJECTED_OUT_OF_SCOPE`. If `RejectedRequestLogger` throws `RejectedRequestLoggingException`, `AdvisoryGuidanceService` propagates/maps it fail-closed and **never** invokes `AIHelper.ask(String)`.

---

## 6. Verification Cases Required (`WP09-03+`) `[OWNER-APPROVED DESIGN TEST PLAN]`

*(Design-level test cases only — NOT executed in this task; `WP09-03` NOT STARTED.)*
1. Fresh file creation writes `#F3_REJECTED_REQUESTS|schemaVersion=1` + 4-field `TxtRecordCodec` line through a single `FileChannel` + `force(true)` under `@TempDir` using dedicated `.lock`.
2. Concurrent thread stress test inside `@TempDir` verifies dual lock prevents duplicate headers or torn interleaved lines on first initialization.
3. Subsequent appends validate existing header and preserve prior records.
4. Privacy scan verifies zero raw query text, user IDs, correlation IDs, `languageProfile`, or MYR figures appear on disk.
5. Corrupt header / wrong schema / 0-byte file / directory collision / simulated write `IOException` throws `RejectedRequestLoggingException`, preserves file untouched, and keeps `AiTransportPort` invocation count `== 0`.

---

**WP09-01 Consolidation: COMPLETE (`D-E-PURGE` Option A Approved, `2026-12-07`)**\
**WP09-03: AUTHORISED TO START (Khairul, 2026-12-07)**
