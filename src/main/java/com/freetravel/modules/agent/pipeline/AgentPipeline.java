package com.freetravel.modules.agent.pipeline;

import com.freetravel.config.AgentProperties;
import com.freetravel.modules.agent.dto.AgentDtos;
import com.freetravel.modules.agent.limit.AgentTokenBudgetService;
import com.freetravel.modules.agent.llm.LlmPort;
import com.freetravel.modules.agent.llm.ReplanContext;
import com.freetravel.modules.agent.tool.GeoSearchTool;
import com.freetravel.modules.agent.tool.PoiSearchTool;
import com.freetravel.modules.agent.tool.RouteMatrixTool;
import com.freetravel.modules.agent.tool.VisaLookupTool;
import com.freetravel.modules.agent.validation.RouteSchemaValidator;
import com.freetravel.modules.geo.dto.DestinationDTO;
import com.freetravel.modules.geo.port.GeoQueryPort;
import com.freetravel.modules.itinerary.dto.RouteDTO;
import com.freetravel.modules.itinerary.port.ItineraryPort;
import com.freetravel.modules.resource.dto.ResourceDtos;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.freetravel.modules.agent.pipeline.AgentPipelinePhases.*;

/**
 * Plan-and-Execute：Intent → Research → Plan → Enrich → Critic。
 * LLM 通过 {@link LlmPort} 注入；mock-llm=true 时为确定性 Stub。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentPipeline {

    private final AgentProperties agentProperties;
    private final LlmPort llmPort;
    private final GeoSearchTool geoSearchTool;
    private final GeoQueryPort geoQueryPort;
    private final PoiSearchTool poiSearchTool;
    private final VisaLookupTool visaLookupTool;
    private final RouteMatrixTool routeMatrixTool;
    private final RouteSchemaValidator routeSchemaValidator;
    private final ItineraryPort itineraryPort;
    private final AgentTokenBudgetService tokenBudgetService;

    private static final int TOKENS_INTENT = 400;
    private static final int TOKENS_DRAFT = 2500;

    public RouteDTO run(String taskId, AgentDtos.PlanRequest request) {
        return run(taskId, request, PipelineStepListener.NOOP);
    }

    public RouteDTO run(String taskId, AgentDtos.PlanRequest request, PipelineStepListener listener) {
        ReplanContext replanContext = buildReplanContext(request);

        emit(listener, INTENT, START);
        tokenBudgetService.record(taskId, TOKENS_INTENT);
        AgentDtos.PlanningBrief brief = llmPort.parseIntent(request);
        listener.onTraceDetail(INTENT, brief);
        emit(listener, INTENT, DONE);

        emit(listener, RESEARCH, START);
        List<ResourceDtos.PoiBrief> pois = research(brief);
        listener.onHint("已检索 " + pois.size() + " 个候选景点，AI 即将开始编排日程");
        emit(listener, RESEARCH, DONE);

        emit(listener, PLAN, START);
        RouteDTO draft = planWithCritic(taskId, brief, pois, replanContext, listener);
        emit(listener, PLAN, DONE);

        emit(listener, ENRICH, START);
        enrich(draft, pois);
        listener.onPartial(draft);
        emit(listener, ENRICH, DONE);

        emit(listener, CRITIC, START);
        routeSchemaValidator.validate(draft);
        critic(draft, pois);
        emit(listener, CRITIC, DONE);

        return draft;
    }

    private ReplanContext buildReplanContext(AgentDtos.PlanRequest request) {
        if (request.getSourceRouteId() == null || request.getSourceRouteId().isBlank()) {
            return ReplanContext.none();
        }
        RouteDTO existing = itineraryPort.findById(request.getSourceRouteId())
                .orElseThrow(() -> new IllegalStateException("源行程不存在: " + request.getSourceRouteId()));
        ReplanContext ctx = new ReplanContext();
        ctx.setExistingRoute(existing);
        ctx.setLockedNodeIds(request.getLockedNodeIds());
        ctx.setReplanDayIndex(request.getReplanDayIndex());
        return ctx;
    }

    private RouteDTO planWithCritic(
            String taskId,
            AgentDtos.PlanningBrief brief,
            List<ResourceDtos.PoiBrief> pois,
            ReplanContext replanContext,
            PipelineStepListener listener) {
        int maxRetries = agentProperties.getAgent().getCritic().getMaxRetries();
        RouteDTO draft = null;
        List<String> reasons = new ArrayList<>();
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                tokenBudgetService.record(taskId, TOKENS_DRAFT);
                draft = llmPort.draftPlan(taskId, brief, pois, replanContext);
                listener.onPartial(draft);
                routeSchemaValidator.validate(draft);
                critic(draft, pois);
                return draft;
            } catch (Exception ex) {
                reasons.add(ex.getMessage());
                log.warn("Critic attempt {} failed: {}", attempt, ex.getMessage());
            }
        }
        if (draft != null) {
            log.warn("Critic exhausted, returning degraded draft: {}", reasons);
            draft.setEnrichmentStatus("DEGRADED");
            return draft;
        }
        throw new IllegalStateException("Critic failed: " + String.join("; ", reasons));
    }

    private void emit(PipelineStepListener listener, String phase, String status) {
        listener.onStep(phase, status);
    }

    private List<ResourceDtos.PoiBrief> research(AgentDtos.PlanningBrief brief) {
        List<ResourceDtos.PoiBrief> all = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String dest : brief.getDestinations()) {
            visaLookupTool.visaLookup(brief.getPassportCountry(), dest);
            geoSearchTool.geoSearch(dest);
            for (String cityId : resolveCityIds(dest)) {
                List<ResourceDtos.PoiBrief> pois = poiSearchTool.poiSearch(cityId, brief.getThemes(), 20);
                if (pois.isEmpty()) {
                    pois = poiSearchTool.poiSearch(cityId, null, 20);
                }
                for (ResourceDtos.PoiBrief poi : pois) {
                    if (seen.add(poi.getPoiId())) {
                        all.add(poi);
                    }
                }
            }
        }
        return all;
    }

    /** 国家码展开为下属城市；已是城市则原样。兜底映射保证无子节点时仍有默认城。 */
    private List<String> resolveCityIds(String destinationId) {
        List<DestinationDTO> children = geoQueryPort.children(destinationId);
        if (!children.isEmpty()) {
            return children.stream().map(DestinationDTO::getDestinationId).toList();
        }
        return List.of(fallbackCityId(destinationId));
    }

    private String fallbackCityId(String destinationId) {
        return switch (destinationId) {
            case "FRA" -> "PAR";
            case "CHE" -> "ZRH";
            case "ITA" -> "ROM";
            case "JPN" -> "TYO";
            case "THA" -> "BKK";
            default -> destinationId;
        };
    }

    private void enrich(RouteDTO draft, List<ResourceDtos.PoiBrief> pois) {
        try {
            if (pois.size() >= 2 && draft.getDays() != null) {
                for (RouteDTO.DayPlan day : draft.getDays()) {
                    if (day.getNodes() == null || day.getNodes().size() < 2) {
                        continue;
                    }
                    var points = day.getNodes().stream()
                            .filter(n -> n.getPoiId() != null)
                            .map(n -> new com.freetravel.modules.integration.port.RouteMatrixPort.Point(n.getPoiId(), 0, 0))
                            .toList();
                    if (points.size() < 2) {
                        continue;
                    }
                    var legs = routeMatrixTool.routeMatrix(points);
                    List<RouteDTO.Node> nodes = day.getNodes();
                    for (int i = 0; i < nodes.size() - 1 && i < legs.size(); i++) {
                        var leg = legs.get(i);
                        RouteDTO.TransitToNext t = new RouteDTO.TransitToNext();
                        t.setMode(leg.mode());
                        t.setDurationMinutes(leg.durationMinutes());
                        t.setDistanceMeters(leg.distanceMeters());
                        nodes.get(i).setTransitToNext(t);
                    }
                }
            }
            if (draft.getEnrichmentStatus() == null) {
                draft.setEnrichmentStatus("OK");
            }
        } catch (Exception e) {
            log.warn("enrich degraded: {}", e.getMessage());
            draft.setEnrichmentStatus("DEGRADED");
        }
    }

    private void critic(RouteDTO draft, List<ResourceDtos.PoiBrief> pois) {
        Set<String> allowed = pois.stream().map(ResourceDtos.PoiBrief::getPoiId).collect(java.util.stream.Collectors.toSet());
        boolean grounded = draft.getDays().stream()
                .flatMap(d -> d.getNodes() == null ? java.util.stream.Stream.empty() : d.getNodes().stream())
                .anyMatch(n -> n.getPoiId() != null && allowed.contains(n.getPoiId()));
        if (!grounded) {
            throw new IllegalStateException("Critic: poiId not from research");
        }
    }
}
