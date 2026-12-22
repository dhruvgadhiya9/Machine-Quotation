package com.textilequote.audit;

import com.textilequote.common.api.ApiResponse;
import com.textilequote.common.api.PageRequests;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/audit-logs")
@Tag(name = "Audit")
public class AuditController {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final AuditLogRepository repository;

    public AuditController(AuditLogRepository repository) {
        this.repository = repository;
    }

    public record AuditLogResponse(Long id, Long userId, String entityType, Long entityId, String action,
                                   String details, String ipAddress, Instant createdAt) {
        static AuditLogResponse of(AuditLog a) {
            return new AuditLogResponse(a.getId(), a.getUserId(), a.getEntityType(), a.getEntityId(), a.getAction(),
                    a.getDetails(), a.getIpAddress(), a.getCreatedAt());
        }
    }

    @GetMapping
    @PreAuthorize("hasAuthority('VIEW_AUDIT_LOGS')")
    @Transactional(readOnly = true)
    public ApiResponse<PageResponse<AuditLogResponse>> list(
            @RequestParam(required = false) String entityType, @RequestParam(required = false) Long entityId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        var pageable = PageRequests.of(page, size, null, Set.of(), "createdAt");
        Instant fromTs = from == null ? null : from.atStartOfDay(IST).toInstant();
        Instant toTs = to == null ? null : to.plusDays(1).atStartOfDay(IST).toInstant();
        return ApiResponse.ok(PageResponse.of(repository.search(SecurityUtils.companyId(), entityType, entityId, userId,
                fromTs, toTs, pageable), AuditLogResponse::of));
    }
}
