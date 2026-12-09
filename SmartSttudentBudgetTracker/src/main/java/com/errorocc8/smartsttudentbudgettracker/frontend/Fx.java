package com.errorocc8.smartsttudentbudgettracker.frontend;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

/**
 * Shared JavaFX helpers for all screens: MYR formatting, stacked
 * full-width form fields (label above the input — never clipped), and the
 * single reusable custom-styled modal dialog used for every popup in the
 * app (no native Windows-styled Alert/dialog is ever shown).
 */
public final class Fx {

    public static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    /** Stylesheet location shared by the main scene and all modal dialogs. */
    public static final String STYLESHEET =
            "/com/errorocc8/smartsttudentbudgettracker/styles.css";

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

    // ------------------------------------------------------------------
    // Custom modal dialog (replaces every native Alert)
    // ------------------------------------------------------------------

    /** Header strip colours by dialog kind. */
    private enum ModalKind {
        ERROR("modal-header-strip-error", "Something went wrong"),
        WARNING("modal-header-strip-warn", "Please confirm"),
        INFO("modal-header-strip-info", "Notice");

        final String stripClass;
        final String defaultTitle;
        ModalKind(String stripClass, String defaultTitle) {
            this.stripClass = stripClass;
            this.defaultTitle = defaultTitle;
        }
    }

    /**
     * Shows a themed modal: #181A1C card, rounded 12px corners, coloured
     * header strip (error #A51E22, warning #B27441, info #7C494E), custom
     * buttons, fully undecorated/transparent stage. Blocks until dismissed.
     *
     * @return true when the user pressed the primary (OK/Apply) button
     */
    public static boolean showModal(ModalKind kind, String title, String message,
            String okText, boolean showCancel) {
        Stage stage = new Stage(StageStyle.TRANSPARENT);
        stage.initModality(Modality.APPLICATION_MODAL);

        Label titleLabel = new Label(
                title == null || title.isBlank() ? kind.defaultTitle : title);
        titleLabel.getStyleClass().add("modal-title");

        HBox headerStrip = new HBox(titleLabel);
        headerStrip.getStyleClass().add(kind.stripClass);
        headerStrip.setPadding(new Insets(14, 20, 14, 20));
        headerStrip.setAlignment(Pos.CENTER_LEFT);

        Label body = new Label(message == null ? "" : message);
        body.getStyleClass().add("modal-body");
        body.setWrapText(true);
        body.setMaxWidth(Double.MAX_VALUE);
        VBox.setVgrow(body, Priority.ALWAYS);

        Button ok = new Button(okText == null || okText.isBlank() ? "OK" : okText);
        ok.getStyleClass().add("button");
        AtomicBoolean accepted = new AtomicBoolean(false);
        ok.setOnAction(event -> {
            accepted.set(true);
            stage.close();
        });

        HBox buttonBar = new HBox(10);
        buttonBar.getStyleClass().add("modal-button-bar");
        if (showCancel) {
            Button cancel = new Button("Cancel");
            cancel.getStyleClass().add("button-secondary");
            cancel.setOnAction(event -> stage.close());
            buttonBar.getChildren().add(cancel);
        }
        buttonBar.getChildren().add(ok);

        VBox bodyBlock = new VBox(16, body, buttonBar);
        bodyBlock.setPadding(new Insets(20, 24, 20, 24));

        VBox card = new VBox(headerStrip, bodyBlock);
        card.getStyleClass().add("modal-card");
        card.setMaxWidth(380);
        card.setMaxHeight(560);

        // Click-drag support for the undecorated window.
        final double[] dragOffset = new double[2];
        headerStrip.setOnMousePressed(event -> {
            dragOffset[0] = stage.getX() - event.getScreenX();
            dragOffset[1] = stage.getY() - event.getScreenY();
        });
        headerStrip.setOnMouseDragged(event -> {
            stage.setX(event.getScreenX() + dragOffset[0]);
            stage.setY(event.getScreenY() + dragOffset[1]);
        });

        Scene scene = new Scene(new VBox(card), 400, 560, Color.TRANSPARENT);
        var stylesheet = Fx.class.getResource(STYLESHEET);
        if (stylesheet != null) {
            scene.getStylesheets().add(stylesheet.toExternalForm());
        }
        ((VBox) scene.getRoot()).getStyleClass().add("modal-root");

        stage.setScene(scene);
        stage.sizeToScene();
        stage.centerOnScreen();
        stage.showAndWait();
        return accepted.get();
    }

    /** Themed error modal (red header strip). */
    public static void showError(String userMessage, Exception failure) {
        String text = userMessage != null && !userMessage.isBlank()
                ? userMessage
                : "The operation could not be completed.";
        showModal(ModalKind.ERROR, "Something went wrong", text, "OK", false);
        if (failure != null) {
            // Full stack trace: a bare class+message line hides the failing
            // frame for null-message exceptions (e.g. NPE).
            System.err.println("[UI] " + failure);
            for (StackTraceElement frame : failure.getStackTrace()) {
                System.err.println("[UI]   at " + frame);
            }
        }
    }

    /** Themed confirmation modal (maroon header strip, OK + Cancel). */
    public static boolean confirm(String message, String title) {
        return showModal(ModalKind.INFO,
                title == null || title.isBlank() ? "Please confirm" : title,
                message, "Confirm", true);
    }

    /** Themed informational modal (maroon header strip, OK only). */
    public static void info(String message, String title) {
        showModal(ModalKind.INFO,
                title == null || title.isBlank() ? "Notice" : title,
                message, "OK", false);
    }

    /** Themed warning modal (amber header strip, OK + Cancel). */
    public static boolean warn(String message, String title) {
        return showModal(ModalKind.WARNING,
                title == null || title.isBlank() ? "Warning" : title,
                message, "Continue", true);
    }

    // ------------------------------------------------------------------
    // Form dialog (same themed modal, form content inside)
    // ------------------------------------------------------------------

    /** Builder for themed modal data-entry dialogs. */
    public static FormDialog form(String title) {
        return new FormDialog(title);
    }

    public static final class FormDialog {

        private final Stage stage;
        private final VBox content = new VBox(14);
        private final AtomicBoolean submitted = new AtomicBoolean(false);

        FormDialog(String title) {
            stage = new Stage(StageStyle.TRANSPARENT);
            stage.initModality(Modality.APPLICATION_MODAL);

            Label titleLabel = new Label(title == null ? "Input" : title);
            titleLabel.getStyleClass().add("modal-title");
            HBox headerStrip = new HBox(titleLabel);
            headerStrip.getStyleClass().add("modal-header-strip-info");
            headerStrip.setPadding(new Insets(14, 20, 14, 20));
            headerStrip.setAlignment(Pos.CENTER_LEFT);

            content.setPadding(new Insets(20, 24, 20, 24));

            Button apply = new Button("Apply");
            apply.getStyleClass().add("button");
            apply.setOnAction(event -> {
                submitted.set(true);
                stage.close();
            });
            Button cancel = new Button("Cancel");
            cancel.getStyleClass().add("button-secondary");
            cancel.setOnAction(event -> stage.close());
            HBox buttonBar = new HBox(10, cancel, apply);
            buttonBar.getStyleClass().add("modal-button-bar");

            VBox card = new VBox(headerStrip, content, buttonBar);
            card.getStyleClass().add("modal-card");
            card.setMaxWidth(380);
            card.setMaxHeight(620);

            // Click-drag support for the undecorated window.
            final double[] dragOffset = new double[2];
            headerStrip.setOnMousePressed(event -> {
                dragOffset[0] = stage.getX() - event.getScreenX();
                dragOffset[1] = stage.getY() - event.getScreenY();
            });
            headerStrip.setOnMouseDragged(event -> {
                stage.setX(event.getScreenX() + dragOffset[0]);
                stage.setY(event.getScreenY() + dragOffset[1]);
            });

            Scene scene = new Scene(new VBox(card), 400, 620, Color.TRANSPARENT);
            var stylesheet = Fx.class.getResource(STYLESHEET);
            if (stylesheet != null) {
                scene.getStylesheets().add(stylesheet.toExternalForm());
            }
            ((VBox) scene.getRoot()).getStyleClass().add("modal-root");
            stage.setScene(scene);
        }

        public FormDialog add(Node node) {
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
            stage.sizeToScene();
            stage.centerOnScreen();
            stage.showAndWait();
            return submitted.get();
        }
    }
}
