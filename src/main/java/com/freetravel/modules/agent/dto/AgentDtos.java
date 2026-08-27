package com.freetravel.modules.agent.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;
import java.util.Map;

public final class AgentDtos {

    private AgentDtos() {
    }

    @Data
    public static class PlanRequest {
        @NotEmpty
        private List<String> destinations;
        @NotNull
        @Min(1)
        private Integer days;
        private String budget;
        private String passportCountry;
        private String userPrompt;
        private String conversationId;
        /** replan 时携带 */
        private String sourceRouteId;
        private List<String> lockedNodeIds;
        private Integer replanDayIndex;
        private Integer sourceVersion;
        /** M9-F5：OPTIMIZE 时走轻量流水线（可跳过 Research） */
        private String mode;
        private Boolean skipResearch;
    }

    @Data
    public static class ReplanRequest {
        @NotNull
        private String sourceRouteId;
        private List<String> lockedNodeIds;
        private String userPrompt;
        private Integer version;
        /** 指定重规划的天；为空则重规划所有未锁定天 */
        private Integer replanDayIndex;
    }

    /** M9-F4：AI 建议（不写行程库） */
    @Data
    public static class SuggestRequest {
        @NotNull
        private String routeId;
        private Integer dayIndex;
        private String userPrompt;
    }

    @Data
    public static class SuggestionItem {
        private String poiId;
        private String nameCn;
        private String nameEn;
        private String brief;
        private Integer dayIndex;
        private String startTime;
        private String endTime;
        private String reason;
        /** ADD 调 POST nodes；PATCH 调 PATCH nodes */
        private String action;
    }

    @Data
    public static class SuggestResponse {
        private String promptVersion;
        private String taskId;
        private List<SuggestionItem> suggestions;
    }

    /** M9-F5：AI 优化（新 taskId + SSE） */
    @Data
    public static class OptimizeRequest {
        @NotNull
        private String routeId;
        private Integer version;
        /** 为空则优化全程 */
        private Integer dayIndex;
        private List<String> lockedNodeIds;
        private String userPrompt;
    }

    @Data
    public static class AgentTaskDTO {
        private String taskId;
        private String status;
        private String conversationId;
        private String routeId;
        private String enrichmentStatus;
        private String errorCode;
        private String errorMessage;
    }

    @Data
    public static class PlanningBrief {
        private List<String> destinations;
        private Integer days;
        private String budget;
        private String pace;
        private List<String> themes;
        private String constraints;
        private String passportCountry;
    }

    @Data
    public static class TraceView {
        private String taskId;
        private String status;
        private String routeId;
        private String createdAt;
        private Integer eventCount;
        private List<Map<String, Object>> events;
    }
}
