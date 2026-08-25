package com.freetravel.modules.agent.tool;

import com.freetravel.modules.integration.port.RouteMatrixPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class RouteMatrixTool {

    private final RouteMatrixPort routeMatrixPort;

    /** Tool: route_matrix */
    public List<RouteMatrixPort.Leg> routeMatrix(List<RouteMatrixPort.Point> points) {
        return routeMatrixPort.matrix(points);
    }
}
