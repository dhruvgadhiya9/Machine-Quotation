package com.textilequote.quotation;

import com.textilequote.machine.MachineUsageChecker;
import org.springframework.stereotype.Component;

@Component
public class QuotationUsageChecker implements MachineUsageChecker {

    private final QuotationItemRepository itemRepository;

    public QuotationUsageChecker(QuotationItemRepository itemRepository) {
        this.itemRepository = itemRepository;
    }

    @Override
    public boolean isMachineUsed(Long machineId) {
        return itemRepository.existsByMachineId(machineId);
    }
}
