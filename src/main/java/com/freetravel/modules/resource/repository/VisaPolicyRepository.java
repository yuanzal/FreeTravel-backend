package com.freetravel.modules.resource.repository;

import com.freetravel.modules.resource.domain.VisaPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VisaPolicyRepository extends JpaRepository<VisaPolicyEntity, Long> {

    Optional<VisaPolicyEntity> findByPassportCountryAndDestinationId(String passportCountry, String destinationId);
}
