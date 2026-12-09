package com.errorocc8.smartsttudentbudgettracker.frontend;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.errorocc8.smartsttudentbudgettracker.model.FinancialSummary;
import com.errorocc8.smartsttudentbudgettracker.model.Transaction;

/**
 * Home / Dashboard: gradient hero balance card, four circular quick-action
 * buttons (Transaction, Savings, Debt, Adjustment) and a scrollable recent
 * transactions list. All figures come from the backend summary service.
 */
public class HomeView extends VBox {

    private final AppLauncher.Backend backend;
    private final BudgetTrackerApp app;
    private final Label balanceLabel = new Label("RM 0.00");
    private final Label incomeLabel = new Label("—");
    private final Label expenseLabel = new Label("—");
    private final Label ncfLabel = new Label("—");
    private final Label savingsLabel = new Label("—");
    private final VBox recentList = new VBox(8);

    public HomeView(AppLauncher.Backend backend, BudgetTrackerApp app) {
        this.backend = backend;
        this.app = app;
        setSpacing(14);
        setPadding(new javafx.geometry.Insets(12, 16, 12, 16));

        getChildren().addAll(
                buildHeroCard(),
                buildQuickActions(),
                buildRecentSection());
    }

    private VBox buildHeroCard() {
        Label greeting = new Label("Available Balance");
        greeting.getStyleClass().add("hero-label");
        balanceLabel.getStyleClass().add("hero-balance");

        HBox chips = new HBox(8);
        chips.getStyleClass().add("chip-row");
        Label incomeChip = new Label("In " + "\u2191");
        Label expenseChip = new Label("Out " + "\u2193");
        incomeChip.getStyleClass().add("hero-chip");
        expenseChip.getStyleClass().add("hero-chip");
        chips.getChildren().addAll(incomeChip, expenseChip);

        VBox hero = new VBox(8, greeting, balanceLabel, chips);
        hero.getStyleClass().add("hero-card");
        return hero;
    }

    private HBox buildQuickActions() {
        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER);
        row.getChildren().addAll(
                quickAction("\u2795", "Transaction", () -> TransactionsView.showAddDialog(app, backend)),
                quickAction("\uD83D\uDCB0", "Savings", () -> app.showSavingsDebt()),
                quickAction("\uD83C\uDCCD", "Debt", () -> app.showSavingsDebt()),
                quickAction("\u2696", "Adjust", () -> SavingsDebtView.showAdjustDialog(backend, app)));
        return row;
    }

    private VBox quickAction(String icon, String label, Runnable action) {
        Button button = new Button(icon);
        button.getStyleClass().add("quick-action");
        button.setOnAction(event -> action.run());
        Label text = new Label(label);
        text.getStyleClass().add("quick-action-label");
        VBox box = new VBox(6, button, text);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private VBox buildRecentSection() {
        Label header = new Label("RECENT TRANSACTIONS");
        header.getStyleClass().add("section-header");
        recentList.setFillWidth(true);
        ScrollPane scroll = new ScrollPane(recentList);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        VBox section = new VBox(8, header, scroll);
        VBox.setVgrow(section, Priority.ALWAYS);
        return section;
    }

    /** Pulls the month summary and the newest transactions from the backend. */
    public void refresh() {
        try {
            YearMonth current = YearMonth.now();
            FinancialSummary summary =
                    backend.summary.calculate(current, backend.transactions.getAll());
            balanceLabel.setText(Fx.myrGrouped(summary.availableBalance()));
            incomeLabel.setText(Fx.myr(summary.totalIncome()));
            expenseLabel.setText(Fx.myr(summary.grossExpenses()));
            ncfLabel.setText(Fx.myr(summary.netCashFlow()));
            savingsLabel.setText(Fx.myr(summary.totalActualSavings()));

            // Keep the hero chips informative: this month's income/outgo.
            incomeChipText(incomeLabel);
            expenseChipText(expenseLabel);

            recentList.getChildren().clear();
            Transaction[] all = backend.transactions.getAll();
            int shown = 0;
            for (int i = all.length - 1; i >= 0 && shown < 8; i--) {
                recentList.getChildren().add(TxCards.txCard(all[i], backend));
                shown++;
            }
            if (shown == 0) {
                Label empty = new Label("No transactions yet. Tap + to add your first one.");
                empty.getStyleClass().add("empty-state");
                empty.setMaxWidth(Double.MAX_VALUE);
                recentList.getChildren().add(empty);
            }
        } catch (Exception failure) {
            Fx.showError("The dashboard could not be refreshed.", failure);
        }
    }

    private void incomeChipText(Label chip) {
        chip.setText("In " + incomeLabel.getText());
    }

    private void expenseChipText(Label chip) {
        chip.setText("Out " + expenseLabel.getText());
    }
}
