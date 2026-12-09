# Amzar Report Contribution — Draft for Coordinator

| Metadata | Details |
|---|---|
| Project | Smart Student Budget Tracker |
| Contributor | Amzar |
| Sections prepared | Feature 1 report sections, AIHelper, presentation/video coordination |
| Evidence snapshot | Local working tree reviewed 2026-12-08 |
| Status | Draft for Amzar review and Fawwaz's consolidation |

## Scope and evidence notes

This document describes the Feature 1 and AIHelper code present in the local working tree. It distinguishes implemented backend components from planned, unintegrated or unsupported behaviour. It does not claim that tests were run for this report.

- The project launcher currently prints `Hello World!`; it does not wire the backend services into a running GUI application.
- The local working tree contains untracked `PersistenceCoordinator.java` and `PersistenceCoordinatorTest.java`. The coordinator is not called by the Feature 1 services or application launcher, so its recovery behaviour is not yet part of application startup.
- The shared `IdCounterManager` and the final cross-feature counter migration are not implemented in this working tree. Feature services receive ID suppliers instead.
- The shared report draft named in the task brief was not present in this checkout. This is a standalone contribution document for the report coordinator to merge.
- Example records below are synthetic format examples, not user data or test evidence. Each file store receives its file path from its caller; the application launcher does not currently assign production file paths. Filenames are the logical names used in the Feature 1 technical designs where those names have been proposed.

## 2.2 Class descriptions — Feature 1

| Area | Class | Type | Responsibility and implementation status |
|---|---|---|---|
| Transactions | `Transaction` | Immutable model class | Represents a dated Income or Expense with a stable ID, category reference, payment method, notes, role and optional related-transaction ID. Enforces positive amounts and stores monetary values as `BigDecimal`. |
| Transactions | `TransactionStore` | In-memory store | Stores transactions in a plain Java array with a separate count; supports lookup, add, replacement with stable ID, and removal. |
| Transactions | `TransactionValidator` | Validation service | Validates new and edited ordinary transactions against the date, amount, category, transaction type and category lifecycle rules. |
| Transactions | `TransactionService` | Application service | Loads or explicitly initializes data; coordinates transaction add, edit and confirmed deletion; uses an injected ID supplier and file store. |
| Transactions | `TransactionFileStore` | TXT persistence | Reads/writes versioned transaction rows, validates their structure, and supports the earlier v1 schema when loading. |
| Categories | `Category`, `StandardCategory`, `CustomCategory` | Abstract model and subclasses | Represent fixed built-in categories and user-created categories with separate transaction type and active/archive state. |
| Categories | `CategoryStore` | In-memory store | Holds Income and Expense categories in separate plain arrays and counts; seeds the fixed built-ins and manages custom-category state. |
| Categories | `CategoryService` | Application service | Loads/initializes categories and coordinates custom category creation, rename and archive/reactivation with persistence. |
| Categories | `CategoryFileStore` | TXT persistence | Persists custom categories only. Built-in categories are reconstructed from code and are not saved in this file. |
| Account Book and history | `AccountBookService` | Calculation/query service | Produces statement entries, running balances, filters, available months and paginated views from transactions and adjustments. Transaction history is derived from the transaction records; there is no separate history file or `TransactionHistory` class in the current source. |
| Account Book and history | `AccountBookEntry`, `AccountBookFilter`, `AccountBookPage` | Records | Carry displayed statement rows, filter criteria and a page of results. Array accessors return defensive copies. |
| Financial Summary | `FinancialSummaryService` | Calculation service | Calculates selected-month totals and current-position values. The current implementation explicitly rejects `SAVINGS_INTEREST` until that transaction flow is implemented. |
| Financial Summary | `FinancialSummary` | Record | Returns period, income, gross expenses, refunds, net expenses, net cash flow, available balance and actual savings. |
| Refunds | `RefundService` | Application service | Creates, edits and deletes refund transactions linked to an original Expense; enforces dates, positive amounts, original category and cumulative refund limits. Refunds are Income transactions with role `REFUND`, not ordinary Income. |
| Opening Balance | `OpeningBalance`, `OpeningBalanceService`, `OpeningBalanceFileStore` | Model, service, TXT persistence | Manages the one-time starting Available Balance and Actual Savings allocation. Missing data is not silently loaded as a zero balance. |
| Financial Adjustments | `FinancialAdjustment`, `AdjustmentEntry`, `AdjustmentBucket` | Record models and enum | Represent confirmed manual changes to Available Balance or savings buckets. One adjustment may contain multiple entries. |
| Financial Adjustments | `FinancialAdjustmentService`, `FinancialAdjustmentStore`, `FinancialAdjustmentFileStore` | Service, store, TXT persistence | Applies confirmed adjustments, prevents Available Balance or savings buckets from becoming negative, and persists an append-style adjustment ledger. |
| Savings | `SavingsTarget`, `SavingsMovement`, `SavingsMovementType`, `SavingsTargetOpeningAllocation` | Records and enum | Represent target goals, initial target allocations and internal movements among unallocated savings and targets. These movements are not Income or Expense transactions. |
| Savings | `SavingsService`, `SavingsStore`, `SavingsFileStore` | Service, store, TXT persistence | Manages savings targets, balances and internal movements; calculates target progress and actual savings. The file store reads the prior v1 schema and writes v2. |
| Savings Interest | `TransactionRole.SAVINGS_INTEREST` | Enum value only | The role is reserved in the model, but there is no dedicated Savings Interest service or completed transaction flow. `FinancialSummaryService` rejects this role in the current implementation. This part is not complete. |
| Debt | `DebtAccount`, `DebtCategory`, `DebtAccountStatus`, `DebtHistoryEntry` | Record models and enums | Represent debt accounts, supported debt categories, account lifecycle and versioned account snapshots. |
| Debt | `DebtAccountService`, `DebtAccountStore`, `DebtAccountFileStore` | Service, store, TXT persistence | Manages account creation, detail changes, verified outstanding-balance updates, lifecycle changes and account history snapshots. The file store reads v1/v2 and writes v2. |
| Debt | `DebtCommitment`, `DebtCommitmentService`, `DebtCommitmentStore`, `DebtCommitmentFileStore` | Model, service, store, TXT persistence | Stores and validates recurring commitment records for debt accounts. The frequency is retained as text; a canonical supported-frequency vocabulary is not established by this implementation. |
| Debt payments | `DebtPaymentAllocation`, `DebtPaymentAllocationService`, `DebtPaymentAllocationStore`, `DebtPaymentAllocationFileStore` | Model, service, store, TXT persistence | Links an actual Expense transaction to one or more debt accounts/installments without creating a second cash movement. Enforces valid Expense/account references and allocation totals. File store reads v1/v2 and writes v2. |
| PayLater / BNPL | `PayLaterInstallment`, `PayLaterInstallmentService`, `PayLaterInstallmentFileStore` | Model, service, TXT persistence | Tracks installment due dates, amount due, outstanding amount and verification evidence; file store reads v1/v2 and writes v2. |
| PayLater / BNPL | `ArrearsAssessment`, `ArrearsStatus` | Record and enum | Carry an arrears result, as-of date, overdue amount and evidence status. `INSUFFICIENT_EVIDENCE` is distinct from no arrears. |
| Natural-language Quick-Add | `QuickAddParser`, `QuickAddService` | Parser and application service | Parses a restricted deterministic text format into a reviewable preview. It does not use an AI model and does not persist during parsing; a complete preview requires explicit confirmation before the standard transaction service is called. |
| Natural-language Quick-Add | `QuickAddPreview`, `QuickAddKeywordMapping` | Records | Represent a candidate transaction or clarification request and the keyword-to-category mapping passed to the parser. No dedicated mapping-file store is present. |
| Subscription & Fee Radar | `Subscription`, `SubscriptionStatus`, `SubscriptionReminder` | Record and enums | Represent expected recurring amount, frequency, renewal date, status, trial data and reminder type. |
| Subscription & Fee Radar | `SubscriptionService`, `SubscriptionStore`, `SubscriptionFileStore` | Service, store, TXT persistence | Manages subscription records and computes renewal/trial reminders for a supplied date and lead period. |
| Multi-file persistence | `PersistenceCoordinator` | Recovery/commit coordinator | A local implementation is present for journaled, multi-file writes and recovery (`PREPARED` rollback and `COMMITTED` roll-forward). It is untracked and currently not wired into the application or feature services; do not describe it as active application recovery. |

## 2.3 Inheritance — Feature 1

The justified Feature 1 inheritance hierarchy is:

```text
Category (abstract)
├── StandardCategory
└── CustomCategory
```

`Category` holds the shared ID, name and transaction type. `StandardCategory` overrides `isStandard()` to return `true` and `isActive()` to return `true`; built-in categories cannot be archived. `CustomCategory` overrides those methods to expose its custom/active state and provides immutable-style `withActiveStatus(...)` and `withName(...)` methods. This separates the lifecycle rules of fixed categories from user-managed categories without duplicating their shared fields.

`AIServiceException` extends Java's checked `Exception`, allowing callers to handle AI failures through one declared exception contract. The proposed `AILoggingException` discussed with Feature 3 is not present in the current source.

No other Feature 1 model inheritance hierarchy was found in the current source. Record models are used for value-like data carriers.

## 2.4 Feature 1 data files and line formats

All implemented stores use UTF-8, pipe-delimited records, `\N` for nullable fields where applicable, and escaping for backslashes, pipes and line breaks. The store class receives a `Path`; except for AIHelper's default config/log paths, no application-level composition currently fixes all runtime filenames. Examples use the logical filenames from the technical-design drafts where available. They are illustrative.

| Logical file / status | Header and row format | Illustrative row |
|---|---|---|
| `transactions.txt` (technical-design name) | Header `PENNY_WISE|2|TRANSACTIONS`; v1 is also loadable. v2 row: `id|date|description|amount|type|categoryId|paymentMethod|notes|role|relatedTransactionId`. v1 has nine fields; v2 adds the related transaction ID. | `TXN-0001|2026-12-01|Lunch|12.50|EXPENSE|STD-EXPENSE-FOOD-BEVERAGES|CASH|\N|STANDARD|\N` |
| `categories.txt` (technical-design name; custom categories only) | Header `PENNY_WISE|1|CUSTOM_CATEGORIES`; row: `categoryId|transactionType|name|ACTIVE-or-ARCHIVED`. Built-ins are code-defined and omitted. | `INC-CAT-0001|INCOME|Part-time work|ACTIVE` |
| Opening-balance file (canonical filename not assigned in current wiring) | Header `PENNY_WISE|1|OPENING_BALANCE`; one `OPENING|startDate|availableBalance|initialActualSavings|emergencySavings|unallocatedSavings` row, followed by zero or more `TARGET|targetId|amount` rows. | `OPENING|2026-12-01|300.00|100.00|50.00|25.00` |
| Financial-adjustment file (canonical filename not assigned in current wiring) | Header `PENNY_WISE|1|FINANCIAL_ADJUSTMENTS`; one `ADJUST|id|date|reason|explanation-or-\N|bucket|bucketId-or-\N|delta` row per adjustment entry. Rows for a multi-entry adjustment share the same ID and common adjustment fields. | `ADJUST|ADJUSTMENT_ID|2026-12-02|Correction|\N|AVAILABLE_BALANCE|\N|25.00` |
| `savings.txt` (technical-design name) | Current header `PENNY_WISE|2|SAVINGS`; v1 is loadable. v2 target: `TARGET|id|name|targetAmount|active`. Movement: `MOVE|date|movementType|sourceTargetId-or-\N|destinationTargetId-or-\N|amount`. v1 target rows have four fields and are treated as active. | `TARGET|TARGET_ID|Laptop|1200.00|true`<br>`MOVE|2026-12-02|UNALLOCATED_TO_TARGET|\N|TARGET_ID|50.00` |
| `debts.txt` (technical-design name) | Current header `PENNY_WISE|2|DEBT_ACCOUNTS`; v1 is loadable. Account row: `DEBT|id|category|name|notes-or-\N|status|baselineOutstanding-or-\N|currentOutstanding-or-\N|balanceContext-or-\N|createdDate|lastUpdatedDate`. v2 may also contain `HISTORY` rows with account ID, sequence, action and a snapshot of account fields. | `DEBT|DEBT_ID|PERSONAL_LOAN|Study loan|\N|OPEN|5000.00|4500.00|Verified statement|2026-12-01|2026-12-02` |
| `debt_commitments.txt` (technical-design name) | Header `PENNY_WISE|1|DEBT_COMMITMENTS`; row: `COMMITMENT|id|debtAccountId|amount|frequency|dueDate-or-\N|effectiveFrom|effectiveTo-or-\N`. | `COMMITMENT|COMMITMENT_ID|DEBT_ID|150.00|FREQUENCY_VALUE|\N|2026-12-01|\N` |
| `debt_payment_allocations.txt` (technical-design name) | Current header `PENNY_WISE|2|DEBT_PAYMENT_ALLOCATIONS`; v1 is loadable. v2 row: `ALLOC|id|transactionId|debtAccountId|installmentId-or-\N|amount`; v1 has five fields and no installment ID. | `ALLOC|ALLOCATION_ID|TXN-0002|DEBT_ID|INSTALLMENT_ID|100.00` |
| `paylater_installments.txt` (technical-design name) | Current header `PENNY_WISE|2|PAYLATER_INSTALLMENTS`; v1 is loadable. v2 row: `INSTALMENT|id|debtAccountId|amount|dueDate|outstandingAmount|verifiedAsOf-or-\N|verificationNote`; v1 has seven fields and no verification date. | `INSTALMENT|INSTALLMENT_ID|DEBT_ID|100.00|2026-12-15|80.00|2026-12-02|Statement checked` |
| Subscription file (canonical filename not assigned in current wiring) | Header `PENNY_WISE|1|SUBSCRIPTIONS`; row: `SUB|id|name|expectedAmount|frequency|nextRenewalDate|status|notes-or-\N|trialEndDate-or-\N|trialAutoRenewConfirmed|lastConfirmedDate-or-\N`. | `SUB|SUBSCRIPTION_ID|Music plan|10.00|FREQUENCY_VALUE|2027-01-01|ACTIVE|\N|\N|false|2026-12-01` |
| `id_counters.txt` | Shared resource established by project integration documents, but the final contract, migration plan and implementation are still pending. No current Feature 1 file store writes it. | No current implementation example. |
| Transaction history | No separate TXT file; it is derived from transaction records for account-book views. | — |
| Savings Interest | No separate file/service implementation yet. | — |
| Quick-Add keyword mappings | Passed into `QuickAddParser`; no dedicated TXT file store is present. | — |

**Configuration and AI log (shared AIHelper support):** `config/config.txt` contains `ILMU_API_KEY=<local key>` and is Git-ignored; the checked-in `config/config.txt.example` contains only a placeholder. `ai_log.txt` is append-only text written by AIHelper as timestamp, reply text, and a blank separator. The real key and financial prompts/replies must not be included in report examples or screenshots.

## 3.2 Key methods and business rules

| Method | Business rule enforced |
|---|---|
| `AccountBookService.getStatement(...)` | Builds a bank-statement-style projection from transactions and financial adjustments; derives running balances while retaining the underlying records. |
| `FinancialSummaryService.calculate(YearMonth, Transaction[])` | Calculates selected-month totals after the opening date. Current NCF is Income + Refunds − Gross Expenses. Savings Interest currently causes an explicit unsupported-operation error rather than being silently misclassified. |
| `RefundService.add(...)` | Requires an existing ordinary Expense, prevents future dates/non-positive amounts, uses the original Expense category, and prevents cumulative refunds from exceeding the original Expense amount. |
| `FinancialAdjustmentService.adjustAvailable(...)` | Requires explicit confirmation and a nonzero adjustment; rejects any change that would make Available Balance negative. |
| `DebtPaymentAllocationService.add(...)` | Requires an actual Expense transaction and an open debt account; validates the proposed allocation total before saving the allocation link, so an allocation is not recorded as a second cash transaction. |
| `QuickAddParser.parse(String)` | Accepts only one positive amount and an unambiguous active category keyword; returns a clarification instead of guessing and routes savings/debt-like text to the dedicated flow. Parsing only creates a preview; `QuickAddService.confirm(...)` requires explicit confirmation before adding a transaction. |

## 3.3 Exceptions

| Exception | Thrown when | Handling location/status |
|---|---|---|
| `AIServiceException` (Feature 1's custom checked exception in the shared AIHelper contribution) | Prompt is blank; local key/config is missing or unreadable; ILMU returns an error; response is unusable; transport fails; or the response log cannot be written. The helper withholds the reply if logging fails. | `AIHelper.ask(...)` rethrows deliberate `AIServiceException` instances and wraps unexpected I/O/runtime failures. The calling feature is required to catch it and show an appropriate disclosed fallback. No production `AIHelper.ask(...)` caller or GUI fallback is wired in the current application launcher. |

No Feature 1-specific custom exception class was found for financial, debt, or persistence failures. Those operations primarily use `IOException` for file failures and standard `IllegalArgumentException` / `IllegalStateException` for invalid input, missing readiness, or missing confirmation. The proposed `AILoggingException` is not implemented in this checkout.

## 3.4 File I/O and restart behaviour

- Feature 1 `*FileStore` classes read UTF-8 text, validate their expected header/version and row field counts, parse records, and report missing or malformed files as `IOException` rather than silently treating them as empty data.
- Empty-file initialization is a separate service operation requiring an explicit confirmation flag where implemented. Existing files are loaded through the corresponding `loadExisting()` path.
- File stores generally write a sibling `.tmp` file and then replace the target with `ATOMIC_MOVE`, falling back to a regular replace when the filesystem does not support atomic moves. Each individual store handles its own file; this alone does not make multiple files one transaction.
- Service methods keep their data in array-backed stores after loading. On a correctly wired restart, the owning service must load each existing file again before the data is used. The current `main` method does not perform this composition or reload sequence.
- `PersistenceCoordinator` contains a separate journal approach for multi-file writes and restart recovery. It uses prepared/committed operation states and backups, but it is untracked and unused by current feature services. Therefore the present application does not yet demonstrate integrated multi-file crash recovery.
- The shared counter file is not part of current Feature 1 runtime wiring. Injected ID suppliers are used in services; without the approved shared manager and application composition, this report cannot claim the full non-reuse contract is operational end to end.

## 3.6 AIHelper (Amzar implementation contribution; Feature 3 integration is Khairul's responsibility)

`AIHelper.ask(String prompt)` is the central ILMU request boundary. It sends a non-streaming chat-completions request to `https://api.ilmu.ai/v1/chat/completions` using model `ilmu-glm-5.3`, through `HttpURLConnection`. It builds the small JSON request and extracts the first text reply using Java string processing; no external JSON library is used.

The API key is read from the local, Git-ignored `config/config.txt` file as `ILMU_API_KEY=...`; it is not hardcoded. The checked-in example config contains a placeholder only. The helper sends the prompt supplied by its caller, so the caller must minimise sensitive context.

Before `ask(...)` returns a reply, the helper appends the timestamp and response text to `ai_log.txt`. If that write fails, the helper throws `AIServiceException` and does not return the response. Network/API, configuration and response parsing failures also use `AIServiceException`. The AI component does not edit official financial records or replace Java calculations. Non-AI features do not require an ILMU key.

**Concrete fallback example (code-defined, not a live API test):** with input prompt `Summarise this month's recorded expenses.`, if `config/config.txt` is missing, `ask(...)` throws `AIServiceException` with message `ILMU API configuration is missing. Create config/config.txt.` No external request is made. The eventual caller must display a clear fallback and leave core tracker operations available. There is no caller/GUI flow currently wired in `SmartSttudentBudgetTracker.main`.

## Presentation and video coordination

### Cover-page video link

**Status: pending.** No final video URL or recorded video was found in this checkout. Cover-page placeholder for the coordinator: `[Insert final demonstration video link]`.

### Presentation outline proposal

| Order | Presenter | Proposed content |
|---:|---|---|
| 1 | Amzar (coordinator) | Project purpose, roles, and concise architecture; clarify Java is authoritative for financial records/calculations and AI is advisory. |
| 2 | Amzar | Feature 1: transactions, account book/summary, refunds/adjustments, savings/debt, Quick-Add and subscriptions; show only flows confirmed available in the final integrated build. |
| 3 | Fawwaz | Feature 2 — Budget Planner, its own implementation and demonstration. |
| 4 | Khairul | Feature 3 — Financial Advisor, its own assessment/insight implementation and evidence. |
| 5 | Nizar | GUI/navigation and frontend-to-backend integration, including relevant screenshots or interaction evidence. |
| 6 | Amzar (coordinator) | Integrated demo sequence, limitations, and closing. Feature owners should verify their own technical statements before recording. |

This is a proposed allocation, not confirmation that each feature is currently integrated or ready to demonstrate.

### Demo recording checklist

All items are **planned, not recorded or verified by this report**. Use synthetic data only.

- [ ] Start the final GUI application and identify the tested build/version.
- [ ] Create a transaction, show its category and effect in the Financial Summary/Account Book, then restart and show persisted reload (only after the final GUI and persistence composition are wired).
- [ ] Demonstrate a linked refund and show that refunds do not exceed the original expense.
- [ ] Demonstrate a budget plan and utilisation alert (Fawwaz verifies the Feature 2 flow).
- [ ] Run a Feature 3 assessment using complete source evidence, then show the AI explanation/fallback (Khairul verifies the Feature 3 flow and disclosed AI behaviour).
- [ ] Show that an AI failure leaves ordinary tracker functions available; do not display API keys or real financial data.
- [ ] Record any missing integration or unsupported flow accurately instead of simulating a successful result.

The current checkout is not ready for an end-to-end GUI recording: `main` remains a console placeholder and the feature services are not composed into the application.

## Report rows for Amzar to review

### Individual contribution row (Section 8)

**Draft:** Amzar — Feature 1 Financial Tracker backend owner and contributor; implemented and maintained transaction/category management, account-book and financial-summary logic, refunds, opening balance and financial adjustments, savings management, debt account/commitment/payment-allocation/PayLater evidence, deterministic Quick-Add preview, and subscription reminders/persistence. Contributed the shared `AIHelper` ILMU boundary (local credential loading, HTTP request/response handling, AI logging and `AIServiceException`) and coordinated presentation/video preparation. Feature 2, Feature 3 and GUI implementation remain owned by their assigned members. Verify the final list against Amzar's own contribution record before submission.

**Worktree qualification:** The current branch history contains Amzar-attributed Feature 1 commits. `PersistenceCoordinator.java` and its test are present as untracked local files and should not be listed as merged or committed work.

### Feature 1 challenges and solutions (Section 6)

| Challenge | Current approach / status |
|---|---|
| WIX1002 restricts object storage to plain arrays and separate counts. | Feature 1 stores use arrays and explicit counters, expanding arrays where required; Java collections are not used as object storage. |
| IDs must remain stable and cannot be reused, while the shared counter contract is cross-feature work. | Feature services accept injected ID suppliers and keep the counter file outside their own persistence. The final shared manager, registry and migration are still pending; do not claim end-to-end ID allocation is complete. |
| Financial records have linked rules, such as refunds and debt payment allocations, where a second cash movement would cause double counting. | Separate roles and records preserve links to original Expenses and debt accounts; service validation constrains refunds/allocations. |
| File failures and related-record changes can leave partial state. | Individual stores write a temporary file and replace the target. A journalled `PersistenceCoordinator` draft exists locally, but it is untracked and not wired into feature operations; integrated multi-file recovery remains incomplete. |
| AI credentials and replies may contain sensitive information, and the AI service may fail. | Keep the key in a Git-ignored local config, log replies before returning them, throw `AIServiceException` on failures, and require callers to show a fallback. App-level AI caller/fallback wiring remains pending. |
| Some approved Feature 1 requirements exceed the current implementation slice. | Report limitations explicitly: Savings Interest has no complete flow, shared ID allocation is pending, and the GUI/application composition is not present in the current launcher. |

### AI feature checklist row (Section 5)

**Suggested status:** `AIHelper component implemented; Financial Advisor integration and end-user flow not verified in this Feature 1 checkout.` The helper currently includes ILMU request handling, local key configuration, response parsing/logging and `AIServiceException`. This does not mean Feature 3's AI Advisor or a UI fallback is complete. Do not mark live AI integration tests as passed based on this report; no tests were run for this document.

### Financial reference editions consulted

The approved Feature 1 specification names these reference sources but does **not** specify exact publication editions, years, page numbers or consulted URLs:

- IFRS Foundation — IAS 7, *Statement of Cash Flows*.
- Consumer Financial Protection Bureau — resources on simple and compound interest.
- OpenStax — *Principles of Accounting*.

**Amzar confirmation required:** identify the exact editions/versions or pages actually consulted before the final report presents them as references. No edition is inferred here.

## Items to confirm before this is merged into the formal report

1. Confirm the individual contribution wording and which tasks Amzar personally completed.
2. Confirm exact reference editions/URLs actually consulted for Feature 1.
3. Confirm the proposed presentation allocation with Fawwaz, Khairul and Nizar.
4. Replace the video placeholder only when the final recording is available.
5. Update implementation/test status after the final integrated application has been built and verified.
