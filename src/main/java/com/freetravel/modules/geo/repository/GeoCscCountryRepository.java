package com.freetravel.modules.geo.repository;

import com.freetravel.modules.geo.domain.GeoCscCountryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GeoCscCountryRepository extends JpaRepository<GeoCscCountryEntity, Integer> {

    Optional<GeoCscCountryEntity> findByIso3(String iso3);

    Optional<GeoCscCountryEntity> findByIso2(String iso2);
}
