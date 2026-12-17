package com.splitora.algorithm;

import com.splitora.entity.Expense;
import com.splitora.entity.ExpenseParticipant;
import com.splitora.entity.Settlement;
import com.splitora.entity.enums.ExpenseStatus;
import com.splitora.entity.enums.SettlementStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Computes exact member net balances from active expenses and completed settlements,
 * and delegates simplification to the optimal algorithm for the group size.
 */
@Service
public class DebtCalculatorService {

    private final ExactMinCashFlowSimplifier exactSimplifier;
    private final GreedyDebtSimplifier greedySimplifier;

    public DebtCalculatorService(
            ExactMinCashFlowSimplifier exactSimplifier,
            GreedyDebtSimplifier greedySimplifier
    ) {
        this.exactSimplifier = exactSimplifier;
        this.greedySimplifier = greedySimplifier;
    }

    /**
     * Positive balance => creditor (is owed money).
     * Negative balance => debtor (owes money).
     * Sum across all members is guaranteed to equal 0.00.
     */
    public Map<Long, BigDecimal> calculateNetBalances(
            Collection<Long> memberUserIds,
            List<Expense> activeExpenses,
            List<Settlement> completedSettlements
    ) {
        Map<Long, BigDecimal> balances = new LinkedHashMap<>();
        for (Long userId : memberUserIds) {
            balances.put(userId, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }

        for (Expense expense : activeExpenses) {
            if (expense.getStatus() != ExpenseStatus.ACTIVE) {
                continue;
            }
            Long payerId = expense.getPaidByUser().getId();
            balances.merge(payerId, expense.getTotalAmount(), BigDecimal::add);

            for (ExpenseParticipant participant : expense.getParticipants()) {
                Long participantId = participant.getUser().getId();
                balances.merge(participantId, participant.getShareAmount().negate(), BigDecimal::add);
            }
        }

        for (Settlement settlement : completedSettlements) {
            if (settlement.getStatus() != SettlementStatus.COMPLETED) {
                continue;
            }
            Long payerId = settlement.getPayer().getId();
            Long receiverId = settlement.getReceiver().getId();
            // Payer paid money out, so their negative balance moves up toward zero (+amount).
            balances.merge(payerId, settlement.getAmount(), BigDecimal::add);
            // Receiver received money, so their positive receivable moves down toward zero (-amount).
            balances.merge(receiverId, settlement.getAmount().negate(), BigDecimal::add);
        }

        balances.replaceAll((k, v) -> v.setScale(2, RoundingMode.HALF_UP));
        return balances;
    }

    public DebtSimplificationAlgorithm.DebtSimplificationResult simplify(Map<Long, BigDecimal> netBalances) {
        long nonZeroCount = netBalances.values().stream()
                .filter(v -> v.compareTo(BigDecimal.ZERO) != 0)
                .count();
        if (nonZeroCount <= ExactMinCashFlowSimplifier.MAX_EXACT_PARTICIPANTS) {
            return exactSimplifier.simplify(netBalances);
        }
        return greedySimplifier.simplify(netBalances);
    }
}
