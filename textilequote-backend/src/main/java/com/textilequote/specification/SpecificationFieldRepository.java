package com.textilequote.specification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpecificationFieldRepository extends JpaRepository<SpecificationField, Long> {

    List<SpecificationField> findByCompanyIdAndCategoryIdOrderByDisplayOrderAscIdAsc(Long companyId, Long categoryId);

    Optional<SpecificationField> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCategoryIdAndFieldKey(Long categoryId, String fieldKey);

    @Query("select coalesce(max(f.displayOrder), 0) from SpecificationField f where f.categoryId = :categoryId")
    int maxDisplayOrder(@Param("categoryId") Long categoryId);

    @Query(value = "SELECT COUNT(*) FROM machine_specifications WHERE field_id = :fieldId", nativeQuery = true)
    long countValues(@Param("fieldId") Long fieldId);
}
