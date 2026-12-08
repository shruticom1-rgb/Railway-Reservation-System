package com.railway.reservation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RailwayTreeTest {

    @Test
    void shouldInsertAndSearchTrainByNumericTrainNumber() {
        RailwayTree tree = new RailwayTree();
        ReservationService.TrainState train1 = new ReservationService.TrainState("12295", "Sanghamitra SF Express", "Bengaluru", "Jabalpur", "09:15 AM", "17:10", 280, 44, 580);
        ReservationService.TrainState train2 = new ReservationService.TrainState("12001", "Rajdhani Express", "New Delhi", "Mumbai Central", "16:55", "08:35", 940, 48, 1840);
        ReservationService.TrainState train3 = new ReservationService.TrainState("12951", "Mumbai Rajdhani", "New Delhi", "Mumbai Central", "17:15", "08:35", 920, 22, 2150);

        tree.insert(train1);
        tree.insert(train2);
        tree.insert(train3);

        assertThat(tree.search("12295")).isSameAs(train1);
        assertThat(tree.search("12951")).isSameAs(train3);
        assertThat(tree.search("99999")).isNull();
    }

    @Test
    void shouldTraverseTrainsInNumericOrder() {
        RailwayTree tree = new RailwayTree();
        tree.insert(new ReservationService.TrainState("12951", "Mumbai Rajdhani", "New Delhi", "Mumbai Central", "17:15", "08:35", 920, 22, 2150));
        tree.insert(new ReservationService.TrainState("12001", "Rajdhani Express", "New Delhi", "Mumbai Central", "16:55", "08:35", 940, 48, 1840));
        tree.insert(new ReservationService.TrainState("12295", "Sanghamitra SF Express", "Bengaluru", "Jabalpur", "09:15 AM", "17:10", 280, 44, 580));

        List<String> trainNumbers = tree.inorderTraversal().stream()
                .map(train -> train.trainNumber)
                .toList();

        assertThat(trainNumbers).containsExactly("12001", "12295", "12951");
    }

    @Test
    void shouldSupportPreorderAndPostorderTraversal() {
        RailwayTree tree = new RailwayTree();
        tree.insert(new ReservationService.TrainState("12001", "Rajdhani Express", "New Delhi", "Mumbai Central", "16:55", "08:35", 940, 48, 1840));
        tree.insert(new ReservationService.TrainState("12295", "Sanghamitra SF Express", "Bengaluru", "Jabalpur", "09:15 AM", "17:10", 280, 44, 580));

        assertThat(tree.preorderTraversal().stream().map(train -> train.trainNumber))
                .containsExactly("12001", "12295");
        assertThat(tree.postorderTraversal().stream().map(train -> train.trainNumber))
                .containsExactly("12295", "12001");
    }
}
