package com.tomato.auth;

import com.tomato.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

public class AuthDtos {

    @Data
    public static class RegisterRequest {
        @Email @NotBlank
        private String email;

        @NotBlank
        private String password;

        @NotBlank
        private String name;

        @NotNull
        private Role role;

        private Double lat;
        private Double lng;
        private Integer capacity;
    }

    @Data
    public static class LoginRequest {
        @Email @NotBlank
        private String email;

        @NotBlank
        private String password;
    }

    public record AuthResponse(String token, UUID userId, UUID actorId, Role role) {}
}
