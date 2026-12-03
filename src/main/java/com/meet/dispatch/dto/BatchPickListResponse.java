package com.meet.dispatch.dto;

import com.meet.dispatch.entity.UploadBatch;
import java.time.LocalDateTime;
import java.util.List;

public record BatchPickListResponse(
        Long batchId,
        String fileName,
        UploadBatch.Marketplace marketplace,
        UploadBatch.BatchStatus status,
        int totalUniqueSkus,
        int totalUnitsToPack,
        List<PickListItem> items,
        LocalDateTime uploadedAt
) {
}