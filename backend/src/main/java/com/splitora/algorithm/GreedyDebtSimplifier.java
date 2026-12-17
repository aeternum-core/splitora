package com.splitora.algorithm;

import com.splitora.exception.InvalidFinancialOperationException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Greedy largest-creditor / largest-debtor debt simplification heuristic.
 * Runs in O(n log n) time and significantly reduces transfers, though it does not
 * guarantee the mathematically minimum number of transfers in all subset-sum cases.
 */
@Component
public class GreedyDebtSimplifier implements DebtSimplificationAlgorithm {

    private record Node(Long userId, long amountPaise) {
    }

    @Override
    public DebtSimplificationResult simplify(Map<Long, BigDecimal> netBalances) {
        if (netBalances == null || netBalances.isEmpty()) {
            return new DebtSimplificationResult(
                    List.of(),
                    "GREEDY_MATCHING_HEURISTIC",
                    false,
                    "Greedy creditor-debtor matching heuristic (O(n log n); does not guarantee global minimum transfers)."
            );
        }

        PriorityQueue<Node> creditors = new PriorityQueue<>(
                Comparator.comparingLong(Node::amountPaise).reversed().thenComparingLong(Node::userId));
        PriorityQueue<Node> debtors = new PriorityQueue<>(
                Comparator.comparingLong(Node::amountPaise).reversed().thenComparingLong(Node::userId));

        long totalSumPaise = 0L;
        for (Map.Entry<Long, BigDecimal> entry : netBalances.entrySet()) {
            long paise = entry.getValue().setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
            totalSumPaise += paise;
            if (paise > 0) {
                creditors.offer(new Node(entry.getKey(), paise));
            } else if (paise < 0) {
                debtors.offer(new Node(entry.getKey(), -paise));
            }
        }

        if (totalSumPaise != 0L) {
            throw new InvalidFinancialOperationException(
                    "Invariant violation: sum of group net balances must equal zero (drift: "
                            + BigDecimal.valueOf(totalSumPaise, 2).toPlainString() + ").");
        }

        List<SuggestedTransfer> transfers = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            Node creditor = creditors.poll();
            Node debtor = debtors.poll();

            long settledPaise = Math.min(creditor.amountPaise(), debtor.amountPaise());
            transfers.add(new SuggestedTransfer(
                    debtor.userId(),
                    creditor.userId(),
                    BigDecimal.valueOf(settledPaise, 2)
            ));

            long creditorLeft = creditor.amountPaise() - settledPaise;
            long debtorLeft = debtor.amountPaise() - settledPaise;
            if (creditorLeft > 0) {
                creditors.offer(new Node(creditor.userId(), creditorLeft));
            }
            if (debtorLeft > 0) {
                debtors.offer(new Node(debtor.userId(), debtorLeft));
            }
        }

        return new DebtSimplificationResult(
                transfers,
                "GREEDY_MATCHING_HEURISTIC",
                false,
                "Greedy largest-creditor/largest-debtor matching (O(n log n) heuristic; reduces transfers without guaranteeing global minimum)."
        );
    }
}
