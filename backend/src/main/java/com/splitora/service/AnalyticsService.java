package com.splitora.service;

import com.splitora.dto.AnalyticsDtos.*;
import com.splitora.dto.DebtAndSettlementDtos.MemberBalanceDto;
import com.splitora.dto.DebtAndSettlementDtos.SuggestedTransferDto;
import com.splitora.dto.GroupDtos.GroupSummaryResponse;
import com.splitora.dto.TransactionDtos.TransactionResponse;
import com.splitora.entity.*;
import com.splitora.entity.enums.ExpenseStatus;
import com.splitora.entity.enums.PaymentMethod;
import com.splitora.entity.enums.SettlementStatus;
import com.splitora.entity.enums.TransactionType;
import com.splitora.exception.ResourceNotFoundException;
import com.splitora.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class AnalyticsService {

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC);

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final ExpenseRepository expenseRepository;
    private final SettlementRepository settlementRepository;
    private final GroupService groupService;
    private final TransactionMappingHelper txMapper;

    public AnalyticsService(
            WalletRepository walletRepository,
            WalletTransactionRepository transactionRepository,
            ExpenseRepository expenseRepository,
            SettlementRepository settlementRepository,
            GroupService groupService,
            TransactionMappingHelper txMapper
    ) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.expenseRepository = expenseRepository;
        this.settlementRepository = settlementRepository;
        this.groupService = groupService;
        this.txMapper = txMapper;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getDashboardSummary(Long userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found."));

        List<WalletTransaction> ledger = transactionRepository.findAllUserLedgerEntries(userId);
        List<Expense> expenses = expenseRepository.findAllAccessibleByUser(userId).stream()
                .filter(e -> e.getStatus() == ExpenseStatus.ACTIVE)
                .toList();
        List<GroupSummaryResponse> groups = groupService.listUserGroups(userId);
        List<Settlement> settlements = settlementRepository.findAllAccessibleByUser(userId);

        BigDecimal totalMoneyPaid = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalMoneyReceived = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (WalletTransaction tx : ledger) {
            if (tx.getTransactionType() == TransactionType.WALLET_FUNDING) {
                if (tx.getReceiver() != null && tx.getReceiver().getId().equals(userId)) {
                    totalMoneyReceived = totalMoneyReceived.add(tx.getAmount());
                }
            } else if (tx.getTransactionType() == TransactionType.PEER_TRANSFER
                    || tx.getTransactionType() == TransactionType.SETTLEMENT_PAYMENT) {
                if (tx.getSender() != null && tx.getSender().getId().equals(userId)) {
                    totalMoneyPaid = totalMoneyPaid.add(tx.getAmount());
                } else if (tx.getReceiver() != null && tx.getReceiver().getId().equals(userId)) {
                    totalMoneyReceived = totalMoneyReceived.add(tx.getAmount());
                }
            }
        }

        BigDecimal totalSharedExpenses = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (Expense expense : expenses) {
            boolean involved = expense.getPaidByUser().getId().equals(userId)
                    || expense.getParticipants().stream().anyMatch(p -> p.getUser().getId().equals(userId));
            if (involved) {
                totalSharedExpenses = totalSharedExpenses.add(expense.getTotalAmount());
            }
        }

        BigDecimal amountOwed = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal amountReceivable = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<SuggestedTransferDto> topSuggestions = new ArrayList<>();

        for (GroupSummaryResponse g : groups) {
            if (g.currentUserNetBalance().compareTo(BigDecimal.ZERO) < 0) {
                amountOwed = amountOwed.add(g.currentUserNetBalance().abs());
            } else if (g.currentUserNetBalance().compareTo(BigDecimal.ZERO) > 0) {
                amountReceivable = amountReceivable.add(g.currentUserNetBalance());
            }
            var detail = groupService.getGroupDebtSummary(userId, g.id());
            for (SuggestedTransferDto transfer : detail.suggestedTransfers()) {
                if (transfer.fromUserId().equals(userId) || transfer.toUserId().equals(userId)) {
                    topSuggestions.add(transfer);
                }
            }
        }

        int pendingSettlementsCount = (int) settlements.stream()
                .filter(s -> s.getStatus() == SettlementStatus.PENDING)
                .filter(s -> s.getPayer().getId().equals(userId) || s.getReceiver().getId().equals(userId))
                .count();

        List<TransactionResponse> recentTransactions = ledger.stream()
                .limit(8)
                .map(tx -> txMapper.toDto(tx, userId))
                .toList();

        return new DashboardSummaryResponse(
                wallet.getBalance(),
                totalMoneyPaid,
                totalMoneyReceived,
                totalSharedExpenses,
                amountOwed,
                amountReceivable,
                groups.size(),
                pendingSettlementsCount,
                recentTransactions,
                topSuggestions.stream().limit(6).toList()
        );
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse getAnalytics(Long userId) {
        List<Expense> activeExpenses = expenseRepository.findAllAccessibleByUser(userId).stream()
                .filter(e -> e.getStatus() == ExpenseStatus.ACTIVE)
                .toList();
        List<WalletTransaction> ledger = transactionRepository.findAllUserLedgerEntries(userId);
        List<GroupSummaryResponse> groups = groupService.listUserGroups(userId);

        // 1. Monthly Spending
        Map<String, BigDecimal> monthlyShared = new TreeMap<>();
        Map<String, BigDecimal> monthlyOut = new TreeMap<>();
        Map<String, BigDecimal> monthlyIn = new TreeMap<>();

        for (Expense e : activeExpenses) {
            String month = MONTH_FORMAT.format(e.getExpenseDate());
            BigDecimal userShare = e.getParticipants().stream()
                    .filter(p -> p.getUser().getId().equals(userId))
                    .map(ExpenseParticipant::getShareAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (userShare.compareTo(BigDecimal.ZERO) > 0 || e.getPaidByUser().getId().equals(userId)) {
                BigDecimal amountForChart = userShare.compareTo(BigDecimal.ZERO) > 0 ? userShare : e.getTotalAmount();
                monthlyShared.merge(month, amountForChart, BigDecimal::add);
            }
        }

        for (WalletTransaction tx : ledger) {
            String month = MONTH_FORMAT.format(tx.getCreatedAt());
            if (tx.getTransactionType() == TransactionType.WALLET_FUNDING
                    && tx.getReceiver() != null && tx.getReceiver().getId().equals(userId)) {
                monthlyIn.merge(month, tx.getAmount(), BigDecimal::add);
            } else if ((tx.getTransactionType() == TransactionType.PEER_TRANSFER
                    || tx.getTransactionType() == TransactionType.SETTLEMENT_PAYMENT)) {
                if (tx.getSender() != null && tx.getSender().getId().equals(userId)) {
                    monthlyOut.merge(month, tx.getAmount(), BigDecimal::add);
                } else if (tx.getReceiver() != null && tx.getReceiver().getId().equals(userId)) {
                    monthlyIn.merge(month, tx.getAmount(), BigDecimal::add);
                }
            }
        }

        Set<String> allMonths = new TreeSet<>();
        allMonths.addAll(monthlyShared.keySet());
        allMonths.addAll(monthlyOut.keySet());
        allMonths.addAll(monthlyIn.keySet());

        List<MonthlySpendingPoint> monthlySpending = allMonths.stream()
                .map(m -> new MonthlySpendingPoint(
                        m,
                        monthlyShared.getOrDefault(m, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP),
                        monthlyOut.getOrDefault(m, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP),
                        monthlyIn.getOrDefault(m, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
                ))
                .toList();

        // 2. Category Breakdown
        Map<String, BigDecimal> catAmounts = new LinkedHashMap<>();
        Map<String, Long> catCounts = new LinkedHashMap<>();
        for (Expense e : activeExpenses) {
            String cat = e.getCategory().name();
            catAmounts.merge(cat, e.getTotalAmount(), BigDecimal::add);
            catCounts.merge(cat, 1L, Long::sum);
        }
        List<CategoryBreakdownPoint> categoryBreakdown = catAmounts.entrySet().stream()
                .map(entry -> new CategoryBreakdownPoint(
                        entry.getKey(),
                        entry.getValue().setScale(2, RoundingMode.HALF_UP),
                        catCounts.getOrDefault(entry.getKey(), 0L)
                ))
                .toList();

        // 3. Group Spending Comparison
        Map<Long, BigDecimal> userShareByGroup = new HashMap<>();
        for (Expense e : activeExpenses) {
            BigDecimal share = e.getParticipants().stream()
                    .filter(p -> p.getUser().getId().equals(userId))
                    .map(ExpenseParticipant::getShareAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            userShareByGroup.merge(e.getGroup().getId(), share, BigDecimal::add);
        }
        List<GroupSpendingPoint> groupComparison = groups.stream()
                .map(g -> new GroupSpendingPoint(
                        g.id(),
                        g.name(),
                        g.totalExpenses().setScale(2, RoundingMode.HALF_UP),
                        userShareByGroup.getOrDefault(g.id(), BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
                ))
                .toList();

        // 4. Payment Activity Timeline (by day)
        Map<String, BigDecimal> dailyInflow = new TreeMap<>();
        Map<String, BigDecimal> dailyOutflow = new TreeMap<>();
        for (WalletTransaction tx : ledger) {
            if (tx.getTransactionType() == TransactionType.SHARED_EXPENSE) {
                continue;
            }
            if (tx.getSettlement() != null && tx.getSettlement().getPaymentMethod() == PaymentMethod.EXTERNAL) {
                continue;
            }
            String day = DAY_FORMAT.format(tx.getCreatedAt());
            if (tx.getReceiver() != null && tx.getReceiver().getId().equals(userId)) {
                dailyInflow.merge(day, tx.getAmount(), BigDecimal::add);
            }
            if (tx.getSender() != null && tx.getSender().getId().equals(userId)) {
                dailyOutflow.merge(day, tx.getAmount(), BigDecimal::add);
            }
        }
        Set<String> allDays = new TreeSet<>();
        allDays.addAll(dailyInflow.keySet());
        allDays.addAll(dailyOutflow.keySet());

        List<PaymentActivityPoint> paymentTimeline = allDays.stream()
                .map(day -> new PaymentActivityPoint(
                        day,
                        dailyInflow.getOrDefault(day, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP),
                        dailyOutflow.getOrDefault(day, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
                ))
                .toList();

        return new AnalyticsResponse(
                monthlySpending,
                categoryBreakdown,
                groupComparison,
                paymentTimeline
        );
    }
}
