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

    private Long currentUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long id)) {
            return null;
        }
        return id;
    }
}
