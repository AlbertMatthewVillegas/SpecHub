package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import com.example.server.change_requests.dto.CreateChangeRequestRequest;
import com.example.server.entities.Branch;
import com.example.server.entities.ChangeRequest;
import com.example.server.entities.EntityEnums.ChangeRequestStatus;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.ChangeRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ChangeRequestServiceTests {
	@Mock
	private BranchRepository branches;
	@Mock
	private ChangeRequestRepository changeRequests;
	@Mock
	private AccessService accessService;
	@Mock
	private ComplianceService complianceService;

	private ChangeRequestService service;

	@BeforeEach
	void setUp() {
		service = new ChangeRequestService(branches, changeRequests, accessService, complianceService);
	}

	@Test
	void creatingAChangeRequestRunsChecksOnItsSourceBranch() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID sourceBranchId = UUID.randomUUID();
		UUID targetBranchId = UUID.randomUUID();
		Branch source = new Branch();
		source.setId(sourceBranchId);
		source.setDocumentId(documentId);
		Branch target = new Branch();
		target.setId(targetBranchId);
		target.setDocumentId(documentId);
		when(branches.findById(sourceBranchId)).thenReturn(Optional.of(source));
		when(branches.findById(targetBranchId)).thenReturn(Optional.of(target));
		when(changeRequests.save(any(ChangeRequest.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		var response = service.createChangeRequest(
				actorId,
				new CreateChangeRequestRequest(sourceBranchId, targetBranchId, "Review", "Check the latest draft"));

		assertEquals(documentId, response.documentId());
		assertEquals(ChangeRequestStatus.OPEN, response.status());
		assertNotNull(response.createdAt());
		verify(complianceService).runChecksOnChangeRequest(actorId, response.id());
	}
}
