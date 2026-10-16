package com.infosys.procurement_system.audit;

import com.infosys.procurement_system.common.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only view of the audit trail (admin only, enforced in SecurityConfig). Filter by type, id or action. */
@RestController
@RequestMapping("/api/v1/audit-logs")
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogRepository repository;

    @GetMapping
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> list(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) Long entityId,
            @RequestParam(required = false) AuditAction action,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        AuditLog probe = new AuditLog();
        probe.setEntityType(entityType);
        probe.setEntityId(entityId);
        probe.setAction(action);
        return PageResponse.from(repository.findAll(Example.of(probe), pageable), AuditLogResponse::from);
    }
}
