package com.meet.dispatch.controller;

import com.meet.dispatch.dto.SellerAnalyticsResponse;
import com.meet.dispatch.dto.SkuResponse;
import com.meet.dispatch.dto.StockAdjustmentRequest;
import com.meet.dispatch.dto.StockLedgerResponse;
import com.meet.dispatch.security.SellerPrincipal;
import com.meet.dispatch.service.InventoryOperationsService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryOperationsService inventoryOperationsService;

    public InventoryController(InventoryOperationsService inventoryOperationsService) {
        this.inventoryOperationsService = inventoryOperationsService;
    }

    @PostMapping("/skus/{skuId}/restock")
    public ResponseEntity<StockLedgerResponse> restockSku(
            @AuthenticationPrincipal SellerPrincipal principal,
            @PathVariable Long skuId,
            @Valid @RequestBody StockAdjustmentRequest request) {

        StockLedgerResponse response = inventoryOperationsService.restockSku(
                principal.getSellerId(), skuId, request
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/skus/{skuId}/return")
    public ResponseEntity<StockLedgerResponse> recordReturn(
            @AuthenticationPrincipal SellerPrincipal principal,
            @PathVariable Long skuId,
            @Valid @RequestBody StockAdjustmentRequest request) {

        StockLedgerResponse response = inventoryOperationsService.recordCustomerReturn(
                principal.getSellerId(), skuId, request
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/low-stock")
    public ResponseEntity<Page<SkuResponse>> getLowStockAlerts(
            @AuthenticationPrincipal SellerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return ResponseEntity.ok(inventoryOperationsService.getLowStockAlerts(principal.getSellerId(), page, size));
    }

    @GetMapping("/ledger")
    public ResponseEntity<Page<StockLedgerResponse>> getStockLedger(
            @AuthenticationPrincipal SellerPrincipal principal,
            @RequestParam(required = false) Long skuId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return ResponseEntity.ok(inventoryOperationsService.getStockLedger(principal.getSellerId(), skuId, page, size));
    }

    @GetMapping("/analytics")
    public ResponseEntity<SellerAnalyticsResponse> getAnalytics(
            @AuthenticationPrincipal SellerPrincipal principal) {

        return ResponseEntity.ok(inventoryOperationsService.getSellerAnalytics(principal.getSellerId()));
    }
}