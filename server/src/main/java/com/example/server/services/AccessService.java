package com.example.server.services;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.example.server.access.dto.AddGroupMemberRequest;
import com.example.server.access.dto.CreateGroupRequest;
import com.example.server.access.dto.GroupMemberResponse;
import com.example.server.access.dto.GroupResponse;
import com.example.server.access.dto.GroupUserResponse;
import com.example.server.access.dto.RenameGroupRequest;
import com.example.server.entities.BranchProtection;
import com.example.server.entities.Group;
import com.example.server.entities.GroupMembership;
import com.example.server.entities.User;
import com.example.server.repositories.BranchProtectionRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.DocumentRoleAssignmentRepository;
import com.example.server.repositories.GroupMembershipRepository;
import com.example.server.repositories.GroupRepository;
import com.example.server.repositories.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
	private final BranchProtectionRepository branchProtections;
	private final UserRepository users;

	public AccessService(
			GroupRepository groups,
			DocumentRepository documents,
			GroupMembershipRepository memberships,
			DocumentRoleAssignmentRepository roleAssignments,
			BranchProtectionRepository branchProtections,
			UserRepository users) {
		this.groups = groups;
		this.documents = documents;
		this.memberships = memberships;
		this.roleAssignments = roleAssignments;
		this.branchProtections = branchProtections;
		this.users = users;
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
		requireOwnedDocument(createdById, documentId);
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
		return GroupResponse.from(groups.save(group));
	}

	@Transactional(readOnly = true)
	public List<GroupResponse> getGroups(UUID createdById, UUID documentId) {
		requireAuthenticated(createdById);
		requireOwnedDocument(createdById, documentId);
		return groups.findAllByCreatedByIdAndDocumentIdOrderByCreatedAtDesc(createdById, documentId)
				.stream()
				.map(GroupResponse::from)
				.toList();
	}

	/** FR-8.1 (Must): Rename a user group. */
	@Transactional
	public GroupResponse renameGroup(
			UUID createdById,
			UUID documentId,
			UUID groupId,
			RenameGroupRequest request) {
		requireAuthenticated(createdById);
		requireOwnedDocument(createdById, documentId);
		if (request == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New group name is required");
		}
		Group group = findOwnedGroup(createdById, documentId, groupId);
		group.setName(validateGroupName(request.name()));
		return GroupResponse.from(groups.save(group));
	}

	/** FR-8.1 (Must): Delete a user group. */
	@Transactional
	public void deleteGroup(UUID createdById, UUID documentId, UUID groupId) {
		requireAuthenticated(createdById);
		requireOwnedDocument(createdById, documentId);
		Group group = findOwnedGroup(createdById, documentId, groupId);
		memberships.deleteAllByGroupId(groupId);
		roleAssignments.deleteAllByGroupId(groupId);
		removeGroupFromBranchProtections(groupId, createdById);
		groups.delete(group);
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

	private Group findOwnedGroup(UUID createdById, UUID documentId, UUID groupId) {
		if (groupId == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Group ID is required");
		}
		return groups.findByIdAndCreatedByIdAndDocumentId(groupId, createdById, documentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found"));
	}

	private Group requireOwnedGroup(UUID userId, UUID documentId, UUID groupId) {
		requireAuthenticated(userId);
		requireOwnedDocument(userId, documentId);
		return findOwnedGroup(userId, documentId, groupId);
	}

	private void requireOwnedDocument(UUID userId, UUID documentId) {
		if (documentId == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document ID is required");
		}
		if (!documents.existsByIdAndOwnerId(documentId, userId)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found");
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
		Group group = requireOwnedGroup(addedById, documentId, groupId);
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
		return GroupMemberResponse.from(memberships.save(membership), user);
	}

	/** FR-8.2 (Must): Remove a group member. */
	@Transactional(readOnly = true)
	public List<GroupUserResponse> searchGroupUsers(
			UUID actorId,
			UUID documentId,
			UUID groupId,
			String query) {
		Group group = requireOwnedGroup(actorId, documentId, groupId);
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
		Group group = requireOwnedGroup(actorId, documentId, groupId);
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
		Group group = requireOwnedGroup(actorId, documentId, groupId);
		if (memberId == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Member ID is required");
		}
		GroupMembership membership = memberships.findByGroupIdAndUserId(group.getId(), memberId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group member not found"));
		memberships.delete(membership);
	}

	/** FR-8.3 (Must): Ensure the user has access to a document. */
	public void assertDocumentAccess() {
	}

	/** FR-8.4 (Must): Grant a role on a document. */
	public void grantDocumentRole() {
	}

	/** FR-8.4 (Must): Revoke a document role. */
	public void revokeDocumentRole() {
	}

	/** FR-8.5 (Must): Check whether an action is permitted. */
	public void canPerformAction() {
	}

	/** FR-8.6 (Must): Set branch approver and merger groups. */
	public void setBranchApproverGroups() {
	}

	/** FR-8.7 (Should): Resolve permissions across a user's groups. */
	public void resolveCombinedPermissions() {
	}

	/** FR-8.8 (Must): Audit an access change. */
	public void auditAccessChange() {
	}

	/** FR-8.9 (Should): Ensure the last administrator cannot be removed or demoted. */
	public void assertNotLastAdministrator() {
	}

	/** FR-8.10 (Could): Request document access. */
	public void requestDocumentAccess() {
	}

	/** FR-8.10 (Could): Approve or reject an access request. */
	public void decideAccessRequest() {
	}

	/** FR-8.11 (Must): Get a user's effective permissions on a document. */
	public void getEffectivePermissions() {
	}
}
