package com.textilequote.customer;

import com.textilequote.common.entity.RecordStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndCustomerCodeIgnoreCase(Long companyId, String code);

    @Query("""
            select c from Customer c where c.companyId = :companyId
              and (:status is null or c.status = :status)
              and (:type is null or c.customerType = :type)
              and (:stateCode is null or c.stateCode = :stateCode)
              and (:city is null or lower(c.city) = lower(:city))
              and (:q is null or lower(c.companyName) like lower(concat('%', :q, '%'))
                   or lower(c.contactPerson) like lower(concat('%', :q, '%'))
                   or c.mobile like concat('%', :q, '%') or c.alternateMobile like concat('%', :q, '%')
                   or upper(c.gstin) like upper(concat('%', :q, '%'))
                   or upper(c.customerCode) like upper(concat('%', :q, '%')))
            """)
    Page<Customer> search(@Param("companyId") Long companyId, @Param("q") String q,
                          @Param("status") RecordStatus status, @Param("type") Customer.Type type,
                          @Param("stateCode") String stateCode, @Param("city") String city, Pageable pageable);

    @Query("""
            select c from Customer c where c.companyId = :companyId and (:excludeId is null or c.id <> :excludeId)
              and ((:gstin is not null and upper(c.gstin) = upper(:gstin))
                or (:mobile is not null and (c.mobile = :mobile or c.alternateMobile = :mobile))
                or (:name is not null and lower(c.companyName) = lower(:name)))
            """)
    List<Customer> findPossibleDuplicates(@Param("companyId") Long companyId, @Param("excludeId") Long excludeId,
                                          @Param("gstin") String gstin, @Param("mobile") String mobile,
                                          @Param("name") String name);
}
