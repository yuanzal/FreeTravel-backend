package com.freetravel.modules.resource.repository;

import com.freetravel.modules.resource.domain.PoiEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PoiRepository extends JpaRepository<PoiEntity, String> {

    List<PoiEntity> findByCityId(String cityId);
}
