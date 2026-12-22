/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.edit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * Tests of {@link JsonValues}: the values made from Java ones, and the comparison by content (ADR-0468).
 */
final class JsonValuesTest
{
    /**
     * Reads a value.
     *
     * @param text The text, with apostrophes for quotes.
     * @return The value.
     */
    private static JsonValue json(String text)
    {
        return new JsonReader().read(EditTesting.quote(text), "test.json");
    }

    /**
     * Each value keeps its kind and content.
     */
    @Test
    void testOf()
    {
        assertEquals(JsonValue.Kind.LONG, JsonValues.of(Long.MIN_VALUE).getKind());
        assertEquals(Long.MIN_VALUE, JsonValues.of(Long.MIN_VALUE).asLong());
        assertEquals(JsonValue.Kind.DOUBLE, JsonValues.of(1.0).getKind());
        assertEquals(1.0, JsonValues.of(1.0).asDouble());
        assertEquals(JsonValue.Kind.DOUBLE, JsonValues.of(0.1).getKind());
        assertTrue(JsonValues.of(true).asBoolean());
        assertEquals("a\"\n", JsonValues.of("a\"\n").asString());
        assertThrows(IllegalArgumentException.class, () -> JsonValues.of(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> JsonValues.of(null));
    }

    /**
     * Two values are the same by content, whatever the order of the members and their places in their files.
     */
    @Test
    void testSame()
    {
        assertTrue(JsonValues.same(json("{'a': [1, 2.5, 'x', true, null], 'b': {}}"),
                                   json("{'b': {},\n 'a': [1, 2.5, 'x', true, null]}")));
        assertTrue(JsonValues.same(json("null"), json("null")));
    }

    /**
     * Two values differ by their kind, an integer and a real included, their members, their elements, their order and
     * their content.
     *
     * @param first The first value, with apostrophes for quotes.
     * @param second The second value.
     */
    @ParameterizedTest
    @CsvSource(quoteCharacter = '#', delimiter = '|', value =
    {
        "{'a': 1}|{'a': 1.0}", "{'a': 1}|{'b': 1}", "{'a': 1}|{'a': 1, 'b': 2}", "[1, 2]|[2, 1]", "[1]|[1, 1]",
        "'x'|'y'", "1.5|2.5", "true|false", "1|2"
    })
    void testDifferent(String first, String second)
    {
        assertFalse(JsonValues.same(json(first), json(second)));
    }
}
