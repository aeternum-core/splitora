package com.splitora;

import com.splitora.entity.enums.SplitMethod;
import com.splitora.exception.InvalidFinancialOperationException;
import com.splitora.service.strategy.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class SplitStrategyTest {

    private final EqualSplitStrategy equalStrategy = new EqualSplitStrategy();
    private final ExactSplitStrategy exactStrategy = new ExactSplitStrategy();
    private final PercentageSplitStrategy percentageStrategy = new PercentageSplitStrategy();
    private final SplitStrategyFactory factory = new SplitStrategyFactory(
            List.of(equalStrategy, exactStrategy, percentageStrategy));

    @Test
    void equalSplitDistributesRemainderPaiseDeterministicallyWithoutLoss() {
        List<SplitStrategy.CalculatedShare> shares = factory.getStrategy(SplitMethod.EQUAL)
                .calculateShares(
                        new BigDecimal("100.00"),
                        List.of(
                                new SplitStrategy.SplitInput(3L, null, null),
                                new SplitStrategy.SplitInput(1L, null, null),
                                new SplitStrategy.SplitInput(2L, null, null)
                        )
                );

        BigDecimal total = shares.stream()
                .map(SplitStrategy.CalculatedShare::shareAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(total).isEqualByComparingTo("100.00");
        assertThat(shares).extracting(SplitStrategy.CalculatedShare::userId).containsExactly(1L, 2L, 3L);
        assertThat(shares.get(0).shareAmount()).isEqualByComparingTo("33.34");
        assertThat(shares.get(1).shareAmount()).isEqualByComparingTo("33.33");
        assertThat(shares.get(2).shareAmount()).isEqualByComparingTo("33.33");
    }

    @Test
    void exactSplitValidatesExactSum() {
        List<SplitStrategy.CalculatedShare> shares = factory.getStrategy(SplitMethod.EXACT)
                .calculateShares(
                        new BigDecimal("250.00"),
                        List.of(
                                new SplitStrategy.SplitInput(1L, new BigDecimal("100.50"), null),
                                new SplitStrategy.SplitInput(2L, new BigDecimal("149.50"), null)
                        )
                );

        assertThat(shares).hasSize(2);

        assertThatThrownBy(() -> exactStrategy.calculateShares(
                new BigDecimal("250.00"),
                List.of(
                        new SplitStrategy.SplitInput(1L, new BigDecimal("100.00"), null),
                        new SplitStrategy.SplitInput(2L, new BigDecimal("149.00"), null)
                )
        )).isInstanceOf(InvalidFinancialOperationException.class);
    }

    @Test
    void percentageSplitDistributesExactTotalAndRejectsInvalidSum() {
        List<SplitStrategy.CalculatedShare> shares = factory.getStrategy(SplitMethod.PERCENTAGE)
                .calculateShares(
                        new BigDecimal("101.00"),
                        List.of(
                                new SplitStrategy.SplitInput(1L, null, new BigDecimal("33.33")),
                                new SplitStrategy.SplitInput(2L, null, new BigDecimal("33.33")),
                                new SplitStrategy.SplitInput(3L, null, new BigDecimal("33.34"))
                        )
                );

        BigDecimal total = shares.stream()
                .map(SplitStrategy.CalculatedShare::shareAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(total).isEqualByComparingTo("101.00");

        assertThatThrownBy(() -> percentageStrategy.calculateShares(
                new BigDecimal("100.00"),
                List.of(
                        new SplitStrategy.SplitInput(1L, null, new BigDecimal("40")),
                        new SplitStrategy.SplitInput(2L, null, new BigDecimal("50"))
                )
        )).isInstanceOf(InvalidFinancialOperationException.class);
    }
}
