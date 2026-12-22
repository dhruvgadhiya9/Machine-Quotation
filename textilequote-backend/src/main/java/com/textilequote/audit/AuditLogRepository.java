package com.textilequote.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            select a from AuditLog a where a.companyId = :companyId
              and (:entityType is null or a.entityType = :entityType)
              and (:entityId is null or a.entityId = :entityId)
              and (:userId is null or a.userId = :userId)
              and (:action is null or a.action = :action)
              and (:from is null or a.createdAt >= :from)
              and (:to is null or a.createdAt < :to)
            """)
    Page<AuditLog> search(@Param("companyId") Long companyId, @Param("entityType") String entityType,
                          @Param("entityId") Long entityId, @Param("userId") Long userId, @Param("action") String action,
                          @Param("from") Instant from, @Param("to") Instant to, Pageable pageable);

    @Query("select distinct a.entityType from AuditLog a where a.companyId = :companyId order by a.entityType")
    java.util.List<String> entityTypes(@Param("companyId") Long companyId);
}
