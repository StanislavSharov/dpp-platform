package com.stanislavsharov.dpp.common.jsonschema;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.*;

/** Defensive copies of JSON objects; this does not validate a JSON Schema. */
public final class JsonObjects {
    private JsonObjects() {}

    public static Map<String, Object> copy(Map<String, Object> source) {
        if (source == null) throw new IllegalArgumentException("JSON object cannot be null");
        return copyObject(source, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private static Map<String, Object> copyObject(Map<?, ?> source, Set<Object> ancestors) {
        if (!ancestors.add(source)) {
            throw new IllegalArgumentException("JSON cannot contain cyclic references");
        }
        try {
            Map<String, Object> result = new LinkedHashMap<>();
            source.forEach((key, value) -> {
                if (!(key instanceof String text)) {
                    throw new IllegalArgumentException("JSON object keys must be strings");
                }
                result.put(text, copyValue(value, ancestors));
            });
            return Collections.unmodifiableMap(result);
        } finally {
            ancestors.remove(source);
        }
    }

    private static Object copyValue(Object value, Set<Object> ancestors) {
        if (value instanceof Map<?, ?> map) return copyObject(map, ancestors);
        if (value instanceof List<?> list) {
            if (!ancestors.add(list)) throw new IllegalArgumentException("JSON cannot contain cyclic references");
            try {
                List<Object> result = new ArrayList<>();
                list.forEach(item -> result.add(copyValue(item, ancestors)));
                return Collections.unmodifiableList(result);
            } finally {
                ancestors.remove(list);
            }
        }
        if (value == null || value instanceof String || value instanceof Boolean
                || value instanceof Byte || value instanceof Short || value instanceof Integer
                || value instanceof Long || value instanceof BigInteger || value instanceof BigDecimal
                || (value instanceof Double d && Double.isFinite(d))) return value;
        if (value instanceof Float f && Float.isFinite(f)) return Double.valueOf(f.toString());
        throw new IllegalArgumentException("data must contain only JSON objects, lists and scalar values");
    }

}
