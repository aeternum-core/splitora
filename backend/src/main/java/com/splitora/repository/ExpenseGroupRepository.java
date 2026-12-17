package com.splitora.repository;

import com.splitora.entity.ExpenseGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ExpenseGroupRepository extends JpaRepository<ExpenseGroup, Long> {

    @Query("""
            SELECT DISTINCT g FROM ExpenseGroup g
            JOIN GroupMember gm ON gm.group.id = g.id
            WHERE gm.user.id = :userId AND gm.active = true AND g.archived = false
            ORDER BY g.updatedAt DESC
            """)
    List<ExpenseGroup> findActiveGroupsForUser(@Param("userId") Long userId);
}
