package com.freetravel.modules.agent.service;

import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.modules.geo.domain.DestinationLevel;
import com.freetravel.modules.geo.dto.DestinationDTO;
import com.freetravel.modules.geo.port.GeoQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 规划目的地校验：仅允许 REGION / CITY，禁止大洲与国家直接进 Agent。
 */
@Component
@RequiredArgsConstructor
public class PlanDestinationValidator {

    public static final int MAX_REGION_RESEARCH_CITIES = 30;

    private final GeoQueryPort geoQueryPort;
    private final DestinationPlanningSupport destinationPlanningSupport;

    public void validate(List<String> destinationIds) {
        List<String> normalized = destinationPlanningSupport.normalizeDestinations(destinationIds);
        if (normalized.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请至少选择一个目的地");
        }
        for (String id : normalized) {
            DestinationDTO dest = geoQueryPort.findById(id)
                    .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "目的地不存在: " + id));
            DestinationLevel level = parseLevel(dest.getLevel());
            if (!isPlannable(level)) {
                throw new BusinessException(
                        ErrorCode.PLAN_DESTINATION_TOO_BROAD,
                        "请选择具体城市或一级行政区，不能直接选择国家或大洲：" + dest.getNameCn());
            }
            if (level == DestinationLevel.REGION) {
                long cityCount = destinationPlanningSupport.countDirectCities(id);
                if (cityCount > MAX_REGION_RESEARCH_CITIES) {
                    throw new BusinessException(
                            ErrorCode.PLAN_DESTINATION_TOO_BROAD,
                            "所选行政区范围过大，请改选具体城市：" + dest.getNameCn());
                }
            }
        }
    }

    public static boolean isPlannable(DestinationLevel level) {
        return level == DestinationLevel.REGION || level == DestinationLevel.CITY;
    }

    private static DestinationLevel parseLevel(String level) {
        if (level == null || level.isBlank()) {
            return DestinationLevel.COUNTRY;
        }
        try {
            return DestinationLevel.valueOf(level);
        } catch (IllegalArgumentException ex) {
            return DestinationLevel.COUNTRY;
        }
    }
}
