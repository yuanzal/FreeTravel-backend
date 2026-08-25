package com.freetravel.modules.resource.port;

import com.freetravel.modules.resource.dto.ResourceDtos;

import java.util.List;
import java.util.Optional;

public interface PoiQueryPort {

    List<ResourceDtos.PoiBrief> search(String cityId, List<String> tags, int limit);

    Optional<ResourceDtos.PoiDetail> findById(String poiId);
}
