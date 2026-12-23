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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Tests of the constraints of ADR-0339 on the parameters of a {@link Schema}: the optional parameter without default,
 * the number or range, the count of a list, a number no less than another, the opaque color, the comment of a map, the
 * map keyed by colors and the nested object named with its path; each read, each default and each refusal with its
 * file, line, column, path and parameter (REQ-EDIT-002, REQ-DEF-002).
 */
final class ParameterConstraintTest
{
    /** Source of the test documents. */
    private static final String SOURCE = "parameters.json";
    /** Description of the test parameters. */
    private static final String DESCRIPTION = "A test parameter.";
    /** Name of the speed parameters. */
    private static final String SPEED = "speed";
    /** Name of the frames parameters. */
    private static final String FRAMES = "frames";

    /**
     * Creates the configuration of an object.
     *
     * @param json The object.
     * @return The configuration.
     */
    private static Configuration parameters(String json)
    {
        return new Configuration(new JsonReader().read(json, SOURCE).asObject());
    }

    /**
     * Reads a parameter and expects a refusal.
     *
     * @param parameter The parameter.
     * @param json The object.
     * @return The error.
     */
    private static DefinitionException refused(Parameter<?> parameter, String json)
    {
        final Configuration configuration = parameters(json);
        return assertThrows(DefinitionException.class, () -> parameter.read(configuration));
    }

    /**
     * Checks the location and the parameter of an error, on the first line of its document.
     *
     * @param error The error.
     * @param json The document.
     * @param value The text of the faulty value, from its first character, unique in the document.
     * @param path The expected JSON path.
     * @param parameter The expected parameter.
     */
    private static void assertLocated(DefinitionException error,
                                      String json,
                                      String value,
                                      String path,
                                      String parameter)
    {
        assertEquals(SOURCE, error.getSource());
        assertEquals(1, error.getLine());
        assertEquals(json.indexOf(value) + 1, error.getColumn(), error.getMessage());
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(parameter, error.getParameter(), error.getMessage());
    }

    /**
     * An optional parameter without default gives {@code null} when missing, its presence told by
     * {@link Parameter#isPresent(Configuration)}, which marks nothing as read; a primitive read of the missing member
     * fails.
     */
    @Test
    void testOptionalWithoutDefault()
    {
        final Schema schema = new Schema();
        final Parameter<Integer> columns = schema.integer("columns").description(DESCRIPTION).min(1).optional();
        final Parameter<Double> pivot = schema.real("pivot").description(DESCRIPTION).optional();
        final Parameter<Boolean> flag = schema.bool("flag").description(DESCRIPTION).optional();
        final Parameter<Integer> tint = schema.color("tint").description(DESCRIPTION).optional();
        final Configuration empty = parameters("{}");
        final Configuration written = parameters("{\"columns\": 3, \"pivot\": null}");

        assertFalse(columns.isRequired());
        assertNull(columns.getDefault());
        assertNull(columns.read(empty));
        assertFalse(columns.isPresent(empty));
        assertTrue(columns.isPresent(written));
        assertTrue(pivot.isPresent(written));
        assertThrows(DefinitionException.class, written::checkAllRead);
        assertEquals(3, columns.readInt(written));
        assertThrows(DefinitionException.class, () -> pivot.readDouble(written));
        written.checkAllRead();
        assertThrows(IllegalStateException.class, () -> columns.readInt(empty));
        assertThrows(IllegalStateException.class, () -> pivot.readDouble(empty));
        assertThrows(IllegalStateException.class, () -> flag.readBoolean(empty));
        assertThrows(IllegalStateException.class, () -> tint.readInt(empty));
        assertThrows(IllegalArgumentException.class, () -> columns.isPresent(null));
        final DefinitionException error = refused(columns, "{\"columns\": 0}");
        assertLocated(error, "{\"columns\": 0}", "0", "$.columns", "columns");
    }

    /**
     * A number or a range reads a number as twice the number and an array of two numbers as its minimum and maximum;
     * the unit and the range of its element apply to both.
     */
    @Test
    void testRange()
    {
        final Parameter<List<Double>> speed = new Schema().real(SPEED)
                                                          .unit(Unit.METERS_PER_SECOND)
                                                          .min(0.0)
                                                          .orRange()
                                                          .description(DESCRIPTION)
                                                          .defaultValue(List.of(1.0, 2.0));

        assertEquals(List.of(1.5, 1.5), speed.read(parameters("{\"speed\": 1.5}")));
        assertEquals(List.of(1.0, 3.0), speed.read(parameters("{\"speed\": [1, 3]}")));
        assertEquals(List.of(2.0, 2.0), speed.read(parameters("{\"speed\": [2, 2]}")));
        assertEquals(List.of(1.0, 2.0), speed.read(parameters("{}")));
        final List<Double> read = speed.read(parameters("{\"speed\": 1}"));
        assertThrows(UnsupportedOperationException.class, read::clear);
        assertEquals(Parameter.Type.RANGE, speed.getType());
        assertEquals(Parameter.Type.REAL, speed.getElement().getType());
        assertEquals(Unit.METERS_PER_SECOND, speed.getElement().getUnit());
        assertEquals(Double.valueOf(0.0), speed.getElement().getMin());
        assertEquals(Unit.NONE, speed.getUnit());
        assertNull(speed.getMin());
        final Parameter<List<Integer>> count = new Schema().integer("count")
                                                           .max(9)
                                                           .orRange()
                                                           .description(DESCRIPTION)
                                                           .required();
        assertEquals(List.of(Integer.valueOf(1), Integer.valueOf(4)), count.read(parameters("{\"count\": [1, 4]}")));
        final Configuration tooBig = parameters("{\"count\": [1, 10]}");
        assertThrows(DefinitionException.class, () -> count.read(tooBig));
    }

    /**
     * A range that is not a number nor two numbers, of another size, of a minimum above its maximum, or of a number
     * outside the range, is refused at the faulty value, naming the range.
     */
    @Test
    void testRangeRefused()
    {
        final Parameter<List<Double>> speed = new Schema().real(SPEED)
                                                          .min(0.0)
                                                          .orRange()
                                                          .description(DESCRIPTION)
                                                          .required();
        final String order = "{\"speed\": [2, 1]}";
        final DefinitionException reversed = refused(speed, order);
        assertLocated(reversed, order, "[2", "$.speed", SPEED);
        assertEquals("Minimum above the maximum: 2.0, 1.0 (parameters.json:1:11, $.speed, speed)",
                     reversed.getMessage());
        final String size = "{\"speed\": [1, 2, 3]}";
        assertLocated(refused(speed, size), size, "[1", "$.speed", SPEED);
        final String element = "{\"speed\": [1, \"a\"]}";
        assertLocated(refused(speed, element), element, "\"a\"", "$.speed[1]", SPEED);
        final String below = "{\"speed\": [-1, 2]}";
        assertLocated(refused(speed, below), below, "-1", "$.speed[0]", SPEED);
        final String negative = "{\"speed\": -1}";
        assertLocated(refused(speed, negative), negative, "-1", "$.speed", SPEED);
        final String object = "{\"speed\": {}}";
        assertLocated(refused(speed, object), object, "{}", "$.speed", SPEED);
        final String missing = "{}";
        assertLocated(refused(speed, missing), missing, "{", "$", SPEED);
    }

    /**
     * A list declares its minimum and maximum counts, a list of another count being refused at the list; a list of the
     * same count as another has as many elements when both are present.
     */
    @Test
    void testCounts()
    {
        final Schema schema = new Schema();
        final Parameter<List<Integer>> frames = schema.integer(FRAMES)
                                                      .list()
                                                      .minCount(1)
                                                      .description(DESCRIPTION)
                                                      .required();
        final Parameter<List<Double>> durations = schema.real("durations")
                                                        .list()
                                                        .sameCount(frames)
                                                        .description(DESCRIPTION)
                                                        .optional();
        final Parameter<List<Double>> gravity = schema.real("gravity")
                                                      .list()
                                                      .minCount(2)
                                                      .maxCount(2)
                                                      .description(DESCRIPTION)
                                                      .defaultValue(List.of(0.0, 0.0));

        assertEquals(1, frames.getMinCount());
        assertEquals(Integer.MAX_VALUE, frames.getMaxCount());
        assertSame(frames, durations.getSameCount());
        assertNull(frames.getSameCount());
        assertEquals(2, gravity.getMaxCount());
        final Configuration both = parameters("{\"frames\": [0, 1], \"durations\": [0.5, 0.25]}");
        assertEquals(List.of(0.5, 0.25), durations.read(both));
        assertEquals(List.of(0.5), durations.read(parameters("{\"durations\": [0.5]}")));
        assertEquals(List.of(1.0, 2.0), gravity.read(parameters("{\"gravity\": [1, 2]}")));
        final String empty = "{\"frames\": []}";
        assertLocated(refused(frames, empty), empty, "[]", "$.frames", FRAMES);
        final String one = "{\"gravity\": [1]}";
        assertLocated(refused(gravity, one), one, "[1]", "$.gravity", "gravity");
        final String three = "{\"gravity\": [1, 2, 3]}";
        assertEquals("More elements than 2: 3 (parameters.json:1:13, $.gravity, gravity)",
                     refused(gravity, three).getMessage());
        final String other = "{\"frames\": [0, 1], \"durations\": [0.5]}";
        final DefinitionException error = refused(durations, other);
        assertLocated(error, other, "[0.5]", "$.durations", "durations");
        assertEquals("Not as many elements as frames 2: 1 (parameters.json:1:33, $.durations, durations)",
                     error.getMessage());
    }

    /**
     * A number no less than another member of the same object is compared with its value, or its default when
     * absent; a value below it is refused at the value, naming the number.
     */
    @Test
    void testNotBelow()
    {
        final Schema schema = new Schema();
        final Parameter<Integer> first = schema.integer("first").description(DESCRIPTION).min(0).defaultValue(0);
        final Parameter<Integer> last = schema.integer("last")
                                              .description(DESCRIPTION)
                                              .min(0)
                                              .notBelow(first)
                                              .defaultValue(0);
        final Schema reals = new Schema();
        final Parameter<Double> low = reals.real("low").description(DESCRIPTION).optional();
        final Parameter<Double> high = reals.real("high").description(DESCRIPTION).notBelow(low).required();

        assertSame(first, last.getNotBelow());
        assertNull(first.getNotBelow());
        assertEquals(4, last.readInt(parameters("{\"first\": 1, \"last\": 4}")));
        assertEquals(Integer.valueOf(1), last.read(parameters("{\"first\": 1, \"last\": 1}")));
        assertEquals(2, last.readInt(parameters("{\"last\": 2}")));
        assertEquals(2, last.readInt(parameters("{\"first\": 1.5, \"last\": 2}")));
        assertEquals(0.5, high.readDouble(parameters("{\"low\": 0.25, \"high\": 0.5}")));
        assertEquals(-1.0, high.readDouble(parameters("{\"high\": -1}")));
        final String below = "{\"first\": 2, \"last\": 1}";
        final DefinitionException error = refused(last, below);
        assertLocated(error, below, "1}", "$.last", "last");
        assertEquals("Below the value of first 2: 1 (parameters.json:1:22, $.last, last)", error.getMessage());
        final Configuration boxed = parameters(below);
        assertThrows(DefinitionException.class, () -> last.readInt(boxed));
        final String reversed = "{\"low\": 1.5, \"high\": 1}";
        assertLocated(refused(high, reversed), reversed, "1}", "$.high", "high");
    }

    /**
     * An opaque color reads {@code #RRGGBB} as {@code 0xFFRRGGBB} and refuses a color with alpha at the value.
     */
    @Test
    void testOpaqueColor()
    {
        final Parameter<Integer> tint = new Schema().color("tint").opaque().description(DESCRIPTION).required();
        final Parameter<List<Integer>> tints = new Schema().color("tints")
                                                           .opaque()
                                                           .list()
                                                           .description(DESCRIPTION)
                                                           .required();

        assertTrue(tint.isOpaque());
        assertTrue(tints.getElement().isOpaque());
        assertFalse(tints.isOpaque());
        assertEquals(0xFF102030, tint.readInt(parameters("{\"tint\": \"#102030\"}")));
        assertEquals(Integer.valueOf(0xFF102030), tint.read(parameters("{\"tint\": \"#102030\"}")));
        final String alpha = "{\"tint\": \"#80102030\"}";
        final DefinitionException error = refused(tint, alpha);
        assertLocated(error, alpha, "\"#8", "$.tint", "tint");
        assertEquals(ValueChecks.ERROR_OPAQUE + "#80102030 (parameters.json:1:10, $.tint, tint)", error.getMessage());
        final Configuration primitive = parameters(alpha);
        assertThrows(DefinitionException.class, () -> tint.readInt(primitive));
        final String listed = "{\"tints\": [\"#102030\", \"#FF102030\"]}";
        assertLocated(refused(tints, listed), listed, "\"#FF", "$.tints[1]", "tints");
        assertLocated(refused(tint, "{\"tint\": \"red\"}"), "{\"tint\": \"red\"}", "\"red", "$.tint", "tint");
    }

    /**
     * A map that skips its comment neither reads it as an entry nor reports it as unread; another map reads it as an
     * entry.
     */
    @Test
    void testSkipComment()
    {
        final Schema schema = new Schema();
        final Parameter<Map<String, Integer>> skipped = schema.integer("skipped")
                                                              .map(Parameter.Type.TEXT)
                                                              .skipComment()
                                                              .description(DESCRIPTION)
                                                              .required();
        final Parameter<Map<String, Integer>> entries = schema.integer("entries")
                                                              .map(Parameter.Type.TEXT)
                                                              .description(DESCRIPTION)
                                                              .required();
        final Configuration configuration = parameters("{\"skipped\": {\"a\": 1, \"comment\": \"Note\"}, "
                                                       + "\"entries\": {\"comment\": 2}}");

        assertTrue(skipped.isCommentSkipped());
        assertFalse(entries.isCommentSkipped());
        assertEquals(Map.of("a", Integer.valueOf(1)), skipped.read(configuration));
        assertEquals(Map.of("comment", Integer.valueOf(2)), entries.read(configuration));
        configuration.checkAllRead();
        final String text = "{\"entries\": {\"comment\": \"Note\"}}";
        assertLocated(refused(entries, text), text, "\"Note", "$.entries.comment", "comment");
    }

    /**
     * A map keyed by colors reads each key written {@code #AARRGGBB} in upper case; a key that is not a color, or a
     * color given twice in two forms, is refused at the value of its entry, naming the key as written.
     */
    @Test
    void testColorKeys()
    {
        final Parameter<Map<String, Map<String, Integer>>> templates = new Schema().color("templates")
                                                                                   .map(Parameter.Type.COLOR)
                                                                                   .skipComment()
                                                                                   .map(Parameter.Type.TEXT)
                                                                                   .skipComment()
                                                                                   .description(DESCRIPTION)
                                                                                   .required();

        final Map<String, Map<String, Integer>> read = templates.read(parameters("{\"templates\": {\"red\": "
                                                                                 + "{\"#ff00ff\": \"#FF0000\", "
                                                                                 + "\"#80ffffff\": \"#80FF0000\", "
                                                                                 + "\"comment\": \"Cape\"}}}"));
        assertEquals(List.of("#FFFF00FF", "#80FFFFFF"), List.copyOf(read.get("red").keySet()));
        assertEquals(Integer.valueOf(0xFFFF0000), read.get("red").get("#FFFF00FF"));
        assertEquals(Parameter.Type.COLOR, templates.getElement().getKey().getType());
        assertTrue(templates.getElement().isCommentSkipped());
        final String invalid = "{\"templates\": {\"red\": {\"#FF00F\": \"#FF0000\"}}}";
        assertLocated(refused(templates, invalid), invalid, "\"#FF0000", "$.templates.red['#FF00F']", "#FF00F");
        final String wide = "#FF00F" + (char) 0xFF11;
        final String notAscii = "{\"templates\": {\"red\": {\"" + wide + "\": \"#FF0000\"}}}";
        assertLocated(refused(templates, notAscii), notAscii, "\"#FF0000", "$.templates.red['" + wide + "']", wide);
        final String twice = "{\"templates\": {\"red\": {\"#FF00FF\": \"#FF0000\", \"#ffff00ff\": \"#00FF00\"}}}";
        final DefinitionException error = refused(templates, twice);
        assertLocated(error, twice, "\"#00FF00", "$.templates.red['#ffff00ff']", "#ffff00ff");
        assertTrue(error.getMessage().startsWith(ValueChecks.ERROR_KEY_TWICE + "#ffff00ff"), error.getMessage());
    }

    /**
     * A nested object with dotted names names its members with its own name and a dot in every error: a wrong type, a
     * missing member, a value out of range, an unread member, an error of the factory, and the members of a dotted
     * object inside it.
     */
    @Test
    void testDottedNames()
    {
        final Schema inner = new Schema();
        final Parameter<Double> depth = inner.real("depth").description(DESCRIPTION).min(0.0).required();
        final Schema size = new Schema();
        final Parameter<Double> start = size.real("start").description(DESCRIPTION).min(0.0).defaultValue(1.0);
        final Parameter<Configuration> nested = size.object("inner", inner)
                                                    .dottedNames()
                                                    .description(DESCRIPTION)
                                                    .optional();
        final Parameter<Configuration> group = new Schema().object("size", size)
                                                           .dottedNames()
                                                           .description(DESCRIPTION)
                                                           .optional();

        assertTrue(group.hasDottedNames());
        assertFalse(start.hasDottedNames());
        final String negative = "{\"size\": {\"start\": -1}}";
        final Configuration ranged = group.read(parameters(negative));
        final DefinitionException range = assertThrows(DefinitionException.class, () -> start.read(ranged));
        assertLocated(range, negative, "-1", "$.size.start", "size.start");
        final String text = "{\"size\": {\"start\": \"a\"}}";
        final Configuration typed = group.read(parameters(text));
        assertLocated(assertThrows(DefinitionException.class, () -> start.read(typed)),
                      text,
                      "\"a\"",
                      "$.size.start",
                      "size.start");
        final String unknown = "{\"size\": {\"middle\": 1}}";
        final Configuration root = parameters(unknown);
        assertEquals(1.0, start.readDouble(group.read(root)));
        assertLocated(assertThrows(DefinitionException.class, root::checkAllRead),
                      unknown,
                      "1}",
                      "$.size.middle",
                      "size.middle");
        final String deep = "{\"size\": {\"inner\": {}}}";
        final Configuration below = nested.read(group.read(parameters(deep)));
        assertLocated(assertThrows(DefinitionException.class, () -> depth.read(below)),
                      deep,
                      "{}",
                      "$.size.inner",
                      "size.inner.depth");
        assertEquals("size.start", typed.createError("start", "Refused").getParameter());
    }

    /**
     * The constraints are declared on their types only, with valid other members and counts; a constraint between
     * members is refused on an element, and a range default must be two ordered numbers.
     */
    @Test
    void testDeclarationRefused()
    {
        final Schema schema = new Schema();
        final Parameter<Integer> first = schema.integer("first").description(DESCRIPTION).defaultValue(0);
        final Parameter<List<Integer>> list = schema.integer("list").list().description(DESCRIPTION).required();
        final ParameterBuilder<Integer> number = schema.integer("number").description(DESCRIPTION);
        final ParameterBuilder<List<Integer>> items = schema.integer("items").list().description(DESCRIPTION);
        final ParameterBuilder<Configuration> registered = schema.registeredObject("registered");
        final ParameterBuilder<List<Double>> range = schema.real("range").orRange().description(DESCRIPTION);
        final Parameter<List<Integer>> foreign = new Schema().integer("foreign")
                                                             .list()
                                                             .description(DESCRIPTION)
                                                             .required();

        assertThrows(IllegalStateException.class, () -> number.minCount(1));
        assertThrows(IllegalStateException.class, () -> number.sameCount(list));
        assertThrows(IllegalStateException.class, number::opaque);
        assertThrows(IllegalStateException.class, number::skipComment);
        assertThrows(IllegalStateException.class, number::dottedNames);
        assertThrows(IllegalStateException.class, registered::dottedNames);
        assertThrows(IllegalStateException.class, registered::orRange);
        assertThrows(IllegalStateException.class, () -> items.notBelow(null));
        assertThrows(IllegalArgumentException.class, () -> items.minCount(-1));
        final ParameterBuilder<List<Integer>> maxTwo = items.maxCount(2);
        assertThrows(IllegalArgumentException.class, () -> maxTwo.minCount(3));
        final ParameterBuilder<List<Integer>> minTwo = items.minCount(2);
        assertThrows(IllegalArgumentException.class, () -> minTwo.maxCount(1));
        assertThrows(IllegalArgumentException.class, () -> items.sameCount(null));
        assertThrows(IllegalArgumentException.class, () -> items.sameCount(foreign));
        assertThrows(IllegalArgumentException.class, () -> number.notBelow(null));
        final List<Double> descending = List.of(2.0, 1.0);
        assertThrows(IllegalArgumentException.class, () -> range.defaultValue(descending));
        final List<Double> single = List.of(1.0);
        assertThrows(IllegalArgumentException.class, () -> range.defaultValue(single));
        final ParameterBuilder<Integer> notBelowFirst = number.notBelow(first);
        assertThrows(IllegalStateException.class, notBelowFirst::list);
        final ParameterBuilder<List<Integer>> sameList = items.minCount(0).sameCount(list);
        assertThrows(IllegalStateException.class, sameList::list);
        assertThrows(IllegalStateException.class, () -> range.unit(Unit.METERS));
        assertEquals(2, schema.getCount());
    }
}
