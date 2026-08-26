package com.freetravel.modules.agent.validation;

import com.freetravel.modules.itinerary.dto.RouteDTO;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class RouteSchemaValidator {

    public void validate(RouteDTO route) {
        if (route == null) {
            throw new IllegalStateException("Schema: route is null");
        }
        if (route.getDays() == null || route.getDays().isEmpty()) {
            throw new IllegalStateException("Schema: days must not be empty");
        }
        Set<String> nodeIds = new HashSet<>();
        boolean hasPoi = false;
        for (RouteDTO.DayPlan day : route.getDays()) {
            if (day.getDayIndex() == null || day.getDayIndex() < 1) {
                throw new IllegalStateException("Schema: invalid dayIndex");
            }
            List<RouteDTO.Node> nodes = day.getNodes();
            if (nodes == null || nodes.isEmpty()) {
                throw new IllegalStateException("Schema: day " + day.getDayIndex() + " has no nodes");
            }
            if (nodes.size() > 5) {
                throw new IllegalStateException("Schema: too many nodes per day");
            }
            for (RouteDTO.Node node : nodes) {
                if (node.getNodeId() == null || node.getNodeId().isBlank()) {
                    throw new IllegalStateException("Schema: nodeId required");
                }
                if (!nodeIds.add(node.getNodeId())) {
                    throw new IllegalStateException("Schema: duplicate nodeId " + node.getNodeId());
                }
                if (node.getPoiId() != null && !node.getPoiId().isBlank()) {
                    hasPoi = true;
                }
            }
        }
        if (!hasPoi) {
            throw new IllegalStateException("Schema: no grounded poiId");
        }
    }
}
