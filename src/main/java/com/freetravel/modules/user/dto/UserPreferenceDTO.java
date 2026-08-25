package com.freetravel.modules.user.dto;

import lombok.Data;

@Data
public class UserPreferenceDTO {
    private String passportCountry;
    private String preferenceJson;
}
