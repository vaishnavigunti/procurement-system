package com.infosys.procurement_system.audit;

import java.time.Instant;

public record AuditLogResponse(Long id, String entityType, Long entityId, AuditAction action,
                               Long performedBy, String details, Instant createdAt) {

    public static AuditLogResponse from(AuditLog a) {
        return new AuditLogResponse(a.getId(), a.getEntityType(), a.getEntityId(), a.getAction(),
                a.getPerformedBy(), a.getDetails(), a.getCreatedAt());
    }
}
