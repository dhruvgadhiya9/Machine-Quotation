package com.textilequote.accessory;

import com.textilequote.common.entity.RecordStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AccessoryRepository extends JpaRepository<Accessory, Long> {

    Optional<Accessory> findByIdAndCompanyId(Long id, Long companyId);

    List<Accessory> findByCompanyIdAndIdIn(Long companyId, Collection<Long> ids);

    boolean existsByCompanyIdAndAccessoryCodeIgnoreCase(Long companyId, String code);

    @Query("""
            select a from Accessory a where a.companyId = :companyId
              and (:status is null or a.status = :status)
              and (:machineId is null or exists (select 1 from Machine m join m.accessories ma
                                                 where m.id = :machineId and ma = a))
              and (:q is null or lower(a.name) like lower(concat('%', :q, '%'))
                   or lower(a.accessoryCode) like lower(concat('%', :q, '%')))
            """)
    Page<Accessory> search(@Param("companyId") Long companyId, @Param("q") String q,
                           @Param("status") RecordStatus status, @Param("machineId") Long machineId,
                           Pageable pageable);

    @Query(value = "SELECT machine_id FROM machine_accessories WHERE accessory_id = :accessoryId", nativeQuery = true)
    List<Long> machineIdsOf(@Param("accessoryId") Long accessoryId);
}
