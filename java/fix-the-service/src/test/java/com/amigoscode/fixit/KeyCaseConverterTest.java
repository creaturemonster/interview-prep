package com.amigoscode.fixit;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KeyCaseConverterTest {

    @Test
    void projectIsWiredUp() {
        assertThat(KeyCaseConverter.class).isNotNull();
    }

    @Test
    void convertsTopLevelKeys() {
        Map<String, Object> input = Map.of("order_id", "42", "delivery_address", "Carrer de Balmes 1");
        assertThat(KeyCaseConverter.toCamelCase(input))
                .isEqualTo(Map.of("orderId", "42", "deliveryAddress", "Carrer de Balmes 1"));
    }

    @Test
    void convertsKeysAtEveryLevelOfNesting() {
        Map<String, Object> input = Map.of(
                "order_id", "42",
                "delivery_address", Map.of("street_name", "Balmes", "geo_point", Map.of("lat_deg", "41.38")));
        assertThat(KeyCaseConverter.toCamelCase(input)).isEqualTo(Map.of(
                "orderId", "42",
                "deliveryAddress", Map.of("streetName", "Balmes", "geoPoint", Map.of("latDeg", "41.38"))));
    }

    @Test
    void doesNotMutateTheInputOrNestedMaps() {
        Map<String, Object> nested = new LinkedHashMap<>(Map.of("street_name", "Balmes"));
        Map<String, Object> input = new LinkedHashMap<>(Map.of("delivery_address", nested));
        KeyCaseConverter.toCamelCase(input);
        assertThat(input).containsOnlyKeys("delivery_address");
        assertThat(nested).containsOnlyKeys("street_name");
    }

    @Test
    void ignoresLeadingTrailingAndDoubleUnderscores() {
        assertThat(KeyCaseConverter.toCamelCase(Map.of("_order__id_", "42")))
                .isEqualTo(Map.of("orderId", "42"));
    }

    @Test
    void alreadyCamelCaseKeysAreUnchanged() {
        assertThat(KeyCaseConverter.toCamelCase(Map.of("orderId", "42")))
                .isEqualTo(Map.of("orderId", "42"));
    }

    @Test
    void collidingKeysThrowNamingBothOriginals() {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("order_id", "1");
        input.put("orderId", "2");
        assertThatThrownBy(() -> KeyCaseConverter.toCamelCase(input))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("order_id")
                .hasMessageContaining("orderId");
    }

    @Test
    void convertsMapsInsideListsAndListsInsideLists() {
        Map<String, Object> input = Map.of(
                "line_items", List.of(Map.of("item_id", "a"), Map.of("item_id", "b")),
                "tag_groups", List.of(List.of(Map.of("tag_name", "hot"))));
        assertThat(KeyCaseConverter.toCamelCase(input)).isEqualTo(Map.of(
                "lineItems", List.of(Map.of("itemId", "a"), Map.of("itemId", "b")),
                "tagGroups", List.of(List.of(Map.of("tagName", "hot")))));
    }

    @Test
    void doesNotMutateListsInTheInput() {
        List<Object> items = new ArrayList<>(List.of(new LinkedHashMap<>(Map.of("item_id", "a"))));
        Map<String, Object> input = new LinkedHashMap<>(Map.of("line_items", items));
        Object converted = KeyCaseConverter.toCamelCase(input).get("lineItems");
        assertThat(converted).isNotSameAs(items);
        assertThat(items.get(0)).isEqualTo(Map.of("item_id", "a"));
    }

    @Test
    void underscoreOnlyKeyBecomesTheEmptyString() {
        assertThat(KeyCaseConverter.toCamelCase(Map.of("___", "x"))).isEqualTo(Map.of("", "x"));
    }

    @Test
    void nullValuesArePreserved() {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("order_id", null);
        Map<String, Object> result = KeyCaseConverter.toCamelCase(input);
        assertThat(result).containsKey("orderId");
        assertThat(result.get("orderId")).isNull();
    }

    @Test
    void valuesAreNeverChanged() {
        assertThat(KeyCaseConverter.toCamelCase(Map.of("order_id", "snake_case_value")))
                .isEqualTo(Map.of("orderId", "snake_case_value"));
    }
}
