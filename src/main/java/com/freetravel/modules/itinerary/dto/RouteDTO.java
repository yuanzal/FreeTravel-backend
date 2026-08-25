package com.freetravel.modules.itinerary.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * RouteDTO 骨架：Route → days[] → nodes[] → transitToNext
 */
@Data
public class RouteDTO {
    private String routeId;
    private Integer version;
    private String title;
    private String generatedBy;
    private String agentTaskId;
    private String promptVersion;
    private String enrichmentStatus;
    private List<DayPlan> days;
    private Map<String, Object> meta;

    @Data
    public static class DayPlan {
        private Integer dayIndex;
        private String cityId;
        private List<Node> nodes;
    }

    @Data
    public static class Node {
        private String nodeId;
        private String poiId;
        private String startTime;
        private String endTime;
        private TransitToNext transitToNext;
    }

    @Data
    public static class TransitToNext {
        private String mode;
        private Integer durationMinutes;
        private Integer distanceMeters;
    }
}
