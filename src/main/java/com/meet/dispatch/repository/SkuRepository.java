package com.meet.dispatch.repository;

import com.meet.dispatch.entity.Sku;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SkuRepository extends JpaRepository<Sku, Long> {

    Optional<Sku> findByIdAndSellerId(Long id, Long sellerId);

    Optional<Sku> findBySellerIdAndSkuCode(Long sellerId, String skuCode);

    boolean existsBySellerIdAndSkuCode(Long sellerId, String skuCode);

    Page<Sku> findBySellerIdAndActiveTrue(Long sellerId, Pageable pageable);

    @Query("SELECT s FROM Sku s WHERE s.seller.id = :sellerId AND s.active = true AND s.currentStock <= s.lowStockThreshold ORDER BY s.currentStock ASC")
    List<Sku> findLowStockSkus(@Param("sellerId") Long sellerId);
    
    @Query("SELECT s FROM Sku s WHERE s.seller.id = :sellerId AND s.active = true AND s.currentStock <= s.lowStockThreshold ORDER BY s.currentStock ASC")
    Page<Sku> findLowStockSkus(@Param("sellerId") Long sellerId, Pageable pageable);

    long countBySellerIdAndActiveTrue(Long sellerId);

    @Query("SELECT COUNT(s) FROM Sku s WHERE s.seller.id = :sellerId AND s.active = true AND s.currentStock <= s.lowStockThreshold")
    long countLowStockSkus(@Param("sellerId") Long sellerId);
}