package com.freetravel.modules.itinerary.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

public final class ItineraryDtos {

    private ItineraryDtos() {
    }

    @Data
    public static class SaveRequest {
        private String routeId;
        private String title;
        @NotNull
        private RouteDTO route;
    }

    @Data
    public static class RouteSummary {
        private String routeId;
        private String title;
        private Integer version;
        private String updatedAt;
    }

    @Data
    public static class PatchNodesRequest {
        @NotNull
        private Integer version;
        @NotNull
        private List<RouteDTO.Node> nodes;
        private Integer dayIndex;
    }
}
