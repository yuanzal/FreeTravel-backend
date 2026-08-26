package com.freetravel.modules.agent.pipeline;

import com.freetravel.modules.agent.dto.AgentDtos;
import com.freetravel.modules.agent.tool.GeoSearchTool;
import com.freetravel.modules.agent.tool.PoiSearchTool;
import com.freetravel.modules.agent.tool.RouteMatrixTool;
import com.freetravel.modules.agent.tool.VisaLookupTool;
import com.freetravel.modules.itinerary.dto.RouteDTO;
import com.freetravel.modules.resource.dto.ResourceDtos;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.freetravel.modules.agent.pipeline.AgentPipelinePhases.*;

/**
 * Plan-and-Execute 骨架：Intent → Research → Plan → Enrich → Critic。
 * M3 接入假/真 LLM；此处用确定性 Stub 产出合法 RouteDTO。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentPipeline {

    private static final Map<String, String> COUNTRY_TO_CITY = Map.of(
            "FRA", "PAR",
            "CHE", "ZRH");

    private final GeoSearchTool geoSearchTool;
    private final PoiSearchTool poiSearchTool;
    private final VisaLookupTool visaLookupTool;
    private final RouteMatrixTool routeMatrixTool;

    public RouteDTO run(String taskId, AgentDtos.PlanRequest request) {
        return run(taskId, request, PipelineStepListener.NOOP);
    }

    public RouteDTO run(String taskId, AgentDtos.PlanRequest request, PipelineStepListener listener) {
        emit(listener, INTENT, START);
        AgentDtos.PlanningBrief brief = intent(request);
        emit(listener, INTENT, DONE);

        emit(listener, RESEARCH, START);
        List<ResourceDtos.PoiBrief> pois = research(brief);
        emit(listener, RESEARCH, DONE);

        emit(listener, PLAN, START);
        RouteDTO draft = plan(taskId, brief, pois);
        listener.onPartial(draft);
        emit(listener, PLAN, DONE);

        emit(listener, ENRICH, START);
        enrich(draft, pois);
        listener.onPartial(draft);
        emit(listener, ENRICH, DONE);

        emit(listener, CRITIC, START);
        critic(draft);
        emit(listener, CRITIC, DONE);

        return draft;
    }

    private void emit(PipelineStepListener listener, String phase, String status) {
        listener.onStep(phase, status);
    }

    private AgentDtos.PlanningBrief intent(AgentDtos.PlanRequest request) {
        AgentDtos.PlanningBrief brief = new AgentDtos.PlanningBrief();
        brief.setDestinations(request.getDestinations());
        brief.setDays(request.getDays());
        brief.setBudget(request.getBudget() != null ? request.getBudget() : "MID");
        brief.setPassportCountry(request.getPassportCountry() != null ? request.getPassportCountry() : "CHN");
        brief.setConstraints(request.getUserPrompt());
        brief.setThemes(List.of("艺术", "自然"));
        brief.setPace("relaxed");
        return brief;
    }

    private List<ResourceDtos.PoiBrief> research(AgentDtos.PlanningBrief brief) {
        List<ResourceDtos.PoiBrief> all = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String dest : brief.getDestinations()) {
            visaLookupTool.visaLookup(brief.getPassportCountry(), dest);
            geoSearchTool.geoSearch(dest);
            String cityId = resolveCityId(dest);
            List<ResourceDtos.PoiBrief> pois = poiSearchTool.poiSearch(cityId, brief.getThemes(), 10);
            if (pois.isEmpty()) {
                pois = poiSearchTool.poiSearch(cityId, null, 10);
            }
            for (ResourceDtos.PoiBrief poi : pois) {
                if (seen.add(poi.getPoiId())) {
                    all.add(poi);
                }
            }
        }
        return all;
    }

    private String resolveCityId(String destinationId) {
        return COUNTRY_TO_CITY.getOrDefault(destinationId, destinationId);
    }

    private List<ResourceDtos.PoiBrief> poisForCity(List<ResourceDtos.PoiBrief> pois, String cityId) {
        List<ResourceDtos.PoiBrief> cityPois = pois.stream()
                .filter(p -> cityId.equals(p.getCityId()))
                .toList();
        return cityPois.isEmpty() ? pois : cityPois;
    }

    private RouteDTO plan(String taskId, AgentDtos.PlanningBrief brief, List<ResourceDtos.PoiBrief> pois) {
        RouteDTO route = new RouteDTO();
        route.setGeneratedBy("AGENT_PLAN_EXECUTE");
        route.setAgentTaskId(taskId);
        route.setPromptVersion("stub-v0");
        String titleDest = String.join("+", brief.getDestinations());
        route.setTitle(titleDest + " " + brief.getDays() + " 日游");
        route.setVersion(1);

        List<RouteDTO.DayPlan> days = new ArrayList<>();
        List<String> dests = brief.getDestinations();
        int dayCount = brief.getDays();
        for (int d = 1; d <= dayCount; d++) {
            String destCode = dests.get((d - 1) % dests.size());
            String cityId = resolveCityId(destCode);
            List<ResourceDtos.PoiBrief> dayPois = poisForCity(pois, cityId);

            RouteDTO.DayPlan day = new RouteDTO.DayPlan();
            day.setDayIndex(d);
            day.setCityId(dayPois.isEmpty() ? cityId : dayPois.get(0).getCityId());
            List<RouteDTO.Node> nodes = new ArrayList<>();
            int perDay = Math.min(3, dayPois.size());
            for (int i = 0; i < perDay; i++) {
                ResourceDtos.PoiBrief poi = dayPois.get((d - 1 + i) % Math.max(dayPois.size(), 1));
                if (dayPois.isEmpty()) {
                    break;
                }
                RouteDTO.Node node = new RouteDTO.Node();
                node.setNodeId("n_" + UUID.randomUUID().toString().substring(0, 8));
                node.setPoiId(poi.getPoiId());
                node.setStartTime(String.format("%02d:00", 9 + i * 3));
                node.setEndTime(String.format("%02d:00", 11 + i * 3));
                nodes.add(node);
            }
            day.setNodes(nodes);
            days.add(day);
        }
        route.setDays(days);
        return route;
    }

    private void enrich(RouteDTO draft, List<ResourceDtos.PoiBrief> pois) {
        try {
            if (pois.size() >= 2) {
                var points = pois.stream()
                        .limit(3)
                        .map(p -> new com.freetravel.modules.integration.port.RouteMatrixPort.Point(p.getPoiId(), 0, 0))
                        .toList();
                var legs = routeMatrixTool.routeMatrix(points);
                if (draft.getDays() != null && !draft.getDays().isEmpty()) {
                    List<RouteDTO.Node> nodes = draft.getDays().get(0).getNodes();
                    for (int i = 0; i < nodes.size() && i < legs.size(); i++) {
                        var leg = legs.get(i);
                        RouteDTO.TransitToNext t = new RouteDTO.TransitToNext();
                        t.setMode(leg.mode());
                        t.setDurationMinutes(leg.durationMinutes());
                        t.setDistanceMeters(leg.distanceMeters());
                        nodes.get(i).setTransitToNext(t);
                    }
                }
            }
            draft.setEnrichmentStatus("OK");
        } catch (Exception e) {
            log.warn("enrich degraded: {}", e.getMessage());
            draft.setEnrichmentStatus("DEGRADED");
        }
    }

    private void critic(RouteDTO draft) {
        if (draft.getDays() == null || draft.getDays().isEmpty()) {
            throw new IllegalStateException("Critic: empty route");
        }
        boolean hasPoi = draft.getDays().stream()
                .flatMap(d -> d.getNodes() == null ? java.util.stream.Stream.empty() : d.getNodes().stream())
                .anyMatch(n -> n.getPoiId() != null);
        if (!hasPoi) {
            throw new IllegalStateException("Critic: no grounded poiId");
        }
    }
}
