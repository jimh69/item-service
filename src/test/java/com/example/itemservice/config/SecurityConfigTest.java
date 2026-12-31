package com.example.itemservice.config;

import com.example.itemservice.controller.ItemController;
import com.example.itemservice.model.Item;
import com.example.itemservice.service.ItemService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ItemController.class, properties = {
        "spring.cloud.config.enabled=false",
        "security.oauth2.enabled=true"
})
@Import(SecurityConfig.class)
class SecurityConfigTest {

    private static final String ITEM_JSON = """
            {"description":"Widget","weight":1.0,"volume":1.0,"upc":"A1B2C3D4E5F6"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ItemService itemService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void getItems_WithoutToken_IsPermitted() throws Exception {
        when(itemService.getAllItems()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/items"))
                .andExpect(status().isOk());
    }

    @Test
    void openApiDocs_WithoutToken_IsNotUnauthenticated() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(result -> assertNotEquals(401, result.getResponse().getStatus()));
    }

    @Test
    void swaggerUi_WithoutToken_IsNotUnauthenticated() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(result -> assertNotEquals(401, result.getResponse().getStatus()));
    }

    @Test
    void createItem_WithoutToken_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ITEM_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createItem_WithAdminRole_IsAllowed() throws Exception {
        Item created = Item.builder()
                .id(UUID.randomUUID())
                .description("Widget")
                .weight(1.0)
                .volume(1.0)
                .upc("A1B2C3D4E5F6")
                .build();
        when(itemService.createItem("Widget", 1.0, 1.0, "A1B2C3D4E5F6"))
                .thenReturn(created);
        when(jwtDecoder.decode("admin-token")).thenReturn(
                jwtWithRoles("item-api", List.of("ADMIN", "USER")));

        mockMvc.perform(post("/api/v1/items")
                        .header("Authorization", "Bearer admin-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ITEM_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Widget"));

        verify(itemService).createItem("Widget", 1.0, 1.0, "A1B2C3D4E5F6");
    }

    @Test
    void createItem_WithNonAdminRole_ReturnsForbidden() throws Exception {
        when(jwtDecoder.decode("user-token")).thenReturn(
                jwtWithRoles("item-api", List.of("USER")));

        mockMvc.perform(post("/api/v1/items")
                        .header("Authorization", "Bearer user-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ITEM_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    void createItem_WithRolesForOtherClient_ReturnsForbidden() throws Exception {
        when(jwtDecoder.decode("other-client-token")).thenReturn(
                jwtWithRoles("some-other-client", List.of("ADMIN")));

        mockMvc.perform(post("/api/v1/items")
                        .header("Authorization", "Bearer other-client-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ITEM_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    void createItem_WithMissingResourceAccessClaim_ReturnsForbiddenWithoutError() throws Exception {
        when(jwtDecoder.decode("no-roles-token")).thenReturn(
                Jwt.withTokenValue("no-roles-token")
                        .header("alg", "RS256")
                        .subject("user-without-roles")
                        .build());

        mockMvc.perform(post("/api/v1/items")
                        .header("Authorization", "Bearer no-roles-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ITEM_JSON))
                .andExpect(status().isForbidden());
    }

    private static Jwt jwtWithRoles(String clientId, List<String> roles) {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("test-user")
                .claim("resource_access", Map.of(clientId, Map.of("roles", roles)))
                .build();
    }
}
