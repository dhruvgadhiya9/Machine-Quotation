package com.textilequote.audit;

import com.textilequote.common.api.ApiResponse;
import com.textilequote.common.api.PageRequests;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.common.util.Csv;
import com.textilequote.user.User;
import com.textilequote.user.UserRepository;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/audit-logs")
@Tag(name = "Audit")
public class AuditController {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final int MAX_EXPORT = 20_000;

    private final AuditLogRepository repository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public AuditController(AuditLogRepository repository, UserRepository userRepository, AuditService auditService) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    public record AuditLogResponse(Long id, Long userId, String userName, String entityType, Long entityId,
                                   String action, String details, String ipAddress, Instant createdAt) {
    }

    private Page<AuditLog> search(String entityType, Long entityId, Long userId, String action, LocalDate from,
                                  LocalDate to, int page, int size) {
        var pageable = PageRequests.of(page, size, null, Set.of(), "createdAt");
        Instant fromTs = from == null ? null : from.atStartOfDay(IST).toInstant();
        Instant toTs = to == null ? null : to.plusDays(1).atStartOfDay(IST).toInstant();
        return repository.search(SecurityUtils.companyId(), blank(entityType), entityId, userId, blank(action),
                fromTs, toTs, pageable);
    }

    private List<AuditLogResponse> toResponses(List<AuditLog> logs) {
        Long companyId = SecurityUtils.companyId();
        Map<Long, String> names = userRepository.findAllById(logs.stream().map(AuditLog::getUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet())).stream()
                .filter(u -> companyId.equals(u.getCompanyId()))
                .collect(Collectors.toMap(User::getId, User::getFullName));
        return logs.stream().map(a -> new AuditLogResponse(a.getId(), a.getUserId(),
                a.getUserId() == null ? null : names.get(a.getUserId()), a.getEntityType(), a.getEntityId(),
                a.getAction(), a.getDetails(), a.getIpAddress(), a.getCreatedAt())).toList();
    }

    @GetMapping
    @PreAuthorize("hasAuthority('VIEW_AUDIT_LOGS')")
    @Transactional(readOnly = true)
    public ApiResponse<PageResponse<AuditLogResponse>> list(
            @RequestParam(required = false) String entityType, @RequestParam(required = false) Long entityId,
            @RequestParam(required = false) Long userId, @RequestParam(required = false) String action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        Page<AuditLog> result = search(entityType, entityId, userId, action, from, to, page, size);
        return ApiResponse.ok(new PageResponse<>(toResponses(result.getContent()), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages()));
    }

    @GetMapping("/entity-types")
    @PreAuthorize("hasAuthority('VIEW_AUDIT_LOGS')")
    @Transactional(readOnly = true)
    public ApiResponse<List<String>> entityTypes() {
        return ApiResponse.ok(repository.entityTypes(SecurityUtils.companyId()));
    }

    @GetMapping("/export")
    @PreAuthorize("hasAuthority('VIEW_AUDIT_LOGS') and hasAuthority('EXPORT_REPORTS')")
    @Transactional
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String entityType, @RequestParam(required = false) Long entityId,
            @RequestParam(required = false) Long userId, @RequestParam(required = false) String action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Csv csv = new Csv().row("Time (UTC)", "User", "Entity", "Entity id", "Action", "Details", "IP address");
        int page = 0;
        int written = 0;
        Page<AuditLog> chunk;
        do {
            chunk = search(entityType, entityId, userId, action, from, to, page++, 500);
            for (AuditLogResponse r : toResponses(chunk.getContent())) {
                csv.row(r.createdAt(), r.userName() == null ? (r.userId() == null ? "System" : "#" + r.userId()) : r.userName(),
                        r.entityType(), r.entityId(), r.action(), r.details(), r.ipAddress());
                written++;
            }
        } while (chunk.hasNext() && written < MAX_EXPORT);
        auditService.record("AUDIT_LOG", null, "EXPORTED", Map.of("rows", written));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("textilequote-audit-log.csv").build().toString())
                .cacheControl(CacheControl.noStore())
                .body(csv.bytes());
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
