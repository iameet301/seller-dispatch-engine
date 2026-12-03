package com.meet.dispatch.dto;

import com.meet.dispatch.entity.StockLedger;
import java.time.LocalDateTime;

public record StockLedgerResponse(
        Long id,
        Long skuId,
        String skuCode,
        String productName,
        Long uploadBatchId,
        StockLedger.MovementType movementType,
        Integer quantityChange,
        Integer balanceAfter,
        String referenceOrderId,
        String notes,
        LocalDateTime createdAt
) {
    public static StockLedgerResponse from(StockLedger entry) {
        return new StockLedgerResponse(
                entry.getId(),
                entry.getSku().getId(),
                entry.getSku().getSkuCode(),
                entry.getSku().getProductName(),
                entry.getUploadBatch() != null ? entry.getUploadBatch().getId() : null,
                entry.getMovementType(),
                entry.getQuantityChange(),
                entry.getBalanceAfter(),
                entry.getReferenceOrderId(),
                entry.getNotes(),
                entry.getCreatedAt()
        );
    }
}