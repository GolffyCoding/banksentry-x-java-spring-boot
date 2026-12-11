package com.banksentryx.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

public final class JsonUtil {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private JsonUtil() {}

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    public static String toJson(Object obj) {
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            throw new RuntimeException("Cannot serialize JSON", e);
        }
    }

    public static <T> T fromJson(String json, Class<T> type) {
        try {
            if (json == null || json.isBlank()) return null;
            return MAPPER.readValue(json, type);
        } catch (Exception e) {
            throw new RuntimeException("Cannot deserialize JSON: " + e.getMessage(), e);
        }
    }

    public static String safeToJson(Object obj) {
        try {
            return toJson(obj);
        } catch (Exception e) {
            return "{}";
        }
    }
}
