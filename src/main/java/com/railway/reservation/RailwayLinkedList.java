package com.railway.reservation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** A small singly linked list used by the reservation domain collections. */
public class RailwayLinkedList<T> {
    private Node<T> head;
    private int size;

    public void add(T value) {
        Node<T> node = new Node<>(value);
        if (head == null) {
            head = node;
        } else {
            Node<T> current = head;
            while (current.next != null) {
                current = current.next;
            }
            current.next = node;
        }
        size++;
    }

    public T find(Predicate<T> condition) {
        Node<T> current = head;
        while (current != null) {
            if (condition.test(current.value)) {
                return current.value;
            }
            current = current.next;
        }
        return null;
    }

    public boolean remove(Predicate<T> condition) {
        Node<T> previous = null;
        Node<T> current = head;
        while (current != null) {
            if (condition.test(current.value)) {
                if (previous == null) {
                    head = current.next;
                } else {
                    previous.next = current.next;
                }
                size--;
                return true;
            }
            previous = current;
            current = current.next;
        }
        return false;
    }

    public List<T> toList() {
        List<T> values = new ArrayList<>(size);
        Node<T> current = head;
        while (current != null) {
            values.add(current.value);
            current = current.next;
        }
        return values;
    }

    public int size() {
        return size;
    }

    private static class Node<T> {
        private final T value;
        private Node<T> next;

        private Node(T value) {
            this.value = value;
        }
    }
}