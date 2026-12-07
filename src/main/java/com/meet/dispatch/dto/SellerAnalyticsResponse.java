package com.meet.dispatch.dto;

import java.util.List;

public record SellerAnalyticsResponse(
        long activeSkus,
        long lowStockSkus,
        long totalBatches,
        long totalOrdersParsed,
        long totalUnitsDeducted,
        List<MarketplaceStats> marketplaceBreakdown,
        List<DailyDispatchStat> dailyTrend
) {
}