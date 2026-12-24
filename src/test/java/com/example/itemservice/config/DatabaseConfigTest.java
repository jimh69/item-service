package com.example.itemservice.config;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the DatabaseConfig configuration class.
 * Verifies that the DataSource bean is properly created and configured.
 * <p>
 * Tests directly instantiate the config class and invoke its methods to
 * exercise the bytecode for JaCoCo coverage without requiring a live
 * PostgreSQL instance.
 */
class DatabaseConfigTest {

    @Test
    void dataSource_ShouldCreateConfiguredDataSource() {
        DatabaseConfig config = new DatabaseConfig();

        DataSource dataSource = config.dataSource(
                "localhost",
                "5432",
                "testdb",
                "postgres",
                "password",
                "org.postgresql.Driver",
                5,
                10000
        );

        assertNotNull(dataSource);
        assertTrue(dataSource instanceof HikariDataSource);
        HikariDataSource hikari = (HikariDataSource) dataSource;
        assertEquals("jdbc:postgresql://localhost:5432/testdb", hikari.getJdbcUrl());
        assertEquals("postgres", hikari.getUsername());
        assertEquals(5, hikari.getMaximumPoolSize());
        assertEquals(10000, hikari.getConnectionTimeout());
    }

    @Test
    void logStartup_ShouldNotThrow() {
        DatabaseConfig config = new DatabaseConfig();
        // Should execute without exception
        config.logStartup();
    }
}