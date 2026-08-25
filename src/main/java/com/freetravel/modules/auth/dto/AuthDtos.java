package com.freetravel.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

public final class AuthDtos {

    private AuthDtos() {
    }

    @Data
    public static class RegisterRequest {
        @NotBlank
        @Size(min = 3, max = 64)
        private String username;
        @NotBlank
        @Size(min = 6, max = 64)
        private String password;
        private String email;
    }

    @Data
    public static class LoginRequest {
        @NotBlank
        private String username;
        @NotBlank
        private String password;
    }

    @Data
    public static class TokenResponse {
        private String token;
        private Long userId;
        private String username;

        public static TokenResponse of(String token, Long userId, String username) {
            TokenResponse r = new TokenResponse();
            r.token = token;
            r.userId = userId;
            r.username = username;
            return r;
        }
    }
}
