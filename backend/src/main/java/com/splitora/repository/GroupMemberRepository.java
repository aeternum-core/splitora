package com.splitora.repository;

import com.splitora.entity.GroupMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

    @Query("""
            SELECT gm FROM GroupMember gm
            JOIN FETCH gm.user u
            WHERE gm.group.id = :groupId
            ORDER BY gm.joinedAt ASC
            """)
    List<GroupMember> findAllByGroupIdWithUser(@Param("groupId") Long groupId);

    @Query("""
            SELECT gm FROM GroupMember gm
            JOIN FETCH gm.user u
            WHERE gm.group.id = :groupId AND gm.active = true
            ORDER BY gm.joinedAt ASC
            """)
    List<GroupMember> findActiveByGroupIdWithUser(@Param("groupId") Long groupId);

    Optional<GroupMember> findByGroupIdAndUserId(Long groupId, Long userId);

    boolean existsByGroupIdAndUserIdAndActiveTrue(Long groupId, Long userId);

    long countByGroupIdAndActiveTrue(Long groupId);
}
