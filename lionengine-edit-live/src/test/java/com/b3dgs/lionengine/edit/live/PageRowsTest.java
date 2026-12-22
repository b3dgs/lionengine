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
package com.b3dgs.lionengine.edit.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.FieldPath;
import com.b3dgs.lionengine.edit.JsonValues;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.graphics.ParticleLoader;

/**
 * Tests of the rows of a page over the schema of the particles ({@link PageBuilder#expand}, {@link FieldPath}): the names and pointers of the members and items below a member, the value read, the
 * operation of a new value written where the document holds it, or at the first level it does not (ADR-0354, nested
 * parameters of 2026-12-11).
 */
final class PageRowsTest
{
    /** Tolerance of the reals. */
    private static final double DELTA = 1.0E-9;

    /**
     * Reads a JSON object.
     *
     * @param text The text.
     * @return The object.
     */
    private static JsonObject json(String text)
    {
        return new JsonReader().read(LiveTesting.bytes(text), "test").asObject();
    }

    /**
     * Returns the path of a member of the particle schema.
     *
     * @param name The name of the member.
     * @return The path, from the root of the file.
     */
    private static FieldPath particle(String name)
    {
        final Schema schema = ParticleLoader.getSchema();
        FieldPath path = null;
        for (int i = 0; i < schema.getCount(); i++)
        {
            if (schema.get(i).getName().equals(name))
            {
                path = new FieldPath("", schema.get(i));
            }
        }
        return path;
    }

    /**
     * Returns the rows of a member of the particle schema.
     *
     * @param name The name of the member.
     * @return The rows.
     */
    private static List<FieldPath> rows(String name)
    {
        final List<FieldPath> rows = new ArrayList<>();
        PageBuilder.expand(rows, particle(name));
        return rows;
    }

    /**
     * Checks an operation.
     *
     * @param kind The expected kind.
     * @param pointer The expected pointer.
     * @param value The expected value, as JSON text.
     * @param operation The operation.
     */
    private static void assertOperation(Operation.Kind kind, String pointer, String value, Operation operation)
    {
        assertEquals(kind, operation.getKind());
        assertEquals(pointer, operation.getPath().getText());
        final JsonValue expected = json("{\"v\": " + value + "}").get("v");
        assertTrue(JsonValues.same(expected, operation.getValue()), value);
    }

    /**
     * A range gives its minimum and maximum, named and pointed by their item; a group its members, a range in a group
     * the items of the range; a list of fixed count its items.
     */
    @Test
    void testRows()
    {
        final List<FieldPath> speed = rows("speed");
        assertEquals(2, speed.size());
        assertEquals("speed.min", speed.get(0).getName());
        assertEquals("/speed/0", speed.get(0).getPointer());
        assertEquals("speed.max", speed.get(1).getName());
        assertEquals("/speed/1", speed.get(1).getPointer());
        assertEquals(Parameter.Type.REAL, speed.get(0).getParameter().getType());

        final List<FieldPath> size = rows("size");
        assertEquals(4, size.size());
        assertEquals("size.start.min", size.get(0).getName());
        assertEquals("/size/start/0", size.get(0).getPointer());
        assertEquals("size.end.max", size.get(3).getName());

        final List<FieldPath> gravity = rows("gravity");
        assertEquals(2, gravity.size());
        assertEquals("gravity.1", gravity.get(1).getName());
        assertEquals(Double.valueOf(0.0), gravity.get(1).getDefault());

        assertEquals("color.start", rows("color").get(0).getName());
        assertEquals(1, rows("rate").size());
    }

    /**
     * A value written is read and replaced at its pointer; a range written as one number gives it for both items.
     */
    @Test
    void testWritten()
    {
        final JsonObject root = json("""
            {"speed": [0.5, 1.5], "life": 2, "gravity": [0, -9.8]}
            """);
        final FieldPath min = rows("speed").get(0);
        assertEquals(0.5, min.read(root).asDouble(), DELTA);
        assertOperation(Operation.Kind.REPLACE, "/speed/0", "0.6", min.write(root, JsonValues.of(0.6)));
        assertOperation(Operation.Kind.REPLACE,
                        "/gravity/1",
                        "-5.0",
                        rows("gravity").get(1).write(root, JsonValues.of(-5.0)));

        final FieldPath lifeMax = rows("life").get(1);
        assertEquals(2L, lifeMax.read(root).asLong());
        assertOperation(Operation.Kind.REPLACE, "/life", "[2, 3.0]", lifeMax.write(root, JsonValues.of(3.0)));
    }

    /**
     * A value not written is read as absent; its new value is added at the first level not written, the other items
     * of its range or list at their defaults.
     */
    @Test
    void testAbsent()
    {
        final JsonObject root = json("""
            {"size": {"end": 0.1}}
            """);
        final FieldPath speedMax = rows("speed").get(1);
        assertNull(speedMax.read(root));
        assertNull(speedMax.read(null));
        assertOperation(Operation.Kind.ADD, "/speed", "[1.0, 4.0]", speedMax.write(root, JsonValues.of(4.0)));
        assertOperation(Operation.Kind.ADD,
                        "/gravity",
                        "[2.0, 0.0]",
                        rows("gravity").get(0).write(root, JsonValues.of(2.0)));
        assertOperation(Operation.Kind.ADD,
                        "/size/start",
                        "[0.3, 0.25]",
                        rows("size").get(0).write(root, JsonValues.of(0.3)));
        assertOperation(Operation.Kind.ADD,
                        "/opacity",
                        "{\"end\": 0.5}",
                        rows("opacity").get(1).write(root, JsonValues.of(0.5)));
        assertOperation(Operation.Kind.ADD,
                        "/area/shape",
                        "\"CIRCLE\"",
                        rows("area").get(0).write(json("{\"area\": {}}"), JsonValues.of("CIRCLE")));
    }

    /**
     * An element of a list of groups names its rows from its members and points them in the list; a member written
     * is replaced, a member absent from a group of the element added in its group, a group absent added with the
     * one member, an element absent at the end of the list added with the one member (ADR-0356).
     */
    @Test
    void testElement()
    {
        final FieldPath layers = new FieldPath("", GroupLists.LAYERS);
        final FieldPath plain = layers.element(1);
        assertEquals("", plain.getName());
        assertEquals("/layers/1", plain.getPointer());
        final List<FieldPath> rows = new ArrayList<>();
        PageBuilder.expand(rows, plain.member(GroupLists.LAYER.get(1)));
        assertEquals(2, rows.size());
        assertEquals("factor.x", rows.get(0).getName());
        assertEquals("/layers/1/factor/x", rows.get(0).getPointer());

        final JsonObject root = json(GroupLists.FILE);
        assertEquals(0.5, rows.get(0).read(root).asDouble(), DELTA);
        assertOperation(Operation.Kind.REPLACE,
                        "/layers/1/factor/x",
                        "0.7",
                        rows.get(0).write(root, JsonValues.of(0.7)));

        final FieldPath skyY = layers.element(0).member(GroupLists.LAYER.get(1)).member(GroupLists.FACTOR.get(1));
        assertEquals("factor.y", skyY.getName());
        assertNull(skyY.read(root));
        assertOperation(Operation.Kind.ADD, "/layers/0/factor/y", "0.3", skyY.write(root, JsonValues.of(0.3)));

        final JsonObject bare = json("""
            {"layers": [{"name": "sky"}]}
            """);
        assertOperation(Operation.Kind.ADD,
                        "/layers/0/factor",
                        "{\"y\": 0.3}",
                        skyY.write(bare, JsonValues.of(0.3)));
        final FieldPath nextY = layers.element(1).member(GroupLists.LAYER.get(1)).member(GroupLists.FACTOR.get(1));
        assertOperation(Operation.Kind.ADD,
                        "/layers/1",
                        "{\"factor\": {\"y\": 0.3}}",
                        nextY.write(bare, JsonValues.of(0.3)));
    }
}
