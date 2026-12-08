package com.railway.reservation;

/**
 * A node in a binary search tree for railway trains.
 * The BST orders trains by the numeric value of their train number.
 */
public class TrainTreeNode {
    private final ReservationService.TrainState train;
    private TrainTreeNode left;
    private TrainTreeNode right;

    public TrainTreeNode(ReservationService.TrainState train) {
        if (train == null) {
            throw new IllegalArgumentException("Train is required");
        }
        this.train = train;
    }

    public ReservationService.TrainState getTrain() {
        return train;
    }

    public TrainTreeNode getLeft() {
        return left;
    }

    public void setLeft(TrainTreeNode left) {
        this.left = left;
    }

    public TrainTreeNode getRight() {
        return right;
    }

    public void setRight(TrainTreeNode right) {
        this.right = right;
    }
}
