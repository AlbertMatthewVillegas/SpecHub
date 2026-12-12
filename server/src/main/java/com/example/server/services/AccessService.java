package com.example.server.services;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.example.server.access.dto.AccessRequestResponse;
import com.example.server.access.dto.AddGroupMemberRequest;
import com.example.server.access.dto.BranchProtectionResponse;
import com.example.server.access.dto.CreateGroupRequest;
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
import com.example.server.audit.AuditContext;
import com.example.server.audit.AuditEvent;
import com.example.server.audit.AuditLog;
import com.example.server.documents.dto.DocumentResponse;
import com.example.server.entities.AccessRequest;
import com.example.server.entities.Branch;
import com.example.server.entities.BranchProtection;
import com.example.server.entities.Document;
import com.example.server.entities.DocumentRoleAssignment;
import com.example.server.entities.Group;
import com.example.server.entities.GroupMembership;
import com.example.server.entities.RolePermission;
import com.example.server.entities.User;
import com.example.server.repositories.AccessRequestRepository;
import com.example.server.repositories.BranchProtectionRepository;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.DocumentRoleAssignmentRepository;
import com.example.server.repositories.GroupMembershipRepository;
import com.example.server.repositories.GroupRepository;
import com.example.server.repositories.RolePermissionRepository;
import com.example.server.repositories.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static com.example.server.entities.EntityEnums.AccessRequestStatus;
import static com.example.server.entities.EntityEnums.AuditAction;
import static com.example.server.entities.EntityEnums.Permission;
import static com.example.server.entities.EntityEnums.Role;

@Service
public class AccessService {
	private static final int MAX_GROUP_NAME_LENGTH = 100;
	private static final int MAX_GROUP_DESCRIPTION_LENGTH = 255;
	private static final int MAX_GROUP_USER_SEARCH_RESULTS = 10;
	private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

	private final GroupRepository groups;
	private final DocumentRepository documents;
	private final GroupMembershipRepository memberships;
	private final DocumentRoleAssignmentRepository roleAssignments;
	private final RolePermissionRepository rolePermissions;
	private final BranchProtectionRepository branchProtections;
	private final UserRepository users;
	private final BranchRepository branches;
	private final AccessRequestRepository accessRequests;
	private final AuditLog auditLog;

	public AccessService(
			GroupRepository groups,
			DocumentRepository documents,
			GroupMembershipRepository memberships,
			DocumentRoleAssignmentRepository roleAssignments,
			RolePermissionRepository rolePermissions,
			BranchProtectionRepository branchProtections,
			UserRepository users,
			BranchRepository branches,
			AccessRequestRepository accessRequests,
			AuditLog auditLog) {
		this.groups = groups;
		this.documents = documents;
		this.memberships = memberships;
		this.roleAssignments = roleAssignments;
		this.rolePermissions = rolePermissions;
		this.branchProtections = branchProtections;
		this.users = users;
		this.branches = branches;
		this.accessRequests = accessRequests;
		this.auditLog = auditLog;
	}

	/** FR-6.7 (Must): Authorize an action by user role. */
	public void authorizeAction() {
	}

	/** FR-6.7 (Must): Require a permission for an action. */
	public void requirePermission() {
	}

	/** FR-8.1 (Must): Create a user group. */
	@Transactional
	public GroupResponse createGroup(UUID createdById, UUID documentId, CreateGroupRequest request) {
		requireAuthenticated(createdById);
		requireDocumentAdministrator(createdById, documentId);
		if (request == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Group details are required");
		}

		String name = validateGroupName(request.name());
		String description = request.description() == null ? "" : request.description().trim();
		if (description.length() > MAX_GROUP_DESCRIPTION_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Group description must be no more than " + MAX_GROUP_DESCRIPTION_LENGTH + " characters");
		}

		Group group = new Group();
		group.setId(UUID.randomUUID());
		group.setDocumentId(documentId);
		group.setName(name);
		group.setDescription(description);
		group.setCreatedById(createdById);
		group.setCreatedAt(Instant.now());
		Group saved = groups.save(group);
		auditAccessChange(createdById, AuditAction.GROUP_CHANGE, documentId, "Created the group \"" + name + "\"",
				"GROUP", group.getId());
		return GroupResponse.from(saved, null);
	}

	@Transactional(readOnly = true)
	public List<GroupResponse> getGroups(UUID actorId, UUID documentId) {
		requireDocumentAccess(actorId, documentId);
		Map<UUID, Role> rolesByGroup = groupRoles(documentId);
		return groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId)
				.stream()
				.map(group -> GroupResponse.from(group, rolesByGroup.get(group.getId())))
				.toList();
	}

	private Map<UUID, Role> groupRoles(UUID documentId) {
		return roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId).stream()
				.filter(assignment -> assignment.getGroupId() != null)
				.collect(Collectors.toMap(
						DocumentRoleAssignment::getGroupId,
						DocumentRoleAssignment::getRole,
						(earlier, later) -> later));
	}

	@Transactional(readOnly = true)
	public List<DocumentAccessUserResponse> getDocumentUsers(UUID actorId, UUID documentId) {
		requireDocumentAccess(actorId, documentId);
		Document document = documents.findById(documentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));

		List<Group> documentGroups = groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId);
		Set<UUID> documentGroupIds = documentGroups
				.stream()
				.map(Group::getId)
				.collect(Collectors.toSet());
		Map<UUID, Set<Role>> rolesByUser = new LinkedHashMap<>();
		Map<UUID, Set<Role>> assignedRolesByUser = new LinkedHashMap<>();
		rolesByUser.computeIfAbsent(document.getOwnerId(), ignored -> EnumSet.noneOf(Role.class))
				.add(Role.ADMINISTRATOR);
		assignedRolesByUser.computeIfAbsent(document.getOwnerId(), ignored -> EnumSet.noneOf(Role.class))
				.add(Role.ADMINISTRATOR);
		for (Group group : documentGroups) {
			for (GroupMembership membership : memberships.findAllByGroupIdOrderByAddedAtAsc(group.getId())) {
				rolesByUser.computeIfAbsent(membership.getUserId(), ignored -> EnumSet.noneOf(Role.class));
			}
		}
		for (DocumentRoleAssignment assignment : roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId)) {
			if (assignment.getUserId() != null) {
				rolesByUser.computeIfAbsent(assignment.getUserId(), ignored -> EnumSet.noneOf(Role.class))
						.add(assignment.getRole());
				assignedRolesByUser.computeIfAbsent(assignment.getUserId(), ignored -> EnumSet.noneOf(Role.class))
						.add(assignment.getRole());
			}
			if (assignment.getGroupId() != null && documentGroupIds.contains(assignment.getGroupId())) {
				for (GroupMembership membership : memberships.findAllByGroupIdOrderByAddedAtAsc(assignment.getGroupId())) {
					rolesByUser.computeIfAbsent(membership.getUserId(), ignored -> EnumSet.noneOf(Role.class))
							.add(assignment.getRole());
				}
			}
		}

		Map<UUID, User> usersById = users.findAllById(rolesByUser.keySet())
				.stream()
				.collect(Collectors.toMap(User::getId, user -> user));
		List<Role> assignedRoles = rolesByUser.values().stream()
				.flatMap(Set::stream)
				.distinct()
				.toList();
		Map<Role, Set<Permission>> permissionsByRole = rolePermissions.findAllByRoleIn(assignedRoles)
				.stream()
				.collect(Collectors.groupingBy(
						RolePermission::getRole,
						Collectors.mapping(RolePermission::getPermission, Collectors.toSet())));

		List<DocumentAccessUserResponse> result = new ArrayList<>();
		for (Map.Entry<UUID, Set<Role>> entry : rolesByUser.entrySet()) {
			User user = usersById.get(entry.getKey());
			if (user == null) {
				throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
						"Document role assignment references a missing user");
			}

			Set<Permission> userPermissions = new LinkedHashSet<>();
			for (Role role : entry.getValue()) {
				userPermissions.addAll(permissionsByRole.getOrDefault(role, Set.of()));
			}
			result.add(new DocumentAccessUserResponse(
					user.getId(),
					user.getEmail(),
					user.getDisplayName() == null ? user.getEmail() : user.getDisplayName(),
					Arrays.stream(Role.values()).filter(entry.getValue()::contains).toList(),
					Arrays.stream(Role.values())
							.filter(assignedRolesByUser.getOrDefault(entry.getKey(), Set.of())::contains)
							.toList(),
					List.of(Permission.values()).stream().filter(userPermissions::contains).toList(),
					user.getId().equals(document.getOwnerId())));
		}
		return result;
	}

	@Transactional(readOnly = true)
	public List<DocumentResponse> getComplianceManagedDocuments(UUID actorId) {
		requireAuthenticated(actorId);
		List<Role> managerRoles = List.of(Role.COMPLIANCE_OFFICER, Role.ADMINISTRATOR);
		Set<UUID> documentIds = documents.findAllByOwnerIdOrderByUpdatedAtDesc(actorId)
				.stream()
				.map(Document::getId)
				.collect(Collectors.toCollection(LinkedHashSet::new));
		roleAssignments.findAllByUserIdAndRoleIn(actorId, managerRoles)
				.stream()
				.map(DocumentRoleAssignment::getDocumentId)
				.forEach(documentIds::add);

		List<UUID> groupIds = memberships.findAllByUserIdOrderByAddedAtAsc(actorId)
				.stream()
				.map(GroupMembership::getGroupId)
				.distinct()
				.toList();
		if (!groupIds.isEmpty()) {
			roleAssignments.findAllByGroupIdInAndRoleIn(groupIds, managerRoles)
					.stream()
					.map(DocumentRoleAssignment::getDocumentId)
					.forEach(documentIds::add);
		}

		return documents.findAllById(documentIds).stream()
				.sorted(Comparator.comparing(
						Document::getUpdatedAt,
						Comparator.nullsLast(Comparator.reverseOrder())))
				.map(DocumentResponse::from)
				.toList();
	}

	@Transactional(readOnly = true)
	public DocumentResponse getComplianceManagedDocument(UUID actorId, UUID documentId) {
		requireComplianceManager(actorId, documentId);
		return documents.findById(documentId)
				.map(DocumentResponse::from)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
	}

	@Transactional(readOnly = true)
	public void requireComplianceManager(UUID actorId, UUID documentId) {
		requireDocumentAccess(actorId, documentId);
		if (documents.existsByIdAndOwnerId(documentId, actorId)) {
			return;
		}

		List<DocumentRoleAssignment> assignments = roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId);
		boolean hasDirectManagerRole = assignments.stream()
				.anyMatch(assignment -> actorId.equals(assignment.getUserId())
						&& isComplianceManagerRole(assignment.getRole()));
		if (hasDirectManagerRole) {
			return;
		}

		Set<UUID> groupIds = groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId)
				.stream()
				.map(Group::getId)
				.collect(Collectors.toSet());
		boolean hasGroupManagerRole = assignments.stream()
				.anyMatch(assignment -> assignment.getGroupId() != null
						&& groupIds.contains(assignment.getGroupId())
						&& isComplianceManagerRole(assignment.getRole())
						&& memberships.existsByGroupIdAndUserId(assignment.getGroupId(), actorId));
		if (!hasGroupManagerRole) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Compliance Officer or Administrator role required");
		}
	}

	@Transactional(readOnly = true)
	public void requireDocumentPermission(UUID actorId, UUID documentId, Permission requiredPermission) {
		DocumentAccessUserResponse currentUser = getDocumentUsers(actorId, documentId).stream()
				.filter(user -> user.userId().equals(actorId))
				.findFirst()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Document access required"));
		if (!currentUser.permissions().contains(requiredPermission)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Document permission " + requiredPermission + " required");
		}
	}

	/** The actor's own permissions on a document; requires access to the document. */
	@Transactional(readOnly = true)
	public List<Permission> getDocumentPermissions(UUID actorId, UUID documentId) {
		return getDocumentUsers(actorId, documentId).stream()
				.filter(user -> user.userId().equals(actorId))
				.findFirst()
				.map(DocumentAccessUserResponse::permissions)
				.orElse(List.of());
	}

	@Transactional(readOnly = true)
	public void requireDocumentAccess(UUID actorId, UUID documentId) {
		requireDocumentAccessInternal(actorId, documentId);
	}

	@Transactional
	public DocumentAccessUserResponse setDocumentUserRole(
			UUID actorId,
			UUID documentId,
			UUID targetUserId,
			SetDocumentUserRoleRequest request) {
		requireDocumentAdministrator(actorId, documentId);
		if (targetUserId == null || request == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A user and role selection are required");
		}
		if (documents.existsByIdAndOwnerId(documentId, targetUserId)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The document owner's role cannot be changed");
		}
		User targetUser = users.findById(targetUserId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document member not found"));

		List<Group> documentGroups = groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId);
		boolean isGroupMember = documentGroups.stream()
				.anyMatch(group -> memberships.existsByGroupIdAndUserId(group.getId(), targetUserId));
		List<DocumentRoleAssignment> assignments = roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId);
		boolean hasDirectAssignment = assignments.stream()
				.anyMatch(assignment -> targetUserId.equals(assignment.getUserId()));
		if (!isGroupMember && !hasDirectAssignment) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document member not found");
		}
		if (request.role() == null && !isGroupMember) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"A direct role cannot be removed while it is the user's only document access");
		}

		roleAssignments.deleteAllByDocumentIdAndUserId(documentId, targetUserId);
		if (request.role() != null) {
			grantUserRole(actorId, documentId, targetUserId, request.role());
		}
		auditAccessChange(actorId, AuditAction.ROLE_CHANGE, documentId, request.role() == null
				? "Removed the direct role of " + targetUser.getEmail()
				: "Gave " + targetUser.getEmail() + " the role " + request.role(), "USER", targetUserId);

		return getDocumentUsers(actorId, documentId).stream()
				.filter(user -> user.userId().equals(targetUserId))
				.findFirst()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
						"Updated document member could not be loaded"));
	}

	private void grantUserRole(UUID actorId, UUID documentId, UUID userId, Role role) {
		DocumentRoleAssignment assignment = new DocumentRoleAssignment();
		assignment.setId(UUID.randomUUID());
		assignment.setDocumentId(documentId);
		assignment.setRole(role);
		assignment.setUserId(userId);
		assignment.setGrantedById(actorId);
		assignment.setGrantedAt(Instant.now());
		roleAssignments.save(assignment);
	}

	/**
	 * FR-8.4 (Must): Takes a user's direct role away, which ends the access of someone in none of the document's groups,
	 * such as a user whose access request was approved. Administrators only; the owner keeps their access.
	 */
	@Transactional
	public void removeDocumentUserRole(UUID actorId, UUID documentId, UUID targetUserId) {
		requireDocumentAdministrator(actorId, documentId);
		if (documents.existsByIdAndOwnerId(documentId, targetUserId)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The document owner's role cannot be changed");
		}
		if (!hasDirectRole(documentId, targetUserId)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document member not found");
		}
		roleAssignments.deleteAllByDocumentIdAndUserId(documentId, targetUserId);
		auditAccessChange(actorId, AuditAction.ROLE_CHANGE, documentId,
				"Removed the direct role of " + String.join(", ", emailsOf(List.of(targetUserId))), "USER", targetUserId);
	}

	private boolean hasDirectRole(UUID documentId, UUID userId) {
		return roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId).stream()
				.anyMatch(assignment -> userId.equals(assignment.getUserId()));
	}

	/** FR-8.1 (Must): Rename a user group. */
	@Transactional
	public GroupResponse renameGroup(
			UUID createdById,
			UUID documentId,
			UUID groupId,
			RenameGroupRequest request) {
		if (request == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New group name is required");
		}
		Group group = requireAdministratorGroup(createdById, documentId, groupId);
		String previousName = group.getName();
		group.setName(validateGroupName(request.name()));
		auditAccessChange(createdById, AuditAction.GROUP_CHANGE, documentId,
				"Renamed the group \"" + previousName + "\" to \"" + group.getName() + "\"", "GROUP", groupId);
		return GroupResponse.from(groups.save(group), groupRoles(documentId).get(groupId));
	}

	/**
	 * FR-8.4 (Must): Sets the role a group gives its members on the document, replacing any previous one; a null
	 * role removes it. Administrators only. Members keep roles they have directly or through other groups.
	 */
	@Transactional
	public GroupResponse setGroupRole(UUID actorId, UUID documentId, UUID groupId, SetGroupRoleRequest request) {
		Group group = requireAdministratorGroup(actorId, documentId, groupId);
		if (request == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A role selection is required");
		}

		roleAssignments.deleteAllByDocumentIdAndGroupId(documentId, groupId);
		if (request.role() != null) {
			DocumentRoleAssignment assignment = new DocumentRoleAssignment();
			assignment.setId(UUID.randomUUID());
			assignment.setDocumentId(documentId);
			assignment.setRole(request.role());
			assignment.setGroupId(groupId);
			assignment.setGrantedById(actorId);
			assignment.setGrantedAt(Instant.now());
			roleAssignments.save(assignment);
		}
		auditAccessChange(actorId, AuditAction.ROLE_CHANGE, documentId, request.role() == null
				? "Removed the role of the group \"" + group.getName() + "\""
				: "Gave the group \"" + group.getName() + "\" the role " + request.role(), "GROUP", groupId);
		return GroupResponse.from(group, request.role());
	}

	/** FR-8.1 (Must): Delete a user group. */
	@Transactional
	public void deleteGroup(UUID createdById, UUID documentId, UUID groupId) {
		Group group = requireAdministratorGroup(createdById, documentId, groupId);
		// Its members and role go with it, so they are recorded here.
		Role role = groupRoles(documentId).get(groupId);
		List<String> members = emailsOf(memberships.findAllByGroupIdOrderByAddedAtAsc(groupId).stream()
				.map(GroupMembership::getUserId)
				.toList());
		auditLog.record(AuditEvent.of(createdById, AuditAction.GROUP_CHANGE, documentId,
						"Deleted the group \"" + group.getName() + "\"")
				.target("GROUP", groupId)
				.detail("role", role)
				.detail("members", members.isEmpty() ? null : String.join(", ", members)));
		memberships.deleteAllByGroupId(groupId);
		roleAssignments.deleteAllByGroupId(groupId);
		removeGroupFromBranchProtections(groupId, createdById);
		groups.delete(group);
	}

	private List<String> emailsOf(List<UUID> userIds) {
		return users.findAllById(userIds).stream().map(User::getEmail).sorted().toList();
	}

	private void removeGroupFromBranchProtections(UUID groupId, UUID updatedById) {
		for (BranchProtection protection : branchProtections.findAll()) {
			List<UUID> approverGroupIds = withoutGroupId(protection.getAllowedApproverGroupIds(), groupId);
			List<UUID> mergerGroupIds = withoutGroupId(protection.getAllowedMergerGroupIds(), groupId);
			if (!Objects.equals(approverGroupIds, protection.getAllowedApproverGroupIds())
					|| !Objects.equals(mergerGroupIds, protection.getAllowedMergerGroupIds())) {
				protection.setAllowedApproverGroupIds(approverGroupIds);
				protection.setAllowedMergerGroupIds(mergerGroupIds);
				protection.setUpdatedById(updatedById);
				protection.setUpdatedAt(Instant.now());
				branchProtections.save(protection);
			}
		}
	}

	private static List<UUID> withoutGroupId(List<UUID> groupIds, UUID groupId) {
		return groupIds == null
				? null
				: groupIds.stream().filter(candidate -> !candidate.equals(groupId)).toList();
	}

	private Group findDocumentGroup(UUID documentId, UUID groupId) {
		if (groupId == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Group ID is required");
		}
		return groups.findByIdAndDocumentId(groupId, documentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found"));
	}

	private Group requireAdministratorGroup(UUID userId, UUID documentId, UUID groupId) {
		requireDocumentAdministrator(userId, documentId);
		return findDocumentGroup(documentId, groupId);
	}

	/**
	 * FR-8.3 (Must): Requires the document's owner, or a role on the document directly or through a group.
	 * Being in one of the document's groups is not enough if neither the user nor the group has a role.
	 */
	private void requireDocumentAccessInternal(UUID userId, UUID documentId) {
		AuditContext.setDocument(documentId);
		if (!hasDocumentAccess(userId, documentId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Document access required");
		}
	}

	private boolean hasDocumentAccess(UUID userId, UUID documentId) {
		requireAuthenticated(userId);
		if (documentId == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document ID is required");
		}
		if (documents.existsByIdAndOwnerId(documentId, userId)) {
			return true;
		}
		documents.findById(documentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
		List<DocumentRoleAssignment> assignments = roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId);
		if (assignments.stream().anyMatch(assignment -> userId.equals(assignment.getUserId()))) {
			return true;
		}

		Set<UUID> documentGroupIds = groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId)
				.stream()
				.map(Group::getId)
				.collect(Collectors.toSet());
		return assignments.stream()
				.anyMatch(assignment -> assignment.getGroupId() != null
						&& documentGroupIds.contains(assignment.getGroupId())
						&& memberships.existsByGroupIdAndUserId(assignment.getGroupId(), userId));
	}

	private static boolean isComplianceManagerRole(Role role) {
		return role == Role.COMPLIANCE_OFFICER || role == Role.ADMINISTRATOR;
	}

	/** Requires the document's owner, or the ADMINISTRATOR role directly or through a group. */
	void requireDocumentAdministrator(UUID userId, UUID documentId) {
		AuditContext.setDocument(documentId);
		requireAuthenticated(userId);
		if (documentId == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document ID is required");
		}
		if (documents.existsByIdAndOwnerId(documentId, userId)) {
			return;
		}
		if (documents.findById(documentId).isEmpty()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found");
		}
		List<DocumentRoleAssignment> assignments = roleAssignments.findAllByDocumentIdOrderByGrantedAtAsc(documentId);
		boolean hasDirectAdministratorRole = assignments.stream()
				.anyMatch(assignment -> userId.equals(assignment.getUserId())
						&& assignment.getRole() == Role.ADMINISTRATOR);
		if (hasDirectAdministratorRole) {
			return;
		}

		Set<UUID> documentGroupIds = groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId)
				.stream()
				.map(Group::getId)
				.collect(Collectors.toSet());
		boolean hasAdministratorGroupRole = assignments.stream()
				.anyMatch(assignment -> assignment.getRole() == Role.ADMINISTRATOR
						&& assignment.getGroupId() != null
						&& documentGroupIds.contains(assignment.getGroupId())
						&& memberships.existsByGroupIdAndUserId(assignment.getGroupId(), userId));
		if (!hasAdministratorGroupRole) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Document administrator access required");
		}
	}

	private static String validateGroupName(String name) {
		if (name == null || name.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Group name is required");
		}
		String trimmedName = name.trim();
		if (trimmedName.length() > MAX_GROUP_NAME_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Group name must be no more than " + MAX_GROUP_NAME_LENGTH + " characters");
		}
		return trimmedName;
	}

	private static void requireAuthenticated(UUID userId) {
		if (userId == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
		}
	}

	/** FR-8.2 (Must): Add a group member by Google account email. */
	@Transactional
	public GroupMemberResponse addGroupMemberByEmail(
			UUID addedById,
			UUID documentId,
			UUID groupId,
			AddGroupMemberRequest request) {
		Group group = requireAdministratorGroup(addedById, documentId, groupId);
		if (request == null || request.email() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A user email is required");
		}
		String email = request.email().trim().toLowerCase(java.util.Locale.ROOT);
		if (email.length() > 254 || !EMAIL_PATTERN.matcher(email).matches()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid user email is required");
		}

		User user = users.findByEmailIgnoreCase(email)
				.filter(User::isActive)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
		if (memberships.existsByGroupIdAndUserId(group.getId(), user.getId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "User is already a group member");
		}

		GroupMembership membership = new GroupMembership();
		membership.setId(UUID.randomUUID());
		membership.setGroupId(group.getId());
		membership.setUserId(user.getId());
		membership.setAddedById(addedById);
		membership.setAddedAt(Instant.now());
		GroupMembership saved = memberships.save(membership);
		auditAccessChange(addedById, AuditAction.MEMBERSHIP_CHANGE, documentId,
				"Added " + user.getEmail() + " to the group \"" + group.getName() + "\"", "USER", user.getId());
		return GroupMemberResponse.from(saved, user);
	}

	/** FR-8.2 (Must): Remove a group member. */
	@Transactional(readOnly = true)
	public List<GroupUserResponse> searchGroupUsers(
			UUID actorId,
			UUID documentId,
			UUID groupId,
			String query) {
		Group group = requireAdministratorGroup(actorId, documentId, groupId);
		if (query == null || query.trim().length() < 2 || query.trim().length() > 100) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search must be between 2 and 100 characters");
		}

		List<UUID> memberIds = memberships.findAllByGroupIdOrderByAddedAtAsc(group.getId())
				.stream()
				.map(GroupMembership::getUserId)
				.toList();
		return users.searchActiveUsers(
						query.trim(),
						actorId,
						PageRequest.of(0, MAX_GROUP_USER_SEARCH_RESULTS))
				.stream()
				.filter(user -> !memberIds.contains(user.getId()))
				.map(GroupUserResponse::from)
				.toList();
	}

	@Transactional(readOnly = true)
	public List<GroupMemberResponse> getGroupMembers(UUID actorId, UUID documentId, UUID groupId) {
		requireDocumentAccess(actorId, documentId);
		Group group = findDocumentGroup(documentId, groupId);
		List<GroupMembership> groupMemberships = memberships.findAllByGroupIdOrderByAddedAtAsc(group.getId());
		Map<UUID, User> usersById = users.findAllById(groupMemberships.stream()
						.map(GroupMembership::getUserId)
						.toList())
				.stream()
				.collect(Collectors.toMap(User::getId, user -> user));

		return groupMemberships.stream()
				.map(membership -> {
					User user = usersById.get(membership.getUserId());
					if (user == null) {
						throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
								"Group membership references a missing user");
					}
					return GroupMemberResponse.from(membership, user);
				})
				.toList();
	}

	@Transactional
	public void removeGroupMember(UUID actorId, UUID documentId, UUID groupId, UUID memberId) {
		Group group = requireAdministratorGroup(actorId, documentId, groupId);
		if (memberId == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Member ID is required");
		}
		GroupMembership membership = memberships.findByGroupIdAndUserId(group.getId(), memberId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group member not found"));
		memberships.delete(membership);
		auditAccessChange(actorId, AuditAction.MEMBERSHIP_CHANGE, documentId, "Removed "
				+ String.join(", ", emailsOf(List.of(memberId))) + " from the group \"" + group.getName() + "\"", "USER", memberId);
	}

	/** FR-8.3 (Must): Ensure the user has access to a document. */
	public void assertDocumentAccess() {
	}

	/** FR-8.5 (Must): Check whether an action is permitted. */
	public void canPerformAction() {
	}

	/**
	 * FR-8.6 (Must): Choose which groups may approve and merge on a protected branch. Administrators only. Members
	 * still need a role that allows it.
	 */
	@Transactional
	public BranchProtectionResponse setBranchApproverGroups(UUID actorId, SetBranchApproverGroupsRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.branchId() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Branch ID is required");
		}
		Branch branch = branches.findById(request.branchId())
				.filter(value -> !value.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active branch not found"));
		requireDocumentAdministrator(actorId, branch.getDocumentId());
		BranchProtection protection = branchProtections.findByBranchId(branch.getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Protect the branch first"));
		Set<UUID> documentGroupIds = groups.findAllByDocumentIdOrderByCreatedAtDesc(branch.getDocumentId()).stream()
				.map(Group::getId)
				.collect(Collectors.toSet());
		protection.setAllowedApproverGroupIds(validateAllowedGroups(request.approverGroupIds(), documentGroupIds));
		protection.setAllowedMergerGroupIds(validateAllowedGroups(request.mergerGroupIds(), documentGroupIds));
		protection.setUpdatedById(actorId);
		protection.setUpdatedAt(Instant.now());
		branchProtections.save(protection);
		auditLog.record(AuditEvent.of(actorId, AuditAction.GATE_CHANGE, branch.getDocumentId(),
						"Chose the groups that may approve and merge on the branch \"" + branch.getName() + "\"")
				.target("BRANCH", branch.getId())
				.detail("approverGroupIds", protection.getAllowedApproverGroupIds())
				.detail("mergerGroupIds", protection.getAllowedMergerGroupIds()));
		return new BranchProtectionResponse(branch.getId(),
				protection.getAllowedApproverGroupIds(), protection.getAllowedMergerGroupIds());
	}

	private static List<UUID> validateAllowedGroups(List<UUID> groupIds, Set<UUID> documentGroupIds) {
		if (groupIds == null || groupIds.isEmpty()) {
			return null;
		}
		if (groupIds.stream().anyMatch(groupId -> groupId == null || !documentGroupIds.contains(groupId))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose groups of this document");
		}
		return groupIds.stream().distinct().toList();
	}

	/** FR-8.7 (Should): Resolve permissions across a user's groups. */
	public void resolveCombinedPermissions() {
	}

	/** FR-8.8 (Must): Record a group, membership or role change in the audit trail. */
	private void auditAccessChange(
			UUID actorId, AuditAction action, UUID documentId, String summary, String targetType, UUID targetId) {
		auditLog.record(AuditEvent.of(actorId, action, documentId, summary).target(targetType, targetId));
	}

	/** FR-8.9 (Should): Ensure the last administrator cannot be removed or demoted. */
	public void assertNotLastAdministrator() {
	}

	/** FR-8.10 (Could): Whether the user can open the document, and the state of their newest request for it. */
	@Transactional(readOnly = true)
	public OwnAccessResponse getOwnAccess(UUID actorId, UUID documentId) {
		boolean hasAccess = hasDocumentAccess(actorId, documentId);
		User user = users.findById(actorId).orElse(null);
		return new OwnAccessResponse(hasAccess, accessRequests
				.findFirstByDocumentIdAndRequesterIdOrderByCreatedAtDesc(documentId, actorId)
				.map(request -> AccessRequestResponse.from(request, user))
				.orElse(null));
	}

	/** FR-8.10 (Could): Ask the document's owner for a role on it. One request at a time, by users without access. */
	@Transactional
	public AccessRequestResponse requestDocumentAccess(
			UUID actorId, UUID documentId, AccessRequestCreateRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.role() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose the role you need");
		}
		// Locking the user makes simultaneous requests wait, so the second one finds the first.
		User user = users.findByIdForUpdate(actorId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
		if (hasDocumentAccess(actorId, documentId)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have access to this document");
		}
		boolean pending = accessRequests.findFirstByDocumentIdAndRequesterIdOrderByCreatedAtDesc(documentId, actorId)
				.filter(latest -> latest.getStatus() == AccessRequestStatus.PENDING)
				.isPresent();
		if (pending) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Your earlier request is still waiting for a decision");
		}

		AccessRequest accessRequest = new AccessRequest();
		accessRequest.setId(UUID.randomUUID());
		accessRequest.setDocumentId(documentId);
		accessRequest.setRequesterId(actorId);
		accessRequest.setRequestedRole(request.role());
		accessRequest.setStatus(AccessRequestStatus.PENDING);
		accessRequest.setCreatedAt(Instant.now());
		AccessRequest saved = accessRequests.save(accessRequest);
		auditAccessChange(actorId, AuditAction.ACCESS_REQUEST, documentId,
				"Asked for the role " + request.role(), "ACCESS_REQUEST", saved.getId());
		return AccessRequestResponse.from(saved, user);
	}

	/** FR-8.10 (Could): A document's access requests, those waiting first, then newest first. Owner only. */
	@Transactional(readOnly = true)
	public List<AccessRequestResponse> getAccessRequests(UUID actorId, UUID documentId) {
		requireDocumentOwner(actorId, documentId);
		List<AccessRequest> found = accessRequests.findAllByDocumentIdOrderByCreatedAtDesc(documentId);
		Map<UUID, User> requesters = users.findAllById(found.stream().map(AccessRequest::getRequesterId).distinct().toList())
				.stream()
				.collect(Collectors.toMap(User::getId, user -> user));
		return found.stream()
				.sorted(Comparator.comparing(request -> request.getStatus() != AccessRequestStatus.PENDING))
				.map(request -> AccessRequestResponse.from(request, requesters.get(request.getRequesterId())))
				.toList();
	}

	/** FR-8.10 (Could): Approve a request, giving the user the role they asked for, or reject it. Owner only. */
	@Transactional
	public AccessRequestResponse decideAccessRequest(
			UUID actorId, UUID documentId, UUID requestId, AccessRequestDecisionRequest request) {
		requireDocumentOwner(actorId, documentId);
		if (request == null || request.decision() == null || request.decision() == AccessRequestStatus.PENDING) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Approve or reject the request");
		}
		AccessRequest accessRequest = accessRequests.findByIdForUpdate(requestId)
				.filter(found -> documentId.equals(found.getDocumentId()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Access request not found"));
		if (accessRequest.getStatus() != AccessRequestStatus.PENDING) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This request was already decided");
		}
		User requester = users.findById(accessRequest.getRequesterId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
		boolean approved = request.decision() == AccessRequestStatus.APPROVED;
		if (approved) {
			if (!requester.isActive()) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "This user's account is inactive");
			}
			if (hasDirectRole(documentId, requester.getId())) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "This user was given a role since they asked");
			}
			grantUserRole(actorId, documentId, requester.getId(), accessRequest.getRequestedRole());
		}
		accessRequest.setStatus(request.decision());
		accessRequest.setDecidedById(actorId);
		accessRequest.setDecidedAt(Instant.now());
		AccessRequest saved = accessRequests.save(accessRequest);
		auditAccessChange(actorId, AuditAction.ACCESS_REQUEST, documentId, (approved ? "Approved" : "Rejected")
				+ " the request of " + requester.getEmail() + " for the role " + accessRequest.getRequestedRole(),
				"ACCESS_REQUEST", saved.getId());
		if (approved) {
			auditAccessChange(actorId, AuditAction.ROLE_CHANGE, documentId,
					"Gave " + requester.getEmail() + " the role " + accessRequest.getRequestedRole(), "USER", requester.getId());
		}
		return AccessRequestResponse.from(saved, requester);
	}

	private void requireDocumentOwner(UUID actorId, UUID documentId) {
		requireDocumentAccess(actorId, documentId);
		if (!documents.existsByIdAndOwnerId(documentId, actorId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the document's owner can decide access requests");
		}
	}

	/** FR-8.11 (Must): Get a user's effective permissions on a document. */
	@Transactional(readOnly = true)
	public DocumentAccessUserResponse getEffectivePermissions(
			UUID actorId,
			UUID documentId,
			UUID targetUserId) {
		requireDocumentAdministrator(actorId, documentId);
		if (targetUserId == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User ID is required");
		}

		return getDocumentUsers(actorId, documentId).stream()
				.filter(user -> user.userId().equals(targetUserId))
				.findFirst()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document user not found"));
	}
}
