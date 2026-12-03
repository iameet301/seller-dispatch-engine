package com.meet.dispatch.dto;

import com.meet.dispatch.entity.UploadBatch;

public record MarketplaceStats(
        UploadBatch.Marketplace marketplace,
        long batchCount,
        long totalUnitsDeducted
) {
}