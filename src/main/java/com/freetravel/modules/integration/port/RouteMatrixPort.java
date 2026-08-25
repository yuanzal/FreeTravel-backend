package com.freetravel.modules.integration.port;

import java.util.List;

public interface RouteMatrixPort {

    record Point(String poiId, double lat, double lng) {
    }

    record Leg(String fromPoiId, String toPoiId, String mode, int durationMinutes, int distanceMeters) {
    }

    List<Leg> matrix(List<Point> points);
}
