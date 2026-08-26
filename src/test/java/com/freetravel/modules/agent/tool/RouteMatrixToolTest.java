package com.freetravel.modules.agent.tool;

import com.freetravel.modules.integration.mock.MockRouteMatrixAdapter;
import com.freetravel.modules.integration.port.RouteMatrixPort;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RouteMatrixToolTest {

    private final RouteMatrixTool tool = new RouteMatrixTool(new MockRouteMatrixAdapter());

    @Test
    void routeMatrixReturnsLegsBetweenPoints() {
        List<RouteMatrixPort.Point> points = List.of(
                new RouteMatrixPort.Point("poi_a", 0, 0),
                new RouteMatrixPort.Point("poi_b", 0, 0),
                new RouteMatrixPort.Point("poi_c", 0, 0));

        List<RouteMatrixPort.Leg> legs = tool.routeMatrix(points);

        assertThat(legs).hasSize(2);
        assertThat(legs.get(0).fromPoiId()).isEqualTo("poi_a");
        assertThat(legs.get(0).toPoiId()).isEqualTo("poi_b");
        assertThat(legs.get(0).mode()).isEqualTo("WALK");
        assertThat(legs.get(0).durationMinutes()).isPositive();
        assertThat(legs.get(1).fromPoiId()).isEqualTo("poi_b");
        assertThat(legs.get(1).toPoiId()).isEqualTo("poi_c");
    }

    @Test
    void routeMatrixReturnsEmptyForSinglePoint() {
        List<RouteMatrixPort.Leg> legs = tool.routeMatrix(
                List.of(new RouteMatrixPort.Point("poi_a", 0, 0)));
        assertThat(legs).isEmpty();
    }
}
