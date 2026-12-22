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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test {@link ThemeLoader}: every member read, the defaults, the quantization at 4 bits, each refusal reported at its
 * line and field, and the files a theme names read by their own loaders (REQ-RASTER-006, REQ-DEF-002, ADR-0439).
 */
final class ThemeLoaderTest
{
    /** A theme with every member. */
    private static final String FULL = """
        "comment": "Every member.",
        "colorDepth": 8,
        "steps": 4,
        "sky": {"anchor": "HORIZON", "band": 10,
                "stops": [{"line": -20, "color": "#000000"}, {"line": 0, "color": "#FF8040"}]},
        "gradation": {"palette": "theme/palette.png", "band": 8,
                      "colors": [{"source": "#405060",
                                  "stops": [{"line": 0, "color": "#000000"}, {"line": 32, "color": "#FFFFFF"}]}]},
        "tints": [{"group": "enemies", "color": "#FF0000", "amount": 0.25}, {"group": "foreground", "color": "#00FF00"}],
        "background": "theme/hills.json",
        "water": "theme/pond.json"
        """;

    /**
     * The invalid files, each with the JSON path of its error and the field it names.
     *
     * @return The files, the paths and the fields.
     */
    static Stream<Arguments> invalid()
    {
        return Stream.of(Arguments.of("\"colorDepth\": 6", "$.colorDepth", "colorDepth"),
                         Arguments.of("\"colorDepth\": 2", "$.colorDepth", "colorDepth"),
                         Arguments.of("\"steps\": 1", "$.steps", "steps"),
                         Arguments.of("\"steps\": 65", "$.steps", "steps"),
                         Arguments.of("\"sky\": {\"stops\": []}", "$.sky.stops", "sky.stops"),
                         Arguments.of("\"sky\": {\"band\": 0, \"stops\": [{\"line\": 0, \"color\": \"#000000\"}]}",
                                      "$.sky.band",
                                      "sky.band"),
                         Arguments.of("\"sky\": {\"stops\": [{\"line\": 4, \"color\": \"#000000\"},"
                                      + " {\"line\": 4, \"color\": \"#000000\"}]}",
                                      "$.sky.stops[1].line",
                                      "sky.stops.line"),
                         Arguments.of("\"gradation\": {\"palette\": \"theme/palette.png\", \"colors\": [{\"source\":"
                                      + " \"#FFFFFF\", \"stops\": [{\"line\": 0, \"color\": \"#000000\"}]}]}",
                                      "$.gradation.colors[0].source",
                                      "gradation.colors.source"),
                         Arguments.of("\"gradation\": {\"palette\": \"theme/palette.png\", \"colors\": [{\"source\":"
                                      + " \"#102030\", \"stops\": [{\"line\": 0, \"color\": \"#000000\"}]},"
                                      + " {\"source\": \"#102030\", \"stops\": [{\"line\": 0, \"color\":"
                                      + " \"#000000\"}]}]}",
                                      "$.gradation.colors[1].source",
                                      "gradation.colors.source"),
                         Arguments.of("\"gradation\": {\"palette\": \"theme/palette.png\", \"colors\": [{\"source\":"
                                      + " \"#102030\", \"stops\": [{\"line\": -1, \"color\": \"#000000\"}]}]}",
                                      "$.gradation.colors[0].stops[0].line",
                                      "gradation.colors.stops.line"),
                         Arguments.of("\"gradation\": {\"band\": 4}", "$.gradation", "gradation.palette"),
                         Arguments.of("\"tints\": [{\"group\": \"a\", \"color\": \"#000000\"},"
                                      + " {\"group\": \"a\", \"color\": \"#000000\"}]",
                                      "$.tints[1].group",
                                      "tints.group"),
                         Arguments.of("\"tints\": [{\"group\": \"a\", \"color\": \"#000000\", \"amount\": 1.5}]",
                                      "$.tints[0].amount",
                                      "tints.amount"),
                         Arguments.of("\"tints\": [{\"group\": \"\", \"color\": \"#000000\"}]",
                                      "$.tints[0].group",
                                      "tints.group"),
                         Arguments.of("\"background\": \"../hills.json\"", "$.background", "background"),
                         Arguments.of("\"water\": 4", "$.water", "water"),
                         Arguments.of("\"unknown\": 4", "$.unknown", "unknown"));
    }

    /** The files. */
    private final ThemeFixture files = new ThemeFixture();

    /**
     * Creates the test.
     */
    ThemeLoaderTest()
    {
        super();
    }

    /**
     * A file with every member gives every value, and the files it names are read with it.
     */
    @Test
    void testFull()
    {
        final ThemeDefinition definition = files.define(ThemeFixture.FIRST, FULL);

        assertEquals(8, definition.getColorDepth());
        assertEquals(4, definition.getSteps());
        assertEquals(ThemeFixture.HILLS, definition.getBackgroundKey());
        assertEquals(ThemeFixture.POND, definition.getWaterKey());
        assertEquals(ThemeFixture.PALETTE, definition.getPaletteKey());
        assertEquals(100, definition.getHorizon());
        assertEquals(1, definition.getBackground().getParallaxCount());
        assertEquals(200, definition.getWater().getLine());
        assertEquals(0, files.provider.getUnclosed());
    }

    /**
     * The sky, the gradation and the tints of a file with every member give their values.
     */
    @Test
    void testFullGroups()
    {
        final ThemeDefinition definition = files.define(ThemeFixture.FIRST, FULL);

        final ThemeSky sky = definition.getSky();
        assertEquals(10, sky.getBand());
        assertEquals(0x000000, sky.getColor(80, 100, 8));
        assertEquals(0x804020, sky.getColor(90, 100, 8));
        assertEquals(0xFF8040, sky.getColor(100, 100, 8));
        assertEquals(0xFF8040, sky.getColor(120, 100, 8));
        final ThemeGradation gradation = definition.getGradation();
        assertEquals(8, gradation.getBand());
        assertEquals(5, gradation.getBandCount());
        assertEquals(ThemeFixture.DARK, gradation.getColor(0, 16, 8));
        assertEquals(0x808080, gradation.getColor(1, 16, 8));
        assertEquals(0xFFFFFF, gradation.getColor(1, 40, 8));
        final ThemeTints tints = definition.getTints();
        assertEquals(2, tints.getCount());
        assertEquals("enemies", tints.getGroup(0));
        assertEquals(0xFF0000, tints.getColor(0));
        assertEquals(0.25, tints.getAmount(0));
        assertEquals(0.5, tints.getAmount(1));
        assertEquals(1, tints.indexOf("foreground"));
        assertEquals(-1, tints.indexOf("background"));
        assertEquals(-1, tints.indexOf(null));
    }

    /**
     * A file of the header alone gives the defaults: 8 bits, 16 steps, and nothing else.
     */
    @Test
    void testDefaults()
    {
        final ThemeDefinition definition = files.define(ThemeFixture.FIRST, "");

        assertEquals(8, definition.getColorDepth());
        assertEquals(16, definition.getSteps());
        assertNull(definition.getSky());
        assertNull(definition.getGradation());
        assertNull(definition.getPaletteKey());
        assertEquals(0, definition.getTints().getCount());
        assertNull(definition.getBackgroundKey());
        assertNull(definition.getBackground());
        assertNull(definition.getWaterKey());
        assertNull(definition.getWater());
        assertEquals(0, definition.getHorizon());
    }

    /**
     * The defaults of the groups: a sky of bands of 1 line from the top of the frame, a gradation of bands of 16
     * level lines that changes no color, a tint amount of 0.5.
     */
    @Test
    void testGroupDefaults()
    {
        final ThemeDefinition definition = files.define(ThemeFixture.FIRST, """
            "sky": {"stops": [{"line": 2, "color": "#204060"}]},
            "gradation": {"palette": "theme/palette.png"}
            """);

        assertEquals(1, definition.getSky().getBand());
        assertEquals(0x204060, definition.getSky().getColor(0, 50, 8));
        assertEquals(48, definition.getSky().getBandCount(48));
        assertEquals(16, definition.getGradation().getBand());
        assertEquals(1, definition.getGradation().getBandCount());
        assertEquals(ThemeFixture.LIGHT, definition.getGradation().getColor(2, 0, 8));
    }

    /**
     * At 4 bits, every color read is rounded to the nearest multiple of 17, component by component, and so is every
     * interpolated color.
     */
    @Test
    void testColorDepth()
    {
        final ThemeDefinition definition = files.define(ThemeFixture.FIRST, """
            "colorDepth": 4,
            "sky": {"stops": [{"line": 0, "color": "#080919"}, {"line": 7, "color": "#FFFFFF"}]},
            "gradation": {"palette": "theme/palette.png",
                          "colors": [{"source": "#102030", "stops": [{"line": 0, "color": "#0A1B2C"}]}]},
            "tints": [{"group": "a", "color": "#F7F8F9"}]
            """);

        assertEquals(4, definition.getColorDepth());
        assertEquals(0x001111, definition.getSky().getColor(0, 0, 4));
        assertEquals(0x112233, definition.getGradation().getColor(0, 0, 4));
        assertEquals(0xFFFFFF, definition.getTints().getColor(0));
        for (int line = 0; line <= 7; line++)
        {
            final int color = definition.getSky().getColor(line, 0, 4);
            assertEquals(0, (color >>> 16) % 17, Integer.toHexString(color));
            assertEquals(0, (color >>> 8 & 0xFF) % 17, Integer.toHexString(color));
            assertEquals(0, (color & 0xFF) % 17, Integer.toHexString(color));
        }
        assertEquals(0x777777, ThemeColors.quantize(0x7F7F7F, 4));
        assertEquals(0x888888, ThemeColors.quantize(0x808080, 4));
        assertEquals(0x7F7F7F, ThemeColors.quantize(0xFF7F7F7F, 8));
    }

    /**
     * Each invalid file is reported at its value, with its field and line.
     *
     * @param members The members of the file.
     * @param path The JSON path of the error.
     * @param field The field named.
     */
    @ParameterizedTest
    @MethodSource("invalid")
    void testInvalid(String members, String path, String field)
    {
        files.put(ThemeFixture.FIRST, ThemeFixture.file(members));

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> new ThemeLoader(files.resources).load(ThemeFixture.FIRST));

        assertEquals(ThemeFixture.FIRST.path(), error.getSource(), error.getMessage());
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(field, error.getParameter(), error.getMessage());
        assertEquals(1, error.getLine(), error.getMessage());
        assertEquals(0, files.provider.getUnclosed());
    }

    /**
     * A mistake on a later line is reported on that line, with its message.
     */
    @Test
    void testLine()
    {
        files.put(ThemeFixture.FIRST, ThemeFixture.file("""
            "sky": {"stops": [
              {"line": 10, "color": "#000000"},
              {"line": 5, "color": "#000000"}
            ]}
            """));

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> new ThemeLoader(files.resources).load(ThemeFixture.FIRST));

        assertEquals(3, error.getLine());
        assertTrue(error.getMessage().contains(ThemeStops.ERROR_ORDER + 5), error.getMessage());
    }

    /**
     * A file the theme names that is missing is reported by its own loader, with its key; a file it names that is not
     * valid is reported in that file.
     */
    @Test
    void testNamedFiles()
    {
        files.put(ThemeFixture.FIRST, ThemeFixture.file("\"background\": \"theme/none.json\""));
        final ResourceException missing = assertThrows(ResourceException.class,
                                                       () -> new ThemeLoader(files.resources).load(ThemeFixture.FIRST));
        assertEquals(new ResourceKey("theme/none.json"), missing.getKey());

        files.put(ThemeFixture.FIRST, ThemeFixture.file("\"gradation\": {\"palette\": \"theme/none.png\"}"));
        assertThrows(ResourceException.class, () -> new ThemeLoader(files.resources).load(ThemeFixture.FIRST));

        files.put(ThemeFixture.FIRST, ThemeFixture.file("\"water\": \"theme/hills.json\""));
        final ThemeLoader loader = new ThemeLoader(files.resources);
        final DefinitionException invalid = assertThrows(DefinitionException.class,
                                                         () -> loader.load(ThemeFixture.FIRST));
        assertEquals(ThemeFixture.HILLS.path(), invalid.getSource());
    }

    /**
     * The schema is the one of the reader; a {@code null} argument is refused; a reader of chosen limits refuses a
     * file too large for them.
     */
    @Test
    void testArguments()
    {
        assertSame(ThemeSchema.SCHEMA, ThemeLoader.getSchema());
        assertEquals("lionengine.theme", ThemeLoader.FORMAT);
        final ResourceKey key = ThemeFixture.FIRST;
        assertThrows(ResourceException.class, () -> new ThemeLoader(files.resources).load(key));
        assertThrows(IllegalArgumentException.class, () -> new ThemeLoader(null));
        final ThemeLoader loader = new ThemeLoader(files.resources);
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        assertThrows(IllegalArgumentException.class, () -> new ThemeLoader(files.resources, null));
        files.put(key, ThemeFixture.file(FULL));
        final JsonReader small = new JsonReader(16, JsonReader.DEFAULT_MAX_DEPTH, JsonReader.DEFAULT_MAX_STRING_LENGTH);
        assertThrows(DefinitionException.class, () -> new ThemeLoader(files.resources, small).load(key));
    }
}
