package com.errorocc8.smartsttudentbudgettracker.frontend;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * Shared JavaFX helpers for all screens: MYR formatting, stacked
 * full-width form fields (label above the input — never clipped), styled
 * dark dialogs and honest error presentation.
 */
public final class Fx {

    public static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private Fx() {
    }

    /** Formats an amount as "RM 1,234.56" from the backend BigDecimal. */
    public static String myr(BigDecimal amount) {
        if (amount == null) {
            return "—";
        }
        return "RM " + amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    /** Formats an amount with thousands separators for hero displays. */
    public static String myrGrouped(BigDecimal amount) {
        if (amount == null) {
            return "—";
        }
        java.text.NumberFormat format = java.text.NumberFormat.getNumberInstance();
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return "RM " + format.format(amount);
    }

    /** A stacked field: muted label above a full-width styled input. */
    public static VBox field(String labelText, TextField editor) {
        Label label = new Label(labelText);
        label.getStyleClass().add("field-label");
        editor.setMaxWidth(Double.MAX_VALUE);
        VBox stack = new VBox(6, label, editor);
        stack.getStyleClass().add("field-stack");
        return stack;
    }

    /** A stacked combo field. */
    public static VBox field(String labelText, ComboBox<String> editor) {
        Label label = new Label(labelText);
        label.getStyleClass().add("field-label");
        editor.setMaxWidth(Double.MAX_VALUE);
        VBox stack = new VBox(6, label, editor);
        stack.getStyleClass().add("field-stack");
        return stack;
    }

    /** Parses monetary input; backend still validates authoritatively. */
    public static BigDecimal parseAmount(String text) {
        BigDecimal value = new BigDecimal(text.trim().replace(",", ""));
        if (value.signum() < 0) {
            throw new NumberFormatException("Amount cannot be negative.");
        }
        return value.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    /** Dark-styled error dialog without exposing stack traces. */
    public static void showError(String userMessage, Exception failure) {
        String text = userMessage != null && !userMessage.isBlank()
                ? userMessage
                : "The operation could not be completed.";
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Operation Failed");
        alert.setHeaderText(null);
        alert.setContentText(text);
        alert.showAndWait();
        if (failure != null) {
            System.err.println("[UI] " + failure.getClass().getSimpleName()
                    + ": " + failure.getMessage());
        }
    }

    /** Dark-styled confirmation dialog. */
    public static boolean confirm(String message, String title) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        Optional<ButtonType> answer = alert.showAndWait();
        return answer.isPresent() && answer.get() == ButtonType.OK;
    }

    public static void info(String message, String title) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /** Builds a dark form dialog with stacked fields; submit via Apply. */
    public static FormDialog form(String title) {
        return new FormDialog(title);
    }

    /** Small builder for modal data-entry dialogs. */
    public static final class FormDialog {
        private final Dialog<ButtonType> dialog;
        private final VBox content = new VBox(12);
        private boolean submitted;

        FormDialog(String title) {
            dialog = new Dialog<>();
            dialog.setTitle(title);
            dialog.setHeaderText(null);
            content.setPadding(new javafx.geometry.Insets(16));
            content.getStyleClass().add("card");
            javafx.scene.control.ButtonType apply =
                    new javafx.scene.control.ButtonType("Apply", ButtonType.APPLY.getButtonData());
            dialog.getDialogPane().getButtonTypes().addAll(apply, ButtonType.CANCEL);
            javafx.scene.control.Button applyButton =
                    (javafx.scene.control.Button) dialog.getDialogPane().lookupButton(apply);
            applyButton.getStyleClass().add("button");
            dialog.getDialogPane().setContent(content);
            submitted = false;
        }

        public FormDialog add(javafx.scene.Node node) {
            content.getChildren().add(node);
            return this;
        }

        public FormDialog addNote(String text) {
            Label note = new Label(text);
            note.getStyleClass().add("text-muted");
            note.setWrapText(true);
            content.getChildren().add(note);
            return this;
        }

        /** Shows modally; true only when the user pressed Apply. */
        public boolean show() {
            dialog.showAndWait().ifPresent(buttonType -> {
                for (ButtonType candidate : dialog.getDialogPane().getButtonTypes()) {
                    if (candidate.getButtonData() == ButtonType.APPLY.getButtonData()
                            && candidate == buttonType) {
                        submitted = true;
                    }
                }
            });
            return submitted;
        }

        public TextArea textArea(String prompt) {
            TextArea area = new TextArea();
            area.setPromptText(prompt);
            area.setPrefRowCount(3);
            return area;
        }
    }
}
