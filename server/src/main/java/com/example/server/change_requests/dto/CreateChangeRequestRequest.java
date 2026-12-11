package com.example.server.change_requests.dto;

import java.util.UUID;

public record CreateChangeRequestRequest(
		UUID sourceBranchId,
		UUID targetBranchId,
		String title,
		String description) {
}
