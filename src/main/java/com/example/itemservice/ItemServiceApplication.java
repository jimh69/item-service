package com.example.itemservice;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main entry point for the Item Service application.
 * 
 * This service provides a RESTful API for managing items with features including:
 * - CRUD operations for items
 * - Pagination and filtering
 * - Resilience patterns (circuit breaker, rate limiter, retry, bulkhead)
 * - OAuth2/JWT authentication via Keycloak
 * - OpenAPI/Swagger documentation
 * - Spring Cloud Config Client for centralized configuration
 */
@SpringBootApplication
public class ItemServiceApplication {

    public static void main(String[] args) {
        // Load .env file early, before Spring Boot starts
        // This allows .env properties to be used for config server connection
        loadDotEnv();
        
        SpringApplication.run(ItemServiceApplication.class, args);
    }

    /**
     * Loads environment variables from .env file into System properties.
     * This must be called before SpringApplication.run() so that
     * properties are available during application context initialization,
     * especially for spring.config.import which is processed very early.
     */
    private static void loadDotEnv() {
        try {
            Dotenv dotenv = Dotenv.configure()
                .directory("./")
                .ignoreIfMalformed()
                .ignoreIfMissing()
                .load();
            
            dotenv.entries().forEach(entry -> 
                System.setProperty(entry.getKey(), entry.getValue())
            );
            
            System.out.println("Loaded " + dotenv.entries().size() + " properties from .env file");
        } catch (Exception e) {
            System.err.println("Warning: Could not load .env file: " + e.getMessage());
        }
    }
}
