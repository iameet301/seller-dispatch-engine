package com.meet.dispatch.service;

import com.meet.dispatch.entity.UploadBatch;
import com.meet.dispatch.exception.BadRequestException;
import com.meet.dispatch.exception.ResourceNotFoundException;
import com.meet.dispatch.parser.LabelParseResult;
import com.meet.dispatch.parser.ParsedOrderLine;
import com.meet.dispatch.parser.PdfLabelExtractionService;
import com.meet.dispatch.repository.UploadBatchRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ThermalLabelExportService {

    private static final float THERMAL_HEIGHT_PT = 432f; // 6 inches at 72 DPI
    private static final float A4_SIDE_TRIM_PT = 18f;    // Clean 0.25-inch side margin trim

    private final UploadBatchRepository uploadBatchRepository;
    private final PdfLabelExtractionService pdfLabelExtractionService;

    public ThermalLabelExportService(
            UploadBatchRepository uploadBatchRepository,
            PdfLabelExtractionService pdfLabelExtractionService) {
        this.uploadBatchRepository = uploadBatchRepository;
        this.pdfLabelExtractionService = pdfLabelExtractionService;
    }

    public record ThermalPdfFile(String fileName, byte[] content) {
    }

    @Transactional(readOnly = true)
    public ThermalPdfFile generateSortedThermalLabels(Long sellerId, Long batchId) {
        UploadBatch batch = uploadBatchRepository.findByIdAndSellerId(batchId, sellerId)
                .orElseThrow(() -> new ResourceNotFoundException("Upload batch not found with id: " + batchId));

        byte[] sourceBytes = batch.getPdfData();
        if (sourceBytes == null || sourceBytes.length == 0) {
            throw new BadRequestException(
                    "Original PDF was not stored for this older batch. Upload a new label PDF to export 4x6 thermal labels.");
        }

        LabelParseResult parseResult = pdfLabelExtractionService.extract(sourceBytes, batch.getMarketplace());

        // Map 1-based page number -> SKU code (keep first SKU if multiple lines appear on one page)
        Map<Integer, String> skuByPage = new HashMap<>();
        for (ParsedOrderLine line : parseResult.orders()) {
            if (line.skuCode() != null && !line.skuCode().isBlank()) {
                skuByPage.putIfAbsent(line.pageNumber(), line.skuCode().trim().toUpperCase());
            }
        }

        byte[] thermalBytes = cropAndSortPdf(sourceBytes, skuByPage);
        String downloadName = buildDownloadFileName(batch.getFileName(), batch.getId());
        return new ThermalPdfFile(downloadName, thermalBytes);
    }

    private byte[] cropAndSortPdf(byte[] sourceBytes, Map<Integer, String> skuByPage) {
        try (PDDocument sourceDoc = Loader.loadPDF(sourceBytes);
             PDDocument outputDoc = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            int pageCount = sourceDoc.getNumberOfPages();
            List<Integer> zeroBasedIndices = new ArrayList<>(pageCount);
            for (int i = 0; i < pageCount; i++) {
                zeroBasedIndices.add(i);
            }

            // Sort pages alphabetically by SKU code, pushing unparsed pages to the end
            zeroBasedIndices.sort(Comparator
                    .comparing((Integer idx) -> skuByPage.getOrDefault(idx + 1, "ZZZZ-UNPARSED"))
                    .thenComparingInt(idx -> idx));

            for (int idx : zeroBasedIndices) {
                PDPage importedPage = outputDoc.importPage(sourceDoc.getPage(idx));
                applyThermalCrop(importedPage);
            }

            outputDoc.save(baos);
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new BadRequestException("Failed to generate 4x6 thermal label PDF");
        }
    }

    private void applyThermalCrop(PDPage page) {
        PDRectangle mediaBox = page.getMediaBox();
        if (mediaBox == null || mediaBox.getHeight() <= THERMAL_HEIGHT_PT) {
            return;
        }

        // PDF coordinates start at bottom-left (0,0), so keep the top 6-inch shipping label zone
        float lowerLeftY = Math.max(mediaBox.getLowerLeftY(), mediaBox.getUpperRightY() - THERMAL_HEIGHT_PT);
        float trimX = mediaBox.getWidth() > 500f ? A4_SIDE_TRIM_PT : 0f;

        PDRectangle thermalBox = new PDRectangle(
                mediaBox.getLowerLeftX() + trimX,
                lowerLeftY,
                mediaBox.getWidth() - (2 * trimX),
                mediaBox.getUpperRightY() - lowerLeftY
        );

        page.setCropBox(thermalBox);
        page.setMediaBox(thermalBox);
    }

    private String buildDownloadFileName(String originalName, Long batchId) {
        String base = (originalName == null || originalName.isBlank())
                ? "batch-" + batchId
                : originalName.replaceAll("(?i)\\.pdf$", "");
        return base + "-4x6-sku-sorted.pdf";
    }
}