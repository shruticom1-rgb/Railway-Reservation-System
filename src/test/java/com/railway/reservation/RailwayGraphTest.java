package com.railway.reservation;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RailwayGraphTest {

    @Test
    void shouldFindShortestRouteUsingAdjacencyList() {
        RailwayGraph graph = new RailwayGraph();
        graph.addRoute("Bengaluru", "Hyderabad", 500);
        graph.addRoute("Hyderabad", "Jabalpur", 700);
        graph.addRoute("Bengaluru", "Chennai", 350);

        RailwayGraph.ShortestRoute result = graph.findShortestRoute("Bengaluru", "Jabalpur");

        assertThat(result.path()).containsExactly("Bengaluru", "Hyderabad", "Jabalpur");
        assertThat(result.totalDistance()).isEqualTo(1200);
    }

    @Test
    void shouldNormalizeStationNamesAndTrimInput() {
        RailwayGraph graph = new RailwayGraph();
        graph.addStation("  Bangalore  ");
        graph.addRoute("Bengaluru", "Jabalpur", 900);

        RailwayGraph.ShortestRoute result = graph.findShortestRoute(" bangalore ", "Jabalpur");

        assertThat(result.path()).containsExactly("Bengaluru", "Jabalpur");
        assertThat(result.totalDistance()).isEqualTo(900);
    }

    @Test
    void shouldRejectUnknownStations() {
        RailwayGraph graph = new RailwayGraph();

        assertThatThrownBy(() -> graph.findShortestRoute("Unknown", "Jabalpur"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown");
    }

    @Test
    void shouldReportWhenNoRouteExists() {
        RailwayGraph graph = new RailwayGraph();
        graph.addStation("Bengaluru");
        graph.addStation("Jabalpur");

        RailwayGraph.ShortestRoute result = graph.findShortestRoute("Bengaluru", "Jabalpur");

        assertThat(result.path()).isEmpty();
        assertThat(result.totalDistance()).isZero();
    }

    @Test
    void shouldExposeShortestRouteResultFromReservationService() {
        JdbcTemplate jdbcTemplate = new JdbcTemplate() {
            @Override
            public void execute(String sql) {
            }

            @Override
            public <T> T queryForObject(String sql, Class<T> requiredType) {
                return requiredType.cast(100000);
            }
        };

        ReservationService service = new ReservationService(jdbcTemplate);

        Map<String, Object> result = service.findShortestRoute("Bengaluru", "Ahmedabad");

        assertThat(result).containsEntry("found", true);
        assertThat((List<String>) result.get("route")).contains("Bengaluru", "Hyderabad", "Ahmedabad");
        assertThat(result.get("totalDistance")).isEqualTo(1480);
        assertThat(result.get("algorithm")).isEqualTo("Dijkstra's Algorithm");
    }
}
