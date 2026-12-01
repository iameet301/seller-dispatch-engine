package com.meet.dispatch.dto;

public record AuthResponse(
        String token,
        String tokenType,
        Long sellerId,
        String businessName,
        String email
) {
}