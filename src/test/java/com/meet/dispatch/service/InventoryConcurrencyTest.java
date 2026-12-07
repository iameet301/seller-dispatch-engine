package com.meet.dispatch.service;

import com.meet.dispatch.dto.StockAdjustmentRequest;
import com.meet.dispatch.entity.Seller;
import com.meet.dispatch.entity.Sku;
import com.meet.dispatch.repository.SellerRepository;
import com.meet.dispatch.repository.SkuRepository;
import com.meet.dispatch.repository.StockLedgerRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("local")
class InventoryConcurrencyTest {

    @Autowired
    private InventoryOperationsService inventoryOperationsService;

    @Autowired
    private SellerRepository sellerRepository;

    @Autowired
    private SkuRepository skuRepository;

    @Autowired
    private StockLedgerRepository stockLedgerRepository;

    private Long createdSellerId;

    @AfterEach
    void cleanUp() {
        if (createdSellerId != null) {
            stockLedgerRepository.deleteAll(
                    stockLedgerRepository.findAll().stream()
                            .filter(l -> l.getSeller() != null && createdSellerId.equals(l.getSeller().getId()))
                            .toList()
            );
            skuRepository.deleteAll(
                    skuRepository.findAll().stream()
                            .filter(s -> s.getSeller() != null && createdSellerId.equals(s.getSeller().getId()))
                            .toList()
            );
            sellerRepository.deleteById(createdSellerId);
            createdSellerId = null;
        }
    }

    @Test
    void concurrentRestocks_shouldNotLoseAnyUpdates() throws Exception {
        Seller seller = new Seller();
        seller.setBusinessName("Concurrency Test Store");
        seller.setEmail("concurrency-" + UUID.randomUUID() + "@test.com");
        seller.setPasswordHash("hashed-password");
        seller = sellerRepository.save(seller);
        createdSellerId = seller.getId();

        Sku sku = new Sku();
        sku.setSeller(seller);
        sku.setSkuCode("LOCK-TEST-01");
        sku.setProductName("Concurrency Stress SKU");
        sku.setCurrentStock(10);
        sku.setLowStockThreshold(5);
        sku.setActive(true);
        sku = skuRepository.save(sku);

        final Long sellerId = seller.getId();
        final Long skuId = sku.getId();

        int threadCount = 10;
        int unitsPerThread = 3;

        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startGun = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            final int workerId = i + 1;
            futures.add(pool.submit(() -> {
                readyLatch.countDown();
                try {
                    startGun.await();
                    StockAdjustmentRequest req = new StockAdjustmentRequest(
                            unitsPerThread,
                            null,
                            "Concurrent worker #" + workerId
                    );
                    inventoryOperationsService.restockSku(sellerId, skuId, req);
                    successCount.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
        }

        readyLatch.await();
        startGun.countDown();

        for (Future<?> f : futures) {
            f.get();
        }
        pool.shutdown();

        Sku reloaded = skuRepository.findById(skuId).orElseThrow();
        assertEquals(threadCount, successCount.get(), "All 10 concurrent restock calls must succeed");
        assertEquals(10 + (threadCount * unitsPerThread), reloaded.getCurrentStock(),
                "Final stock must equal 10 + 30 = 40 with zero lost updates");
    }
}