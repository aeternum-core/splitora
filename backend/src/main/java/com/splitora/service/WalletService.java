package com.splitora.service;

import com.splitora.domain.PeerTransferOperation;
import com.splitora.domain.WalletFundingOperation;
import com.splitora.dto.TransactionDtos.TransactionResponse;
import com.splitora.dto.WalletDtos.AddFundsRequest;
import com.splitora.dto.WalletDtos.TransferRequest;
import com.splitora.dto.WalletDtos.WalletResponse;
import com.splitora.entity.User;
import com.splitora.entity.Wallet;
import com.splitora.entity.WalletTransaction;
import com.splitora.entity.enums.AccountStatus;
import com.splitora.entity.enums.NotificationType;
import com.splitora.entity.enums.TransactionType;
import com.splitora.exception.InvalidFinancialOperationException;
import com.splitora.exception.ResourceNotFoundException;
import com.splitora.repository.UserRepository;
import com.splitora.repository.WalletRepository;
import com.splitora.repository.WalletTransactionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final UserRepository userRepository;
    private final WalletTransactionRepository transactionRepository;
    private final NotificationService notificationService;
    private final TransactionMappingHelper txMapper;

    public WalletService(
            WalletRepository walletRepository,
            UserRepository userRepository,
            WalletTransactionRepository transactionRepository,
            NotificationService notificationService,
            TransactionMappingHelper txMapper
    ) {
        this.walletRepository = walletRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
        this.notificationService = notificationService;
        this.txMapper = txMapper;
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(Long userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for user."));

        List<WalletTransaction> allWalletTx = transactionRepository
                .findWalletActivityForUser(userId, PageRequest.of(0, 200, Sort.by(Sort.Direction.DESC, "createdAt")))
                .getContent();

        BigDecimal totalFunded = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalIncoming = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalOutgoing = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (WalletTransaction tx : allWalletTx) {
            if (tx.getTransactionType() == TransactionType.WALLET_FUNDING) {
                totalFunded = totalFunded.add(tx.getAmount());
                totalIncoming = totalIncoming.add(tx.getAmount());
            } else if (tx.getReceiver() != null && tx.getReceiver().getId().equals(userId)) {
                totalIncoming = totalIncoming.add(tx.getAmount());
            } else if (tx.getSender() != null && tx.getSender().getId().equals(userId)) {
                totalOutgoing = totalOutgoing.add(tx.getAmount());
            }
        }

        List<TransactionResponse> recent = allWalletTx.stream()
                .limit(15)
                .map(tx -> txMapper.toDto(tx, userId))
                .toList();

        return new WalletResponse(
                wallet.getId(),
                userId,
                wallet.getBalance(),
                wallet.getCurrency(),
                totalFunded,
                totalIncoming,
                totalOutgoing,
                wallet.getUpdatedAt(),
                recent
        );
    }

    @Transactional
    public WalletResponse addFunds(Long userId, AddFundsRequest request) {
        String idempotencyKey = normalizeKey(request.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<WalletTransaction> existing = transactionRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return getWallet(userId);
            }
        }

        Wallet wallet = walletRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found."));
        User owner = wallet.getUser();

        WalletFundingOperation operation = new WalletFundingOperation(
                request.amount(),
                request.note(),
                idempotencyKey
        );
        BigDecimal newBalance = wallet.credit(operation.getAmount());
        walletRepository.save(wallet);

        WalletTransaction ledgerEntry = operation.createLedgerEntry(
                wallet,
                null,
                owner,
                null,
                null,
                null,
                null,
                newBalance
        );
        transactionRepository.save(ledgerEntry);

        notificationService.createNotification(
                owner,
                "Wallet Funded",
                "Added simulated funds of ₹" + operation.getAmount().toPlainString()
                        + ". New balance: ₹" + newBalance.toPlainString(),
                NotificationType.WALLET,
                ledgerEntry.getId()
        );

        return getWallet(userId);
    }

    @Transactional
    public TransactionResponse transferFunds(Long senderUserId, TransferRequest request) {
        String idempotencyKey = normalizeKey(request.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<WalletTransaction> existing = transactionRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return txMapper.toDto(existing.get(), senderUserId);
            }
        }

        User receiver = userRepository.findByUsernameOrEmail(request.recipientIdentifier().trim())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Recipient user '" + request.recipientIdentifier().trim() + "' not found."));

        if (receiver.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidFinancialOperationException("Recipient account is not active.");
        }
        if (receiver.getId().equals(senderUserId)) {
            throw new InvalidFinancialOperationException("You cannot transfer money to yourself.");
        }

        // Lock wallets in deterministic ascending user ID order to avoid deadlocks under concurrent transfers.
        Wallet firstLock = walletRepository.findByUserIdForUpdate(Math.min(senderUserId, receiver.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found."));
        Wallet secondLock = walletRepository.findByUserIdForUpdate(Math.max(senderUserId, receiver.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found."));

        Wallet senderWallet = firstLock.getUser().getId().equals(senderUserId) ? firstLock : secondLock;
        Wallet receiverWallet = firstLock.getUser().getId().equals(receiver.getId()) ? firstLock : secondLock;
        User sender = senderWallet.getUser();

        PeerTransferOperation operation = new PeerTransferOperation(
                request.amount(),
                request.note(),
                idempotencyKey
        );

        BigDecimal senderNewBalance = senderWallet.debit(operation.getAmount());
        BigDecimal receiverNewBalance = receiverWallet.credit(operation.getAmount());

        walletRepository.save(senderWallet);
        walletRepository.save(receiverWallet);

        WalletTransaction ledgerEntry = operation.createLedgerEntry(
                senderWallet,
                sender,
                receiver,
                null,
                null,
                null,
                senderNewBalance,
                receiverNewBalance
        );
        ledgerEntry = transactionRepository.save(ledgerEntry);

        notificationService.createNotification(
                sender,
                "Money Sent",
                "Sent ₹" + operation.getAmount().toPlainString() + " to " + receiver.getFullName()
                        + " (@" + receiver.getUsername() + ").",
                NotificationType.TRANSFER,
                ledgerEntry.getId()
        );
        notificationService.createNotification(
                receiver,
                "Money Received",
                "Received ₹" + operation.getAmount().toPlainString() + " from " + sender.getFullName()
                        + " (@" + sender.getUsername() + ").",
                NotificationType.TRANSFER,
                ledgerEntry.getId()
        );

        return txMapper.toDto(ledgerEntry, senderUserId);
    }

    private String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        return key.trim();
    }
}
