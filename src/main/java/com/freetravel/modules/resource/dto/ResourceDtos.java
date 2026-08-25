package com.freetravel.modules.resource.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

public final class ResourceDtos {

    private ResourceDtos() {
    }

    @Data
    public static class PoiBrief {
        private String poiId;
        private String cityId;
        private String nameCn;
        private String nameEn;
        private List<String> tags;
    }

    @Data
    public static class PoiDetail extends PoiBrief {
        private BigDecimal lat;
        private BigDecimal lng;
        private String brief;
    }

    @Data
    public static class VisaSummary {
        private String passportCountry;
        private String destinationId;
        private String policyType;
        private Integer difficultyLevel;
        private Integer processingDays;
        private String briefRequirement;
    }
}
