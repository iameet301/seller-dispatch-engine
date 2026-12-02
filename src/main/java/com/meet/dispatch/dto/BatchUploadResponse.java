package com.meet.dispatch.dto;

import com.meet.dispatch.entity.UploadBatch;
import java.time.LocalDateTime;
import java.util.List;

public record BatchUploadResponse(
        Long batchId,
        String fileName,
        UploadBatch.Marketplace marketplace,
        UploadBatch.BatchStatus status,
        int totalPages,
        int totalOrdersParsed,
        int totalUnitsDeducted,
        List<BatchDeductionItem> deductions,
        List<String> lowStockAlerts,
        List<String> issues,
        LocalDateTime uploadedAt
) {
}