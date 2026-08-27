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

    /** M9-F1：新增节点（乐观锁 version） */
    RouteDTO addNode(Long userId, String routeId, ItineraryDtos.AddNodeRequest request);

    /** M9-F2：删除节点（乐观锁 version） */
    RouteDTO deleteNode(Long userId, String routeId, String nodeId, Integer version);

    /** M9-F3：同天排序 / 跨天移动（乐观锁 version） */
    RouteDTO reorderNodes(Long userId, String routeId, ItineraryDtos.ReorderNodesRequest request);

    /** M7-F1：删除行程（仅 owner） */
    void delete(Long userId, String routeId);

    /** M7-F2：改标题（仅 owner） */
    RouteDTO updateTitle(Long userId, String routeId, String title);

    /** M7-F3：复制为新行程（仅 owner） */
    RouteDTO duplicate(Long userId, String routeId);

    /** Agent 草稿落库（可匿名） */
    RouteDTO saveDraft(String agentTaskId, RouteDTO route);

    /** HITL replan 完成后更新已有行程 */
    RouteDTO updateReplanResult(String routeId, int expectedVersion, RouteDTO route, String agentTaskId);
}
