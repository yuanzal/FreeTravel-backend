package com.freetravel.modules.resource.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.modules.resource.domain.PoiEntity;
import com.freetravel.modules.resource.domain.VisaPolicyEntity;
import com.freetravel.modules.resource.dto.ResourceDtos;
import com.freetravel.modules.resource.port.PoiQueryPort;
import com.freetravel.modules.resource.port.VisaQueryPort;
import com.freetravel.modules.resource.repository.PoiRepository;
import com.freetravel.modules.resource.repository.VisaPolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ResourceQueryService implements PoiQueryPort, VisaQueryPort {

    private final PoiRepository poiRepository;
    private final VisaPolicyRepository visaPolicyRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<ResourceDtos.PoiBrief> search(String cityId, List<String> tags, int limit) {
        int safeLimit = limit <= 0 ? 20 : Math.min(limit, 50);
        return poiRepository.findByCityId(cityId).stream()
                .filter(p -> matchTags(p, tags))
                .limit(safeLimit)
                .map(this::toBrief)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ResourceDtos.PoiDetail> findById(String poiId) {
        return poiRepository.findById(poiId).map(this::toDetail);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ResourceDtos.VisaSummary> lookup(String passportCountry, String destinationId) {
        return visaPolicyRepository.findByPassportCountryAndDestinationId(passportCountry, destinationId)
                .map(this::toVisa);
    }

    private boolean matchTags(PoiEntity p, List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return true;
        }
        List<String> poiTags = parseTags(p.getTagsJson());
        return tags.stream().anyMatch(poiTags::contains);
    }

    private ResourceDtos.PoiBrief toBrief(PoiEntity e) {
        ResourceDtos.PoiBrief b = new ResourceDtos.PoiBrief();
        b.setPoiId(e.getId());
        b.setCityId(e.getCityId());
        b.setNameCn(e.getNameCn());
        b.setNameEn(e.getNameEn());
        b.setTags(parseTags(e.getTagsJson()));
        return b;
    }

    private ResourceDtos.PoiDetail toDetail(PoiEntity e) {
        ResourceDtos.PoiDetail d = new ResourceDtos.PoiDetail();
        d.setPoiId(e.getId());
        d.setCityId(e.getCityId());
        d.setNameCn(e.getNameCn());
        d.setNameEn(e.getNameEn());
        d.setTags(parseTags(e.getTagsJson()));
        d.setLat(e.getLat());
        d.setLng(e.getLng());
        d.setBrief(e.getBrief());
        return d;
    }

    private ResourceDtos.VisaSummary toVisa(VisaPolicyEntity e) {
        ResourceDtos.VisaSummary v = new ResourceDtos.VisaSummary();
        v.setPassportCountry(e.getPassportCountry());
        v.setDestinationId(e.getDestinationId());
        v.setPolicyType(e.getPolicyType());
        v.setDifficultyLevel(e.getDifficultyLevel());
        v.setProcessingDays(e.getProcessingDays());
        v.setBriefRequirement(e.getBriefRequirement());
        return v;
    }

    private List<String> parseTags(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }
}
