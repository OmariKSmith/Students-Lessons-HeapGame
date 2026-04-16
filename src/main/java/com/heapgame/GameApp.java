package com.heapgame;

import javafx.animation.FadeTransition;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * GameApp - JavaFX Application entry point hosting both game modes in tabs.
 *
 * Tab 1 "Heap to Array":  original GameController mode.
 *   - Tree of draggable nodes at top; player drops into array strip below.
 *
 * Tab 2 "Heapify":  HeapifyController mode.
 *   - Shuffled array strip at top; player drags values into empty tree below.
 *
 * Each tab owns its own controller, panes, progress label, and win overlay.
 * Switching tabs never resets either game in progress.
 */
public class GameApp extends Application {

    private static final double SCENE_WIDTH  = 720.0;
    private static final double SCENE_HEIGHT = 680.0;
    private static final double VIEW_WIDTH   = 660.0;
    private static final int    DEFAULT_SIZE = 10;
    private static final boolean DEFAULT_MIN = true;
    private static final double GAP          = 24.0;

    // Mode 1 state
    private GameController gameController;
    private Pane           gameTreePane;
    private Pane           gameArrayPane;
    private StackPane      gameWinOverlay;
    private Label          gameProgress;

    // Mode 2 state
    private HeapifyController heapifyController;
    private Pane              heapifyArrayPane;  // single shared pane for both heapify views
    private StackPane         heapifyWinOverlay;
    private Label             heapifyProgress;

    @Override
    public void start(Stage stage) {
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.setStyle("-fx-background-color: #fafafa;");
        tabs.getTabs().addAll(buildGameTab(), buildHeapifyTab());

        stage.setTitle("Heap Structures — Educational Game");
        stage.setScene(new Scene(tabs, SCENE_WIDTH, SCENE_HEIGHT));
        stage.setResizable(false);
        stage.show();



    }

    // =========================================================================
    // TAB 1 — Heap to Array
    // =========================================================================

    private Tab buildGameTab() {
        BorderPane root = styledRoot();

        gameTreePane     = new Pane();
        gameArrayPane    = new Pane();
        gameWinOverlay   = buildWinOverlay();
        gameWinOverlay.setVisible(false);
        gameWinOverlay.setMouseTransparent(true);

        VBox vbox = new VBox(GAP, gameTreePane, gameArrayPane);
        vbox.setPadding(new Insets(12, 20, 0, 20));
        root.setCenter(new StackPane(vbox, gameWinOverlay));

        gameProgress = progressLabel(DEFAULT_SIZE);
        root.setTop(buildToolbar(gameProgress, this::startNewGame));
        root.setBottom(buildHintBar(
                "Drag each node from the tree into its correct index in the array below."));

        startNewGame(DEFAULT_SIZE, DEFAULT_MIN);
        return new Tab("Heap \u2192 Array", root);
    }

    private void startNewGame(int size, boolean isMin) {
        resetOverlay(gameWinOverlay);
        gameController = new GameController(size, isMin, VIEW_WIDTH,
                () -> showWin(gameWinOverlay, size, gameProgress));

        gameTreePane.getChildren().setAll(gameController.getTreeView());
        gameTreePane.setPrefHeight(gameController.getTreeView().computedHeight());
        gameArrayPane.getChildren().setAll(gameController.getArrayView());
        gameArrayPane.setPrefHeight(gameController.getArrayView().computedHeight());

        gameController.getTreeView().getDragNodes().forEach(n ->
                n.addEventHandler(MouseEvent.MOUSE_RELEASED,
                        e -> updateProgress(gameProgress, gameController.getLockedCount(), size)));

        updateProgress(gameProgress, 0, size);
    }

    // =========================================================================
    // TAB 2 — Heapify
    // =========================================================================

    private Tab buildHeapifyTab() {
        BorderPane root = styledRoot();

        // Single shared Pane for the entire game area.
        // Both ShuffledArrayView and HeapifyTreeView are added as direct children
        // at explicit layoutY offsets so ArrayDragNode and TreeSlot share ONE
        // coordinate space. Splitting them across two sibling Panes in a VBox
        // caused sceneToLocal() on TreeSlot to use stale layout Y values,
        // making hit-testing fail for nodes dragged across the pane boundary.
        heapifyArrayPane  = new Pane();
        heapifyWinOverlay = buildWinOverlay();
        heapifyWinOverlay.setVisible(false);
        heapifyWinOverlay.setMouseTransparent(true);

        root.setCenter(new StackPane(heapifyArrayPane, heapifyWinOverlay));

        heapifyProgress = progressLabel(DEFAULT_SIZE);
        root.setTop(buildToolbar(heapifyProgress, this::startHeapifyGame));
        root.setBottom(buildHintBar(
                "Drag each value from the array into its correct position in the heap tree."));

        startHeapifyGame(DEFAULT_SIZE, DEFAULT_MIN);
        return new Tab("Heapify", root);
    }

    private void startHeapifyGame(int size, boolean isMin) {
        resetOverlay(heapifyWinOverlay);
        heapifyController = new HeapifyController(size, isMin, VIEW_WIDTH,
                () -> showWin(heapifyWinOverlay, size, heapifyProgress));

        double topPad  = 12.0;
        double arrH    = heapifyController.getArrayView().computedHeight();
        double treeH   = heapifyController.getTreeView().computedHeight();

        // Place array view at the top of the shared pane
        javafx.scene.Group arrayView = heapifyController.getArrayView();
        arrayView.setLayoutX(20);
        arrayView.setLayoutY(topPad);

        // Place tree view directly below the array strip in the SAME pane —
        // this ensures one transform chain for both views and fixes hit-testing.
        javafx.scene.Group treeView = heapifyController.getTreeView();
        treeView.setLayoutX(20);
        treeView.setLayoutY(topPad + arrH + GAP);

        heapifyArrayPane.getChildren().setAll(arrayView, treeView);
        heapifyArrayPane.setPrefHeight(topPad + arrH + GAP + treeH);

        heapifyController.getArrayView().getDragNodes().forEach(n ->
                n.addEventHandler(MouseEvent.MOUSE_RELEASED,
                        e -> updateProgress(heapifyProgress,
                                heapifyController.getLockedCount(), size)));

        updateProgress(heapifyProgress, 0, size);
    }

    // =========================================================================
    // Shared UI builders
    // =========================================================================

    /**
     * Builds the toolbar used by both tabs.
     *
     * @param progressLbl the per-tab progress label to embed
     * @param action      (size, isMin) callback for the New Game button
     */
    private HBox buildToolbar(Label progressLbl, NewGameAction action) {
        ToggleGroup group  = new ToggleGroup();
        ToggleButton minBtn = new ToggleButton("Min-Heap");
        ToggleButton maxBtn = new ToggleButton("Max-Heap");
        minBtn.setToggleGroup(group);
        maxBtn.setToggleGroup(group);
        minBtn.setSelected(DEFAULT_MIN);
        maxBtn.setSelected(!DEFAULT_MIN);
        styleToggle(minBtn);
        styleToggle(maxBtn);

        Label sizeLbl = new Label("Nodes:");
        sizeLbl.setStyle("-fx-font-size: 13px; -fx-text-fill: #555;");

        Slider slider = new Slider(5, 15, DEFAULT_SIZE);
        slider.setMajorTickUnit(5);
        slider.setMinorTickCount(4);
        slider.setShowTickLabels(true);
        slider.setShowTickMarks(true);
        slider.setSnapToTicks(false);
        slider.setPrefWidth(140);

        Button btn = new Button("New Game");
        styleButton(btn);
        btn.setOnAction(e ->
                action.start((int) Math.round(slider.getValue()), minBtn.isSelected()));

        HBox bar = new HBox(10, minBtn, maxBtn,
                new Separator(javafx.geometry.Orientation.VERTICAL),
                sizeLbl, slider,
                new Separator(javafx.geometry.Orientation.VERTICAL),
                btn, progressLbl);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(10, 20, 10, 20));
        bar.setStyle("-fx-background-color: #f0f0f0; " +
                "-fx-border-color: #dddddd; -fx-border-width: 0 0 1 0;");
        return bar;
    }

    private HBox buildHintBar(String text) {
        Label lbl = new Label(text);
        lbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #888888;");
        HBox bar = new HBox(lbl);
        bar.setPadding(new Insets(6, 20, 8, 20));
        bar.setStyle("-fx-background-color: #f0f0f0; " +
                "-fx-border-color: #dddddd; -fx-border-width: 1 0 0 0;");
        return bar;
    }

    /** Builds a fresh win overlay (each tab gets its own). */
    private StackPane buildWinOverlay() {
        Rectangle backdrop = new Rectangle(VIEW_WIDTH + 40, SCENE_HEIGHT);
        backdrop.setFill(Color.rgb(255, 255, 255, 0.82));

        Text title = new Text("\uD83C\uDF89 Well done!");
        title.setFont(Font.font("System", FontWeight.BOLD, 32));
        title.setFill(Color.web("#2e7d32"));
        title.setTextAlignment(TextAlignment.CENTER);

        Text sub = new Text("All nodes placed correctly.");
        sub.setFont(Font.font("System", FontWeight.NORMAL, 16));
        sub.setFill(Color.web("#555555"));

        Label again = new Label("Press  New Game  to play again.");
        again.setStyle("-fx-font-size: 14px; -fx-text-fill: #2979ff;");

        VBox msg = new VBox(10, title, sub, again);
        msg.setAlignment(Pos.CENTER);

        StackPane overlay = new StackPane(backdrop, msg);
        overlay.setAlignment(Pos.CENTER);
        overlay.setOpacity(0);
        return overlay;
    }

    private void showWin(StackPane overlay, int total, Label progressLbl) {
        updateProgress(progressLbl, total, total);
        overlay.setVisible(true);
        overlay.setMouseTransparent(false);
        FadeTransition ft = new FadeTransition(Duration.millis(500), overlay);
        ft.setFromValue(0);
        ft.setToValue(1);
        ft.play();
    }

    private void resetOverlay(StackPane overlay) {
        overlay.setVisible(false);
        overlay.setMouseTransparent(true);
        overlay.setOpacity(0);
    }

    // =========================================================================
    // Style helpers
    // =========================================================================

    private BorderPane styledRoot() {
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #fafafa;");
        return root;
    }

    private Label progressLabel(int total) {
        Label lbl = new Label("0 / " + total + " placed");
        lbl.setStyle("-fx-font-size: 13px; -fx-text-fill: #2e7d32;");
        return lbl;
    }

    private void updateProgress(Label lbl, int locked, int total) {
        lbl.setText(locked + " / " + total + " placed");
    }

    private void styleToggle(ToggleButton btn) {
        final String base = "-fx-font-size: 13px; -fx-background-radius: 6; -fx-padding: 5 12;";
        final String sel  = "-fx-font-size: 13px; -fx-background-radius: 6; -fx-padding: 5 12;" +
                "-fx-background-color: #2979ff; -fx-text-fill: white;";
        btn.setStyle(base);
        btn.selectedProperty().addListener((o, was, now) -> btn.setStyle(now ? sel : base));
    }

    private void styleButton(Button btn) {
        final String n = "-fx-background-color: #2979ff; -fx-text-fill: white;" +
                "-fx-font-size: 13px; -fx-background-radius: 6; -fx-padding: 6 14;";
        final String h = "-fx-background-color: #1565c0; -fx-text-fill: white;" +
                "-fx-font-size: 13px; -fx-background-radius: 6; -fx-padding: 6 14;";
        btn.setStyle(n);
        btn.setOnMouseEntered(e -> btn.setStyle(h));
        btn.setOnMouseExited(e  -> btn.setStyle(n));
    }

    // =========================================================================
    // Functional interface
    // =========================================================================

    @FunctionalInterface
    private interface NewGameAction {
        void start(int size, boolean isMinHeap);
    }

    // =========================================================================
    // Main
    // =========================================================================

    public static void main(String[] args) {
        launch(args);
    }
}