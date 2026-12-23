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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ParameterBuilder;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link WaterLoader}: a file with every member gives every value, a missing member or group its default
 * (the values of the water of Fox Hop), and each mistake of the format (a value out of its range, an unknown member, a
 * value of the wrong kind, a color with an alpha, another format or version) is reported with its file, line, JSON
 * path and field (REQ-EDIT-002, REQ-DEF-001, REQ-DEF-002, ADR-0032, ADR-0357).
 */
final class WaterLoaderTest
{
    /** Key of the file. */
    private static final ResourceKey KEY = new ResourceKey("water/river.json");
    /** Header of a file, without its braces: not valid alone, the rest line is required. */
    private static final String HEADER = "\"format\": \"lionengine.water\", \"version\": 1";
    /** Header and rest line, the shortest valid file without its braces. */
    private static final String RESTING = HEADER + ", \"line\": 300";
    /** Tolerance of a value read. */
    private static final double TOLERANCE = 1.0e-12;

    /**
     * Builds a file from the header, a rest line and members.
     *
     * @param members The members but the rest line, {@code null} for none.
     * @return The file text, on one line.
     */
    private static String file(String members)
    {
        final String text;
        if (members == null)
        {
            text = "{" + RESTING + "}";
        }
        else
        {
            text = "{" + RESTING + ", " + members + "}";
        }
        return text;
    }

    /**
     * Returns the invalid files, the path of the error and the field it names.
     *
     * @return The cases: file, JSON path, field.
     */
    static Stream<Arguments> invalid()
    {
        return Stream.of(Arguments.of("{" + HEADER + ", \"line\": -1}", "$.line", "line"),
                         Arguments.of("{" + HEADER + ", \"line\": 1.5}", "$.line", "line"),
                         Arguments.of(file("\"band\": 0"), "$.band", "band"),
                         Arguments.of(file("\"tide\": 3"), "$.tide", "tide"),
                         Arguments.of(file("\"tide\": {\"lines\": -1}"), "$.tide.lines", "tide.lines"),
                         Arguments.of(file("\"tide\": {\"seconds\": 0}"), "$.tide.seconds", "tide.seconds"),
                         Arguments.of(file("\"tide\": {\"height\": 2}"), "$.tide.height", "tide.height"),
                         Arguments.of(file("\"ripple\": {\"amplitude\": -0.5}"),
                                      "$.ripple.amplitude",
                                      "ripple.amplitude"),
                         Arguments.of(file("\"ripple\": {\"length\": 0}"), "$.ripple.length", "ripple.length"),
                         Arguments.of(file("\"ripple\": {\"speed\": \"fast\"}"), "$.ripple.speed", "ripple.speed"),
                         Arguments.of(file("\"ripple\": {\"strip\": 0}"), "$.ripple.strip", "ripple.strip"),
                         Arguments.of(file("\"tint\": {\"color\": \"#803896E6\"}"), "$.tint.color", "tint.color"),
                         Arguments.of(file("\"tint\": {\"color\": \"blue\"}"), "$.tint.color", "tint.color"),
                         Arguments.of(file("\"tint\": {\"opacity\": 1.5}"), "$.tint.opacity", "tint.opacity"),
                         Arguments.of(file("\"surface\": {\"opacity\": -0.1}"), "$.surface.opacity", "surface.opacity"),
                         Arguments.of(file("\"layer\": 0.5"), "$.layer", "layer"),
                         Arguments.of(file("\"depth\": 3"), "$.depth", "depth"),
                         Arguments.of("{\"format\": \"lionengine.background\", \"version\": 1}", "$.format", "format"),
                         Arguments.of("{\"format\": \"lionengine.water\", \"version\": 2}", "$.version", "version"));
    }

    /** Provider of the file. */
    private FakeResourceProvider provider;
    /** Resources of the file. */
    private Resources resources;

    /**
     * Creates the test.
     */
    WaterLoaderTest()
    {
        super();
    }

    /**
     * Creates the provider and the resources of each test.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        resources = new Resources(provider);
    }

    /**
     * Stores the file.
     *
     * @param text The file text.
     */
    private void define(String text)
    {
        provider.put(KEY, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Loads the file, and checks that no stream stays open.
     *
     * @return The definition.
     */
    private WaterDefinition load()
    {
        final WaterDefinition definition = new WaterLoader(resources).load(KEY);
        assertEquals(0, provider.getUnclosed());
        return definition;
    }

    /**
     * Loads the file, expects a definition error, and checks that no stream stays open.
     *
     * @return The error.
     */
    private DefinitionException assertDefinitionError()
    {
        final WaterLoader loader = new WaterLoader(resources);
        final DefinitionException error = assertThrows(DefinitionException.class, () -> loader.load(KEY));
        assertEquals(0, provider.getUnclosed());
        assertEquals(KEY.path(), error.getSource());
        return error;
    }

    /**
     * A file with every member gives every value; comments are allowed at every level.
     */
    @Test
    void testFull()
    {
        define("""
            {
              "format": "lionengine.water",
              "version": 1,
              "comment": "A river.",
              "line": 300,
              "band": 5,
              "tide": { "comment": "Slow.", "lines": 3, "seconds": 4.5 },
              "ripple": { "comment": "Quick.", "amplitude": 1.5, "length": 10, "speed": -12, "strip": 3 },
              "tint": { "comment": "Green.", "color": "#20A040", "opacity": 0.3 },
              "surface": { "comment": "White.", "color": "#FFFFFF", "opacity": 0.5 },
              "layer": 4
            }
            """);

        final WaterDefinition definition = load();

        assertEquals(300, definition.getLine());
        assertEquals(5, definition.band);
        assertEquals(3, definition.tideLines);
        assertEquals(4.5, definition.tideSeconds, TOLERANCE);
        assertEquals(1.5, definition.amplitude, TOLERANCE);
        assertEquals(10.0, definition.length, TOLERANCE);
        assertEquals(-12.0, definition.speed, TOLERANCE);
        assertEquals(3, definition.strip);
        assertEquals(0xFF20A040, definition.tintColor);
        assertEquals(0.3F, definition.tintOpacity);
        assertEquals(0xFFFFFFFF, definition.surfaceColor);
        assertEquals(0.5F, definition.surfaceOpacity);
        assertEquals(4, definition.layer);
    }

    /**
     * A file without its rest line is refused, naming the member: a water has no line of its own (ADR-0483).
     */
    @Test
    void testLineRequired()
    {
        define("{" + HEADER + ", \"band\": 7}");

        final DefinitionException error = assertDefinitionError();

        assertEquals("line", error.getParameter());
        assertEquals("$", error.getPath());
    }

    /**
     * A file of a rest line alone gives a still and clear water: no tide, no ripple, no tint and no surface line, bands
     * of one line, in the render layer {@code 0} (ADR-0483).
     */
    @Test
    void testDefaults()
    {
        define(file(null));

        checkDefaults(load());
    }

    /**
     * Empty groups give the defaults of their members.
     */
    @Test
    void testEmptyGroups()
    {
        define(file("\"tide\": {}, \"ripple\": {}, \"tint\": {}, \"surface\": {}"));

        checkDefaults(load());
    }

    /**
     * Checks that a definition has every default.
     *
     * @param definition The definition.
     */
    private static void checkDefaults(WaterDefinition definition)
    {
        assertEquals(300, definition.getLine());
        assertEquals(1, definition.band);
        assertEquals(0, definition.tideLines);
        assertEquals(6.0, definition.tideSeconds, TOLERANCE);
        assertEquals(0.0, definition.amplitude, TOLERANCE);
        assertEquals(14.0, definition.length, TOLERANCE);
        assertEquals(20.0, definition.speed, TOLERANCE);
        assertEquals(2, definition.strip);
        assertEquals(0xFFFFFFFF, definition.tintColor);
        assertEquals(0.0F, definition.tintOpacity);
        assertEquals(0xFFFFFFFF, definition.surfaceColor);
        assertEquals(0.0F, definition.surfaceOpacity);
        assertEquals(0, definition.layer);
    }

    /**
     * Each invalid file is reported at its value, with its field and line.
     *
     * @param text The file.
     * @param path The JSON path of the error.
     * @param field The field named.
     */
    @ParameterizedTest
    @MethodSource("invalid")
    void testInvalid(String text, String path, String field)
    {
        define(text);

        final DefinitionException error = assertDefinitionError();
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(field, error.getParameter(), error.getMessage());
        assertEquals(1, error.getLine());
        assertTrue(error.getColumn() > 1, error.getMessage());
    }

    /**
     * A mistake on a later line is reported on that line.
     */
    @Test
    void testLine()
    {
        define("""
            {
              "format": "lionengine.water",
              "version": 1,
              "line": 440,
              "ripple": {
                "length": -14
              }
            }
            """);

        final DefinitionException error = assertDefinitionError();

        assertEquals(6, error.getLine());
        assertEquals("ripple.length", error.getParameter());
    }

    /**
     * A missing file is a resource error; a {@code null} argument is refused; a reader of chosen limits refuses a
     * file too large for them.
     */
    @Test
    void testArguments()
    {
        final WaterLoader loader = new WaterLoader(resources);
        assertThrows(ResourceException.class, () -> loader.load(KEY));
        assertThrows(IllegalArgumentException.class, () -> new WaterLoader(null));
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        assertThrows(IllegalArgumentException.class, () -> new WaterLoader(resources, null));

        define(file(null));
        assertNotNull(new WaterLoader(resources, new JsonReader()).load(KEY));
        assertEquals(0, provider.getUnclosed());
        final JsonReader small = new JsonReader(8, JsonReader.DEFAULT_MAX_DEPTH, JsonReader.DEFAULT_MAX_STRING_LENGTH);
        final WaterLoader limited = new WaterLoader(resources, small);
        assertThrows(DefinitionException.class, () -> limited.load(KEY));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * The schema of the format is published, the same instance at every call, and closed.
     */
    @Test
    void testSchema()
    {
        assertSame(WaterSchema.SCHEMA, WaterLoader.getSchema());
        assertSame(WaterLoader.getSchema(), WaterLoader.getSchema());
        assertEquals("lionengine.water", WaterLoader.FORMAT);
        assertEquals(1, WaterLoader.VERSION);
        final ParameterBuilder<Integer> late = WaterLoader.getSchema().integer("late").description("Late.");
        assertThrows(IllegalStateException.class, late::required);
    }
}
