package com.splitora.controller;

import com.splitora.dto.TransactionDtos.TransactionResponse;
import com.splitora.dto.WalletDtos.AddFundsRequest;
import com.splitora.dto.WalletDtos.TransferRequest;
import com.splitora.dto.WalletDtos.WalletResponse;
import com.splitora.security.SecurityUtils;
import com.splitora.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {

    private final WalletService walletService;
    private final SecurityUtils securityUtils;

    public WalletController(WalletService walletService, SecurityUtils securityUtils) {
        this.walletService = walletService;
        this.securityUtils = securityUtils;
    }

    @GetMapping
    public ResponseEntity<WalletResponse> getWallet() {
        return ResponseEntity.ok(walletService.getWallet(securityUtils.getCurrentUserId()));
    }

    @PostMapping("/add-funds")
    public ResponseEntity<WalletResponse> addFunds(@Valid @RequestBody AddFundsRequest request) {
        return ResponseEntity.ok(walletService.addFunds(securityUtils.getCurrentUserId(), request));
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(@Valid @RequestBody TransferRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(walletService.transferFunds(securityUtils.getCurrentUserId(), request));
    }
}
