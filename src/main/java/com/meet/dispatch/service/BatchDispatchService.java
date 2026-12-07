package com.meet.dispatch.service;

import com.meet.dispatch.dto.BatchDeductionItem;
import com.meet.dispatch.dto.BatchSummaryResponse;
import com.meet.dispatch.dto.BatchUploadResponse;
import com.meet.dispatch.entity.Seller;
import com.meet.dispatch.entity.Sku;
import com.meet.dispatch.entity.StockLedger;
import com.meet.dispatch.entity.UploadBatch;
import com.meet.dispatch.exception.BadRequestException;
import com.meet.dispatch.exception.DuplicateResourceException;
import com.meet.dispatch.exception.ResourceNotFoundException;
import com.meet.dispatch.parser.LabelParseResult;
import com.meet.dispatch.parser.ParsedOrderLine;
import com.meet.dispatch.parser.PdfLabelExtractionService;
import com.meet.dispatch.repository.SellerRepository;
import com.meet.dispatch.repository.SkuRepository;
import com.meet.dispatch.repository.StockLedgerRepository;
import com.meet.dispatch.repository.UploadBatchRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class BatchDispatchService {

    private final UploadBatchRepository uploadBatchRepository;
    private final SellerRepository sellerRepository;
    private final SkuRepository skuRepository;
    private final StockLedgerRepository stockLedgerRepository;
    private final PdfLabelExtractionService pdfLabelExtractionService;

    public BatchDispatchService(
            UploadBatchRepository uploadBatchRepository,
            SellerRepository sellerRepository,
            SkuRepository skuRepository,
            StockLedgerRepository stockLedgerRepository,
            PdfLabelExtractionService pdfLabelExtractionService) {
        this.uploadBatchRepository = uploadBatchRepository;
        this.sellerRepository = sellerRepository;
        this.skuRepository = skuRepository;
        this.stockLedgerRepository = stockLedgerRepository;
        this.pdfLabelExtractionService = pdfLabelExtractionService;
    }

    @Transactional
    public BatchUploadResponse uploadAndProcessBatch(
            Long sellerId,
            MultipartFile file,
            UploadBatch.Marketplace requestedMarketplace) {

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please upload a non-empty PDF file");
        }

        String fileName = sanitizeFileName(file.getOriginalFilename());
        if (!fileName.toLowerCase().endsWith(".pdf")) {
            throw new BadRequestException("Only .pdf shipping label files are supported");
        }

        byte[] pdfBytes = readBytes(file);
        String fileHash = computeSha256(pdfBytes);

        if (uploadBatchRepository.existsBySellerIdAndFileHash(sellerId, fileHash)) {
            throw new DuplicateResourceException("This label PDF has already been uploaded and processed");
        }

        Seller seller = sellerRepository.findById(sellerId)
                .orElseThrow(() -> new ResourceNotFoundException("Seller not found"));

        LabelParseResult parseResult = pdfLabelExtractionService.extract(pdfBytes, requestedMarketplace);

        UploadBatch batch = new UploadBatch();
        batch.setSeller(seller);
        batch.setFileName(fileName);
        batch.setFileHash(fileHash);
        batch.setPdfData(pdfBytes);
        batch.setMarketplace(parseResult.marketplace());
        batch.setStatus(UploadBatch.BatchStatus.PROCESSING);
        batch.setTotalPages(parseResult.totalPages());
        batch.setTotalOrdersParsed(parseResult.orders().size());
        batch = uploadBatchRepository.save(batch);

        List<String> issues = new ArrayList<>(parseResult.pageErrors());
        List<BatchDeductionItem> deductions = new ArrayList<>();
        Set<String> lowStockAlertSet = new LinkedHashSet<>();
        Map<String, Optional<Sku>> skuCache = new HashMap<>();

        // Acquire PESSIMISTIC_WRITE locks in deterministic alphabetical order to prevent deadlocks
        List<String> sortedUniqueSkuCodes = parseResult.orders().stream()
                .map(ParsedOrderLine::skuCode)
                .filter(code -> code != null && !code.isBlank())
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();

        for (String code : sortedUniqueSkuCodes) {
            skuCache.put(code, skuRepository.findBySellerIdAndSkuCodeAndActiveTrueForUpdate(sellerId, code));
        }

        int totalUnitsDeducted = 0;

        for (ParsedOrderLine line : parseResult.orders()) {
            Optional<Sku> skuOpt = skuCache.getOrDefault(line.skuCode(), Optional.empty());

            if (skuOpt.isEmpty() || !Boolean.TRUE.equals(skuOpt.get().getActive())) {
                issues.add("Page " + line.pageNumber() + " (Order " + line.orderId()
                        + "): Unknown or inactive SKU '" + line.skuCode() + "'");
                continue;
            }

            Sku sku = skuOpt.get();
            if (sku.getCurrentStock() < line.quantity()) {
                issues.add("Page " + line.pageNumber() + " (Order " + line.orderId()
                        + "): Insufficient stock for '" + sku.getSkuCode()
                        + "' (available: " + sku.getCurrentStock() + ", required: " + line.quantity() + ")");
                continue;
            }

            int updatedBalance = sku.getCurrentStock() - line.quantity();
            sku.setCurrentStock(updatedBalance);
            skuRepository.save(sku);

            StockLedger ledgerEntry = new StockLedger();
            ledgerEntry.setSeller(seller);
            ledgerEntry.setSku(sku);
            ledgerEntry.setUploadBatch(batch);
            ledgerEntry.setMovementType(StockLedger.MovementType.DISPATCH);
            ledgerEntry.setQuantityChange(-line.quantity());
            ledgerEntry.setBalanceAfter(updatedBalance);
            ledgerEntry.setReferenceOrderId(line.orderId());
            ledgerEntry.setNotes("Courier: " + line.courier() + " | Page: " + line.pageNumber());
            stockLedgerRepository.save(ledgerEntry);

            totalUnitsDeducted += line.quantity();
            deductions.add(new BatchDeductionItem(
                    line.pageNumber(),
                    line.orderId(),
                    sku.getSkuCode(),
                    line.quantity(),
                    updatedBalance,
                    line.courier()
            ));

            if (updatedBalance <= sku.getLowStockThreshold()) {
                lowStockAlertSet.add(sku.getSkuCode() + " (stock: " + updatedBalance
                        + ", threshold: " + sku.getLowStockThreshold() + ")");
            }
        }

        UploadBatch.BatchStatus finalStatus;
        if (deductions.isEmpty()) {
            finalStatus = UploadBatch.BatchStatus.FAILED;
        } else if (!issues.isEmpty()) {
            finalStatus = UploadBatch.BatchStatus.PARTIAL_FAILURE;
        } else {
            finalStatus = UploadBatch.BatchStatus.COMPLETED;
        }

        batch.setStatus(finalStatus);
        batch.setTotalUnitsDeducted(totalUnitsDeducted);
        batch.setErrorSummary(buildErrorSummary(issues));
        batch = uploadBatchRepository.save(batch);

        return new BatchUploadResponse(
                batch.getId(),
                batch.getFileName(),
                batch.getMarketplace(),
                batch.getStatus(),
                batch.getTotalPages(),
                batch.getTotalOrdersParsed(),
                batch.getTotalUnitsDeducted(),
                deductions,
                new ArrayList<>(lowStockAlertSet),
                issues,
                batch.getUploadedAt()
        );
    }

    @Transactional(readOnly = true)
    public Page<BatchSummaryResponse> listBatches(Long sellerId, int page, int size) {
        return uploadBatchRepository
                .findBySellerIdOrderByUploadedAtDesc(sellerId, PageRequest.of(page, size))
                .map(BatchSummaryResponse::from);
    }

    @Transactional(readOnly = true)
    public BatchSummaryResponse getBatch(Long sellerId, Long batchId) {
        UploadBatch batch = uploadBatchRepository.findByIdAndSellerId(batchId, sellerId)
                .orElseThrow(() -> new ResourceNotFoundException("Upload batch not found with id: " + batchId));
        return BatchSummaryResponse.from(batch);
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Failed to read uploaded PDF file");
        }
    }

    private String computeSha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }

    private String sanitizeFileName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return "shipping-labels.pdf";
        }
        String trimmed = originalName.trim();
        return trimmed.length() > 255 ? trimmed.substring(0, 255) : trimmed;
    }

    private String buildErrorSummary(List<String> issues) {
        if (issues.isEmpty()) {
            return null;
        }
        String joined = String.join("; ", issues);
        return joined.length() > 1000 ? joined.substring(0, 997) + "..." : joined;
    }
}