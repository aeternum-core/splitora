package com.splitora.service.strategy;

import com.splitora.entity.enums.SplitMethod;

import java.math.BigDecimal;
import java.util.List;

/**
 * Strategy interface demonstrating Abstraction and Polymorphism
 * for calculating participant expense shares.
 */
public interface SplitStrategy {

    SplitMethod getMethod();

    List<CalculatedShare> calculateShares(BigDecimal totalAmount, List<SplitInput> participants);

    record SplitInput(Long userId, BigDecimal exactAmount, BigDecimal percentage) {
    }

    record CalculatedShare(Long userId, BigDecimal shareAmount, BigDecimal sharePercentage) {
    }
}
