package com.freetravel.modules.agent.tool;

import com.freetravel.modules.resource.dto.ResourceDtos;
import com.freetravel.modules.resource.port.PoiQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class PoiSearchTool {

    private final PoiQueryPort poiQuery;

    /** Tool: poi_search */
    public List<ResourceDtos.PoiBrief> poiSearch(String cityId, List<String> themes, int limit) {
        return poiQuery.search(cityId, themes, limit);
    }

    public Optional<ResourceDtos.PoiDetail> findById(String poiId) {
        return poiQuery.findById(poiId);
    }
}
