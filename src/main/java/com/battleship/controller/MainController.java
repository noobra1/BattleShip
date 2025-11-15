package com.battleship.controller;

import com.battleship.model.*;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.RowConstraints;
import javafx.util.Duration;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class MainController {

    private static final int SIZE = Board.SIZE;
    private static final double CELL = 36;
    private static final int AI_PLACE_ATTEMPTS = 500;

    @FXML private GridPane playerBoard;
    @FXML private GridPane opponentBoard;
    @FXML private Label statusLabel;
    @FXML private Label playerScoreLabel;
    @FXML private Label aiScoreLabel;
    @FXML private CheckMenuItem themeToggle;

    private Button[][] playerBtns;
    private Button[][] opponentBtns;

    private final Board playerModel = new Board();
    private final Board opponentModel = new Board();

    private Orientation currentOri = Orientation.HORIZONTAL;
    private final List<ShipType> placementQueue = new ArrayList<>();
    private int placeIndex = 0;
    private boolean placementDone = false;
    private boolean aiPlaced = false;
    private boolean playerTurn = true;

    // Bonus move for damaged ship
    private Ship pendingMoveShip = null;

    // Scoring
    private int playerScore = 0;
    private int aiScore = 0;

    // Track if the game has ended to prevent further moves
    private boolean gameEnded = false;

    // Emoji map for ship types
    private static final Map<ShipType, String> SHIP_EMOJIS = Map.of(
            ShipType.BATTLESHIP, "🚢",
            ShipType.DESTROYER, "🛳️",
            ShipType.SUBMARINE, "⚓"
    );

    private PauseTransition aiTurnPause;

    @FXML
    private void initialize() {
        if (statusLabel != null) statusLabel.setText("Ready.");

        placementQueue.add(ShipType.BATTLESHIP);
        placementQueue.add(ShipType.DESTROYER);
        placementQueue.add(ShipType.DESTROYER);
        placementQueue.add(ShipType.SUBMARINE);
        placementQueue.add(ShipType.SUBMARINE);
        placementQueue.add(ShipType.SUBMARINE);

        playerBtns = buildBoard(playerBoard, true);
        opponentBtns = buildBoard(opponentBoard, false);

        setBoardEnabled(opponentBoard, false);

        updateScores();

        // Initialize pause transition with 400ms delay before AI moves
        aiTurnPause = new PauseTransition(Duration.millis(400));
        aiTurnPause.setOnFinished(event -> {
            aiShootOnce();
            if (!gameEnded) {
                if (!checkWin(playerModel)) {
                    playerTurn = true;
                    setBoardEnabled(opponentBoard, true);
                    if (pendingMoveShip != null) {
                        setStatus("You may move your damaged " + shipLabel(pendingMoveShip)
                                + " once with Arrow keys/WASD (Enter to skip). Then fire.");
                    } else {
                        setStatus("Your turn: fire again.");
                    }
                }
            }
        });

        Platform.runLater(() -> {
            if (playerBoard.getScene() != null) {
                playerBoard.getScene().setOnKeyPressed(ev -> {
                    if (ev.getCode() == KeyCode.R) {
                        toggleOrientation();
                        return;
                    }
                    if (pendingMoveShip != null) {
                        int dRow = 0, dCol = 0;
                        switch (ev.getCode()) {
                            case UP, W -> dRow = -1;
                            case DOWN, S -> dRow = 1;
                            case LEFT, A -> dCol = -1;
                            case RIGHT, D -> dCol = 1;
                            case ENTER -> {
                                pendingMoveShip = null;
                                setStatus("Move skipped. Your turn.");
                                return;
                            }
                            default -> {
                                return;
                            }
                        }
                        if (dRow != 0 || dCol != 0) {
                            boolean ok = playerModel.tryMoveDamagedShip(pendingMoveShip, dRow, dCol);
                            if (ok) {
                                repaintPlayerShipsPreservingShots();
                                setStatus("Ship moved by 1 cell. Your turn.");
                                pendingMoveShip = null;
                            } else {
                                setStatus("Cannot move there (blocked/out of bounds). Try another direction or Enter to skip.");
                            }
                        }
                    }
                });
            }
        });

        updatePlacementPrompt();
    }

    @FXML
    private void handleStart() {
        if (gameEnded) {
            resetGame();
            return;
        }
        if (!placementDone) {
            setStatus("Place all ships first (press R to rotate).");
            return;
        }
        if (!aiPlaced) {
            boolean ok = randomPlaceAIFleet();
            if (!ok) {
                setStatus("AI placement failed — restart the app.");
                return;
            }
            aiPlaced = true;
        }
        playerTurn = true;
        setBoardEnabled(opponentBoard, true);
        setStatus("Your turn: click a cell on the opponent board to fire.");
    }

    @FXML
    private void handleExit() {
        System.exit(0);
    }

    @FXML
    private void handleThemeToggle() {
        boolean dark = themeToggle != null && themeToggle.isSelected();
        applyTheme(dark);
        setStatus(dark ? "Dark mode ON" : "Dark mode OFF");
    }

    private Button[][] buildBoard(GridPane grid, boolean isPlayer) {
        if (grid == null) return null;

        grid.getChildren().clear();
        grid.getColumnConstraints().clear();
        grid.getRowConstraints().clear();

        int cols = SIZE + 1;
        int rows = SIZE + 1;

        for (int c = 0; c < cols; c++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setHalignment(HPos.CENTER);
            cc.setPrefWidth(CELL);
            grid.getColumnConstraints().add(cc);
        }
        for (int r = 0; r < rows; r++) {
            RowConstraints rc = new RowConstraints();
            rc.setValignment(VPos.CENTER);
            rc.setPrefHeight(CELL);
            grid.getRowConstraints().add(rc);
        }

        grid.add(new Label(""), 0, 0);
        for (int c = 1; c <= SIZE; c++)
            grid.add(headerLabel(String.valueOf((char) ('A' + c - 1))), c, 0);
        for (int r = 1; r <= SIZE; r++) grid.add(headerLabel(String.valueOf(r)), 0, r);

        Button[][] btns = new Button[SIZE][SIZE];
        for (int r = 1; r <= SIZE; r++) {
            for (int c = 1; c <= SIZE; c++) {
                int rr = r - 1, cc = c - 1;
                Button cell = new Button();
                cell.setPrefSize(CELL, CELL);
                cell.setMinSize(CELL, CELL);
                cell.setMaxSize(CELL, CELL);
                cell.setFocusTraversable(false);
                cell.getStyleClass().add(isPlayer ? "player-cell" : "opponent-cell");
                cell.setUserData(new int[]{rr, cc});
                if (isPlayer) {
                    cell.setOnAction(e -> onPlayerCellClicked(rr, cc));
                } else {
                    cell.setOnAction(e -> onOpponentCellClicked(rr, cc));
                }
                grid.add(cell, c, r);
                btns[rr][cc] = cell;
            }
        }

        grid.setAlignment(Pos.CENTER);
        return btns;
    }

    private void onPlayerCellClicked(int row, int col) {
        if (gameEnded) return;
        if (placementDone) {
            setStatus("All ships placed. Press Start.");
            return;
        }

        ShipType next = nextToPlace();
        if (next == null) {
            placementDone = true;
            setStatus("All ships placed! Press Start.");
            return;
        }

        PlacementResult pr = playerModel.canPlace(next, row, col, currentOri);
        if (pr != PlacementResult.OK) {
            setStatus(pr == PlacementResult.OUT_OF_BOUNDS
                    ? "Out of bounds for " + name(next) + " (" + len(next) + "). Rotate with R."
                    : "Overlap. Choose another start cell or rotate with R.");
            return;
        }

        playerModel.place(next, row, col, currentOri);
        paintPlayerPlacement(row, col, next, currentOri);
        placeIndex++;

        if (placeIndex >= placementQueue.size()) {
            placementDone = true;
            setStatus("All ships placed! Press Start.");
        } else {
            updatePlacementPrompt();
        }
    }

    private void paintPlayerPlacement(int row, int col, ShipType type, Orientation o) {
        int L = type.length();
        String emoji = SHIP_EMOJIS.getOrDefault(type, "■");
        for (int i = 0; i < L; i++) {
            int r = row + (o == Orientation.VERTICAL ? i : 0);
            int c = col + (o == Orientation.HORIZONTAL ? i : 0);
            Button b = playerBtns[r][c];
            b.setText(emoji);
            setCellState(b, "cell-ship");
            b.setDisable(true);
        }
    }

    private ShipType nextToPlace() {
        return placeIndex < placementQueue.size() ? placementQueue.get(placeIndex) : null;
    }

    private void updatePlacementPrompt() {
        ShipType next = nextToPlace();
        setStatus(next == null ? "All ships placed! Press Start."
                : "Place " + name(next) + " (" + len(next) + ") — "
                + (currentOri == Orientation.HORIZONTAL ? "Horizontal" : "Vertical")
                + " — press R to rotate.");
    }

    private void toggleOrientation() {
        currentOri = (currentOri == Orientation.HORIZONTAL) ? Orientation.VERTICAL : Orientation.HORIZONTAL;
        updatePlacementPrompt();
    }

    private boolean randomPlaceAIFleet() {
        List<ShipType> fleet = buildFleetList();
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        for (ShipType type : fleet) {
            boolean placed = false;
            for (int attempt = 0; attempt < AI_PLACE_ATTEMPTS; attempt++) {
                int row = rng.nextInt(Board.SIZE);
                int col = rng.nextInt(Board.SIZE);
                Orientation o = rng.nextBoolean() ? Orientation.HORIZONTAL : Orientation.VERTICAL;
                if (opponentModel.canPlace(type, row, col, o) == PlacementResult.OK) {
                    opponentModel.place(type, row, col, o);
                    placed = true;
                    break;
                }
            }
            if (!placed) return false;
        }
        return true;
    }

    private List<ShipType> buildFleetList() {
        List<ShipType> list = new ArrayList<>();
        Collections.addAll(list,
                ShipType.BATTLESHIP,
                ShipType.DESTROYER, ShipType.DESTROYER,
                ShipType.SUBMARINE, ShipType.SUBMARINE, ShipType.SUBMARINE);
        return list;
    }

    private void onOpponentCellClicked(int row, int col) {
        if (gameEnded) return;
        if (!aiPlaced || !placementDone) {
            setStatus("Finish placement and press Start.");
            return;
        }
        if (!playerTurn) {
            setStatus("Wait — it's AI's turn.");
            return;
        }

        ShotResult res = opponentModel.shoot(row, col);
        switch (res) {
            case OUT_OF_BOUNDS -> setStatus("Out of bounds. Pick a valid cell.");
            case REPEAT -> setStatus("Already targeted that cell. Choose another.");
            case MISS -> {
                markOpponentMiss(row, col);
                setStatus("Miss at " + coordStr(row, col) + ". AI's turn...");
                endOrAIMove();
            }
            case HIT -> {
                markOpponentHit(row, col);
                tryAiEvadeIfPossible(row, col);
                setStatus("Hit at " + coordStr(row, col) + "! Shoot again.");
                if (!gameEnded && checkWin(opponentModel)) {
                    gameEnded = true;
                    showEnd("You Win! All enemy ships sunk.");
                }
            }
            case SUNK -> {
                Ship sunk = findSunkShipContaining(opponentModel, row, col);
                if (sunk != null) {
                    playerScore += sunk.getType().getScoreValue();
                    updateScores();
                }
                revealShipOnOpponent(sunk);
                setStatus("You sunk enemy " + shipLabel(sunk) + "! Shoot again.");
                if (!gameEnded && checkWin(opponentModel)) {
                    gameEnded = true;
                    showEnd("You Win! All enemy ships sunk.");
                }
            }
        }
    }

    private void endOrAIMove() {
        playerTurn = false;
        setBoardEnabled(opponentBoard, false);
        aiTurnPause.play();
    }

    private void aiShootOnce() {
        if (gameEnded) return;

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int attempts = 0, r, c;
        do {
            r = rng.nextInt(Board.SIZE);
            c = rng.nextInt(Board.SIZE);
            attempts++;
            if (attempts > 2000) {
                return;
            }
        } while (playerModel.isShot(r, c));

        ShotResult res = playerModel.shoot(r, c);
        switch (res) {
            case MISS -> markPlayerMiss(r, c);
            case HIT -> {
                markPlayerHit(r, c);
                Ship s = findShipContaining(playerModel, r, c);
                if (s != null && !s.isSunk() && s.isDamagedNotSunk() && !s.hasMovedAfterDamage()) {
                    pendingMoveShip = s;
                    setStatus("AI hit " + shipLabel(s) + " at " + coordStr(r, c)
                            + ". Move it once with Arrow keys/WASD now (Enter to skip).");
                } else {
                    setStatus("AI hit at " + coordStr(r, c) + "!");
                }
            }
            case SUNK -> {
                Ship sunk = findSunkShipContaining(playerModel, r, c);
                if (sunk != null) {
                    aiScore += sunk.getType().getScoreValue();
                    updateScores();
                }
                revealShipOnPlayer(sunk);
                pendingMoveShip = null;
                setStatus("AI sunk your " + shipLabel(sunk) + " at " + coordStr(r, c) + "!");
            }
            case REPEAT, OUT_OF_BOUNDS -> aiShootOnce();
        }
        if (!gameEnded && checkWin(playerModel)) {
            gameEnded = true;
            showEnd("You Lose! All your ships sunk.");
        }
    }

    private void tryAiEvadeIfPossible(int hitRow, int hitCol) {
        Ship s = findShipContaining(opponentModel, hitRow, hitCol);
        if (s == null || s.isSunk() || s.hasMovedAfterDamage()) return;
        int[][] dirs = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < dirs.length; i++) {
            int j = rng.nextInt(i, dirs.length);
            int[] tmp = dirs[i];
            dirs[i] = dirs[j];
            dirs[j] = tmp;
        }
        for (int[] d : dirs) {
            if (opponentModel.tryMoveDamagedShip(s, d[0], d[1])) break;
        }
    }

    private void markOpponentMiss(int r, int c) {
        Button b = opponentBtns[r][c];
        b.setText(SYM_MISS);
        setCellState(b, "cell-miss");
        b.setDisable(true);
    }

    private void markOpponentHit(int r, int c) {
        Button b = opponentBtns[r][c];
        b.setText(SYM_HIT);
        setCellState(b, "cell-hit");
        b.setDisable(true);
    }

    private void revealShipOnOpponent(Ship ship) {
        if (ship == null) return;
        for (Coord cell : ship.getCells()) {
            Button b = opponentBtns[cell.row][cell.col];
            b.setText(SYM_HIT);
            setCellState(b, "cell-sunk");
            b.setDisable(true);
        }
    }

    private void markPlayerMiss(int r, int c) {
        Button b = playerBtns[r][c];
        if (b.getText() == null || b.getText().isEmpty()) b.setText(SYM_MISS);
        else if (SYM_SHIP.equals(b.getText())) b.setText(SYM_SHIP + "\n" + SYM_MISS);
        setCellState(b, "cell-miss");
        b.setDisable(true);
    }

    private void markPlayerHit(int r, int c) {
        Button b = playerBtns[r][c];
        b.setText(SYM_HIT);
        setCellState(b, "cell-hit");
        b.setDisable(true);
    }

    private void revealShipOnPlayer(Ship ship) {
        if (ship == null) return;
        for (Coord cell : ship.getCells()) {
            Button b = playerBtns[cell.row][cell.col];
            b.setText(SYM_HIT);
            setCellState(b, "cell-sunk");
            b.setDisable(true);
        }
    }

    private void repaintPlayerShipsPreservingShots() {
        for (int r = 0; r < Board.SIZE; r++) {
            for (int c = 0; c < Board.SIZE; c++) {
                Button b = playerBtns[r][c];
                String t = b.getText() == null ? "" : b.getText();
                if (t.contains(SYM_HIT) || t.contains(SYM_MISS)) continue;
                b.setText("");
                b.setDisable(false);
            }
        }
        for (Ship s : playerModel.getShips()) {
            for (Coord cell : s.getCells()) {
                Button b = playerBtns[cell.row][cell.col];
                if (!b.getText().contains(SYM_HIT)) {
                    b.setText(SHIP_EMOJIS.getOrDefault(s.getType(), SYM_SHIP));
                    setCellState(b, "cell-ship");
                    b.setDisable(true);
                }
            }
        }
    }

    private boolean checkWin(Board board) {
        return board.allSunk();
    }

    private void showEnd(String message) {
        setBoardEnabled(playerBoard, false);
        setBoardEnabled(opponentBoard, false);

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Game Over");
        alert.setHeaderText(message);
        alert.setContentText("Would you like to play again?");
        alert.getButtonTypes().setAll(ButtonType.YES, ButtonType.NO);

        Optional<ButtonType> result = alert.showAndWait();
        result.ifPresent(button -> {
            if (button == ButtonType.YES) {
                resetGame();
            } else {
                Platform.exit();
            }
        });
    }

    private void resetGame() {
        gameEnded = false;

        playerScore = 0;
        aiScore = 0;
        updateScores();

        placementDone = false;
        aiPlaced = false;
        playerTurn = true;
        pendingMoveShip = null;

        playerModel.reset();
        opponentModel.reset();

        repaintBoards();

        placementQueue.clear();
        Collections.addAll(placementQueue,
                ShipType.BATTLESHIP,
                ShipType.DESTROYER, ShipType.DESTROYER,
                ShipType.SUBMARINE, ShipType.SUBMARINE, ShipType.SUBMARINE);
        placeIndex = 0;

        setStatus("Place your fleet. Press R to rotate ships.");

        setBoardEnabled(opponentBoard, false);
        setBoardEnabled(playerBoard, true);
    }

    private void repaintBoards() {
        for (int r = 0; r < Board.SIZE; r++) {
            for (int c = 0; c < Board.SIZE; c++) {
                Button pb = playerBtns[r][c];
                pb.setText("");
                pb.setDisable(false);
                clearStateClasses(pb);
                Button ob = opponentBtns[r][c];
                ob.setText("");
                ob.setDisable(true);
                clearStateClasses(ob);
            }
        }
    }

    private Ship findSunkShipContaining(Board board, int row, int col) {
        Coord hit = new Coord(row, col);
        for (Ship s : board.getShips()) {
            if (s.isSunk() && s.getCells().contains(hit)) return s;
        }
        return null;
    }

    private Ship findShipContaining(Board board, int row, int col) {
        Coord p = new Coord(row, col);
        for (Ship s : board.getShips()) {
            if (s.getCells().contains(p)) return s;
        }
        return null;
    }

    private Label headerLabel(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-font-weight: bold;");
        return l;
    }

    private void setBoardEnabled(GridPane board, boolean enabled) {
        if (board == null) return;
        board.setDisable(!enabled);
        for (Node n : board.getChildren()) {
            if (n instanceof Button b) {
                b.setDisable(!enabled);
            }
        }
    }

    private void setStatus(String s) {
        if (statusLabel != null) statusLabel.setText(s);
    }

    private static String name(ShipType t) {
        return switch (t) {
            case BATTLESHIP -> "Battleship";
            case DESTROYER -> "Destroyer";
            case SUBMARINE -> "Submarine";
        };
    }

    private static int len(ShipType t) {
        return t.length();
    }

    private String coordStr(int row, int col) {
        char c = (char) ('A' + col);
        int r = row + 1;
        return "" + c + r;
    }

    private String shipLabel(Ship s) {
        if (s == null) return "ship";
        ShipType t = s.getType();
        return switch (t) {
            case BATTLESHIP -> "Battleship";
            case DESTROYER -> "Destroyer";
            case SUBMARINE -> "Submarine";
        };
    }

    private void applyTheme(boolean dark) {
        if (playerBoard == null || playerBoard.getScene() == null) return;
        var styles = playerBoard.getScene().getStylesheets();
        styles.removeIf(s -> s.endsWith("light-theme.css") || s.endsWith("dark-theme.css"));
        String css = dark ? "/css/dark-theme.css" : "/css/light-theme.css";
        styles.add(getClass().getResource(css).toExternalForm());
    }

    private void setCellState(Button b, String stateClass) {
        if (b == null) return;
        clearStateClasses(b);
        if (stateClass != null && !stateClass.isEmpty()) {
            b.getStyleClass().add(stateClass);
        }
    }

    private void clearStateClasses(Button b) {
        b.getStyleClass().removeAll("cell-ship", "cell-hit", "cell-miss", "cell-sunk");
    }

    private void updateScores() {
        if (playerScoreLabel != null) playerScoreLabel.setText(String.valueOf(playerScore));
        if (aiScoreLabel != null) aiScoreLabel.setText(String.valueOf(aiScore));
    }

    private final String SYM_SHIP = "■";
    private final String SYM_MISS = "•";
    private final String SYM_HIT = "X";

}
