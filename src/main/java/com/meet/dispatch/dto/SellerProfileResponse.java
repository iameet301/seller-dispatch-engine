package com.meet.dispatch.dto;

public record SellerProfileResponse(
        Long sellerId,
        String businessName,
        String email
) {
}