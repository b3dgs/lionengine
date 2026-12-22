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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * Test {@link Operation} and {@link OperationGroup} (REQ-EDIT-007): each kind read and written as its JSON object,
 * the factories and the kind of their values, the errors of a malformed operation.
 */
final class OperationTest
{
    /** Source of the operations read. */
    private static final String SOURCE = "patch.json";

    /**
     * Creates the test.
     */
    OperationTest()
    {
        super();
    }

    /**
     * Reads a JSON value.
     *
     * @param json The text.
     * @return The value.
     */
    private static JsonValue json(String json)
    {
        return new JsonReader().read(json, SOURCE);
    }

    /**
     * Writes an operation alone.
     *
     * @param operation The operation.
     * @return The text written.
     */
    private static String write(Operation operation)
    {
        final JsonWriter writer = new JsonWriter();
        operation.write(writer);
        return new String(writer.toBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Writes a value alone.
     *
     * @param value The value.
     * @return The text written.
     */
    private static String write(JsonValue value)
    {
        final JsonWriter writer = new JsonWriter();
        Node.of(value).write(writer);
        return new String(writer.toBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Each kind read from its JSON object is written back to the same object, its members in the order {@code op},
     * {@code path}, {@code from}, {@code value}.
     *
     * @param json The operation, written in the layout of the writer without its final line feed.
     */
    @ParameterizedTest
    @ValueSource(strings = {"{\n  \"op\": \"add\",\n  \"path\": \"/a/-\",\n  \"value\": [\n    1,\n    2.5\n  ]\n}",
                            "{\n  \"op\": \"remove\",\n  \"path\": \"/a/0\"\n}",
                            "{\n  \"op\": \"replace\",\n  \"path\": \"/a~1b\",\n  \"value\": null\n}",
                            "{\n  \"op\": \"move\",\n  \"path\": \"/b\",\n  \"from\": \"/a\"\n}",
                            "{\n  \"op\": \"copy\",\n  \"path\": \"/b\",\n  \"from\": \"/a\"\n}",
                            "{\n  \"op\": \"test\",\n  \"path\": \"\",\n  \"value\": {\n    \"x\": true\n  }\n}"})
    void testReadWrite(String json)
    {
        assertEquals(json + "\n", write(Operation.read(json(json))));
    }

    /**
     * Read operations give their kind, pointers and value; members an operation does not use are ignored (RFC 6902
     * section 4 and appendix A.11).
     */
    @Test
    void testRead()
    {
        final Operation add = Operation.read(json("""
            {"op": "add", "path": "/baz", "value": "qux", "xyz": 123, "from": "not a pointer"}
            """));
        final Operation move = Operation.read(json("""
            {"value": 1, "from": "/a/0", "path": "/b/-", "op": "move"}
            """));

        assertSame(Operation.Kind.ADD, add.getKind());
        assertEquals(JsonPointer.parse("/baz"), add.getPath());
        assertNull(add.getFrom());
        assertEquals("qux", add.getValue().asString());
        assertSame(Operation.Kind.MOVE, move.getKind());
        assertEquals(JsonPointer.parse("/b/-"), move.getPath());
        assertEquals(JsonPointer.parse("/a/0"), move.getFrom());
        assertNull(move.getValue());
    }

    /**
     * A malformed operation is refused with its location and member.
     *
     * @param json The operation.
     * @param message The expected message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"[]|Expected an object, found an array (patch.json:1:1, $)",
                                         "{\"path\": \"/a\"}|Missing value (patch.json:1:1, $, op)",
                                         "{\"op\": \"set\", \"path\": \"/a\"}"
                                             + "|Unknown operation set (patch.json:1:8, $.op, op)",
                                         "{\"op\": 1, \"path\": \"/a\"}"
                                             + "|Expected a string, found an integer (patch.json:1:8, $.op, op)",
                                         "{\"op\": \"remove\"}|Missing value (patch.json:1:1, $, path)",
                                         "{\"op\": \"remove\", \"path\": \"a\"}"
                                             + "|Invalid JSON Pointer, not empty and not starting with /: a "
                                             + "(patch.json:1:26, $.path, path)",
                                         "{\"op\": \"copy\", \"path\": \"/a\"}|Missing value (patch.json:1:1, $, from)",
                                         "{\"op\": \"move\", \"path\": \"/a\", \"from\": \"/~\"}"
                                             + "|Invalid JSON Pointer, ~ not followed by 0 or 1: /~ "
                                             + "(patch.json:1:38, $.from, from)",
                                         "{\"op\": \"test\", \"path\": \"/a\"}|Missing value (patch.json:1:1, $, value)"})
    void testReadError(String json, String message)
    {
        final JsonValue value = json(json);
        final DefinitionException error = assertThrows(DefinitionException.class, () -> Operation.read(value));

        assertEquals(message, error.getMessage());
    }

    /**
     * The factories make each kind with values of their own kind: an integer stays an integer, a real number stays a
     * real number even when integral.
     */
    @Test
    void testFactories()
    {
        assertEquals(JsonValue.Kind.LONG, Operation.add("/a", 1L).getValue().getKind());
        assertEquals(JsonValue.Kind.DOUBLE, Operation.add("/a", 1.0).getValue().getKind());
        assertEquals("1.0", write(Operation.replace("/a", 1.0).getValue()).strip());
        assertEquals("1", write(Operation.replace("/a", 1L).getValue()).strip());
        assertEquals("true", write(Operation.add("/a", true).getValue()).strip());
        assertEquals("false", write(Operation.replace("/a", false).getValue()).strip());
        assertEquals("\"x\"", write(Operation.add("/a", "x").getValue()).strip());
        assertEquals("\"y\"", write(Operation.replace("/a", "y").getValue()).strip());
        assertEquals("-3", write(Operation.test("/a", -3L).getValue()).strip());
        assertEquals("0.5", write(Operation.test("/a", 0.5).getValue()).strip());
        assertEquals("true", write(Operation.test("/a", true).getValue()).strip());
        assertEquals("\"z\"", write(Operation.test("/a", "z").getValue()).strip());
        assertEquals("[]", write(Operation.add("/a", json("[]")).getValue()).strip());
        assertEquals("null", write(Operation.replace("/a", json("null")).getValue()).strip());
        assertEquals("{}", write(Operation.test("/a", json("{}")).getValue()).strip());
        assertSame(Operation.Kind.REMOVE, Operation.remove("/a").getKind());
        assertEquals(JsonPointer.parse("/a"), Operation.move("/a", "/b").getFrom());
        assertEquals(JsonPointer.parse("/b"), Operation.copy("/a", "/b").getPath());
        assertEquals("copy", Operation.copy("/a", "/b").getKind().getName());
    }

    /**
     * An operation made at a pointer is the one made at its text.
     */
    @Test
    void testPointers()
    {
        final JsonPointer pointer = JsonPointer.ROOT.child("a/b").child(1);
        final JsonValue value = json("[1]");
        final String text = "/a~1b/1";
        final OperationGroup built = new OperationGroup(List.of(Operation.test(pointer, value),
                                                                Operation.add(pointer, value),
                                                                Operation.replace(pointer, value),
                                                                Operation.remove(pointer),
                                                                Operation.move(pointer, JsonPointer.parse("/b")),
                                                                Operation.copy(pointer, JsonPointer.parse("/b"))));
        final OperationGroup parsed = new OperationGroup(List.of(Operation.test(text, value),
                                                                 Operation.add(text, value),
                                                                 Operation.replace(text, value),
                                                                 Operation.remove(text),
                                                                 Operation.move(text, "/b"),
                                                                 Operation.copy(text, "/b")));

        assertEquals(EditTesting.text(parsed), EditTesting.text(built));
        assertThrows(IllegalArgumentException.class, () -> Operation.remove((JsonPointer) null));
        assertThrows(IllegalArgumentException.class, () -> Operation.add(pointer, null));
        assertThrows(IllegalArgumentException.class, () -> Operation.copy(null, pointer));
    }

    /**
     * The factories refuse a {@code null} or invalid pointer, a {@code null} value and a value the writer refuses.
     */
    @Test
    void testFactoryErrors()
    {
        final JsonValue value = json("1");

        assertThrows(IllegalArgumentException.class, () -> Operation.add("a", value));
        assertThrows(IllegalArgumentException.class, () -> Operation.add((String) null, value));
        assertThrows(IllegalArgumentException.class, () -> Operation.add("/a", (JsonValue) null));
        assertThrows(IllegalArgumentException.class, () -> Operation.replace("/a", (String) null));
        assertThrows(IllegalArgumentException.class, () -> Operation.test("/a", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> Operation.add("/a", Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> Operation.move((String) null, "/b"));
        assertThrows(IllegalArgumentException.class, () -> Operation.copy("/a", "b"));
        assertThrows(IllegalArgumentException.class, () -> Operation.read(null));
        final Operation operation = Operation.remove("/a");
        assertThrows(IllegalArgumentException.class, () -> operation.write(null));
    }

    /**
     * A group keeps its operations in order and its label; it refuses no operation, {@code null} and a
     * {@code null} operation.
     */
    @Test
    void testGroup()
    {
        final Operation first = Operation.test("/a", 1L);
        final Operation second = Operation.replace("/a", 2L);
        final OperationGroup group = new OperationGroup(List.of(first, second), "drag");
        final OperationGroup unlabeled = new OperationGroup(List.of(first));
        final List<Operation> withNull = Arrays.asList(first, null);
        final List<Operation> empty = List.of();

        assertEquals(2, group.size());
        assertSame(first, group.get(0));
        assertSame(second, group.get(1));
        assertEquals(List.of(first, second), group.getOperations());
        assertEquals("drag", group.getLabel());
        assertNull(unlabeled.getLabel());
        final List<Operation> operations = group.getOperations();
        assertThrows(UnsupportedOperationException.class, () -> operations.add(first));
        assertThrows(IllegalArgumentException.class, () -> new OperationGroup(null));
        assertThrows(IllegalArgumentException.class, () -> new OperationGroup(empty));
        assertThrows(IllegalArgumentException.class, () -> new OperationGroup(withNull, "x"));
    }
}
