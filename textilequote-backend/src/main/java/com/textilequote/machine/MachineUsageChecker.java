package com.textilequote.machine;

/**
 * Implemented by modules that reference machines (quotations) so the catalogue can refuse to
 * physically delete a machine that was ever quoted.
 */
public interface MachineUsageChecker {

    boolean isMachineUsed(Long machineId);
}
