package com.example.server.controllers;

import com.example.server.services.AccessService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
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

	@PostMapping("/groups")
	public void createGroup() {
		accessService.createGroup();
	}

	@PutMapping("/groups/rename")
	public void renameGroup() {
		accessService.renameGroup();
	}

	@DeleteMapping("/groups")
	public void deleteGroup() {
		accessService.deleteGroup();
	}

	@PostMapping("/groups/members")
	public void addGroupMemberByEmail() {
		accessService.addGroupMemberByEmail();
	}

	@DeleteMapping("/groups/members")
	public void removeGroupMember() {
		accessService.removeGroupMember();
	}

	@GetMapping("/documents/assert-access")
	public void assertDocumentAccess() {
		accessService.assertDocumentAccess();
	}

	@PostMapping("/documents/roles")
	public void grantDocumentRole() {
		accessService.grantDocumentRole();
	}

	@DeleteMapping("/documents/roles")
	public void revokeDocumentRole() {
		accessService.revokeDocumentRole();
	}

	@GetMapping("/actions/allowed")
	public void canPerformAction() {
		accessService.canPerformAction();
	}

	@PutMapping("/branch-approver-groups")
	public void setBranchApproverGroups() {
		accessService.setBranchApproverGroups();
	}

	@GetMapping("/permissions/combined")
	public void resolveCombinedPermissions() {
		accessService.resolveCombinedPermissions();
	}

	@PostMapping("/changes/audit")
	public void auditAccessChange() {
		accessService.auditAccessChange();
	}

	@PostMapping("/administrators/assert-not-last")
	public void assertNotLastAdministrator() {
		accessService.assertNotLastAdministrator();
	}

	@PostMapping("/document-requests")
	public void requestDocumentAccess() {
		accessService.requestDocumentAccess();
	}

	@PutMapping("/document-requests/decision")
	public void decideAccessRequest() {
		accessService.decideAccessRequest();
	}

	@GetMapping("/permissions/effective")
	public void getEffectivePermissions() {
		accessService.getEffectivePermissions();
	}
}
