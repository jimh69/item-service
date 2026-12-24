package com.example.itemservice.pagination;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Utility for encoding and decoding opaque cursors.
 *
 * A cursor is a JSON object {@code {"sc":"...", "id":"...", "sort":"...", "filters":"..."}}
 * base64url‑encoded.
 */
public final class CursorCodec {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private CursorCodec() {}

    /**
     * Encode a Java object to a base64url string.
     *
     * @param json the object to encode (typically a Map or POJO)
     * @return base64url string
     */
    public static String encode(Object json) {
        try {
            String jsonStr = MAPPER.writeValueAsString(json);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(jsonStr.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to encode cursor", e);
        }
    }

    /**
     * Decode a base64url string back to a {@link Map}.
     *
     * @param encoded base64url string
     * @return deserialized map, or null if empty/invalid
     */
    public static Map<String, Object> decodeToMap(String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            return null;
        }
        try {
            byte[] decodedBytes = Base64.getUrlDecoder().decode(encoded.replace('-', '+').replace('/', '/'));
            String json = new String(decodedBytes, StandardCharsets.UTF_8);
            Map<String, Object> map = new LinkedHashMap<>();
            JsonNode node = MAPPER.readTree(json);
            if (node.isObject()) {
                if (node.has("sc")) map.put("sc", node.get("sc").asText());
                if (node.has("id")) map.put("id", node.get("id").asText());
                if (node.has("sort")) map.put("sort", node.get("sort").asText());
                if (node.has("filters")) map.put("filters", node.get("filters").asText());
                return map;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }
}

