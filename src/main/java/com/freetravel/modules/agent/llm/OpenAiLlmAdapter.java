package com.freetravel.modules.agent.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.config.AgentProperties;
import com.freetravel.modules.agent.AgentPromptVersions;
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
            AgentDtos.PlanningBrief brief = objectMapper.readValue(extractJson(content), AgentDtos.PlanningBrief.class);
            brief.setDestinations(request.getDestinations());
            brief.setDays(request.getDays());
            if (request.getBudget() != null) {
                brief.setBudget(request.getBudget());
            }
            if (request.getPassportCountry() != null) {
                brief.setPassportCountry(request.getPassportCountry());
            }
            return brief;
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
        boolean optimize = replanContext != null && replanContext.isOptimize();
        String system = optimize ? optimizeSystemPrompt() : planSystemPrompt();
        java.util.Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("brief", brief);
        payload.put("candidatePois", pois.stream().limit(40).toList());
        payload.put("replan", replanContext != null && replanContext.isReplan());
        payload.put("optimize", optimize);
        payload.put("lockedNodeIds", replanContext != null && replanContext.getLockedNodeIds() != null
                ? replanContext.getLockedNodeIds() : List.of());
        if (replanContext != null && replanContext.getReplanDayIndex() != null) {
            payload.put("replanDayIndex", replanContext.getReplanDayIndex());
        }
        if (replanContext != null && replanContext.getExistingRoute() != null) {
            payload.put("existingRoute", replanContext.getExistingRoute());
        }
        String user = writeJson(payload);
        try {
            String content = chat(system, user);
            RouteDTO route = objectMapper.readValue(extractJson(content), RouteDTO.class);
            route.setGeneratedBy("AGENT_PLAN_EXECUTE");
            route.setAgentTaskId(taskId);
            route.setPromptVersion(optimize ? AgentPromptVersions.OPTIMIZE_V1 : promptVersion());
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

    @Override
    public List<AgentDtos.SuggestionItem> suggest(
            RouteDTO route,
            Integer dayIndex,
            String userPrompt,
            List<ResourceDtos.PoiDetail> candidates) {
        if (!hasApiKey()) {
            return stubFallback.suggest(route, dayIndex, userPrompt, candidates);
        }
        String system = """
                你是旅行助手，只推荐候选列表中的景点。输出 JSON 数组，每项字段：
                poiId, nameCn, nameEn, brief, dayIndex, startTime, endTime, reason, action。
                规则：3–5 条；action 固定为 ADD；poiId 必须来自候选；reason 用中文一句话；不编造 POI。
                只输出 JSON 数组，无 markdown。
                """;
        java.util.Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("routeTitle", route.getTitle());
        if (dayIndex != null) {
            payload.put("dayIndex", dayIndex);
        }
        if (userPrompt != null) {
            payload.put("userPrompt", userPrompt);
        }
        payload.put("existingDays", route.getDays());
        payload.put("candidates", candidates.stream().limit(20).toList());
        String user = writeJson(payload);
        try {
            String content = chat(system, user);
            List<AgentDtos.SuggestionItem> items = objectMapper.readValue(
                    extractJson(content),
                    objectMapper.getTypeFactory().constructCollectionType(List.class, AgentDtos.SuggestionItem.class));
            Set<String> allowed = candidates.stream()
                    .map(ResourceDtos.PoiBrief::getPoiId)
                    .collect(Collectors.toSet());
            List<AgentDtos.SuggestionItem> filtered = items.stream()
                    .filter(i -> i.getPoiId() != null && allowed.contains(i.getPoiId()))
                    .peek(i -> {
                        if (i.getAction() == null || i.getAction().isBlank()) {
                            i.setAction("ADD");
                        }
                        if (i.getDayIndex() == null) {
                            i.setDayIndex(dayIndex != null ? dayIndex : 1);
                        }
                    })
                    .limit(5)
                    .toList();
            if (filtered.isEmpty()) {
                return stubFallback.suggest(route, dayIndex, userPrompt, candidates);
            }
            return filtered;
        } catch (Exception e) {
            log.warn("LLM suggest failed, fallback stub: {}", e.getMessage());
            return stubFallback.suggest(route, dayIndex, userPrompt, candidates);
        }
    }

    private String planSystemPrompt() {
        return """
                你是行程规划器。根据 brief 与候选 POI 生成 RouteDTO JSON：
                { "title": "...", "days": [ { "dayIndex": 1, "cityId": "PAR", "nodes": [
                  { "nodeId": "n_xxx", "poiId": "poi_xxx", "startTime": "09:00", "endTime": "12:00" }
                ] } ] }
                硬性规则：
                1) 每个 node 的 poiId 必须来自候选列表，禁止编造；
                2) 每天 2–3 个节点，nodeId 全局唯一；
                3) 同一天的 cityId 必须与当日所选 POI 的 cityId 一致；
                4) 尽量避免同一 poiId 在多天重复；多日行程按城市分块（例如巴黎几天再换苏黎世）；
                5) 时间合理：startTime < endTime，同一天节点按时间排序、不重叠；
                6) brief.destinations 中每个目的地都须出现在行程中，按天轮换不同 cityId；
                7) 若有多个 destinations，各天 cityId 应覆盖至少 2 个不同城市（当 days>=2 时）。
                只输出 JSON，无 markdown。
                """;
    }

    private String optimizeSystemPrompt() {
        return """
                你是行程优化器。在现有行程上微调，输出完整 RouteDTO JSON（days/nodes 结构与输入一致）。
                硬性规则：
                1) lockedNodeIds 中的节点必须保留原 nodeId 与 poiId，只能改 startTime/endTime 或同天顺序；
                2) 若全部节点都在 lockedNodeIds 中，禁止增删景点，只调时间/顺序；
                3) 未锁定节点可替换为候选 POI，poiId 必须来自候选列表；
                4) 若指定 replanDayIndex，其他天原样复制；
                5) 时间合理且不重叠。
                只输出 JSON，无 markdown。
                """;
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
