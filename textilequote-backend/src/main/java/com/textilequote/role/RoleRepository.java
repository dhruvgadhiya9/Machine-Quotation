package com.textilequote.role;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {

    @EntityGraph(attributePaths = "permissions")
    List<Role> findByCompanyIdOrderBySystemRoleDescNameAsc(Long companyId);

    @EntityGraph(attributePaths = "permissions")
    Optional<Role> findByIdAndCompanyId(Long id, Long companyId);

    Optional<Role> findByCompanyIdAndCode(Long companyId, String code);

    boolean existsByCompanyIdAndCode(Long companyId, String code);
}
