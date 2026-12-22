package com.textilequote.common.sequence;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transaction-safe, gap-tolerant sequence numbers per company, type and year, backed by the
 * {@code document_sequences} table. The row is locked with {@code SELECT ... FOR UPDATE}, so
 * concurrent requests for the same company/type/year are serialised and can never receive the same
 * value. The lock is held until the caller's transaction commits, which also means a rolled-back
 * caller does not consume a number.
 */
@Service
public class DocumentSequenceService {

    private final EntityManager entityManager;

    public DocumentSequenceService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long next(Long companyId, String type, int year, long startValue) {
        entityManager.createNativeQuery("""
                        INSERT IGNORE INTO document_sequences (company_id, seq_type, seq_year, next_value, created_at, updated_at)
                        VALUES (:companyId, :type, :year, :start, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))
                        """)
                .setParameter("companyId", companyId).setParameter("type", type)
                .setParameter("year", year).setParameter("start", startValue)
                .executeUpdate();
        Number current = (Number) entityManager.createNativeQuery("""
                        SELECT next_value FROM document_sequences
                        WHERE company_id = :companyId AND seq_type = :type AND seq_year = :year FOR UPDATE
                        """)
                .setParameter("companyId", companyId).setParameter("type", type).setParameter("year", year)
                .getSingleResult();
        entityManager.createNativeQuery("""
                        UPDATE document_sequences SET next_value = next_value + 1, updated_at = UTC_TIMESTAMP(6)
                        WHERE company_id = :companyId AND seq_type = :type AND seq_year = :year
                        """)
                .setParameter("companyId", companyId).setParameter("type", type).setParameter("year", year)
                .executeUpdate();
        return current.longValue();
    }
}
