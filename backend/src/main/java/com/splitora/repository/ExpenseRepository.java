package com.splitora.repository;

import com.splitora.entity.Expense;
import com.splitora.entity.enums.ExpenseStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    Optional<Expense> findByIdempotencyKey(String idempotencyKey);

    @Query("""
            SELECT DISTINCT e FROM Expense e
            JOIN FETCH e.paidByUser
            JOIN FETCH e.createdByUser
            LEFT JOIN FETCH e.participants p
            LEFT JOIN FETCH p.user
            WHERE e.group.id = :groupId
            ORDER BY e.expenseDate DESC, e.id DESC
            """)
    List<Expense> findAllByGroupIdWithDetails(@Param("groupId") Long groupId);

    @Query("""
            SELECT DISTINCT e FROM Expense e
            JOIN FETCH e.paidByUser
            LEFT JOIN FETCH e.participants p
            LEFT JOIN FETCH p.user
            WHERE e.group.id = :groupId AND e.status = :status
            ORDER BY e.expenseDate DESC, e.id DESC
            """)
    List<Expense> findByGroupIdAndStatusWithDetails(
            @Param("groupId") Long groupId,
            @Param("status") ExpenseStatus status
    );

    @Query("""
            SELECT DISTINCT e FROM Expense e
            JOIN FETCH e.group g
            JOIN FETCH e.paidByUser
            LEFT JOIN FETCH e.participants p
            LEFT JOIN FETCH p.user
            WHERE g.id IN (
                SELECT gm.group.id FROM GroupMember gm WHERE gm.user.id = :userId AND gm.active = true
            )
            ORDER BY e.expenseDate DESC, e.id DESC
            """)
    List<Expense> findAllAccessibleByUser(@Param("userId") Long userId);
}
