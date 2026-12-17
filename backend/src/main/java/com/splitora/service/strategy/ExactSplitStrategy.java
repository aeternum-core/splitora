package com.splitora.service.strategy;

import com.splitora.entity.enums.SplitMethod;
import com.splitora.exception.InvalidFinancialOperationException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Exact-amount split strategy validating that individual amounts are non-negative,
 * use at most 2 decimal places, and sum strictly to the total expense amount.
 */
@Component
public class ExactSplitStrategy implements SplitStrategy {

    @Override
    public SplitMethod getMethod() {
        return SplitMethod.EXACT;
    }

    @Override
    public List<CalculatedShare> calculateShares(BigDecimal totalAmount, List<SplitInput> participants) {
        if (participants == null || participants.isEmpty()) {
            throw new InvalidFinancialOperationException("At least one participant is required.");
        }
        BigDecimal expectedTotal = totalAmount.setScale(2, RoundingMode.UNNECESSARY);
        Set<Long> seen = new HashSet<>();
        BigDecimal sum = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<CalculatedShare> shares = new ArrayList<>(participants.size());

        for (SplitInput input : participants) {
            if (input.userId() == null || !seen.add(input.userId())) {
                throw new InvalidFinancialOperationException("Duplicate or invalid participant in exact split.");
            }
            BigDecimal exact = input.exactAmount();
            if (exact == null) {
                throw new InvalidFinancialOperationException("Exact share amount is required for every participant.");
            }
            if (exact.scale() > 2 && exact.stripTrailingZeros().scale() > 2) {
                throw new InvalidFinancialOperationException("Share amount cannot exceed 2 decimal places.");
            }
            BigDecimal normalized = exact.setScale(2, RoundingMode.UNNECESSARY);
            if (normalized.compareTo(BigDecimal.ZERO) < 0) {
                throw new InvalidFinancialOperationException("Share amount cannot be negative.");
            }
            sum = sum.add(normalized);
            BigDecimal pct = normalized.multiply(new BigDecimal("100"))
                    .divide(expectedTotal, 4, RoundingMode.HALF_UP);
            shares.add(new CalculatedShare(input.userId(), normalized, pct));
        }

        if (sum.compareTo(expectedTotal) != 0) {
            throw new InvalidFinancialOperationException(
                    "Exact split amounts (₹" + sum.toPlainString()
                            + ") must equal the total expense (₹" + expectedTotal.toPlainString() + ").");
        }
        return shares;
    }
}
