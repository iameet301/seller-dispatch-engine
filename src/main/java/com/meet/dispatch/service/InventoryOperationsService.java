package com.meet.dispatch.service;

import com.meet.dispatch.dto.BatchPickListResponse;
import com.meet.dispatch.dto.MarketplaceStats;
import com.meet.dispatch.dto.PickListItem;
import com.meet.dispatch.dto.SellerAnalyticsResponse;
import com.meet.dispatch.dto.SkuResponse;
import com.meet.dispatch.dto.StockAdjustmentRequest;
import com.meet.dispatch.dto.StockLedgerResponse;
import com.meet.dispatch.entity.Seller;
import com.meet.dispatch.entity.Sku;
import com.meet.dispatch.entity.StockLedger;
import com.meet.dispatch.entity.UploadBatch;
import com.meet.dispatch.exception.ResourceNotFoundException;
import com.meet.dispatch.repository.SellerRepository;
import com.meet.dispatch.repository.SkuRepository;
import com.meet.dispatch.repository.StockLedgerRepository;
import com.meet.dispatch.repository.UploadBatchRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.meet.dispatch.dto.DailyDispatchStat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
@Service
public class InventoryOperationsService {

    private final SkuRepository skuRepository;
    private final SellerRepository sellerRepository;
    private final UploadBatchRepository uploadBatchRepository;
    private final StockLedgerRepository stockLedgerRepository;

    public InventoryOperationsService(
            SkuRepository skuRepository,
            SellerRepository sellerRepository,
            UploadBatchRepository uploadBatchRepository,
            StockLedgerRepository stockLedgerRepository) {
        this.skuRepository = skuRepository;
        this.sellerRepository = sellerRepository;
        this.uploadBatchRepository = uploadBatchRepository;
        this.stockLedgerRepository = stockLedgerRepository;
    }

    @Transactional(readOnly = true)
    public BatchPickListResponse getBatchPickList(Long sellerId, Long batchId) {
        UploadBatch batch = uploadBatchRepository.findByIdAndSellerId(batchId, sellerId)
                .orElseThrow(() -> new ResourceNotFoundException("Upload batch not found with id: " + batchId));

        List<StockLedger> dispatchEntries = stockLedgerRepository
                .findBySellerIdAndUploadBatchIdAndMovementType(sellerId, batchId, StockLedger.MovementType.DISPATCH);

        Map<Long, PickListAccumulator> grouped = new LinkedHashMap<>();
        int totalUnits = 0;

        for (StockLedger entry : dispatchEntries) {
            Sku sku = entry.getSku();
            int units = Math.abs(entry.getQuantityChange());
            totalUnits += units;

            PickListAccumulator acc = grouped.computeIfAbsent(sku.getId(), id -> new PickListAccumulator(sku));
            acc.totalQuantity += units;
            acc.orderCount += 1;
        }

        List<PickListItem> items = grouped.values().stream()
                .map(acc -> new PickListItem(
                        acc.sku.getId(),
                        acc.sku.getSkuCode(),
                        acc.sku.getProductName(),
                        acc.totalQuantity,
                        acc.orderCount,
                        acc.sku.getCurrentStock(),
                        acc.sku.getCurrentStock() <= acc.sku.getLowStockThreshold()
                ))
                .sorted(Comparator.comparingInt(PickListItem::totalQuantityToPack).reversed())
                .toList();

        return new BatchPickListResponse(
                batch.getId(),
                batch.getFileName(),
                batch.getMarketplace(),
                batch.getStatus(),
                items.size(),
                totalUnits,
                items,
                batch.getUploadedAt()
        );
    }

    @Transactional
    public StockLedgerResponse restockSku(Long sellerId, Long skuId, StockAdjustmentRequest request) {
        String note = (request.notes() != null && !request.notes().isBlank())
                ? request.notes().trim()
                : "Manual restock added";
        return creditStock(sellerId, skuId, request, StockLedger.MovementType.RESTOCK, note);
    }

    @Transactional
    public StockLedgerResponse recordCustomerReturn(Long sellerId, Long skuId, StockAdjustmentRequest request) {
        String note = (request.notes() != null && !request.notes().isBlank())
                ? request.notes().trim()
                : "Customer / RTO return restocked";
        return creditStock(sellerId, skuId, request, StockLedger.MovementType.CUSTOMER_RETURN, note);
    }

    @Transactional(readOnly = true)
    public Page<SkuResponse> getLowStockAlerts(Long sellerId, int page, int size) {
        return skuRepository.findLowStockSkus(sellerId, PageRequest.of(page, size))
                .map(SkuResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<StockLedgerResponse> getStockLedger(Long sellerId, Long skuId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        if (skuId != null) {
            skuRepository.findByIdAndSellerId(skuId, sellerId)
                    .orElseThrow(() -> new ResourceNotFoundException("SKU not found with id: " + skuId));
            return stockLedgerRepository.findBySellerIdAndSkuIdOrderByIdDesc(sellerId, skuId, pageable)
                    .map(StockLedgerResponse::from);
        }
        return stockLedgerRepository.findBySellerIdOrderByIdDesc(sellerId, pageable)
                .map(StockLedgerResponse::from);
    }

    @Transactional(readOnly = true)
    public SellerAnalyticsResponse getSellerAnalytics(Long sellerId) {
        long activeSkus = skuRepository.countBySellerIdAndActiveTrue(sellerId);
        long lowStockSkus = skuRepository.countLowStockSkus(sellerId);
        long totalBatches = uploadBatchRepository.countBySellerId(sellerId);
        long totalOrders = uploadBatchRepository.sumTotalOrdersParsedBySellerId(sellerId);
        long totalUnits = uploadBatchRepository.sumTotalUnitsDeductedBySellerId(sellerId);

        List<MarketplaceStats> breakdown = uploadBatchRepository.getMarketplaceBreakdown(sellerId).stream()
                .map(row -> new MarketplaceStats(
                        (UploadBatch.Marketplace) row[0],
                        ((Number) row[1]).longValue(),
                        ((Number) row[2]).longValue()
                ))
                .toList();

        LocalDate today = LocalDate.now();
        LocalDateTime sevenDaysAgo = today.minusDays(6).atStartOfDay();

        Map<String, long[]> trendByDate = new HashMap<>();
        for (Object[] row : stockLedgerRepository.getDailyDispatchTrend(sellerId, sevenDaysAgo)) {
            String dateKey = String.valueOf(row[0]);
            long units = ((Number) row[1]).longValue();
            long orders = ((Number) row[2]).longValue();
            trendByDate.put(dateKey, new long[]{units, orders});
        }

        List<DailyDispatchStat> dailyTrend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            String dateKey = today.minusDays(i).toString();
            long[] stats = trendByDate.getOrDefault(dateKey, new long[]{0L, 0L});
            dailyTrend.add(new DailyDispatchStat(dateKey, stats[0], stats[1]));
        }

        return new SellerAnalyticsResponse(
                activeSkus,
                lowStockSkus,
                totalBatches,
                totalOrders,
                totalUnits,
                breakdown,
                dailyTrend
        );
    }
    private StockLedgerResponse creditStock(
            Long sellerId,
            Long skuId,
            StockAdjustmentRequest request,
            StockLedger.MovementType movementType,
            String note) {

    		Sku sku = skuRepository.findByIdAndSellerIdAndActiveTrueForUpdate(skuId, sellerId)
    	        .orElseThrow(() -> new ResourceNotFoundException("Active SKU not found with id: " + skuId));

        Seller seller = sellerRepository.findById(sellerId)
                .orElseThrow(() -> new ResourceNotFoundException("Seller not found"));

        int updatedBalance = sku.getCurrentStock() + request.quantity();
        sku.setCurrentStock(updatedBalance);
        skuRepository.save(sku);

        StockLedger entry = new StockLedger();
        entry.setSeller(seller);
        entry.setSku(sku);
        entry.setMovementType(movementType);
        entry.setQuantityChange(request.quantity());
        entry.setBalanceAfter(updatedBalance);
        entry.setReferenceOrderId(
                request.referenceOrderId() != null && !request.referenceOrderId().isBlank()
                        ? request.referenceOrderId().trim()
                        : null
        );
        entry.setNotes(note);

        StockLedger saved = stockLedgerRepository.save(entry);
        return StockLedgerResponse.from(saved);
    }

    private static class PickListAccumulator {
        final Sku sku;
        int totalQuantity = 0;
        int orderCount = 0;

        PickListAccumulator(Sku sku) {
            this.sku = sku;
        }
    }
}