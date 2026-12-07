package com.errorocc8.smartsttudentbudgettracker.advisor.application;

import com.errorocc8.smartsttudentbudgettracker.advisor.ai.AdvisoryGuidanceService;
import com.errorocc8.smartsttudentbudgettracker.advisor.domain.assessment.AssessmentInput;
import com.errorocc8.smartsttudentbudgettracker.advisor.exception.AdvisoryValidationException;
import com.errorocc8.smartsttudentbudgettracker.advisor.storage.persistence.DataPeriod;

/**
 * The application-facing boundary for the Financial Advisor workflow
 * (ARCHITECTURE §2/§4.3 presentation boundary; WP06-05, FAC-1..FAC-4
 * approved; extended in WP09-03 under FAC-AI-API Option A). A thin
 * boundary layer: for assessment requests it validates the external
 * request, delegates exactly once to {@link EvidenceAssembler}, and
 * translates the outcome into the stable {@link AdvisoryResult} contract;
 * for AI guidance workflows it delegates session lifecycle and guidance
 * requests to {@link AdvisoryGuidanceService} — no business rules, no
 * status fabrication, no integration types exposed to future GUI
 * consumers.
 *
 * <p>Failure semantics (WP05/WP06 conventions): malformed external requests
 * raise {@link AdvisoryValidationException} at this boundary; assembly-stage
 * failures are returned as failed results with the stage and reason
 * preserved verbatim; evidence insufficiency is NOT a failure (it lives in
 * the input's non-AVAILABLE slot statuses); {@code StateIntegrityException}
 * and every other runtime exception propagate unchanged (no swallowing).</p>
 *
 * <p>C-03 statelessness: the facade holds only its two final injected
 * dependencies ({@link EvidenceAssembler} and
 * {@link AdvisoryGuidanceService}); it holds no mutable per-request
 * instance state, no synchronization, and no caching. Concurrent-use safety
 * is therefore INHERITED, not guaranteed: it depends on the underlying
 * {@link EvidenceAssembler} (and its F1/F2 dependencies, whose F1 read paths
 * are snapshot-based — concurrent mutation of those services during a
 * request is the caller's concern) and {@link AdvisoryGuidanceService}
 * (which owns active guidance session state).</p>
 *
 * <p>D-3 Option B binding (assessment workflow): no scoring, no
 * {@code FinancialAssessmentResult}, no coordinator invocation, no snapshot
 * capture, and no assessment persistence writes; AI guidance is separately
 * routed through {@link AdvisoryGuidanceService} (WP09-03, FAC-AI-API
 * Option A). Composition-root wiring (D-4) is external: the facade
 * constructors are the seams where wired {@link EvidenceAssembler} and
 * {@link AdvisoryGuidanceService} dependencies plug in.</p>
 */
public final class AdvisoryFacade {

    private final EvidenceAssembler assembler;
    private final AdvisoryGuidanceService guidanceService;

    /**
     * @param assembler the fully wired evidence assembler (D-4 wiring is
     *        external and out of scope)
     */
    public AdvisoryFacade(EvidenceAssembler assembler) {
        this(assembler, new AdvisoryGuidanceService());
    }

    /**
     * @param assembler the fully wired evidence assembler
     * @param guidanceService the Feature 3 AI guidance orchestrator (FAC-AI-API Option A)
     */
    public AdvisoryFacade(EvidenceAssembler assembler, AdvisoryGuidanceService guidanceService) {
        if (assembler == null) {
            throw new IllegalArgumentException(
                    "EvidenceAssembler is required (composition root, D-4).");
        }
        if (guidanceService == null) {
            throw new IllegalArgumentException(
                    "AdvisoryGuidanceService is required (FAC-AI-API).");
        }
        this.assembler = assembler;
        this.guidanceService = guidanceService;
    }

    /**
     * Runs one advisory assessment-evidence request.
     *
     * @param request the application-level request
     * @return the stable outcome; never null
     * @throws AdvisoryValidationException when the request is malformed
     *         (null request, null period, null month-key function, invalid
     *         period) — validation happens at this boundary, before any
     *         delegation
     * @throws com.errorocc8.smartsttudentbudgettracker.advisor.exception
     *         .StateIntegrityException propagated unchanged when a wired F1/F2
     *         service fails its integrity during assembly
     */
    public AdvisoryResult requestAssessment(AdvisoryRequest request) {
        // (1) external-request validation at the boundary (WP05 convention)
        if (request == null) {
            throw new AdvisoryValidationException("request must not be null.");
        }
        if (request.period() == null) {
            throw new AdvisoryValidationException(
                    "request.period must not be null.");
        }
        if (request.f2BudgetPeriodIds() == null) {
            throw new AdvisoryValidationException(
                    "request.f2BudgetPeriodIds must not be null (the caller "
                    + "owns the month-key discipline, CR-03 Option A rule 2).");
        }
        DataPeriod period = request.period();
        if (period.getEndPeriod().isBefore(period.getStartPeriod())) {
            throw new AdvisoryValidationException(
                    "request.period is invalid: end before start.");
        }

        // (2) delegate exactly once — no retrieval, mapping, aggregation or
        // validation already performed by the assembler is repeated here
        EvidenceAssembler.AssemblyOutcome outcome =
                assembler.assemble(period, request.f2BudgetPeriodIds());

        // (3) translate: payloads preserved BY IDENTITY; stages and reasons
        // verbatim; aggregate disclosures preserved (C-02: the WP06-04
        // AssemblyOutcome carries non-fatal aggregate disclosures in its
        // failureReason position with a null failedStage — mapped here into
        // the advisory result's aggregateReason position; the approved
        // 4-field record is NOT modified)
        if (outcome.isSuccess()) {
            String nonFatal = outcome.failureReason() != null
                    ? outcome.failureReason() : null;
            return new AdvisoryResult(true, outcome.input(),
                    outcome.supplemental(), null, null, nonFatal);
        }
        return new AdvisoryResult(false, null, null, outcome.failedStage(),
                outcome.failureReason(), null);
    }

    /**
     * Starts a new Feature 3-owned AI guidance session using a generated UUID.
     * Any previous active session on this instance is closed and replaced (PROP-SESSION Option A).
     *
     * @return the newly active F3-issued UUID {@code sessionId}
     */
    public String startGuidanceSession() {
        return guidanceService.startGuidanceSession();
    }

    /**
     * Explicitly closes the active guidance session matching {@code sessionId} and
     * clears its historical turn buffer so it can never be reused (PROP-SESSION Option A).
     *
     * @param sessionId F3-issued active UUID session identifier
     * @throws AdvisoryValidationException if {@code sessionId} is null, blank, unknown,
     *         already closed, or superseded
     */
    public void endGuidanceSession(String sessionId) {
        guidanceService.endGuidanceSession(sessionId);
    }

    /**
     * Executes one free-form AI guidance request through deterministic scope validation,
     * fail-closed rejected-request audit logging, bounded active-session context, and
     * central {@code AIHelper} transport (FAC-AI-API Option A).
     *
     * @param request guidance request carrying an F3-issued active {@code sessionId}
     * @return immutable guidance result; never null
     */
    public AdvisoryGuidanceResult requestGuidance(AdvisoryGuidanceRequest request) {
        return guidanceService.requestGuidance(request);
    }

    /** Closes any active guidance session cleanly during application shutdown. */
    public void shutdownGuidanceSessions() {
        guidanceService.closeOnShutdown();
    }

    // Suppress unused-import warning risks: AssessmentInput is referenced
    // only through the result type's signature documentation.
    static { AssessmentInput.class.getName(); }
}
