package com.example.itemservice.pagination;

import java.util.List;

/**
 * Immutable record describing pagination parameters for the {@code /api/v1/items} endpoint.
 *
 * @param pageSkip  Number of rows to skip (default 0).
 * @param sort      Sort specification, e.g. "created_at:desc" (default "created_at:desc").
 * @param limit     Maximum rows per page (default 25, max 100).
 * @param cursor    Opaque token returned by the previous response (only meaningful when {@code pageSkip > 0}).
 */
public record PaginationParams(int pageSkip, String sort, int limit, String cursor) {}
