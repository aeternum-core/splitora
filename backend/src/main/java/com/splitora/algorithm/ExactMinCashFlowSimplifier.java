package com.splitora.algorithm;

import com.splitora.exception.InvalidFinancialOperationException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Exact minimum-transfer debt simplifier using bitmask dynamic programming with memoization.
 * Finds the maximum partition of non-zero balances into disjoint zero-sum subsets,
 * guaranteeing the mathematically minimum number of transfers (k - maxSubsets)
 * for manageable group sizes (up to 12 non-zero participants).
 */
@Component
public class ExactMinCashFlowSimplifier implements DebtSimplificationAlgorithm {

    public static final int MAX_EXACT_PARTICIPANTS = 12;

    private final GreedyDebtSimplifier greedyDebtSimplifier;

    public ExactMinCashFlowSimplifier(GreedyDebtSimplifier greedyDebtSimplifier) {
        this.greedyDebtSimplifier = greedyDebtSimplifier;
    }

    @Override
    public DebtSimplificationResult simplify(Map<Long, BigDecimal> netBalances) {
        if (netBalances == null || netBalances.isEmpty()) {
            return new DebtSimplificationResult(
                    List.of(),
                    "EXACT_MEMOIZED_SUBSET_PARTITION",
                    true,
                    "Exact minimum-transfer optimization using bitmask DP with memoization."
            );
        }

        List<Map.Entry<Long, Long>> nonZero = new ArrayList<>();
        long sumPaise = 0L;
        for (Map.Entry<Long, BigDecimal> entry : netBalances.entrySet()) {
            long paise = entry.getValue().setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
            sumPaise += paise;
            if (paise != 0L) {
                nonZero.add(Map.entry(entry.getKey(), paise));
            }
        }

        if (sumPaise != 0L) {
            throw new InvalidFinancialOperationException(
                    "Invariant violation: sum of group net balances must equal zero.");
        }

        if (nonZero.isEmpty()) {
            return new DebtSimplificationResult(
                    List.of(),
                    "EXACT_MEMOIZED_SUBSET_PARTITION",
                    true,
                    "All group balances are settled (0 transfers required)."
            );
        }

        int n = nonZero.size();
        if (n > MAX_EXACT_PARTICIPANTS) {
            return greedyDebtSimplifier.simplify(netBalances);
        }

        nonZero.sort(Comparator.comparingLong(Map.Entry::getKey));
        int fullMask = (1 << n) - 1;
        long[] subsetSum = new long[1 << n];
        for (int mask = 1; mask <= fullMask; mask++) {
            int lsb = Integer.numberOfTrailingZeros(mask);
            subsetSum[mask] = subsetSum[mask ^ (1 << lsb)] + nonZero.get(lsb).getValue();
        }

        int[] memo = new int[1 << n];
        int[] chosenSubmask = new int[1 << n];
        Arrays.fill(memo, -1);
        memo[0] = 0;

        maxZeroSumSubsets(fullMask, subsetSum, memo, chosenSubmask);

        List<SuggestedTransfer> optimalTransfers = new ArrayList<>();
        int remaining = fullMask;
        while (remaining != 0) {
            int sub = chosenSubmask[remaining];
            Map<Long, BigDecimal> subBalances = new HashMap<>();
            for (int i = 0; i < n; i++) {
                if ((sub & (1 << i)) != 0) {
                    subBalances.put(nonZero.get(i).getKey(), BigDecimal.valueOf(nonZero.get(i).getValue(), 2));
                }
            }
            // Minimal zero-sum subset of size s settles in exactly (s - 1) transfers.
            DebtSimplificationResult subResult = greedyDebtSimplifier.simplify(subBalances);
            optimalTransfers.addAll(subResult.transfers());
            remaining ^= sub;
        }

        return new DebtSimplificationResult(
                optimalTransfers,
                "EXACT_MEMOIZED_SUBSET_PARTITION",
                true,
                "Exact minimum-transfer optimization via zero-sum subset partitioning with memoization ("
                        + optimalTransfers.size() + " minimum transfers)."
        );
    }

    private int maxZeroSumSubsets(int mask, long[] subsetSum, int[] memo, int[] chosenSubmask) {
        if (mask == 0) {
            return 0;
        }
        if (memo[mask] != -1) {
            return memo[mask];
        }
        // Only consider submasks containing the lowest set bit to avoid duplicate subset permutations.
        int anchorBit = Integer.lowestOneBit(mask);
        int bestCount = 1;
        int bestSub = mask;

        for (int sub = mask; sub > 0; sub = (sub - 1) & mask) {
            if ((sub & anchorBit) == 0) {
                continue;
            }
            if (subsetSum[sub] == 0L) {
                int candidate = 1 + maxZeroSumSubsets(mask ^ sub, subsetSum, memo, chosenSubmask);
                if (candidate > bestCount) {
                    bestCount = candidate;
                    bestSub = sub;
                }
            }
        }
        memo[mask] = bestCount;
        chosenSubmask[mask] = bestSub;
        return bestCount;
    }
}
