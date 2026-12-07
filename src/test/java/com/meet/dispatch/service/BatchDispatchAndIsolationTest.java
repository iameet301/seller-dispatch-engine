package com.meet.dispatch.service;

import com.meet.dispatch.dto.BatchUploadResponse;
import com.meet.dispatch.entity.Seller;
import com.meet.dispatch.entity.Sku;
import com.meet.dispatch.entity.StockLedger;
import com.meet.dispatch.entity.UploadBatch;
import com.meet.dispatch.exception.DuplicateResourceException;
import com.meet.dispatch.exception.ResourceNotFoundException;
import com.meet.dispatch.parser.LabelParseResult;
import com.meet.dispatch.parser.ParsedOrderLine;
import com.meet.dispatch.parser.PdfLabelExtractionService;
import com.meet.dispatch.repository.SellerRepository;
import com.meet.dispatch.repository.SkuRepository;
import com.meet.dispatch.repository.StockLedgerRepository;
import com.meet.dispatch.repository.UploadBatchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BatchDispatchAndIsolationTest {

    @Mock private UploadBatchRepository uploadBatchRepository;
    @Mock private SellerRepository sellerRepository;
    @Mock private SkuRepository skuRepository;
    @Mock private StockLedgerRepository stockLedgerRepository;
    @Mock private PdfLabelExtractionService pdfLabelExtractionService;

    private BatchDispatchService batchDispatchService;
    private SkuService skuService;

    @BeforeEach
    void setUp() {
        batchDispatchService = new BatchDispatchService(
                uploadBatchRepository,
                sellerRepository,
                skuRepository,
                stockLedgerRepository,
                pdfLabelExtractionService
        );
        skuService = new SkuService(skuRepository, sellerRepository, stockLedgerRepository);
    }

    @Test
    void shouldBlockDuplicatePdfUploadBySha256Hash() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "meesho.pdf", "application/pdf", "same-pdf-bytes".getBytes(StandardCharsets.UTF_8)
        );
        when(uploadBatchRepository.existsBySellerIdAndFileHash(eq(1L), anyString())).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> batchDispatchService.uploadAndProcessBatch(1L, file, null));

        verifyNoInteractions(pdfLabelExtractionService, skuRepository, stockLedgerRepository);
    }

    @Test
    void shouldDeductStockAndWriteDispatchLedgerEntry() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "meesho.pdf", "application/pdf", "valid-pdf-bytes".getBytes(StandardCharsets.UTF_8)
        );

        Seller seller = new Seller();
        seller.setBusinessName("Meet Apparel Store");

        Sku sku = new Sku();
        sku.setSeller(seller);
        sku.setSkuCode("BLUE-BAG-S");
        sku.setProductName("Canvas Tote Bag Blue");
        sku.setCurrentStock(10);
        sku.setLowStockThreshold(8);
        sku.setActive(true);

        LabelParseResult parsed = new LabelParseResult(
                UploadBatch.Marketplace.MEESHO,
                1,
                List.of(new ParsedOrderLine(1, "ORD-101", "BLUE-BAG-S", 3, "Xpressbees")),
                List.of()
        );

        when(uploadBatchRepository.existsBySellerIdAndFileHash(eq(1L), anyString())).thenReturn(false);
        when(sellerRepository.findById(1L)).thenReturn(Optional.of(seller));
        when(pdfLabelExtractionService.extract(any(), any())).thenReturn(parsed);
        when(uploadBatchRepository.save(any(UploadBatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(skuRepository.findBySellerIdAndSkuCodeAndActiveTrueForUpdate(1L, "BLUE-BAG-S")).thenReturn(Optional.of(sku));

        BatchUploadResponse response = batchDispatchService.uploadAndProcessBatch(1L, file, null);

        assertEquals(UploadBatch.BatchStatus.COMPLETED, response.status());
        assertEquals(3, response.totalUnitsDeducted());
        assertEquals(7, sku.getCurrentStock());
        assertEquals(1, response.lowStockAlerts().size());

        ArgumentCaptor<StockLedger> ledgerCaptor = ArgumentCaptor.forClass(StockLedger.class);
        verify(stockLedgerRepository).save(ledgerCaptor.capture());
        assertEquals(StockLedger.MovementType.DISPATCH, ledgerCaptor.getValue().getMovementType());
        assertEquals(-3, ledgerCaptor.getValue().getQuantityChange());
        assertEquals(7, ledgerCaptor.getValue().getBalanceAfter());
    }

    @Test
    void shouldNotDeductBelowZeroOnInsufficientStock() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "flipkart.pdf", "application/pdf", "low-stock-pdf".getBytes(StandardCharsets.UTF_8)
        );

        Seller seller = new Seller();
        Sku sku = new Sku();
        sku.setSeller(seller);
        sku.setSkuCode("BLK-WATCH-01");
        sku.setCurrentStock(1);
        sku.setLowStockThreshold(5);
        sku.setActive(true);

        LabelParseResult parsed = new LabelParseResult(
                UploadBatch.Marketplace.FLIPKART,
                1,
                List.of(new ParsedOrderLine(1, "OD999999999999", "BLK-WATCH-01", 4, "Ekart Logistics")),
                List.of()
        );

        when(uploadBatchRepository.existsBySellerIdAndFileHash(eq(1L), anyString())).thenReturn(false);
        when(sellerRepository.findById(1L)).thenReturn(Optional.of(seller));
        when(pdfLabelExtractionService.extract(any(), any())).thenReturn(parsed);
        when(uploadBatchRepository.save(any(UploadBatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(skuRepository.findBySellerIdAndSkuCodeAndActiveTrueForUpdate(1L, "BLK-WATCH-01")).thenReturn(Optional.of(sku));

        BatchUploadResponse response = batchDispatchService.uploadAndProcessBatch(1L, file, null);

        assertEquals(UploadBatch.BatchStatus.FAILED, response.status());
        assertEquals(0, response.totalUnitsDeducted());
        assertEquals(1, sku.getCurrentStock());
        assertTrue(response.issues().get(0).contains("Insufficient stock"));
        verifyNoInteractions(stockLedgerRepository);
    }

    @Test
    void shouldEnforceSellerIsolationForBatchesAndSkus() {
        Long sellerBId = 2L;
        Long sellerABatchId = 100L;
        Long sellerASkuId = 200L;

        when(uploadBatchRepository.findByIdAndSellerId(sellerABatchId, sellerBId)).thenReturn(Optional.empty());
        when(skuRepository.findByIdAndSellerId(sellerASkuId, sellerBId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> batchDispatchService.getBatch(sellerBId, sellerABatchId));
        assertThrows(ResourceNotFoundException.class,
                () -> skuService.getSku(sellerBId, sellerASkuId));
    }
}