package com.freetravel.modules.geo.repository;

import com.freetravel.modules.geo.domain.GeoCscCityEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GeoCscCityRepository extends JpaRepository<GeoCscCityEntity, Integer> {

    @Query("""
            select c from GeoCscCityEntity c
            where c.stateCscId = :stateCscId
              and (c.placeType is null or c.placeType = '' or c.placeType in :placeTypes)
            order by case when c.population is null then 0 else 1 end desc, c.population desc, c.nameEn asc
            """)
    Page<GeoCscCityEntity> findBrowsableByState(
            @Param("stateCscId") int stateCscId,
            @Param("placeTypes") java.util.List<String> placeTypes,
            Pageable pageable);

    @Query("""
            select count(c) from GeoCscCityEntity c
            where c.stateCscId = :stateCscId
              and (c.placeType is null or c.placeType = '' or c.placeType in :placeTypes)
            """)
    long countBrowsableByState(
            @Param("stateCscId") int stateCscId,
            @Param("placeTypes") java.util.List<String> placeTypes);

    @Query("""
            select c from GeoCscCityEntity c
            where c.countryIso2 = :countryIso2
              and (c.placeType is null or c.placeType = '' or c.placeType in :placeTypes)
            order by case when c.population is null then 0 else 1 end desc, c.population desc, c.nameEn asc
            """)
    Page<GeoCscCityEntity> findBrowsableByCountry(
            @Param("countryIso2") String countryIso2,
            @Param("placeTypes") java.util.List<String> placeTypes,
            Pageable pageable);

    @Query("""
            select count(c) from GeoCscCityEntity c
            where c.countryIso2 = :countryIso2
              and (c.placeType is null or c.placeType = '' or c.placeType in :placeTypes)
            """)
    long countBrowsableByCountry(
            @Param("countryIso2") String countryIso2,
            @Param("placeTypes") java.util.List<String> placeTypes);
}
