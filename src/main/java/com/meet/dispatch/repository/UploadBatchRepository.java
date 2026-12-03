package com.meet.dispatch.repository;

import com.meet.dispatch.entity.UploadBatch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

import java.util.Optional;

public interface UploadBatchRepository extends JpaRepository<UploadBatch, Long> {

    boolean existsBySellerIdAndFileHash(Long sellerId, String fileHash);

    Optional<UploadBatch> findByIdAndSellerId(Long id, Long sellerId);

    Page<UploadBatch> findBySellerIdOrderByUploadedAtDesc(Long sellerId, Pageable pageable);
    
    long countBySellerId(Long sellerId);

    @Query("SELECT COALESCE(SUM(b.totalOrdersParsed), 0) FROM UploadBatch b WHERE b.seller.id = :sellerId")
    long sumTotalOrdersParsedBySellerId(@Param("sellerId") Long sellerId);

    @Query("SELECT COALESCE(SUM(b.totalUnitsDeducted), 0) FROM UploadBatch b WHERE b.seller.id = :sellerId")
    long sumTotalUnitsDeductedBySellerId(@Param("sellerId") Long sellerId);

    @Query("SELECT b.marketplace, COUNT(b), COALESCE(SUM(b.totalUnitsDeducted), 0) FROM UploadBatch b WHERE b.seller.id = :sellerId GROUP BY b.marketplace")
    List<Object[]> getMarketplaceBreakdown(@Param("sellerId") Long sellerId);
}