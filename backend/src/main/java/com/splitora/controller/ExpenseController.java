package com.splitora.controller;

import com.splitora.dto.ExpenseDtos.CreateExpenseRequest;
import com.splitora.dto.ExpenseDtos.ExpenseResponse;
import com.splitora.dto.ExpenseDtos.UpdateExpenseRequest;
import com.splitora.security.SecurityUtils;
import com.splitora.service.ExpenseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;
    private final SecurityUtils securityUtils;

    public ExpenseController(ExpenseService expenseService, SecurityUtils securityUtils) {
        this.expenseService = expenseService;
        this.securityUtils = securityUtils;
    }

    @PostMapping
    public ResponseEntity<ExpenseResponse> createExpense(@Valid @RequestBody CreateExpenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(expenseService.createExpense(securityUtils.getCurrentUserId(), request));
    }

    @GetMapping
    public ResponseEntity<List<ExpenseResponse>> listExpenses(@RequestParam(required = false) Long groupId) {
        return ResponseEntity.ok(expenseService.listExpenses(securityUtils.getCurrentUserId(), groupId));
    }

    @PutMapping("/{expenseId}")
    public ResponseEntity<ExpenseResponse> updateExpense(
            @PathVariable Long expenseId,
            @Valid @RequestBody UpdateExpenseRequest request
    ) {
        return ResponseEntity.ok(expenseService.updateExpense(securityUtils.getCurrentUserId(), expenseId, request));
    }

    @PostMapping("/{expenseId}/reverse")
    public ResponseEntity<ExpenseResponse> reverseExpense(@PathVariable Long expenseId) {
        return ResponseEntity.ok(expenseService.reverseExpense(securityUtils.getCurrentUserId(), expenseId));
    }
}
