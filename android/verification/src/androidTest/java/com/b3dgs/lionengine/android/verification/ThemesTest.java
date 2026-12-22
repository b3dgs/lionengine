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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.graphics.Theme;
import com.b3dgs.lionengine.graphics.ThemeDefinition;
import com.b3dgs.lionengine.graphics.ThemeFade;
import com.b3dgs.lionengine.graphics.ThemeGenerator;
import com.b3dgs.lionengine.graphics.ThemeLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Runs the themes of {@code graphics} on Android API 26: a theme file read with its members, defaults and refusals
 * ({@code ThemeLoader}); the sky in bands of lines and the gradation of the colors of a palette through the line
 * palette ({@code Theme}); the fade between two themes by weight, by time and by position, its sky, its colors, its
 * backgrounds, its water and its tints ({@code ThemeFade}); a theme generated from four key colors, deterministic and
 * read back by the loader ({@code ThemeGenerator}). Expected values are the ones of the JVM tests of
 * {@code lionengine-graphics} (ThemeLoaderTest, ThemeTest, ThemeFadeTest, ThemeGeneratorTest; REQ-RASTER-006,
 * REQ-RASTER-007, ADR-0439, ADR-0441).
 */
@RunWith(AndroidJUnit4.class)
public final class ThemesTest
{
    /** Key of the first theme file. */
    private static final ResourceKey FIRST = new ResourceKey("theme/first.json");
    /** Key of the second theme file. */
    private static final ResourceKey SECOND = new ResourceKey("theme/second.json");
    /** Key of the palette: three source colors. */
    private static final ResourceKey PALETTE = new ResourceKey("theme/palette.png");
    /** Key of the hills background. */
    private static final ResourceKey HILLS = new ResourceKey("theme/hills.json");
    /** Key of the clouds background. */
    private static final ResourceKey CLOUDS = new ResourceKey("theme/clouds.json");
    /** First source color of the palette. */
    private static final int DARK = 0x102030;
    /** Second source color of the palette. */
    private static final int MIDDLE = 0x405060;
    /** Third source color of the palette. */
    private static final int LIGHT = 0x708090;
    /** Width of the frame. */
    private static final int WIDTH = 64;
    /** Height of the frame: the lines of the themes. */
    private static final int HEIGHT = 48;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** The first theme: black, the hills and the pond, 4 steps. */
    private static final String FIRST_MEMBERS = """
        "steps": 4,
        "sky": {"band": 16, "stops": [{"line": 0, "color": "#000000"}]},
        "gradation": {"palette": "theme/palette.png", "band": 8,
                      "colors": [{"source": "#405060", "stops": [{"line": 0, "color": "#000000"}]}]},
        "tints": [{"group": "enemies", "color": "#000000", "amount": 0.0}],
        "background": "theme/hills.json",
        "water": "theme/pond.json"
        """;
    /** The second theme: white, the clouds and the lake, bands of the gradation of 16 lines. */
    private static final String SECOND_MEMBERS = """
        "sky": {"band": 4, "stops": [{"line": 0, "color": "#FFFFFF"}]},
        "gradation": {"palette": "theme/palette.png", "band": 16,
                      "colors": [{"source": "#405060", "stops": [{"line": 0, "color": "#FFFFFF"}]},
                                 {"source": "#102030", "stops": [{"line": 0, "color": "#FFFFFF"}]}]},
        "tints": [{"group": "enemies", "color": "#FF0000", "amount": 1.0},
                  {"group": "boss", "color": "#0000FF", "amount": 0.5}],
        "background": "theme/clouds.json",
        "water": "theme/lake.json"
        """;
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

    /** The memory provider of the files. */
    private MemoryProvider memory;
    /** The resources. */
    private Resources resources;
    /** The textures. */
    private Textures textures;
    /** The image cache. */
    private ImageCache cache;
    /** The commands. */
    private CommandBuffer commands;
    /** The themes and the fade to close. */
    private final List<AutoCloseable> opened = new ArrayList<>();

    /**
     * Creates the test.
     */
    public ThemesTest()
    {
        super();
    }

    /**
     * Stores the images and the files, as the fixture of the JVM tests.
     *
     * @throws IOException If a file cannot be written.
     */
    @Before
    public void setUp() throws IOException
    {
        memory = new MemoryProvider();
        resources = new Resources(memory);
        textures = new Textures();
        cache = new ImageCache(resources, textures);
        commands = new CommandBuffer(WIDTH, HEIGHT, 64);
        write(PALETTE,
              DevicePng.rgba(3,
                             2,
                             OPAQUE | DARK,
                             OPAQUE | MIDDLE,
                             OPAQUE | LIGHT,
                             OPAQUE,
                             OPAQUE,
                             OPAQUE));
        write(new ResourceKey("theme/other.png"), DevicePng.rgba(1, 2, OPAQUE | DARK, OPAQUE));
        write(new ResourceKey("theme/hills.png"), DevicePng.rgba(32, 16, new int[32 * 16]));
        write(new ResourceKey("theme/clouds.png"), DevicePng.rgba(64, 8, new int[64 * 8]));
        write(HILLS, """
            {"format": "lionengine.background", "version": 1, "horizon": 100,
             "parallax": [{"name": "hills", "image": "theme/hills.png", "factor": {"x": 0.5, "y": 0.0}, "layer": 1}]}
            """);
        write(CLOUDS, """
            {"format": "lionengine.background", "version": 1, "horizon": 60,
             "parallax": [{"name": "clouds", "image": "theme/clouds.png", "factor": {"x": 0.25, "y": 0.0}}]}
            """);
        write(new ResourceKey("theme/pond.json"), "{\"format\": \"lionengine.water\", \"version\": 1, \"line\": 200}");
        write(new ResourceKey("theme/lake.json"), "{\"format\": \"lionengine.water\", \"version\": 1, \"line\": 150}");
    }

    /**
     * Closes the themes and the fade.
     *
     * @throws Exception If one cannot be closed.
     */
    @After
    public void release() throws Exception
    {
        for (int i = opened.size() - 1; i >= 0; i--)
        {
            opened.get(i).close();
        }
    }

    /**
     * Writes a file.
     *
     * @param key The key.
     * @param bytes The content.
     * @throws IOException If the file cannot be written.
     */
    private void write(ResourceKey key, byte[] bytes) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(bytes);
        }
    }

    /**
     * Writes a text file.
     *
     * @param key The key.
     * @param text The text.
     * @throws IOException If the file cannot be written.
     */
    private void write(ResourceKey key, String text) throws IOException
    {
        write(key, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Writes and loads a theme file.
     *
     * @param key The key.
     * @param members The members after the version, empty for none.
     * @return The definition.
     * @throws IOException If the file cannot be written.
     */
    private ThemeDefinition define(ResourceKey key, String members) throws IOException
    {
        write(key, "{\"format\": \"lionengine.theme\", \"version\": 1" + (members.isEmpty() ? "" : ", " + members) + "}");
        return new ThemeLoader(resources).load(key);
    }

    /**
     * Writes, loads and builds a theme of the frame height, closed after the test.
     *
     * @param key The key.
     * @param members The members after the version, empty for none.
     * @return The theme.
     * @throws IOException If the file cannot be written.
     */
    private Theme create(ResourceKey key, String members) throws IOException
    {
        final Theme theme = new Theme(define(key, members), cache, textures, HEIGHT);
        opened.add(theme);
        return theme;
    }

    /**
     * Draws a frame of the theme or of the fade and returns the entries in presentation order.
     *
     * @param theme The theme, {@code null} for the fade.
     * @param fade The fade.
     * @return The entries, in presentation order.
     */
    private List<Integer> present(Theme theme, ThemeFade fade)
    {
        commands.clear();
        if (theme == null)
        {
            fade.render(commands, 0.0, 0.0, WIDTH, HEIGHT);
        }
        else
        {
            theme.render(commands, 0.0, 0.0, WIDTH, HEIGHT);
        }
        final List<Integer> frame = new ArrayList<>();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            frame.add(Integer.valueOf(commands.getEntry(rank)));
        }
        return frame;
    }

    /**
     * Checks a band of the sky.
     *
     * @param entry The entry of the band.
     * @param top The top line.
     * @param height The height.
     * @param argb The color.
     */
    private void assertBand(int entry, int top, int height, int argb)
    {
        assertEquals(Theme.SKY_LAYER, commands.getLayer(entry));
        assertEquals(0.0F, commands.getX(entry), 0.0F);
        assertEquals(top, commands.getY(entry), 0.0F);
        assertEquals(WIDTH, commands.getScaleX(entry), 0.0F);
        assertEquals(height, commands.getScaleY(entry), 0.0F);
        assertEquals(Integer.toHexString(commands.getTint(entry)), argb, commands.getTint(entry));
    }

    /**
     * A file with every member gives every value and the files it names are read with it; the defaults of a file of
     * the header alone; a color depth or a step count out of range and a source color the palette lacks are refused at
     * their path (ThemeLoaderTest.testFull, testDefaults, testInvalid).
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    public void testThemeFile() throws IOException
    {
        final ThemeDefinition definition = define(FIRST, FULL);
        assertEquals(8, definition.getColorDepth());
        assertEquals(4, definition.getSteps());
        assertEquals(HILLS, definition.getBackgroundKey());
        assertEquals(new ResourceKey("theme/pond.json"), definition.getWaterKey());
        assertEquals(PALETTE, definition.getPaletteKey());

        final ThemeDefinition plain = define(FIRST, "");
        assertEquals(8, plain.getColorDepth());
        assertEquals(16, plain.getSteps());
        assertNull(plain.getBackgroundKey());
        assertNull(plain.getWaterKey());
        assertNull(plain.getPaletteKey());

        assertInvalid("\"colorDepth\": 6", "$.colorDepth");
        assertInvalid("\"steps\": 1", "$.steps");
        assertInvalid("\"steps\": 65", "$.steps");
        assertInvalid("\"sky\": {\"stops\": []}", "$.sky.stops");
        assertInvalid("\"gradation\": {\"palette\": \"theme/palette.png\", \"colors\": [{\"source\": \"#FFFFFF\","
                      + " \"stops\": [{\"line\": 0, \"color\": \"#000000\"}]}]}",
                      "$.gradation.colors[0].source");
        assertInvalid("\"tints\": [{\"group\": \"a\", \"color\": \"#000000\", \"amount\": 1.5}]",
                      "$.tints[0].amount");
        assertInvalid("\"unknown\": 4", "$.unknown");
    }

    /**
     * Checks that a file is refused with a message holding a path.
     *
     * @param members The members.
     * @param path The path of the faulty value.
     * @throws IOException If the file cannot be written.
     */
    private void assertInvalid(String members, String path) throws IOException
    {
        write(FIRST, "{\"format\": \"lionengine.theme\", \"version\": 1, " + members + "}");
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> new ThemeLoader(resources).load(FIRST));
        assertEquals(error.getMessage(), path, error.getPath());
    }

    /**
     * The sky is drawn first, one band of the width of the frame per band of lines, each of the color interpolated on
     * its first line, the last band reaching the bottom of the frame, then the background; the gradation gives one
     * row per band to the line palette, the program taking the row of the band of each level line from the camera line
     * (ThemeTest.testSky, testGradation, testTints).
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    public void testSkyAndGradation() throws IOException
    {
        final Theme sky = create(FIRST,
                                 "\"sky\": {\"band\": 20, \"stops\": [{\"line\": 0, \"color\": \"#000000\"},"
                                      + " {\"line\": 40, \"color\": \"#204080\"}]}, \"background\": \"theme/hills.json\"");
        final List<Integer> frame = present(sky, null);
        assertEquals(5, frame.size());
        assertBand(frame.get(0).intValue(), 0, 20, OPAQUE);
        assertBand(frame.get(1).intValue(), 20, 20, OPAQUE | 0x102040);
        assertBand(frame.get(2).intValue(), 40, 8, OPAQUE | 0x204080);
        assertEquals(1, commands.getLayer(frame.get(3).intValue()));
        assertEquals(1.0F, commands.getAlpha(frame.get(3).intValue()), 0.0F);

        final Theme gradation = create(FIRST,
                                       "\"gradation\": {\"palette\": \"theme/palette.png\", \"band\": 8, \"colors\":"
                                            + " [{\"source\": \"#405060\", \"stops\": [{\"line\": 0, \"color\":"
                                            + " \"#000000\"}, {\"line\": 32, \"color\": \"#FFFFFF\"}]}]},"
                                            + " \"tints\": [{\"group\": \"enemies\", \"color\": \"#FF0000\","
                                            + " \"amount\": 0.25}, {\"group\": \"foreground\", \"color\": \"#00FF00\"}]");
        final LinePalette palette = gradation.getLinePalette();
        final RasterPalette colors = palette.getPalette();
        final LineProgram program = new LineProgram(HEIGHT);
        assertEquals(5, colors.getRowCount());
        assertEquals(MIDDLE, colors.getSource(1));
        assertEquals(0x000000, colors.getColor(1, 1));
        assertEquals(0x404040, colors.getColor(2, 1));
        assertEquals(0xFFFFFF, colors.getColor(5, 1));
        assertEquals(DARK, colors.getColor(3, 0));
        assertEquals(LIGHT, colors.getColor(3, 2));
        gradation.apply(program, 10);
        assertEquals(10, program.getCameraY());
        assertEquals(2, program.getRow(0));
        assertEquals(3, program.getRow(6));
        assertEquals(5, program.getRow(HEIGHT - 1));
        assertTrue(palette.resolve(program));
        assertEquals(0x404040, palette.getColor(0, 1));
        assertEquals(0x808080, palette.getColor(6, 1));
        gradation.apply(program, 18);
        assertEquals(3, program.getRow(0));
        palette.resolve(program);
        assertEquals(0x808080, palette.getColor(0, 1));
        program.clear();
        gradation.apply(program, -8);
        assertEquals(LineProgram.NO_ROW, program.getRow(7));
        assertEquals(1, program.getRow(8));

        assertEquals(ColorTransform.NONE.withMask(0xFF0000, 0.25), gradation.getTint("enemies"));
        assertEquals(ColorTransform.NONE.withMask(0x00FF00, 0.5), gradation.getTint("foreground"));
        assertSame(ColorTransform.NONE, gradation.getTint("background"));
        assertSame(ColorTransform.NONE, gradation.getTint(null));
    }

    /**
     * The fade at the weight 0 is the first theme, at 0.5 the half of both with both backgrounds at half their
     * opacity, at 1 the second theme; the line palette holds the bands of every step; by time the weight goes from 0
     * to 1 in the duration and by position it follows the camera, clamped; the water is the first theme's up to the
     * half; the tints are interpolated (ThemeFadeTest.testFrameAtStart, testFrameAtHalf, testFrameAtEnd, testRows,
     * testByTime, testByPosition, testWater, testTints).
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    public void testFade() throws IOException
    {
        final Theme first = create(FIRST, FIRST_MEMBERS);
        final Theme second = create(SECOND, SECOND_MEMBERS);
        final ThemeFade fade = new ThemeFade(first, second);
        opened.add(fade);

        fade.follow(0.0, 100.0, 0.0);
        List<Integer> frame = present(null, fade);
        assertEquals(0.0, fade.getWeight(), 0.0);
        assertEquals(5, frame.size());
        assertBand(frame.get(0).intValue(), 0, 16, OPAQUE);
        assertBand(frame.get(2).intValue(), 32, 16, OPAQUE);
        assertEquals(1, commands.getLayer(frame.get(3).intValue()));
        assertEquals(1.0F, commands.getAlpha(frame.get(3).intValue()), 0.0F);
        LinePalette palette = resolve(fade);
        assertEquals(0x000000, palette.getColor(0, 1));
        assertEquals(DARK, palette.getColor(0, 0));
        assertEquals(LIGHT, palette.getColor(HEIGHT - 1, 2));

        fade.follow(0.0, 100.0, 50.0);
        frame = present(null, fade);
        assertEquals(2, fade.getStep());
        assertEquals(0.5, fade.getWeight(), 0.0);
        assertEquals(6, frame.size());
        assertBand(frame.get(0).intValue(), 0, 16, OPAQUE | 0x808080);
        assertBand(frame.get(2).intValue(), 32, 16, OPAQUE | 0x808080);
        final int clouds = frame.get(3).intValue();
        assertEquals(0, commands.getLayer(clouds));
        assertEquals(8, commands.getSourceHeight(clouds));
        assertEquals(0.5F, commands.getAlpha(clouds), 0.0F);
        assertEquals(1, commands.getLayer(frame.get(4).intValue()));
        assertEquals(16, commands.getSourceHeight(frame.get(4).intValue()));
        assertEquals(0.5F, commands.getAlpha(frame.get(4).intValue()), 0.0F);
        palette = resolve(fade);
        assertEquals(0x808080, palette.getColor(0, 1));
        assertEquals(0x889098, palette.getColor(0, 0));
        assertEquals(LIGHT, palette.getColor(0, 2));

        fade.follow(0.0, 100.0, 100.0);
        frame = present(null, fade);
        assertEquals(1.0, fade.getWeight(), 0.0);
        assertEquals(4, frame.size());
        assertBand(frame.get(0).intValue(), 0, 16, OPAQUE | 0xFFFFFF);
        assertEquals(0, commands.getLayer(frame.get(3).intValue()));
        palette = resolve(fade);
        assertEquals(0xFFFFFF, palette.getColor(0, 1));
        assertEquals(0xFFFFFF, palette.getColor(0, 0));

        final RasterPalette colors = fade.getLinePalette().getPalette();
        assertEquals(5, colors.getRowCount());
        assertEquals(0x404040, colors.getColor(2, 1));
        assertEquals(0xBFBFBF, colors.getColor(4, 1));
        final LineProgram program = new LineProgram(HEIGHT);
        fade.follow(0.0, 4.0, 3.0);
        fade.apply(program, 20);
        assertEquals(20, program.getCameraY());
        assertEquals(4, program.getRow(0));
        assertEquals(4, program.getRow(HEIGHT - 1));

        fade.start(2.0);
        assertTrue(fade.isRunning());
        assertEquals(0, fade.getStep());
        fade.update(0.5);
        assertEquals(1, fade.getStep());
        fade.update(0.4);
        assertEquals(2, fade.getStep());
        fade.update(5.0);
        assertEquals(4, fade.getStep());
        assertFalse(fade.isRunning());
        assertEquals(5.9, first.getTime(), 1.0e-9);
        assertEquals(5.9, second.getTime(), 1.0e-9);

        fade.follow(100.0, 300.0, 400.0);
        assertEquals(4, fade.getStep());
        fade.follow(100.0, 300.0, 150.0);
        assertEquals(1, fade.getStep());
        fade.follow(100.0, 300.0, 124.0);
        assertEquals(0, fade.getStep());
        fade.follow(100.0, 300.0, 126.0);
        assertEquals(1, fade.getStep());
        fade.follow(300.0, 100.0, 150.0);
        assertEquals(3, fade.getStep());
        assertEquals(4, fade.getSteps());

        fade.follow(0.0, 4.0, 1.0);
        assertSame(first.getWater(), fade.getWater());
        assertEquals(200, fade.getWater().getSurface());
        fade.follow(0.0, 4.0, 2.0);
        assertSame(second.getWater(), fade.getWater());
        assertEquals(150, fade.getWater().getSurface());
        assertEquals(ColorTransform.NONE.withMask(0x800000, 0.5), fade.getTint("enemies"));
        assertEquals(ColorTransform.NONE.withMask(0x0000FF, 0.25), fade.getTint("boss"));
        assertSame(ColorTransform.NONE, fade.getTint("background"));
        fade.follow(0.0, 4.0, 4.0);
        assertEquals(ColorTransform.NONE.withMask(0xFF0000, 1.0), fade.getTint("enemies"));

        assertThrows(IllegalArgumentException.class, () -> new ThemeFade(first, null));
        assertThrows(IllegalArgumentException.class, () -> fade.start(0.0));
        assertThrows(IllegalArgumentException.class, () -> fade.follow(1.0, 1.0, 0.0));
    }

    /**
     * Writes and resolves the gradation of a fade from the camera line {@code 0}.
     *
     * @param fade The fade.
     * @return The line palette.
     */
    private static LinePalette resolve(ThemeFade fade)
    {
        final LineProgram program = new LineProgram(HEIGHT);
        fade.apply(program, 0);
        final LinePalette palette = fade.getLinePalette();
        palette.resolve(program);
        return palette;
    }

    /**
     * The same key colors give the same file, other key colors another one, the defaults are the explicit ones, and
     * the file is a theme the loader reads and a theme draws with the first band of the sky of the top color
     * (ThemeGeneratorTest.testDeterministic, testDefaults, testLoads).
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    public void testGenerator() throws IOException
    {
        final int top = 0x1C3C8C;
        final int horizon = 0xC8E0F0;
        final int bright = 0xFFF0C0;
        final int darkness = 0x101040;
        final RasterPalette palette = new RasterPaletteLoader(resources).load(PALETTE);
        final byte[] first = new ThemeGenerator(top, horizon, bright, darkness, 0.75, 8).generate(PALETTE,
                                                                                                     palette,
                                                                                                     120,
                                                                                                     320);
        final byte[] second = new ThemeGenerator(top, horizon, bright, darkness, 0.75, 8).generate(PALETTE,
                                                                                                      palette,
                                                                                                      120,
                                                                                                      320);
        assertArrayEquals(first, second);
        assertTrue(new String(first, StandardCharsets.UTF_8)
                                                           .startsWith("{\n  \"format\": \"lionengine.theme\",\n  \"version\": 1,"));
        final byte[] other = new ThemeGenerator(top, horizon, bright, 0x000000, 0.75, 8).generate(PALETTE,
                                                                                                     palette,
                                                                                                     120,
                                                                                                     320);
        assertNotEquals(new String(first, StandardCharsets.UTF_8), new String(other, StandardCharsets.UTF_8));
        assertArrayEquals(new ThemeGenerator(top, horizon, bright, darkness, ThemeGenerator.DEFAULT_CONTRAST, 8)
                                                                                                                .generate(PALETTE,
                                                                                                                          palette,
                                                                                                                          120,
                                                                                                                          320),
                          new ThemeGenerator(top, horizon, bright, darkness).generate(PALETTE, palette, 120, 320));

        write(FIRST, new ThemeGenerator(top, horizon, bright, darkness, 1.0, 8).generate(PALETTE, palette, 120, 320));
        final ThemeDefinition definition = new ThemeLoader(resources).load(FIRST);
        assertEquals(8, definition.getColorDepth());
        assertEquals(PALETTE, definition.getPaletteKey());
        final Theme theme = new Theme(definition, cache, textures, HEIGHT);
        opened.add(theme);
        commands.clear();
        theme.render(commands, 0.0, 0.0, WIDTH, HEIGHT);
        assertTrue(commands.size() > 0);
        assertEquals(Integer.toHexString(commands.getTint(commands.getEntry(0))),
                     OPAQUE | top,
                     commands.getTint(commands.getEntry(0)));
        assertEquals(3, theme.getLinePalette().getPalette().getColorCount());
        assertSame(ColorTransform.NONE, theme.getTint("enemies"));
    }

    /**
     * A texture store that numbers its textures, its index maps and its line palettes, and keeps nothing.
     */
    private static final class Textures implements TextureStore
    {
        /** Next handle. */
        private int next = 1;

        /**
         * Creates the store.
         */
        Textures()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            return next++;
        }

        @Override
        public int createIndexMap(int x, int y, int width, int height, int colors, byte[] slots)
        {
            return next++;
        }

        @Override
        public int createLinePalette(int colors, int lines, int[] rgb)
        {
            return next++;
        }

        @Override
        public void update(int linePalette)
        {
            // Nothing to upload.
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            // Nothing to release.
        }
    }
}
