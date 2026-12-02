package com.meet.dispatch.dto;

import com.meet.dispatch.entity.UploadBatch;
import java.time.LocalDateTime;

public record BatchSummaryResponse(
        Long batchId,
        String fileName,
        UploadBatch.Marketplace marketplace,
        UploadBatch.BatchStatus status,
        Integer totalPages,
        Integer totalOrdersParsed,
        Integer totalUnitsDeducted,
        String errorSummary,
        LocalDateTime uploadedAt
) {
    public static BatchSummaryResponse from(UploadBatch batch) {
        return new BatchSummaryResponse(
                batch.getId(),
                batch.getFileName(),
                batch.getMarketplace(),
                batch.getStatus(),
                batch.getTotalPages(),
                batch.getTotalOrdersParsed(),
                batch.getTotalUnitsDeducted(),
                batch.getErrorSummary(),
                batch.getUploadedAt()
        );
    }
}