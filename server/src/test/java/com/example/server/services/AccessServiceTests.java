package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import com.example.server.audit.AuditEvent;
import com.example.server.audit.AuditLog;
import com.example.server.access.dto.AccessRequestCreateRequest;
import com.example.server.access.dto.AccessRequestDecisionRequest;
import com.example.server.access.dto.CreateGroupRequest;
import com.example.server.access.dto.AddGroupMemberRequest;
import com.example.server.access.dto.DocumentAccessUserResponse;
import com.example.server.access.dto.GroupResponse;
import com.example.server.access.dto.RenameGroupRequest;
import com.example.server.access.dto.SetDocumentUserRoleRequest;
import com.example.server.access.dto.SetGroupRoleRequest;
import com.example.server.entities.AccessRequest;
import com.example.server.entities.BranchProtection;
import com.example.server.entities.Document;
import com.example.server.entities.DocumentRoleAssignment;
import com.example.server.entities.Group;
import com.example.server.entities.GroupMembership;
import com.example.server.entities.RolePermission;
import com.example.server.entities.User;
import com.example.server.entities.EntityEnums.AccessRequestStatus;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.entities.EntityEnums.Role;
import com.example.server.repositories.AccessRequestRepository;
import com.example.server.repositories.BranchProtectionRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.DocumentRoleAssignmentRepository;
import com.example.server.repositories.GroupMembershipRepository;
import com.example.server.repositories.GroupRepository;
import com.example.server.repositories.RolePermissionRepository;
import com.example.server.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AccessServiceTests {
	@Mock
	private AuditLog auditLog;
	@Mock
	private AccessRequestRepository accessRequests;
	@Mock
	private GroupRepository groups;
	@Mock
	private DocumentRepository documents;
	@Mock
	private GroupMembershipRepository memberships;
	@Mock
	private DocumentRoleAssignmentRepository roleAssignments;
	@Mock
	private RolePermissionRepository rolePermissions;
	@Mock
	private com.example.server.repositories.BranchRepository branches;
	@Mock
	private BranchProtectionRepository branchProtections;
	@Mock
	private UserRepository users;

	private AccessService service;

	@BeforeEach
	void setUp() {
		service = new AccessService(groups, documents, memberships, roleAssignments, rolePermissions, branchProtections, users, branches,
				accessRequests, auditLog);
	}

	@Test
	void documentUsersIncludeOwnerAsAdministratorWithRolePermissions() {
		UUID ownerId = UUID.randomUUID();
		UUID memberId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		Document document = new Document();
		document.setId(documentId);
		document.setOwnerId(ownerId);
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(documentId);
		group.setCreatedById(ownerId);
		User owner = new User();
		owner.setId(ownerId);
		owner.setEmail("owner@example.com");
		owner.setDisplayName("Owner");
		User member = new User();
		member.setId(memberId);
		member.setEmail("member@example.com");
		member.setDisplayName("Member");
		DocumentRoleAssignment groupRole = new DocumentRoleAssignment();
		groupRole.setDocumentId(documentId);
		groupRole.setGroupId(groupId);
		groupRole.setRole(Role.AUTHOR);
		GroupMembership membership = new GroupMembership();
		membership.setGroupId(groupId);
		membership.setUserId(memberId);
		RolePermission administratorView = new RolePermission();
		administratorView.setRole(Role.ADMINISTRATOR);
		administratorView.setPermission(Permission.VIEW);
		RolePermission authorEdit = new RolePermission();
		authorEdit.setRole(Role.AUTHOR);
		authorEdit.setPermission(Permission.EDIT);
		when(documents.existsByIdAndOwnerId(documentId, ownerId)).thenReturn(true);
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId))
				.thenReturn(java.util.List.of(group));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId))
				.thenReturn(java.util.List.of(groupRole));
		when(memberships.findAllByGroupIdOrderByAddedAtAsc(groupId)).thenReturn(java.util.List.of(membership));
		when(users.findAllById(any())).thenReturn(java.util.List.of(owner, member));
		when(rolePermissions.findAllByRoleIn(java.util.List.of(Role.ADMINISTRATOR, Role.AUTHOR)))
				.thenReturn(java.util.List.of(authorEdit, administratorView));

		java.util.List<DocumentAccessUserResponse> result = service.getDocumentUsers(ownerId, documentId);

		assertEquals(2, result.size());
		assertEquals(java.util.List.of(Role.ADMINISTRATOR), result.get(0).roles());
		assertEquals(java.util.List.of(Permission.VIEW), result.get(0).permissions());
		assertTrue(result.get(0).isOwner());
		assertEquals(java.util.List.of(Role.AUTHOR), result.get(1).roles());
		assertEquals(java.util.List.of(Permission.EDIT), result.get(1).permissions());
		assertFalse(result.get(1).isOwner());
	}

	@Test
	void complianceOfficerCanManageRulesOnlyOnAssignedDocuments() {
		UUID officerId = UUID.randomUUID();
		UUID ownerId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		Document document = new Document();
		document.setId(documentId);
		document.setOwnerId(ownerId);
		DocumentRoleAssignment complianceRole = new DocumentRoleAssignment();
		complianceRole.setDocumentId(documentId);
		complianceRole.setUserId(officerId);
		complianceRole.setRole(Role.COMPLIANCE_OFFICER);
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId))
				.thenReturn(java.util.List.of(complianceRole));

		assertDoesNotThrow(() -> service.requireComplianceManager(officerId, documentId));
	}

	@Test
	void ordinaryDocumentMemberCannotManageComplianceRules() {
		UUID memberId = UUID.randomUUID();
		UUID ownerId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		Document document = new Document();
		document.setId(documentId);
		document.setOwnerId(ownerId);
		DocumentRoleAssignment authorRole = new DocumentRoleAssignment();
		authorRole.setDocumentId(documentId);
		authorRole.setUserId(memberId);
		authorRole.setRole(Role.AUTHOR);
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId))
				.thenReturn(java.util.List.of(authorRole));
		when(groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId)).thenReturn(java.util.List.of());

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.requireComplianceManager(memberId, documentId));

		assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
	}

	@Test
	void administratorCanChangeMemberRoleAndEffectivePermissions() {
		UUID ownerId = UUID.randomUUID();
		UUID memberId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		Document document = new Document();
		document.setId(documentId);
		document.setOwnerId(ownerId);
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(documentId);
		User owner = new User();
		owner.setId(ownerId);
		owner.setEmail("owner@example.com");
		User member = new User();
		member.setId(memberId);
		member.setEmail("member@example.com");
		GroupMembership membership = new GroupMembership();
		membership.setGroupId(groupId);
		membership.setUserId(memberId);
		RolePermission administratorView = new RolePermission();
		administratorView.setRole(Role.ADMINISTRATOR);
		administratorView.setPermission(Permission.VIEW);
		RolePermission editorEdit = new RolePermission();
		editorEdit.setRole(Role.EDITOR);
		editorEdit.setPermission(Permission.EDIT);
		java.util.List<DocumentRoleAssignment> savedAssignments = new java.util.ArrayList<>();
		when(documents.existsByIdAndOwnerId(documentId, ownerId)).thenReturn(true);
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId)).thenReturn(java.util.List.of(group));
		when(memberships.existsByGroupIdAndUserId(groupId, memberId)).thenReturn(true);
		when(memberships.findAllByGroupIdOrderByAddedAtAsc(groupId)).thenReturn(java.util.List.of(membership));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId))
				.thenAnswer(invocation -> java.util.List.copyOf(savedAssignments));
		when(users.findById(memberId)).thenReturn(Optional.of(member));
		when(users.findAllById(any())).thenReturn(java.util.List.of(owner, member));
		when(rolePermissions.findAllByRoleIn(java.util.List.of(Role.ADMINISTRATOR, Role.EDITOR)))
				.thenReturn(java.util.List.of(administratorView, editorEdit));
		org.mockito.Mockito.doAnswer(invocation -> {
			savedAssignments.add(invocation.getArgument(0));
			return invocation.getArgument(0);
		}).when(roleAssignments).save(any(DocumentRoleAssignment.class));

		DocumentAccessUserResponse updated = service.setDocumentUserRole(
				ownerId,
				documentId,
				memberId,
				new SetDocumentUserRoleRequest(Role.EDITOR));

		assertEquals(java.util.List.of(Role.EDITOR), updated.roles());
		assertEquals(java.util.List.of(Role.EDITOR), updated.assignedRoles());
		assertEquals(java.util.List.of(Permission.EDIT), updated.permissions());
		verify(roleAssignments).deleteAllByDocumentIdAndUserId(documentId, memberId);
	}

	@Test
	void nonAdministratorCannotChangeMemberRole() {
		UUID memberId = UUID.randomUUID();
		UUID ownerId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		Document document = new Document();
		document.setId(documentId);
		document.setOwnerId(ownerId);
		DocumentRoleAssignment memberRole = new DocumentRoleAssignment();
		memberRole.setDocumentId(documentId);
		memberRole.setUserId(memberId);
		memberRole.setRole(Role.AUTHOR);
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId))
				.thenReturn(java.util.List.of(memberRole));
		when(groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId)).thenReturn(java.util.List.of());

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.setDocumentUserRole(
						memberId,
						documentId,
						UUID.randomUUID(),
						new SetDocumentUserRoleRequest(Role.EDITOR)));

		assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
		verify(roleAssignments, never()).deleteAllByDocumentIdAndUserId(any(), any());
	}

	@Test
	void createGroupTrimsNameAndStoresCreator() {
		UUID creatorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		when(documents.existsByIdAndOwnerId(documentId, creatorId)).thenReturn(true);
		when(groups.save(any(Group.class))).thenAnswer(invocation -> invocation.getArgument(0));

		GroupResponse response = service.createGroup(
				creatorId,
				documentId,
				new CreateGroupRequest("  Reviewers  ", null));

		ArgumentCaptor<Group> groupCaptor = ArgumentCaptor.forClass(Group.class);
		verify(groups).save(groupCaptor.capture());
		Group group = groupCaptor.getValue();
		assertEquals(documentId, group.getDocumentId());
		assertEquals("Reviewers", group.getName());
		assertEquals("", group.getDescription());
		assertEquals(creatorId, group.getCreatedById());
		assertEquals(group.getId(), response.id());
		assertEquals(documentId, response.documentId());
	}

	@Test
	void createGroupRejectsNonAdministratorDocumentMember() {
		UUID memberId = UUID.randomUUID();
		UUID ownerId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		Document document = new Document();
		document.setId(documentId);
		document.setOwnerId(ownerId);
		DocumentRoleAssignment memberRole = new DocumentRoleAssignment();
		memberRole.setDocumentId(documentId);
		memberRole.setUserId(memberId);
		memberRole.setRole(Role.AUTHOR);
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId))
				.thenReturn(java.util.List.of(memberRole));
		when(groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId)).thenReturn(java.util.List.of());

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.createGroup(memberId, documentId, new CreateGroupRequest("Editors", null)));

		assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
		verify(groups, never()).save(any(Group.class));
	}

	@Test
	void groupsAreListedOnlyForTheRequestedDocument() {
		UUID creatorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		Group group = new Group();
		group.setId(UUID.randomUUID());
		group.setDocumentId(documentId);
		group.setCreatedById(creatorId);
		group.setName("Reviewers");
		when(documents.existsByIdAndOwnerId(documentId, creatorId)).thenReturn(true);
		when(groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId))
				.thenReturn(java.util.List.of(group));

		java.util.List<GroupResponse> result = service.getGroups(creatorId, documentId);

		assertEquals(1, result.size());
		assertEquals(documentId, result.get(0).documentId());
		verify(groups).findAllByDocumentIdOrderByCreatedAtDesc(documentId);
	}

	@Test
	void memberOfAGroupWithARoleCanViewGroups() {
		UUID memberId = UUID.randomUUID();
		UUID ownerId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		Document document = new Document();
		document.setId(documentId);
		document.setOwnerId(ownerId);
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(documentId);
		group.setName("Reviewers");
		DocumentRoleAssignment groupRole = new DocumentRoleAssignment();
		groupRole.setDocumentId(documentId);
		groupRole.setGroupId(groupId);
		groupRole.setRole(Role.REVIEWER);
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId)).thenReturn(java.util.List.of(group));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId))
				.thenReturn(java.util.List.of(groupRole));
		when(memberships.existsByGroupIdAndUserId(groupId, memberId)).thenReturn(true);

		java.util.List<GroupResponse> result = service.getGroups(memberId, documentId);

		assertEquals(1, result.size());
		assertEquals(groupId, result.get(0).id());
	}

	@Test
	void groupMemberWithoutARoleHasNoDocumentAccess() {
		UUID memberId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID memberGroupId = UUID.randomUUID();
		UUID otherGroupId = UUID.randomUUID();
		Document document = new Document();
		document.setId(documentId);
		document.setOwnerId(UUID.randomUUID());
		Group memberGroup = new Group();
		memberGroup.setId(memberGroupId);
		memberGroup.setDocumentId(documentId);
		Group otherGroup = new Group();
		otherGroup.setId(otherGroupId);
		otherGroup.setDocumentId(documentId);
		DocumentRoleAssignment otherGroupRole = new DocumentRoleAssignment();
		otherGroupRole.setDocumentId(documentId);
		otherGroupRole.setGroupId(otherGroupId);
		otherGroupRole.setRole(Role.REVIEWER);
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId))
				.thenReturn(java.util.List.of(memberGroup, otherGroup));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId))
				.thenReturn(java.util.List.of(otherGroupRole));
		// Lenient: the member is in a group of the document, but access must not depend on that alone.
		org.mockito.Mockito.lenient()
				.when(memberships.existsByGroupIdAndUserId(memberGroupId, memberId)).thenReturn(true);
		when(memberships.existsByGroupIdAndUserId(otherGroupId, memberId)).thenReturn(false);

		for (org.junit.jupiter.api.function.Executable action : java.util.List.<org.junit.jupiter.api.function.Executable>of(
				() -> service.requireDocumentAccess(memberId, documentId),
				() -> service.getGroups(memberId, documentId),
				() -> service.getDocumentUsers(memberId, documentId),
				() -> service.getGroupMembers(memberId, documentId, memberGroupId))) {
			assertEquals(HttpStatus.FORBIDDEN,
					assertThrows(ResponseStatusException.class, action).getStatusCode());
		}
	}

	@Test
	void administratorGivesAGroupARoleReplacingTheOldOne() {
		UUID ownerId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		Group group = documentGroup(documentId);
		when(documents.existsByIdAndOwnerId(documentId, ownerId)).thenReturn(true);
		when(groups.findByIdAndDocumentId(group.getId(), documentId)).thenReturn(Optional.of(group));

		GroupResponse response = service.setGroupRole(
				ownerId, documentId, group.getId(), new SetGroupRoleRequest(Role.REVIEWER));

		assertEquals(Role.REVIEWER, response.role());
		ArgumentCaptor<DocumentRoleAssignment> saved = ArgumentCaptor.forClass(DocumentRoleAssignment.class);
		org.mockito.InOrder order = org.mockito.Mockito.inOrder(roleAssignments);
		order.verify(roleAssignments).deleteAllByDocumentIdAndGroupId(documentId, group.getId());
		order.verify(roleAssignments).save(saved.capture());
		assertEquals(documentId, saved.getValue().getDocumentId());
		assertEquals(group.getId(), saved.getValue().getGroupId());
		assertEquals(null, saved.getValue().getUserId());
		assertEquals(Role.REVIEWER, saved.getValue().getRole());
		assertEquals(ownerId, saved.getValue().getGrantedById());
	}

	@Test
	void administratorRemovesAGroupsRole() {
		UUID ownerId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		Group group = documentGroup(documentId);
		when(documents.existsByIdAndOwnerId(documentId, ownerId)).thenReturn(true);
		when(groups.findByIdAndDocumentId(group.getId(), documentId)).thenReturn(Optional.of(group));

		GroupResponse response = service.setGroupRole(
				ownerId, documentId, group.getId(), new SetGroupRoleRequest(null));

		assertEquals(null, response.role());
		verify(roleAssignments).deleteAllByDocumentIdAndGroupId(documentId, group.getId());
		verify(roleAssignments, never()).save(any());
	}

	@Test
	void groupRolesAreSetOnlyByAdministratorsOnTheDocumentsOwnGroups() {
		UUID ownerId = UUID.randomUUID();
		UUID editorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID otherDocumentsGroupId = UUID.randomUUID();
		Document document = new Document();
		document.setId(documentId);
		document.setOwnerId(ownerId);
		DocumentRoleAssignment editorRole = new DocumentRoleAssignment();
		editorRole.setDocumentId(documentId);
		editorRole.setUserId(editorId);
		editorRole.setRole(Role.EDITOR);
		when(documents.existsByIdAndOwnerId(documentId, ownerId)).thenReturn(true);
		when(documents.existsByIdAndOwnerId(documentId, editorId)).thenReturn(false);
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId))
				.thenReturn(java.util.List.of(editorRole));
		when(groups.findByIdAndDocumentId(otherDocumentsGroupId, documentId)).thenReturn(Optional.empty());
		SetGroupRoleRequest request = new SetGroupRoleRequest(Role.ADMINISTRATOR);

		assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
				() -> service.setGroupRole(editorId, documentId, otherDocumentsGroupId, request)).getStatusCode());
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
				() -> service.setGroupRole(ownerId, documentId, otherDocumentsGroupId, request)).getStatusCode());
		verify(roleAssignments, never()).deleteAllByDocumentIdAndGroupId(any(), any());
		verify(roleAssignments, never()).save(any());
	}

	/** FR-8.7: a member of two groups has the permissions of both groups' roles. */
	@Test
	void memberOfSeveralGroupsHasTheirCombinedPermissions() {
		UUID ownerId = UUID.randomUUID();
		UUID memberId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		Document document = new Document();
		document.setId(documentId);
		document.setOwnerId(ownerId);
		Group editors = documentGroup(documentId);
		Group reviewers = documentGroup(documentId);
		User owner = new User();
		owner.setId(ownerId);
		owner.setEmail("owner@example.com");
		User member = new User();
		member.setId(memberId);
		member.setEmail("member@example.com");
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId))
				.thenReturn(java.util.List.of(editors, reviewers));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId)).thenReturn(java.util.List.of(
				groupRole(documentId, editors, Role.EDITOR), groupRole(documentId, reviewers, Role.REVIEWER)));
		for (Group group : java.util.List.of(editors, reviewers)) {
			GroupMembership membership = new GroupMembership();
			membership.setGroupId(group.getId());
			membership.setUserId(memberId);
			when(memberships.findAllByGroupIdOrderByAddedAtAsc(group.getId()))
					.thenReturn(java.util.List.of(membership));
		}
		when(memberships.existsByGroupIdAndUserId(editors.getId(), memberId)).thenReturn(true);
		when(users.findAllById(any())).thenReturn(java.util.List.of(owner, member));
		when(rolePermissions.findAllByRoleIn(any())).thenReturn(java.util.List.of(
				rolePermission(Role.EDITOR, Permission.EDIT), rolePermission(Role.REVIEWER, Permission.APPROVE)));

		assertEquals(java.util.List.of(Permission.EDIT, Permission.APPROVE),
				service.getDocumentPermissions(memberId, documentId));
		assertDoesNotThrow(() -> service.requireDocumentPermission(memberId, documentId, Permission.APPROVE));
		assertEquals(java.util.List.of(Role.EDITOR, Role.REVIEWER),
				service.getGroups(memberId, documentId).stream().map(GroupResponse::role).toList());
	}

	private static Group documentGroup(UUID documentId) {
		Group group = new Group();
		group.setId(UUID.randomUUID());
		group.setDocumentId(documentId);
		group.setName("Group");
		return group;
	}

	private static DocumentRoleAssignment groupRole(UUID documentId, Group group, Role role) {
		DocumentRoleAssignment assignment = new DocumentRoleAssignment();
		assignment.setDocumentId(documentId);
		assignment.setGroupId(group.getId());
		assignment.setRole(role);
		return assignment;
	}

	private static RolePermission rolePermission(Role role, Permission permission) {
		RolePermission rolePermission = new RolePermission();
		rolePermission.setRole(role);
		rolePermission.setPermission(permission);
		return rolePermission;
	}

	@Test
	void sameGroupNameCanExistInDifferentDocumentsWithoutSharingIdentity() {
		UUID creatorId = UUID.randomUUID();
		UUID firstDocumentId = UUID.randomUUID();
		UUID secondDocumentId = UUID.randomUUID();
		when(documents.existsByIdAndOwnerId(firstDocumentId, creatorId)).thenReturn(true);
		when(documents.existsByIdAndOwnerId(secondDocumentId, creatorId)).thenReturn(true);
		when(groups.save(any(Group.class))).thenAnswer(invocation -> invocation.getArgument(0));

		GroupResponse firstGroup = service.createGroup(
				creatorId,
				firstDocumentId,
				new CreateGroupRequest("Reviewers", null));
		GroupResponse secondGroup = service.createGroup(
				creatorId,
				secondDocumentId,
				new CreateGroupRequest("Reviewers", null));

		assertEquals(firstDocumentId, firstGroup.documentId());
		assertEquals(secondDocumentId, secondGroup.documentId());
		assertNotEquals(firstGroup.id(), secondGroup.id());
	}

	@Test
	void renameGroupAllowsOwnerAdministrator() {
		UUID creatorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(documentId);
		group.setCreatedById(creatorId);
		group.setName("Old name");
		when(documents.existsByIdAndOwnerId(documentId, creatorId)).thenReturn(true);
		when(groups.findByIdAndDocumentId(groupId, documentId)).thenReturn(Optional.of(group));
		when(groups.save(group)).thenReturn(group);

		GroupResponse response = service.renameGroup(
				creatorId,
				documentId,
				groupId,
				new RenameGroupRequest("  Editors  "));

		assertEquals("Editors", response.name());
		verify(groups).save(group);
	}

	@Test
	void renameGroupAllowsDocumentAdministrator() {
		UUID administratorId = UUID.randomUUID();
		UUID ownerId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		Document document = new Document();
		document.setId(documentId);
		document.setOwnerId(ownerId);
		DocumentRoleAssignment administratorRole = new DocumentRoleAssignment();
		administratorRole.setDocumentId(documentId);
		administratorRole.setUserId(administratorId);
		administratorRole.setRole(Role.ADMINISTRATOR);
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(documentId);
		group.setName("Old name");
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId))
				.thenReturn(java.util.List.of(administratorRole));
		when(groups.findByIdAndDocumentId(groupId, documentId)).thenReturn(Optional.of(group));
		when(groups.save(group)).thenReturn(group);

		GroupResponse response = service.renameGroup(
				administratorId,
				documentId,
				groupId,
				new RenameGroupRequest("  Editors  "));

		assertEquals("Editors", response.name());
		verify(groups).save(group);
	}

	@Test
	void renameGroupReturnsNotFoundForAnotherUsersGroup() {
		UUID creatorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		when(documents.existsByIdAndOwnerId(documentId, creatorId)).thenReturn(true);
		when(groups.findByIdAndDocumentId(groupId, documentId)).thenReturn(Optional.empty());

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.renameGroup(creatorId, documentId, groupId, new RenameGroupRequest("Editors")));

		assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
		verify(groups, never()).save(any(Group.class));
	}

	@Test
	void deleteGroupRemovesMembershipsAndRoleAssignments() {
		UUID creatorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(documentId);
		group.setCreatedById(creatorId);
		when(documents.existsByIdAndOwnerId(documentId, creatorId)).thenReturn(true);
		when(groups.findByIdAndDocumentId(groupId, documentId)).thenReturn(Optional.of(group));

		service.deleteGroup(creatorId, documentId, groupId);

		verify(memberships).deleteAllByGroupId(groupId);
		verify(roleAssignments).deleteAllByGroupId(groupId);
		verify(groups).delete(group);
	}

	@Test
	void onlyAdministratorsChooseABranchsGroupsFromThisDocument() {
		UUID ownerId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID officerId = UUID.randomUUID();
		com.example.server.entities.Branch branch = new com.example.server.entities.Branch();
		branch.setId(UUID.randomUUID());
		branch.setDocumentId(documentId);
		Group group = new Group();
		group.setId(UUID.randomUUID());
		com.example.server.entities.DocumentRoleAssignment officer = new com.example.server.entities.DocumentRoleAssignment();
		officer.setUserId(officerId);
		officer.setRole(com.example.server.entities.EntityEnums.Role.COMPLIANCE_OFFICER);
		BranchProtection protection = new BranchProtection();
		when(branches.findById(branch.getId())).thenReturn(java.util.Optional.of(branch));
		org.mockito.Mockito.lenient().when(documents.existsByIdAndOwnerId(documentId, ownerId)).thenReturn(true);
		when(documents.findById(documentId)).thenReturn(java.util.Optional.of(new com.example.server.entities.Document()));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId)).thenReturn(java.util.List.of(officer));
		when(groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId)).thenReturn(java.util.List.of(group));
		when(branchProtections.findByBranchId(branch.getId())).thenReturn(java.util.Optional.of(protection));
		var request = new com.example.server.access.dto.SetBranchApproverGroupsRequest(
				branch.getId(), java.util.List.of(group.getId()), java.util.List.of());

		assertEquals(403, assertThrows(org.springframework.web.server.ResponseStatusException.class,
				() -> service.setBranchApproverGroups(officerId, request)).getStatusCode().value());
		assertEquals(400, assertThrows(org.springframework.web.server.ResponseStatusException.class,
				() -> service.setBranchApproverGroups(ownerId, new com.example.server.access.dto.SetBranchApproverGroupsRequest(
						branch.getId(), java.util.List.of(UUID.randomUUID()), null))).getStatusCode().value());

		var saved = service.setBranchApproverGroups(ownerId, request);
		assertEquals(java.util.List.of(group.getId()), saved.approverGroupIds());
		assertEquals(null, protection.getAllowedMergerGroupIds());
	}

	@Test
	void deleteGroupRemovesItFromBranchProtectionRules() {
		UUID creatorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		UUID otherGroupId = UUID.randomUUID();
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(documentId);
		group.setCreatedById(creatorId);
		BranchProtection protection = new BranchProtection();
		protection.setAllowedApproverGroupIds(java.util.List.of(groupId, otherGroupId));
		protection.setAllowedMergerGroupIds(java.util.List.of(groupId));
		when(documents.existsByIdAndOwnerId(documentId, creatorId)).thenReturn(true);
		when(groups.findByIdAndDocumentId(groupId, documentId)).thenReturn(Optional.of(group));
		when(branchProtections.findAll()).thenReturn(java.util.List.of(protection));

		service.deleteGroup(creatorId, documentId, groupId);

		assertEquals(java.util.List.of(otherGroupId), protection.getAllowedApproverGroupIds());
		assertEquals(java.util.List.of(), protection.getAllowedMergerGroupIds());
		verify(branchProtections).save(protection);
	}

	@Test
	void createGroupRejectsDocumentsOwnedByAnotherUser() {
		UUID creatorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		when(documents.existsByIdAndOwnerId(documentId, creatorId)).thenReturn(false);

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.createGroup(creatorId, documentId, new CreateGroupRequest("Reviewers", null)));

		assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
		verify(groups, never()).save(any(Group.class));
	}

	@Test
	void addGroupMemberByEmailAddsUserToTheDocumentGroup() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		UUID memberId = UUID.randomUUID();
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(documentId);
		group.setCreatedById(actorId);
		User user = new User();
		user.setId(memberId);
		user.setEmail("member@example.com");
		user.setDisplayName("Member");
		user.setActive(true);
		when(documents.existsByIdAndOwnerId(documentId, actorId)).thenReturn(true);
		when(groups.findByIdAndDocumentId(groupId, documentId)).thenReturn(Optional.of(group));
		when(users.findByEmailIgnoreCase("member@example.com")).thenReturn(Optional.of(user));
		when(memberships.existsByGroupIdAndUserId(groupId, memberId)).thenReturn(false);
		when(memberships.save(any(GroupMembership.class))).thenAnswer(invocation -> invocation.getArgument(0));

		var response = service.addGroupMemberByEmail(
				actorId,
				documentId,
				groupId,
				new AddGroupMemberRequest("  MEMBER@example.com "));

		ArgumentCaptor<GroupMembership> membershipCaptor = ArgumentCaptor.forClass(GroupMembership.class);
		verify(memberships).save(membershipCaptor.capture());
		assertEquals(groupId, membershipCaptor.getValue().getGroupId());
		assertEquals(memberId, membershipCaptor.getValue().getUserId());
		assertEquals(actorId, membershipCaptor.getValue().getAddedById());
		assertEquals(memberId, response.userId());
		assertEquals("member@example.com", response.email());
	}

	@Test
	void searchGroupUsersOnlyReturnsNonMembersForTheRequestedGroup() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(documentId);
		group.setCreatedById(actorId);
		User user = new User();
		user.setId(UUID.randomUUID());
		user.setEmail("member@example.com");
		user.setDisplayName("Member");
		when(documents.existsByIdAndOwnerId(documentId, actorId)).thenReturn(true);
		when(groups.findByIdAndDocumentId(groupId, documentId)).thenReturn(Optional.of(group));
		GroupMembership existingMembership = new GroupMembership();
		existingMembership.setGroupId(groupId);
		existingMembership.setUserId(UUID.randomUUID());
		User existingMember = new User();
		existingMember.setId(existingMembership.getUserId());
		User matchingCandidate = new User();
		matchingCandidate.setId(UUID.randomUUID());
		matchingCandidate.setEmail("candidate@example.com");
		matchingCandidate.setDisplayName("Member Candidate");
		when(memberships.findAllByGroupIdOrderByAddedAtAsc(groupId))
				.thenReturn(java.util.List.of(existingMembership));
		when(users.searchActiveUsers(
				"Member",
				actorId,
				org.springframework.data.domain.PageRequest.of(0, 10)))
				.thenReturn(java.util.List.of(existingMember, matchingCandidate));

		var result = service.searchGroupUsers(actorId, documentId, groupId, "Member");

		assertEquals(1, result.size());
		assertEquals(matchingCandidate.getId(), result.get(0).id());
		org.mockito.Mockito.verify(users).searchActiveUsers(
				"Member",
				actorId,
				org.springframework.data.domain.PageRequest.of(0, 10));
	}

	@Test
	void getGroupMembersReturnsMemberProfileDetails() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		UUID memberId = UUID.randomUUID();
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(documentId);
		group.setCreatedById(actorId);
		GroupMembership membership = new GroupMembership();
		membership.setId(UUID.randomUUID());
		membership.setGroupId(groupId);
		membership.setUserId(memberId);
		membership.setAddedById(actorId);
		membership.setAddedAt(java.time.Instant.now());
		User user = new User();
		user.setId(memberId);
		user.setEmail("member@example.com");
		user.setDisplayName("Member");
		when(documents.existsByIdAndOwnerId(documentId, actorId)).thenReturn(true);
		when(groups.findByIdAndDocumentId(groupId, documentId)).thenReturn(Optional.of(group));
		when(memberships.findAllByGroupIdOrderByAddedAtAsc(groupId)).thenReturn(java.util.List.of(membership));
		when(users.findAllById(java.util.List.of(memberId))).thenReturn(java.util.List.of(user));

		var result = service.getGroupMembers(actorId, documentId, groupId);

		assertEquals(1, result.size());
		assertEquals(memberId, result.get(0).userId());
		assertEquals("member@example.com", result.get(0).email());
	}

	@Test
	void removeGroupMemberDeletesOnlyMembershipForTheRequestedGroup() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		UUID memberId = UUID.randomUUID();
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(documentId);
		group.setCreatedById(actorId);
		GroupMembership membership = new GroupMembership();
		membership.setId(UUID.randomUUID());
		membership.setGroupId(groupId);
		membership.setUserId(memberId);
		when(documents.existsByIdAndOwnerId(documentId, actorId)).thenReturn(true);
		when(groups.findByIdAndDocumentId(groupId, documentId)).thenReturn(Optional.of(group));
		when(memberships.findByGroupIdAndUserId(groupId, memberId)).thenReturn(Optional.of(membership));

		service.removeGroupMember(actorId, documentId, groupId, memberId);

		verify(memberships).delete(membership);
	}

	private User activeUser(UUID id) {
		User user = new User();
		user.setId(id);
		user.setEmail("asker@example.com");
		user.setActive(true);
		return user;
	}

	private AccessRequest pendingRequest(UUID documentId, UUID requesterId) {
		AccessRequest request = new AccessRequest();
		request.setId(UUID.randomUUID());
		request.setDocumentId(documentId);
		request.setRequesterId(requesterId);
		request.setRequestedRole(Role.REVIEWER);
		request.setStatus(AccessRequestStatus.PENDING);
		return request;
	}

	private java.util.List<AuditAction> recordedActions(int count) {
		ArgumentCaptor<AuditEvent> events = ArgumentCaptor.forClass(AuditEvent.class);
		verify(auditLog, org.mockito.Mockito.times(count)).record(events.capture());
		return events.getAllValues().stream().map(AuditEvent::action).toList();
	}

	@Test
	void aUserWithoutAccessCanRequestItOnce() {
		UUID requesterId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		when(users.findByIdForUpdate(requesterId)).thenReturn(Optional.of(activeUser(requesterId)));
		when(documents.findById(documentId)).thenReturn(Optional.of(new Document()));
		when(accessRequests.save(any(AccessRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(accessRequests.findFirstByDocumentIdAndRequesterIdOrderByCreatedAtDesc(documentId, requesterId))
				.thenReturn(Optional.empty(), Optional.of(pendingRequest(documentId, requesterId)));

		var response = service.requestDocumentAccess(
				requesterId, documentId, new AccessRequestCreateRequest(Role.REVIEWER));
		assertEquals(AccessRequestStatus.PENDING, response.status());
		assertEquals(java.util.List.of(AuditAction.ACCESS_REQUEST), recordedActions(1));

		ResponseStatusException second = assertThrows(ResponseStatusException.class, () -> service.requestDocumentAccess(
				requesterId, documentId, new AccessRequestCreateRequest(Role.REVIEWER)));
		assertEquals(HttpStatus.CONFLICT, second.getStatusCode());
	}

	@Test
	void theOwnerApprovingARequestGrantsTheRequestedRole() {
		UUID ownerId = UUID.randomUUID();
		UUID requesterId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		AccessRequest request = pendingRequest(documentId, requesterId);
		when(documents.existsByIdAndOwnerId(documentId, ownerId)).thenReturn(true);
		when(accessRequests.findByIdForUpdate(request.getId())).thenReturn(Optional.of(request));
		when(users.findById(requesterId)).thenReturn(Optional.of(activeUser(requesterId)));
		when(accessRequests.save(request)).thenReturn(request);

		var response = service.decideAccessRequest(ownerId, documentId, request.getId(),
				new AccessRequestDecisionRequest(AccessRequestStatus.APPROVED));

		assertEquals(AccessRequestStatus.APPROVED, response.status());
		ArgumentCaptor<DocumentRoleAssignment> granted = ArgumentCaptor.forClass(DocumentRoleAssignment.class);
		verify(roleAssignments).save(granted.capture());
		assertEquals(Role.REVIEWER, granted.getValue().getRole());
		assertEquals(requesterId, granted.getValue().getUserId());
		assertEquals(java.util.List.of(AuditAction.ACCESS_REQUEST, AuditAction.ROLE_CHANGE), recordedActions(2));

		ResponseStatusException again = assertThrows(ResponseStatusException.class, () -> service.decideAccessRequest(
				ownerId, documentId, request.getId(), new AccessRequestDecisionRequest(AccessRequestStatus.REJECTED)));
		assertEquals(HttpStatus.CONFLICT, again.getStatusCode());
	}

	@Test
	void anAdministratorWhoIsNotTheOwnerCannotDecideRequests() {
		UUID administratorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		DocumentRoleAssignment assignment = new DocumentRoleAssignment();
		assignment.setUserId(administratorId);
		assignment.setRole(Role.ADMINISTRATOR);
		when(documents.findById(documentId)).thenReturn(Optional.of(new Document()));
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId)).thenReturn(java.util.List.of(assignment));

		ResponseStatusException refused = assertThrows(ResponseStatusException.class, () -> service.decideAccessRequest(
				administratorId, documentId, UUID.randomUUID(), new AccessRequestDecisionRequest(AccessRequestStatus.APPROVED)));

		assertEquals(HttpStatus.FORBIDDEN, refused.getStatusCode());
		verify(roleAssignments, never()).save(any());
	}

	@Test
	void removingADirectRoleIsRecordedAndNeverAppliesToTheOwner() {
		UUID ownerId = UUID.randomUUID();
		UUID userId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		DocumentRoleAssignment assignment = new DocumentRoleAssignment();
		assignment.setUserId(userId);
		assignment.setRole(Role.REVIEWER);
		when(documents.existsByIdAndOwnerId(documentId, ownerId)).thenReturn(true);
		when(documents.existsByIdAndOwnerId(documentId, userId)).thenReturn(false);
		when(roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId)).thenReturn(java.util.List.of(assignment));
		when(users.findAllById(java.util.List.of(userId))).thenReturn(java.util.List.of(activeUser(userId)));

		service.removeDocumentUserRole(ownerId, documentId, userId);

		verify(roleAssignments).deleteAllByDocumentIdAndUserId(documentId, userId);
		assertEquals(java.util.List.of(AuditAction.ROLE_CHANGE), recordedActions(1));
		assertThrows(ResponseStatusException.class, () -> service.removeDocumentUserRole(ownerId, documentId, ownerId));
	}
}
