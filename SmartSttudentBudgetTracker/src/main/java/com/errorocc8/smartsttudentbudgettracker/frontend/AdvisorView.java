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
        linkedId.setPromptText("optional F1 target id");

        if (!Fx.form("New Financial Goal")
                .add(Fx.field("Type", typeBox))
                .add(Fx.field("Title", title))
                .add(Fx.field("Target amount (RM)", amount))
                .add(Fx.field("Linked savings target ID", linkedId))
                .show()) {
            return;
        }
        try {
            BigDecimal target = Fx.parseAmount(amount.getText());
            if (target.signum() <= 0) {
                Fx.showError("The target amount must be above zero.", null);
                return;
            }
            String linked = linkedId.getText() == null ? "" : linkedId.getText().trim();
            goals.createGoal(GoalRecord.GoalType.valueOf(String.valueOf(typeBox.getValue())),
                    title.getText().trim(), target, linked.isEmpty() ? null : linked);
            app.refreshAll();
        } catch (Exception failure) {
            Fx.showError("The goal could not be created: " + failure.getMessage(), failure);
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
        Label title = new Label(plan.request.actionType() + " · " + plan.lifecycle);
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
        return card;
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
