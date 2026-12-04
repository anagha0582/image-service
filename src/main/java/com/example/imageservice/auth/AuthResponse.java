package com.example.imageservice.auth;

public record AuthResponse(
        String username,
        String token
) {
}