package com.freetravel.modules.agent.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.config.AgentProperties;
import com.freetravel.modules.agent.dto.AgentDtos;
import com.freetravel.modules.itinerary.dto.RouteDTO;
import com.freetravel.modules.resource.dto.ResourceDtos;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * OpenAI 兼容 Chat Completions；无 API Key 时回退 Stub 逻辑。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "freetravel.agent.mock-llm", havingValue = "false")
@RequiredArgsConstructor
public class OpenAiLlmAdapter implements LlmPort {

    private final AgentProperties properties;
    private final ObjectMapper objectMapper;
    private final StubLlmAdapter stubFallback;

    @Override
    public String promptVersion() {
        return "openai-" + properties.getLlm().getModel();
    }

    @Override
    public AgentDtos.PlanningBrief parseIntent(AgentDtos.PlanRequest request) {
        if (!hasApiKey()) {
            return stubFallback.parseIntent(request);
        }
        String system = """
                你是旅行规划助手。根据用户约束输出 JSON，字段：
                destinations(数组), days(整数), budget(LOW|MID|HIGH), passportCountry, pace(relaxed|normal|fast),
                themes(字符串数组), constraints(用户原文约束)。
                只输出 JSON，无 markdown。
                """;
        String user = writeJson(Map.of(
                "destinations", request.getDestinations(),
                "days", request.getDays(),
                "budget", request.getBudget(),
                "passportCountry", request.getPassportCountry(),
                "userPrompt", request.getUserPrompt()));
        try {
            String content = chat(system, user);
            return objectMapper.readValue(extractJson(content), AgentDtos.PlanningBrief.class);
        } catch (Exception e) {
            log.warn("LLM intent parse failed, fallback stub: {}", e.getMessage());
            return stubFallback.parseIntent(request);
        }
    }

    @Override
    public RouteDTO draftPlan(
            String taskId,
            AgentDtos.PlanningBrief brief,
            List<ResourceDtos.PoiBrief> pois,
            ReplanContext replanContext) {
        if (!hasApiKey()) {
            return stubFallback.draftPlan(taskId, brief, pois, replanContext);
        }
        Set<String> allowedPoiIds = pois.stream().map(ResourceDtos.PoiBrief::getPoiId).collect(Collectors.toSet());
        String system = """
                你是行程规划器。根据 brief 与候选 POI 生成 RouteDTO JSON：
                { "title": "...", "days": [ { "dayIndex": 1, "cityId": "PAR", "nodes": [
                  { "nodeId": "n_xxx", "poiId": "poi_xxx", "startTime": "09:00", "endTime": "12:00" }
                ] } ] }
                规则：poiId 必须来自候选列表；每天最多 3 个节点；nodeId 唯一。
                只输出 JSON，无 markdown。
                """;
        String user = writeJson(Map.of(
                "brief", brief,
                "candidatePois", pois.stream().limit(30).toList(),
                "replan", replanContext != null && replanContext.isReplan()));
        try {
            String content = chat(system, user);
            RouteDTO route = objectMapper.readValue(extractJson(content), RouteDTO.class);
            route.setGeneratedBy("AGENT_PLAN_EXECUTE");
            route.setAgentTaskId(taskId);
            route.setPromptVersion(promptVersion());
            if (route.getVersion() == null) {
                route.setVersion(1);
            }
            filterUnknownPois(route, allowedPoiIds);
            if (route.getDays() == null || route.getDays().isEmpty()) {
                throw new IllegalStateException("LLM returned empty days");
            }
            return route;
        } catch (Exception e) {
            log.warn("LLM plan failed, fallback stub: {}", e.getMessage());
            return stubFallback.draftPlan(taskId, brief, pois, replanContext);
        }
    }

    private void filterUnknownPois(RouteDTO route, Set<String> allowed) {
        if (route.getDays() == null) {
            return;
        }
        for (RouteDTO.DayPlan day : route.getDays()) {
            if (day.getNodes() == null) {
                continue;
            }
            day.setNodes(day.getNodes().stream()
                    .filter(n -> n.getPoiId() != null && allowed.contains(n.getPoiId()))
                    .toList());
        }
    }

    private String chat(String system, String user) {
        AgentProperties.Llm llm = properties.getLlm();
        RestClient client = RestClient.builder()
                .baseUrl(llm.getBaseUrl())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + llm.getApiKey())
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
        Map<String, Object> body = Map.of(
                "model", llm.getModel(),
                "temperature", 0.2,
                "messages", List.of(
                        Map.of("role", "system", "content", system),
                        Map.of("role", "user", "content", user)));
        String response = client.post()
                .uri("/chat/completions")
                .body(body)
                .retrieve()
                .body(String.class);
        try {
            JsonNode root = objectMapper.readTree(response);
            return root.path("choices").path(0).path("message").path("content").asText();
        } catch (Exception e) {
            throw new IllegalStateException("Invalid LLM response", e);
        }
    }

    private String extractJson(String content) {
        String trimmed = content.trim();
        if (trimmed.startsWith("```")) {
            int start = trimmed.indexOf('\n');
            int end = trimmed.lastIndexOf("```");
            if (start >= 0 && end > start) {
                return trimmed.substring(start + 1, end).trim();
            }
        }
        return trimmed;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    private boolean hasApiKey() {
        String key = properties.getLlm().getApiKey();
        return key != null && !key.isBlank();
    }
}
