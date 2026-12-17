package com.splitora.repository;

import com.splitora.entity.Settlement;
import com.splitora.entity.enums.SettlementStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SettlementRepository extends JpaRepository<Settlement, Long> {

    Optional<Settlement> findByIdempotencyKey(String idempotencyKey);

    @Query("""
            SELECT s FROM Settlement s
            JOIN FETCH s.group g
            JOIN FETCH s.payer p
            JOIN FETCH s.receiver r
            WHERE s.group.id = :groupId
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<Settlement> findByGroupIdWithUsers(@Param("groupId") Long groupId);

    @Query("""
            SELECT s FROM Settlement s
            JOIN FETCH s.payer p
            JOIN FETCH s.receiver r
            WHERE s.group.id = :groupId AND s.status = :status
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<Settlement> findByGroupIdAndStatusWithUsers(
            @Param("groupId") Long groupId,
            @Param("status") SettlementStatus status
    );

    @Query("""
            SELECT s FROM Settlement s
            JOIN FETCH s.group g
            JOIN FETCH s.payer p
            JOIN FETCH s.receiver r
            WHERE s.payer.id = :userId OR s.receiver.id = :userId
               OR g.id IN (
                   SELECT gm.group.id FROM GroupMember gm WHERE gm.user.id = :userId AND gm.active = true
               )
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<Settlement> findAllAccessibleByUser(@Param("userId") Long userId);
}
