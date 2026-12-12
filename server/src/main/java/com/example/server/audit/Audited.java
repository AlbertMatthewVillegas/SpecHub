package com.example.server.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import static com.example.server.entities.EntityEnums.AuditAction;

/**
 * Marks an endpoint whose refused requests are recorded in the audit trail as the given action (FR-7.1). Successful
 * ones are recorded by the service that carries them out.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audited {
	AuditAction value();
}
