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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test {@link JsonObject#merge(JsonObject, JsonObject)} and {@link JsonObject#with(String, JsonValue)}: the members,
 * their order and the location of each value in its own document (REQ-DEF-002, REQ-EDIT-008, ADR-0379).
 */
final class JsonObjectMergeTest
{
    /** Source of the base document. */
    private static final String BASE_SOURCE = "objects/crate.json";
    /** Source of the other document. */
    private static final String OVER_SOURCE = "levels/meadow.json";
    /** Member kept from the base. */
    private static final String KEPT = "kept";
    /** Member replaced. */
    private static final String POINTS = "points";
    /** Nested object member. */
    private static final String RANGE = "range";
    /** Array member. */
    private static final String LIST = "list";
    /** Member added by the other object. */
    private static final String ADDED = "added";
    /** The base document. */
    private static final JsonObject BASE = new JsonReader().read("""
        {
          "kept": "file",
          "points": 3,
          "range": {"low": 2, "high": 8},
          "list": [1, 2, 3],
          "flag": {"on": true}
        }""", BASE_SOURCE).asObject();
    /** The other document: its members under {@code values}. */
    private static final JsonObject OVER_ROOT = new JsonReader().read("""
        {
          "values": {
            "points": 5,
            "range": {"high": 9},
            "list": [7],
            "flag": null,
            "added": "level"
          }
        }""", OVER_SOURCE).asObject();
    /** The other object. */
    private static final JsonObject OVER = OVER_ROOT.get("values").asObject();

    /**
     * Returns the member names of an object.
     *
     * @param object The object.
     * @return The names, in order.
     */
    private static List<String> keys(JsonObject object)
    {
        final List<String> keys = new ArrayList<>();
        for (int i = 0; i < object.size(); i++)
        {
            keys.add(object.getKey(i));
        }
        return keys;
    }

    /**
     * The members of the base in their order, replaced by those of the other object, then the added ones.
     */
    @Test
    void testMembers()
    {
        final JsonObject merged = JsonObject.merge(BASE, OVER);

        assertEquals(List.of(KEPT, POINTS, RANGE, LIST, "flag", ADDED), keys(merged));
        assertSame(BASE.get(KEPT), merged.get(KEPT));
        assertSame(OVER.get(POINTS), merged.get(POINTS));
        assertSame(OVER.get(LIST), merged.get(LIST));
        assertEquals(1, merged.get(LIST).asArray().size());
        assertSame(OVER.get("flag"), merged.get("flag"));
        assertSame(OVER.get(ADDED), merged.get(ADDED));
    }

    /**
     * Two objects of one name are merged member by member, the merge located at the object of the base.
     */
    @Test
    void testNestedObject()
    {
        final JsonObject range = JsonObject.merge(BASE, OVER).get(RANGE).asObject();
        final JsonObject baseRange = BASE.get(RANGE).asObject();

        assertEquals(List.of("low", "high"), keys(range));
        assertSame(baseRange.get("low"), range.get("low"));
        assertEquals(9, range.get("high").asInt());
        assertEquals(BASE_SOURCE, range.getSource());
        assertEquals(baseRange.getLine(), range.getLine());
        assertEquals(baseRange.getColumn(), range.getColumn());
        assertEquals("$.range", range.getPath());
    }

    /**
     * Each value keeps its own document: an error located at a value of the other object names its source, line and
     * path; the merged object is located at the base.
     */
    @Test
    void testLocations()
    {
        final JsonObject merged = JsonObject.merge(BASE, OVER);

        final JsonValue points = merged.get(POINTS);
        assertEquals(OVER_SOURCE, points.getSource());
        assertEquals(3, points.getLine());
        assertEquals("$.values.points", points.getPath());
        assertEquals("$.values.range.high", merged.get(RANGE).asObject().get("high").getPath());
        assertEquals("$.range.low", merged.get(RANGE).asObject().get("low").getPath());

        assertEquals(BASE_SOURCE, merged.getSource());
        assertEquals(1, merged.getLine());
        assertEquals(1, merged.getColumn());
        assertEquals("$", merged.getPath());

        final DefinitionException error = assertThrows(DefinitionException.class, points::asString);
        assertEquals(OVER_SOURCE, error.getSource());
        assertEquals(3, error.getLine());
    }

    /**
     * The objects merged are not changed; an empty other object gives the members of the base.
     */
    @Test
    void testUnchanged()
    {
        final JsonObject empty = new JsonReader().read("{}", OVER_SOURCE).asObject();

        JsonObject.merge(BASE, OVER);
        final JsonObject copy = JsonObject.merge(BASE, empty);

        assertEquals(3, BASE.get(POINTS).asInt());
        assertEquals(2, BASE.get(RANGE).asObject().size());
        assertEquals(5, OVER.size());
        assertEquals(keys(BASE), keys(copy));
        assertSame(BASE.get(RANGE), copy.get(RANGE));
    }

    /**
     * An object over a value that is not one replaces it, as a value over an object does.
     */
    @Test
    void testObjectOverValue()
    {
        final JsonObject over = new JsonReader().read("{\"kept\": {\"a\": 1}, \"range\": 4}", OVER_SOURCE)
                                                .asObject();

        final JsonObject merged = JsonObject.merge(BASE, over);

        assertSame(over.get(KEPT), merged.get(KEPT));
        assertSame(over.get(RANGE), merged.get(RANGE));
    }

    /**
     * {@link JsonObject#with(String, JsonValue)} replaces a member in place, or adds it last, located at the object.
     */
    @Test
    void testWith()
    {
        final JsonValue value = OVER.get(POINTS);

        final JsonObject replaced = BASE.with(POINTS, value);
        final JsonObject added = BASE.with(ADDED, value);

        assertEquals(keys(BASE), keys(replaced));
        assertSame(value, replaced.get(POINTS));
        assertSame(BASE.get(KEPT), replaced.get(KEPT));
        assertEquals(List.of(KEPT, POINTS, RANGE, LIST, "flag", ADDED), keys(added));
        assertSame(value, added.get(ADDED));
        assertEquals(BASE_SOURCE, replaced.getSource());
        assertEquals("$", replaced.getPath());
        assertEquals("$.values.points", replaced.get(POINTS).getPath());
        assertEquals(3, BASE.get(POINTS).asInt());
    }

    /**
     * {@code null} arguments are refused.
     */
    @Test
    void testNullRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> JsonObject.merge(null, OVER));
        assertThrows(IllegalArgumentException.class, () -> JsonObject.merge(BASE, null));
        assertThrows(IllegalArgumentException.class, () -> BASE.with(null, OVER));
        assertThrows(IllegalArgumentException.class, () -> BASE.with(KEPT, null));
    }
}
