package com.example.server.controllers;

import java.util.List;
import java.util.UUID;

import com.example.server.access.dto.AccessRequestResponse;
import com.example.server.access.dto.BranchProtectionResponse;
import com.example.server.access.dto.CreateGroupRequest;
import com.example.server.access.dto.AddGroupMemberRequest;
import com.example.server.access.dto.AccessRequestDecisionRequest;
import com.example.server.access.dto.DocumentAccessUserResponse;
import com.example.server.access.dto.GroupMemberResponse;
import com.example.server.access.dto.GroupResponse;
import com.example.server.access.dto.GroupUserResponse;
import com.example.server.access.dto.OwnAccessResponse;
import com.example.server.access.dto.RenameGroupRequest;
import com.example.server.access.dto.AccessRequestCreateRequest;
import com.example.server.access.dto.SetBranchApproverGroupsRequest;
import com.example.server.access.dto.SetDocumentUserRoleRequest;
import com.example.server.access.dto.SetGroupRoleRequest;
import com.example.server.audit.Audited;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.services.AccessService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/access")
public class AccessController {
	private final AccessService accessService;

	public AccessController(AccessService accessService) {
		this.accessService = accessService;
	}

	@PostMapping("/authorize")
	public void authorizeAction() {
		accessService.authorizeAction();
	}

	@PostMapping("/permissions/require")
	public void requirePermission() {
		accessService.requirePermission();
	}

	@GetMapping("/documents/{documentId}/groups")
	public List<GroupResponse> getGroups(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId) {
		return accessService.getGroups(userId, documentId);
	}

	@GetMapping("/documents/{documentId}/users")
	public List<DocumentAccessUserResponse> getDocumentUsers(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId) {
		return accessService.getDocumentUsers(userId, documentId);
	}

	@PutMapping("/documents/{documentId}/users/{targetUserId}/role")
	@Audited(AuditAction.ROLE_CHANGE)
	public DocumentAccessUserResponse setDocumentUserRole(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID targetUserId,
			@RequestBody SetDocumentUserRoleRequest request) {
		return accessService.setDocumentUserRole(userId, documentId, targetUserId, request);
	}

	@DeleteMapping("/documents/{documentId}/users/{targetUserId}/role")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Audited(AuditAction.ROLE_CHANGE)
	public void removeDocumentUserRole(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID targetUserId) {
		accessService.removeDocumentUserRole(userId, documentId, targetUserId);
	}

	@PostMapping("/documents/{documentId}/groups")
	@ResponseStatus(HttpStatus.CREATED)
	@Audited(AuditAction.GROUP_CHANGE)
	public GroupResponse createGroup(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@RequestBody CreateGroupRequest request) {
		return accessService.createGroup(userId, documentId, request);
	}

	@PutMapping("/documents/{documentId}/groups/{groupId}")
	@Audited(AuditAction.GROUP_CHANGE)
	public GroupResponse renameGroup(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID groupId,
			@RequestBody RenameGroupRequest request) {
		return accessService.renameGroup(userId, documentId, groupId, request);
	}

	@PutMapping("/documents/{documentId}/groups/{groupId}/role")
	@Audited(AuditAction.ROLE_CHANGE)
	public GroupResponse setGroupRole(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID groupId,
			@RequestBody SetGroupRoleRequest request) {
		return accessService.setGroupRole(userId, documentId, groupId, request);
	}

	@DeleteMapping("/documents/{documentId}/groups/{groupId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Audited(AuditAction.GROUP_CHANGE)
	public void deleteGroup(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID groupId) {
		accessService.deleteGroup(userId, documentId, groupId);
	}

	@GetMapping("/documents/{documentId}/groups/{groupId}/users/search")
	public List<GroupUserResponse> searchGroupUsers(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID groupId,
			@RequestParam String query) {
		return accessService.searchGroupUsers(userId, documentId, groupId, query);
	}

	@GetMapping("/documents/{documentId}/groups/{groupId}/members")
	public List<GroupMemberResponse> getGroupMembers(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID groupId) {
		return accessService.getGroupMembers(userId, documentId, groupId);
	}

	@PostMapping("/documents/{documentId}/groups/{groupId}/members")
	@ResponseStatus(HttpStatus.CREATED)
	@Audited(AuditAction.MEMBERSHIP_CHANGE)
	public GroupMemberResponse addGroupMemberByEmail(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID groupId,
			@RequestBody AddGroupMemberRequest request) {
		return accessService.addGroupMemberByEmail(userId, documentId, groupId, request);
	}

	@DeleteMapping("/documents/{documentId}/groups/{groupId}/members/{memberId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Audited(AuditAction.MEMBERSHIP_CHANGE)
	public void removeGroupMember(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID groupId,
			@PathVariable UUID memberId) {
		accessService.removeGroupMember(userId, documentId, groupId, memberId);
	}

	@GetMapping("/documents/assert-access")
	public void assertDocumentAccess() {
		accessService.assertDocumentAccess();
	}

	@GetMapping("/actions/allowed")
	public void canPerformAction() {
		accessService.canPerformAction();
	}

	@PutMapping("/branch-approver-groups")
	@Audited(AuditAction.GATE_CHANGE)
	public BranchProtectionResponse setBranchApproverGroups(
			@AuthenticationPrincipal UUID userId,
			@RequestBody SetBranchApproverGroupsRequest request) {
		return accessService.setBranchApproverGroups(userId, request);
	}

	@GetMapping("/permissions/combined")
	public void resolveCombinedPermissions() {
		accessService.resolveCombinedPermissions();
	}

	@PostMapping("/administrators/assert-not-last")
	public void assertNotLastAdministrator() {
		accessService.assertNotLastAdministrator();
	}

	@GetMapping("/documents/{documentId}/requests/own")
	public OwnAccessResponse getOwnAccess(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId) {
		return accessService.getOwnAccess(userId, documentId);
	}

	@PostMapping("/documents/{documentId}/requests")
	@ResponseStatus(HttpStatus.CREATED)
	public AccessRequestResponse requestDocumentAccess(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@RequestBody AccessRequestCreateRequest request) {
		return accessService.requestDocumentAccess(userId, documentId, request);
	}

	@GetMapping("/documents/{documentId}/requests")
	public List<AccessRequestResponse> getAccessRequests(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId) {
		return accessService.getAccessRequests(userId, documentId);
	}

	@PutMapping("/documents/{documentId}/requests/{requestId}/decision")
	@Audited(AuditAction.ACCESS_REQUEST)
	public AccessRequestResponse decideAccessRequest(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID requestId,
			@RequestBody AccessRequestDecisionRequest request) {
		return accessService.decideAccessRequest(userId, documentId, requestId, request);
	}

	@GetMapping("/permissions/effective")
	public DocumentAccessUserResponse getEffectivePermissions(
			@AuthenticationPrincipal UUID userId,
			@RequestParam UUID documentId,
			@RequestParam UUID targetUserId) {
		return accessService.getEffectivePermissions(userId, documentId, targetUserId);
	}
}
