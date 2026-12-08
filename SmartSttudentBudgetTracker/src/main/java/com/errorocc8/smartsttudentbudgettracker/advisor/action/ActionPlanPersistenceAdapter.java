package com.errorocc8.smartsttudentbudgettracker.advisor.action;

import com.errorocc8.smartsttudentbudgettracker.advisor.storage.codec.PersistenceFormatException;
import java.io.IOException;

/**
 * Bridges {@link ActionIdempotencyRegistry} in-memory state to
 * {@link ActionPlanFileStore} durability (WP08-05C AP-01).
 *
 * <p>Restore (F-01/F-02): rebuilds registry reservations from persisted
 * REQUEST/RESPONSE records — completed responses are restored verbatim
 * (replays resolve identically after restart), and requests left in the
 * F-02 crash window (latest response PENDING) are restored as in-flight
 * with an UNKNOWN disclosure recorded on the plan, so they are never
 * silently re-dispatched. The (InsightFamilyID, assessment period) identity
 * key (F-05) is the persisted association between a request and its logical
 * trigger; the active-key set is rebuilt from the same records.</p>
 *
 * <p>Record: after every completed dispatch the full snapshot is re-persisted
 * (small record counts; full-file rewrite keeps REQUEST/RESPONSE/IDENTITY
 * ordering consistent). Plain arrays and integer counters only.</p>
 */
public final class ActionPlanPersistenceAdapter {

    private final ActionPlanFileStore store;
    private final ActionIdempotencyRegistry registry;

    /** Persisted plan bookkeeping, one slot per logical plan. */
    private String[] familyIds = new String[8];
    private String[] periods = new String[8];
    private ActionPlanFileStore.Snapshot[] plans = new ActionPlanFileStore.Snapshot[8];
    private int planCount;

    public ActionPlanPersistenceAdapter(ActionPlanFileStore store,
            ActionIdempotencyRegistry registry) throws IOException,
            PersistenceFormatException {
        if (store == null || registry == null) {
            throw new IllegalArgumentException("store and registry are required.");
        }
        this.store = store;
        this.registry = registry;
        restore();
    }

    /**
     * Restores registry and plan state from the store (restart path).
     * Completed responses are re-registered via {@code reserve} +
     * {@code complete}; crash-window requests are re-registered as in-flight
     * and exposed through {@link #isDispatchUnresolved(String)}.
     */
    public final void restore() throws IOException, PersistenceFormatException {
        ActionPlanFileStore.Snapshot[] persisted = store.loadAll();
        this.plans = new ActionPlanFileStore.Snapshot[Math.max(8, persisted.length)];
        this.familyIds = new String[this.plans.length];
        this.periods = new String[this.plans.length];
        this.planCount = 0;
        for (ActionPlanFileStore.Snapshot snapshot : persisted) {
            // Re-register the ActionID: a completed response replays
            // verbatim; an unresolved (PENDING) attempt is restored as
            // in-flight so no duplicate dispatch can occur.
            registry.reserve(snapshot.request.actionId(),
                    fingerprintOf(snapshot.request));
            if (snapshot.latestResponse != null && !snapshot.dispatchUnresolved) {
                registry.complete(snapshot.request.actionId(),
                        snapshot.latestResponse);
            }
            familyIds[planCount] = snapshot.insightFamilyId;
            periods[planCount] = snapshot.assessmentPeriod;
            plans[planCount] = snapshot;
            planCount++;
        }
    }

    /**
     * Registers a newly created Draft plan under its identity key and
     * persists it (key-insert and Draft-write are one durable operation —
     * F-05 restart safety).
     */
    public void registerDraft(String insightFamilyId, String assessmentPeriod,
            ActionRequest draftRequest) throws IOException,
            PersistenceFormatException {
        if (findActiveKeyIndex(insightFamilyId, assessmentPeriod) >= 0) {
            throw new IllegalArgumentException(
                    "An active Action Plan already exists for logical trigger ("
                    + insightFamilyId + ", " + assessmentPeriod + ") — CR11-H"
                    + " one-active-plan rule.");
        }
        ActionPlanFileStore.Snapshot draft = new ActionPlanFileStore.Snapshot(
                insightFamilyId, assessmentPeriod, draftRequest,
                ActionPlanLifecycle.DRAFT, null, false);
        append(draft);
        try {
            store.persistAll(currentPlans());
        } catch (IOException | PersistenceFormatException persistenceFailure) {
            // F-03: roll back the in-memory append — the plan never became
            // durable, so it must not appear registered.
            removeLast();
            throw persistenceFailure;
        }
    }

    /**
     * Marks the PENDING-before-dispatch state durably (F-02 condition:
     * written BEFORE the owner call).
     */
    public void recordDispatchAttempt(String insightFamilyId, String assessmentPeriod)
            throws IOException, PersistenceFormatException {
        int i = requireActiveKeyIndex(insightFamilyId, assessmentPeriod);
        ActionPlanFileStore.Snapshot previous = plans[i];
        ActionResponse pendingMarker = new ActionResponse(
                ResponseCode.STATUS_UNAVAILABLE, ExecutionStatus.PENDING, null,
                "Dispatch attempt recorded before owner execution.");
        plans[i] = new ActionPlanFileStore.Snapshot(familyIds[i], periods[i],
                previous.request, ActionPlanLifecycle.IN_PROGRESS,
                pendingMarker, true,
                appendAttempt(previous.responseHistory, pendingMarker));
        try {
            store.persistAll(currentPlans());
        } catch (IOException | PersistenceFormatException persistenceFailure) {
            // F-03: roll back to the pre-attempt durable snapshot — an
            // unpersisted dispatch attempt must never appear recorded.
            plans[i] = previous;
            throw persistenceFailure;
        }
    }

    /**
     * Records the owner's authoritative outcome after dispatch (F-02).
     *
     * @param unresolved true when the outcome could not be determined
     *        (UNKNOWN/STATUS_UNAVAILABLE) — the plan stays in the crash-
     *        resolution state until the owner resolves it
     */
    public void recordOutcome(String insightFamilyId, String assessmentPeriod,
            ActionResponse outcome, ActionPlanLifecycle resultingLifecycle)
            throws IOException, PersistenceFormatException {
        int i = requireActiveKeyIndex(insightFamilyId, assessmentPeriod);
        ActionPlanFileStore.Snapshot previous = plans[i];
        boolean unresolved = outcome.executionStatus() == ExecutionStatus.PENDING
                || outcome.executionStatus() == ExecutionStatus.UNKNOWN;
        plans[i] = new ActionPlanFileStore.Snapshot(familyIds[i], periods[i],
                previous.request, resultingLifecycle, outcome, unresolved,
                appendAttempt(previous.responseHistory, outcome));
        try {
            store.persistAll(currentPlans());
        } catch (IOException | PersistenceFormatException persistenceFailure) {
            // F-03: roll back — an unpersisted outcome must never appear
            // recorded (the durable state remains authoritative).
            plans[i] = previous;
            throw persistenceFailure;
        }
    }

    /**
     * @return true when the plan for the key has an unresolved dispatch
     *         attempt (F-02 crash window or UNKNOWN outcome)
     */
    public boolean isDispatchUnresolved(String insightFamilyId, String assessmentPeriod) {
        int i = findActiveKeyIndex(insightFamilyId, assessmentPeriod);
        return i >= 0 && plans[i].dispatchUnresolved;
    }

    /**
     * @return the persisted request of the plan for the key regardless of
     *         lifecycle state (a COMPLETED plan's original request remains
     *         retrievable for audit/replay), or null when unknown
     */
    public ActionRequest findRequest(String insightFamilyId, String assessmentPeriod) {
        for (int i = 0; i < planCount; i++) {
            if (familyIds[i].equals(insightFamilyId)
                    && periods[i].equals(assessmentPeriod)) {
                return plans[i].request;
            }
        }
        return null;
    }

    /**
     * @return the latest persisted response of the plan for the key (any
     *         lifecycle state), or null when never dispatched
     */
    public ActionResponse findLatestResponse(String insightFamilyId,
            String assessmentPeriod) {
        for (int i = 0; i < planCount; i++) {
            if (familyIds[i].equals(insightFamilyId)
                    && periods[i].equals(assessmentPeriod)) {
                return plans[i].latestResponse;
            }
        }
        return null;
    }

    /** @return true when an active (non-terminal) plan exists for the key */
    public boolean hasActivePlan(String insightFamilyId, String assessmentPeriod) {
        return findActiveKeyIndex(insightFamilyId, assessmentPeriod) >= 0;
    }

    public int getPlanCount() {
        return planCount;
    }

    private static ActionResponse[] appendAttempt(ActionResponse[] history,
            ActionResponse attempt) {
        ActionResponse[] base = history == null ? new ActionResponse[0] : history;
        ActionResponse[] extended = new ActionResponse[base.length + 1];
        System.arraycopy(base, 0, extended, 0, base.length);
        extended[base.length] = attempt;
        return extended;
    }

    /** F-03: removes the most recently appended plan (rollback helper). */
    private void removeLast() {
        if (planCount > 0) {
            planCount--;
            familyIds[planCount] = null;
            periods[planCount] = null;
            plans[planCount] = null;
        }
    }

    // ==================== helpers ====================

    private int findActiveKeyIndex(String insightFamilyId, String assessmentPeriod) {
        for (int i = 0; i < planCount; i++) {
            if (familyIds[i].equals(insightFamilyId)
                    && periods[i].equals(assessmentPeriod)
                    && !isTerminal(plans[i].lifecycle)) {
                return i;
            }
        }
        return -1;
    }

    private int requireActiveKeyIndex(String insightFamilyId, String assessmentPeriod)
            throws PersistenceFormatException {
        int i = findActiveKeyIndex(insightFamilyId, assessmentPeriod);
        if (i < 0) {
            throw new PersistenceFormatException(
                    "No active Action Plan for logical trigger ("
                    + insightFamilyId + ", " + assessmentPeriod + ")");
        }
        return i;
    }

    private static boolean isTerminal(ActionPlanLifecycle lifecycle) {
        return lifecycle == ActionPlanLifecycle.COMPLETED
                || lifecycle == ActionPlanLifecycle.REJECTED
                || lifecycle == ActionPlanLifecycle.CANCELLED
                || lifecycle == ActionPlanLifecycle.SUPERSEDED;
    }

    private void append(ActionPlanFileStore.Snapshot plan) {
        if (planCount == plans.length) {
            ActionPlanFileStore.Snapshot[] grownPlans =
                    new ActionPlanFileStore.Snapshot[planCount * 2];
            System.arraycopy(plans, 0, grownPlans, 0, planCount);
            plans = grownPlans;
            String[] grownFamily = new String[planCount * 2];
            System.arraycopy(familyIds, 0, grownFamily, 0, planCount);
            familyIds = grownFamily;
            String[] grownPeriods = new String[planCount * 2];
            System.arraycopy(periods, 0, grownPeriods, 0, planCount);
            periods = grownPeriods;
        }
        familyIds[planCount] = plan.insightFamilyId;
        periods[planCount] = plan.assessmentPeriod;
        plans[planCount] = plan;
        planCount++;
    }

    private ActionPlanFileStore.Snapshot[] currentPlans() {
        ActionPlanFileStore.Snapshot[] copy =
                new ActionPlanFileStore.Snapshot[planCount];
        System.arraycopy(plans, 0, copy, 0, planCount);
        return copy;
    }

    /**
     * The request fingerprint must be computed identically to
     * {@code ActionPlanningService.fingerprintOf} so registry restoration
     * matches the fingerprints the service will compute on dispatch.
     */
    static String fingerprintOf(ActionRequest request) {
        return request.ownerModule() + "|" + request.actionType() + "|"
                + request.sourceReference() + "|" + request.expectedState() + "|"
                + request.proposedChange() + "|"
                + (request.userConfirmation() ? "confirmed" : "unconfirmed");
    }
}
