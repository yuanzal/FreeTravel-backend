package com.freetravel.modules.geo.repository;

import com.freetravel.modules.geo.domain.DestinationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DestinationRepository extends JpaRepository<DestinationEntity, String> {

    List<DestinationEntity> findByHotTrueOrderByHotRankAsc();

    List<DestinationEntity> findByParentId(String parentId);

    @Query("""
            select d from DestinationEntity d
            where lower(d.nameCn) like lower(concat('%', :kw, '%'))
               or lower(d.nameEn) like lower(concat('%', :kw, '%'))
               or lower(d.id) like lower(concat('%', :kw, '%'))
            """)
    List<DestinationEntity> search(@Param("kw") String keyword);
}
