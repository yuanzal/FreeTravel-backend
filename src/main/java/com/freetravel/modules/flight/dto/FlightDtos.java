package com.freetravel.modules.flight.dto;

import lombok.Data;

public final class FlightDtos {

    private FlightDtos() {
    }

    @Data
    public static class SearchQuery {
        private String origin;
        private String destination;
        /** yyyy-MM-dd */
        private String date;
        private int flexDays;
    }

    @Data
    public static class ReverseQuery {
        private String destination;
        /** yyyy-MM-dd */
        private String dateFrom;
        /** yyyy-MM-dd */
        private String dateTo;
        private Integer maxPrice;
        private String currency;
        /** price_asc | date_asc */
        private String sort;
    }
}
