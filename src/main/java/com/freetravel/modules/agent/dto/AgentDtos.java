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
    }

    @Data
    public static class ReplanRequest {
        @NotNull
        private String sourceRouteId;
        private List<String> lockedNodeIds;
        private String userPrompt;
        private Integer version;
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
        private List<Map<String, Object>> events;
    }
}
