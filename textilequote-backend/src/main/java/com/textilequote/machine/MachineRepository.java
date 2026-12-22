package com.textilequote.machine;

import com.textilequote.common.entity.RecordStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MachineRepository extends JpaRepository<Machine, Long> {

    @EntityGraph(attributePaths = "category")
    Optional<Machine> findByIdAndCompanyId(Long id, Long companyId);

    @EntityGraph(attributePaths = "category")
    List<Machine> findByCompanyIdAndIdIn(Long companyId, Collection<Long> ids);

    boolean existsByCompanyIdAndMachineCodeIgnoreCase(Long companyId, String code);

    @EntityGraph(attributePaths = "category")
    @Query("""
            select m from Machine m where m.companyId = :companyId
              and (:status is null or m.status = :status)
              and (:categoryId is null or m.category.id = :categoryId)
              and (:brand is null or m.brand = :brand)
              and (:q is null or lower(m.name) like lower(concat('%', :q, '%'))
                   or lower(m.machineCode) like lower(concat('%', :q, '%'))
                   or lower(m.modelNumber) like lower(concat('%', :q, '%'))
                   or lower(m.brand) like lower(concat('%', :q, '%')))
            """)
    Page<Machine> search(@Param("companyId") Long companyId, @Param("q") String q,
                         @Param("status") RecordStatus status, @Param("categoryId") Long categoryId,
                         @Param("brand") String brand, Pageable pageable);

    @Query("""
            select distinct m.brand from Machine m where m.companyId = :companyId and m.brand is not null
            order by m.brand
            """)
    List<String> brands(@Param("companyId") Long companyId);
}
