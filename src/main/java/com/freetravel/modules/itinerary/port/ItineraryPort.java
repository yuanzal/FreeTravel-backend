package com.freetravel.modules.itinerary.port;

import com.freetravel.modules.itinerary.dto.ItineraryDtos;
import com.freetravel.modules.itinerary.dto.RouteDTO;

import java.util.List;
import java.util.Optional;

public interface ItineraryPort {

    RouteDTO save(Long userId, ItineraryDtos.SaveRequest request);

    Optional<RouteDTO> findById(String routeId);

    List<ItineraryDtos.RouteSummary> listMine(Long userId);

    RouteDTO patchNodes(Long userId, String routeId, ItineraryDtos.PatchNodesRequest request);

    /** Agent 草稿落库（可匿名） */
    RouteDTO saveDraft(String agentTaskId, RouteDTO route);
}
