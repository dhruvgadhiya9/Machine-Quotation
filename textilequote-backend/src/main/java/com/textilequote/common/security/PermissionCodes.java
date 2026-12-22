package com.textilequote.common.security;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Permission codes (seeded into the {@code permissions} table by Flyway) and the default permission
 * sets of the system roles created for every new company.
 */
public final class PermissionCodes {

    public static final String VIEW_COMPANY = "VIEW_COMPANY";
    public static final String UPDATE_COMPANY = "UPDATE_COMPANY";
    public static final String MANAGE_SETTINGS = "MANAGE_SETTINGS";
    public static final String VIEW_USERS = "VIEW_USERS";
    public static final String CREATE_USERS = "CREATE_USERS";
    public static final String UPDATE_USERS = "UPDATE_USERS";
    public static final String DEACTIVATE_USERS = "DEACTIVATE_USERS";
    public static final String MANAGE_ROLES = "MANAGE_ROLES";
    public static final String VIEW_MACHINES = "VIEW_MACHINES";
    public static final String CREATE_MACHINES = "CREATE_MACHINES";
    public static final String UPDATE_MACHINES = "UPDATE_MACHINES";
    public static final String DELETE_UNUSED_MACHINES = "DELETE_UNUSED_MACHINES";
    public static final String VIEW_CUSTOMERS = "VIEW_CUSTOMERS";
    public static final String CREATE_CUSTOMERS = "CREATE_CUSTOMERS";
    public static final String UPDATE_CUSTOMERS = "UPDATE_CUSTOMERS";
    public static final String DEACTIVATE_CUSTOMERS = "DEACTIVATE_CUSTOMERS";
    public static final String VIEW_ALL_QUOTATIONS = "VIEW_ALL_QUOTATIONS";
    public static final String VIEW_OWN_QUOTATIONS = "VIEW_OWN_QUOTATIONS";
    public static final String CREATE_QUOTATIONS = "CREATE_QUOTATIONS";
    public static final String UPDATE_OWN_DRAFTS = "UPDATE_OWN_DRAFTS";
    public static final String UPDATE_ALL_DRAFTS = "UPDATE_ALL_DRAFTS";
    public static final String APPROVE_QUOTATIONS = "APPROVE_QUOTATIONS";
    public static final String ISSUE_QUOTATIONS = "ISSUE_QUOTATIONS";
    public static final String REVISE_QUOTATIONS = "REVISE_QUOTATIONS";
    public static final String DOWNLOAD_QUOTATIONS = "DOWNLOAD_QUOTATIONS";
    public static final String VIEW_REPORTS = "VIEW_REPORTS";
    public static final String EXPORT_REPORTS = "EXPORT_REPORTS";
    public static final String VIEW_AUDIT_LOGS = "VIEW_AUDIT_LOGS";

    public static final List<String> ALL = List.of(VIEW_COMPANY, UPDATE_COMPANY, MANAGE_SETTINGS, VIEW_USERS,
            CREATE_USERS, UPDATE_USERS, DEACTIVATE_USERS, MANAGE_ROLES, VIEW_MACHINES, CREATE_MACHINES,
            UPDATE_MACHINES, DELETE_UNUSED_MACHINES, VIEW_CUSTOMERS, CREATE_CUSTOMERS, UPDATE_CUSTOMERS,
            DEACTIVATE_CUSTOMERS, VIEW_ALL_QUOTATIONS, VIEW_OWN_QUOTATIONS, CREATE_QUOTATIONS, UPDATE_OWN_DRAFTS,
            UPDATE_ALL_DRAFTS, APPROVE_QUOTATIONS, ISSUE_QUOTATIONS, REVISE_QUOTATIONS, DOWNLOAD_QUOTATIONS,
            VIEW_REPORTS, EXPORT_REPORTS, VIEW_AUDIT_LOGS);

    public static final String ROLE_COMPANY_OWNER = "COMPANY_OWNER";
    public static final String ROLE_SALES_MANAGER = "SALES_MANAGER";
    public static final String ROLE_SALES_EXECUTIVE = "SALES_EXECUTIVE";
    public static final String ROLE_CATALOGUE_MANAGER = "CATALOGUE_MANAGER";

    public record DefaultRole(String code, String name, String description, Set<String> permissions) {
    }

    public static final List<DefaultRole> DEFAULT_ROLES = List.of(
            new DefaultRole(ROLE_COMPANY_OWNER, "Company Owner", "Full access to the company account",
                    new LinkedHashSet<>(ALL)),
            new DefaultRole(ROLE_SALES_MANAGER, "Sales Manager", "Manages the sales team, approves and issues quotations",
                    Set.of(VIEW_COMPANY, VIEW_USERS, VIEW_MACHINES, VIEW_CUSTOMERS, CREATE_CUSTOMERS, UPDATE_CUSTOMERS,
                            DEACTIVATE_CUSTOMERS, VIEW_ALL_QUOTATIONS, VIEW_OWN_QUOTATIONS, CREATE_QUOTATIONS,
                            UPDATE_OWN_DRAFTS, UPDATE_ALL_DRAFTS, APPROVE_QUOTATIONS, ISSUE_QUOTATIONS,
                            REVISE_QUOTATIONS, DOWNLOAD_QUOTATIONS, VIEW_REPORTS, EXPORT_REPORTS)),
            new DefaultRole(ROLE_SALES_EXECUTIVE, "Sales Executive", "Creates quotations for own customers",
                    Set.of(VIEW_COMPANY, VIEW_MACHINES, VIEW_CUSTOMERS, CREATE_CUSTOMERS, UPDATE_CUSTOMERS,
                            VIEW_OWN_QUOTATIONS, CREATE_QUOTATIONS, UPDATE_OWN_DRAFTS, REVISE_QUOTATIONS,
                            DOWNLOAD_QUOTATIONS)),
            new DefaultRole(ROLE_CATALOGUE_MANAGER, "Catalogue Manager", "Maintains machines, categories and accessories",
                    Set.of(VIEW_COMPANY, VIEW_MACHINES, CREATE_MACHINES, UPDATE_MACHINES, DELETE_UNUSED_MACHINES,
                            VIEW_CUSTOMERS)));


    private PermissionCodes() {
    }
}
