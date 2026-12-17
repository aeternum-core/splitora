package com.splitora.dto;

import java.math.BigDecimal;
import java.util.List;

public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    public record DashboardSummaryResponse(
            BigDecimal walletBalance,
            BigDecimal totalMoneyPaid,
            BigDecimal totalMoneyReceived,
            BigDecimal totalSharedExpenses,
            BigDecimal amountOwed,
            BigDecimal amountReceivable,
            int activeGroupsCount,
            int pendingSettlementsCount,
            List<TransactionDtos.TransactionResponse> recentTransactions,
            List<DebtAndSettlementDtos.SuggestedTransferDto> topSuggestedSettlements
    ) {
    }

    public record MonthlySpendingPoint(
            String month,
            BigDecimal sharedExpenses,
            BigDecimal walletTransfersOut,
            BigDecimal incomingFunds
    ) {
    }

    public record CategoryBreakdownPoint(
            String category,
            BigDecimal amount,
            long count
    ) {
    }

    public record GroupSpendingPoint(
            Long groupId,
            String groupName,
            BigDecimal totalSpent,
            BigDecimal userShare
    ) {
    }

    public record PaymentActivityPoint(
            String date,
            BigDecimal inflow,
            BigDecimal outflow
    ) {
    }

    public record AnalyticsResponse(
            List<MonthlySpendingPoint> monthlySpending,
            List<CategoryBreakdownPoint> categoryBreakdown,
            List<GroupSpendingPoint> groupSpendingComparison,
            List<PaymentActivityPoint> paymentActivityTimeline
    ) {
    }
}
