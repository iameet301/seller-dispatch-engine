package com.meet.dispatch.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StockAdjustmentRequest(
        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        Integer quantity,

        @Size(max = 100, message = "Reference order ID must be under 100 characters")
        String referenceOrderId,

        @Size(max = 255, message = "Notes must be under 255 characters")
        String notes
) {
}