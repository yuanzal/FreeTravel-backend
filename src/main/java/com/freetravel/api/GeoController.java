package com.freetravel.api;

import com.freetravel.common.api.Result;
import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.modules.geo.dto.DestinationDTO;
import com.freetravel.modules.geo.port.GeoQueryPort;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "geo")
@RestController
@RequestMapping("/api/v1/geo")
@RequiredArgsConstructor
public class GeoController {

    private final GeoQueryPort geoQueryPort;

    @Operation(summary = "热门目的地")
    @GetMapping("/destinations/hot")
    public Result<List<DestinationDTO>> hot() {
        return Result.ok(geoQueryPort.hot());
    }

    @Operation(summary = "目的地详情")
    @GetMapping("/destinations/{id}")
    public Result<DestinationDTO> detail(@PathVariable String id) {
        return Result.ok(geoQueryPort.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "目的地不存在")));
    }

    @Operation(summary = "搜索目的地")
    @GetMapping("/search")
    public Result<List<DestinationDTO>> search(@RequestParam String keyword) {
        return Result.ok(geoQueryPort.search(keyword));
    }

    @Operation(summary = "下级目的地树")
    @GetMapping("/tree/{parentId}")
    public Result<List<DestinationDTO>> tree(@PathVariable String parentId) {
        return Result.ok(geoQueryPort.children(parentId));
    }

    @Operation(summary = "大洲列表（骨架）")
    @GetMapping("/continents")
    public Result<List<String>> continents() {
        return Result.ok(List.of("EUROPE", "ASIA", "NORTH_AMERICA", "OCEANIA"));
    }
}
