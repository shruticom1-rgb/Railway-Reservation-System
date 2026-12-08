package com.railway.reservation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * A railway network represented by an adjacency list.
 * Each station is a vertex and each route is a weighted edge in kilometres.
 */
public class RailwayGraph {
    private final Map<String, List<Route>> adjacencyList = new HashMap<>();

    public void addStation(String station) {
        String normalized = normalizeStation(station);
        adjacencyList.computeIfAbsent(normalized, key -> new ArrayList<>());
    }

    public void addRoute(String from, String to, int distance) {
        String normalizedFrom = normalizeStation(from);
        String normalizedTo = normalizeStation(to);
        if (normalizedFrom.equals(normalizedTo)) {
            throw new IllegalArgumentException("A station cannot have a route to itself");
        }
        if (distance < 0) {
            throw new IllegalArgumentException("Route distance cannot be negative");
        }

        addStation(normalizedFrom);
        addStation(normalizedTo);
        adjacencyList.get(normalizedFrom).add(new Route(normalizedTo, distance));
        adjacencyList.get(normalizedTo).add(new Route(normalizedFrom, distance));
    }

    public ShortestRoute findShortestRoute(String from, String to) {
        String normalizedFrom = normalizeStation(from);
        String normalizedTo = normalizeStation(to);

        if (!adjacencyList.containsKey(normalizedFrom)) {
            throw new IllegalArgumentException("Station not found: " + from.trim());
        }
        if (!adjacencyList.containsKey(normalizedTo)) {
            throw new IllegalArgumentException("Station not found: " + to.trim());
        }
        if (normalizedFrom.equals(normalizedTo)) {
            return new ShortestRoute(List.of(normalizedFrom), 0);
        }

        Map<String, Integer> shortestDistances = new HashMap<>();
        Map<String, String> previousStations = new HashMap<>();
        PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparingInt(node -> node.distance));
        Set<String> visited = new LinkedHashSet<>();

        shortestDistances.put(normalizedFrom, 0);
        queue.add(new Node(normalizedFrom, 0));

        while (!queue.isEmpty()) {
            Node current = queue.poll();
            String station = current.station;

            if (visited.contains(station)) {
                continue;
            }
            visited.add(station);

            for (Route route : adjacencyList.getOrDefault(station, Collections.emptyList())) {
                if (visited.contains(route.destination())) {
                    continue;
                }

                int alternateDistance = shortestDistances.getOrDefault(station, Integer.MAX_VALUE) + route.distance();
                if (alternateDistance < shortestDistances.getOrDefault(route.destination(), Integer.MAX_VALUE)) {
                    shortestDistances.put(route.destination(), alternateDistance);
                    previousStations.put(route.destination(), station);
                    queue.add(new Node(route.destination(), alternateDistance));
                }
            }
        }

        if (!shortestDistances.containsKey(normalizedTo)) {
            return new ShortestRoute(List.of(), 0);
        }

        List<String> path = buildPath(previousStations, normalizedFrom, normalizedTo);
        return new ShortestRoute(path, shortestDistances.get(normalizedTo));
    }

    public List<String> getStations() {
        List<String> stations = new ArrayList<>(adjacencyList.keySet());
        stations.sort(String.CASE_INSENSITIVE_ORDER);
        return stations;
    }

    private List<String> buildPath(Map<String, String> previousStations, String from, String to) {
        List<String> path = new ArrayList<>();
        String current = to;

        while (current != null) {
            path.add(current);
            if (current.equals(from)) {
                break;
            }
            current = previousStations.get(current);
        }

        if (!path.get(path.size() - 1).equals(from)) {
            return List.of();
        }

        Collections.reverse(path);
        return path;
    }

    private String normalizeStation(String station) {
        if (station == null) {
            throw new IllegalArgumentException("Station name is required");
        }
        String normalized = station.trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Station name is required");
        }
        String canonical = normalized.replaceAll("\\s+", " ");
        if (canonical.equalsIgnoreCase("Bangalore")) {
            return "Bengaluru";
        }
        return canonical;
    }

    public record ShortestRoute(List<String> path, int totalDistance) {
        public ShortestRoute {
            path = List.copyOf(path == null ? List.of() : path);
        }
    }

    private record Node(String station, int distance) {
    }
}
