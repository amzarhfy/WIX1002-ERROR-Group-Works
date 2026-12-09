package com.errorocc8.smartsttudentbudgettracker.frontend;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.errorocc8.smartsttudentbudgettracker.model.Transaction;

/**
 * Transaction card factory: styled list cards used by Home (recent) and
 * the Transactions screen. Green for money in, red for money out.
 */
public final class TxCards {

    private TxCards() {
    }

    /** Builds one transaction card row for the given record. */
    public static VBox txCard(Transaction tx, AppLauncher.Backend backend) {
        Label icon = new Label(tx.getType() == com.errorocc8.smartsttudentbudgettracker.model.TransactionType.INCOME
                ? "\u2191" : "\u2193");
        icon.getStyleClass().add("tx-icon-circle");
        HBox iconBox = new HBox(icon);
        iconBox.setAlignment(Pos.CENTER);

        Label description = new Label(tx.getDescription());
        description.getStyleClass().add("tx-description");

        String categoryName = categoryLabel(tx, backend);
        Label meta = new Label(tx.getDate() + (categoryName.isEmpty() ? "" : " · " + categoryName));
        meta.getStyleClass().add("tx-meta");

        VBox textColumn = new VBox(2, description, meta);
        HBox.setHgrow(textColumn, Priority.ALWAYS);

        boolean moneyIn = tx.getType() == com.errorocc8.smartsttudentbudgettracker.model.TransactionType.INCOME;
        Label amount = new Label((moneyIn ? "+" : "\u2212") + Fx.myr(tx.getAmount()));
        amount.getStyleClass().add(moneyIn ? "amount-in" : "amount-out");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox row = new HBox(12, iconBox, textColumn, spacer, amount);
        row.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(row);
        card.getStyleClass().add("tx-card");
        return card;
    }

    private static String categoryLabel(Transaction tx, AppLauncher.Backend backend) {
        try {
            var category = backend.categoryStore.findById(tx.getCategoryId());
            return category == null ? "" : category.getName();
        } catch (RuntimeException unavailable) {
            return "";
        }
    }
}
