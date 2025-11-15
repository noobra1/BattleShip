package com.battleship.model;

import java.util.LinkedHashSet;
import java.util.Set;

/** A placed ship with occupied coordinates and hit tracking. */
public final class Ship {
    private final ShipType type;
    private final Set<Coord> cells = new LinkedHashSet<>();
    private final Set<Coord> hits  = new LinkedHashSet<>();
    private boolean movedAfterDamage = false; // for Stage 7 bonus

    Ship(ShipType type) { this.type = type; }

    public ShipType getType() { return type; }
    public Set<Coord> getCells() { return Set.copyOf(cells); }
    public Set<Coord> getHits()  { return Set.copyOf(hits); }

    void addCell(Coord c) { cells.add(c); }

    /** Register a hit at coordinate c (must be one of this ship’s cells). */
    void registerHit(Coord c) { if (cells.contains(c)) hits.add(c); }

    public boolean isSunk() { return hits.size() == cells.size(); }

    public boolean isDamagedNotSunk() { return !hits.isEmpty() && !isSunk(); }

    public boolean hasMovedAfterDamage() { return movedAfterDamage; }
    public void markMovedAfterDamage() { this.movedAfterDamage = true; }
    // ADD inside com.battleship.model.Ship
    void replaceCells(java.util.Set<Coord> newCells) {
        this.cells.clear();
        this.cells.addAll(newCells);
    }
    void shiftHits(int dRow, int dCol) {
        java.util.Set<Coord> shifted = new java.util.LinkedHashSet<>();
        for (Coord h : this.hits) shifted.add(new Coord(h.row + dRow, h.col + dCol));
        this.hits.clear();
        this.hits.addAll(shifted);
    }
}