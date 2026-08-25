package com.freetravel.modules.user.service;

import com.freetravel.modules.user.domain.UserPreferenceEntity;
import com.freetravel.modules.user.dto.UserPreferenceDTO;
import com.freetravel.modules.user.repository.UserPreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserPreferenceService {

    private final UserPreferenceRepository repository;

    @Transactional(readOnly = true)
    public UserPreferenceDTO get(Long userId) {
        return repository.findByUserId(userId)
                .map(this::toDto)
                .orElseGet(UserPreferenceDTO::new);
    }

    @Transactional
    public UserPreferenceDTO put(Long userId, UserPreferenceDTO dto) {
        UserPreferenceEntity entity = repository.findByUserId(userId).orElseGet(UserPreferenceEntity::new);
        entity.setUserId(userId);
        entity.setPassportCountry(dto.getPassportCountry());
        entity.setPreferenceJson(dto.getPreferenceJson());
        repository.save(entity);
        return toDto(entity);
    }

    private UserPreferenceDTO toDto(UserPreferenceEntity e) {
        UserPreferenceDTO dto = new UserPreferenceDTO();
        dto.setPassportCountry(e.getPassportCountry());
        dto.setPreferenceJson(e.getPreferenceJson());
        return dto;
    }
}
