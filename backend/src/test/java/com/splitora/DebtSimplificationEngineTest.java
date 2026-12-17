package com.splitora;

import com.splitora.algorithm.DebtSimplificationAlgorithm;
import com.splitora.algorithm.ExactMinCashFlowSimplifier;
import com.splitora.algorithm.GreedyDebtSimplifier;
import com.splitora.exception.InvalidFinancialOperationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class DebtSimplificationEngineTest {

    private final GreedyDebtSimplifier greedySimplifier = new GreedyDebtSimplifier();
    private final ExactMinCashFlowSimplifier exactSimplifier = new ExactMinCashFlowSimplifier(greedySimplifier);

    @Test
    void exactSimplifierFindsMinimumTransfersAcrossDisjointZeroSumSubsets() {
        // Disjoint zero-sum subsets: {1:+30, 5:-30} and {2:+35, 3:-15, 4:-20} -> minimum 3 transfers!
        Map<Long, BigDecimal> balances = new LinkedHashMap<>();
        balances.put(1L, new BigDecimal("30.00"));
        balances.put(2L, new BigDecimal("35.00"));
        balances.put(3L, new BigDecimal("-15.00"));
        balances.put(4L, new BigDecimal("-20.00"));
        balances.put(5L, new BigDecimal("-30.00"));

        DebtSimplificationAlgorithm.DebtSimplificationResult result = exactSimplifier.simplify(balances);

        assertThat(result.guaranteedMinimumTransfers()).isTrue();
        assertThat(result.transfers()).hasSize(3);

        BigDecimal totalSettled = result.transfers().stream()
                .map(DebtSimplificationAlgorithm.SuggestedTransfer::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(totalSettled).isEqualByComparingTo("65.00");
    }

    @Test
    void greedySimplifierFallsBackForLargeGroupsAndReportsNonGuaranteedOptimality() {
        Map<Long, BigDecimal> balances = new LinkedHashMap<>();
        for (long i = 1; i <= 14; i++) {
            balances.put(i, i % 2 == 1 ? new BigDecimal("100.00") : new BigDecimal("-100.00"));
        }

        DebtSimplificationAlgorithm.DebtSimplificationResult result = exactSimplifier.simplify(balances);
        assertThat(result.guaranteedMinimumTransfers()).isFalse();
        assertThat(result.algorithmName()).isEqualTo("GREEDY_MATCHING_HEURISTIC");
        assertThat(result.transfers()).hasSize(7);
    }

    @Test
    void rejectsNonZeroBalanceSum() {
        Map<Long, BigDecimal> invalid = Map.of(
                1L, new BigDecimal("100.00"),
                2L, new BigDecimal("-90.00")
        );

        assertThatThrownBy(() -> exactSimplifier.simplify(invalid))
                .isInstanceOf(InvalidFinancialOperationException.class);
    }
}
