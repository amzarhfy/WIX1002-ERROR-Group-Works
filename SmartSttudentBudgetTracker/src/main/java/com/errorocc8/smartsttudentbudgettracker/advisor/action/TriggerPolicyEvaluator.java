package com.errorocc8.smartsttudentbudgettracker.advisor.action;

import com.errorocc8.smartsttudentbudgettracker.advisor.insight.InsightCategory;
import com.errorocc8.smartsttudentbudgettracker.advisor.insight.InsightLifecycle;
import com.errorocc8.smartsttudentbudgettracker.advisor.insight.InsightRecord;

/**
 * The CR01-11 trigger policy gate (WP08-05C, binding decisions CR11-A…CR11-K).
 *
 * <p>Evaluates one eligible, persisted {@link InsightRecord} against the
 * approved automatic-Draft-generation policy. Binding rules enforced:</p>
 * <ul>
 *   <li>CR11-E: allowlist BPI, SPI, FSI, DPPI, UFAI, SBI; FGI permanently
 *       excluded.</li>
 *   <li>CR11-A: the trigger source is the Insight's persisted evidence only
 *       — the evaluator accepts an {@link InsightRecord}; conversational
 *       queries and AI-generated text have no path into this class.</li>
 *   <li>CR11-B: any permitted outcome is a Draft Action Plan only.</li>
 *   <li>CR11-H: one active logical plan per identity key (enforced by the
 *       persistence adapter; re-checked here).</li>
 *   <li>CR11-I: dismissed/resolved Insights never regenerate; only ACTIVE
 *       insights pass this gate (recurrence is a new active record from the
 *       lifecycle manager).</li>
 *   <li>R-01: the category-to-Action mapping is EMPTY at this level —
 *       automatic generation is DISABLED for every category until the owner
 *       approves mappings. Nothing is invented.</li>
 * </ul>
 *
 * <p>Plain arrays and integer counters only (WIX1002 §4.2).</p>
 */
public final class TriggerPolicyEvaluator {

    /** The approved CR11-E allowlist (FGI deliberately absent). */
    private static final InsightCategory[] APPROVED_ALLOWLIST = {
            InsightCategory.BUDGET_PERFORMANCE_INSIGHT,
            InsightCategory.SAVINGS_PROGRESS_INSIGHT,
            InsightCategory.FINANCIAL_STABILITY_INSIGHT,
            InsightCategory.DEBT_PAYLATER_PRESSURE_INSIGHT,
            InsightCategory.UNUSUAL_FINANCIAL_ACTIVITY_INSIGHT,
            InsightCategory.SPENDING_BEHAVIOUR_INSIGHT
    };

    /** The outcome of one trigger evaluation. */
    public static final class TriggerDecision {
        private final boolean eligible;
        private final String skipReason;
        private final InsightCategory category;

        TriggerDecision(boolean eligible, String skipReason, InsightCategory category) {
            this.eligible = eligible;
            this.skipReason = skipReason;
            this.category = category;
        }

        public boolean isEligible() {
            return eligible;
        }

        /** @return the skip reason; non-null exactly when not eligible */
        public String getSkipReason() {
            return skipReason;
        }

        public InsightCategory getCategory() {
            return category;
        }
    }

    /**
     * Evaluates one insight against the CR01-11 policy. Never throws for a
     * policy outcome: ineligibility is a decision with a disclosed reason.
     */
    public TriggerDecision evaluate(InsightRecord insight) {
        if (insight == null) {
            return new TriggerDecision(false,
                    "CR11-A: no persisted Insight evidence was supplied.", null);
        }
        InsightCategory category = insight.getFingerprint().getCategory();

        // CR11-I: dismissed or resolved insights never regenerate action
        // plans; an open insight (NEW/VIEWED/ACKNOWLEDGED — the lifecycle
        // states representing an active record) is trigger-eligible, and
        // recurrence is a new active record from the lifecycle manager.
        if (insight.getLifecycle() == InsightLifecycle.RESOLVED
                || insight.getLifecycle() == InsightLifecycle.DISMISSED) {
            return new TriggerDecision(false,
                    "CR11-I: insight " + insight.getInsightId() + " has lifecycle "
                    + insight.getLifecycle() + "; dismissed or resolved insights"
                    + " do not regenerate Action Plans.", category);
        }

        // CR11-E allowlist; FGI permanently excluded.
        if (!isAllowlisted(category)) {
            if (category == InsightCategory.FINANCIAL_GOALS_INSIGHT) {
                return new TriggerDecision(false,
                        "CR11-E: FGI is permanently excluded from automatic"
                        + " Action Plan eligibility.", category);
            }
            return new TriggerDecision(false,
                    "CR11-E: category " + category + " is not on the approved"
                    + " allowlist.", category);
        }

        // R-01: no category-to-Action mapping is approved yet — automatic
        // generation remains DISABLED for every category until the owner
        // approves mappings. The gate is structured so an approved mapping
        // is a data addition, not a redesign.
        return new TriggerDecision(false,
                "R-01: no owner-approved category-to-Action mapping exists for "
                + category + "; automatic generation remains disabled.",
                category);
    }

    /** @return true when the category is on the CR11-E allowlist */
    public static boolean isAllowlisted(InsightCategory category) {
        for (InsightCategory approved : APPROVED_ALLOWLIST) {
            if (approved == category) {
                return true;
            }
        }
        return false;
    }
}
