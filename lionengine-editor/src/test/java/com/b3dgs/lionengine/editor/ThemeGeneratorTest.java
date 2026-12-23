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
package com.b3dgs.lionengine.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.scenery.ThemeColors;
import com.b3dgs.lionengine.scenery.ThemeDefinition;
import com.b3dgs.lionengine.scenery.ThemeLoader;

/**
 * Test {@link ThemeGenerator}: the same key colors give the same file, the sky goes from the top to the horizon, the
 * source colors move toward the light at the top of the level and the shade at the bottom by an amount that grows with
 * the contrast, at 4 bits every color is quantized, no tint, the file is read by {@link ThemeLoader} (REQ-RASTER-007,
 * ADR-0441).
 */
final class ThemeGeneratorTest
{
    /** Sky top. */
    private static final int TOP = 0x1C3C8C;
    /** Sky horizon. */
    private static final int HORIZON = 0xC8E0F0;
    /** Light. */
    private static final int BRIGHT = 0xFFF0C0;
    /** Shade. */
    private static final int DARKNESS = 0x101040;
    /** Sky lines. */
    private static final int SKY_LINES = 120;
    /** Level lines. */
    private static final int LEVEL_LINES = 320;
    /** Multiple of the components at 4 bits. */
    private static final int LEVEL = 17;
    /** Key of the palette. */
    private static final ResourceKey PALETTE = new ResourceKey("theme/palette.png");
    /** Key of the theme file. */
    private static final ResourceKey THEME = new ResourceKey("theme/generated.json");

    /**
     * Creates the image of a palette of three source colors, over a row of black.
     *
     * @return The image.
     */
    private static PixelBuffer paletteImage()
    {
        final PixelBuffer image = new PixelBuffer(3, 2);
        image.setPixels(new int[]
        {
            0xFF102030, 0xFF405060, 0xFF708090, 0xFF000000, 0xFF000000, 0xFF000000
        });
        return image;
    }

    /**
     * Loads a theme file beside its palette.
     *
     * @param file The theme file.
     * @return The definition.
     * @throws IOException If the palette cannot be written.
     */
    private static ThemeDefinition load(byte[] file) throws IOException
    {
        final ByteArrayOutputStream image = new ByteArrayOutputStream();
        new PngEncoder().encode(paletteImage(), image);
        final StreamProvider provider = new StreamProvider();
        provider.register(PALETTE, () -> new ByteArrayInputStream(image.toByteArray()));
        provider.register(THEME, () -> new ByteArrayInputStream(file));
        return new ThemeLoader(new Resources(provider)).load(THEME);
    }

    /**
     * Checks the stop of a file.
     *
     * @param line The expected line.
     * @param rgb The expected color.
     * @param stop The stop.
     */
    private static void assertStop(int line, int rgb, JsonValue stop)
    {
        assertEquals(line, stop.asObject().get("line").asInt());
        assertEquals(rgb, color(stop.asObject().get("color")));
    }

    /**
     * Reads the colors of every stop of a file.
     *
     * @param file The file.
     * @return The colors of the sky stops then of the stops of every source color, {@code 0xRRGGBB}.
     */
    private static int[] stops(byte[] file)
    {
        final JsonObject root = new JsonReader().read(file, "generated.json").asObject();
        final JsonArray sky = root.get("sky").asObject().get("stops").asArray();
        final JsonArray colors = root.get("gradation").asObject().get("colors").asArray();
        final int[] result = new int[sky.size() + colors.size() * 2];
        int count = 0;
        for (int i = 0; i < sky.size(); i++)
        {
            result[count++] = color(sky.get(i).asObject().get("color"));
        }
        for (int i = 0; i < colors.size(); i++)
        {
            final JsonArray pair = colors.get(i).asObject().get("stops").asArray();
            result[count++] = color(pair.get(0).asObject().get("color"));
            result[count++] = color(pair.get(1).asObject().get("color"));
        }
        return result;
    }

    /**
     * Reads a color of a file.
     *
     * @param value The text {@code #RRGGBB}.
     * @return The color.
     */
    private static int color(JsonValue value)
    {
        return Integer.parseInt(value.asString().substring(1), 16);
    }

    /**
     * Returns the largest distance between a component of two colors.
     *
     * @param first The first color.
     * @param second The second color.
     * @return The distance, from {@code 0} to {@code 255}.
     */
    private static int distance(int first, int second)
    {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8)
        {
            result = Math.max(result, Math.abs((first >>> shift & 0xFF) - (second >>> shift & 0xFF)));
        }
        return result;
    }

    /** The palette of the files: three source colors. */
    private final RasterPalette palette = RasterPalette.of(paletteImage());

    /**
     * Test the same key colors give the same file, and other key colors another one.
     */
    @Test
    void testDeterministic()
    {
        final ThemeGenerator generator = new ThemeGenerator(TOP, HORIZON, BRIGHT, DARKNESS, 0.75, 8);
        final byte[] first = generator.generate(PALETTE, palette, SKY_LINES, LEVEL_LINES);
        final byte[] second = new ThemeGenerator(TOP, HORIZON, BRIGHT, DARKNESS, 0.75, 8).generate(PALETTE,
                                                                                                    palette,
                                                                                                    SKY_LINES,
                                                                                                    LEVEL_LINES);

        assertArrayEquals(first, second);
        assertArrayEquals(first, generator.generate(PALETTE, palette, SKY_LINES, LEVEL_LINES));
        assertTrue(new String(first, UTF_8).startsWith("{\n  \"format\": \"lionengine.theme\",\n  \"version\": 1,"));
        assertTrue(first.length > 0);
        final byte[] other = new ThemeGenerator(TOP, HORIZON, BRIGHT, 0x000000, 0.75, 8).generate(PALETTE,
                                                                                                  palette,
                                                                                                  SKY_LINES,
                                                                                                  LEVEL_LINES);
        assertNotEquals(new String(first, UTF_8), new String(other, UTF_8));
    }

    /**
     * Test the default generator: the default contrast and 8 bits.
     */
    @Test
    void testDefaults()
    {
        final byte[] defaults = new ThemeGenerator(TOP, HORIZON, BRIGHT, DARKNESS).generate(PALETTE,
                                                                                              palette,
                                                                                              SKY_LINES,
                                                                                              LEVEL_LINES);
        final byte[] explicit = new ThemeGenerator(TOP,
                                                   HORIZON,
                                                   BRIGHT,
                                                   DARKNESS,
                                                   ThemeGenerator.DEFAULT_CONTRAST,
                                                   8).generate(PALETTE, palette, SKY_LINES, LEVEL_LINES);

        assertArrayEquals(explicit, defaults);
    }

    /**
     * Test the file is a theme the loader reads: the sky goes from the top to the horizon, the colors of the top of
     * the level move toward the light, those of the bottom toward the shade, the tints are none.
     *
     * @throws IOException If the palette cannot be written.
     */
    @Test
    void testLoads() throws IOException
    {
        final byte[] file = new ThemeGenerator(TOP, HORIZON, BRIGHT, DARKNESS, 1.0, 8).generate(PALETTE,
                                                                                                 palette,
                                                                                                 SKY_LINES,
                                                                                                 LEVEL_LINES);
        final ThemeDefinition definition = load(file);
        assertEquals(8, definition.getColorDepth());
        assertEquals(PALETTE, definition.getPaletteKey());

        final JsonObject root = new JsonReader().read(file, "generated.json").asObject();
        final JsonArray sky = root.get("sky").asObject().get("stops").asArray();
        assertEquals(2, sky.size());
        assertStop(0, TOP, sky.get(0));
        assertStop(SKY_LINES, HORIZON, sky.get(1));
        assertEquals(0, root.get("tints").asArray().size());
        final JsonArray colors = root.get("gradation").asObject().get("colors").asArray();
        assertEquals(3, colors.size());
        for (int column = 0; column < colors.size(); column++)
        {
            final int source = palette.getSource(column);
            final int top = ThemeColors.mix(source, BRIGHT, 500, 1000);
            final int bottom = ThemeColors.mix(source, DARKNESS, 500, 1000);
            final JsonObject entry = colors.get(column).asObject();
            final JsonArray pair = entry.get("stops").asArray();
            assertEquals(source, color(entry.get("source")));
            assertStop(0, top, pair.get(0));
            assertStop(LEVEL_LINES, bottom, pair.get(1));
            assertTrue(distance(top, BRIGHT) < distance(source, BRIGHT));
            assertTrue(distance(bottom, DARKNESS) < distance(source, DARKNESS));
        }
    }

    /**
     * Test the amount grows with the contrast: none at 0, more at 1 than at one half, and the colors stay between the
     * source and the key color.
     */
    @Test
    void testContrast()
    {
        final int source = palette.getSource(1);
        int before = -1;
        for (final double contrast : new double[]
        {
            0.0, 0.25, 0.5, 1.0
        })
        {
            final byte[] file = new ThemeGenerator(TOP, HORIZON, BRIGHT, DARKNESS, contrast, 8).generate(PALETTE,
                                                                                                         palette,
                                                                                                         SKY_LINES,
                                                                                                         LEVEL_LINES);
            final int top = stops(file)[4];
            final int moved = distance(top, source);

            assertTrue(moved > before, "Contrast " + contrast);
            before = moved;
            if (contrast == 0.0)
            {
                assertEquals(source, top);
                assertEquals(source, stops(file)[5]);
            }
        }
    }

    /**
     * Test at 4 bits every color of the file is a multiple of 17 per component, whatever the key colors.
     *
     * @throws IOException If the palette cannot be written.
     */
    @Test
    void testFourBits() throws IOException
    {
        final byte[] file = new ThemeGenerator(0x1C3C8D, 0xC9E1F1, 0xFEEFBF, 0x0F1041, 0.4, 4).generate(PALETTE,
                                                                                                        palette,
                                                                                                        SKY_LINES,
                                                                                                        LEVEL_LINES);
        final int[] colors = stops(file);

        assertEquals(2 + palette.getColorCount() * 2, colors.length);
        for (final int rgb : colors)
        {
            for (int shift = 0; shift <= 16; shift += 8)
            {
                assertEquals(0, (rgb >>> shift & 0xFF) % LEVEL, String.format(Locale.ROOT, "%06X", rgb));
            }
        }
        assertEquals(0x224488, colors[0]);
        assertEquals(4, load(file).getColorDepth());
    }

    /**
     * Test the refusals: a contrast outside {@code [0, 1]} or not a number, a color depth that is neither 8 nor 4, a
     * number of lines that is not positive, a missing argument.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new ThemeGenerator(TOP, HORIZON, BRIGHT, DARKNESS, -0.1, 8));
        assertThrows(IllegalArgumentException.class, () -> new ThemeGenerator(TOP, HORIZON, BRIGHT, DARKNESS, 1.1, 8));
        assertThrows(IllegalArgumentException.class,
                     () -> new ThemeGenerator(TOP, HORIZON, BRIGHT, DARKNESS, Double.NaN, 8));
        assertThrows(IllegalArgumentException.class, () -> new ThemeGenerator(TOP, HORIZON, BRIGHT, DARKNESS, 0.5, 6));
        final ThemeGenerator generator = new ThemeGenerator(TOP, HORIZON, BRIGHT, DARKNESS);
        final ResourceKey key = PALETTE;
        assertThrows(IllegalArgumentException.class, () -> generator.generate(key, palette, 0, LEVEL_LINES));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(key, palette, SKY_LINES, 0));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(null, palette, SKY_LINES, LEVEL_LINES));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(key, null, SKY_LINES, LEVEL_LINES));
    }
}
