package com.splitora.algorithm;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Abstraction for debt simplification algorithms.
 */
public interface DebtSimplificationAlgorithm {

    DebtSimplificationResult simplify(Map<Long, BigDecimal> netBalances);

    record SuggestedTransfer(Long fromUserId, Long toUserId, BigDecimal amount) {
    }

    record DebtSimplificationResult(
            List<SuggestedTransfer> transfers,
            String algorithmName,
            boolean guaranteedMinimumTransfers,
            String description
    ) {
    }
}
