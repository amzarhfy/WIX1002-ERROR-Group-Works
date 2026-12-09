package com.errorocc8.smartsttudentbudgettracker.frontend;

import java.time.YearMonth;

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

import com.errorocc8.smartsttudentbudgettracker.advisor.application.AdvisoryFacade;
import com.errorocc8.smartsttudentbudgettracker.advisor.application.AdvisoryGuidanceRequest;
import com.errorocc8.smartsttudentbudgettracker.advisor.application.AdvisoryGuidanceResult;
import com.errorocc8.smartsttudentbudgettracker.advisor.application.AdvisoryRequest;
import com.errorocc8.smartsttudentbudgettracker.advisor.application.Feature3ApplicationLifecycle;
import com.errorocc8.smartsttudentbudgettracker.advisor.application.InsightEvaluationService;
import com.errorocc8.smartsttudentbudgettracker.advisor.domain.assessment.FinancialAssessmentResult;
import com.errorocc8.smartsttudentbudgettracker.advisor.domain.common.FhsStatus;
import com.errorocc8.smartsttudentbudgettracker.advisor.storage.persistence.DataPeriod;
import com.errorocc8.smartsttudentbudgettracker.model.FinancialSummary;

/**
 * History / Settings: monthly financial summary history, category mapping
 * history, the Feature 3 health assessment (in-memory, publication is
 * fail-closed pending C-4) and the AI advisor chat with disclosed fallback.
 */
public class HistoryView extends VBox {

    private final AppLauncher.Backend backend;
    private final BudgetTrackerApp app;
    private final AdvisoryFacade facade;
    private final Feature3ApplicationLifecycle lifecycle;

    private String guidanceSessionId;
    private final VBox summaryCards = new VBox(8);
    private final VBox mappingCards = new VBox(8);
    private final Label fhsLabel = new Label("Financial Health Score: not yet assessed");
    private final VBox chatArea = new VBox(8);
    private final TextField questionField = new TextField();
    private final ComboBox<String> consentBox = new ComboBox<>();

    public HistoryView(AppLauncher.Backend backend, BudgetTrackerApp app) {
        this.backend = backend;
        this.app = app;
        this.facade = backend.advisoryFacade;
        this.lifecycle = backend.f3Lifecycle;
        setSpacing(14);
        setPadding(new Insets(16, 20, 16, 20));

        consentBox.getItems().addAll(
                "Private: don't use my education level",
                "Use education level: Beginner",
                "Use education level: Intermediate",
                "Use education level: Advanced");
        consentBox.getSelectionModel().selectFirst();

        ScrollPane scroll = new ScrollPane(buildContent());
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().add(scroll);
    }

    private VBox buildContent() {
        VBox content = new VBox(12);
        content.setFillWidth(true);

        // --- Monthly summary history ---
        Label summaryHeader = new Label("MONTHLY SUMMARY");
        summaryHeader.getStyleClass().add("section-header");
        summaryCards.setFillWidth(true);

        // --- Mapping history ---
        Label mappingHeader = new Label("CATEGORY MAPPING HISTORY");
        mappingHeader.getStyleClass().add("section-header");
        mappingCards.setFillWidth(true);

        // --- Assessment ---
        Label assessmentHeader = new Label("FINANCIAL ASSESSMENT");
        assessmentHeader.getStyleClass().add("section-header");
        fhsLabel.getStyleClass().add("text-title");
        ComboBox<String> monthBox = new ComboBox<>();
        YearMonth now = YearMonth.now();
        for (int back = 0; back < 6; back++) {
            monthBox.getItems().add(now.minusMonths(back).toString());
        }
        monthBox.getSelectionModel().selectFirst();
        Button assess = new Button("Run Assessment");
        assess.setOnAction(event -> runAssessment(monthBox.getValue()));
        HBox assessRow = new HBox(8, monthBox, assess);
        assessRow.setAlignment(Pos.CENTER_LEFT);

        // --- AI advisor chat ---
        Label chatHeader = new Label("AI ADVISOR");
        chatHeader.getStyleClass().add("section-header");
        chatArea.setFillWidth(true);
        Label chatIntro = new Label("Ask a financial question, e.g. \"How can I spend less on food?\"");
        chatIntro.getStyleClass().add("text-muted");
        chatIntro.setWrapText(true);
        chatArea.getChildren().add(chatIntro);

        HBox askRow = new HBox(8, consentBox, questionField);
        Button send = new Button("Ask");
        send.setOnAction(event -> sendQuestion());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox.setHgrow(questionField, Priority.ALWAYS);
        askRow.getChildren().addAll(spacer, send);
        askRow.setAlignment(Pos.CENTER_LEFT);

        content.getChildren().addAll(
                summaryHeader, summaryCards,
                mappingHeader, mappingCards,
                assessmentHeader, assessRow, fhsLabel,
                chatHeader, chatArea, askRow);
        return content;
    }

    /** Rebuilds summary, mapping history and resets the assessment label. */
    public void refresh() {
        try {
            renderSummaries();
            renderMappings();
        } catch (Exception failure) {
            Fx.showError("History data could not be loaded.", failure);
        }
    }

    private void renderSummaries() {
        summaryCards.getChildren().clear();
        YearMonth[] months = backend.accountBook.getAvailableMonths(YearMonth.now());
        int shown = 0;
        for (int i = months.length - 1; i >= 0 && shown < 6; i--, shown++) {
            YearMonth month = months[i];
            FinancialSummary summary =
                    backend.summary.calculate(month, backend.transactions.getAll());
            summaryCards.getChildren().add(summaryCard(month, summary));
        }
        if (shown == 0) {
            Label empty = new Label("No monthly history yet.");
            empty.getStyleClass().add("empty-state");
            summaryCards.getChildren().add(empty);
        }
    }

    private VBox summaryCard(YearMonth month, FinancialSummary summary) {
        Label title = new Label(month.toString());
        title.getStyleClass().add("tx-description");
        boolean positive = summary.netCashFlow().signum() >= 0;
        Label ncf = new Label("NCF " + Fx.myr(summary.netCashFlow()));
        ncf.getStyleClass().add(positive ? "amount-in" : "amount-out");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label meta = new Label("In " + Fx.myr(summary.totalIncome())
                + " · Out " + Fx.myr(summary.grossExpenses())
                + " · Refunds " + Fx.myr(summary.refundReceived()));
        meta.getStyleClass().add("tx-meta");
        HBox row = new HBox(8, title, spacer, ncf);
        row.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(4, row, meta);
        card.getStyleClass().add("tx-card");
        return card;
    }

    private void renderMappings() {
        mappingCards.getChildren().clear();
        var mappings = backend.budgetPlanner.getMappings();
        int count = mappings.getCount();
        var records = mappings.snapshot(new com.errorocc8.smartsttudentbudgettracker
                .budgetplanner.model.CategoryMapping[count]);
        if (records.length == 0) {
            Label empty = new Label("No category mappings defined yet.");
            empty.getStyleClass().add("empty-state");
            mappingCards.getChildren().add(empty);
            return;
        }
        for (var mapping : records) {
            Label line = new Label(mapping.getTransactionCategoryId() + " → "
                    + mapping.getBudgetCategoryId()
                    + (mapping.getActiveTo() == null ? "  (active)" : "  (historical)"));
            line.getStyleClass().add("tx-meta");
            VBox card = new VBox(line);
            card.getStyleClass().add("tx-card");
            mappingCards.getChildren().add(card);
        }
    }

    // ------------------------------------------------------------------
    // Assessment
    // ------------------------------------------------------------------

    /** Full assessment via the facade; rendered in memory only (C-4 gate). */
    private void runAssessment(String yearMonthText) {
        try {
            YearMonth month = YearMonth.parse(yearMonthText);
            // Caller-owned F2 period mapping (CR-03): resolve the budget
            // period for the month first. When none exists there is no budget
            // evidence for F2 period-scoped families - disclose that honestly
            // instead of sending a blank id to the facade.
            var budgetPeriod = backend.budgetPlanner.getPeriods()
                    .findByYearMonth(month.toString());
            if (budgetPeriod == null) {
                Fx.info("No budget period exists for " + month
                        + ".\n\nCreate one in the Budget Planner first, or run "
                        + "the assessment for a month that has budget data.",
                        "Assessment Unavailable");
                return;
            }
            AdvisoryRequest request = new AdvisoryRequest(new DataPeriod(month, month),
                    m -> budgetPeriod.getId());
            InsightEvaluationService insights = lifecycle.getInsightEvaluationService();
            var outcome = facade.requestFullAssessment(request, insights,
                    java.time.Instant.now(), null);
            if (!outcome.isScored()) {
                Fx.info("The assessment could not be completed at stage '"
                        + outcome.failedStage() + "':\n" + outcome.failureReason()
                        + "\n\nTip: record more income and expense data first.",
                        "Assessment Incomplete");
                return;
            }
            renderResult(outcome.result());
        } catch (Exception failure) {
            Fx.showError("The assessment could not be run: " + failure.getMessage(), failure);
        }
    }

    private void renderResult(FinancialAssessmentResult result) {
        FhsStatus status = result.getFhsStatus();
        fhsLabel.setText("Financial Health Score: "
                + (result.getFhsValue() == null ? "—"
                        : result.getFhsValue().setScale(1, java.math.RoundingMode.HALF_UP))
                + "  (" + status + ")");
        for (int i = 0; i < result.getDomainCount(); i++) {
            var domain = result.getDomains()[i];
            Label line = new Label(domain.getDomain() + ": "
                    + (domain.getDomainScore() == null ? "—"
                            : domain.getDomainScore().setScale(1, java.math.RoundingMode.HALF_UP))
                    + " · " + domain.getStatus()
                    + " · " + domain.getCoverageDisplay());
            line.getStyleClass().add("tx-meta");
            VBox card = new VBox(line);
            card.getStyleClass().add("tx-card");
            chatArea.getChildren().add(card);
        }
    }

    // ------------------------------------------------------------------
    // AI advisor
    // ------------------------------------------------------------------

    private void sendQuestion() {
        String query = questionField.getText();
        if (query == null || query.isBlank()) {
            return;
        }
        questionField.setDisable(true);
        try {
            if (guidanceSessionId == null) {
                guidanceSessionId = facade.startGuidanceSession();
                appendChat("[session started]", "text-muted");
            }
            boolean consent = consentBox.getSelectionModel().getSelectedIndex() > 0;
            String level = consent
                    ? String.valueOf(consentBox.getValue()).replace("Use education level: ", "")
                    : null;
            AdvisoryGuidanceResult reply = facade.requestGuidance(new AdvisoryGuidanceRequest(
                    guidanceSessionId, query.trim(), consent, level, null));
            switch (reply.outcome()) {
                case ANSWERED -> appendChat(reply.message(), "tx-description");
                case REJECTED_OUT_OF_SCOPE -> appendChat(
                        "That question is outside the scope of this advisor. " + reply.message(),
                        "text-muted");
                case FALLBACK_AI_UNAVAILABLE -> appendChat(
                        "[AI advisor unavailable — core features continue to work] "
                                + reply.message(), "text-muted");
                default -> appendChat(
                        "[The advisory reply could not be displayed. Please try again later.] "
                                + reply.message(), "text-muted");
            }
        } catch (Exception failure) {
            Fx.showError("The advisory question could not be sent: " + failure.getMessage(), failure);
        } finally {
            questionField.setDisable(false);
        }
    }

    private void appendChat(String text, String styleClass) {
        Label bubble = new Label(text);
        bubble.setWrapText(true);
        bubble.getStyleClass().add(styleClass);
        VBox card = new VBox(bubble);
        card.getStyleClass().add("tx-card");
        card.setMaxWidth(Double.MAX_VALUE);
        chatArea.getChildren().add(card);
    }
}
