package com.freetravel.modules.agent.service;

import com.freetravel.modules.geo.domain.DestinationLevel;
import com.freetravel.modules.geo.dto.DestinationDTO;
import com.freetravel.modules.geo.port.GeoQueryPort;
import com.freetravel.modules.itinerary.dto.RouteDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 将用户选择的目的地（REGION/CITY）解析为规划用的 cityId，并校验多目的地覆盖。
 */
@Component
@RequiredArgsConstructor
public class DestinationPlanningSupport {

    private final GeoQueryPort geoQueryPort;

    /** 签证查询用：城市/地区向上解析到国家。 */
    public String resolveCountryId(String destinationId) {
        DestinationDTO current = geoQueryPort.findById(destinationId).orElse(null);
        if (current == null) {
            return destinationId;
        }
        if (DestinationLevel.COUNTRY.name().equals(current.getLevel())) {
            return current.getDestinationId();
        }
        if (current.getParentPath() != null) {
            for (int i = current.getParentPath().size() - 1; i >= 0; i--) {
                DestinationDTO.ParentPathItem item = current.getParentPath().get(i);
                if (DestinationLevel.COUNTRY.name().equals(item.getLevel())) {
                    return item.getDestinationId();
                }
            }
        }
        String parentId = current.getParentId();
        while (parentId != null && !parentId.isBlank()) {
            DestinationDTO parent = geoQueryPort.findById(parentId).orElse(null);
            if (parent == null) {
                break;
            }
            if (DestinationLevel.COUNTRY.name().equals(parent.getLevel())) {
                return parent.getDestinationId();
            }
            parentId = parent.getParentId();
        }
        return destinationId;
    }

    /** 规划日程时每个目的地对应的「主 cityId」。 */
    public String resolvePrimaryCityId(String destinationId) {
        DestinationDTO dest = geoQueryPort.findById(destinationId).orElse(null);
        if (dest == null) {
            return destinationId;
        }
        if (DestinationLevel.CITY.name().equals(dest.getLevel())) {
            return destinationId;
        }
        if (DestinationLevel.REGION.name().equals(dest.getLevel())) {
            return geoQueryPort.children(destinationId).stream()
                    .filter(c -> DestinationLevel.CITY.name().equals(c.getLevel()))
                    .map(DestinationDTO::getDestinationId)
                    .findFirst()
                    .orElse(destinationId);
        }
        return destinationId;
    }

    /** Research 阶段：CITY 自身；REGION 展开直接下属城市（有上限）。 */
    public List<String> resolveResearchCityIds(String destinationId) {
        DestinationDTO dest = geoQueryPort.findById(destinationId).orElse(null);
        if (dest == null) {
            return List.of(destinationId);
        }
        if (DestinationLevel.CITY.name().equals(dest.getLevel())) {
            return List.of(destinationId);
        }
        if (DestinationLevel.REGION.name().equals(dest.getLevel())) {
            List<String> cityIds = geoQueryPort.children(destinationId).stream()
                    .filter(c -> DestinationLevel.CITY.name().equals(c.getLevel()))
                    .map(DestinationDTO::getDestinationId)
                    .limit(PlanDestinationValidator.MAX_REGION_RESEARCH_CITIES)
                    .toList();
            return cityIds.isEmpty() ? List.of(destinationId) : cityIds;
        }
        return List.of(destinationId);
    }

    public long countDirectCities(String regionId) {
        return geoQueryPort.countRegionBrowsableCities(regionId);
    }

    public List<String> normalizeDestinations(List<String> destinations) {
        if (destinations == null || destinations.isEmpty()) {
            return List.of();
        }
        return destinations.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }

    /**
     * 校验行程是否覆盖用户请求的多个目的地（按主 cityId 判断）。
     * 仅覆盖 1 个时抛出异常，供 LLM 结果回退 Stub。
     */
    public void assertMultiDestinationCoverage(RouteDTO route, List<String> destinations) {
        List<String> normalized = normalizeDestinations(destinations);
        if (normalized.size() <= 1 || route.getDays() == null || route.getDays().isEmpty()) {
            return;
        }
        Set<String> expectedCities = normalized.stream()
                .map(this::resolvePrimaryCityId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (expectedCities.size() <= 1) {
            return;
        }
        Set<String> usedCities = route.getDays().stream()
                .map(RouteDTO.DayPlan::getCityId)
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        long covered = expectedCities.stream().filter(usedCities::contains).count();
        if (covered < 2) {
            throw new IllegalStateException(
                    "Critic: route only covers one destination, expected cities among " + expectedCities);
        }
    }

    /** 按目的地轮转分配 cityId（Stub 确定性编排）。 */
    public List<String> assignCitiesByDay(List<String> destinations, int dayCount) {
        List<String> normalized = normalizeDestinations(destinations);
        if (normalized.isEmpty()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (int d = 0; d < dayCount; d++) {
            String dest = normalized.get(d % normalized.size());
            result.add(resolvePrimaryCityId(dest));
        }
        return result;
    }
}
