package com.errorocc8.smartsttudentbudgettracker.frontend;

import java.math.BigDecimal;
import java.time.LocalDate;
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

import com.errorocc8.smartsttudentbudgettracker.model.Category;
import com.errorocc8.smartsttudentbudgettracker.model.PaymentMethod;
import com.errorocc8.smartsttudentbudgettracker.model.Transaction;
import com.errorocc8.smartsttudentbudgettracker.model.TransactionRole;
import com.errorocc8.smartsttudentbudgettracker.model.TransactionType;

/**
 * Account Book &amp; Transactions: filterable, paginated transaction cards
 * (month + type + search), add/edit-in-place and confirmed delete. Paging,
 * filtering and balances are computed by the backend.
 */
public class TransactionsView extends VBox {

    private static final int PAGE_SIZE = 10;

    private final AppLauncher.Backend backend;
    private final BudgetTrackerApp app;
    private final ComboBox<String> monthBox = new ComboBox<>();
    private final ComboBox<String> typeBox = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final VBox cardList = new VBox(8);
    private final Label pageInfo = new Label("");
    private int page = 1;

    public TransactionsView(AppLauncher.Backend backend, BudgetTrackerApp app) {
        this.backend = backend;
        this.app = app;
        setSpacing(14);
        setPadding(new Insets(16, 20, 16, 20));

        Button add = new Button("+  Add");
        add.getStyleClass().add("button");
        add.setOnAction(event -> showAddDialog(app, backend));

        Region toolbarGrow = new Region();
        HBox.setHgrow(toolbarGrow, Priority.ALWAYS);
        HBox toolbar = new HBox(8, add, toolbarGrow);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        typeBox.getItems().addAll("All", "INCOME", "EXPENSE");
        typeBox.getSelectionModel().selectFirst();
        searchField.setPromptText("Search description…");
        HBox.setHgrow(searchField, Priority.ALWAYS);

        HBox filters = new HBox(8, monthBox, typeBox);
        filters.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(monthBox, Priority.SOMETIMES);
        HBox.setHgrow(typeBox, Priority.SOMETIMES);

        monthBox.valueProperty().addListener((obs, old, val) -> { page = 1; refresh(); });
        typeBox.valueProperty().addListener((obs, old, val) -> { page = 1; refresh(); });
        searchField.textProperty().addListener((obs, old, val) -> { page = 1; refresh(); });

        Label header = new Label("ACCOUNT BOOK");
        header.getStyleClass().add("section-header");

        cardList.setFillWidth(true);
        ScrollPane scroll = new ScrollPane(cardList);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Button prev = navButton("\u2039", () -> { if (page > 1) { page--; refresh(); } });
        Button next = navButton("\u203A", () -> { page++; refresh(); });
        HBox pager = new HBox(12, prev, pageInfo, next);
        pager.setAlignment(Pos.CENTER);

        getChildren().addAll(toolbar, filters, searchField, header, scroll, pager);
    }

    private Button navButton(String glyph, Runnable action) {
        Button button = new Button(glyph);
        button.getStyleClass().add("button-secondary");
        button.setOnAction(event -> action.run());
        return button;
    }

    /** Rebuilds the month dropdown and renders the current page. */
    public void refresh() {
        refreshMonths();
        render();
    }

    private void refreshMonths() {
        String selected = monthBox.getValue();
        YearMonth[] months = backend.accountBook.getAvailableMonths(YearMonth.now());
        monthBox.getItems().setAll(monthLabels(months));
        if (selected != null && monthBox.getItems().contains(selected)) {
            monthBox.setValue(selected);
        } else {
            monthBox.setValue(months.length == 0
                    ? YearMonth.now().toString() : months[months.length - 1].toString());
        }
    }

    private List<String> monthLabels(YearMonth[] months) {
        List<String> labels = new ArrayList<>();
        for (int i = months.length - 1; i >= 0; i--) { // newest first (spec §6.6)
            labels.add(months[i].toString());
        }
        return labels;
    }

    /** Filters via the backend account book (month), plus type/search on cards. */
    private void render() {
        try {
            cardList.getChildren().clear();
            YearMonth month = YearMonth.parse(monthBox.getValue());
            Transaction[] monthTransactions = transactionsInMonth(month);
            String typeFilter = typeBox.getValue();
            String search = searchField.getText() == null ? "" : searchField.getText().toLowerCase();

            List<Transaction> filtered = new ArrayList<>();
            for (Transaction tx : monthTransactions) {
                if (!"All".equals(typeFilter)
                        && !typeFilter.equals(tx.getType().toString())) {
                    continue;
                }
                if (!search.isEmpty()
                        && !tx.getDescription().toLowerCase().contains(search)) {
                    continue;
                }
                filtered.add(tx);
            }

            int totalPages = Math.max(1, (filtered.size() + PAGE_SIZE - 1) / PAGE_SIZE);
            if (page > totalPages) {
                page = totalPages;
            }
            int start = (page - 1) * PAGE_SIZE;
            int end = Math.min(filtered.size(), start + PAGE_SIZE);

            if (filtered.isEmpty()) {
                Label empty = new Label("No transactions found for this month.");
                empty.getStyleClass().add("empty-state");
                empty.setMaxWidth(Double.MAX_VALUE);
                cardList.getChildren().add(empty);
            } else {
                for (int i = start; i < end; i++) {
                    cardList.getChildren().add(cardWithActions(filtered.get(i)));
                }
            }
            pageInfo.setText(page + " / " + totalPages);
        } catch (Exception failure) {
            Fx.showError("The transaction list could not be loaded.", failure);
        }
    }

    private Transaction[] transactionsInMonth(YearMonth month) {
        Transaction[] all = backend.transactions.getAll();
        List<Transaction> selected = new ArrayList<>();
        for (Transaction tx : all) {
            if (YearMonth.from(tx.getDate()).equals(month)) {
                selected.add(tx);
            }
        }
        return selected.toArray(new Transaction[0]);
    }

    /** One card plus tap-to-edit and delete buttons. */
    private VBox cardWithActions(Transaction tx) {
        boolean standard = tx.getRole() == TransactionRole.STANDARD;
        VBox card = TxCards.txCard(tx, backend);

        Button edit = new Button("Edit");
        edit.getStyleClass().add("link-button");
        edit.setVisible(standard);
        edit.setOnAction(event -> showEditDialog(tx));

        Button delete = new Button("Delete");
        delete.getStyleClass().add("link-button");
        delete.setVisible(standard);
        delete.setOnAction(event -> delete(tx));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(16, edit, delete, spacer);
        actions.setAlignment(Pos.CENTER_RIGHT);
        card.getChildren().add(actions);
        return card;
    }

    private void delete(Transaction tx) {
        if (!Fx.confirm("Delete transaction " + tx.getId() + " ("
                + Fx.myr(tx.getAmount()) + ")? This cannot be undone.", "Confirm Deletion")) {
            return;
        }
        try {
            backend.transactions.delete(tx.getId(), true);
            app.refreshAll();
        } catch (Exception failure) {
            Fx.showError("The transaction could not be deleted: " + failure.getMessage(), failure);
        }
    }

    // ------------------------------------------------------------------
    // Add / edit dialog (shared with Home quick action)
    // ------------------------------------------------------------------

    /** Modal add form; stacked full-width fields; backend validates all. */
    static void showAddDialog(BudgetTrackerApp app, AppLauncher.Backend backend) {
        TextField dateField = new TextField(LocalDate.now().toString());
        TextField descriptionField = new TextField();
        TextField amountField = new TextField();
        amountField.setPromptText("0.00");
        ComboBox<String> typeBox = new ComboBox<>();
        typeBox.getItems().addAll("INCOME", "EXPENSE");
        typeBox.getSelectionModel().select("EXPENSE");
        ComboBox<String> categoryBox = new ComboBox<>();
        ComboBox<String> methodBox = new ComboBox<>();
        methodBox.getItems().add("");
        for (PaymentMethod method : PaymentMethod.values()) {
            methodBox.getItems().add(method.name());
        }
        methodBox.getSelectionModel().selectFirst();

        Runnable repopulate = () -> {
            categoryBox.getItems().clear();
            boolean income = "INCOME".equals(typeBox.getValue());
            Category[] list = income
                    ? backend.categoryStore.getIncomeCategories(true)
                    : backend.categoryStore.getExpenseCategories(true);
            for (Category category : list) {
                categoryBox.getItems().add(category.getId() + " — " + category.getName());
            }
            if (!categoryBox.getItems().isEmpty()) {
                categoryBox.getSelectionModel().selectFirst();
            }
        };
        typeBox.valueProperty().addListener((obs, old, val) -> repopulate.run());
        repopulate.run();

        Fx.FormDialog dialog = Fx.form("Add Transaction")
                .add(Fx.field("Type", typeBox))
                .add(Fx.field("Date (YYYY-MM-DD)", dateField))
                .add(Fx.field("Description", descriptionField))
                .add(Fx.field("Amount (RM)", amountField))
                .add(Fx.field("Category", categoryBox))
                .add(Fx.field("Payment Method (optional)", methodBox));

        if (!dialog.show()) {
            return;
        }
        try {
            String categoryId = String.valueOf(categoryBox.getValue()).split(" — ")[0];
            backend.transactions.add(
                    LocalDate.parse(dateField.getText().trim()),
                    descriptionField.getText().trim(),
                    Fx.parseAmount(amountField.getText()),
                    "INCOME".equals(typeBox.getValue())
                            ? TransactionType.INCOME : TransactionType.EXPENSE,
                    categoryId,
                    methodBox.getSelectionModel().getSelectedIndex() == 0
                            ? null : PaymentMethod.valueOf(String.valueOf(methodBox.getValue())),
                    null, LocalDate.now());
            app.refreshAll();
        } catch (Exception failure) {
            Fx.showError("The transaction was not saved: " + failure.getMessage(), failure);
        }
    }

    /** Edit-in-place: prefilled form; the ID stays stable after editing. */
    private void showEditDialog(Transaction existing) {
        TextField dateField = new TextField(existing.getDate().toString());
        TextField descriptionField = new TextField(existing.getDescription());
        TextField amountField = new TextField(existing.getAmount().toPlainString());
        ComboBox<String> categoryBox = new ComboBox<>();
        ComboBox<String> methodBox = new ComboBox<>();
        methodBox.getItems().add("");
        for (PaymentMethod method : PaymentMethod.values()) {
            methodBox.getItems().add(method.name());
        }
        if (existing.getPaymentMethod() != null) {
            methodBox.getSelectionModel().select(existing.getPaymentMethod().name());
        }

        boolean income = existing.getType() == TransactionType.INCOME;
        Category[] list = income
                ? backend.categoryStore.getIncomeCategories(false)
                : backend.categoryStore.getExpenseCategories(false);
        String selectedId = existing.getCategoryId();
        int selectIndex = 0;
        for (Category category : list) {
            categoryBox.getItems().add(category.getId() + " — " + category.getName());
            if (category.getId().equals(selectedId)) {
                selectIndex = categoryBox.getItems().size() - 1;
            }
        }
        if (!categoryBox.getItems().isEmpty()) {
            categoryBox.getSelectionModel().select(selectIndex);
        }

        Fx.FormDialog dialog = Fx.form("Edit " + existing.getId())
                .add(Fx.field("Date (YYYY-MM-DD)", dateField))
                .add(Fx.field("Description", descriptionField))
                .add(Fx.field("Amount (RM)", amountField))
                .add(Fx.field("Category", categoryBox))
                .add(Fx.field("Payment Method", methodBox));

        if (!dialog.show()) {
            return;
        }
        try {
            String categoryId = String.valueOf(categoryBox.getValue()).split(" — ")[0];
            backend.transactions.edit(
                    existing.getId(),
                    LocalDate.parse(dateField.getText().trim()),
                    descriptionField.getText().trim(),
                    Fx.parseAmount(amountField.getText()),
                    existing.getType(), categoryId,
                    methodBox.getSelectionModel().getSelectedIndex() == 0
                            ? null : PaymentMethod.valueOf(String.valueOf(methodBox.getValue())),
                    existing.getNotes(), LocalDate.now());
            app.refreshAll();
        } catch (Exception failure) {
            Fx.showError("The transaction was not updated: " + failure.getMessage(), failure);
        }
    }
}
