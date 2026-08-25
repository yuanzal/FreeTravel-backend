package com.freetravel.modules.resource.port;

import com.freetravel.modules.resource.dto.ResourceDtos;

import java.util.Optional;

public interface VisaQueryPort {

    Optional<ResourceDtos.VisaSummary> lookup(String passportCountry, String destinationId);
}
