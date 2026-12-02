package com.meet.dispatch.dto;

public record BatchDeductionItem(
        int pageNumber,
        String orderId,
        String skuCode,
        int quantityDeducted,
        int balanceAfter,
        String courier
) {
}