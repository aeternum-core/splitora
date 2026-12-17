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
 * Percentage split strategy validating that percentages sum to exactly 100%,
 * and distributing paise using the Largest Remainder (Hamilton) method so totals never drift.
 */
@Component
public class PercentageSplitStrategy implements SplitStrategy {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    @Override
    public SplitMethod getMethod() {
        return SplitMethod.PERCENTAGE;
    }

    @Override
    public List<CalculatedShare> calculateShares(BigDecimal totalAmount, List<SplitInput> participants) {
        if (participants == null || participants.isEmpty()) {
            throw new InvalidFinancialOperationException("At least one participant is required.");
        }
        long totalPaise = totalAmount.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
        BigDecimal totalPaiseBd = BigDecimal.valueOf(totalPaise);

        Set<Long> seen = new HashSet<>();
        BigDecimal pctSum = BigDecimal.ZERO;

        record RemainderRow(Long userId, BigDecimal pct, long floorPaise, BigDecimal fractionalRemainder) {
        }

        List<RemainderRow> rows = new ArrayList<>(participants.size());
        long allocatedFloorPaise = 0L;

        for (SplitInput input : participants) {
            if (input.userId() == null || !seen.add(input.userId())) {
                throw new InvalidFinancialOperationException("Duplicate or invalid participant in percentage split.");
            }
            BigDecimal pct = input.percentage();
            if (pct == null) {
                throw new InvalidFinancialOperationException("Percentage is required for every participant.");
            }
            if (pct.compareTo(BigDecimal.ZERO) < 0 || pct.compareTo(ONE_HUNDRED) > 0) {
                throw new InvalidFinancialOperationException("Percentage must be between 0 and 100.");
            }
            pctSum = pctSum.add(pct);

            BigDecimal rawPaise = totalPaiseBd.multiply(pct).divide(ONE_HUNDRED, 10, RoundingMode.DOWN);
            long floorPaise = rawPaise.longValue();
            BigDecimal remainder = rawPaise.subtract(BigDecimal.valueOf(floorPaise));
            allocatedFloorPaise += floorPaise;

            rows.add(new RemainderRow(
                    input.userId(),
                    pct.setScale(4, RoundingMode.HALF_UP),
                    floorPaise,
                    remainder
            ));
        }

        if (pctSum.compareTo(ONE_HUNDRED) != 0) {
            throw new InvalidFinancialOperationException(
                    "Split percentages must sum to exactly 100% (currently "
                            + pctSum.stripTrailingZeros().toPlainString() + "%).");
        }

        long leftoverPaise = totalPaise - allocatedFloorPaise;
        List<RemainderRow> sortedForRemainder = rows.stream()
                .sorted(Comparator
                        .comparing(RemainderRow::fractionalRemainder, Comparator.reverseOrder())
                        .thenComparing(RemainderRow::userId))
                .toList();

        Set<Long> bonusUsers = new HashSet<>();
        for (int i = 0; i < leftoverPaise && i < sortedForRemainder.size(); i++) {
            bonusUsers.add(sortedForRemainder.get(i).userId());
        }

        List<CalculatedShare> shares = new ArrayList<>(rows.size());
        for (RemainderRow row : rows) {
            long finalPaise = row.floorPaise() + (bonusUsers.contains(row.userId()) ? 1L : 0L);
            shares.add(new CalculatedShare(row.userId(), BigDecimal.valueOf(finalPaise, 2), row.pct()));
        }
        return shares;
    }
}
