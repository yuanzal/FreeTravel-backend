package com.freetravel.api;

import com.freetravel.common.api.PageResult;
import com.freetravel.common.api.Result;
import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.modules.geo.dto.DestinationDTO;
import com.freetravel.modules.geo.dto.DestinationProfileDTO;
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

    @Operation(summary = "目的地 Profile（介绍 + 子节点数）")
    @GetMapping("/profile/{id}")
    public Result<DestinationProfileDTO> profile(@PathVariable String id) {
        return Result.ok(geoQueryPort.profile(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "目的地不存在")));
    }

    @Operation(summary = "搜索目的地（支持 level / continent 过滤）")
    @GetMapping("/search")
    public Result<List<DestinationDTO>> search(
            @RequestParam String keyword,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String continent) {
        return Result.ok(geoQueryPort.search(keyword, level, continent));
    }

    @Operation(summary = "下级目的地树（全量，兼容阶段 1）")
    @GetMapping("/tree/{parentId}")
    public Result<List<DestinationDTO>> tree(@PathVariable String parentId) {
        return Result.ok(geoQueryPort.children(parentId));
    }

    @Operation(summary = "下级目的地分页（scope=all 全部行政区/城市；scope=recommended 热门国家推荐城市）")
    @GetMapping("/children/{parentId}")
    public Result<PageResult<DestinationDTO>> children(
            @PathVariable String parentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size,
            @RequestParam(defaultValue = "all") String scope) {
        return Result.ok(geoQueryPort.childrenPaged(parentId, page, size, scope));
    }

    @Operation(summary = "分级浏览（默认国家层）")
    @GetMapping("/browse")
    public Result<PageResult<DestinationDTO>> browse(
            @RequestParam(required = false) String continent,
            @RequestParam(required = false) String level,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size) {
        return Result.ok(geoQueryPort.browse(continent, level, page, size));
    }

    @Operation(summary = "大洲列表")
    @GetMapping("/continents")
    public Result<List<DestinationDTO>> continents() {
        return Result.ok(geoQueryPort.continents());
    }
}
