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
