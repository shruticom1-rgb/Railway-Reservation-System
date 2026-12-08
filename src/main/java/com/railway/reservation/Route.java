package com.railway.reservation;

/**
 * An undirected railway route is represented by a weighted edge.
 * The distance value is measured in kilometres.
 */
public record Route(String destination, int distance) {
    public Route {
        if (destination == null || destination.isBlank()) {
            throw new IllegalArgumentException("Route destination is required");
        }
        if (distance < 0) {
            throw new IllegalArgumentException("Route distance cannot be negative");
        }
    }
}
