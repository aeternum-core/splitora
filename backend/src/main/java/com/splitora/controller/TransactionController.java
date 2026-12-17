package com.splitora.controller;

import com.splitora.dto.TransactionDtos.PagedTransactionsResponse;
import com.splitora.security.SecurityUtils;
import com.splitora.service.TransactionService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final SecurityUtils securityUtils;

    public TransactionController(TransactionService transactionService, SecurityUtils securityUtils) {
        this.transactionService = transactionService;
        this.securityUtils = securityUtils;
    }

    @GetMapping
    public ResponseEntity<PagedTransactionsResponse> getTransactions(
            @RequestParam(required = false) String search,
            @RequestParam(required = false, defaultValue = "ALL") String category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false, defaultValue = "createdAt") String sortBy,
            @RequestParam(required = false, defaultValue = "desc") String sortDir,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "15") int size
    ) {
        Instant fromInstant = fromDate != null ? fromDate.atStartOfDay(ZoneOffset.UTC).toInstant() : null;
        Instant toInstant = toDate != null ? toDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().minusMillis(1) : null;

        return ResponseEntity.ok(transactionService.getTransactions(
                securityUtils.getCurrentUserId(),
                search,
                category,
                fromInstant,
                toInstant,
                sortBy,
                sortDir,
                page,
                size
        ));
    }
}
