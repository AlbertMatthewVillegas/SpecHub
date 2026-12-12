package com.example.server.audit;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

/**
 * FR-7.1 (Must): Records refused attempts at {@link Audited} actions: DENIED when the user's role does not allow it,
 * FAILED when a conflict or a merge gate stopped it. It never handles the exception, so the response is unchanged.
 */
@Component
public class RefusedActionAuditor implements HandlerExceptionResolver, Ordered {
	private static final Logger LOGGER = LoggerFactory.getLogger(RefusedActionAuditor.class);

	private final AuditLog auditLog;

	public RefusedActionAuditor(AuditLog auditLog) {
		this.auditLog = auditLog;
	}

	@Override
	public int getOrder() {
		return Ordered.HIGHEST_PRECEDENCE;
	}

	@Override
	public ModelAndView resolveException(
			HttpServletRequest request, HttpServletResponse response, Object handler, Exception exception) {
		Audited audited = handler instanceof HandlerMethod method ? method.getMethodAnnotation(Audited.class) : null;
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (audited == null || !(exception instanceof ResponseStatusException refusal)
				|| authentication == null || !(authentication.getPrincipal() instanceof UUID actorId)) {
			return null;
		}
		int status = refusal.getStatusCode().value();
		if (status != HttpStatus.FORBIDDEN.value() && status != HttpStatus.CONFLICT.value()
				&& status != HttpStatus.LOCKED.value()) {
			return null;
		}
		try {
			String reason = refusal.getReason() == null ? "Refused" : "Refused: " + refusal.getReason();
			auditLog.recordNow(AuditEvent.of(actorId, audited.value(), AuditContext.document(), reason)
					.result(status == HttpStatus.FORBIDDEN.value() ? AuditEvent.DENIED : AuditEvent.FAILED)
					.detail("status", status));
		} catch (RuntimeException failure) {
			// Nothing was changed, so the refusal still stands even if it could not be recorded.
			LOGGER.error("Unable to record a refused {} in the audit trail", audited.value(), failure);
		}
		return null;
	}
}
