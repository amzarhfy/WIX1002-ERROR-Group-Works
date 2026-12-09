package com.errorocc8.smartsttudentbudgettracker.frontend;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.math.BigDecimal;
import java.io.IOException;

/**
 * JavaFX application shell: fixed 400×844 mobile-portrait window, dark
 * fintech theme (styles.css), bottom navigation bar swapping the centre
 * view between Home, Transactions, Savings &amp; Debt and History.
 *
 * <p>Backend wiring lives in {@link AppLauncher}; every screen consumes
 * ready backend services and performs no financial logic itself.</p>
 */
public class BudgetTrackerApp extends Application {

    private static final int WIDTH = 400;
    private static final int HEIGHT = 844;

    AppLauncher.Backend backend;
    private AppLauncher.BootResult bootState;
    private Stage stage;
    private HomeView homeView;
    private TransactionsView transactionsView;
    private SavingsDebtView savingsDebtView;
    private HistoryView historyView;
    private AdvisorView advisorView;
    private BorderPane root;
    private HBox bottomNav;
    private Button[] navButtons;

    @Override
    public void init() throws Exception {
        // Backend boot happens off the FX thread; detects first-time setup.
        bootState = AppLauncher.prepare();
        backend = bootState.backend;
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        root = new BorderPane();
        root.setPrefSize(WIDTH, HEIGHT);
        root.setMaxSize(WIDTH, HEIGHT);

        Scene scene = new Scene(root, WIDTH, HEIGHT);
        var stylesheet = getClass().getResource("/com/errorocc8/smartsttudentbudgettracker/styles.css");
        if (stylesheet != null) {
            scene.getStylesheets().add(stylesheet.toExternalForm());
        }
        stage.setTitle("Smart Student Budget Tracker");
        stage.setResizable(false);
        stage.setScene(scene);
        stage.show();

        if (bootState.setupPending) {
            showOnboarding();
        } else {
            buildMainViews();
        }
    }

    /** Sleek onboarding card shown only on first launch (no data files yet). */
    private void showOnboarding() {
        TextField available = new TextField("0.00");
        TextField emergency = new TextField("0.00");
        TextField unallocated = new TextField("0.00");
        TextField customName = new TextField();
        customName.setPromptText("optional");
        TextField customGoal = new TextField("0.00");
        TextField customAllocation = new TextField("0.00");

        Label heading = new Label("Welcome!");
        heading.getStyleClass().add("text-heading");
        Label blurb = new Label("Set up your starting position. These values are "
                + "saved as your opening balance — they are not recorded as income.");
        blurb.getStyleClass().add("text-muted");
        blurb.setWrapText(true);
        Label goalNote = new Label("The target goal is what you aim to save; the "
                + "opening allocation is money you already have in that target today.");
        goalNote.getStyleClass().add("text-muted");
        goalNote.setWrapText(true);

        Button begin = new Button("Get Started");
        begin.getStyleClass().add("button");
        begin.setMaxWidth(Double.MAX_VALUE);
        begin.setOnAction(event -> {
            try {
                BigDecimal ab = Fx.parseAmount(available.getText());
                BigDecimal es = Fx.parseAmount(emergency.getText());
                BigDecimal us = Fx.parseAmount(unallocated.getText());
                BigDecimal cg = Fx.parseAmount(customGoal.getText());
                BigDecimal ca = Fx.parseAmount(customAllocation.getText());
                String name = customName.getText() == null ? "" : customName.getText().trim();
                if (cg.signum() > 0 && name.isEmpty()) {
                    Fx.showError("Enter a name for the custom target, or set its goal to 0.", null);
                    return;
                }
                if (cg.signum() == 0 && ca.signum() > 0) {
                    Fx.showError("An opening allocation needs a named target with a goal above 0.", null);
                    return;
                }
                if (ca.compareTo(cg) > 0) {
                    Fx.showError("The opening allocation cannot exceed the target goal.", null);
                    return;
                }
                backend = AppLauncher.finishSetup(bootState, ab, es, us, name, cg, ca);
                buildMainViews();
            } catch (NumberFormatException bad) {
                Fx.showError("Enter valid amounts, e.g. 250.00 (no negative values).", bad);
            } catch (Exception failure) {
                Fx.showError("Setup could not be saved: " + failure.getMessage(), failure);
            }
        });

        VBox card = new VBox(14, heading, blurb,
                Fx.field("Available Balance (RM)", available),
                Fx.field("Emergency Savings (RM)", emergency),
                Fx.field("Unallocated Savings (RM)", unallocated),
                Fx.field("Custom Target Name", customName),
                goalNote,
                Fx.field("Custom Target Goal (RM)", customGoal),
                Fx.field("Already Saved In Target (RM)", customAllocation),
                begin);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(24));

        VBox centre = new VBox(card);
        centre.setPadding(new Insets(24));
        centre.setAlignment(Pos.TOP_CENTER);
        root.setCenter(centre);
    }

    /** Constructs the four main views once the backend is fully ready. */
    private void buildMainViews() {
        homeView = new HomeView(backend, this);
        transactionsView = new TransactionsView(backend, this);
        savingsDebtView = new SavingsDebtView(backend, this);
        historyView = new HistoryView(backend, this);
        advisorView = new AdvisorView(backend, this);

        root.setTop(buildHeader());
        root.setBottom(buildBottomNav());
        showHome();

        if (backend.startupWarning != null) {
            Fx.showError("Some saved data could not be loaded and was skipped:\n\n"
                    + backend.startupWarning
                    + "\n\nAffected functions may be limited. Other features continue to work.",
                    null);
        }
    }

    @Override
    public void stop() {
        try {
            backend.f3Lifecycle.shutdown();
        } catch (RuntimeException shutdownFailure) {
            System.err.println("[EXIT] Feature 3 shutdown warning: " + shutdownFailure.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Header
    // ------------------------------------------------------------------

    private VBox buildHeader() {
        VBox header = new VBox(2);
        header.getStyleClass().add("app-header");
        Label title = new Label("Smart Student Budget Tracker");
        title.getStyleClass().add("app-title");
        Label subtitle = new Label("Financial Tracker · Planner · Advisor");
        subtitle.getStyleClass().add("text-muted");
        header.getChildren().addAll(title, subtitle);
        return header;
    }

    // ------------------------------------------------------------------
    // Bottom navigation
    // ------------------------------------------------------------------

    private HBox buildBottomNav() {
        bottomNav = new HBox();
        bottomNav.getStyleClass().add("bottom-nav");
        bottomNav.setAlignment(Pos.CENTER);

        navButtons = new Button[] {
                navButton("Home", "🏠"),
                navButton("Transactions", "📒"),
                navButton("Savings", "🎯"),
                navButton("Advisor", "🧭"),
                navButton("History", "🕘")
        };
        Region[] spacers = new Region[navButtons.length - 1];
        bottomNav.getChildren().add(navButtons[0]);
        for (int i = 1; i < navButtons.length; i++) {
            Region spacer = new Region();
            spacers[i - 1] = spacer;
            HBox.setHgrow(spacer, Priority.ALWAYS);
            bottomNav.getChildren().addAll(spacer, navButtons[i]);
        }
        HBox.setHgrow(navButtons[navButtons.length - 1], Priority.NEVER);
        navButtons[0].setUserData("home");
        navButtons[1].setUserData("transactions");
        navButtons[2].setUserData("savings");
        navButtons[3].setUserData("advisor");
        navButtons[4].setUserData("history");

        navButtons[0].setOnAction(event -> showHome());
        navButtons[1].setOnAction(event -> showTransactions());
        navButtons[2].setOnAction(event -> showSavingsDebt());
        navButtons[3].setOnAction(event -> showAdvisor());
        navButtons[4].setOnAction(event -> showHistory());
        return bottomNav;
    }

    private Button navButton(String text, String icon) {
        Button button = new Button(text);
        Label iconLabel = new Label(icon);
        iconLabel.getStyleClass().add("nav-icon");
        button.setGraphic(iconLabel);
        return button;
    }

    private void activateNav(String key) {
        for (Button button : navButtons) {
            boolean active = key.equals(button.getUserData());
            button.getStyleClass().remove("active");
            if (active) {
                button.getStyleClass().add("active");
            }
        }
    }

    // ------------------------------------------------------------------
    // View switching (screens refresh from backend on every swap)
    // ------------------------------------------------------------------

    public void showHome() {
        homeView.refresh();
        root.setCenter(wrap(homeView));
        activateNav("home");
    }

    public void showTransactions() {
        transactionsView.refresh();
        root.setCenter(wrap(transactionsView));
        activateNav("transactions");
    }

    public void showSavingsDebt() {
        savingsDebtView.refresh();
        root.setCenter(wrap(savingsDebtView));
        activateNav("savings");
    }

    public void showAdvisor() {
        advisorView.refresh();
        root.setCenter(wrap(advisorView));
        activateNav("advisor");
    }

    public void showHistory() {
        historyView.refresh();
        root.setCenter(wrap(historyView));
        activateNav("history");
    }

    /** Refreshes every view after a successful data change. */
    public void refreshAll() {
        homeView.refresh();
        transactionsView.refresh();
        savingsDebtView.refresh();
        advisorView.refresh();
        historyView.refresh();
    }

    private VBox wrap(javafx.scene.Parent view) {
        VBox container = new VBox(view);
        container.setPadding(new Insets(0));
        VBox.setVgrow(view, Priority.ALWAYS);
        return container;
    }
}
