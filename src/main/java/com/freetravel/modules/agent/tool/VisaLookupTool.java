package com.freetravel.modules.agent.tool;

import com.freetravel.modules.resource.dto.ResourceDtos;
import com.freetravel.modules.resource.port.VisaQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class VisaLookupTool {

    private final VisaQueryPort visaQuery;

    /** Tool: visa_lookup */
    public Optional<ResourceDtos.VisaSummary> visaLookup(String passportCountry, String destinationId) {
        return visaQuery.lookup(passportCountry, destinationId);
    }
}
