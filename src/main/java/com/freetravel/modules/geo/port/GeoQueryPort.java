package com.freetravel.modules.geo.port;

import com.freetravel.common.api.PageResult;
import com.freetravel.modules.geo.dto.DestinationDTO;
import com.freetravel.modules.geo.dto.DestinationProfileDTO;

import java.util.List;
import java.util.Optional;

/** geo 模块对外 Port（供 agent Tool 等调用） */
public interface GeoQueryPort {

    List<DestinationDTO> hot();

    List<DestinationDTO> search(String keyword, String level, String continent);

    Optional<DestinationDTO> findById(String destinationId);

    List<DestinationDTO> children(String parentId);

    PageResult<DestinationDTO> childrenPaged(String parentId, int page, int size, String scope);

    long countRegionBrowsableCities(String regionId);

    PageResult<DestinationDTO> browse(String continent, String level, int page, int size);

    List<DestinationDTO> continents();

    Optional<DestinationProfileDTO> profile(String destinationId);
}
