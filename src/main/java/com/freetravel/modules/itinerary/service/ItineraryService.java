package com.freetravel.modules.itinerary.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.modules.geo.dto.DestinationDTO;
import com.freetravel.modules.geo.port.GeoQueryPort;
import com.freetravel.modules.itinerary.domain.TravelRouteEntity;
import com.freetravel.modules.itinerary.dto.ItineraryDtos;
import com.freetravel.modules.itinerary.dto.RouteDTO;
import com.freetravel.modules.itinerary.port.ItineraryPort;
import com.freetravel.modules.itinerary.repository.TravelRouteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ItineraryService implements ItineraryPort {

    private final TravelRouteRepository repository;
    private final ObjectMapper objectMapper;
    private final GeoQueryPort geoQueryPort;

    @Override
    @Transactional
    public RouteDTO save(Long userId, ItineraryDtos.SaveRequest request) {
        TravelRouteEntity entity;
        if (request.getRouteId() != null && !request.getRouteId().isBlank()) {
            entity = repository.findById(request.getRouteId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在"));
            if (userId != null && entity.getUserId() != null && !userId.equals(entity.getUserId())) {
                throw new BusinessException(ErrorCode.FORBIDDEN);
            }
            entity.setVersion(entity.getVersion() + 1);
        } else {
            entity = new TravelRouteEntity();
            entity.setId("rt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
            entity.setVersion(1);
        }
        entity.setUserId(userId);
        entity.setTitle(request.getTitle() != null ? request.getTitle() : "我的行程");
        RouteDTO route = request.getRoute();
        if (request.getRouteId() != null && !request.getRouteId().isBlank()) {
            RouteDTO existing = readPayload(entity);
            if (route.getDays() == null || route.getDays().isEmpty()) {
                route = existing;
            }
        }
        route.setRouteId(entity.getId());
        route.setVersion(entity.getVersion());
        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            route.setTitle(request.getTitle());
        }
        entity.setPayload(writeJson(route));
        if (route.getAgentTaskId() != null) {
            entity.setAgentTaskId(route.getAgentTaskId());
        }
        if (route.getGeneratedBy() != null) {
            entity.setGeneratedBy(route.getGeneratedBy());
        }
        repository.save(entity);
        return route;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RouteDTO> findById(String routeId) {
        return repository.findById(routeId).map(this::readPayload);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ItineraryDtos.RouteSummary> listMine(Long userId) {
        return repository.findByUserIdOrderByUpdatedAtDesc(userId).stream().map(e -> {
            RouteDTO route = readPayload(e);
            ItineraryDtos.RouteSummary s = new ItineraryDtos.RouteSummary();
            s.setRouteId(e.getId());
            s.setTitle(e.getTitle());
            s.setVersion(e.getVersion());
            s.setUpdatedAt(DateTimeFormatter.ISO_INSTANT.format(e.getUpdatedAt().atOffset(ZoneOffset.UTC)));
            s.setDayCount(route.getDays() != null ? route.getDays().size() : 0);
            s.setCoverImageUrl(resolveCoverImageUrl(route));
            return s;
        }).toList();
    }

    @Override
    @Transactional
    public void delete(Long userId, String routeId) {
        TravelRouteEntity entity = repository.findById(routeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在"));
        assertOwner(userId, entity);
        repository.delete(entity);
    }

    @Override
    @Transactional
    public RouteDTO updateTitle(Long userId, String routeId, String title) {
        TravelRouteEntity entity = repository.findById(routeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在"));
        assertOwner(userId, entity);
        entity.setTitle(title);
        RouteDTO route = readPayload(entity);
        route.setTitle(title);
        entity.setPayload(writeJson(route));
        repository.save(entity);
        return route;
    }

    @Override
    @Transactional
    public RouteDTO duplicate(Long userId, String routeId) {
        TravelRouteEntity source = repository.findById(routeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在"));
        assertOwner(userId, source);

        RouteDTO route = readPayload(source);
        TravelRouteEntity copy = new TravelRouteEntity();
        copy.setId("rt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        copy.setVersion(1);
        copy.setUserId(userId);
        String newTitle = (source.getTitle() != null && !source.getTitle().isBlank() ? source.getTitle() : "我的行程") + " 副本";
        copy.setTitle(newTitle);
        copy.setAgentTaskId(source.getAgentTaskId());
        copy.setGeneratedBy(source.getGeneratedBy());
        route.setRouteId(copy.getId());
        route.setVersion(1);
        route.setTitle(newTitle);
        copy.setPayload(writeJson(route));
        repository.save(copy);
        return route;
    }

    private void assertOwner(Long userId, TravelRouteEntity entity) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (entity.getUserId() != null && !userId.equals(entity.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    private String resolveCoverImageUrl(RouteDTO route) {
        if (route.getDays() == null || route.getDays().isEmpty()) {
            return null;
        }
        String cityId = route.getDays().get(0).getCityId();
        if (cityId == null || cityId.isBlank()) {
            return null;
        }
        return geoQueryPort.findById(cityId).map(DestinationDTO::getCoverImageUrl).orElse(null);
    }

    @Override
    @Transactional
    public RouteDTO patchNodes(Long userId, String routeId, ItineraryDtos.PatchNodesRequest request) {
        TravelRouteEntity entity = requireWritable(userId, routeId, request.getVersion());
        RouteDTO route = ensureDays(readPayload(entity));
        if (request.getDayIndex() != null && request.getNodes() != null) {
            RouteDTO.DayPlan day = findOrCreateDay(route, request.getDayIndex());
            day.setNodes(mergeNodes(day.getNodes(), request.getNodes()));
        }
        return bumpAndSave(entity, route);
    }

    @Override
    @Transactional
    public RouteDTO addNode(Long userId, String routeId, ItineraryDtos.AddNodeRequest request) {
        TravelRouteEntity entity = requireWritable(userId, routeId, request.getVersion());
        RouteDTO route = ensureDays(readPayload(entity));
        RouteDTO.DayPlan day = findOrCreateDay(route, request.getDayIndex());
        if (day.getNodes() == null) {
            day.setNodes(new ArrayList<>());
        }
        RouteDTO.Node node = new RouteDTO.Node();
        node.setNodeId("n_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        node.setPoiId(request.getPoiId());
        assignTimes(day, node, request.getStartTime(), request.getEndTime());
        day.getNodes().add(node);
        return bumpAndSave(entity, route);
    }

    @Override
    @Transactional
    public RouteDTO deleteNode(Long userId, String routeId, String nodeId, Integer version) {
        if (version == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "version 必填");
        }
        TravelRouteEntity entity = requireWritable(userId, routeId, version);
        RouteDTO route = ensureDays(readPayload(entity));
        boolean removed = false;
        for (RouteDTO.DayPlan day : route.getDays()) {
            if (day.getNodes() == null) {
                continue;
            }
            int before = day.getNodes().size();
            day.setNodes(new ArrayList<>(day.getNodes().stream()
                    .filter(n -> n.getNodeId() == null || !n.getNodeId().equals(nodeId))
                    .toList()));
            if (day.getNodes().size() < before) {
                removed = true;
            }
        }
        if (!removed) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "节点不存在");
        }
        return bumpAndSave(entity, route);
    }

    @Override
    @Transactional
    public RouteDTO reorderNodes(Long userId, String routeId, ItineraryDtos.ReorderNodesRequest request) {
        TravelRouteEntity entity = requireWritable(userId, routeId, request.getVersion());
        RouteDTO route = ensureDays(readPayload(entity));
        Map<String, RouteDTO.Node> byId = collectNodesById(route);
        Set<String> seen = new HashSet<>();
        for (ItineraryDtos.DayOrder dayOrder : request.getDays()) {
            if (dayOrder.getNodeIds() == null) {
                continue;
            }
            for (String nodeId : dayOrder.getNodeIds()) {
                if (nodeId == null || nodeId.isBlank()) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "nodeId 无效");
                }
                if (!byId.containsKey(nodeId)) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "节点不存在: " + nodeId);
                }
                if (!seen.add(nodeId)) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "节点重复: " + nodeId);
                }
            }
        }
        for (RouteDTO.DayPlan day : route.getDays()) {
            if (day.getNodes() == null) {
                continue;
            }
            day.setNodes(new ArrayList<>(day.getNodes().stream()
                    .filter(n -> n.getNodeId() == null || !seen.contains(n.getNodeId()))
                    .toList()));
        }
        for (ItineraryDtos.DayOrder dayOrder : request.getDays()) {
            RouteDTO.DayPlan day = findOrCreateDay(route, dayOrder.getDayIndex());
            if (day.getNodes() == null) {
                day.setNodes(new ArrayList<>());
            }
            if (dayOrder.getNodeIds() == null) {
                continue;
            }
            for (String nodeId : dayOrder.getNodeIds()) {
                day.getNodes().add(byId.get(nodeId));
            }
        }
        route.getDays().sort((a, b) -> Integer.compare(
                a.getDayIndex() != null ? a.getDayIndex() : 0,
                b.getDayIndex() != null ? b.getDayIndex() : 0));
        return bumpAndSave(entity, route);
    }

    @Override
    @Transactional
    public RouteDTO saveDraft(String agentTaskId, RouteDTO route) {
        TravelRouteEntity entity = new TravelRouteEntity();
        entity.setId("rt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        entity.setVersion(1);
        entity.setTitle(route.getTitle() != null ? route.getTitle() : "Agent 草稿");
        entity.setAgentTaskId(agentTaskId);
        entity.setGeneratedBy(route.getGeneratedBy() != null ? route.getGeneratedBy() : "AGENT_PLAN_EXECUTE");
        route.setRouteId(entity.getId());
        route.setVersion(1);
        route.setAgentTaskId(agentTaskId);
        entity.setPayload(writeJson(route));
        repository.save(entity);
        return route;
    }

    @Override
    @Transactional
    public RouteDTO updateReplanResult(String routeId, int expectedVersion, RouteDTO route, String agentTaskId) {
        TravelRouteEntity entity = repository.findById(routeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在"));
        if (!entity.getVersion().equals(expectedVersion)) {
            throw new BusinessException(ErrorCode.CONFLICT, "行程版本冲突，请刷新后重试");
        }
        entity.setVersion(entity.getVersion() + 1);
        route.setRouteId(routeId);
        route.setVersion(entity.getVersion());
        route.setAgentTaskId(agentTaskId);
        if (route.getTitle() == null) {
            route.setTitle(entity.getTitle());
        }
        entity.setAgentTaskId(agentTaskId);
        entity.setPayload(writeJson(route));
        repository.save(entity);
        return route;
    }

    private TravelRouteEntity requireWritable(Long userId, String routeId, Integer version) {
        TravelRouteEntity entity = repository.findById(routeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在"));
        if (userId != null && entity.getUserId() != null && !userId.equals(entity.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        if (version == null || !entity.getVersion().equals(version)) {
            throw new BusinessException(ErrorCode.CONFLICT, "行程版本冲突，请刷新后重试");
        }
        return entity;
    }

    private RouteDTO ensureDays(RouteDTO route) {
        if (route.getDays() == null) {
            route.setDays(new ArrayList<>());
        }
        return route;
    }

    private RouteDTO.DayPlan findOrCreateDay(RouteDTO route, Integer dayIndex) {
        return route.getDays().stream()
                .filter(d -> dayIndex.equals(d.getDayIndex()))
                .findFirst()
                .orElseGet(() -> {
                    RouteDTO.DayPlan created = new RouteDTO.DayPlan();
                    created.setDayIndex(dayIndex);
                    created.setNodes(new ArrayList<>());
                    route.getDays().add(created);
                    return created;
                });
    }

    private RouteDTO bumpAndSave(TravelRouteEntity entity, RouteDTO route) {
        entity.setVersion(entity.getVersion() + 1);
        route.setVersion(entity.getVersion());
        entity.setPayload(writeJson(route));
        repository.save(entity);
        return route;
    }

    private void assignTimes(RouteDTO.DayPlan day, RouteDTO.Node node, String startTime, String endTime) {
        if (startTime != null && !startTime.isBlank()) {
            node.setStartTime(startTime);
            node.setEndTime(endTime != null && !endTime.isBlank() ? endTime : plusHours(startTime, 2));
            return;
        }
        List<RouteDTO.Node> nodes = day.getNodes();
        if (nodes == null || nodes.isEmpty()) {
            node.setStartTime("09:00");
            node.setEndTime("11:00");
            return;
        }
        String lastEnd = nodes.get(nodes.size() - 1).getEndTime();
        String nextStart = lastEnd != null && !lastEnd.isBlank() ? plusHours(lastEnd, 1) : "09:00";
        node.setStartTime(nextStart);
        node.setEndTime(plusHours(nextStart, 2));
    }

    private String plusHours(String hhmm, int hours) {
        int parsed = parseMinutes(hhmm);
        int next = Math.min(parsed + hours * 60, 22 * 60);
        return String.format("%02d:%02d", next / 60, next % 60);
    }

    private int parseMinutes(String hhmm) {
        if (hhmm == null) {
            return 9 * 60;
        }
        String[] parts = hhmm.split(":");
        try {
            int h = Integer.parseInt(parts[0].trim());
            int m = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 0;
            return h * 60 + m;
        } catch (NumberFormatException ex) {
            return 9 * 60;
        }
    }

    private Map<String, RouteDTO.Node> collectNodesById(RouteDTO route) {
        Map<String, RouteDTO.Node> byId = new LinkedHashMap<>();
        for (RouteDTO.DayPlan day : route.getDays()) {
            if (day.getNodes() == null) {
                continue;
            }
            for (RouteDTO.Node node : day.getNodes()) {
                if (node.getNodeId() != null) {
                    byId.put(node.getNodeId(), node);
                }
            }
        }
        return byId;
    }

    private List<RouteDTO.Node> mergeNodes(List<RouteDTO.Node> existing, List<RouteDTO.Node> incoming) {
        if (incoming == null) {
            return existing != null ? existing : List.of();
        }
        if (incoming.isEmpty()) {
            return List.of();
        }
        if (existing == null || existing.isEmpty()) {
            return new ArrayList<>(incoming);
        }
        boolean anyOverlap = incoming.stream()
                .filter(n -> n.getNodeId() != null)
                .anyMatch(n -> existing.stream().anyMatch(e -> n.getNodeId().equals(e.getNodeId())));
        if (!anyOverlap) {
            return new ArrayList<>(incoming);
        }
        Map<String, RouteDTO.Node> byId = new LinkedHashMap<>();
        if (existing != null) {
            for (RouteDTO.Node node : existing) {
                if (node.getNodeId() != null) {
                    byId.put(node.getNodeId(), node);
                }
            }
        }
        for (RouteDTO.Node node : incoming) {
            if (node.getNodeId() == null || node.getNodeId().isBlank()) {
                continue;
            }
            RouteDTO.Node prev = byId.get(node.getNodeId());
            if (prev == null) {
                byId.put(node.getNodeId(), node);
            } else {
                if (node.getPoiId() != null) {
                    prev.setPoiId(node.getPoiId());
                }
                if (node.getStartTime() != null) {
                    prev.setStartTime(node.getStartTime());
                }
                if (node.getEndTime() != null) {
                    prev.setEndTime(node.getEndTime());
                }
                if (node.getTransitToNext() != null) {
                    prev.setTransitToNext(node.getTransitToNext());
                }
            }
        }
        return new ArrayList<>(byId.values());
    }

    private RouteDTO readPayload(TravelRouteEntity e) {
        try {
            return objectMapper.readValue(e.getPayload(), RouteDTO.class);
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.INTERNAL, "行程数据损坏");
        }
    }

    private String writeJson(RouteDTO route) {
        try {
            return objectMapper.writeValueAsString(route);
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.INTERNAL, "行程序列化失败");
        }
    }
}
