package com.example.itemservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Security configuration for the Item Service API.
 *
 * <p>The service is a stateless OAuth2 resource server: bearer JWTs issued by
 * Keycloak are validated by Spring Security's OAuth2 Resource Server support.
 * Keycloak client roles are read from the {@code resource_access} claim and
 * mapped to Spring Security {@code ROLE_} authorities.</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final String keycloakClientId;

    /**
     * Constructs the security configuration.
     *
     * @param keycloakClientId the Keycloak client whose roles are mapped to authorities
     */
    public SecurityConfig(
            @Value("${app.security.keycloak.client-id:item-api}") String keycloakClientId) {
        this.keycloakClientId = keycloakClientId;
    }

    /**
     * Defines the stateless security filter chain for the API.
     *
     * <p>Read access to items is public. Write operations require the
     * {@code ADMIN} role. All other endpoints require authentication.</p>
     *
     * @param http the HTTP security builder
     * @return the configured security filter chain
     * @throws Exception if the security configuration cannot be built
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs",
                        "/v3/api-docs/**",
                        "/v3/api-docs.yaml").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/items", "/api/v1/items/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/items", "/api/v1/items/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/v1/items", "/api/v1/items/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/items", "/api/v1/items/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/v1/items", "/api/v1/items/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 ->
                oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakConverter())));

        return http.build();
    }

    /**
     * Creates a converter that maps Keycloak client roles to Spring Security authorities.
     *
     * <p>Roles are read from {@code resource_access.<client-id>.roles} and each
     * role is mapped to {@code ROLE_<role>}. Missing or malformed claims result
     * in an empty authority collection.</p>
     *
     * @return the Keycloak-aware JWT authentication converter
     */
    private JwtAuthenticationConverter keycloakConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(this::extractClientRoles);
        return converter;
    }

    /**
     * Extracts Keycloak client roles from a JWT.
     *
     * @param jwt the validated JWT
     * @return the mapped authorities, or an empty list when roles are absent
     */
    private Collection<GrantedAuthority> extractClientRoles(Jwt jwt) {
        Object resourceAccessClaim = jwt.getClaim("resource_access");
        if (!(resourceAccessClaim instanceof Map<?, ?> resourceAccess)) {
            return List.of();
        }

        Object clientAccess = resourceAccess.get(keycloakClientId);
        if (!(clientAccess instanceof Map<?, ?> client)) {
            return List.of();
        }

        Object rolesClaim = client.get("roles");
        if (!(rolesClaim instanceof Collection<?> roles)) {
            return List.of();
        }

        return roles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
