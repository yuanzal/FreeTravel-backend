package com.freetravel.modules.geo.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.modules.geo.domain.DestinationEntity;
import com.freetravel.modules.geo.dto.DestinationDTO;
import com.freetravel.modules.geo.port.GeoQueryPort;
import com.freetravel.modules.geo.repository.DestinationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class GeoQueryService implements GeoQueryPort {

    private final DestinationRepository destinationRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<DestinationDTO> hot() {
        return destinationRepository.findByHotTrueOrderByHotRankAsc().stream().map(this::toDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DestinationDTO> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        return destinationRepository.search(keyword.trim()).stream().limit(20).map(this::toDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DestinationDTO> findById(String destinationId) {
        return destinationRepository.findById(destinationId).map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DestinationDTO> children(String parentId) {
        return destinationRepository.findByParentId(parentId).stream().map(this::toDto).toList();
    }

    private DestinationDTO toDto(DestinationEntity e) {
        DestinationDTO dto = new DestinationDTO();
        dto.setDestinationId(e.getId());
        dto.setNameCn(e.getNameCn());
        dto.setNameEn(e.getNameEn());
        dto.setContinent(e.getContinent());
        dto.setParentId(e.getParentId());
        dto.setCoverImageUrl(e.getCoverImageUrl());
        dto.setTags(parseTags(e.getTagsJson()));
        return dto;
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
