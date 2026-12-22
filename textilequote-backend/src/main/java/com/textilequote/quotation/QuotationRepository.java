package com.textilequote.quotation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface QuotationRepository extends JpaRepository<Quotation, Long> {

    Optional<Quotation> findByIdAndCompanyId(Long id, Long companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from Quotation q where q.id = :id and q.companyId = :companyId")
    Optional<Quotation> lockByIdAndCompanyId(@Param("id") Long id, @Param("companyId") Long companyId);

    @Query("""
            select q from Quotation q where q.companyId = :companyId
              and (:createdBy is null or q.createdBy = :createdBy)
              and (:customerId is null or q.customerId = :customerId)
              and (:statuses is null or q.status in :statuses)
              and (:from is null or q.quotationDate >= :from)
              and (:to is null or q.quotationDate <= :to)
              and (:q is null or lower(q.quotationNumber) like lower(concat('%', :q, '%'))
                   or lower(q.customerName) like lower(concat('%', :q, '%')))
            """)
    Page<Quotation> search(@Param("companyId") Long companyId, @Param("q") String q,
                           @Param("statuses") Collection<QuotationStatus> statuses,
                           @Param("customerId") Long customerId, @Param("createdBy") Long createdBy,
                           @Param("from") LocalDate from, @Param("to") LocalDate to, Pageable pageable);

    @Query("select q from Quotation q where q.status in :statuses and q.validUntil < :today")
    List<Quotation> findExpired(@Param("statuses") Collection<QuotationStatus> statuses,
                                @Param("today") LocalDate today);
}
