package com.example.server.documents.dto;

import java.util.UUID;

public record RenumberClausesRequest(UUID branchId, UUID baseCommitId) {
}
