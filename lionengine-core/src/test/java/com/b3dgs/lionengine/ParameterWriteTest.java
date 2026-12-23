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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Tests {@link Parameter#write(JsonWriter, Object)}, the reverse of the read of each type, and
 * {@link Parameter#readOr(Configuration, Object, Log)}, the read that one bad member does not stop (ADR-0481).
 */
final class ParameterWriteTest
{
    /** Name of the parameter of the tests. */
    private static final String NAME = "value";
    /** Description of the test parameters. */
    private static final String DESCRIPTION = "A test parameter.";

    /** The schema of the parameters. */
    private final Schema schema = new Schema();
    /** The warnings logged, each with its error. */
    private final List<String> warnings = new ArrayList<>();
    /** The errors logged. */
    private final List<Throwable> errors = new ArrayList<>();
    /** The log. */
    private final Log log = new Log((level, message, error) ->
    {
        assertEquals(LogLevel.WARNING, level);
        warnings.add(message.toString());
        errors.add(error);
    });

    /**
     * Creates the test.
     */
    ParameterWriteTest()
    {
        super();
    }

    /**
     * Reads the text of an object.
     *
     * @param json The object.
     * @return Its configuration.
     */
    private static Configuration parse(String json)
    {
        return new Configuration(new JsonReader().read(json, "test.json").asObject());
    }

    /**
     * Writes a value as the only member of an object.
     *
     * @param <T> The value type.
     * @param parameter The parameter.
     * @param value The value.
     * @return The object, without its indentation and line ends.
     */
    private static <T> String write(Parameter<T> parameter, T value)
    {
        final JsonWriter writer = new JsonWriter();
        writer.beginObject();
        parameter.write(writer, value);
        writer.endObject();
        return new String(writer.toBytes(), StandardCharsets.UTF_8).replace("\n", "").replace("  ", "");
    }

    /**
     * Checks that a value is written in a form that reads back equal.
     *
     * @param <T> The value type.
     * @param parameter The parameter.
     * @param value The value.
     * @param expected The JSON expected for the value.
     */
    private static <T> void check(Parameter<T> parameter, T value, String expected)
    {
        final String json = write(parameter, value);

        assertEquals("{\"value\": " + expected + '}', json);
        assertEquals(value, parameter.read(parse(json)));
    }

    /**
     * Checks that a value is refused, with nothing written.
     *
     * @param <T> The value type.
     * @param parameter The parameter.
     * @param value The value.
     * @return The error.
     */
    private static <T> IllegalArgumentException refused(Parameter<T> parameter, T value)
    {
        final JsonWriter writer = new JsonWriter();
        writer.beginObject();
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> parameter.write(writer, value));
        writer.endObject();
        assertEquals("{}\n", new String(writer.toBytes(), StandardCharsets.UTF_8));
        return error;
    }

    /**
     * The numbers and the booleans, the real number staying one.
     */
    @Test
    void testNumbers()
    {
        check(new Schema().integer(NAME).description(DESCRIPTION).required(), Integer.valueOf(-4), "-4");
        check(new Schema().longInteger(NAME).description(DESCRIPTION).required(),
              Long.valueOf(Long.MAX_VALUE),
              "9223372036854775807");
        check(new Schema().real(NAME).description(DESCRIPTION).required(), Double.valueOf(2.0), "2.0");
        check(new Schema().bool(NAME).description(DESCRIPTION).required(), Boolean.TRUE, "true");
    }

    /**
     * The texts and the colors, an opaque color without its alpha.
     */
    @Test
    void testTexts()
    {
        check(new Schema().text(NAME).description(DESCRIPTION).required(), "a \\ b", "\"a \\\\ b\"");
        check(new Schema().choice(NAME, "low", "high").description(DESCRIPTION).required(), "high", "\"high\"");
        check(new Schema().resourceKey(NAME).description(DESCRIPTION).required(), "a/b.png", "\"a/b.png\"");
        check(new Schema().registryId(NAME).description(DESCRIPTION).required(), "game:foe", "\"game:foe\"");
        final Parameter<Integer> color = new Schema().color(NAME).description(DESCRIPTION).required();
        check(color, Integer.valueOf(0xFF01020A), "\"#01020A\"");
        check(color, Integer.valueOf(0x0001020A), "\"#0001020A\"");
    }

    /**
     * The lists, the ranges and the maps, a range of two same numbers written as one.
     */
    @Test
    void testContainers()
    {
        check(new Schema().integer(NAME).list().description(DESCRIPTION).required(),
              List.of(Integer.valueOf(1), Integer.valueOf(2)),
              "[1,2]");
        final Parameter<List<Double>> range = new Schema().real(NAME).orRange().description(DESCRIPTION).required();
        check(range, List.of(Double.valueOf(1.0), Double.valueOf(1.5)), "[1.0,1.5]");
        check(range, List.of(Double.valueOf(1.0), Double.valueOf(1.0)), "1.0");
        final Map<String, Boolean> map = new LinkedHashMap<>();
        map.put("b", Boolean.TRUE);
        map.put("a", Boolean.FALSE);
        check(new Schema().bool(NAME).map(Parameter.Type.TEXT).description(DESCRIPTION).required(),
              map,
              "{\"b\": true,\"a\": false}");
    }

    /**
     * An object and a free value are written as they were read; a union by the form of its value.
     */
    @Test
    void testObjects()
    {
        final Schema nested = new Schema();
        final Parameter<Integer> size = nested.integer("size").description(DESCRIPTION).required();
        final Parameter<Configuration> object = new Schema().object(NAME, nested)
                                                            .description(DESCRIPTION)
                                                            .dottedNames()
                                                            .required();
        final String json = "{\"value\": {\"comment\": \"kept\",\"size\": 3}}";
        final Configuration read = object.read(parse(json));
        assertEquals(json, write(object, read));
        assertEquals(3, size.readInt(object.read(parse(write(object, read)))));

        final Parameter<JsonValue> free = new Schema().value(NAME).description(DESCRIPTION).required();
        assertEquals(json, write(free, free.read(parse(json))));

        final Schema unions = new Schema();
        final Parameter<Object> union = unions.union(NAME, unions.integer(NAME).form(), unions.text(NAME).form())
                                              .description(DESCRIPTION)
                                              .required();
        check(union, Integer.valueOf(5), "5");
        check(union, "five", "\"five\"");
        assertTrue(refused(union, Boolean.TRUE).getMessage().startsWith(ValueWriters.ERROR_VALUE));
    }

    /**
     * A value the read would refuse is refused, with the reason as cause, and nothing is written.
     */
    @Test
    void testRefused()
    {
        final Parameter<Integer> count = new Schema().integer(NAME)
                                                     .description(DESCRIPTION)
                                                     .max(Integer.valueOf(10))
                                                     .required();
        final IllegalArgumentException error = refused(count, Integer.valueOf(11));
        assertEquals(Parameter.ERROR_WRITTEN + NAME, error.getMessage());
        assertTrue(error.getCause().getMessage().startsWith(ValueChecks.ERROR_MAX), error.getCause().getMessage());

        refused(new Schema().real(NAME).description(DESCRIPTION).required(), Double.valueOf(Double.NaN));
        refused(new Schema().color(NAME).description(DESCRIPTION).opaque().required(), Integer.valueOf(1));
        final Parameter<List<String>> names = new Schema().text(NAME).list().description(DESCRIPTION).required();
        final List<String> withNull = new ArrayList<>();
        withNull.add(null);
        refused(names, withNull);
        final Parameter<List<Integer>> range = new Schema().integer(NAME).orRange().description(DESCRIPTION).required();
        refused(range, List.of(Integer.valueOf(2), Integer.valueOf(1)));
        refused(range, List.of(Integer.valueOf(2)));
        final Parameter<Map<String, String>> skipping = new Schema().text(NAME)
                                                                    .map(Parameter.Type.TEXT)
                                                                    .skipComment()
                                                                    .description(DESCRIPTION)
                                                                    .required();
        refused(skipping, Map.of(Configuration.COMMENT, "lost"));
        final Map<String, String> nullKey = new LinkedHashMap<>();
        nullKey.put(null, "lost");
        refused(skipping, nullKey);
    }

    /**
     * An absent value is written as no member when the parameter reads its absence, and refused otherwise.
     */
    @Test
    void testAbsent()
    {
        final Parameter<String> optional = schema.text(NAME).description(DESCRIPTION).optional();
        assertEquals("{}", write(optional, null));
        refused(new Schema().text(NAME).description(DESCRIPTION).required(), null);
        refused(new Schema().text(NAME).description(DESCRIPTION).defaultValue("a"), null);
        assertThrows(IllegalArgumentException.class, () -> optional.write(null, "a"));
    }

    /**
     * The other member that a number may not be below is not known by a write, and is not checked, nor its default.
     */
    @Test
    void testOtherMember()
    {
        final Parameter<Integer> first = schema.integer("first")
                                               .description(DESCRIPTION)
                                               .defaultValue(Integer.valueOf(5));
        final Parameter<Integer> last = schema.integer(NAME).description(DESCRIPTION).notBelow(first).required();

        assertEquals("{\"value\": 3}", write(last, Integer.valueOf(3)));
    }

    /**
     * A member read without error, and a missing optional one, are given as the strict read gives them, unlogged.
     */
    @Test
    void testLenientKept()
    {
        final Parameter<Integer> count = schema.integer(NAME).description(DESCRIPTION).defaultValue(Integer.valueOf(3));
        final Integer fallback = Integer.valueOf(9);

        assertEquals(4, count.readOr(parse("{\"value\": 4}"), fallback, log));
        assertEquals(3, count.readOr(parse("{}"), fallback, log));
        assertTrue(warnings.isEmpty());
        final Configuration empty = parse("{}");
        assertThrows(IllegalArgumentException.class, () -> count.readOr(empty, fallback, null));
        assertThrows(IllegalArgumentException.class, () -> count.readOr(null, fallback, log));
    }

    /**
     * Each refused member gives its fallback and one warning with the location, and the other members are still read.
     */
    @Test
    void testLenientFallback()
    {
        final Parameter<Integer> level = schema.integer("level")
                                               .description(DESCRIPTION)
                                               .max(Integer.valueOf(9))
                                               .required();
        final Parameter<List<Integer>> scores = schema.integer("scores").list().description(DESCRIPTION).required();
        final Parameter<String> name = schema.text("name").description(DESCRIPTION).required();
        final Parameter<Boolean> sound = schema.bool("sound").description(DESCRIPTION).required();
        final Configuration file = parse("{\"level\": 10, \"scores\": [1, \"2\"], \"sound\": true}");
        final List<Integer> none = List.of();

        assertEquals(1, level.readOr(file, Integer.valueOf(1), log));
        assertSame(none, scores.readOr(file, none, log));
        assertNull(name.readOr(file, null, log));
        assertEquals(Boolean.TRUE, sound.readOr(file, Boolean.FALSE, log));

        assertEquals(List.of(Parameter.WARNING_FALLBACK + "level",
                             Parameter.WARNING_FALLBACK + "scores",
                             Parameter.WARNING_FALLBACK + "name"),
                     warnings);
        assertTrue(errors.get(0).getMessage().contains("test.json:1:11"), errors.get(0).getMessage());
        assertTrue(errors.get(1).getMessage().contains("$.scores[1]"), errors.get(1).getMessage());
        assertTrue(errors.get(2).getMessage().startsWith(Configuration.ERROR_MISSING), errors.get(2).getMessage());
    }
}
