package com.textilequote.user;

import com.textilequote.common.entity.RecordStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    @EntityGraph(attributePaths = {"role", "role.permissions", "company"})
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"role"})
    Optional<User> findByIdAndCompanyId(Long id, Long companyId);

    @EntityGraph(attributePaths = {"role"})
    @Query("""
            select u from User u where u.companyId = :companyId
              and (:status is null or u.status = :status)
              and (:q is null or lower(u.fullName) like lower(concat('%', :q, '%'))
                   or lower(u.email) like lower(concat('%', :q, '%')) or u.mobile like concat('%', :q, '%'))
            """)
    Page<User> search(@Param("companyId") Long companyId, @Param("q") String q,
                      @Param("status") RecordStatus status, Pageable pageable);

    long countByRoleId(Long roleId);

    @Query("""
            select u from User u join u.role r join r.permissions p
            where u.companyId = :companyId and u.status = 'ACTIVE' and p.code = :permission
            order by u.fullName
            """)
    List<User> findActiveWithPermission(@Param("companyId") Long companyId, @Param("permission") String permission);

    @Query("select count(u) from User u where u.companyId = :companyId and u.status = 'ACTIVE' and u.role.code = :roleCode")
    long countActiveByRoleCode(@Param("companyId") Long companyId, @Param("roleCode") String roleCode);
}
