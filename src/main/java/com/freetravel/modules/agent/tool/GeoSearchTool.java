package com.freetravel.modules.agent.tool;

import com.freetravel.modules.geo.dto.DestinationDTO;
import com.freetravel.modules.geo.port.GeoQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class GeoSearchTool {

    private final GeoQueryPort geoQuery;

    /** Tool: geo_search */
    public List<DestinationDTO> geoSearch(String keyword) {
        return geoQuery.search(keyword, null, null);
    }
}
