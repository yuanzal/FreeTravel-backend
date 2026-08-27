package com.freetravel.modules.geo.repository;

import com.freetravel.modules.geo.domain.DestinationEntity;
import com.freetravel.modules.geo.domain.DestinationLevel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DestinationRepository extends JpaRepository<DestinationEntity, String> {

    List<DestinationEntity> findByHotTrueOrderByHotRankAsc();

    List<DestinationEntity> findByParentId(String parentId);

    Page<DestinationEntity> findByParentId(String parentId, Pageable pageable);

    Page<DestinationEntity> findByParentIdAndLevel(String parentId, DestinationLevel level, Pageable pageable);

    long countByParentIdAndLevel(String parentId, DestinationLevel level);

    Optional<DestinationEntity> findByExternalSourceAndExternalId(String externalSource, String externalId);

    @Query("""
            select d from DestinationEntity d
            where d.level = com.freetravel.modules.geo.domain.DestinationLevel.CITY
              and d.featured = true
              and (d.parentId = :countryId
                   or d.parentId in (
                       select r.id from DestinationEntity r
                       where r.parentId = :countryId and r.level = com.freetravel.modules.geo.domain.DestinationLevel.REGION
                   ))
            order by d.populationTier desc, d.nameCn asc
            """)
    Page<DestinationEntity> findFeaturedCitiesByCountry(
            @Param("countryId") String countryId,
            Pageable pageable);

    @Query("""
            select count(d) from DestinationEntity d
            where d.level = com.freetravel.modules.geo.domain.DestinationLevel.CITY
              and d.featured = true
              and (d.parentId = :countryId
                   or d.parentId in (
                       select r.id from DestinationEntity r
                       where r.parentId = :countryId and r.level = com.freetravel.modules.geo.domain.DestinationLevel.REGION
                   ))
            """)
    long countFeaturedCitiesByCountry(@Param("countryId") String countryId);

    long countByParentId(String parentId);

    List<DestinationEntity> findByLevelOrderByNameCnAsc(DestinationLevel level);

    Page<DestinationEntity> findByLevel(DestinationLevel level, Pageable pageable);

    Page<DestinationEntity> findByContinentAndLevel(String continent, DestinationLevel level, Pageable pageable);

    Page<DestinationEntity> findByContinent(String continent, Pageable pageable);

    List<DestinationEntity> findByContinentAndHotTrueOrderByHotRankAsc(String continent);

    @Query("""
            select d from DestinationEntity d
            where (:level is null or d.level = :level)
              and (:continent is null or d.continent = :continent)
              and (
                lower(d.searchText) like lower(concat('%', :kw, '%'))
                or lower(d.nameCn) like lower(concat('%', :kw, '%'))
                or lower(d.nameEn) like lower(concat('%', :kw, '%'))
                or lower(d.id) like lower(concat('%', :kw, '%'))
              )
            order by d.hot desc, d.nameCn asc
            """)
    List<DestinationEntity> searchFiltered(
            @Param("kw") String keyword,
            @Param("level") DestinationLevel level,
            @Param("continent") String continent,
            Pageable pageable);
}
