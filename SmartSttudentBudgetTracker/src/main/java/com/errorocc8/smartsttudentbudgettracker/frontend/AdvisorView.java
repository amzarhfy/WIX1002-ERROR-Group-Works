package com.errorocc8.smartsttudentbudgettracker.frontend;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.errorocc8.smartsttudentbudgettracker.advisor.action.ActionPlanFileStore;
import com.errorocc8.smartsttudentbudgettracker.advisor.application.AdvisoryRequest;
import com.errorocc8.smartsttudentbudgettracker.advisor.application.Feature3ApplicationLifecycle;
import com.errorocc8.smartsttudentbudgettracker.advisor.goal.GoalFileStore;
import com.errorocc8.smartsttudentbudgettracker.advisor.goal.GoalLifecycleState;
import com.errorocc8.smartsttudentbudgettracker.advisor.goal.GoalManagementService;
import com.errorocc8.smartsttudentbudgettracker.advisor.goal.GoalRecord;
import com.errorocc8.smartsttudentbudgettracker.advisor.insight.InsightPersistenceService;
import com.errorocc8.smartsttudentbudgettracker.advisor.insight.InsightRecord;
import com.errorocc8.smartsttudentbudgettracker.advisor.storage.persistence.PersistedAssessmentRecord;

/**
 * Advisor tab: Financial Goals, Financial Insights, Action Plans and
 * Assessment History — all data read from Feature 3 backend services and
 * persisted stores; the view performs no financial logic itself.
 */
public class AdvisorView extends VBox {

    private final AppLauncher.Backend backend;
    private final BudgetTrackerApp app;
    private final GoalManagementService goals;
    private final VBox goalCards = new VBox(10);
    private final VBox insightCards = new VBox(8);
    private final VBox planCards = new VBox(8);
    private final VBox historyCards = new VBox(8);

    public AdvisorView(AppLauncher.Backend backend, BudgetTrackerApp app) {
        this.backend = backend;
        this.app = app;
        this.goals = backend.goals;
        setSpacing(14);
        setPadding(new Insets(16, 20, 16, 20));

        getChildren().add(new ScrollPane(buildContent()));
        ((ScrollPane) getChildren().get(0)).setFitToWidth(true);
        ((ScrollPane) getChildren().get(0)).setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(getChildren().get(0), Priority.ALWAYS);
    }

    private VBox buildContent() {
        VBox content = new VBox(14);
        content.setFillWidth(true);

        Label goalsHeader = new Label("FINANCIAL GOALS");
        goalsHeader.getStyleClass().add("section-header");
        Button newGoal = new Button("+ Goal");
        newGoal.setOnAction(event -> showNewGoalDialog());
        HBox goalsRow = new HBox(10, goalsHeader, RegionBox(), newGoal);
        goalsRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(goalsRow.getChildren().get(1), Priority.ALWAYS);

        Label insightHeader = new Label("FINANCIAL INSIGHTS");
        insightHeader.getStyleClass().add("section-header");

        Label planHeader = new Label("ACTION PLANS");
        planHeader.getStyleClass().add("section-header");

        Label historyHeader = new Label("ASSESSMENT HISTORY");
        historyHeader.getStyleClass().add("section-header");

        content.getChildren().addAll(goalsRow, goalCards,
                insightHeader, insightCards,
                planHeader, planCards,
                historyHeader, historyCards);
        return content;
    }

    private static Region RegionBox() {
        Region spacer = new Region();
        return spacer;
    }

    /** Reloads goals, insights, action plans and assessment history. */
    public void refresh() {
        try {
            renderGoals();
            renderInsights();
            renderPlans();
            renderHistory();
        } catch (Exception failure) {
            Fx.showError("Advisor data could not be loaded.", failure);
        }
    }

    // ------------------------------------------------------------------
    // Goals
    // ------------------------------------------------------------------

    private void renderGoals() {
        goalCards.getChildren().clear();
        GoalRecord[] all = goals.getAllGoals();
        if (all.length == 0) {
            goalCards.getChildren().add(emptyCard("No goals yet. Tap + Goal to create one."));
            return;
        }
        for (GoalRecord goal : all) {
            goalCards.getChildren().add(goalCard(goal));
        }
    }

    private VBox goalCard(GoalRecord goal) {
        Label title = new Label(goal.getTitle());
        title.getStyleClass().add("tx-description");
        Label meta = new Label(goal.getType() + " · " + goal.getState()
                + " · Target " + Fx.myr(goal.getTargetAmount()));
        meta.getStyleClass().add("tx-meta");
        Label linked = new Label(linkedBalanceText(goal));
        linked.getStyleClass().add("tx-meta");
        linked.setWrapText(true);

        Button transition = new Button(transitionLabel(goal.getState()));
        transition.getStyleClass().add("link-button");
        transition.setOnAction(event -> showTransitionDialog(goal));
        Button progress = new Button("Record Progress");
        progress.getStyleClass().add("link-button");
        progress.setOnAction(event -> showProgressDialog(goal));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox actions = new HBox(8, transition, progress, spacer);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(4, title, meta, linked, actions);
        card.getStyleClass().add("tx-card");
        return card;
    }

    /** Linked F1 balance is disclosed honestly: null = unavailable, never RM0. */
    private String linkedBalanceText(GoalRecord goal) {
        if (goal.getLinkedF1TargetId() == null) {
            return "No linked savings target.";
        }
        BigDecimal balance = goals.readLinkedBalance(goal.getGoalId());
        if (balance == null) {
            return "Linked savings target balance unavailable (F1 integration pending).";
        }
        return "Linked target balance: " + Fx.myr(balance);
    }

    private String transitionLabel(GoalLifecycleState state) {
        return switch (state) {
            case DRAFT -> "Activate";
            case ACTIVE -> "Pause";
            case PAUSED -> "Resume";
            default -> null;
        };
    }

    private void showNewGoalDialog() {
        ComboBox<String> typeBox = new ComboBox<>();
        for (GoalRecord.GoalType type : GoalRecord.GoalType.values()) {
            typeBox.getItems().add(type.name());
        }
        typeBox.getSelectionModel().selectFirst();
        TextField title = new TextField();
        title.setPromptText("e.g. Build emergency fund");
        TextField amount = new TextField();
        amount.setPromptText("0.00");
        TextField linkedId = new TextField();
        linkedId.setPromptText("required for SAVINGS — pick below");

        // OBS-002: SAVINGS goals require a real linked F1 target; offer the
        // actual existing targets instead of free-text that the backend only
        // rejects after submission.
        var f1Targets = backend.savings.getTargets();
        for (var f1Target : f1Targets) {
            if (f1Target.active()) {
                linkedId.setText(f1Target.id());
                break;
            }
        }
        if (f1Targets.length > 0) {
            var ids = new ComboBox<String>();
            for (var f1Target : f1Targets) {
                if (f1Target.active()) {
                    ids.getItems().add(f1Target.id());
                }
            }
            if (!ids.getItems().isEmpty()) {
                ids.getSelectionModel().selectFirst();
                // keep free-text field in sync with the picker
                ids.valueProperty().addListener((obs, oldV, newV) -> {
                    if (newV != null) {
                        linkedId.setText(newV);
                    }
                });
                // Inserted below via the dialog rows
                if (!Fx.form("New Financial Goal")
                        .add(Fx.field("Type", typeBox))
                        .add(Fx.field("Title", title))
                        .add(Fx.field("Target amount (RM)", amount))
                        .add(Fx.field("Linked savings target", ids))
                        .show()) {
                    return;
                }
                finishGoalCreation(typeBox, title, amount, linkedId);
                return;
            }
        }

        if (!Fx.form("New Financial Goal")
                .add(Fx.field("Type", typeBox))
                .add(Fx.field("Title", title))
                .add(Fx.field("Target amount (RM)", amount))
                .add(Fx.field("Linked savings target ID", linkedId))
                .show()) {
            return;
        }
        finishGoalCreation(typeBox, title, amount, linkedId);
    }

    /**
     * OBS-002: validates the SAVINGS linked-target input against the real
     * F1 targets BEFORE submission, then performs goal creation, persistence
     * and UI refresh as separated steps so a failure in one phase is
     * reported for that phase (GAP-001: no swallowed combined-failure NPE).
     */
    private void finishGoalCreation(ComboBox<String> typeBox, TextField title,
            TextField amount, TextField linkedId) {
        try {
            // ---- validation phase ----
            String titleText = title.getText() == null ? "" : title.getText().trim();
            String typeText = typeBox.getValue() == null
                    ? GoalRecord.GoalType.SAVINGS.name() : typeBox.getValue();
            GoalRecord.GoalType type = GoalRecord.GoalType.valueOf(typeText);
            BigDecimal target;
            try {
                target = Fx.parseAmount(amount.getText() == null
                        ? "" : amount.getText().trim());
            } catch (NumberFormatException malformed) {
                Fx.showError("Enter a valid target amount, e.g. 250.00.", malformed);
                return;
            }
            if (target.signum() <= 0) {
                Fx.showError("The target amount must be above zero.", null);
                return;
            }
            String linked = linkedId.getText() == null ? "" : linkedId.getText().trim();
            if (type == GoalRecord.GoalType.SAVINGS) {
                if (linked.isEmpty()) {
                    Fx.showError("A SAVINGS goal needs a linked F1 custom"
                            + " saving target.", null);
                    return;
                }
                boolean exists = false;
                for (var f1Target : backend.savings.getTargets()) {
                    if (f1Target.id().equals(linked) && f1Target.active()) {
                        exists = true;
                        break;
                    }
                }
                if (!exists) {
                    Fx.showError("Linked F1 target '" + linked
                            + "' does not exist among your active savings"
                            + " targets.", null);
                    return;
                }
            }
            // ---- creation + persistence phase (single backend call) ----
            goals.createGoal(type, titleText, target,
                    linked.isEmpty() ? null : linked);
            // ---- refresh phase (reported separately from creation) ----
            try {
                app.refreshAll();
            } catch (RuntimeException refreshFailure) {
                Fx.showError("The goal was created, but the screen could not"
                        + " be refreshed. Reopen the Advisor tab.",
                        refreshFailure);
                return;
            }
            Fx.info("Goal '" + titleText + "' created and saved.", "Goal Created");
        } catch (Exception failure) {
            Fx.showError("The goal could not be created: " + failure, failure);
        }
    }

    private void showTransitionDialog(GoalRecord goal) {
        GoalLifecycleState next = switch (goal.getState()) {
            case DRAFT -> GoalLifecycleState.ACTIVE;
            case ACTIVE -> GoalLifecycleState.PAUSED;
            case PAUSED -> GoalLifecycleState.ACTIVE;
            default -> null;
        };
        if (next == null) {
            Fx.info("Goal '" + goal.getTitle() + "' is in terminal state "
                    + goal.getState() + " and cannot be transitioned.",
                    "Goal Transition Unavailable");
            return;
        }
        if (!Fx.confirm("Move goal '" + goal.getTitle() + "' from "
                + goal.getState() + " to " + next + "?", "Confirm Goal Transition")) {
            return;
        }
        try {
            goals.transitionGoal(goal.getGoalId(), next);
            app.refreshAll();
        } catch (Exception failure) {
            Fx.showError("The goal transition failed: " + failure.getMessage(), failure);
        }
    }

    private void showProgressDialog(GoalRecord goal) {
        TextField value = new TextField();
        value.setPromptText("e.g. 250.00");
        TextField note = new TextField();
        note.setPromptText("e.g. transferred to savings");
        if (!Fx.form("Record Progress — " + goal.getTitle())
                .add(Fx.field("Progress value (RM)", value))
                .add(Fx.field("Note", note))
                .show()) {
            return;
        }
        try {
            BigDecimal amount = Fx.parseAmount(value.getText());
            goals.recordProgress(goal.getGoalId(), amount,
                    java.time.Instant.now(), note.getText().trim());
            app.refreshAll();
        } catch (Exception failure) {
            Fx.showError("Progress could not be recorded: " + failure.getMessage(), failure);
        }
    }

    // ------------------------------------------------------------------
    // Insights
    // ------------------------------------------------------------------

    private void renderInsights() throws IOException,
            com.errorocc8.smartsttudentbudgettracker.advisor.storage.codec.PersistenceFormatException {
        insightCards.getChildren().clear();
        InsightPersistenceService insightStore = new InsightPersistenceService(
                InsightPersistenceService.DEFAULT_INSIGHTS_PATH);
        InsightRecord[] records = insightStore.loadAll();
        if (records.length == 0) {
            insightCards.getChildren().add(emptyCard(
                    "No insights yet. Run an assessment to detect financial insights."));
            return;
        }
        int from = Math.max(0, records.length - 10);
        for (int i = records.length - 1; i >= from; i--) {
            InsightRecord insight = records[i];
            Label title = new Label(insight.getFingerprint().getCategory()
                    + " · " + insight.getSeverity()
                    + " · " + insight.getLifecycle());
            title.getStyleClass().add("tx-description");
            Label meta = new Label(insight.getInsightId()
                    + " · occurrence " + insight.getOccurrenceNumber()
                    + " · " + insight.getTriggerTimestamp());
            meta.getStyleClass().add("tx-meta");
            meta.setWrapText(true);
            VBox card = new VBox(4, title, meta);
            card.getStyleClass().add("tx-card");
            insightCards.getChildren().add(card);
        }
    }

    // ------------------------------------------------------------------
    // Action plans
    // ------------------------------------------------------------------

    private void renderPlans() throws IOException,
            com.errorocc8.smartsttudentbudgettracker.advisor.storage.codec.PersistenceFormatException {
        planCards.getChildren().clear();
        ActionPlanFileStore planStore = new ActionPlanFileStore(
                ActionPlanFileStore.DEFAULT_ACTION_PLANS_PATH);
        ActionPlanFileStore.Snapshot[] plans = planStore.loadAll();
        if (plans.length == 0) {
            planCards.getChildren().add(emptyCard(
                    "No action plans yet. Eligible insights generate Draft plans automatically."));
            return;
        }
        for (ActionPlanFileStore.Snapshot plan : plans) {
            planCards.getChildren().add(planCard(plan));
        }
    }

    private VBox planCard(ActionPlanFileStore.Snapshot plan) {
        Label title = new Label(plan.request.actionType() + " · " + plan.lifecycle
                + " · owner " + plan.request.ownerModule());
        title.getStyleClass().add("tx-description");
        Label meta = new Label("Key: (" + plan.insightFamilyId + ", "
                + plan.assessmentPeriod + ")");
        meta.getStyleClass().add("tx-meta");
        meta.setWrapText(true);

        StringBuilder outcome = new StringBuilder();
        if (plan.dispatchUnresolved) {
            outcome.append("Dispatch attempt unresolved — query the original ActionID (")
                    .append(plan.request.actionId())
                    .append(") before creating a new action.");
        } else if (plan.latestResponse != null) {
            outcome.append("Last response: ").append(plan.latestResponse.responseCode())
                    .append(" / execution ").append(plan.latestResponse.executionStatus());
            if (plan.latestResponse.detail() != null
                    && !plan.latestResponse.detail().isBlank()) {
                outcome.append(" — ").append(plan.latestResponse.detail());
            }
        } else {
            outcome.append("Not dispatched yet.");
        }
        Label status = new Label(outcome.toString());
        status.getStyleClass().add("tx-meta");
        status.setWrapText(true);

        VBox card = new VBox(4, title, meta, status);
        card.getStyleClass().add("tx-card");

        // Confirm-and-dispatch for Draft plans: CR11-C explicit confirmation
        // modal, R-05 expiry guard and the owner's authoritative result are
        // handled by the production dispatch service.
        if (plan.lifecycle == com.errorocc8.smartsttudentbudgettracker.advisor.action
                .ActionPlanLifecycle.DRAFT) {
            Button dispatch = new Button("Review & Dispatch");
            dispatch.getStyleClass().add("link-button");
            String familyId = plan.insightFamilyId;
            String period = plan.assessmentPeriod;
            String actionType = plan.request.actionType();
            String owner = plan.request.ownerModule();
            dispatch.setOnAction(event -> confirmAndDispatchDraft(
                    familyId, period, actionType, owner));
            card.getChildren().add(dispatch);
        }
        return card;
    }

    /**
     * CR11-C confirmation flow for one Draft Action Plan. The user supplies
     * the concrete payload values (target/category, amount) before any
     * financial execution; the owner feature validates and executes, and
     * its authoritative response is disclosed verbatim - including
     * rejection, failure or unavailability.
     */
    private void confirmAndDispatchDraft(String familyId, String period,
            String actionType, String owner) {
        TextField value1 = new TextField();
        TextField value2 = new TextField();

        String firstLabel = switch (actionType) {
            case "SAVINGS-TRANSFER-PROPOSED" -> "Target ID";
            case "BUDGET-ADJUST-PROPOSED", "SPEND-CAP-PROPOSED",
                 "BUDGET-SET-PROPOSED" -> "Transaction / budget category ID";
            default -> "Reference ID";
        };
        String secondLabel = switch (actionType) {
            case "SAVINGS-TRANSFER-PROPOSED" -> "Amount to allocate (RM)";
            case "SPEND-CAP-PROPOSED", "BUDGET-SET-PROPOSED" -> "New budget amount (RM)";
            case "BUDGET-ADJUST-PROPOSED" -> "Adjustment (+/- RM)";
            default -> "Amount (RM)";
        };
        value1.setPromptText(firstLabel);
        value2.setPromptText(secondLabel);

        if (!Fx.form("Confirm Action Plan - " + actionType)
                .addNote("Owner module: " + owner + ". The owning feature will"
                        + " validate and execute this change; its result is"
                        + " reported verbatim (rejections and failures are"
                        + " disclosed, never hidden).")
                .add(Fx.field(firstLabel, value1))
                .add(Fx.field(secondLabel, value2))
                .show()) {
            return;
        }
        try {
            String id = value1.getText() == null ? "" : value1.getText().trim();
            String amt = value2.getText() == null ? "" : value2.getText().trim();
            if (id.isEmpty() || amt.isEmpty()) {
                Fx.showError("Both values are required before dispatch.", null);
                return;
            }
            String payload = switch (actionType) {
                case "SAVINGS-TRANSFER-PROPOSED" ->
                        "targetId=" + id + ";amount=" + amt;
                case "BUDGET-ADJUST-PROPOSED" ->
                        payloadForBudgetAdjust(id, amt);
                case "SPEND-CAP-PROPOSED" ->
                        "transactionCategoryId=" + id + ";amount=" + amt;
                case "BUDGET-SET-PROPOSED" ->
                        "categoryId=" + id + ";amount=" + amt;
                default -> "reference=" + id + ";amount=" + amt;
            };
            if (payload == null) {
                return; // error already shown for malformed budget payload
            }
            if (!Fx.confirm("Dispatch this " + actionType + " to " + owner
                    + " with payload: " + payload + ". The owning feature"
                    + " will execute the change on its own records.",
                    "CR11-C Confirmation")) {
                return;
            }
            var response = backend.f3Lifecycle.getProductionActionDispatchService()
                    .confirmAndDispatch(familyId, period, payload, null);
            Fx.info("Owner response: " + response.responseCode() + " / "
                    + response.executionStatus()
                    + (response.detail() == null ? "" : " - " + response.detail()),
                    "Dispatch Result");
            app.refreshAll();
        } catch (Exception failure) {
            Fx.showError("The dispatch could not be completed: " + failure, failure);
        }
    }

    /**
     * Budget adjust needs the F2 period id for the current month; builds the
     * executor payload. Shows an error and returns null for malformed input.
     */
    private String payloadForBudgetAdjust(String categoryIdOrTxId, String amountText) {
        try {
            Fx.parseAmount(amountText);
        } catch (NumberFormatException malformed) {
            Fx.showError("Enter a valid adjustment amount, e.g. 50.00 or -20.00.", malformed);
            return null;
        }
        var periods = backend.budgetPlanner.getPeriods().all();
        String periodId = null;
        java.time.YearMonth current = java.time.YearMonth.now();
        for (var p : periods) {
            if (current.toString().equals(p.getYearMonth())) {
                periodId = p.getId();
                break;
            }
        }
        if (periodId == null) {
            Fx.showError("No active budget period exists for " + current
                    + "; create one in the Budget Planner first.", null);
            return null;
        }
        return "periodId=" + periodId + ";categoryId=" + categoryIdOrTxId
                + ";delta=" + amountText;
    }

    // ------------------------------------------------------------------
    // Assessment history (published snapshots)
    // ------------------------------------------------------------------

    private void renderHistory() {
        historyCards.getChildren().clear();
        Feature3ApplicationLifecycle lifecycle = backend.f3Lifecycle;
        PersistedAssessmentRecord[] published = lifecycle.getPublishedAssessments();
        if (published == null || published.length == 0) {
            historyCards.getChildren().add(emptyCard(
                    "No published assessments yet. Run an assessment in the History tab."));
            return;
        }
        for (PersistedAssessmentRecord record : published) {
            historyCards.getChildren().add(historyCard(record));
        }
    }

    private VBox historyCard(PersistedAssessmentRecord record) {
        Label title = new Label(record.getAssessmentId());
        title.getStyleClass().add("tx-description");
        var result = record.getResult();
        String summary = result == null ? "Assessment result unavailable."
                : "FHS " + (result.getFhsValue() == null ? "—"
                        : result.getFhsValue().setScale(1, RoundingMode.HALF_UP))
                        + " (" + result.getFhsStatus() + ")";
        Label meta = new Label(summary);
        meta.getStyleClass().add("tx-meta");
        VBox card = new VBox(4, title, meta);
        card.getStyleClass().add("tx-card");
        return card;
    }

    private VBox emptyCard(String message) {
        Label empty = new Label(message);
        empty.getStyleClass().add("empty-state");
        empty.setWrapText(true);
        VBox card = new VBox(empty);
        card.getStyleClass().add("tx-card");
        return card;
    }
}
