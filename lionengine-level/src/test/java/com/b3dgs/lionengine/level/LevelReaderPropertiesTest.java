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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * Tests of the level properties read by {@link LevelReader} through the schema the game gives: every value read through
 * its parameter, in nested objects, lists, maps, unions and alternatives, a member no parameter reads refused at its
 * place, a required property refused when the level has none (REQ-EDIT-008, ADR-0333, ADR-0380).
 */
final class LevelReaderPropertiesTest
{
    /** The schema of the level properties of a game: a time limit, required. */
    static final Schema TIME = new Schema();
    /** The time limit. */
    static final Parameter<Integer> TIME_LIMIT = TIME.integer("timeLimit")
                                                     .description("Time to finish the level.")
                                                     .unit(Unit.SECONDS)
                                                     .min(1)
                                                     .required();

    /** A point. */
    private static final Schema POINT = new Schema();
    /** The coordinate of a point. */
    private static final Parameter<Double> POINT_X = POINT.real("x").description("Coordinate.").required();
    /** The schema of every kind of member. */
    private static final Schema RICH = new Schema();
    /** An optional number. */
    private static final Parameter<Integer> RICH_TIME = RICH.integer("timeLimit")
                                                            .description("Time.")
                                                            .defaultValue(Integer.valueOf(60));
    /** A nested object. */
    private static final Parameter<Configuration> GOAL = RICH.object("goal", POINT)
                                                             .description("Goal.")
                                                             .defaultValue(null);
    /** A list of objects. */
    private static final Parameter<List<Configuration>> CHECKPOINTS = RICH.object("checkpoints", POINT)
                                                                          .list()
                                                                          .description("Checkpoints.")
                                                                          .defaultValue(List.of());
    /** A map of objects. */
    private static final Parameter<Map<String, Configuration>> SCORES = RICH.object("scores", POINT)
                                                                            .map(Parameter.Type.TEXT)
                                                                            .description("Scores.")
                                                                            .defaultValue(Map.of());
    /** A union of a number and an object. */
    private static final Parameter<Object> BONUS = RICH.union("bonus",
                                                              RICH.real("bonus").form(),
                                                              RICH.object("bonus", POINT).form())
                                                       .description("Bonus.")
                                                       .optional();
    /** The text of a group. */
    private static final Parameter<String> WEATHER = RICH.text("weather").description("Weather.").required();
    /** The flag of a group. */
    private static final Parameter<Boolean> NIGHT = RICH.bool("night").description("Night.").required();

    static
    {
        RICH.alternatives("sky")
            .description("Sky.")
            .alternative(WEATHER.getName(), WEATHER)
            .alternative(NIGHT.getName(), NIGHT)
            .optional();
        RICH.close();
        TIME.close();
    }

    /**
     * Reads a level of a schema of properties.
     *
     * @param properties The members of the properties.
     * @param schema The schema.
     * @return The level.
     */
    private static Level read(String properties, Schema schema)
    {
        return LevelReader.read(LevelReaderTest.json(level(properties)), schema, null);
    }

    /**
     * Builds a level of properties.
     *
     * @param properties The members of the properties, {@code null} for none.
     * @return The text, on one line.
     */
    private static String level(String properties)
    {
        final String header = "{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 1, \"height\": 1";
        final String text;
        if (properties == null)
        {
            text = header + "}";
        }
        else
        {
            text = header + ", \"properties\": {" + properties + "}}";
        }
        return text;
    }

    /**
     * Returns the invalid properties, the path of the error and the member it names.
     *
     * @return The cases: properties, schema, JSON path, member.
     */
    static Stream<Arguments> invalid()
    {
        return Stream.of(Arguments.of("", TIME, "$.properties", "timeLimit"),
                         Arguments.of("\"timeLimit\": 0", TIME, "$.properties.timeLimit", "timeLimit"),
                         Arguments.of("\"timeLimit\": \"long\"", TIME, "$.properties.timeLimit", "timeLimit"),
                         Arguments.of("\"timeLimit\": 3, \"foo\": 1", TIME, "$.properties.foo", "foo"),
                         Arguments.of("\"goal\": {\"x\": 1, \"z\": 1}", RICH, "$.properties.goal.z", "z"),
                         Arguments.of("\"goal\": {}", RICH, "$.properties.goal", "x"),
                         Arguments.of("\"checkpoints\": [{\"x\": 1}, {\"x\": 2, \"z\": 1}]",
                                      RICH,
                                      "$.properties.checkpoints[1].z",
                                      "z"),
                         Arguments.of("\"scores\": {\"a\": {\"z\": 1, \"x\": 1}}", RICH, "$.properties.scores.a.z", "z"),
                         Arguments.of("\"bonus\": {\"x\": 1, \"z\": 1}", RICH, "$.properties.bonus.z", "z"),
                         Arguments.of("\"bonus\": \"big\"", RICH, "$.properties.bonus", "bonus"),
                         Arguments.of("\"weather\": \"rain\", \"night\": true", RICH, "$.properties.night", "night"));
    }

    /**
     * Each mistake in the properties is refused at its place.
     *
     * @param properties The members of the properties.
     * @param schema The schema of the properties.
     * @param path The JSON path of the faulty value.
     * @param member The member the error names.
     */
    @ParameterizedTest
    @MethodSource("invalid")
    void testInvalid(String properties, Schema schema, String path, String member)
    {
        final JsonValue root = LevelReaderTest.json(level(properties));

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, schema, null));
        assertEquals(LevelReaderTest.SOURCE, error.getSource(), error.getMessage());
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(member, error.getParameter(), error.getMessage());
    }

    /**
     * Properties of every kind of member are read and kept as written.
     */
    @Test
    void testRich()
    {
        final Level level = read("\"timeLimit\": 30, \"goal\": {\"x\": 1}, \"checkpoints\": [{\"x\": 2}],"
                                 + " \"scores\": {\"a\": {\"x\": 3}}, \"bonus\": {\"x\": 4}, \"weather\": \"rain\"",
                                 RICH);

        final Configuration properties = new Configuration(level.properties());
        assertEquals(30, RICH_TIME.readInt(properties));
        assertEquals(1.0, POINT_X.readDouble(GOAL.read(properties)));
        assertEquals(1, CHECKPOINTS.read(properties).size());
        assertEquals(1, SCORES.read(properties).size());
        assertEquals("rain", WEATHER.read(properties));
        assertEquals(1, BONUS.formOf(BONUS.read(properties)));
        assertEquals(2, read("\"bonus\": 2.5, \"night\": true", RICH).properties().size());
    }

    /**
     * A level without properties is read when its schema requires none, and refused at its root, naming the property,
     * when it requires one.
     */
    @Test
    void testAbsent()
    {
        assertEquals(0, read(null, RICH).properties().size());

        final JsonValue root = LevelReaderTest.json(level(null));
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, TIME, null));
        assertEquals("$", error.getPath(), error.getMessage());
        assertEquals("properties", error.getParameter(), error.getMessage());
        assertTrue(error.getMessage().startsWith(LevelFile.ERROR_MISSING + "timeLimit"), error.getMessage());
    }
}
