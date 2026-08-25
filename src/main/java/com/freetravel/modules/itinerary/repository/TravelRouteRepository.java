package com.freetravel.modules.itinerary.repository;

import com.freetravel.modules.itinerary.domain.TravelRouteEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TravelRouteRepository extends JpaRepository<TravelRouteEntity, String> {

    List<TravelRouteEntity> findByUserIdOrderByUpdatedAtDesc(Long userId);
}
