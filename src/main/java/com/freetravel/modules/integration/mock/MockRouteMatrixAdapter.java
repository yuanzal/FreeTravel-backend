package com.freetravel.modules.integration.mock;

import com.freetravel.modules.integration.port.RouteMatrixPort;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** 一期默认 Mock，后续可替换为地图 API 实现 */
@Component
public class MockRouteMatrixAdapter implements RouteMatrixPort {

    @Override
    public List<Leg> matrix(List<Point> points) {
        List<Leg> legs = new ArrayList<>();
        for (int i = 0; i + 1 < points.size(); i++) {
            Point a = points.get(i);
            Point b = points.get(i + 1);
            legs.add(new Leg(a.poiId(), b.poiId(), "WALK", 15 + i * 5, 800 + i * 200));
        }
        return legs;
    }
}
