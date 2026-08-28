package com.freetravel.modules.flight.port;

import com.freetravel.modules.flight.dto.FlightDealDTO;
import com.freetravel.modules.flight.dto.FlightDtos;

import java.util.List;

/**
 * 精确/模糊搜索与逆向检索。对接外部机票项目或 Stub。
 * 禁止被 agent 依赖的反向：本模块不依赖 agent。
 */
public interface FlightSearchPort {

    List<FlightDealDTO> search(FlightDtos.SearchQuery query);

    List<FlightDealDTO> reverseSearch(FlightDtos.ReverseQuery query);
}
