package com.battleship.model;

/** One board cell: tracks whether shot and which ship occupies it (if any). */
public final class Cell {
    private boolean shot;
    private Ship ship; // null if empty

    public boolean isShot() { return shot; }
    public void markShot() { this.shot = true; }

    public boolean hasShip() { return ship != null; }
    public Ship getShip() { return ship; }
    void setShip(Ship ship) { this.ship = ship; }
    /**
     * Marks this cell as not shot.
     */
    public void markUnshot() {
        this.shot = false;
    }

}