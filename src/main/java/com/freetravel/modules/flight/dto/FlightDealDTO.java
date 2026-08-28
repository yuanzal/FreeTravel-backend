package com.freetravel.modules.flight.dto;

import lombok.Data;

/**
 * 特价/检索结果一条航线。destination 尽量与 geo 城市 id 对齐（TYO / PAR / BKK / ZRH），
 * 便于前端「以此为起点规划」跳转 {@code /plan?destinations=}。
 */
@Data
public class FlightDealDTO {

    private String origin;
    private String originName;
    private String destination;
    private String destinationName;
    /** 票价，单位与 currency 一致（默认 CNY 元） */
    private Integer price;
    private String currency;
    /** yyyy-MM-dd */
    private String departDate;
    /** yyyy-MM-dd，可空（单程） */
    private String returnDate;
    /** 航司 IATA，如 MU */
    private String airline;
    private String airlineName;
    /** ECONOMY / BUSINESS 等 */
    private String cabin;
    /** STUB / EXTERNAL */
    private String source;
}
