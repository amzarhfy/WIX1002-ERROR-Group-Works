# C-4 — Shared ID Counter Contract and Migration/Recovery Plan

**Project:** Smart Student Budget Tracker  
**Workstream:** Cross-Feature Integration  
**Decision ID:** C-4  
**Document Status:** APPROVED (v1.1 — amended per C4-WP02 Ruling 1: `F3_ASSESSMENT` prefix corrected to `F3ASM`; previously `F3ASSEMB`)  
**Implementation Status:** AUTHORISED under C4-WP02 (2026-12-08)  
**Document Purpose:** Consolidate the agreed shared ID counter contract, feature registries, migration requirements, recovery rules and verification criteria.

---

## 1. Executive Summary

The Smart Student Budget Tracker will use one shared `IdCounterManager` as the authoritative component for allocating numeric ID sequences across Feature 1, Feature 2 and Feature 3.

The shared manager is responsible only for numeric sequence management. Each feature remains responsible for:

- Validating its registered counter names.
- Formatting numeric values into feature-specific IDs.
- Maintaining its own entity and persistence logic.
- Reconciling its existing records and legacy counter data during migration.
- Verifying that migration preserves ID uniqueness and historical high-water marks.

The shared component will be maintained and coordinated by Khairul.

Feature 1 and Feature 2 have confirmed the proposed API, initial-value rules, namespace approach and migration principles. Feature 3's registry entries are included in this consolidated proposal.

**No migration, shared counter-file replacement or production wiring may begin until this document receives explicit approval from the Project Leader.**

## 2. Ownership and Design Principles

### 2.1 Shared Component Ownership

| Responsibility | Owner |
|---|---|
| Shared `IdCounterManager` | Khairul |
| Shared contract and integration coordination | Khairul |
| Feature 1 registry, formatting and migration validation | Amzar |
| Feature 2 registry, formatting and migration validation | Fawwaz |
| Feature 3 registry, formatting and migration validation | Khairul |

### 2.2 Core Principles

1. One authoritative shared counter manager.
2. Feature-namespaced counter names.
3. Numeric-only values returned by the shared manager.
4. Feature-specific ID formatting remains outside the manager.
5. No automatic creation of unknown counter names.
6. No lowering or reuse of allocated counter values.
7. Existing installations must be reconciled before allocation resumes.
8. Uncertain or unrecoverable counter history must fail closed.
9. No feature may write directly to the shared counter file.
10. A successfully allocated value may be consumed even if the subsequent business operation fails.

## 3. Shared API Contract

The proposed public API is:

```java
long nextValue(String counterName);

long latestValue(String counterName);
```

### 3.1 `nextValue(String counterName)`

Returns the next available numeric value for a registered counter.

Expected behaviour:

- Validate the counter name against the registered counter definitions.
- Reject null, blank or unregistered counter names.
- Acquire the required synchronization and file lock.
- Reload the latest persisted counter state while holding the lock.
- Increment the requested counter.
- Persist the updated state atomically.
- Return the allocated numeric value only after successful persistence.

The shared manager must not format the returned value into an entity ID.

### 3.2 `latestValue(String counterName)`

Returns the latest known numeric value for a registered counter without allocating a new value.

Expected behaviour:

- A registered counter on a confirmed new installation, with no previous allocation, returns `0`.
- A registered counter with persisted state returns its stored numeric value.
- An existing installation with missing or unreconciled history must fail closed.
- An unregistered counter name must be rejected with an explicit error.
- It must never silently interpret an unknown name as a new counter.

`latestValue()` and `nextValue()` must apply consistent counter-name validation.

### 3.3 Initial-Value Rules

| Installation state | Expected result |
|---|---|
| Confirmed new installation; registered counter never allocated | `latestValue()` returns `0` |
| Confirmed new installation; first allocation | `nextValue()` returns `1` |
| Existing installation; valid persisted counter | Return stored value |
| Existing installation; missing or unreconciled history | Fail closed |
| Unregistered counter name | Reject with explicit error |
| Counter history cannot be safely established | Block allocation |

**Important:** The absence of a counter file or row alone is never proof that an installation is new.

## 4. Canonical Counter Registry

The shared manager will recognise only explicitly registered counter names.

### 4.1 Feature 1 Registry

| Canonical counter name | ID prefix | Minimum width | Owner |
|---|---|---:|---|
| `F1_TRANSACTION` | `TXN` | 4 | Feature 1 |
| `F1_INCOME_CATEGORY` | `INC-CAT` | 4 | Feature 1 |
| `F1_EXPENSE_CATEGORY` | `EXP-CAT` | 4 | Feature 1 |

Formatting examples:

- `TXN-0001`
- `INC-CAT-0001`
- `EXP-CAT-0001`

Each sequence is independent. Values expand naturally beyond four digits without truncation.

Feature 1 built-in category IDs remain fixed and do not use shared counters.

### 4.2 Feature 2 Registry

| Canonical counter name | ID prefix | Minimum width | Legacy mapping | Owner |
|---|---|---:|---|---|
| `F2_CATEGORY` | `F2CAT` | 6 | `category_counter` | Feature 2 |
| `F2_PERIOD` | `F2PRD` | 6 | `period_counter` | Feature 2 |
| `F2_BUDGET` | `F2BUD` | 6 | `budget_counter` | Feature 2 |
| `F2_ALLOCATION` | `F2ALC` | 6 | `allocation_counter` | Feature 2 |
| `F2_MAPPING` | `F2MAP` | 6 | `mapping_counter` | Feature 2 |
| `F2_ALERT` | `F2ALR` | 6 | `alert_counter` | Feature 2 |
| `F2_REVISION` | `F2REV` | 6 | `revision_counter` | Feature 2 |

Formatting examples:

- `F2CAT-000001`
- `F2PRD-000001`
- `F2BUD-000001`

All seven sequences are independent. Values expand naturally beyond six digits without truncation.

The legacy mappings apply only where a legacy file exists. Feature 2 has confirmed that no production files have been created.

### 4.3 Feature 3 Registry

| Canonical counter name | ID prefix | Minimum width | Owner |
|---|---|---:|---|
| `F3_ASSESSMENT` | `F3ASM` | 6 | Feature 3 |
| `F3_SNAPSHOT` | `F3SNP` | 6 | Feature 3 |

Formatting examples:

- `F3ASM-000001`
- `F3SNP-000001`

Feature 3 retains responsibility for formatting its own assessment and snapshot IDs.

### 4.4 Registry Rules

- Counter names must be unique and feature-namespaced.
- Prefixes and minimum widths belong to the feature-level registry, not the shared numeric manager.
- The shared manager stores numeric values only.
- Unknown names must be rejected, not automatically registered.
- Each feature must validate its counter name before calling the shared manager.
- A larger numeric value must never be truncated to fit the minimum width.

## 5. Shared Counter File Contract

### 5.1 Standard Schema

The proposed shared file format is:

```text
#ID_COUNTERS|schemaVersion=1
F1_TRANSACTION|12
F1_INCOME_CATEGORY|4
F2_CATEGORY|18
F3_ASSESSMENT|3
```

Each data row contains:

```text
counterName|lastUsedValue
```

There is no timestamp field in the shared row format.

### 5.2 File Responsibilities

The shared counter file is the authoritative persisted state for allocated numeric sequences.

Feature-specific prefixes, ID formats, entity details and business data must not be stored in this file.

No feature may directly modify this file outside the shared manager.

## 6. Concurrency and Atomic Persistence Requirements

The shared manager must implement the following protections.

### 6.1 Synchronization

- Use a JVM-level class monitor to coordinate shared manager instances within the same JVM.
- Use an operating-system file lock to coordinate access across processes.
- Reload the counter file after acquiring the lock and before incrementing.
- Hold the required locks throughout the read-modify-persist operation.

### 6.2 Atomic Persistence

- Write updated state to a uniquely named temporary file.
- Use atomic file replacement with `ATOMIC_MOVE`.
- Do not expose partially written counter state as the authoritative file.
- Clean up temporary files after failed operations.
- If persistence fails, preserve the existing counter file byte-for-byte.

### 6.3 Failure Handling

The manager must fail closed when it encounters:

- Malformed headers or records.
- Duplicate counter names.
- Invalid numeric values.
- Counter regression.
- Unregistered counter names.
- Unrecoverable or ambiguous persistence state.

The manager must not silently repair uncertain counter history by resetting values.

### 6.4 First-Run Directory Handling

Required parent directories must be created before opening the lock-file channel.

An empty initial counter state is permissible only for a confirmed new installation.

## 7. Migration and Reconciliation Plan

Migration must preserve historical ID uniqueness and must never lower a known high-water mark.

### 7.1 Migration Sources

The migration process must account for:

1. Feature 1 existing records and any actual saved counter data discovered during repository inspection.
2. Feature 2 legacy counter files.
3. Any earlier Feature 3 or shared `ID_COUNTERS` format discovered in the existing implementation or data.
4. The new shared schema.

The migration implementation must identify the actual source format before attempting conversion. It must not assume a legacy format that has not been found.

### 7.2 Feature 2 Legacy Mapping

| Legacy key | Canonical counter name |
|---|---|
| `category_counter` | `F2_CATEGORY` |
| `period_counter` | `F2_PERIOD` |
| `budget_counter` | `F2_BUDGET` |
| `allocation_counter` | `F2_ALLOCATION` |
| `mapping_counter` | `F2_MAPPING` |
| `alert_counter` | `F2_ALERT` |
| `revision_counter` | `F2_REVISION` |

Feature 2's known legacy file headers are:

```text
#FORMAT=budgetplanner-txt
#SCHEMA_VERSION=1
#ENTITY=id_counter
```

Legacy rows use:

```text
entityKey|counterValue|timestamp
```

The migration must map the legacy entity keys to the canonical names above. The timestamp is not carried into the new shared row format.

### 7.3 Feature 1 Reconciliation

Feature 1 has no separately established legacy shared counter-file format.

Migration must therefore inspect actual saved counter data, if any, and existing Feature 1 records.

It must not assume that a missing counter file means a new installation.

If historical allocations cannot be established safely, allocation must remain blocked.

### 7.4 Feature 3 Reconciliation

Feature 3 must inspect its existing implementation and persisted assessment/snapshot records for any previously allocated IDs.

Any earlier shared counter format must be identified from actual source or data before migration.

### 7.5 High-Water Mark Reconciliation

For each registered sequence:

1. Read the saved counter value, if present.
2. Scan the relevant persisted entity records for matching IDs.
3. Determine the highest safely established numeric ID.
4. Compare the saved value with the highest persisted-record value.
5. Never lower the saved counter.
6. If a persisted record contains a higher value than the saved counter, raise the counter to that higher value.
7. If the counter is lower than a known persisted ID, do not silently rewind or continue from the lower value.
8. If the available evidence cannot establish a safe high-water mark, fail closed.

The reconciliation principle is:

**A higher persisted-record ID may raise the counter; a lower counter must never cause an ID sequence to rewind.**

A record scan alone cannot prove that no higher IDs were previously allocated and subsequently deleted. If the historical allocation record is incomplete or unreliable, the migration must not treat the observed maximum as automatically safe.

### 7.6 Backup and Recovery

Before migration:

- Create backups of all existing counter files and relevant migration inputs.
- Preserve the original files until the new shared state has been written and verified.
- Record which source files and mappings were processed.

During migration:

- Avoid partial replacement of authoritative files.
- Use atomic replacement for the new shared state.
- Detect interrupted migration states.
- Do not repeat legacy imports blindly.

After successful migration:

- Verify the new shared file and reconciled values.
- Retain the backup artifacts.
- Only then may obsolete legacy active files be retired to prevent repeated imports.

If migration is interrupted, malformed, ambiguous or irreconcilable, allocation must remain blocked pending investigation and recovery.

## 8. Allocation and Failure Semantics

A numeric value successfully allocated and persisted by `nextValue()` is considered consumed.

If a subsequent business operation fails:

- The allocated value may remain unused.
- The counter must not be rolled back.
- The value must never be reused.

This rule applies across all features.

The system prioritises ID uniqueness over gap-free sequences.

## 9. Verification and Testing Plan

### 9.1 Shared Manager Tests

The shared test suite must cover:

- Independent sequences for different registered counters.
- Unknown counter-name rejection.
- `latestValue()` initial value of zero for registered, never-allocated counters on confirmed new installations.
- First allocation returns one.
- Persisted value retrieval.
- Restart monotonicity.
- Multiple manager instances in the same JVM.
- Concurrent allocation.
- Cross-process file locking where practical.
- Duplicate counter-name rejection.
- Malformed file rejection.
- Counter regression detection.
- Atomic persistence.
- Existing-file byte-for-byte preservation after failed writes.
- Temporary-file cleanup.
- First-run nested directory creation.
- No ID reuse after downstream business-operation failure.
- Migration and recovery scenarios.

### 9.2 Feature 2 Regression Tests

Feature 2 contributes its nine existing counter regression scenarios to the shared verification plan:

1. Cross-instance uniqueness.
2. 200-thread same-JVM uniqueness.
3. Duplicate counter rejection in both insertion orders.
4. Corrupted-file fail-fast behaviour.
5. Restart monotonicity.
6. Failed-allocation file preservation.
7. Nested first-run path handling.
8. Existing counter behaviour and migration compatibility.
9. Relevant legacy-to-shared mapping and reconciliation coverage.

The original nine tests must be inspected and mapped to the final shared test suite. This list is a coverage summary, not a replacement for reviewing their actual assertions.

Feature 2's full test suite must be rerun after integration.

### 9.3 Cross-Feature Tests

Additional tests must establish:

- Feature 1, Feature 2 and Feature 3 use non-overlapping canonical counter names.
- Independent sequences do not interfere with one another.
- All feature-specific formatters preserve their agreed prefixes and minimum widths.
- Values expand naturally beyond the minimum width.
- Migration does not lower any established counter.
- Missing or uncertain history blocks allocation.
- No feature can bypass the shared manager to write counter state directly.

## 10. Implementation and Migration Ownership

| Work item | Responsible |
|---|---|
| Shared manager implementation | Khairul |
| Shared file format and locking | Khairul |
| Shared migration/recovery orchestration | Khairul |
| Feature 1 legacy inspection and reconciliation | Amzar |
| Feature 1 ID formatting and regression validation | Amzar |
| Feature 2 legacy inspection and migration mapping | Fawwaz |
| Feature 2 ID formatting and regression validation | Fawwaz |
| Feature 3 existing counter inspection and reconciliation | Khairul |
| Cross-feature integration and final acceptance | Khairul |

Feature owners retain responsibility for validating their own namespaces and feature-specific ID formatting.

## 11. Implementation Hold Points

The following activities are prohibited until explicit Project Leader approval:

- Implementing the shared manager as the production counter authority.
- Migrating existing counter files.
- Replacing existing counter files.
- Removing or retiring legacy counter files.
- Wiring production Feature 1, Feature 2 or Feature 3 allocation to the shared manager.

Repository inspection and non-destructive analysis may be performed to establish actual legacy formats and migration inputs, provided existing data and files are not modified.

## 12. Acceptance Criteria

C-4 may be considered ready for implementation when:

- [ ] The Project Leader approves this consolidated contract.
- [ ] The shared API and initial-value semantics are implemented as specified.
- [ ] All canonical counter names are explicitly registered.
- [ ] Feature-specific prefixes and minimum widths are preserved.
- [ ] Shared file persistence is atomic.
- [ ] JVM and operating-system locking are implemented.
- [ ] Unknown counter names and corrupted state fail closed.
- [ ] Existing counter sources are identified before migration.
- [ ] Migration reconciles saved values and persisted IDs without lowering high-water marks.
- [ ] Backups and interrupted-migration recovery are verified.
- [ ] Shared and feature-specific regression tests pass.
- [ ] Cross-feature ID uniqueness is demonstrated.
- [ ] Feature owners validate their respective migration and formatting behaviour.

## 13. Current Decision Status

| Area | Status |
|---|---|
| Shared `IdCounterManager` architecture | Agreed in principle |
| API method names | Confirmed by F1 and F2 |
| Numeric-only return values | Confirmed |
| Initial-value semantics | Confirmed by F1 and F2 |
| Unknown counter-name behaviour | Confirmed |
| Feature 1 registry | Confirmed by Amzar |
| Feature 2 registry | Confirmed by Fawwaz |
| Feature 3 registry | Included in consolidated proposal |
| Shared file schema | Proposed and consolidated |
| Concurrency and atomic persistence | Consolidated requirements |
| Migration/recovery principles | Confirmed in principle by F1 and F2 |
| Detailed source-format inventory | To be established during implementation preparation |
| Project Leader approval | Pending |
| Implementation authorisation | Not granted |

---

**End of Document**

**Approval authority:** Khairul — Project Leader, Feature 3 Owner, Backend & Integration Lead.

**Approval effect:** Approval authorises the shared C-4 implementation and migration work to proceed under this contract. It does not automatically authorise unrelated Feature 3 changes or waive the migration safety requirements above.