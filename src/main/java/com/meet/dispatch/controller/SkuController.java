package com.meet.dispatch.controller;

import com.meet.dispatch.dto.CreateSkuRequest;
import com.meet.dispatch.dto.SkuResponse;
import com.meet.dispatch.dto.UpdateSkuRequest;
import com.meet.dispatch.security.SellerPrincipal;
import com.meet.dispatch.service.SkuService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/skus")
public class SkuController {

    private final SkuService skuService;

    public SkuController(SkuService skuService) {
        this.skuService = skuService;
    }

    @PostMapping
    public ResponseEntity<SkuResponse> createSku(
            @AuthenticationPrincipal SellerPrincipal principal,
            @Valid @RequestBody CreateSkuRequest request) {
        SkuResponse response = skuService.createSku(principal.getSellerId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<Page<SkuResponse>> listSkus(
            @AuthenticationPrincipal SellerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(skuService.listActiveSkus(principal.getSellerId(), page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SkuResponse> getSku(
            @AuthenticationPrincipal SellerPrincipal principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(skuService.getSku(principal.getSellerId(), id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SkuResponse> updateSku(
            @AuthenticationPrincipal SellerPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateSkuRequest request) {
        return ResponseEntity.ok(skuService.updateSku(principal.getSellerId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivateSku(
            @AuthenticationPrincipal SellerPrincipal principal,
            @PathVariable Long id) {
        skuService.deactivateSku(principal.getSellerId(), id);
        return ResponseEntity.noContent().build();
    }
}