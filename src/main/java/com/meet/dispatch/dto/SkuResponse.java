package com.meet.dispatch.dto;

import com.meet.dispatch.entity.Sku;
import java.time.LocalDateTime;

public record SkuResponse(
        Long id,
        String skuCode,
        String productName,
        Integer currentStock,
        Integer lowStockThreshold,
        boolean lowStock,
        Boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static SkuResponse from(Sku sku) {
        boolean isLowStock = sku.getCurrentStock() <= sku.getLowStockThreshold();
        return new SkuResponse(
                sku.getId(),
                sku.getSkuCode(),
                sku.getProductName(),
                sku.getCurrentStock(),
                sku.getLowStockThreshold(),
                isLowStock,
                sku.getActive(),
                sku.getCreatedAt(),
                sku.getUpdatedAt()
        );
    }
}