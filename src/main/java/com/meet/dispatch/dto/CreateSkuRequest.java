package com.meet.dispatch.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateSkuRequest(
        @NotBlank(message = "SKU code is required")
        @Size(max = 100, message = "SKU code must be under 100 characters")
        String skuCode,

        @NotBlank(message = "Product name is required")
        @Size(max = 200, message = "Product name must be under 200 characters")
        String productName,

        @NotNull(message = "Initial stock is required")
        @Min(value = 0, message = "Initial stock cannot be negative")
        Integer initialStock,

        @NotNull(message = "Low stock threshold is required")
        @Min(value = 0, message = "Low stock threshold cannot be negative")
        Integer lowStockThreshold
) {
}