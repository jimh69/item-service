package com.example.itemservice.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Unit tests for the JpaConfig configuration class.
 * The class is an empty @Configuration that enables JPA repository scanning.
 */
class JpaConfigTest {

    @Test
    void jpaConfig_ShouldInstantiateWithoutError() {
        JpaConfig config = new JpaConfig();
        // No methods to invoke; instantiation proves the class loads
        assertNotNull(config);
    }
}