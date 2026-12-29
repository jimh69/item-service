package com.example.itemservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenApiConfigTest {

    @Test
    void openApiDefinesKeycloakPasswordFlow() {
        OpenAPI openApi = new OpenApiConfig("http://localhost:9080/realms/example/")
                .itemServiceOpenApi();

        SecurityScheme scheme = openApi.getComponents().getSecuritySchemes().get("keycloak");
        assertNotNull(scheme);
        assertEquals(SecurityScheme.Type.OAUTH2, scheme.getType());

        OAuthFlow passwordFlow = scheme.getFlows().getPassword();
        assertNotNull(passwordFlow);
        assertEquals(
                "http://localhost:9080/realms/example/protocol/openid-connect/token",
                passwordFlow.getTokenUrl());

        assertTrue(openApi.getSecurity().stream()
                .anyMatch(requirement -> requirement.containsKey("keycloak")));
    }
}
