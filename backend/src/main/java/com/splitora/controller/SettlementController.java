package com.splitora.controller;

import com.splitora.dto.DebtAndSettlementDtos.CreateSettlementRequest;
import com.splitora.dto.DebtAndSettlementDtos.SettlementResponse;
import com.splitora.security.SecurityUtils;
import com.splitora.service.SettlementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/settlements")
public class SettlementController {

    private final SettlementService settlementService;
    private final SecurityUtils securityUtils;

    public SettlementController(SettlementService settlementService, SecurityUtils securityUtils) {
        this.settlementService = settlementService;
        this.securityUtils = securityUtils;
    }

    @GetMapping
    public ResponseEntity<List<SettlementResponse>> listSettlements(@RequestParam(required = false) Long groupId) {
        return ResponseEntity.ok(settlementService.listSettlements(securityUtils.getCurrentUserId(), groupId));
    }

    @PostMapping
    public ResponseEntity<SettlementResponse> createSettlement(@Valid @RequestBody CreateSettlementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(settlementService.createSettlement(securityUtils.getCurrentUserId(), request));
    }

    @PostMapping("/{settlementId}/complete")
    public ResponseEntity<SettlementResponse> completeSettlement(@PathVariable Long settlementId) {
        return ResponseEntity.ok(
                settlementService.completePendingSettlement(securityUtils.getCurrentUserId(), settlementId));
    }

    @PostMapping("/{settlementId}/cancel")
    public ResponseEntity<SettlementResponse> cancelSettlement(@PathVariable Long settlementId) {
        return ResponseEntity.ok(
                settlementService.cancelPendingSettlement(securityUtils.getCurrentUserId(), settlementId));
    }
}
