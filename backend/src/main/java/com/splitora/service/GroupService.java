package com.splitora.service;

import com.splitora.algorithm.DebtCalculatorService;
import com.splitora.algorithm.DebtSimplificationAlgorithm;
import com.splitora.dto.DebtAndSettlementDtos.GroupDebtSummaryResponse;
import com.splitora.dto.DebtAndSettlementDtos.MemberBalanceDto;
import com.splitora.dto.DebtAndSettlementDtos.SettlementResponse;
import com.splitora.dto.DebtAndSettlementDtos.SuggestedTransferDto;
import com.splitora.dto.ExpenseDtos.ExpenseParticipantDto;
import com.splitora.dto.ExpenseDtos.ExpenseResponse;
import com.splitora.dto.GroupDtos.*;
import com.splitora.entity.*;
import com.splitora.entity.enums.AccountStatus;
import com.splitora.entity.enums.ExpenseStatus;
import com.splitora.entity.enums.GroupRole;
import com.splitora.entity.enums.NotificationType;
import com.splitora.entity.enums.SettlementStatus;
import com.splitora.exception.DuplicateResourceException;
import com.splitora.exception.InvalidFinancialOperationException;
import com.splitora.exception.ResourceNotFoundException;
import com.splitora.exception.UnauthorizedAccessException;
import com.splitora.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class GroupService {

    private final ExpenseGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final SettlementRepository settlementRepository;
    private final DebtCalculatorService debtCalculatorService;
    private final NotificationService notificationService;

    public GroupService(
            ExpenseGroupRepository groupRepository,
            GroupMemberRepository memberRepository,
            UserRepository userRepository,
            ExpenseRepository expenseRepository,
            SettlementRepository settlementRepository,
            DebtCalculatorService debtCalculatorService,
            NotificationService notificationService
    ) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.expenseRepository = expenseRepository;
        this.settlementRepository = settlementRepository;
        this.debtCalculatorService = debtCalculatorService;
        this.notificationService = notificationService;
    }

    @Transactional
    public GroupDetailResponse createGroup(Long creatorId, CreateGroupRequest request) {
        User creator = userRepository.findById(creatorId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        ExpenseGroup group = new ExpenseGroup(
                request.name().trim(),
                request.description() != null ? request.description().trim() : null,
                creator
        );
        group = groupRepository.save(group);

        memberRepository.save(new GroupMember(group, creator, GroupRole.OWNER));

        if (request.memberIdentifiers() != null) {
            Set<Long> addedIds = new HashSet<>();
            addedIds.add(creator.getId());
            for (String rawIdentifier : request.memberIdentifiers()) {
                if (rawIdentifier == null || rawIdentifier.isBlank()) {
                    continue;
                }
                User memberUser = userRepository.findByUsernameOrEmail(rawIdentifier.trim())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Member '" + rawIdentifier.trim() + "' not found."));
                if (memberUser.getStatus() != AccountStatus.ACTIVE) {
                    throw new InvalidFinancialOperationException(
                            "User @" + memberUser.getUsername() + " is not active.");
                }
                if (addedIds.add(memberUser.getId())) {
                    memberRepository.save(new GroupMember(group, memberUser, GroupRole.MEMBER));
                    notificationService.createNotification(
                            memberUser,
                            "Added to Group",
                            creator.getFullName() + " added you to \"" + group.getName() + "\".",
                            NotificationType.GROUP,
                            group.getId()
                    );
                }
            }
        }

        return getGroupDetail(creatorId, group.getId());
    }

    @Transactional(readOnly = true)
    public List<GroupSummaryResponse> listUserGroups(Long userId) {
        List<ExpenseGroup> groups = groupRepository.findActiveGroupsForUser(userId);
        List<GroupSummaryResponse> result = new ArrayList<>(groups.size());

        for (ExpenseGroup group : groups) {
            List<GroupMember> allMembers = memberRepository.findAllByGroupIdWithUser(group.getId());
            int activeCount = (int) allMembers.stream().filter(GroupMember::isActive).count();

            List<Expense> activeExpenses = expenseRepository.findByGroupIdAndStatusWithDetails(
                    group.getId(), ExpenseStatus.ACTIVE);
            List<Settlement> completedSettlements = settlementRepository.findByGroupIdAndStatusWithUsers(
                    group.getId(), SettlementStatus.COMPLETED);

            BigDecimal totalExpenses = activeExpenses.stream()
                    .map(Expense::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);

            Set<Long> memberIds = collectAllMemberIds(allMembers, activeExpenses, completedSettlements);
            Map<Long, BigDecimal> netBalances = debtCalculatorService.calculateNetBalances(
                    memberIds, activeExpenses, completedSettlements);
            DebtSimplificationAlgorithm.DebtSimplificationResult simplification =
                    debtCalculatorService.simplify(netBalances);

            BigDecimal currentUserNet = netBalances.getOrDefault(userId, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));

            result.add(new GroupSummaryResponse(
                    group.getId(),
                    group.getName(),
                    group.getDescription(),
                    group.getCreatedBy().getId(),
                    group.getCreatedBy().getFullName(),
                    activeCount,
                    totalExpenses,
                    currentUserNet,
                    simplification.transfers().size(),
                    group.getCreatedAt(),
                    group.getUpdatedAt()
            ));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public GroupDetailResponse getGroupDetail(Long currentUserId, Long groupId) {
        ExpenseGroup group = getGroupAndAssertActiveMember(currentUserId, groupId);

        List<GroupMember> allMembers = memberRepository.findAllByGroupIdWithUser(groupId);
        GroupMember currentMembership = allMembers.stream()
                .filter(gm -> gm.getUser().getId().equals(currentUserId) && gm.isActive())
                .findFirst()
                .orElseThrow(() -> new UnauthorizedAccessException("You are not an active member of this group."));

        List<Expense> allExpenses = expenseRepository.findAllByGroupIdWithDetails(groupId);
        List<Expense> activeExpenses = allExpenses.stream()
                .filter(e -> e.getStatus() == ExpenseStatus.ACTIVE)
                .toList();

        List<Settlement> allSettlements = settlementRepository.findByGroupIdWithUsers(groupId);
        List<Settlement> completedSettlements = allSettlements.stream()
                .filter(s -> s.getStatus() == SettlementStatus.COMPLETED)
                .toList();

        GroupDebtSummaryResponse debtSummary = buildDebtSummary(group, allMembers, activeExpenses, completedSettlements);
        Map<Long, BigDecimal> netMap = new HashMap<>();
        debtSummary.memberBalances().forEach(b -> netMap.put(b.userId(), b.netBalance()));

        List<GroupMemberDto> memberDtos = allMembers.stream()
                .filter(gm -> gm.isActive() || netMap.getOrDefault(gm.getUser().getId(), BigDecimal.ZERO).compareTo(BigDecimal.ZERO) != 0)
                .map(gm -> new GroupMemberDto(
                        gm.getUser().getId(),
                        gm.getUser().getFullName(),
                        gm.getUser().getUsername(),
                        gm.getUser().getEmail(),
                        gm.getUser().getAvatarColor(),
                        gm.getRole(),
                        gm.isActive(),
                        netMap.getOrDefault(gm.getUser().getId(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)),
                        gm.getJoinedAt()
                ))
                .toList();

        BigDecimal totalActiveExpenses = activeExpenses.stream()
                .map(Expense::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        List<ExpenseResponse> expenseDtos = allExpenses.stream().map(this::toExpenseDto).toList();
        List<SettlementResponse> settlementDtos = allSettlements.stream().map(this::toSettlementDto).toList();

        return new GroupDetailResponse(
                group.getId(),
                group.getName(),
                group.getDescription(),
                group.getCreatedBy().getId(),
                group.getCreatedBy().getFullName(),
                currentMembership.getRole(),
                totalActiveExpenses,
                memberDtos,
                debtSummary,
                expenseDtos,
                settlementDtos,
                group.getCreatedAt(),
                group.getUpdatedAt()
        );
    }

    @Transactional
    public GroupDetailResponse updateGroup(Long currentUserId, Long groupId, UpdateGroupRequest request) {
        ExpenseGroup group = getGroupAndAssertOwner(currentUserId, groupId);
        group.setName(request.name().trim());
        group.setDescription(request.description() != null ? request.description().trim() : null);
        groupRepository.save(group);
        return getGroupDetail(currentUserId, groupId);
    }

    @Transactional
    public GroupDetailResponse addMember(Long currentUserId, Long groupId, AddMemberRequest request) {
        ExpenseGroup group = getGroupAndAssertActiveMember(currentUserId, groupId);
        User adder = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        User targetUser = userRepository.findByUsernameOrEmail(request.identifier().trim())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + request.identifier().trim() + "' not found."));
        if (targetUser.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidFinancialOperationException("Target user account is inactive.");
        }

        Optional<GroupMember> existingOpt = memberRepository.findByGroupIdAndUserId(groupId, targetUser.getId());
        if (existingOpt.isPresent()) {
            GroupMember existing = existingOpt.get();
            if (existing.isActive()) {
                throw new DuplicateResourceException(
                        "@" + targetUser.getUsername() + " is already an active member of this group.");
            }
            existing.reactivate(GroupRole.MEMBER);
            memberRepository.save(existing);
        } else {
            memberRepository.save(new GroupMember(group, targetUser, GroupRole.MEMBER));
        }

        notificationService.createNotification(
                targetUser,
                "Added to Group",
                adder.getFullName() + " added you to \"" + group.getName() + "\".",
                NotificationType.GROUP,
                group.getId()
        );

        return getGroupDetail(currentUserId, groupId);
    }

    @Transactional
    public GroupDetailResponse removeMember(Long currentUserId, Long groupId, Long targetUserId) {
        ExpenseGroup group = getGroupAndAssertActiveMember(currentUserId, groupId);
        GroupMember requester = memberRepository.findByGroupIdAndUserId(groupId, currentUserId)
                .orElseThrow(() -> new UnauthorizedAccessException("Not a group member."));

        boolean selfRemoval = currentUserId.equals(targetUserId);
        if (!selfRemoval && requester.getRole() != GroupRole.OWNER) {
            throw new UnauthorizedAccessException("Only the group owner can remove other members.");
        }

        GroupMember targetMembership = memberRepository.findByGroupIdAndUserId(groupId, targetUserId)
                .filter(GroupMember::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Active group member not found."));

        if (targetMembership.getRole() == GroupRole.OWNER) {
            long activeCount = memberRepository.countByGroupIdAndActiveTrue(groupId);
            if (activeCount <= 1 || !selfRemoval) {
                throw new InvalidFinancialOperationException("The group owner cannot be removed while the group is active.");
            }
            throw new InvalidFinancialOperationException("Group owner cannot leave without transferring ownership.");
        }

        GroupDebtSummaryResponse debtSummary = getGroupDebtSummary(currentUserId, groupId);
        BigDecimal targetNet = debtSummary.memberBalances().stream()
                .filter(b -> b.userId().equals(targetUserId))
                .map(MemberBalanceDto::netBalance)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        if (targetNet.compareTo(BigDecimal.ZERO) != 0) {
            throw new InvalidFinancialOperationException(
                    "Cannot remove @" + targetMembership.getUser().getUsername()
                            + " while they have an unsettled balance of ₹" + targetNet.abs().toPlainString() + ".");
        }

        targetMembership.deactivate();
        memberRepository.save(targetMembership);
        return getGroupDetail(currentUserId, groupId);
    }

    @Transactional(readOnly = true)
    public GroupDebtSummaryResponse getGroupDebtSummary(Long currentUserId, Long groupId) {
        ExpenseGroup group = getGroupAndAssertActiveMember(currentUserId, groupId);
        List<GroupMember> allMembers = memberRepository.findAllByGroupIdWithUser(groupId);
        List<Expense> activeExpenses = expenseRepository.findByGroupIdAndStatusWithDetails(
                groupId, ExpenseStatus.ACTIVE);
        List<Settlement> completedSettlements = settlementRepository.findByGroupIdAndStatusWithUsers(
                groupId, SettlementStatus.COMPLETED);
        return buildDebtSummary(group, allMembers, activeExpenses, completedSettlements);
    }

    public GroupDebtSummaryResponse buildDebtSummary(
            ExpenseGroup group,
            List<GroupMember> allMembers,
            List<Expense> activeExpenses,
            List<Settlement> completedSettlements
    ) {
        Map<Long, User> userById = new LinkedHashMap<>();
        Map<Long, Boolean> activeMap = new HashMap<>();

        for (GroupMember gm : allMembers) {
            userById.put(gm.getUser().getId(), gm.getUser());
            activeMap.put(gm.getUser().getId(), gm.isActive());
        }
        for (Expense e : activeExpenses) {
            userById.putIfAbsent(e.getPaidByUser().getId(), e.getPaidByUser());
            e.getParticipants().forEach(p -> userById.putIfAbsent(p.getUser().getId(), p.getUser()));
        }
        for (Settlement s : completedSettlements) {
            userById.putIfAbsent(s.getPayer().getId(), s.getPayer());
            userById.putIfAbsent(s.getReceiver().getId(), s.getReceiver());
        }

        Map<Long, BigDecimal> netBalances = debtCalculatorService.calculateNetBalances(
                userById.keySet(), activeExpenses, completedSettlements);
        DebtSimplificationAlgorithm.DebtSimplificationResult simplification =
                debtCalculatorService.simplify(netBalances);

        BigDecimal totalOwed = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalReceivable = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal checksum = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        List<MemberBalanceDto> balanceDtos = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : netBalances.entrySet()) {
            User u = userById.get(entry.getKey());
            BigDecimal net = entry.getValue();
            checksum = checksum.add(net);
            String position;
            if (net.compareTo(BigDecimal.ZERO) > 0) {
                position = "CREDITOR";
                totalReceivable = totalReceivable.add(net);
            } else if (net.compareTo(BigDecimal.ZERO) < 0) {
                position = "DEBTOR";
                totalOwed = totalOwed.add(net.abs());
            } else {
                position = "SETTLED";
            }

            boolean active = activeMap.getOrDefault(u.getId(), false);
            if (active || net.compareTo(BigDecimal.ZERO) != 0) {
                balanceDtos.add(new MemberBalanceDto(
                        u.getId(),
                        u.getFullName(),
                        u.getUsername(),
                        u.getAvatarColor(),
                        active,
                        net,
                        position
                ));
            }
        }

        List<SuggestedTransferDto> suggestedDtos = simplification.transfers().stream()
                .map(t -> {
                    User from = userById.get(t.fromUserId());
                    User to = userById.get(t.toUserId());
                    return new SuggestedTransferDto(
                            from.getId(),
                            from.getFullName(),
                            from.getUsername(),
                            to.getId(),
                            to.getFullName(),
                            to.getUsername(),
                            t.amount()
                    );
                })
                .toList();

        return new GroupDebtSummaryResponse(
                group.getId(),
                group.getName(),
                totalOwed,
                totalReceivable,
                checksum,
                suggestedDtos.size(),
                suggestedDtos.isEmpty(),
                simplification.algorithmName(),
                simplification.guaranteedMinimumTransfers(),
                simplification.description(),
                balanceDtos,
                suggestedDtos
        );
    }

    public ExpenseGroup getGroupAndAssertActiveMember(Long userId, Long groupId) {
        ExpenseGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found."));
        if (group.isArchived()) {
            throw new ResourceNotFoundException("Group is archived.");
        }
        if (!memberRepository.existsByGroupIdAndUserIdAndActiveTrue(groupId, userId)) {
            throw new UnauthorizedAccessException("You do not have access to this group.");
        }
        return group;
    }

    public ExpenseGroup getGroupAndAssertOwner(Long userId, Long groupId) {
        ExpenseGroup group = getGroupAndAssertActiveMember(userId, groupId);
        GroupMember member = memberRepository.findByGroupIdAndUserId(groupId, userId)
                .orElseThrow(() -> new UnauthorizedAccessException("Membership not found."));
        if (member.getRole() != GroupRole.OWNER) {
            throw new UnauthorizedAccessException("Only the group owner can perform this action.");
        }
        return group;
    }

    public ExpenseResponse toExpenseDto(Expense expense) {
        List<ExpenseParticipantDto> participantDtos = expense.getParticipants().stream()
                .map(p -> new ExpenseParticipantDto(
                        p.getUser().getId(),
                        p.getUser().getFullName(),
                        p.getUser().getUsername(),
                        p.getUser().getAvatarColor(),
                        p.getShareAmount(),
                        p.getSharePercentage()
                ))
                .toList();

        return new ExpenseResponse(
                expense.getId(),
                expense.getGroup().getId(),
                expense.getGroup().getName(),
                expense.getPaidByUser().getId(),
                expense.getPaidByUser().getFullName(),
                expense.getPaidByUser().getUsername(),
                expense.getCreatedByUser().getId(),
                expense.getDescription(),
                expense.getCategory(),
                expense.getTotalAmount(),
                expense.getSplitMethod(),
                expense.getStatus(),
                expense.getReversedByExpenseId(),
                expense.getExpenseDate(),
                expense.getCreatedAt(),
                participantDtos
        );
    }

    public SettlementResponse toSettlementDto(Settlement s) {
        return new SettlementResponse(
                s.getId(),
                s.getGroup().getId(),
                s.getGroup().getName(),
                s.getPayer().getId(),
                s.getPayer().getFullName(),
                s.getPayer().getUsername(),
                s.getReceiver().getId(),
                s.getReceiver().getFullName(),
                s.getReceiver().getUsername(),
                s.getAmount(),
                s.getPaymentMethod(),
                s.getStatus(),
                s.getReferenceCode(),
                s.getNote(),
                s.getSettledAt(),
                s.getCreatedAt()
        );
    }

    private Set<Long> collectAllMemberIds(
            List<GroupMember> members,
            List<Expense> expenses,
            List<Settlement> settlements
    ) {
        Set<Long> ids = new LinkedHashSet<>();
        members.forEach(m -> ids.add(m.getUser().getId()));
        expenses.forEach(e -> {
            ids.add(e.getPaidByUser().getId());
            e.getParticipants().forEach(p -> ids.add(p.getUser().getId()));
        });
        settlements.forEach(s -> {
            ids.add(s.getPayer().getId());
            ids.add(s.getReceiver().getId());
        });
        return ids;
    }
}
