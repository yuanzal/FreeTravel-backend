package com.freetravel.modules.itinerary.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ItineraryService implements ItineraryPort {

    private final TravelRouteRepository repository;
    private final ObjectMapper objectMapper;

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
        route.setRouteId(entity.getId());
        route.setVersion(entity.getVersion());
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
            ItineraryDtos.RouteSummary s = new ItineraryDtos.RouteSummary();
            s.setRouteId(e.getId());
            s.setTitle(e.getTitle());
            s.setVersion(e.getVersion());
            s.setUpdatedAt(DateTimeFormatter.ISO_INSTANT.format(e.getUpdatedAt().atOffset(ZoneOffset.UTC)));
            return s;
        }).toList();
    }

    @Override
    @Transactional
    public RouteDTO patchNodes(Long userId, String routeId, ItineraryDtos.PatchNodesRequest request) {
        TravelRouteEntity entity = repository.findById(routeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在"));
        if (userId != null && entity.getUserId() != null && !userId.equals(entity.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        if (!entity.getVersion().equals(request.getVersion())) {
            throw new BusinessException(ErrorCode.CONFLICT, "行程版本冲突，请刷新后重试");
        }
        RouteDTO route = readPayload(entity);
        // 骨架：整表替换指定 day 的 nodes；完整合并逻辑在 M4 实现
        if (route.getDays() != null && request.getDayIndex() != null) {
            route.getDays().stream()
                    .filter(d -> request.getDayIndex().equals(d.getDayIndex()))
                    .findFirst()
                    .ifPresent(d -> d.setNodes(request.getNodes()));
        }
        entity.setVersion(entity.getVersion() + 1);
        route.setVersion(entity.getVersion());
        entity.setPayload(writeJson(route));
        repository.save(entity);
        return route;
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
