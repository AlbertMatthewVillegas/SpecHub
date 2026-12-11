package com.example.server.versioncontrol.dto;

import java.util.UUID;

public record CreateCommitRequest(UUID branchId, String rationale) {
}
