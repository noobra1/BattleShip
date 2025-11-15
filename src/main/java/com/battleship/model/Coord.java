package com.battleship.model;

import java.util.Objects;

/** Immutable board coordinate (row, col) with 0-based indices. */
public final class Coord {
    public final int row;
    public final int col;

    public Coord(int row, int col) {
        this.row = row; this.col = col;
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Coord c)) return false;
        return row == c.row && col == c.col;
    }
    @Override public int hashCode() { return Objects.hash(row, col); }
    @Override public String toString() { return "(" + row + "," + col + ")"; }
}