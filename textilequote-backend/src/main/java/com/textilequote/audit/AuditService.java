package com.textilequote.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/** Records who did what to which entity. Runs inside the caller's transaction. */
@Service
public class AuditService {

    private final AuditLogRepository repository;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void record(String entityType, Long entityId, String action, Map<String, ?> details) {
        CurrentUser user = SecurityUtils.current();
        record(user.companyId(), user.userId(), entityType, entityId, action, details);
    }

    @Transactional
    public void record(String entityType, Long entityId, String action) {
        record(entityType, entityId, action, null);
    }

    @Transactional
    public void record(Long companyId, Long userId, String entityType, Long entityId, String action,
                       Map<String, ?> details) {
        AuditLog log = new AuditLog();
        log.setCompanyId(companyId);
        log.setUserId(userId);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setAction(action);
        log.setIpAddress(SecurityUtils.clientIp());
        if (details != null && !details.isEmpty()) {
            try {
                log.setDetails(objectMapper.writeValueAsString(details));
            } catch (JsonProcessingException e) {
                log.setDetails(String.valueOf(details));
            }
        }
        repository.save(log);
    }
}
