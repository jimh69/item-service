package com.example.itemservice.pagination;

/**
 * Represents a sort specification consisting of a column and a direction.
 *
 * @param column  Column name (e.g. "created_at", "price").
 * @param direction Ascending ("asc") or Descending ("desc").
 */
public record SortSpec(String column, String direction) {}
