package com.freetravel.modules.geo.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.common.api.PageResult;
import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.modules.geo.FlagpediaUrls;
import com.freetravel.modules.geo.domain.DataSource;
import com.freetravel.modules.geo.domain.DestinationEntity;
import com.freetravel.modules.geo.domain.DestinationLevel;
import com.freetravel.modules.geo.domain.GeoCscCityEntity;
import com.freetravel.modules.geo.domain.GeoCscCountryEntity;
import com.freetravel.modules.geo.domain.PopulationTier;
import com.freetravel.modules.geo.dto.DestinationDTO;
import com.freetravel.modules.geo.dto.DestinationProfileDTO;
import com.freetravel.modules.geo.port.GeoQueryPort;
import com.freetravel.modules.geo.repository.DestinationRepository;
import com.freetravel.modules.geo.repository.GeoCscCityRepository;
import com.freetravel.modules.geo.repository.GeoCscCountryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class GeoQueryService implements GeoQueryPort {

    private static final int SEARCH_LIMIT = 20;
    private static final int RECOMMENDED_REGION_CITY_LIMIT = 15;
    private static final List<String> BROWSABLE_PLACE_TYPES = List.of(
            "city", "town", "municipality", "capital", "locality", "village", "hamlet");

    private final DestinationRepository destinationRepository;
    private final GeoCscCityRepository geoCscCityRepository;
    private final GeoCscCountryRepository geoCscCountryRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<DestinationDTO> hot() {
        return destinationRepository.findByHotTrueOrderByHotRankAsc().stream().map(this::toDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DestinationDTO> search(String keyword, String level, String continent) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        DestinationLevel levelEnum = parseLevel(level);
        String continentFilter = blankToNull(continent);
        Pageable pageable = PageRequest.of(0, SEARCH_LIMIT);
        return destinationRepository.searchFiltered(keyword.trim(), levelEnum, continentFilter, pageable)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional
    public Optional<DestinationDTO> findById(String destinationId) {
        Optional<DestinationEntity> local = destinationRepository.findById(destinationId);
        if (local.isPresent()) {
            return Optional.of(toDto(local.get()));
        }
        return materializeCityFromReference(destinationId).map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DestinationDTO> children(String parentId) {
        DestinationEntity parent = destinationRepository.findById(parentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "目的地不存在"));
        if (parent.getLevel() == DestinationLevel.COUNTRY) {
            return destinationRepository.findByParentIdAndLevel(parentId, DestinationLevel.REGION,
                    PageRequest.of(0, 500, Sort.by("nameCn").ascending()))
                    .getContent().stream().map(this::toDto).toList();
        }
        if (parent.getLevel() == DestinationLevel.REGION) {
            PageResult<DestinationDTO> page = childrenPaged(parentId, 0, 100, "all");
            return page.getItems();
        }
        return destinationRepository.findByParentId(parentId).stream().map(this::toDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<DestinationDTO> childrenPaged(String parentId, int page, int size, String scope) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        boolean recommended = "recommended".equalsIgnoreCase(blankToNull(scope));

        DestinationEntity parent = destinationRepository.findById(parentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "目的地不存在"));

        if (parent.getLevel() == DestinationLevel.COUNTRY) {
            if (recommended) {
                Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by("nameCn").ascending());
                Page<DestinationEntity> result = destinationRepository.findFeaturedCitiesByCountry(parentId, pageable);
                return PageResult.of(result.getContent().stream().map(this::toDto).toList(),
                        safePage, safeSize, result.getTotalElements());
            }
            Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by("nameCn").ascending());
            Page<DestinationEntity> result = destinationRepository.findByParentIdAndLevel(
                    parentId, DestinationLevel.REGION, pageable);
            if (result.getTotalElements() == 0) {
                return citiesFromCountryReference(parent, safePage, safeSize);
            }
            return PageResult.of(result.getContent().stream().map(this::toDto).toList(),
                    safePage, safeSize, result.getTotalElements());
        }

        if (parent.getLevel() == DestinationLevel.REGION) {
            int effectiveSize = recommended ? Math.min(safeSize, RECOMMENDED_REGION_CITY_LIMIT) : safeSize;
            return citiesFromReference(parent, safePage, effectiveSize);
        }

        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by("nameCn").ascending());
        Page<DestinationEntity> result = destinationRepository.findByParentId(parentId, pageable);
        return PageResult.of(result.getContent().stream().map(this::toDto).toList(),
                safePage, safeSize, result.getTotalElements());
    }

    private PageResult<DestinationDTO> citiesFromCountryReference(DestinationEntity country, int page, int size) {
        String iso2 = resolveCountryIso2(country.getId());
        if (iso2 == null) {
            return PageResult.of(List.of(), page, size, 0);
        }
        Pageable pageable = PageRequest.of(page, size);
        Page<GeoCscCityEntity> cscPage = geoCscCityRepository.findBrowsableByCountry(
                iso2, BROWSABLE_PLACE_TYPES, pageable);
        List<DestinationDTO> items = cscPage.getContent().stream()
                .map(c -> toCityDtoFromReference(c, null, country.getId(), country.getContinent()))
                .toList();
        return PageResult.of(items, page, size, cscPage.getTotalElements());
    }

    private PageResult<DestinationDTO> citiesFromReference(DestinationEntity region, int page, int size) {
        Integer stateCscId = parseExternalId(region.getExternalId());
        if (stateCscId == null) {
            Pageable pageable = PageRequest.of(page, size, Sort.by("nameCn").ascending());
            Page<DestinationEntity> fallback = destinationRepository.findByParentIdAndLevel(
                    region.getId(), DestinationLevel.CITY, pageable);
            return PageResult.of(fallback.getContent().stream().map(this::toDto).toList(),
                    page, size, fallback.getTotalElements());
        }

        Pageable pageable = PageRequest.of(page, size);
        Page<GeoCscCityEntity> cscPage = geoCscCityRepository.findBrowsableByState(
                stateCscId, BROWSABLE_PLACE_TYPES, pageable);
        String countryIso3 = region.getParentId();
        List<DestinationDTO> items = cscPage.getContent().stream()
                .map(c -> toCityDtoFromReference(c, region, countryIso3, region.getContinent()))
                .toList();
        return PageResult.of(items, page, size, cscPage.getTotalElements());
    }

    private DestinationDTO toCityDtoFromReference(
            GeoCscCityEntity city, DestinationEntity region, String countryIso3, String continent) {
        String extId = String.valueOf(city.getCscId());
        Optional<DestinationEntity> existing = destinationRepository.findByExternalSourceAndExternalId("CSC", extId);
        if (existing.isPresent()) {
            return toDto(existing.get());
        }
        String destId = buildCityDestId(countryIso3, city.getCscId());
        DestinationDTO dto = new DestinationDTO();
        dto.setDestinationId(destId);
        dto.setNameCn(city.getNameEn());
        dto.setNameEn(city.getNameEn());
        dto.setContinent(continent);
        if (region != null) {
            dto.setParentId(region.getId());
            dto.setParentPath(buildParentPath(region));
        } else {
            dto.setParentId(countryIso3);
            destinationRepository.findById(countryIso3).ifPresent(c -> dto.setParentPath(buildParentPath(c)));
        }
        dto.setLevel(DestinationLevel.CITY.name());
        dto.setPopulationTier(PopulationTier.NORMAL.name());
        dto.setTags(List.of("城市"));
        return dto;
    }

    private String buildCityDestId(String countryIso3, int cscId) {
        String raw = "C" + countryIso3 + "_" + cscId;
        return raw.length() <= 16 ? raw : raw.substring(0, 16);
    }

    private Integer parseExternalId(String externalId) {
        if (externalId == null || externalId.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(externalId.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<DestinationDTO> browse(String continent, String level, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by("nameCn").ascending());
        DestinationLevel levelEnum = parseLevel(level);
        String continentFilter = blankToNull(continent);

        Page<DestinationEntity> result;
        if (continentFilter != null && levelEnum != null) {
            result = destinationRepository.findByContinentAndLevel(continentFilter, levelEnum, pageable);
        } else if (continentFilter != null) {
            result = destinationRepository.findByContinent(continentFilter, pageable);
        } else if (levelEnum != null) {
            result = destinationRepository.findByLevel(levelEnum, pageable);
        } else {
            result = destinationRepository.findByLevel(DestinationLevel.COUNTRY, pageable);
        }
        return PageResult.of(result.getContent().stream().map(this::toDto).toList(), safePage, safeSize, result.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public List<DestinationDTO> continents() {
        return destinationRepository.findByLevelOrderByNameCnAsc(DestinationLevel.CONTINENT)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional
    public Optional<DestinationProfileDTO> profile(String destinationId) {
        Optional<DestinationEntity> local = destinationRepository.findById(destinationId);
        if (local.isPresent()) {
            return Optional.of(toProfileDto(local.get()));
        }
        return materializeCityFromReference(destinationId).map(this::toProfileDto);
    }

    private Optional<DestinationEntity> materializeCityFromReference(String destinationId) {
        Optional<Integer> cscId = parseCityCscId(destinationId);
        if (cscId.isEmpty()) {
            return Optional.empty();
        }
        GeoCscCityEntity city = geoCscCityRepository.findById(cscId.get()).orElse(null);
        if (city == null) {
            return Optional.empty();
        }
        Optional<DestinationEntity> byExternal = destinationRepository.findByExternalSourceAndExternalId(
                "CSC", String.valueOf(city.getCscId()));
        if (byExternal.isPresent()) {
            return byExternal;
        }

        String countryIso3 = resolveCountryIso3(city.getCountryIso2());
        if (countryIso3 == null) {
            return Optional.empty();
        }
        DestinationEntity country = destinationRepository.findById(countryIso3).orElse(null);
        String continent = country != null ? country.getContinent() : "ASIA";

        String parentId = countryIso3;
        if (city.getStateCscId() != null) {
            Optional<DestinationEntity> region = destinationRepository.findByExternalSourceAndExternalId(
                    "CSC", String.valueOf(city.getStateCscId()));
            if (region.isPresent()) {
                parentId = region.get().getId();
            }
        }

        String destId = buildCityDestId(countryIso3, city.getCscId());
        DestinationEntity entity = new DestinationEntity();
        entity.setId(destId);
        entity.setNameCn(city.getNameEn());
        entity.setNameEn(city.getNameEn());
        entity.setContinent(continent);
        entity.setParentId(parentId);
        entity.setLevel(DestinationLevel.CITY);
        entity.setPopulationTier(PopulationTier.NORMAL);
        entity.setDataSource(DataSource.CSC);
        entity.setExternalSource("CSC");
        entity.setExternalId(String.valueOf(city.getCscId()));
        entity.setLatitude(city.getLatitude());
        entity.setLongitude(city.getLongitude());
        entity.setTimezone(city.getTimezone());
        entity.setTagsJson("[\"城市\"]");
        entity.setHot(false);
        entity.setFeatured(false);
        entity.setSearchText(city.getNameEn() + " " + city.getNameEn() + " " + destId);
        return Optional.of(destinationRepository.save(entity));
    }

    private Optional<Integer> parseCityCscId(String destinationId) {
        if (destinationId == null || destinationId.length() < 6 || destinationId.charAt(0) != 'C') {
            return Optional.empty();
        }
        int underscore = destinationId.indexOf('_');
        if (underscore <= 1 || underscore >= destinationId.length() - 1) {
            return Optional.empty();
        }
        try {
            return Optional.of(Integer.parseInt(destinationId.substring(underscore + 1)));
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    private String resolveCountryIso2(String countryIso3) {
        return geoCscCountryRepository.findByIso3(countryIso3).map(GeoCscCountryEntity::getIso2).orElse(null);
    }

    private String resolveCountryIso3(String countryIso2) {
        if (countryIso2 == null) {
            return null;
        }
        return geoCscCountryRepository.findByIso2(countryIso2)
                .map(GeoCscCountryEntity::getIso3)
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public long countRegionBrowsableCities(String regionId) {
        DestinationEntity region = destinationRepository.findById(regionId).orElse(null);
        if (region == null || region.getLevel() != DestinationLevel.REGION) {
            return 0;
        }
        Integer stateCscId = parseExternalId(region.getExternalId());
        if (stateCscId != null) {
            return geoCscCityRepository.countBrowsableByState(stateCscId, BROWSABLE_PLACE_TYPES);
        }
        return destinationRepository.countByParentIdAndLevel(regionId, DestinationLevel.CITY);
    }

    private DestinationProfileDTO toProfileDto(DestinationEntity e) {
        DestinationProfileDTO dto = new DestinationProfileDTO();
        fillDto(dto, e);
        dto.setIntroMd(resolveIntro(e));
        dto.setTravelTipsMd(e.getTravelTipsMd());

        if (e.getLevel() == DestinationLevel.COUNTRY) {
            long regionCount = destinationRepository.countByParentIdAndLevel(e.getId(), DestinationLevel.REGION);
            if (regionCount == 0) {
                String iso2 = resolveCountryIso2(e.getId());
                dto.setChildCount(iso2 != null
                        ? (int) geoCscCityRepository.countBrowsableByCountry(iso2, BROWSABLE_PLACE_TYPES)
                        : 0);
            } else {
                dto.setChildCount((int) regionCount);
            }
            boolean hotCountry = e.getPopulationTier() == PopulationTier.HOT;
            dto.setShowChildTabs(hotCountry);
            if (hotCountry) {
                dto.setRecommendedChildCount((int) destinationRepository.countFeaturedCitiesByCountry(e.getId()));
            }
        } else if (e.getLevel() == DestinationLevel.REGION) {
            dto.setChildCount((int) countRegionBrowsableCities(e.getId()));
        } else {
            dto.setChildCount((int) destinationRepository.countByParentId(e.getId()));
        }

        if (e.getPopulationTier() == PopulationTier.NICHE && e.getLevel() == DestinationLevel.COUNTRY) {
            dto.setRelatedHotCities(findRelatedHotCities(e.getContinent(), e.getId()));
        }
        return dto;
    }

    private String resolveIntro(DestinationEntity e) {
        if (e.getIntroMd() != null && !e.getIntroMd().isBlank()) {
            return e.getIntroMd();
        }
        if (e.getLevel() == null) {
            return null;
        }
        return switch (e.getLevel()) {
            case CONTINENT -> e.getNameCn() + "涵盖多个旅行目的地，可从下方列表进入各国介绍。";
            case COUNTRY -> e.getNameCn() + "（" + e.getNameEn() + "）—— 签证信息见下方，城市与地区介绍持续补充中。";
            case REGION -> e.getNameCn() + "（" + e.getNameEn() + "）—— 一级行政区，可从下方进入各城市。";
            case CITY -> e.getNameCn() + "（" + e.getNameEn() + "）—— 详细攻略持续补充，可先查看热门景点并规划行程。";
        };
    }

    private List<DestinationDTO> findRelatedHotCities(String continent, String excludeCountryId) {
        return destinationRepository.findByContinentAndHotTrueOrderByHotRankAsc(continent).stream()
                .filter(d -> d.getLevel() == DestinationLevel.CITY || d.getLevel() == DestinationLevel.COUNTRY)
                .filter(d -> !d.getId().equals(excludeCountryId))
                .limit(6)
                .map(this::toDto)
                .toList();
    }

    private DestinationDTO toDto(DestinationEntity e) {
        DestinationDTO dto = new DestinationDTO();
        fillDto(dto, e);
        return dto;
    }

    private void fillDto(DestinationDTO dto, DestinationEntity e) {
        dto.setDestinationId(e.getId());
        dto.setNameCn(e.getNameCn());
        dto.setNameEn(e.getNameEn());
        dto.setNameNative(e.getNameNative());
        dto.setContinent(e.getContinent());
        dto.setParentId(e.getParentId());
        dto.setCoverImageUrl(resolveCoverImageUrl(e));
        dto.setTags(parseTags(e.getTagsJson()));
        dto.setLevel(e.getLevel() != null ? e.getLevel().name() : null);
        dto.setIsoCode(e.getIsoCode());
        dto.setPopulationTier(e.getPopulationTier() != null ? e.getPopulationTier().name() : null);
        dto.setParentPath(buildParentPath(e));
    }

    private String resolveCoverImageUrl(DestinationEntity e) {
        if (e.getLevel() == DestinationLevel.COUNTRY) {
            String iso2 = resolveCountryIso2(e.getId());
            if (iso2 == null || iso2.isBlank()) {
                iso2 = FlagpediaUrls.toIso2(e.getIsoCode() != null ? e.getIsoCode() : e.getId());
            }
            String flag = FlagpediaUrls.pngUrl(iso2);
            if (flag != null) {
                return flag;
            }
        }
        return e.getCoverImageUrl();
    }

    private List<DestinationDTO.ParentPathItem> buildParentPath(DestinationEntity e) {
        List<DestinationDTO.ParentPathItem> path = new ArrayList<>();
        Map<String, DestinationEntity> cache = new HashMap<>();
        String currentParentId = e.getParentId();
        int guard = 0;
        while (currentParentId != null && guard++ < 8) {
            DestinationEntity parent = cache.computeIfAbsent(currentParentId, id ->
                    destinationRepository.findById(id).orElse(null));
            if (parent == null) {
                break;
            }
            DestinationDTO.ParentPathItem item = new DestinationDTO.ParentPathItem();
            item.setDestinationId(parent.getId());
            item.setNameCn(parent.getNameCn());
            item.setLevel(parent.getLevel() != null ? parent.getLevel().name() : null);
            path.add(0, item);
            currentParentId = parent.getParentId();
        }
        return path;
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

    private DestinationLevel parseLevel(String level) {
        if (level == null || level.isBlank()) {
            return null;
        }
        try {
            return DestinationLevel.valueOf(level.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
