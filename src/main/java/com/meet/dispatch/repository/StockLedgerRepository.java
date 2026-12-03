package com.meet.dispatch.repository;

import com.meet.dispatch.entity.StockLedger;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;


import java.util.List;

public interface StockLedgerRepository extends JpaRepository<StockLedger, Long> {

    Page<StockLedger> findBySellerIdOrderByCreatedAtDesc(Long sellerId, Pageable pageable);

    Page<StockLedger> findBySellerIdAndSkuIdOrderByCreatedAtDesc(Long sellerId, Long skuId, Pageable pageable);

    List<StockLedger> findByUploadBatchIdAndSellerId(Long uploadBatchId, Long sellerId);
    
    List<StockLedger> findBySellerIdAndUploadBatchIdAndMovementType(
            Long sellerId,
            Long uploadBatchId,
            StockLedger.MovementType movementType);

    Page<StockLedger> findBySellerIdOrderByIdDesc(Long sellerId, Pageable pageable);

    Page<StockLedger> findBySellerIdAndSkuIdOrderByIdDesc(Long sellerId, Long skuId, Pageable pageable);
}