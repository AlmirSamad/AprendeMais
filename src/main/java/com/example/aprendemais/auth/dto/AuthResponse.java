package com.example.aprendemais.auth.dto;

import java.util.Set;

public record AuthResponse(
        Long userId,
        String email,
        String displayName,
        Set<String> roles,
        String token
) {
}