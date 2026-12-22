package com.textilequote.common.security;

import java.util.Set;

/**
 * The authenticated principal. {@code companyId} is the only source of tenant identity in the
 * application: it comes from the verified JWT/session, never from request payloads.
 */
public record CurrentUser(Long userId, Long companyId, Long sessionId, String email, String fullName,
                          String roleCode, Set<String> permissions) {

    public boolean has(String permission) {
        return permissions.contains(permission);
    }

    public boolean hasAny(String... codes) {
        for (String code : codes) {
            if (permissions.contains(code)) {
                return true;
            }
        }
        return false;
    }
}
