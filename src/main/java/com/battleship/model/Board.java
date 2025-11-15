package com.battleship.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashSet;

public final class Board {

    public static final int SIZE = 9;

    private final Cell[][] grid = new Cell[SIZE][SIZE];

    private final List<Ship> ships = new ArrayList<>();

    public Board() {
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                grid[r][c] = new Cell();
            }
        }
    }

    public List<Ship> getShips() {
        return Collections.unmodifiableList(ships);
    }

    public boolean inBounds(int row, int col) {
        return row >= 0 && row < SIZE && col >= 0 && col < SIZE;
    }

    /** Reset the board to an empty state, clearing ships and shots */
    public void reset() {
        ships.clear();
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                grid[r][c].setShip(null);
                grid[r][c].markUnshot();
            }
        }
    }

    /** Check if a ship of given type can be placed at start (row,col) with orientation. */
    public PlacementResult canPlace(ShipType type, int row, int col, Orientation o) {
        int len = type.length();
        for (int i = 0; i < len; i++) {
            int r = row + (o == Orientation.VERTICAL ? i : 0);
            int c = col + (o == Orientation.HORIZONTAL ? i : 0);
            if (!inBounds(r, c)) return PlacementResult.OUT_OF_BOUNDS;
            if (grid[r][c].hasShip()) return PlacementResult.OVERLAP;
        }
        return PlacementResult.OK;
    }

    /** Place the ship if valid. Returns the placed Ship, or null on invalid. */
    public Ship place(ShipType type, int row, int col, Orientation o) {
        PlacementResult check = canPlace(type, row, col, o);
        if (check != PlacementResult.OK) return null;
        Ship ship = new Ship(type);
        int len = type.length();
        for (int i = 0; i < len; i++) {
            int r = row + (o == Orientation.VERTICAL ? i : 0);
            int c = col + (o == Orientation.HORIZONTAL ? i : 0);
            Coord coord = new Coord(r, c);
            ship.addCell(coord);
            grid[r][c].setShip(ship);
        }
        ships.add(ship);
        return ship;
    }

    /** Fire at (row,col). Returns result and updates state. */
    public ShotResult shoot(int row, int col) {
        if (!inBounds(row, col)) return ShotResult.OUT_OF_BOUNDS;
        Cell cell = grid[row][col];
        if (cell.isShot()) return ShotResult.REPEAT;
        cell.markShot();
        if (!cell.hasShip()) return ShotResult.MISS;
        Ship ship = cell.getShip();
        ship.registerHit(new Coord(row, col));
        return ship.isSunk() ? ShotResult.SUNK : ShotResult.HIT;
    }

    /** True if all ships are sunk. */
    public boolean allSunk() {
        if (ships.isEmpty()) return false;
        for (Ship s : ships) {
            if (!s.isSunk()) return false;
        }
        return true;
    }

    /** For Stage 7: attempt to shift a damaged (not sunk) ship by dx,dy exactly 1 step. */
    public boolean tryMoveDamagedShip(Ship ship, int dRow, int dCol) {
        if (ship == null || ship.isSunk() || !ship.isDamagedNotSunk() || ship.hasMovedAfterDamage())
            return false;
        if (Math.abs(dRow) + Math.abs(dCol) != 1) return false; // exactly one step

        Set<Coord> newCells = new LinkedHashSet<>();
        for (Coord c : ship.getCells()) {
            int nr = c.row + dRow, nc = c.col + dCol;
            if (!inBounds(nr, nc)) return false;
            if (grid[nr][nc].hasShip() && grid[nr][nc].getShip() != ship) return false;
            newCells.add(new Coord(nr, nc));
        }

        // Clear current cells in grid
        for (Coord c : ship.getCells()) grid[c.row][c.col].setShip(null);
        // Place at new cells in grid
        for (Coord c : newCells) grid[c.row][c.col].setShip(ship);

        ship.replaceCells(newCells);
        ship.shiftHits(dRow, dCol);
        ship.markMovedAfterDamage();

        return true;
    }

    /** Returns whether (row,col) has been shot already. */
    public boolean isShot(int row, int col) {
        return inBounds(row, col) && grid[row][col].isShot();
    }

    /** Returns whether (row,col) has a ship. */
    public boolean hasShip(int row, int col) {
        return inBounds(row, col) && grid[row][col].hasShip();
    }
}
