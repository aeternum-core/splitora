package com.splitora.repository;

import com.splitora.entity.WalletTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WalletTransactionRepository
        extends JpaRepository<WalletTransaction, Long>, JpaSpecificationExecutor<WalletTransaction> {

    Optional<WalletTransaction> findByIdempotencyKey(String idempotencyKey);

    @Query("""
            SELECT wt FROM WalletTransaction wt
            LEFT JOIN FETCH wt.sender
            LEFT JOIN FETCH wt.receiver
            LEFT JOIN FETCH wt.group
            WHERE wt.sender.id = :userId
               OR wt.receiver.id = :userId
               OR wt.group.id IN (
                   SELECT gm.group.id FROM GroupMember gm WHERE gm.user.id = :userId AND gm.active = true
               )
            ORDER BY wt.createdAt DESC, wt.id DESC
            """)
    List<WalletTransaction> findAllUserLedgerEntries(@Param("userId") Long userId);

    @Query(
            value = """
                    SELECT wt FROM WalletTransaction wt
                    LEFT JOIN FETCH wt.sender
                    LEFT JOIN FETCH wt.receiver
                    LEFT JOIN FETCH wt.group
                    WHERE (wt.sender.id = :userId OR wt.receiver.id = :userId)
                      AND wt.transactionType IN (
                          com.splitora.entity.enums.TransactionType.WALLET_FUNDING,
                          com.splitora.entity.enums.TransactionType.PEER_TRANSFER,
                          com.splitora.entity.enums.TransactionType.SETTLEMENT_PAYMENT
                      )
                    """,
            countQuery = """
                    SELECT COUNT(wt) FROM WalletTransaction wt
                    WHERE (wt.sender.id = :userId OR wt.receiver.id = :userId)
                      AND wt.transactionType IN (
                          com.splitora.entity.enums.TransactionType.WALLET_FUNDING,
                          com.splitora.entity.enums.TransactionType.PEER_TRANSFER,
                          com.splitora.entity.enums.TransactionType.SETTLEMENT_PAYMENT
                      )
                    """
    )
    Page<WalletTransaction> findWalletActivityForUser(@Param("userId") Long userId, Pageable pageable);
}
