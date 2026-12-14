package com.amigoscode.fixit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Task 3: converts the keys of a nested {@code Map<String, Object>} from snake_case to
 * camelCase, recursively.
 *
 * <p>Decisions, stated up front:
 * <ul>
 *   <li>Values are never changed, only keys. A value that is a map is converted
 *       recursively; a value that is a list has every element converted the same way
 *       (maps inside lists, and lists inside lists, included).</li>
 *   <li>The input map and every nested map/list are not mutated; new collections are returned.</li>
 *   <li>Leading, trailing and double underscores are ignored: {@code _order__id_} becomes
 *       {@code orderId}. A key made only of underscores converts to the empty string {@code ""}.</li>
 *   <li>A key that is already camelCase (no underscores) is unchanged.</li>
 *   <li>Two keys in the same map that convert to the same name (e.g. {@code order_id} and
 *       {@code orderId}) throw {@link IllegalArgumentException} naming both original keys,
 *       instead of silently losing one value.</li>
 *   <li>Null values are preserved as null. A null key throws {@link IllegalArgumentException};
 *       a null input map throws {@link NullPointerException}.</li>
 * </ul>
 */
public final class KeyCaseConverter {

    private KeyCaseConverter() {
    }

    public static Map<String, Object> toCamelCase(Map<String, Object> input) {
        Objects.requireNonNull(input, "input map must not be null");
        Map<String, Object> converted = new LinkedHashMap<>();
        Map<String, String> originalKeyByConvertedKey = new HashMap<>();
        for (Map.Entry<String, Object> entry : input.entrySet()) {
            String originalKey = entry.getKey();
            if (originalKey == null) {
                throw new IllegalArgumentException("map key must not be null");
            }
            String convertedKey = convertKey(originalKey);
            String previousOriginal = originalKeyByConvertedKey.putIfAbsent(convertedKey, originalKey);
            if (previousOriginal != null) {
                throw new IllegalArgumentException(
                        "keys '" + previousOriginal + "' and '" + originalKey
                                + "' both convert to '" + convertedKey + "'");
            }
            converted.put(convertedKey, convertValue(entry.getValue()));
        }
        return converted;
    }

    private static Object convertValue(Object value) {
        return switch (value) {
            case null -> null;
            case Map<?, ?> nested -> toCamelCase(asStringKeyedMap(nested));
            case List<?> list -> convertList(list);
            default -> value;
        };
    }

    private static List<Object> convertList(List<?> list) {
        List<Object> converted = new ArrayList<>(list.size());
        for (Object element : list) {
            converted.add(convertValue(element));
        }
        return converted;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asStringKeyedMap(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }

    /** Converts one key: empty segments (from leading/trailing/repeated underscores) are dropped. */
    static String convertKey(String key) {
        StringBuilder result = new StringBuilder();
        for (String segment : key.split("_")) {
            if (segment.isEmpty()) {
                continue;
            }
            if (result.isEmpty()) {
                result.append(segment);
            } else {
                result.append(Character.toUpperCase(segment.charAt(0)));
                result.append(segment.substring(1));
            }
        }
        return result.toString();
    }
}
