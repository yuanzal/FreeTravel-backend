package com.freetravel.modules.agent.llm;

import com.freetravel.modules.agent.AgentPromptVersions;
import com.freetravel.modules.agent.dto.AgentDtos;
import com.freetravel.modules.agent.service.DestinationPlanningSupport;
import com.freetravel.modules.itinerary.dto.RouteDTO;
import com.freetravel.modules.resource.dto.ResourceDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 确定性 Stub LLM：与 M3 假 LLM 行为一致，便于无 API Key 时联调。
 */
@Component
@RequiredArgsConstructor
public class StubLlmAdapter implements LlmPort {

    private final DestinationPlanningSupport destinationPlanningSupport;

    @Override
    public String promptVersion() {
        return "stub-v1";
    }

    @Override
    public AgentDtos.PlanningBrief parseIntent(AgentDtos.PlanRequest request) {
        AgentDtos.PlanningBrief brief = new AgentDtos.PlanningBrief();
        brief.setDestinations(destinationPlanningSupport.normalizeDestinations(request.getDestinations()));
        brief.setDays(request.getDays());
        brief.setBudget(request.getBudget() != null ? request.getBudget() : "MID");
        brief.setPassportCountry(request.getPassportCountry() != null ? request.getPassportCountry() : "CHN");
        brief.setConstraints(request.getUserPrompt());
        List<String> themes = new ArrayList<>(List.of("艺术", "自然"));
        if (request.getUserPrompt() != null) {
            String prompt = request.getUserPrompt();
            if (prompt.contains("自然")) {
                themes.add(0, "自然");
            }
            if (prompt.contains("艺术") || prompt.contains("博物馆")) {
                themes.add(0, "艺术");
            }
        }
        brief.setThemes(themes.stream().distinct().toList());
        brief.setPace(resolvePace(request.getUserPrompt()));
        return brief;
    }

    private String resolvePace(String prompt) {
        if (prompt == null || prompt.isBlank()) {
            return "relaxed";
        }
        if (prompt.contains("不要太赶") || prompt.contains("轻松")) {
            return "relaxed";
        }
        if (prompt.contains("紧凑") || prompt.contains("节奏快") || prompt.contains("节奏紧凑")) {
            return "fast";
        }
        if (prompt.contains("赶")) {
            return "fast";
        }
        return "relaxed";
    }

    @Override
    public RouteDTO draftPlan(
            String taskId,
            AgentDtos.PlanningBrief brief,
            List<ResourceDtos.PoiBrief> pois,
            ReplanContext replanContext) {
        if (replanContext != null && replanContext.isOptimize()) {
            return optimizeDraft(taskId, brief, pois, replanContext);
        }
        if (replanContext != null && replanContext.isReplan()) {
            return replanDraft(taskId, brief, pois, replanContext);
        }
        return freshDraft(taskId, brief, pois);
    }

    @Override
    public List<AgentDtos.SuggestionItem> suggest(
            RouteDTO route,
            Integer dayIndex,
            String userPrompt,
            List<ResourceDtos.PoiDetail> candidates) {
        int targetDay = dayIndex != null
                ? dayIndex
                : (route.getDays() != null && !route.getDays().isEmpty()
                ? route.getDays().get(0).getDayIndex()
                : 1);
        String nextStart = nextStartForDay(route, targetDay);
        List<AgentDtos.SuggestionItem> items = new ArrayList<>();
        int limit = Math.min(5, candidates.size());
        for (int i = 0; i < limit; i++) {
            ResourceDtos.PoiDetail poi = candidates.get(i);
            AgentDtos.SuggestionItem item = new AgentDtos.SuggestionItem();
            item.setPoiId(poi.getPoiId());
            item.setNameCn(poi.getNameCn());
            item.setNameEn(poi.getNameEn());
            item.setBrief(poi.getBrief());
            item.setDayIndex(targetDay);
            item.setStartTime(nextStart);
            item.setEndTime(shiftTime(nextStart, 2));
            item.setAction("ADD");
            item.setReason(buildSuggestReason(userPrompt, poi));
            items.add(item);
            nextStart = shiftTime(nextStart, 3);
        }
        return items;
    }

    private String buildSuggestReason(String userPrompt, ResourceDtos.PoiDetail poi) {
        if (userPrompt != null && !userPrompt.isBlank()) {
            return "符合你的补充需求，可加入行程：" + (poi.getNameCn() != null ? poi.getNameCn() : poi.getPoiId());
        }
        if (poi.getBrief() != null && !poi.getBrief().isBlank()) {
            return poi.getBrief();
        }
        return "当天尚未安排的候选景点";
    }

    private String nextStartForDay(RouteDTO route, int dayIndex) {
        if (route.getDays() == null) {
            return "14:00";
        }
        return route.getDays().stream()
                .filter(d -> d.getDayIndex() != null && d.getDayIndex() == dayIndex)
                .findFirst()
                .map(d -> {
                    if (d.getNodes() == null || d.getNodes().isEmpty()) {
                        return "09:00";
                    }
                    String lastEnd = d.getNodes().get(d.getNodes().size() - 1).getEndTime();
                    return lastEnd != null ? shiftTime(lastEnd, 1) : "14:00";
                })
                .orElse("09:00");
    }

    private String shiftTime(String hhmm, int hours) {
        if (hhmm == null || !hhmm.contains(":")) {
            return String.format("%02d:00", Math.min(9 + hours, 20));
        }
        try {
            String[] parts = hhmm.split(":");
            int h = Integer.parseInt(parts[0].trim()) + hours;
            int m = Integer.parseInt(parts[1].trim());
            h = Math.min(Math.max(h, 8), 21);
            return String.format("%02d:%02d", h, m);
        } catch (NumberFormatException ex) {
            return "14:00";
        }
    }

    private RouteDTO freshDraft(String taskId, AgentDtos.PlanningBrief brief, List<ResourceDtos.PoiBrief> pois) {
        RouteDTO route = baseRoute(taskId, brief);
        List<RouteDTO.DayPlan> days = new ArrayList<>();
        List<String> cityIds = destinationPlanningSupport.assignCitiesByDay(
                brief.getDestinations(), brief.getDays());
        for (int d = 1; d <= brief.getDays(); d++) {
            String cityId = cityIds.get(d - 1);
            List<ResourceDtos.PoiBrief> dayPois = poisForCity(pois, cityId);
            days.add(buildDay(d, cityId, dayPois, Set.of()));
        }
        route.setDays(days);
        return route;
    }

    private RouteDTO replanDraft(
            String taskId,
            AgentDtos.PlanningBrief brief,
            List<ResourceDtos.PoiBrief> pois,
            ReplanContext ctx) {
        RouteDTO route = ctx.getExistingRoute();
        Set<String> locked = ctx.getLockedNodeIds() != null
                ? new LinkedHashSet<>(ctx.getLockedNodeIds())
                : Set.of();
        Integer targetDay = ctx.getReplanDayIndex();

        List<RouteDTO.DayPlan> days = new ArrayList<>();
        for (RouteDTO.DayPlan existingDay : route.getDays()) {
            if (targetDay != null && !targetDay.equals(existingDay.getDayIndex())) {
                days.add(copyDay(existingDay));
                continue;
            }
            String cityId = existingDay.getCityId() != null
                    ? existingDay.getCityId()
                    : destinationPlanningSupport.resolvePrimaryCityId(brief.getDestinations().get(0));
            List<ResourceDtos.PoiBrief> dayPois = poisForCity(pois, cityId);
            days.add(buildDay(existingDay.getDayIndex(), cityId, dayPois, locked, existingDay));
        }
        RouteDTO result = baseRoute(taskId, brief);
        result.setRouteId(route.getRouteId());
        result.setTitle(route.getTitle());
        result.setDays(days);
        return result;
    }

    private RouteDTO optimizeDraft(
            String taskId,
            AgentDtos.PlanningBrief brief,
            List<ResourceDtos.PoiBrief> pois,
            ReplanContext ctx) {
        RouteDTO existing = ctx.getExistingRoute();
        Set<String> locked = ctx.getLockedNodeIds() != null
                ? new LinkedHashSet<>(ctx.getLockedNodeIds())
                : Set.of();
        Integer targetDay = ctx.getReplanDayIndex();
        boolean allLocked = allRelevantNodesLocked(existing, targetDay, locked);

        List<RouteDTO.DayPlan> days = new ArrayList<>();
        for (RouteDTO.DayPlan existingDay : existing.getDays()) {
            if (targetDay != null && !targetDay.equals(existingDay.getDayIndex())) {
                days.add(copyDay(existingDay));
                continue;
            }
            if (allLocked) {
                days.add(retimedDay(existingDay));
                continue;
            }
            String cityId = existingDay.getCityId() != null
                    ? existingDay.getCityId()
                    : destinationPlanningSupport.resolvePrimaryCityId(brief.getDestinations().get(0));
            List<ResourceDtos.PoiBrief> dayPois = poisForCity(pois, cityId);
            days.add(buildDay(existingDay.getDayIndex(), cityId, dayPois, locked, existingDay));
        }
        RouteDTO result = baseRoute(taskId, brief);
        result.setRouteId(existing.getRouteId());
        result.setTitle(existing.getTitle());
        result.setPromptVersion(AgentPromptVersions.OPTIMIZE_V1);
        result.setDays(days);
        return result;
    }

    private boolean allRelevantNodesLocked(RouteDTO route, Integer targetDay, Set<String> locked) {
        if (route.getDays() == null || locked.isEmpty()) {
            return false;
        }
        List<String> ids = route.getDays().stream()
                .filter(d -> targetDay == null || targetDay.equals(d.getDayIndex()))
                .flatMap(d -> d.getNodes() == null ? java.util.stream.Stream.<RouteDTO.Node>empty() : d.getNodes().stream())
                .map(RouteDTO.Node::getNodeId)
                .filter(id -> id != null && !id.isBlank())
                .toList();
        return !ids.isEmpty() && ids.stream().allMatch(locked::contains);
    }

    private RouteDTO.DayPlan retimedDay(RouteDTO.DayPlan existingDay) {
        RouteDTO.DayPlan day = copyDay(existingDay);
        if (day.getNodes() == null) {
            return day;
        }
        for (int i = 0; i < day.getNodes().size(); i++) {
            RouteDTO.Node node = day.getNodes().get(i);
            node.setStartTime(String.format("%02d:00", 9 + i * 3));
            node.setEndTime(String.format("%02d:00", 11 + i * 3));
        }
        return day;
    }

    private RouteDTO baseRoute(String taskId, AgentDtos.PlanningBrief brief) {
        RouteDTO route = new RouteDTO();
        route.setGeneratedBy("AGENT_PLAN_EXECUTE");
        route.setAgentTaskId(taskId);
        route.setPromptVersion(promptVersion());
        String titleDest = String.join("+", brief.getDestinations());
        route.setTitle(titleDest + " " + brief.getDays() + " 日游");
        route.setVersion(1);
        return route;
    }

    private RouteDTO.DayPlan buildDay(int dayIndex, String cityId, List<ResourceDtos.PoiBrief> dayPois, Set<String> locked) {
        return buildDay(dayIndex, cityId, dayPois, locked, null);
    }

    private RouteDTO.DayPlan buildDay(
            int dayIndex,
            String cityId,
            List<ResourceDtos.PoiBrief> dayPois,
            Set<String> locked,
            RouteDTO.DayPlan existingDay) {
        RouteDTO.DayPlan day = new RouteDTO.DayPlan();
        day.setDayIndex(dayIndex);
        day.setCityId(dayPois.isEmpty() ? cityId : dayPois.get(0).getCityId());

        List<RouteDTO.Node> lockedNodes = new ArrayList<>();
        if (existingDay != null && existingDay.getNodes() != null) {
            for (RouteDTO.Node node : existingDay.getNodes()) {
                if (locked.contains(node.getNodeId())) {
                    lockedNodes.add(copyNode(node));
                }
            }
        }

        List<RouteDTO.Node> nodes = new ArrayList<>(lockedNodes);
        Set<String> usedPoiIds = lockedNodes.stream()
                .map(RouteDTO.Node::getPoiId)
                .filter(id -> id != null)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        int slots = Math.max(0, 3 - lockedNodes.size());
        int poiOffset = 0;
        for (int i = 0; i < slots && !dayPois.isEmpty(); i++) {
            ResourceDtos.PoiBrief poi = dayPois.get((dayIndex - 1 + poiOffset) % dayPois.size());
            poiOffset++;
            if (usedPoiIds.contains(poi.getPoiId())) {
                continue;
            }
            RouteDTO.Node node = new RouteDTO.Node();
            node.setNodeId("n_" + UUID.randomUUID().toString().substring(0, 8));
            node.setPoiId(poi.getPoiId());
            node.setStartTime(String.format("%02d:00", 9 + nodes.size() * 3));
            node.setEndTime(String.format("%02d:00", 11 + nodes.size() * 3));
            nodes.add(node);
            usedPoiIds.add(poi.getPoiId());
        }
        day.setNodes(nodes);
        return day;
    }

    private RouteDTO.DayPlan copyDay(RouteDTO.DayPlan source) {
        RouteDTO.DayPlan day = new RouteDTO.DayPlan();
        day.setDayIndex(source.getDayIndex());
        day.setCityId(source.getCityId());
        if (source.getNodes() != null) {
            day.setNodes(source.getNodes().stream().map(this::copyNode).toList());
        }
        return day;
    }

    private RouteDTO.Node copyNode(RouteDTO.Node node) {
        RouteDTO.Node copy = new RouteDTO.Node();
        copy.setNodeId(node.getNodeId());
        copy.setPoiId(node.getPoiId());
        copy.setStartTime(node.getStartTime());
        copy.setEndTime(node.getEndTime());
        if (node.getTransitToNext() != null) {
            RouteDTO.TransitToNext t = new RouteDTO.TransitToNext();
            t.setMode(node.getTransitToNext().getMode());
            t.setDurationMinutes(node.getTransitToNext().getDurationMinutes());
            t.setDistanceMeters(node.getTransitToNext().getDistanceMeters());
            copy.setTransitToNext(t);
        }
        return copy;
    }

    private List<ResourceDtos.PoiBrief> poisForCity(List<ResourceDtos.PoiBrief> pois, String cityId) {
        List<ResourceDtos.PoiBrief> cityPois = pois.stream()
                .filter(p -> cityId.equals(p.getCityId()))
                .toList();
        return cityPois.isEmpty() ? pois : cityPois;
    }
}
