package com.textilequote.company;

/**
 * Implemented by modules that need to create per-company defaults when a company registers
 * (roles, tax rates, sample categories, quotation templates, ...). Runs in the registration
 * transaction.
 */
public interface CompanyInitializer {

    void initialize(Company company);

    /** Lower runs first. */
    default int order() {
        return 100;
    }
}
