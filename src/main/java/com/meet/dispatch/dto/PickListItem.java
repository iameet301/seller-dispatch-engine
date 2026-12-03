package com.meet.dispatch.dto;

public record PickListItem(
        Long skuId,
        String skuCode,
        String productName,
        int totalQuantityToPack,
        int orderCount,
        int currentStockRemaining,
        boolean lowStock
) {
}