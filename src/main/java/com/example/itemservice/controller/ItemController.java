package com.example.itemservice.controller;

import com.example.itemservice.model.Item;
import com.example.itemservice.pagination.*;
import com.example.itemservice.service.ItemService;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.UUID;

/**
 * REST controller for managing items.
 * 
 * <p>Provides RESTful endpoints for CRUD operations on items.
 * Handles HTTP requests, validates input, and returns appropriate
 * HTTP status codes and responses.</p>
 */
@RestController
@RequestMapping("/api/v1/items")
@RateLimiter(name = "itemServiceRL")
@Bulkhead(name = "itemServiceBH")
@CircuitBreaker(name = "itemServiceCB")
@Retry(name = "itemServiceRetry")
public class ItemController {
    
    private final ItemService itemService;
    
    /**
     * Constructs an ItemController with the specified service.
     *
     * @param itemService the service to use for business logic
     */
    public ItemController(ItemService itemService) {
        this.itemService = itemService;
    }
    
    /**
     * Retrieves a paginated list of items with optional sort, limit, cursor and filter.
     *
     * @param pageSkip    Number of pages to skip (0..5)
     * @param limit       Page size (1..100)
     * @param sort        Sort specification, e.g. "created_at:desc"
     * @param cursor      Opaque cursor returned by previous response
     * @param description Optional case-insensitive description filter
     * @return paginated response containing data + pagination metadata
     */
    @GetMapping
    public ResponseEntity<?> getAllItems(
            @RequestParam(required = false, defaultValue = "0") int pageSkip,
            @RequestParam(required = false, defaultValue = "25") String limit,
            @RequestParam(required = false, defaultValue = "created_at:desc") String sort,
            @RequestParam(required = false, defaultValue = "") String cursor,
            @RequestParam(required = false, defaultValue = "") String description) {

        // Parse and validate sort specification
        String[] sortParts = sort.split(":");
        String sortColumn = sortParts[0];
        String sortDir = sortParts.length > 1 ? sortParts[1].toLowerCase() : "desc";
        boolean desc = sortDir.equals("desc");

        List<String> allowed = List.of("description", "weight", "volume", "upc",
                "quantity", "cost", "price", "created_at");
        if (!allowed.contains(sortColumn)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid sort column: " + sortColumn));
        }

        // Validate limit
        int limitInt;
        try {
            limitInt = Integer.parseInt(limit);
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "limit must be an integer"));
        }
        if (limitInt < 1) {
            return ResponseEntity.badRequest().body(Map.of("error", "limit must be >= 1"));
        }
        if (limitInt > 100) {
            limitInt = 100;
        }

        // Validate page_skip
        if (pageSkip < 0 || pageSkip > 5) {
            return ResponseEntity.badRequest().body(Map.of("error", "page_skip must be between 0 and 5"));
        }

        // Decode and validate cursor if present
        Map<String, Object> cursorObj = null;
        if (!cursor.isEmpty()) {
            cursorObj = CursorCodec.decodeToMap(cursor);
            if (cursorObj == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid cursor"));
            }
            Object embeddedSort = cursorObj.get("sort");
            if (embeddedSort == null || !embeddedSort.toString().equals(sort)) {
                return ResponseEntity.badRequest().body(Map.of("error", "Sort mismatch with cursor"));
            }
            Object embeddedFilters = cursorObj.get("filters");
            String currentFilterHash = FilterHash.compute("description=" + description + "%");
            if (embeddedFilters == null || !embeddedFilters.toString().equals(currentFilterHash)) {
                return ResponseEntity.badRequest().body(Map.of("error", "Filter mismatch with cursor"));
            }
        }

        // Fetch data and apply filter
        List<Item> all = new ArrayList<>(itemService.getAllItems());
        if (!description.isEmpty()) {
            String needle = description.toLowerCase();
            all.removeIf(i -> !i.getDescription().toLowerCase().contains(needle));
        }

        // Sort with id tiebreaker
        List<Item> sorted = sortItems(all, sortColumn, desc);

        // Apply offset / limit
        int start = pageSkip * limitInt;
        int end = Math.min(start + limitInt, sorted.size());
        List<Item> pageData = sorted.subList(Math.min(start, sorted.size()), end);

        boolean hasMore = end < sorted.size();

        // Build next cursor
        String nextCursor = null;
        if (hasMore && !pageData.isEmpty()) {
            Item last = pageData.get(pageData.size() - 1);
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("sc", getSortValue(last, sortColumn));
            c.put("id", last.getId().toString());
            c.put("sort", sort);
            c.put("filters", FilterHash.compute("description=" + description + "%"));
            nextCursor = CursorCodec.encode(c);
        }

        // Build response
        Map<String, Object> pagination = new LinkedHashMap<>();
        pagination.put("next_cursor", nextCursor);
        pagination.put("limit", limitInt);
        pagination.put("max_limit", 100);
        pagination.put("has_more", hasMore);
        pagination.put("page_skip_max", 5);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("data", pageData);
        response.put("pagination", pagination);

        return ResponseEntity.ok(response);
    }
    
    private List<Item> sortItems(List<Item> items, String column, boolean desc) {
        Comparator<Item> cmp = (a, b) -> compareValues(getSortComparable(a, column), getSortComparable(b, column));
        if (desc) {
            cmp = cmp.reversed();
        }
        cmp = cmp.thenComparing(Item::getId);
        List<Item> sorted = new ArrayList<>(items);
        sorted.sort(cmp);
        return sorted;
    }

    private int compareValues(Comparable a, Comparable b) {
        if (a == null && b == null) return 0;
        if (a == null) return -1;
        if (b == null) return 1;
        return a.compareTo(b);
    }

    private Comparable getSortComparable(Object item, String column) {
        Item it = (Item) item;
        return switch (column) {
            case "description" -> it.getDescription();
            case "weight" -> it.getWeight();
            case "volume" -> it.getVolume();
            case "upc" -> it.getUpc();
            case "quantity" -> it.getQuantity();
            case "cost" -> it.getCost();
            case "price" -> it.getPrice();
            case "created_at" -> it.getCreatedAt();
            default -> "";
        };
    }

    private String getSortValue(Object item, String column) {
        Item it = (Item) item;
        return switch (column) {
            case "description" -> it.getDescription();
            case "weight" -> String.valueOf(it.getWeight());
            case "volume" -> String.valueOf(it.getVolume());
            case "upc" -> it.getUpc();
            case "quantity" -> String.valueOf(it.getQuantity());
            case "cost" -> it.getCost() != null ? it.getCost().toString() : "";
            case "price" -> it.getPrice() != null ? it.getPrice().toString() : "";
            case "created_at" -> it.getCreatedAt() != null ? it.getCreatedAt().toString() : "";
            default -> "";
        };
    }

    /**
     * Retrieves an item by its unique identifier.
     *
     * @param id the UUID of the item
     * @return the item if found, 404 if not found
     */
    @GetMapping("/{id}")
    public ResponseEntity<Item> getItemById(@PathVariable UUID id) {
        return itemService.getItemById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
    
    /**
     * Retrieves an item by its UPC code.
     *
     * @param upc the UPC code of the item
     * @return the item if found, 404 if not found
     */
    @GetMapping("/upc/{upc}")
    public ResponseEntity<Item> getItemByUpc(@PathVariable String upc) {
        return itemService.getItemByUpc(upc)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
    
    /**
     * Creates a new item.
     *
     * @param item the item to create (must be valid)
     * @return the created item with 201 Created status
     */
    @PostMapping
    public ResponseEntity<Item> createItem(@Valid @RequestBody Item item) {
        Item createdItem = itemService.createItem(
                item.getDescription(),
                item.getWeight(),
                item.getVolume(),
                item.getUpc()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(createdItem);
    }
    
    /**
     * Updates an existing item.
     *
     * @param id the UUID of the item to update
     * @param item the updated item data
     * @return the updated item if found, 404 if not found
     */
    @PutMapping("/{id}")
    public ResponseEntity<Item> updateItem(@PathVariable UUID id, @Valid @RequestBody Item item) {
        try {
            Item updatedItem = itemService.updateItem(
                    id,
                    item.getDescription(),
                    item.getWeight(),
                    item.getVolume(),
                    item.getUpc(),
                    item.getQuantity(),
                    item.getCost(),
                    item.getPrice()
            );
            return ResponseEntity.ok(updatedItem);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }
    
    /**
     * Deletes an item by its unique identifier.
     *
     * @param id the UUID of the item to delete
     * @return 204 No Content if deleted, 404 if not found
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteItem(@PathVariable UUID id) {
        try {
            itemService.deleteItem(id);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }
    
    /**
     * Searches for items by description (case-insensitive partial match).
     *
     * @param description the description to search for
     * @return a list of matching items
     */
    @GetMapping("/search")
    public ResponseEntity<List<Item>> searchItems(@RequestParam String description) {
        List<Item> items = itemService.searchItems(description);
        return ResponseEntity.ok(items);
    }
}
