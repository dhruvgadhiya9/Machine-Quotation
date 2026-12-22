package com.textilequote.quotation;

import org.springframework.data.jpa.repository.JpaRepository;

public interface QuotationItemRepository extends JpaRepository<QuotationItem, Long> {

    boolean existsByMachineId(Long machineId);

    boolean existsByAccessoryId(Long accessoryId);
}
