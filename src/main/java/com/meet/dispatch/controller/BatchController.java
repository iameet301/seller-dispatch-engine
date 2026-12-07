package com.meet.dispatch.controller;

import com.meet.dispatch.dto.BatchPickListResponse;
import com.meet.dispatch.dto.BatchSummaryResponse;
import com.meet.dispatch.dto.BatchUploadResponse;
import com.meet.dispatch.entity.UploadBatch;
import com.meet.dispatch.security.SellerPrincipal;
import com.meet.dispatch.service.BatchDispatchService;
import com.meet.dispatch.service.InventoryOperationsService;
import com.meet.dispatch.service.ThermalLabelExportService;
import org.springframework.data.domain.Page;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/batches")
public class BatchController {

    private final BatchDispatchService batchDispatchService;
    private final InventoryOperationsService inventoryOperationsService;
    private final ThermalLabelExportService thermalLabelExportService;

    public BatchController(
            BatchDispatchService batchDispatchService,
            InventoryOperationsService inventoryOperationsService,
            ThermalLabelExportService thermalLabelExportService) {
        this.batchDispatchService = batchDispatchService;
        this.inventoryOperationsService = inventoryOperationsService;
        this.thermalLabelExportService = thermalLabelExportService;
    }

    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public ResponseEntity<BatchUploadResponse> uploadBatch(
            @AuthenticationPrincipal SellerPrincipal principal,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "marketplace", required = false) UploadBatch.Marketplace marketplace) {

        BatchUploadResponse response = batchDispatchService.uploadAndProcessBatch(
                principal.getSellerId(), file, marketplace
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<Page<BatchSummaryResponse>> listBatches(
            @AuthenticationPrincipal SellerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return ResponseEntity.ok(batchDispatchService.listBatches(principal.getSellerId(), page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BatchSummaryResponse> getBatch(
            @AuthenticationPrincipal SellerPrincipal principal,
            @PathVariable Long id) {

        return ResponseEntity.ok(batchDispatchService.getBatch(principal.getSellerId(), id));
    }

    @GetMapping("/{id}/pick-list")
    public ResponseEntity<BatchPickListResponse> getPickList(
            @AuthenticationPrincipal SellerPrincipal principal,
            @PathVariable Long id) {

        return ResponseEntity.ok(inventoryOperationsService.getBatchPickList(principal.getSellerId(), id));
    }

    @GetMapping("/{id}/thermal-labels")
    public ResponseEntity<byte[]> downloadThermalLabels(
            @AuthenticationPrincipal SellerPrincipal principal,
            @PathVariable Long id) {

        ThermalLabelExportService.ThermalPdfFile pdf =
                thermalLabelExportService.generateSortedThermalLabels(principal.getSellerId(), id);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment().filename(pdf.fileName()).build());

        return ResponseEntity.ok()
                .headers(headers)
                .body(pdf.content());
    }
}