package com.battleship.model;

/**
 * Different types of ships with their lengths and score values.
 */
public enum ShipType {
    BATTLESHIP(4, 50),
    DESTROYER(3, 30),
    SUBMARINE(2, 20);

    private final int length;
    private final int scoreValue;

    ShipType(int length, int scoreValue) {
        this.length = length;
        this.scoreValue = scoreValue;
    }

    /**
     * Returns the length of the ship type.
     */
    public int length() {
        return length;
    }

    /**
     * Returns the score value awarded when the ship is sunk.
     */
    public int getScoreValue() {
        return scoreValue;
    }
}
