package com.example.itemservice.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI/Swagger configuration.
 *
 * <p>Declares the Keycloak OAuth2 password flow so Swagger UI shows an
 * Authorize dialog where a user can sign in with a Keycloak username and
 * password and test the API with that user's roles.</p>
 */
@Configuration
public class OpenApiConfig {

    private final String issuerUri;

    /**
     * Constructs the OpenAPI configuration.
     *
     * @param issuerUri the Keycloak issuer URI configured for the resource server
     */
    public OpenApiConfig(
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri:http://localhost:9080/realms/example}")
            String issuerUri) {
        this.issuerUri = issuerUri;
    }

    /**
     * Defines the OpenAPI document with the Keycloak OAuth2 security scheme.
     *
     * @return the OpenAPI configuration
     */
    @Bean
    public OpenAPI itemServiceOpenApi() {
        String tokenUrl = normalizedIssuerUri() + "/protocol/openid-connect/token";

        SecurityScheme keycloakScheme = new SecurityScheme()
                .type(SecurityScheme.Type.OAUTH2)
                .description("Keycloak OAuth2 password login")
                .flows(new OAuthFlows()
                        .password(new OAuthFlow()
                                .tokenUrl(tokenUrl)
                                .scopes(new Scopes())));

        return new OpenAPI()
                .components(new Components().addSecuritySchemes("keycloak", keycloakScheme))
                .addSecurityItem(new SecurityRequirement().addList("keycloak"));
    }

    private String normalizedIssuerUri() {
        return issuerUri.endsWith("/")
                ? issuerUri.substring(0, issuerUri.length() - 1)
                : issuerUri;
    }
}
