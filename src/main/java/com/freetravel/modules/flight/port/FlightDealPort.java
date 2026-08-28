package com.freetravel.modules.flight.port;

import com.freetravel.modules.flight.dto.FlightDealDTO;

import java.util.List;

/** 特价榜。实现侧可做缓存；应用层 {@code FlightQueryService} 再套一层 TTL。 */
public interface FlightDealPort {

    List<FlightDealDTO> hotDeals(int limit);

    /**
     * 飞向指定目的地的特价。
     *
     * @param destination IATA / 城市 id，如 TYO
     * @param month       yyyy-MM，可空则由实现决定默认月
     */
    List<FlightDealDTO> dealsTo(String destination, String month);
}
