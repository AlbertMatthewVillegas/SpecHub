package com.example.server.audit.dto;

import java.util.List;

/** @param nextBefore the sequence to pass as {@code before} for the next, older page; null on the last one */
public record AuditLogPageResponse(List<AuditEntryResponse> entries, Long nextBefore) {
}
