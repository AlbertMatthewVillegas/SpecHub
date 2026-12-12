package com.example.server.audit;

import java.util.UUID;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/** Remembers which document the current request is about, so a refused action can be recorded against it. */
public final class AuditContext {
	private static final String DOCUMENT_ID = AuditContext.class.getName() + ".documentId";

	private AuditContext() {
	}

	public static void setDocument(UUID documentId) {
		RequestAttributes request = RequestContextHolder.getRequestAttributes();
		if (request != null && documentId != null) {
			request.setAttribute(DOCUMENT_ID, documentId, RequestAttributes.SCOPE_REQUEST);
		}
	}

	static UUID document() {
		RequestAttributes request = RequestContextHolder.getRequestAttributes();
		return request == null ? null : (UUID) request.getAttribute(DOCUMENT_ID, RequestAttributes.SCOPE_REQUEST);
	}
}
