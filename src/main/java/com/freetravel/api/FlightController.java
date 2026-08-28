package com.freetravel.api;

import com.freetravel.common.api.Result;
import com.freetravel.modules.flight.dto.FlightDealDTO;
import com.freetravel.modules.flight.service.FlightQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "flight")
@RestController
@RequestMapping("/api/v1/flight")
@RequiredArgsConstructor
public class FlightController {

    private final FlightQueryService flightQueryService;

    @Operation(summary = "全球特价榜 Top N")
    @GetMapping("/deals/hot")
    public Result<List<FlightDealDTO>> hot(@RequestParam(defaultValue = "12") int limit) {
        return Result.ok(flightQueryService.hotDeals(limit));
    }

    @Operation(summary = "飞向指定目的地的特价榜")
    @GetMapping("/deals/to")
    public Result<List<FlightDealDTO>> dealsTo(
            @RequestParam String destination,
            @RequestParam(required = false) String month) {
        return Result.ok(flightQueryService.dealsTo(destination, month));
    }

    @Operation(summary = "精确/模糊搜索（指定出发地与目的地）")
    @GetMapping("/search")
    public Result<List<FlightDealDTO>> search(
            @RequestParam String origin,
            @RequestParam String destination,
            @RequestParam(required = false) String date,
            @RequestParam(defaultValue = "0") int flexDays) {
        return Result.ok(flightQueryService.search(origin, destination, date, flexDays));
    }

    @Operation(summary = "逆向模糊搜索：任意出发地飞向指定目的地")
    @GetMapping("/search/reverse")
    public Result<List<FlightDealDTO>> reverse(
            @RequestParam String destination,
            @RequestParam(required = false) String dateRange,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer maxPrice,
            @RequestParam(defaultValue = "CNY") String currency,
            @RequestParam(defaultValue = "price_asc") String sort) {
        return Result.ok(flightQueryService.reverseSearch(
                destination, dateRange, from, to, maxPrice, currency, sort));
    }
}
