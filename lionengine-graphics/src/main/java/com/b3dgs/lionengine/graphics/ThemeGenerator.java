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

import java.util.Locale;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Generates a theme file from a few key colors (REQ-RASTER-007, ADR-0441, features/themes.md "The generator"), so that
 * a designer starts from a coherent set of colors rather than from an empty file.
 *
 * <p>
 * The key colors are {@code skyTop}, {@code skyHorizon}, {@code light} (the color the source colors of the tileset
 * move toward at the top of the level), {@code shade} (the color they move toward at the bottom), a {@code contrast}
 * in {@code [0, 1]} ({@value #DEFAULT_CONTRAST} by default) and the color depth, {@code 8} or {@code 4} bits per
 * component. The sky goes from {@code skyTop} at its first line to {@code skyHorizon} at its last. Each source color
 * of the raster palette given moves toward {@code light} on the level line {@code 0} and toward {@code shade} on the
 * last level line, linearly between them, by the part {@code contrast * }{@value #MAX_SHIFT_PERCENT}{@code %}: a
 * contrast of {@code 0} leaves the source colors as they are, a contrast of {@code 1} moves them half way, so that the
 * colors of the art stay recognizable. The theme has no tint. At {@code 4} bits, every color generated is quantized as
 * the loader does.
 * </p>
 *
 * <p>
 * The result is the text of a theme file of format {@value ThemeLoader#FORMAT}, which {@link ThemeLoader} reads and
 * the editor writes or merges into a document: no definition object is created here, so that the same rules check a
 * generated theme and a hand-written one. The same key colors, palette and sizes give the same bytes. Immutable; any
 * thread may use it.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThemeGenerator
{
    /** Contrast used when none is given. */
    public static final double DEFAULT_CONTRAST = 0.5;
    /** Share of the distance to {@code light} or {@code shade} a source color moves at the contrast {@code 1}, in %. */
    public static final int MAX_SHIFT_PERCENT = 50;

    /** Parts of the interpolation of a source color toward a key color: one thousandth of the distance. */
    private static final int WHOLE = 1000;
    /** Percent. */
    private static final int PERCENT = 100;
    /** Member of a stop: its line. */
    private static final String LINE = "line";
    /** Member of a stop: its color. */
    private static final String COLOR = "color";
    /** Member of a group and of a color: its stops. */
    private static final String STOPS = "stops";
    /** Format of a color in a file. */
    private static final String COLOR_FORMAT = "#%06X";

    /**
     * Checks that a value is positive.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @throws IllegalArgumentException If it is not.
     */
    private static void checkPositive(int value, String name)
    {
        if (value < 1)
        {
            throw new IllegalArgumentException(name + " not positive: " + value);
        }
    }

    /**
     * Writes a color as a file does.
     *
     * @param rgb The color, {@code 0xRRGGBB}.
     * @return The text, {@code #RRGGBB}.
     */
    private static String format(int rgb)
    {
        return String.format(Locale.ROOT, COLOR_FORMAT, Integer.valueOf(rgb & ThemeColors.RGB));
    }

    /**
     * Writes the stops of a gradient of two colors.
     *
     * @param json The writer, inside an object.
     * @param last The line of the second stop.
     * @param first The color of the first stop, at the line {@code 0}.
     * @param second The color of the second stop.
     */
    private static void writeStops(JsonWriter json, int last, int first, int second)
    {
        json.name(STOPS).beginArray();
        json.beginObject().name(LINE).value(0L).name(COLOR).value(format(first)).endObject();
        json.beginObject().name(LINE).value(last).name(COLOR).value(format(second)).endObject();
        json.endArray();
    }

    /** The color of the top of the sky, quantized. */
    private final int skyTop;
    /** The color of the horizon of the sky, quantized. */
    private final int skyHorizon;
    /** The color the source colors move toward at the top of the level, quantized. */
    private final int light;
    /** The color the source colors move toward at the bottom of the level, quantized. */
    private final int shade;
    /** The contrast, in {@code [0, 1]}. */
    private final double contrast;
    /** The color depth, {@code 8} or {@code 4}. */
    private final int colorDepth;

    /**
     * Creates a generator with the {@linkplain #DEFAULT_CONTRAST default contrast}, in 8 bits per component.
     *
     * @param skyTop The color of the top of the sky, {@code 0xRRGGBB}.
     * @param skyHorizon The color of the horizon of the sky, {@code 0xRRGGBB}.
     * @param light The color of the highest band of the gradation, {@code 0xRRGGBB}.
     * @param shade The color of the lowest band of the gradation, {@code 0xRRGGBB}.
     */
    public ThemeGenerator(int skyTop, int skyHorizon, int light, int shade)
    {
        this(skyTop, skyHorizon, light, shade, DEFAULT_CONTRAST, ThemeSchema.DEPTH_FULL);
    }

    /**
     * Creates a generator.
     *
     * @param skyTop The color of the top of the sky, {@code 0xRRGGBB}; the bits above are ignored.
     * @param skyHorizon The color of the horizon of the sky, {@code 0xRRGGBB}.
     * @param light The color of the highest band of the gradation, {@code 0xRRGGBB}.
     * @param shade The color of the lowest band of the gradation, {@code 0xRRGGBB}.
     * @param contrast The contrast, in {@code [0, 1]}: how far the source colors move toward {@code light} and
     *            {@code shade}.
     * @param colorDepth The bits per component of every color generated: {@code 8} or {@code 4}.
     * @throws IllegalArgumentException If the contrast is not in {@code [0, 1]} or the color depth is neither {@code 8}
     *             nor {@code 4}.
     */
    public ThemeGenerator(int skyTop, int skyHorizon, int light, int shade, double contrast, int colorDepth)
    {
        super();

        if (!(contrast >= 0.0 && contrast <= 1.0))
        {
            throw new IllegalArgumentException("Contrast not in [0, 1]: " + contrast);
        }
        if (colorDepth != ThemeSchema.DEPTH_FULL && colorDepth != ThemeSchema.DEPTH_LOW)
        {
            throw new IllegalArgumentException(ThemeLoader.ERROR_DEPTH + colorDepth);
        }
        this.skyTop = ThemeColors.quantize(skyTop, colorDepth);
        this.skyHorizon = ThemeColors.quantize(skyHorizon, colorDepth);
        this.light = ThemeColors.quantize(light, colorDepth);
        this.shade = ThemeColors.quantize(shade, colorDepth);
        this.contrast = contrast;
        this.colorDepth = colorDepth;
    }

    /**
     * Generates the theme file.
     *
     * <p>
     * The sky has a stop at its line {@code 0} and a stop at {@code skyLines}, anchored to the top of the frame, in
     * bands of one line; the gradation, in bands of {@code 16} level lines, has for each source color of the palette a
     * stop at the level line {@code 0} and a stop at {@code levelLines}. The members the generator does not know
     * ({@code steps}, {@code background}, {@code water}) are left out, so that they keep their default.
     * </p>
     *
     * @param palette The resource key of the raster palette image of the tileset (never {@code null}), written as the
     *            {@code palette} of the gradation.
     * @param sources The raster palette read from that image, whose source colors give the colors to change (never
     *            {@code null}).
     * @param skyLines The line of the horizon of the sky, from the top of the frame (positive).
     * @param levelLines The last level line of the gradation, from the top of the level (positive).
     * @return The file, in UTF-8: the format, the version, {@code colorDepth}, {@code sky}, {@code gradation} and an
     *         empty list of {@code tints}.
     * @throws IllegalArgumentException If an argument is {@code null} or a number of lines is not positive.
     */
    public byte[] generate(ResourceKey palette, RasterPalette sources, int skyLines, int levelLines)
    {
        ImageCache.checkNotNull(palette, "Palette");
        ImageCache.checkNotNull(sources, "Sources");
        checkPositive(skyLines, "Sky lines");
        checkPositive(levelLines, "Level lines");
        final JsonWriter json = new JsonWriter();
        json.beginObject();
        json.name("format").value(ThemeLoader.FORMAT);
        json.name("version").value(ThemeLoader.VERSION);
        json.name("colorDepth").value(colorDepth);
        json.name("sky").beginObject();
        writeStops(json, skyLines, skyTop, skyHorizon);
        json.endObject();
        json.name("gradation").beginObject();
        json.name("palette").value(palette.path());
        json.name("colors").beginArray();
        final int count = sources.getColorCount();
        for (int i = 0; i < count; i++)
        {
            writeColor(json, sources.getSource(i), levelLines);
        }
        json.endArray();
        json.endObject();
        json.name("tints").beginArray().endArray();
        json.endObject();
        return json.toBytes();
    }

    /**
     * Writes the entry of a source color of the gradation.
     *
     * @param json The writer, inside the list of the colors.
     * @param source The source color, {@code 0xRRGGBB}.
     * @param levelLines The last level line.
     */
    private void writeColor(JsonWriter json, int source, int levelLines)
    {
        final long part = Math.round(contrast * MAX_SHIFT_PERCENT * WHOLE / PERCENT);
        final int top = ThemeColors.quantize(ThemeColors.mix(source & ThemeColors.RGB, light, part, WHOLE), colorDepth);
        final int bottom = ThemeColors.quantize(ThemeColors.mix(source & ThemeColors.RGB, shade, part, WHOLE),
                                                colorDepth);
        json.beginObject().name("source").value(format(source));
        writeStops(json, levelLines, top, bottom);
        json.endObject();
    }
}
