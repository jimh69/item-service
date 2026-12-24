package com.example.itemservice.pagination;

import java.util.List;

/**
 * Metadata returned together with the data array for pagination information.
 */
public record PaginationMeta(
        String nextCursor,
        int limit,
        int maxLimit,
        boolean hasMore,
        int pageSkipMax
) {}
