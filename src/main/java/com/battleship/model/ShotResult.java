package com.battleship.model;

public enum ShotResult {
    MISS,
    HIT,
    SUNK,
    REPEAT,        // already shot here
    OUT_OF_BOUNDS  // bad target
}