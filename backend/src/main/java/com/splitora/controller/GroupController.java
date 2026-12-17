package com.splitora.controller;

import com.splitora.dto.DebtAndSettlementDtos.GroupDebtSummaryResponse;
import com.splitora.dto.GroupDtos.*;
import com.splitora.security.SecurityUtils;
import com.splitora.service.GroupService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private final GroupService groupService;
    private final SecurityUtils securityUtils;

    public GroupController(GroupService groupService, SecurityUtils securityUtils) {
        this.groupService = groupService;
        this.securityUtils = securityUtils;
    }

    @PostMapping
    public ResponseEntity<GroupDetailResponse> createGroup(@Valid @RequestBody CreateGroupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groupService.createGroup(securityUtils.getCurrentUserId(), request));
    }

    @GetMapping
    public ResponseEntity<List<GroupSummaryResponse>> listGroups() {
        return ResponseEntity.ok(groupService.listUserGroups(securityUtils.getCurrentUserId()));
    }

    @GetMapping("/{groupId}")
    public ResponseEntity<GroupDetailResponse> getGroup(@PathVariable Long groupId) {
        return ResponseEntity.ok(groupService.getGroupDetail(securityUtils.getCurrentUserId(), groupId));
    }

    @PutMapping("/{groupId}")
    public ResponseEntity<GroupDetailResponse> updateGroup(
            @PathVariable Long groupId,
            @Valid @RequestBody UpdateGroupRequest request
    ) {
        return ResponseEntity.ok(groupService.updateGroup(securityUtils.getCurrentUserId(), groupId, request));
    }

    @PostMapping("/{groupId}/members")
    public ResponseEntity<GroupDetailResponse> addMember(
            @PathVariable Long groupId,
            @Valid @RequestBody AddMemberRequest request
    ) {
        return ResponseEntity.ok(groupService.addMember(securityUtils.getCurrentUserId(), groupId, request));
    }

    @DeleteMapping("/{groupId}/members/{userId}")
    public ResponseEntity<GroupDetailResponse> removeMember(
            @PathVariable Long groupId,
            @PathVariable Long userId
    ) {
        return ResponseEntity.ok(groupService.removeMember(securityUtils.getCurrentUserId(), groupId, userId));
    }

    @GetMapping("/{groupId}/debts")
    public ResponseEntity<GroupDebtSummaryResponse> getGroupDebts(@PathVariable Long groupId) {
        return ResponseEntity.ok(groupService.getGroupDebtSummary(securityUtils.getCurrentUserId(), groupId));
    }
}
