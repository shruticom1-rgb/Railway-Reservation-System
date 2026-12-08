package com.railway.reservation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A binary search tree that stores trains ordered by their numeric train number.
 */
public class RailwayTree {
    private TrainTreeNode root;

    public void insert(ReservationService.TrainState train) {
        if (train == null) {
            throw new IllegalArgumentException("Train is required");
        }
        root = insert(root, train);
    }

    public ReservationService.TrainState search(String trainNumber) {
        if (trainNumber == null || trainNumber.isBlank()) {
            throw new IllegalArgumentException("Train number is required");
        }
        return search(root, trainNumber);
    }

    public List<ReservationService.TrainState> inorderTraversal() {
        List<ReservationService.TrainState> trains = new ArrayList<>();
        inorderTraversal(root, trains);
        return Collections.unmodifiableList(trains);
    }

    public List<ReservationService.TrainState> preorderTraversal() {
        List<ReservationService.TrainState> trains = new ArrayList<>();
        preorderTraversal(root, trains);
        return Collections.unmodifiableList(trains);
    }

    public List<ReservationService.TrainState> postorderTraversal() {
        List<ReservationService.TrainState> trains = new ArrayList<>();
        postorderTraversal(root, trains);
        return Collections.unmodifiableList(trains);
    }

    private TrainTreeNode insert(TrainTreeNode current, ReservationService.TrainState train) {
        if (current == null) {
            return new TrainTreeNode(train);
        }

        int comparison = compareTrainNumbers(current.getTrain().trainNumber, train.trainNumber);
        if (comparison == 0) {
            return current;
        }
        if (comparison > 0) {
            current.setLeft(insert(current.getLeft(), train));
        } else {
            current.setRight(insert(current.getRight(), train));
        }
        return current;
    }

    private ReservationService.TrainState search(TrainTreeNode current, String trainNumber) {
        if (current == null) {
            return null;
        }

        int comparison = compareTrainNumbers(current.getTrain().trainNumber, trainNumber);
        if (comparison == 0) {
            return current.getTrain();
        }
        if (comparison > 0) {
            return search(current.getLeft(), trainNumber);
        }
        return search(current.getRight(), trainNumber);
    }

    private void inorderTraversal(TrainTreeNode current, List<ReservationService.TrainState> trains) {
        if (current == null) {
            return;
        }
        inorderTraversal(current.getLeft(), trains);
        trains.add(current.getTrain());
        inorderTraversal(current.getRight(), trains);
    }

    private void preorderTraversal(TrainTreeNode current, List<ReservationService.TrainState> trains) {
        if (current == null) {
            return;
        }
        trains.add(current.getTrain());
        preorderTraversal(current.getLeft(), trains);
        preorderTraversal(current.getRight(), trains);
    }

    private void postorderTraversal(TrainTreeNode current, List<ReservationService.TrainState> trains) {
        if (current == null) {
            return;
        }
        postorderTraversal(current.getLeft(), trains);
        postorderTraversal(current.getRight(), trains);
        trains.add(current.getTrain());
    }

    private int compareTrainNumbers(String left, String right) {
        int leftNumber = parseTrainNumber(left);
        int rightNumber = parseTrainNumber(right);
        return Integer.compare(leftNumber, rightNumber);
    }

    private int parseTrainNumber(String trainNumber) {
        if (trainNumber == null) {
            throw new IllegalArgumentException("Train number is required");
        }
        try {
            return Integer.parseInt(trainNumber.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid train number: " + trainNumber, exception);
        }
    }
}
