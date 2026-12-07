package com.meet.dispatch.repository;

import com.meet.dispatch.entity.StockLedger;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;


import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
public interface StockLedgerRepository extends JpaRepository<StockLedger, Long> {

	@Query(value = """
	        SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS dispatch_date,
	               COALESCE(SUM(ABS(quantity_change)), 0) AS total_units,
	               COUNT(*) AS total_orders
	        FROM stock_ledger
	        WHERE seller_id = :sellerId
	          AND movement_type = 'DISPATCH'
	          AND created_at >= :since
	        GROUP BY DATE_FORMAT(created_at, '%Y-%m-%d')
	        ORDER BY dispatch_date ASC
	        """, nativeQuery = true)
	List<Object[]> getDailyDispatchTrend(
	        @Param("sellerId") Long sellerId,
	        @Param("since") LocalDateTime since
	);
	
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