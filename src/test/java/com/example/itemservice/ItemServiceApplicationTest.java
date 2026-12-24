package com.example.itemservice;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit test for ItemServiceApplication.
 * Verifies the main application class can be loaded and instantiated.
 */
class ItemServiceApplicationTest {

    @Test
    void applicationClass_ShouldInstantiate() {
        ItemServiceApplication app = new ItemServiceApplication();
        assertNotNull(app);
    }
}