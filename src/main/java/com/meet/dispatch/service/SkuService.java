package com.meet.dispatch.service;

import com.meet.dispatch.dto.CreateSkuRequest;
import com.meet.dispatch.dto.SkuResponse;
import com.meet.dispatch.dto.UpdateSkuRequest;
import com.meet.dispatch.entity.Seller;
import com.meet.dispatch.entity.Sku;
import com.meet.dispatch.entity.StockLedger;
import com.meet.dispatch.exception.DuplicateResourceException;
import com.meet.dispatch.exception.ResourceNotFoundException;
import com.meet.dispatch.repository.SellerRepository;
import com.meet.dispatch.repository.SkuRepository;
import com.meet.dispatch.repository.StockLedgerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SkuService {

    private final SkuRepository skuRepository;
    private final SellerRepository sellerRepository;
    private final StockLedgerRepository stockLedgerRepository;

    public SkuService(
            SkuRepository skuRepository,
            SellerRepository sellerRepository,
            StockLedgerRepository stockLedgerRepository) {
        this.skuRepository = skuRepository;
        this.sellerRepository = sellerRepository;
        this.stockLedgerRepository = stockLedgerRepository;
    }

    @Transactional
    public SkuResponse createSku(Long sellerId, CreateSkuRequest request) {
        String normalizedCode = request.skuCode().trim().toUpperCase();

        if (skuRepository.existsBySellerIdAndSkuCode(sellerId, normalizedCode)) {
            throw new DuplicateResourceException("SKU already exists with code: " + normalizedCode);
        }

        Seller seller = sellerRepository.findById(sellerId)
                .orElseThrow(() -> new ResourceNotFoundException("Seller not found"));

        Sku sku = new Sku();
        sku.setSeller(seller);
        sku.setSkuCode(normalizedCode);
        sku.setProductName(request.productName().trim());
        sku.setCurrentStock(request.initialStock());
        sku.setLowStockThreshold(request.lowStockThreshold());
        sku.setActive(true);

        Sku savedSku = skuRepository.save(sku);

        if (request.initialStock() > 0) {
            StockLedger openingEntry = new StockLedger();
            openingEntry.setSeller(seller);
            openingEntry.setSku(savedSku);
            openingEntry.setMovementType(StockLedger.MovementType.RESTOCK);
            openingEntry.setQuantityChange(request.initialStock());
            openingEntry.setBalanceAfter(savedSku.getCurrentStock());
            openingEntry.setNotes("Initial opening stock on SKU creation");
            stockLedgerRepository.save(openingEntry);
        }

        return SkuResponse.from(savedSku);
    }

    @Transactional(readOnly = true)
    public Page<SkuResponse> listActiveSkus(Long sellerId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return skuRepository.findBySellerIdAndActiveTrue(sellerId, pageable)
                .map(SkuResponse::from);
    }

    @Transactional(readOnly = true)
    public SkuResponse getSku(Long sellerId, Long skuId) {
        Sku sku = findOwnedActiveSku(sellerId, skuId);
        return SkuResponse.from(sku);
    }

    @Transactional
    public SkuResponse updateSku(Long sellerId, Long skuId, UpdateSkuRequest request) {
        Sku sku = findOwnedActiveSku(sellerId, skuId);
        sku.setProductName(request.productName().trim());
        sku.setLowStockThreshold(request.lowStockThreshold());

        Sku updatedSku = skuRepository.save(sku);
        return SkuResponse.from(updatedSku);
    }

    @Transactional
    public void deactivateSku(Long sellerId, Long skuId) {
        Sku sku = findOwnedActiveSku(sellerId, skuId);
        sku.setActive(false);
        skuRepository.save(sku);
    }

    private Sku findOwnedActiveSku(Long sellerId, Long skuId) {
        Sku sku = skuRepository.findByIdAndSellerId(skuId, sellerId)
                .orElseThrow(() -> new ResourceNotFoundException("SKU not found with id: " + skuId));

        if (!Boolean.TRUE.equals(sku.getActive())) {
            throw new ResourceNotFoundException("SKU not found with id: " + skuId);
        }
        return sku;
    }
}