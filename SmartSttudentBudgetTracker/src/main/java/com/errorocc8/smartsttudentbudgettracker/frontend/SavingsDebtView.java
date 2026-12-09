package com.errorocc8.smartsttudentbudgettracker.frontend;

import java.math.BigDecimal;
import java.time.LocalDate;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.errorocc8.smartsttudentbudgettracker.model.AdjustmentBucket;
import com.errorocc8.smartsttudentbudgettracker.model.SavingsTarget;

/**
 * Savings &amp; Debt Management: progress-bar cards for Emergency,
 * Unallocated and each Custom Saving Target, debt accounts with
 * outstanding amounts, and the financial adjustment log. All balances,
 * achievements and arrears come from the backend.
 */
public class SavingsDebtView extends VBox {

    private final AppLauncher.Backend backend;
    private final BudgetTrackerApp app;
    private final VBox targetCards = new VBox(10);
    private final VBox debtCards = new VBox(10);
    private final VBox adjustmentCards = new VBox(8);

    public SavingsDebtView(AppLauncher.Backend backend, BudgetTrackerApp app) {
        this.backend = backend;
        this.app = app;
        setSpacing(10);
        setPadding(new Insets(12, 16, 12, 16));

        Label savingsHeader = new Label("SAVINGS TARGETS");
        savingsHeader.getStyleClass().add("section-header");
        targetCards.setFillWidth(true);

        Label debtHeader = new Label("DEBT ACCOUNTS");
        debtHeader.getStyleClass().add("section-header");
        debtCards.setFillWidth(true);

        Label adjustmentHeader = new Label("ADJUSTMENT LOG");
        adjustmentHeader.getStyleClass().add("section-header");
        adjustmentCards.setFillWidth(true);

        ScrollPane scroll = new ScrollPane(new VBox(12,
                savingsHeader, targetCards,
                debtHeader, debtCards,
                adjustmentHeader, adjustmentCards));
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        HBox toolbar = new HBox(8);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        Button newTarget = new Button("+ Target");
        newTarget.setOnAction(event -> showNewTargetDialog());
        Button adjust = new Button("Adjust");
        adjust.getStyleClass().add("button-secondary");
        adjust.setOnAction(event -> showAdjustDialog(backend, app));
        Button newDebt = new Button("+ Debt");
        newDebt.getStyleClass().add("button-secondary");
        newDebt.setOnAction(event -> showNewDebtDialog());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        toolbar.getChildren().addAll(newTarget, newDebt, spacer, adjust);

        getChildren().addAll(toolbar, scroll);
    }

    /** Reloads savings progress, debt accounts and adjustments from the backend. */
    public void refresh() {
        try {
            renderSavings();
            renderDebt();
            renderAdjustments();
        } catch (Exception failure) {
            Fx.showError("Savings and debt data could not be loaded.", failure);
        }
    }

    // ------------------------------------------------------------------
    // Savings
    // ------------------------------------------------------------------

    private void renderSavings() {
        targetCards.getChildren().clear();
        BigDecimal emergency = backend.savings.getEmergencyBalance();
        BigDecimal unallocated = backend.savings.getUnallocatedBalance();
        BigDecimal total = backend.savings.getTotalActualSavings();

        targetCards.getChildren().add(
                progressCard("\uD83D\uDEA8", "Emergency Savings", emergency, total.signum() == 0
                        ? BigDecimal.ZERO : emergency, true));
        targetCards.getChildren().add(
                progressCard("\uD83D\uDCB0", "Unallocated Savings", unallocated, unallocated, true));

        SavingsTarget[] targets = backend.savings.getTargets();
        for (SavingsTarget target : targets) {
            if (!target.active()) {
                continue;
            }
            BigDecimal balance = backend.savings.getTargetBalance(target.id());
            targetCards.getChildren().add(progressCard(
                    "\uD83C\uDFAF", target.name(), balance, target.targetAmount(), false));
            Label achievement = new Label("Achievement: "
                    + backend.savings.getTargetAchievementPercent(target.id())
                            .setScale(1, java.math.RoundingMode.HALF_UP) + "%  ·  Remaining: "
                    + Fx.myr(backend.savings.getTargetRemaining(target.id())));
            achievement.getStyleClass().add("tx-meta");
            achievement.setPadding(new Insets(-6, 0, 0, 4));
            targetCards.getChildren().add(achievement);
        }
    }

    /** One progress-bar card: icon, name, balance and RM target, styled bar. */
    private VBox progressCard(String icon, String title, BigDecimal balance,
            BigDecimal targetOrBalance, boolean blueBar) {
        Label iconLabel = new Label(icon);
        iconLabel.getStyleClass().add("tx-icon-circle");
        HBox iconBox = new HBox(iconLabel);
        iconBox.setAlignment(Pos.CENTER);

        Label name = new Label(title);
        name.getStyleClass().add("tx-description");

        ProgressBar bar = new ProgressBar(determineProgress(balance, targetOrBalance));
        bar.setMaxWidth(Double.MAX_VALUE);
        if (blueBar) {
            bar.getStyleClass().add("progress-bar-blue");
        }

        Label amounts = new Label(Fx.myr(balance)
                + (blueBar ? "" : "  of  " + Fx.myr(targetOrBalance)));
        amounts.getStyleClass().add("tx-meta");

        VBox textColumn = new VBox(4, name, bar, amounts);
        HBox.setHgrow(textColumn, Priority.ALWAYS);

        HBox row = new HBox(12, iconBox, textColumn);
        row.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(row);
        card.getStyleClass().add("tx-card");
        return card;
    }

    private double determineProgress(BigDecimal balance, BigDecimal target) {
        if (target == null || target.signum() <= 0) {
            return 0;
        }
        double ratio = balance.doubleValue() / target.doubleValue();
        return Math.max(0, Math.min(1, ratio));
    }

    private void showNewTargetDialog() {
        TextField name = new TextField();
        name.setPromptText("e.g. New Laptop");
        TextField amount = new TextField();
        amount.setPromptText("0.00");
        if (!Fx.form("New Saving Target")
                .add(Fx.field("Target name", name))
                .add(Fx.field("Target amount (RM)", amount))
                .show()) {
            return;
        }
        try {
            backend.savings.createTarget(name.getText().trim(),
                    Fx.parseAmount(amount.getText()));
            app.refreshAll();
        } catch (Exception failure) {
            Fx.showError("The saving target could not be created: " + failure.getMessage(), failure);
        }
    }

    // ------------------------------------------------------------------
    // Adjustments
    // ------------------------------------------------------------------

    private void renderAdjustments() {
        adjustmentCards.getChildren().clear();
        var adjustments = backend.adjustments.getAll();
        if (adjustments.length == 0) {
            Label empty = new Label("No adjustments recorded.");
            empty.getStyleClass().add("empty-state");
            adjustmentCards.getChildren().add(empty);
            return;
        }
        for (var adjustment : adjustments) {
            Label title = new Label(adjustment.date() + " — " + adjustment.reason());
            title.getStyleClass().add("tx-description");
            VBox card = new VBox(2, title);
            card.getStyleClass().add("tx-card");
            adjustmentCards.getChildren().add(card);
        }
    }

    /** Financial Adjustment form: cash or savings buckets, backend-validated. */
    static void showAdjustDialog(AppLauncher.Backend backend, BudgetTrackerApp app) {
        ComboBox<String> bucketBox = new ComboBox<>();
        bucketBox.getItems().addAll("Available Balance", "Savings");
        bucketBox.getSelectionModel().selectFirst();
        TextField amount = new TextField();
        amount.setPromptText("e.g. 50.00 or -20.00");
        TextField reason = new TextField();
        reason.setPromptText("e.g. Counted cash on hand");

        if (!Fx.form("Financial Adjustment")
                .addNote("Corrections to the current financial position. "
                        + "Recorded on today's date; history is not rewritten.")
                .add(Fx.field("Bucket", bucketBox))
                .add(Fx.field("Amount (negative reduces)", amount))
                .add(Fx.field("Reason", reason))
                .show()) {
            return;
        }
        try {
            BigDecimal delta = new BigDecimal(amount.getText().trim().replace(",", ""));
            boolean confirmed = Fx.confirm("Apply adjustment of " + delta.toPlainString()
                    + " RM to " + bucketBox.getValue() + "?", "Confirm Adjustment");
            if (!confirmed) {
                return;
            }
            if ("Available Balance".equals(bucketBox.getValue())) {
                backend.adjustments.adjustAvailable(delta, reason.getText().trim(),
                        null, LocalDate.now(), backend.transactions.getAll(), true);
            } else {
                backend.adjustments.adjustSavings(
                        new com.errorocc8.smartsttudentbudgettracker.model.AdjustmentEntry[] {
                                new com.errorocc8.smartsttudentbudgettracker.model.AdjustmentEntry(
                                        AdjustmentBucket.UNALLOCATED_SAVINGS, null, delta) },
                        reason.getText().trim(), null, LocalDate.now(), true);
            }
            app.refreshAll();
        } catch (Exception failure) {
            Fx.showError("The adjustment was not applied: " + failure.getMessage(), failure);
        }
    }

    // ------------------------------------------------------------------
    // Debt
    // ------------------------------------------------------------------

    private void renderDebt() {
        debtCards.getChildren().clear();
        var accounts = backend.debtAccounts.getAll();
        if (accounts.length == 0) {
            Label empty = new Label("No debt accounts. Tap + Debt to add one.");
            empty.getStyleClass().add("empty-state");
            debtCards.getChildren().add(empty);
            return;
        }
        for (var account : accounts) {
            debtCards.getChildren().add(debtCard(account));
        }
    }

    private VBox debtCard(com.errorocc8.smartsttudentbudgettracker.model.DebtAccount account) {
        Label name = new Label(account.accountName());
        name.getStyleClass().add("tx-description");

        Label category = new Label(account.category() + " · " + account.status());
        category.getStyleClass().add("tx-meta");

        Label outstanding = new Label(Fx.myr(account.currentOutstanding()));
        outstanding.getStyleClass().add("amount-out");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button update = new Button("Update");
        update.getStyleClass().add("link-button");
        update.setOnAction(event -> showUpdateOutstandingDialog(account));

        HBox row = new HBox(12, name, category, spacer, outstanding, update);
        row.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(row);
        card.getStyleClass().add("tx-card");
        return card;
    }

    private void showNewDebtDialog() {
        ComboBox<String> categoryBox = new ComboBox<>();
        for (com.errorocc8.smartsttudentbudgettracker.model.DebtCategory category
                : com.errorocc8.smartsttudentbudgettracker.model.DebtCategory.values()) {
            categoryBox.getItems().add(category.name());
        }
        categoryBox.getSelectionModel().selectFirst();
        TextField name = new TextField();
        name.setPromptText("e.g. PTPTN");
        TextField outstanding = new TextField();
        outstanding.setPromptText("0.00");

        if (!Fx.form("New Debt Account")
                .add(Fx.field("Category", categoryBox))
                .add(Fx.field("Account name", name))
                .add(Fx.field("Outstanding (RM)", outstanding))
                .show()) {
            return;
        }
        try {
            backend.debtAccounts.create(
                    com.errorocc8.smartsttudentbudgettracker.model.DebtCategory
                            .valueOf(String.valueOf(categoryBox.getValue())),
                    name.getText().trim(), null,
                    Fx.parseAmount(outstanding.getText()), "initial entry",
                    LocalDate.now());
            app.refreshAll();
        } catch (Exception failure) {
            Fx.showError("The debt account could not be created: " + failure.getMessage(), failure);
        }
    }

    private void showUpdateOutstandingDialog(
            com.errorocc8.smartsttudentbudgettracker.model.DebtAccount account) {
        TextField amount = new TextField(account.currentOutstanding().toPlainString());
        TextField context = new TextField();
        context.setPromptText("e.g. verified against statement");
        if (!Fx.form("Update Outstanding — " + account.accountName())
                .add(Fx.field("New outstanding (RM)", amount))
                .add(Fx.field("Verification context", context))
                .show()) {
            return;
        }
        try {
            if (!Fx.confirm("Update outstanding debt for " + account.accountName()
                    + " to " + amount.getText().trim() + " RM?", "Confirm Update")) {
                return;
            }
            backend.debtAccounts.updateOutstanding(account.id(),
                    Fx.parseAmount(amount.getText()), context.getText().trim(), true,
                    LocalDate.now());
            app.refreshAll();
        } catch (Exception failure) {
            Fx.showError("The outstanding debt was not updated: " + failure.getMessage(), failure);
        }
    }
}
