package com.freetravel.modules.itinerary.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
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
        private Integer dayCount;
        private String coverImageUrl;
    }

    @Data
    public static class PatchNodesRequest {
        @NotNull
        private Integer version;
        @NotNull
        private List<RouteDTO.Node> nodes;
        private Integer dayIndex;
    }

    @Data
    public static class UpdateTitleRequest {
        @NotBlank
        private String title;
    }

    /** M9-F1：新增节点 */
    @Data
    public static class AddNodeRequest {
        @NotNull
        private Integer version;
        @NotNull
        private Integer dayIndex;
        @NotBlank
        private String poiId;
        private String startTime;
        private String endTime;
    }

    /** M9-F3：同天排序 / 跨天移动（带 version） */
    @Data
    public static class ReorderNodesRequest {
        @NotNull
        private Integer version;
        @NotEmpty
        @jakarta.validation.Valid
        private List<DayOrder> days;
    }

    @Data
    public static class DayOrder {
        @NotNull
        private Integer dayIndex;
        @NotNull
        private List<String> nodeIds;
    }
}
