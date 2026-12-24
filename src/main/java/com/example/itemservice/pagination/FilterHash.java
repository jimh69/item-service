package com.example.itemservice.pagination;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * Canonical hash of the filter expression. Currently supports a single filter on {@link Item#description}:
 * {@code description=<value>}.
 */
public class FilterHash {
    /**
     * Computes SHA‑256 hex digest of the normalized filter string.
     *
     * @param filterExpression e.g. "description=test%20keyword" (already percent‑encoded).
     * @return hex string digest.
     */
    public static String compute(String filterExpression) {
        String input = filterExpression.replace("=", "");
        String escaped = input.replace("%", "%20");
        String normalized = "description=" + escaped + "%";
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(normalized.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Unable to compute SHA-256", e);
        }
    }
}
