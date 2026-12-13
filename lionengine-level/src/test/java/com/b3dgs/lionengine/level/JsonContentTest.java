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
package com.b3dgs.lionengine.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.JsonValue;

/**
 * Tests of {@link JsonContent}: the equality and hash of the values a level keeps as read, by kind and content, and
 * not by location (ADR-0380).
 */
final class JsonContentTest
{
    /**
     * Values of the same content are equal, with the same hash, wherever they are written.
     *
     * @param text The value.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"a\": [1, 2.5, \"t\", true, false, null, {}, []]}", "[]", "\"t\"", "-3", "-0.0", "true", "null"
    })
    void testEqual(String text)
    {
        final JsonValue first = LevelReaderTest.json(text);
        final JsonValue second = LevelReaderTest.json("\n  " + text);

        assertTrue(JsonContent.same(first, second));
        assertEquals(JsonContent.hash(first), JsonContent.hash(second));
    }

    /**
     * Values of other kinds or contents differ: the order of members, an integer and a real, the sign of zero.
     *
     * @param first The first value.
     * @param second The second value.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"a\": 1, \"b\": 2}|{\"b\": 2, \"a\": 1}", "{\"a\": 1}|{\"a\": 1, \"b\": 2}", "{\"a\": 1}|{\"a\": 2}",
        "[1, 2]|[1]", "[1, 2]|[1, 3]", "3|3.0", "0.0|-0.0", "\"a\"|\"b\"", "true|false", "null|false", "1|2",
        "1.5|2.5", "{}|[]"
    })
    void testDiffer(String first, String second)
    {
        assertFalse(JsonContent.same(LevelReaderTest.json(first), LevelReaderTest.json(second)));
    }
}
