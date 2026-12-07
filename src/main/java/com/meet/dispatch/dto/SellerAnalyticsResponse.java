package com.meet.dispatch.dto;

import java.util.List;

public record SellerAnalyticsResponse(
        long activeSkuCount,
        long lowStockSkuCount,
        long totalBatchesUploaded,
        long totalOrdersParsed,
        long totalUnitsDeducted,
        List<MarketplaceStats> marketplaceBreakdown,
        List<DailyDispatchStat> dailyTrend
) {
}