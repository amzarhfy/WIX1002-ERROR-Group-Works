package com.errorocc8.smartsttudentbudgettracker.advisor.application;

import com.errorocc8.smartsttudentbudgettracker.advisor.integration.F1EvidenceAdapter;
import com.errorocc8.smartsttudentbudgettracker.advisor.integration.F2EvidenceAdapter;
import com.errorocc8.smartsttudentbudgettracker.budgetplanner.integration.F2ReadAdapter;
import com.errorocc8.smartsttudentbudgettracker.service.AccountBookService;
import com.errorocc8.smartsttudentbudgettracker.service.DebtAccountService;
import com.errorocc8.smartsttudentbudgettracker.service.DebtCommitmentService;
import com.errorocc8.smartsttudentbudgettracker.service.DebtPaymentAllocationService;
import com.errorocc8.smartsttudentbudgettracker.service.FinancialAdjustmentService;
import com.errorocc8.smartsttudentbudgettracker.service.FinancialSummaryService;
import com.errorocc8.smartsttudentbudgettracker.service.PayLaterInstallmentService;
import com.errorocc8.smartsttudentbudgettracker.service.SavingsService;
import com.errorocc8.smartsttudentbudgettracker.service.SubscriptionService;
import com.errorocc8.smartsttudentbudgettracker.service.TransactionService;

/**
 * The Feature 3 composition root (WP09-02, per WP09-01 Revision 1.1
 * [APPROVED design baseline]). Constructs and returns a correctly wired
 * {@link AdvisoryFacade} from owner-provided F1 services and the approved
 * F2 read boundary — nothing else.
 *
 * <p>Ownership boundaries (WP09-01 §3, P1 APPROVED): the class receives
 * already-constructed, ready-by-contract F1 services and an approved
 * {@link F2ReadAdapter}; it constructs only F3-owned components, never
 * invokes F1 {@code loadExisting()}/{@code initializeEmpty()}, never touches
 * F1/F2 persistence, and performs no counter registration or
 * {@code id_counters.txt} operations.</p>
 *
 * <p>D-3 Option B binding: no scoring, no {@code FinancialAssessmentResult},
 * no coordinator invocation, no snapshot capture, no persistence, no AI.
 * No readiness probing: F1 readiness is guaranteed contractually by the
 * project bootstrap (P1) and defended at request time by the adapter's
 * {@code StateIntegrityException} conversion (decision 7).</p>
 *
 * <p>Stateless by design: no fields, no static mutable state, no singleton
 * access, no direct persistence access. Constructor injection only; WP05
 * fail-fast null conventions throughout; no exception from an existing
 * constructor is swallowed, replaced or suppressed.</p>
 */
public final class Feature3CompositionRoot {

    /**
     * F3-owned parameter carrier mirroring {@code F1EvidenceAdapter}'s
     * ten-slot constructor (4 required, 6 optional). Required components
     * reject null in this compact constructor; optional components may be
     * null — each optional null is disclosed downstream as family-level
     * UNAVAILABLE (accepted WP06 adapter semantics, never changed here).
     */
    public record F1AdapterServices(
            TransactionService transactions,
            FinancialSummaryService summaryService,
            AccountBookService accountBook,
            FinancialAdjustmentService adjustments,
            SavingsService savings,
            DebtAccountService debtAccounts,
            DebtCommitmentService debtCommitments,
            DebtPaymentAllocationService debtAllocations,
            PayLaterInstallmentService payLaterInstallments,
            SubscriptionService subscriptions) {

        public F1AdapterServices {
            if (transactions == null) {
                throw new IllegalArgumentException(
                        "transactions is required (F3 composition root).");
            }
            if (summaryService == null) {
                throw new IllegalArgumentException(
                        "summaryService is required (F3 composition root).");
            }
            if (accountBook == null) {
                throw new IllegalArgumentException(
                        "accountBook is required (F3 composition root).");
            }
            if (adjustments == null) {
                throw new IllegalArgumentException(
                        "adjustments is required (F3 composition root).");
            }
        }
    }

    /**
     * Constructs the approved composition chain in the fixed order:
     * F1EvidenceAdapter → F2EvidenceAdapter → EvidenceAssembler →
     * AdvisoryFacade, and returns the facade. Null top-level dependencies
     * are rejected fail-fast (WP05 convention).
     *
     * @param f1Services the ready-by-contract F1 services (required
     *        components pre-validated by the record)
     * @param f2Adapter the approved F2 read boundary (required)
     * @return the wired {@link AdvisoryFacade}; never null
     * @throws IllegalArgumentException when a top-level dependency is null
     */
    public AdvisoryFacade createFacade(F1AdapterServices f1Services,
            F2ReadAdapter f2Adapter) {
        if (f1Services == null) {
            throw new IllegalArgumentException(
                    "f1Services is required (F3 composition root, D-4).");
        }
        if (f2Adapter == null) {
            throw new IllegalArgumentException(
                    "f2Adapter is required (F3 composition root, D-4).");
        }
        // (1) F1 adapter from the owner-provided, ready-by-contract services
        F1EvidenceAdapter f1Adapter = new F1EvidenceAdapter(
                f1Services.transactions(),
                f1Services.summaryService(),
                f1Services.accountBook(),
                f1Services.adjustments(),
                f1Services.savings(),
                f1Services.debtAccounts(),
                f1Services.debtCommitments(),
                f1Services.debtAllocations(),
                f1Services.payLaterInstallments(),
                f1Services.subscriptions());
        // (2) F2 adapter over the frozen read boundary
        F2EvidenceAdapter f2EvidenceAdapter =
                new F2EvidenceAdapter(f2Adapter);
        // (3) assembler over both adapters
        EvidenceAssembler assembler =
                new EvidenceAssembler(f1Adapter, f2EvidenceAdapter);
        // (4) facade over the assembler — the approved presentation boundary
        return new AdvisoryFacade(assembler);
    }
}
