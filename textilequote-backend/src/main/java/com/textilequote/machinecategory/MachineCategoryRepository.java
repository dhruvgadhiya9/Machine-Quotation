package com.textilequote.machinecategory;

import com.textilequote.common.entity.RecordStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MachineCategoryRepository extends JpaRepository<MachineCategory, Long> {

    @Query("""
            select c from MachineCategory c where c.companyId = :companyId and (:status is null or c.status = :status)
            order by c.displayOrder, c.name
            """)
    List<MachineCategory> list(@Param("companyId") Long companyId, @Param("status") RecordStatus status);

    Optional<MachineCategory> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndCodeIgnoreCase(Long companyId, String code);

    boolean existsByCompanyIdAndNameIgnoreCaseAndIdNot(Long companyId, String name, Long id);

    boolean existsByCompanyIdAndNameIgnoreCase(Long companyId, String name);

    @Query("select coalesce(max(c.displayOrder), 0) from MachineCategory c where c.companyId = :companyId")
    int maxDisplayOrder(@Param("companyId") Long companyId);
}
