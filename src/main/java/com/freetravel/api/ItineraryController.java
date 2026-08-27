package com.freetravel.api;

import com.freetravel.common.api.Result;
import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.modules.itinerary.dto.ItineraryDtos;
import com.freetravel.modules.itinerary.dto.RouteDTO;
import com.freetravel.modules.itinerary.port.ItineraryPort;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "itinerary")
@RestController
@RequestMapping("/api/v1/itinerary")
@RequiredArgsConstructor
public class ItineraryController {

    private final ItineraryPort itineraryPort;

    @Operation(summary = "保存行程")
    @PostMapping
    public Result<RouteDTO> save(Authentication authentication, @Valid @RequestBody ItineraryDtos.SaveRequest request) {
        Long userId = currentUserId(authentication);
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "保存行程需登录");
        }
        return Result.ok(itineraryPort.save(userId, request));
    }

    @Operation(summary = "我的行程列表")
    @GetMapping("/me")
    public Result<List<ItineraryDtos.RouteSummary>> me(Authentication authentication) {
        Long userId = currentUserId(authentication);
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return Result.ok(itineraryPort.listMine(userId));
    }

    @Operation(summary = "行程详情")
    @GetMapping("/{routeId}")
    public Result<RouteDTO> detail(@PathVariable String routeId) {
        return Result.ok(itineraryPort.findById(routeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在")));
    }

    @Operation(summary = "局部更新节点")
    @PatchMapping("/{id}/nodes")
    public Result<RouteDTO> patchNodes(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody ItineraryDtos.PatchNodesRequest request) {
        return Result.ok(itineraryPort.patchNodes(currentUserId(authentication), id, request));
    }

    @Operation(summary = "新增节点（M9-F1）")
    @PostMapping("/{id}/nodes")
    public Result<RouteDTO> addNode(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody ItineraryDtos.AddNodeRequest request) {
        return Result.ok(itineraryPort.addNode(currentUserId(authentication), id, request));
    }

    @Operation(summary = "删除节点（M9-F2）")
    @DeleteMapping("/{id}/nodes/{nodeId}")
    public Result<RouteDTO> deleteNode(
            Authentication authentication,
            @PathVariable String id,
            @PathVariable String nodeId,
            @RequestParam Integer version) {
        return Result.ok(itineraryPort.deleteNode(currentUserId(authentication), id, nodeId, version));
    }

    @Operation(summary = "节点排序 / 跨天移动（M9-F3）")
    @PutMapping("/{id}/nodes/order")
    public Result<RouteDTO> reorderNodes(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody ItineraryDtos.ReorderNodesRequest request) {
        return Result.ok(itineraryPort.reorderNodes(currentUserId(authentication), id, request));
    }

    @Operation(summary = "删除行程")
    @DeleteMapping("/{id}")
    public Result<Void> delete(Authentication authentication, @PathVariable String id) {
        itineraryPort.delete(currentUserId(authentication), id);
        return Result.ok();
    }

    @Operation(summary = "重命名行程")
    @PatchMapping("/{id}")
    public Result<RouteDTO> rename(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody ItineraryDtos.UpdateTitleRequest request) {
        return Result.ok(itineraryPort.updateTitle(currentUserId(authentication), id, request.getTitle()));
    }

    @Operation(summary = "复制为新行程")
    @PostMapping("/{id}/duplicate")
    public Result<RouteDTO> duplicate(Authentication authentication, @PathVariable String id) {
        return Result.ok(itineraryPort.duplicate(currentUserId(authentication), id));
    }

    private Long currentUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long id)) {
            return null;
        }
        return id;
    }
}
