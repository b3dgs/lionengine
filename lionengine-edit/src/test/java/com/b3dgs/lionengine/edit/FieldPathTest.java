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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * Tests of {@link FieldPath}, the rule of a field (ADR-0360): the name, the pointer, the value read and the group of a
 * change of a member, a member of a group, an item of a range or of a list of fixed count and a member of an element
 * of a list of groups, written and absent; the rounding of a real to the decimals of its step.
 */
final class FieldPathTest
{
    /** The schema of a factor. */
    private static final Schema FACTOR = new Schema();
    /** The schema of a layer. */
    private static final Schema LAYER = new Schema();
    /** The schema of the file. */
    private static final Schema SCHEMA = new Schema();
    /** A member: an integer. */
    private static final Parameter<Integer> COUNT;
    /** A boolean. */
    private static final Parameter<Boolean> LOOP;
    /** A choice. */
    private static final Parameter<String> MODE;
    /** A range of reals. */
    private static final Parameter<List<Double>> SPEED;
    /** A list of two reals. */
    private static final Parameter<List<Double>> GRAVITY;
    /** A group. */
    private static final Parameter<Configuration> GROUP;
    /** A list of groups. */
    private static final Parameter<List<Configuration>> LAYERS;
    /** A map of groups. */
    private static final Parameter<Map<String, Configuration>> FACTORS;
    /** A map of integers. */
    private static final Parameter<Map<String, Integer>> SCORES;
    /** The text form of a union. */
    private static final Parameter<String> ICON_KEY;
    /** The object form of a union. */
    private static final Parameter<Configuration> ICON_OBJECT;
    /** A union of a text and a group. */
    private static final Parameter<Object> ICON;

    static
    {
        FACTOR.real("x").description("X.").min(0.0).max(2.0).step(0.01).defaultValue(Double.valueOf(1.0));
        FACTOR.real("y").description("Y.").min(0.0).max(2.0).step(0.01).defaultValue(Double.valueOf(1.0));
        LAYER.text("name").description("Name.").required();
        LAYER.object("factor", FACTOR).description("Factor.").optional();
        COUNT = SCHEMA.integer("count").description("Count.").min(0).max(10).defaultValue(Integer.valueOf(3));
        LOOP = SCHEMA.bool("loop").description("Loop.").defaultValue(Boolean.FALSE);
        MODE = SCHEMA.choice("mode", "A", "B").description("Mode.").defaultValue("A");
        SPEED = SCHEMA.real("speed")
                      .description("Speed.")
                      .min(0.0)
                      .step(0.1)
                      .orRange()
                      .defaultValue(List.of(Double.valueOf(1.0), Double.valueOf(2.0)));
        GRAVITY = SCHEMA.real("gravity")
                        .list()
                        .minCount(2)
                        .maxCount(2)
                        .description("Gravity.")
                        .defaultValue(List.of(Double.valueOf(0.0), Double.valueOf(-9.8)));
        GROUP = SCHEMA.object("factor", FACTOR).description("Factor.").optional();
        LAYERS = SCHEMA.object("layers", LAYER).list().description("Layers.").defaultValue(List.of());
        FACTORS = SCHEMA.object("factors", FACTOR).map(Parameter.Type.TEXT).description("Factors.").optional();
        SCORES = SCHEMA.integer("scores").map(Parameter.Type.TEXT).description("Scores.").optional();
        ICON_KEY = SCHEMA.text("icon").form();
        ICON_OBJECT = SCHEMA.object("icon", FACTOR).form();
        ICON = SCHEMA.union("icon", ICON_KEY, ICON_OBJECT).description("Icon.").optional();
        SCHEMA.close();
    }

    /**
     * Reads a JSON object.
     *
     * @param text The text, with apostrophes for quotes.
     * @return The object.
     */
    private static JsonObject json(String text)
    {
        return new JsonReader().read(EditTesting.quote(text), "test.json").asObject();
    }

    /**
     * Returns the path of the member {@code y} of the factor of an element of the layers.
     *
     * @param index The index of the element.
     * @return The path.
     */
    private static FieldPath layerY(int index)
    {
        return new FieldPath("", LAYERS).element(index).member(LAYER.get(1)).member(FACTOR.get(1));
    }

    /**
     * The table of the rule: a field, a document, a new value, the group expected.
     *
     * @return The cases.
     */
    static Stream<Arguments> cases()
    {
        final FieldPath count = new FieldPath("", COUNT);
        final FieldPath factorY = new FieldPath("", GROUP).member(FACTOR.get(1));
        final FieldPath speedMin = new FieldPath("", SPEED).item(0);
        final FieldPath speedMax = new FieldPath("", SPEED).item(1);
        final FieldPath gravity0 = new FieldPath("", GRAVITY).item(0);
        final FieldPath gravity1 = new FieldPath("", GRAVITY).item(1);
        final FieldPath layerX = new FieldPath("", LAYERS).element(0).member(LAYER.get(1)).member(FACTOR.get(0));
        final String layers = "{'layers': [{'name': 'sky', 'factor': {'x': 0.1}}]}";
        final String bare = "{'layers': [{'name': 'sky'}]}";
        return Stream.of(Arguments.of(count, "{'count': 5}", JsonValues.of(7L), "replace", "/count", "7"),
                         Arguments.of(count, "{}", JsonValues.of(7L), "add", "/count", "7"),
                         Arguments.of(new FieldPath("", LOOP), "{}", JsonValues.of(true), "add", "/loop", "true"),
                         Arguments.of(new FieldPath("", MODE), "{'mode': 'A'}", JsonValues.of("B"), "replace", "/mode", "'B'"),
                         Arguments.of(factorY, "{'factor': {'y': 0.5}}", JsonValues.of(0.3), "replace", "/factor/y",
                                      "0.3"),
                         Arguments.of(factorY, "{'factor': {'x': 0.5}}", JsonValues.of(0.3), "add", "/factor/y",
                                      "0.3"),
                         Arguments.of(factorY, "{}", JsonValues.of(0.3), "add", "/factor", "{'y': 0.3}"),
                         Arguments.of(speedMax, "{'speed': [0.5, 1.5]}", JsonValues.of(2.0), "replace",
                                      "/speed/1", "2.0"),
                         Arguments.of(speedMin, "{'speed': 2}", JsonValues.of(1.0), "replace", "/speed",
                                      "[1.0, 2]"),
                         Arguments.of(speedMax, "{}", JsonValues.of(4.0), "add", "/speed", "[1.0, 4.0]"),
                         Arguments.of(gravity1, "{'gravity': [0.0, -9.8]}", JsonValues.of(-5.0), "replace",
                                      "/gravity/1", "-5.0"),
                         Arguments.of(gravity0, "{}", JsonValues.of(2.0), "add", "/gravity", "[2.0, -9.8]"),
                         Arguments.of(layerX, layers, JsonValues.of(0.2), "replace", "/layers/0/factor/x", "0.2"),
                         Arguments.of(layerY(0), layers, JsonValues.of(0.3), "add", "/layers/0/factor/y", "0.3"),
                         Arguments.of(layerY(0), bare, JsonValues.of(0.3), "add", "/layers/0/factor",
                                      "{'y': 0.3}"),
                         Arguments.of(layerY(1), bare, JsonValues.of(0.3), "add", "/layers/1",
                                      "{'factor': {'y': 0.3}}"));
    }

    /**
     * The group of a change: one operation, a {@code replace} of the pointer when the value is written, otherwise the
     * {@code add} of the first level not written (or the {@code replace} of the range or the list of fixed count
     * above), labeled by the name of the field; {@link FieldPath#write(JsonObject, JsonValue)} gives its operation.
     *
     * @param field The field.
     * @param document The document, with apostrophes for quotes.
     * @param value The new value.
     * @param op The operation expected.
     * @param pointer The pointer expected.
     * @param written The value expected, as JSON text with apostrophes for quotes.
     */
    @ParameterizedTest
    @MethodSource("cases")
    void testChange(FieldPath field, String document, JsonValue value, String op, String pointer, String written)
    {
        final JsonObject root = json(document);
        final OperationGroup group = field.change(root, value);
        final OperationGroup expected = EditTesting.group("[{'op': '" + op + "', 'path': '" + pointer
                                                          + "', 'value': " + written + "}]");

        assertEquals(EditTesting.text(expected), EditTesting.text(group));
        assertEquals(field.getName(), group.getLabel());
        assertEquals(EditTesting.text(expected), EditTesting.text(new OperationGroup(List.of(field.write(root,
                                                                                                         value)))));
    }

    /**
     * The names, pointers, parameters and defaults of the levels; the names below an element of a list of groups
     * start again from its members; the tokens of a member escaped in its pointer.
     */
    @Test
    void testNames()
    {
        final FieldPath speedMin = new FieldPath("", SPEED).item(0);
        assertEquals("speed.min", speedMin.getName());
        assertEquals("/speed/0", speedMin.getPointer());
        assertEquals(Parameter.Type.REAL, speedMin.getParameter().getType());
        assertEquals(Double.valueOf(1.0), speedMin.getDefault());
        assertEquals("speed.max", new FieldPath("", SPEED).item(1).getName());

        final FieldPath gravity1 = new FieldPath("", GRAVITY).item(1);
        assertEquals("gravity.1", gravity1.getName());
        assertEquals(Double.valueOf(-9.8), gravity1.getDefault());

        assertEquals("factor.y", new FieldPath("", GROUP).member(FACTOR.get(1)).getName());
        assertEquals("", new FieldPath("", LAYERS).element(1).getName());
        assertEquals("/layers/1", new FieldPath("", LAYERS).element(1).getPointer());
        assertEquals("factor.y", layerY(1).getName());
        assertEquals("/layers/1/factor/y", layerY(1).getPointer());

        final FieldPath trait = new FieldPath(JsonPointer.ROOT.child("traits").child("game:a/b").getText(), COUNT);
        assertEquals("count", trait.getName());
        assertEquals("/traits/game:a~1b/count", trait.getPointer());
        assertEquals("/a~0b~1c", JsonPointer.ROOT.child("a~b/c").getText());
        assertTrue(FieldPath.isNumber(Parameter.Type.LONG));
        assertFalse(FieldPath.isNumber(Parameter.Type.TEXT));
    }

    /**
     * The value read: written, a range written as one number for both items, absent, in no object.
     */
    @Test
    void testRead()
    {
        final JsonObject root = json("{'speed': 2, 'factor': {'x': 0.5}, 'layers': [{'name': 'sky'}]}");
        final JsonValue min = new FieldPath("", SPEED).item(0).read(root);
        final JsonValue max = new FieldPath("", SPEED).item(1).read(root);
        assertEquals(2L, min.asLong());
        assertEquals(2L, max.asLong());
        assertEquals(0.5, new FieldPath("", GROUP).member(FACTOR.get(0)).read(root).asDouble());
        assertNull(new FieldPath("", GROUP).member(FACTOR.get(1)).read(root));
        assertNull(layerY(0).read(root));
        assertNull(layerY(1).read(root));
        assertNull(new FieldPath("", COUNT).read(root));
        assertNull(new FieldPath("", COUNT).read(null));
    }

    /**
     * The entry of a map and the form of a union (ADR-0362): read, written and added, the names below an entry
     * starting again from its members.
     */
    @Test
    void testEntryAndForm()
    {
        final JsonObject root = json("{'factors': {'a/b': {'x': 0.5}}, 'scores': {'one': 1}, 'icon': {'x': 0.2}}");
        final FieldPath entry = new FieldPath("", FACTORS).entry("a/b");
        final FieldPath x = entry.member(FACTOR.get(0));
        final FieldPath y = entry.member(FACTOR.get(1));
        final FieldPath one = new FieldPath("", SCORES).entry("one");
        final FieldPath iconX = new FieldPath("", ICON).form(1).member(FACTOR.get(0));

        assertEquals("", entry.getName());
        assertEquals("/factors/a~1b", entry.getPointer());
        assertEquals("x", x.getName());
        assertEquals(0.5, x.read(root).asDouble());
        assertNull(y.read(root));
        assertEquals(1L, one.read(root).asLong());
        assertNull(new FieldPath("", SCORES).entry("two").read(root));
        assertEquals("icon", new FieldPath("", ICON).form(0).getName());
        assertEquals(Parameter.Type.OBJECT, new FieldPath("", ICON).form(1).getParameter().getType());
        assertEquals("icon.x", iconX.getName());
        assertEquals(0.2, iconX.read(root).asDouble());

        assertEquals(EditTesting.text(EditTesting.group("[{'op': 'add', 'path': '/factors/a~1b/y', 'value': 0.3}]")),
                     EditTesting.text(y.change(root, JsonValues.of(0.3))));
        assertEquals(EditTesting.text(EditTesting.group("[{'op': 'replace', 'path': '/scores/one', 'value': 4}]")),
                     EditTesting.text(one.change(root, JsonValues.of(4L))));
        assertEquals(EditTesting.text(EditTesting.group("[{'op': 'add', 'path': '/factors', "
                                                        + "'value': {'c': {'y': 0.3}}}]")),
                     EditTesting.text(new FieldPath("", FACTORS).entry("c")
                                                                 .member(FACTOR.get(1))
                                                                 .change(json("{}"), JsonValues.of(0.3))));
        assertEquals(EditTesting.text(EditTesting.group("[{'op': 'replace', 'path': '/icon/x', 'value': 0.4}]")),
                     EditTesting.text(iconX.change(root, JsonValues.of(0.4))));
    }

    /**
     * Any JSON value is written where its parent is absent as where it is written: an object, an array, a text or
     * {@code null} below a level that the operation adds (ADR-0468).
     */
    @Test
    void testStructureBelowAbsentLevel()
    {
        final JsonObject values = json("{'a': {'x': 0.5}, 'b': [1, 'c'], 'd': null, 'e': 'f'}");
        final FieldPath field = new FieldPath("", FACTORS).entry("g").member(FACTOR.get(1));
        for (int i = 0; i < values.size(); i++)
        {
            final JsonValue value = values.getValue(i);
            final Operation operation = field.write(json("{}"), value);

            assertEquals("/factors", operation.getPath().getText());
            assertEquals(value.getKind(), operation.getValue().asObject().get("g").asObject().get("y").getKind());
            final OperationGroup expected = new OperationGroup(List.of(Operation.replace("/factors/g/y", value)));
            assertEquals(EditTesting.text(expected),
                         EditTesting.text(field.change(json("{'factors': {'g': {'y': 1.0}}}"), value)));
        }
    }

    /**
     * A change in no object adds the member.
     */
    @Test
    void testChangeWithoutParent()
    {
        final OperationGroup group = new FieldPath("", COUNT).change(null, JsonValues.of(4L));
        assertEquals(EditTesting.text(EditTesting.group("[{'op': 'add', 'path': '/count', 'value': 4}]")),
                     EditTesting.text(group));
    }

    /**
     * A real rounded half up to the decimals of its step; a whole step keeps no decimal.
     */
    @Test
    void testRound()
    {
        assertEquals(new BigDecimal("0.3"), FieldPath.round(BigDecimal.valueOf(0.30000000000000004), new BigDecimal("0.1")));
        assertEquals(new BigDecimal("1.26"), FieldPath.round(new BigDecimal("1.255"), new BigDecimal("0.01")));
        assertEquals(new BigDecimal("1.25"), FieldPath.round(new BigDecimal("1.25"), new BigDecimal("0.05")));
        assertEquals(new BigDecimal("3"), FieldPath.round(new BigDecimal("2.5"), BigDecimal.ONE));
        assertEquals(new BigDecimal("7"), FieldPath.round(new BigDecimal("7.4"), BigDecimal.TEN));
        assertEquals(new BigDecimal("0.10"), FieldPath.round(new BigDecimal("0.1"), new BigDecimal("0.25")));
    }

    /**
     * A level of the wrong type or an index out of its container is refused.
     */
    @Test
    void testRefused()
    {
        final FieldPath count = new FieldPath("", COUNT);
        final FieldPath speed = new FieldPath("", SPEED);
        final FieldPath group = new FieldPath("", GROUP);
        final Parameter<?> x = FACTOR.get(0);

        assertThrows(IllegalArgumentException.class, () -> count.write(null, null));
        assertThrows(IllegalArgumentException.class, () -> new FieldPath("count", COUNT));
        assertEquals("Not a OBJECT: count",
                     assertThrows(IllegalStateException.class, () -> count.member(x)).getMessage());
        assertEquals("Not a RANGE: factor",
                     assertThrows(IllegalStateException.class, () -> group.item(0)).getMessage());
        assertEquals("Not a LIST: speed",
                     assertThrows(IllegalStateException.class, () -> speed.element(0)).getMessage());
        assertEquals("Invalid index: 2", assertThrows(IllegalArgumentException.class, () -> speed.item(2)).getMessage());
        assertEquals("Invalid index: -1",
                     assertThrows(IllegalArgumentException.class, () -> speed.item(-1)).getMessage());
        assertEquals("Not a MAP: factor",
                     assertThrows(IllegalStateException.class, () -> group.entry("a")).getMessage());
        assertEquals("Not a UNION: factor",
                     assertThrows(IllegalStateException.class, () -> group.form(0)).getMessage());
        final FieldPath icon = new FieldPath("", ICON);
        assertEquals("Invalid index: 2", assertThrows(IllegalArgumentException.class, () -> icon.form(2)).getMessage());
        assertEquals("Invalid index: -1",
                     assertThrows(IllegalArgumentException.class, () -> icon.form(-1)).getMessage());
    }
}
