package com.splitora.service.strategy;

import com.splitora.entity.enums.SplitMethod;
import com.splitora.exception.InvalidFinancialOperationException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Equal split implementation using exact integer paise arithmetic
 * so distributed shares always sum to the exact expense total.
 */
@Component
public class EqualSplitStrategy implements SplitStrategy {

    @Override
    public SplitMethod getMethod() {
        return SplitMethod.EQUAL;
    }

    @Override
    public List<CalculatedShare> calculateShares(BigDecimal totalAmount, List<SplitInput> participants) {
        if (participants == null || participants.isEmpty()) {
            throw new InvalidFinancialOperationException("At least one participant is required.");
        }
        Set<Long> seen = new HashSet<>();
        List<SplitInput> ordered = participants.stream()
                .peek(p -> {
                    if (p.userId() == null || !seen.add(p.userId())) {
                        throw new InvalidFinancialOperationException("Duplicate or invalid participant in split.");
                    }
                })
                .sorted(Comparator.comparing(SplitInput::userId))
                .toList();

        long totalPaise = totalAmount.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
        int count = ordered.size();
        long basePaise = totalPaise / count;
        long remainderPaise = totalPaise % count;

        BigDecimal basePct = new BigDecimal("100.0000")
                .divide(BigDecimal.valueOf(count), 4, RoundingMode.HALF_UP);

        List<CalculatedShare> shares = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            long participantPaise = basePaise + (i < remainderPaise ? 1L : 0L);
            BigDecimal shareAmount = BigDecimal.valueOf(participantPaise, 2);
            shares.add(new CalculatedShare(ordered.get(i).userId(), shareAmount, basePct));
        }
        return shares;
    }
}
