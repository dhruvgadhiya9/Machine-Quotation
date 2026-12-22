package com.textilequote.common.api;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

/**
 * Builds safe {@link Pageable}s from request parameters: page size is capped and the sort property
 * must be in an allow-list so arbitrary entity paths cannot be injected.
 */
public final class PageRequests {

    public static final int MAX_SIZE = 100;

    private PageRequests() {
    }

    public static Pageable of(int page, int size, String sort, Set<String> allowedSort, String defaultSort) {
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        int safePage = Math.max(page, 0);
        String property = defaultSort;
        Sort.Direction direction = Sort.Direction.DESC;
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",");
            if (allowedSort.contains(parts[0].trim())) {
                property = parts[0].trim();
                direction = parts.length > 1 && parts[1].trim().equalsIgnoreCase("asc")
                        ? Sort.Direction.ASC : Sort.Direction.DESC;
            }
        }
        return PageRequest.of(safePage, safeSize, Sort.by(direction, property));
    }
}
