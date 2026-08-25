package com.freetravel.modules.geo.port;

import com.freetravel.modules.geo.dto.DestinationDTO;

import java.util.List;
import java.util.Optional;

/** geo 模块对外 Port（供 agent Tool 等调用） */
public interface GeoQueryPort {

    List<DestinationDTO> hot();

    List<DestinationDTO> search(String keyword);

    Optional<DestinationDTO> findById(String destinationId);

    List<DestinationDTO> children(String parentId);
}
