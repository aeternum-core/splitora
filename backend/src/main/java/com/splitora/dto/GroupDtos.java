package com.splitora.dto;

import com.splitora.entity.enums.GroupRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class GroupDtos {

    private GroupDtos() {
    }

    public record CreateGroupRequest(
            @NotBlank(message = "Group name is required.")
            @Size(min = 2, max = 120, message = "Group name must be between 2 and 120 characters.")
            String name,

            @Size(max = 500, message = "Description must be at most 500 characters.")
            String description,

            List<String> memberIdentifiers
    ) {
    }

    public record UpdateGroupRequest(
            @NotBlank(message = "Group name is required.")
            @Size(min = 2, max = 120, message = "Group name must be between 2 and 120 characters.")
            String name,

            @Size(max = 500, message = "Description must be at most 500 characters.")
            String description
    ) {
    }

    public record AddMemberRequest(
            @NotBlank(message = "Username or email is required.")
            String identifier
    ) {
    }

    public record GroupMemberDto(
            Long userId,
            String fullName,
            String username,
            String email,
            String avatarColor,
            GroupRole role,
            boolean active,
            BigDecimal netBalance,
            Instant joinedAt
    ) {
    }

    public record GroupSummaryResponse(
            Long id,
            String name,
            String description,
            Long createdByUserId,
            String createdByName,
            int activeMemberCount,
            BigDecimal totalExpenses,
            BigDecimal currentUserNetBalance,
            int suggestedTransferCount,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record GroupDetailResponse(
            Long id,
            String name,
            String description,
            Long createdByUserId,
            String createdByName,
            GroupRole currentUserRole,
            BigDecimal totalExpenses,
            List<GroupMemberDto> members,
            DebtAndSettlementDtos.GroupDebtSummaryResponse debtSummary,
            List<ExpenseDtos.ExpenseResponse> expenses,
            List<DebtAndSettlementDtos.SettlementResponse> settlements,
            Instant createdAt,
            Instant updatedAt
    ) {
    }
}
