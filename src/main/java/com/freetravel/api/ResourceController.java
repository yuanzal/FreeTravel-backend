package com.freetravel.api;

import com.freetravel.common.api.Result;
import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.modules.resource.dto.ResourceDtos;
import com.freetravel.modules.resource.port.PoiQueryPort;
import com.freetravel.modules.resource.port.VisaQueryPort;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@Tag(name = "resources")
@RestController
@RequestMapping("/api/v1/resources")
@RequiredArgsConstructor
public class ResourceController {

    private final PoiQueryPort poiQueryPort;
    private final VisaQueryPort visaQueryPort;

    @Operation(summary = "POI 详情")
    @GetMapping("/poi/{id}")
    public Result<ResourceDtos.PoiDetail> poiDetail(@PathVariable String id) {
        return Result.ok(poiQueryPort.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "POI 不存在")));
    }

    @Operation(summary = "POI 搜索")
    @GetMapping("/poi/search")
    public Result<List<ResourceDtos.PoiBrief>> poiSearch(
            @RequestParam String cityId,
            @RequestParam(required = false) String tags,
            @RequestParam(defaultValue = "20") int limit) {
        List<String> tagList = tags == null || tags.isBlank()
                ? List.of()
                : Arrays.stream(tags.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        return Result.ok(poiQueryPort.search(cityId, tagList, limit));
    }

    @Operation(summary = "签证查询（护照国 × 目的地）")
    @GetMapping("/visa")
    public Result<ResourceDtos.VisaSummary> visa(
            @RequestParam String passport,
            @RequestParam String destination) {
        if (passport.isBlank() || destination.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "passport 与 destination 必填");
        }
        return Result.ok(visaQueryPort.lookup(passport, destination)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "暂无该签证政策")));
    }
}
