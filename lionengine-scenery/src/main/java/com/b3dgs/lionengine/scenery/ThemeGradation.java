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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The gradation of a theme file (ADR-0439): the colors of the source colors of a raster palette by level line, in
 * bands of level lines from the level line {@code 0} to the band of the last stop.
 *
 * <p>
 * Immutable. A source color without stops keeps its color on every line. The color of a band is the one of its first
 * level line.
 * </p>
 */
final class ThemeGradation
{
    /** Error start: a color that is not a source color of the palette. */
    static final String ERROR_SOURCE = "Not a source color of the palette: ";
    /** Error start: a source color given twice. */
    static final String ERROR_TWICE = "Source color given twice: ";

    /** The key of the palette image. */
    private final ResourceKey paletteKey;
    /** The palette. */
    private final RasterPalette palette;
    /** Height of a band, in level lines. */
    private final int band;
    /** The stops of each source color, {@code null} for a source color kept. */
    private final ThemeStops[] stops;
    /** Number of bands, from the level line {@code 0} to the band of the last stop. */
    private final int bandCount;

    /**
     * Reads the gradation.
     *
     * @param group The configuration of the {@code gradation} group (never {@code null}).
     * @param files The files the theme names (never {@code null}).
     * @param depth The color depth of the theme.
     * @throws DefinitionException If a member is missing, of the wrong kind or refused, a source is not a source color
     *             of the palette or is given twice, or stops do not increase; or the palette image is not a palette.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the palette image is missing or cannot be read.
     */
    ThemeGradation(Configuration group, ThemeFiles files, int depth)
    {
        paletteKey = ResourceKey.read(group, ThemeSchema.PALETTE);
        palette = files.palette(paletteKey);
        band = ThemeSchema.GRADATION_BAND.readInt(group);
        stops = new ThemeStops[palette.getColorCount()];
        final List<Configuration> elements = ThemeSchema.COLORS.read(group);
        int last = 0;
        for (int i = 0; i < elements.size(); i++)
        {
            final Configuration element = elements.get(i);
            final int source = ThemeSchema.SOURCE.readInt(element) & ThemeColors.RGB;
            final int slot = palette.getSlot(Argb.OPAQUE | source);
            if (slot == 0)
            {
                throw refuse(element, ERROR_SOURCE, source);
            }
            if (stops[slot - 1] != null)
            {
                throw refuse(element, ERROR_TWICE, source);
            }
            stops[slot - 1] = new ThemeStops(ThemeSchema.SOURCE_STOPS.read(element),
                                             ThemeSchema.LEVEL_STOP_LINE,
                                             ThemeSchema.LEVEL_STOP_COLOR,
                                             depth);
            last = Math.max(last, stops[slot - 1].getLastLine());
        }
        bandCount = last / band + 1;
    }

    /**
     * Returns the key of the palette image.
     *
     * @return The key (never {@code null}).
     */
    ResourceKey getPaletteKey()
    {
        return paletteKey;
    }

    /**
     * Returns the palette.
     *
     * @return The palette (never {@code null}).
     */
    RasterPalette getPalette()
    {
        return palette;
    }

    /**
     * Returns the height of a band.
     *
     * @return The height, in level lines, at least {@code 1}.
     */
    int getBand()
    {
        return band;
    }

    /**
     * Returns the number of bands.
     *
     * @return The number of bands from the level line {@code 0} to the band of the last stop, at least {@code 1}.
     */
    int getBandCount()
    {
        return bandCount;
    }

    /**
     * Returns the color of a source color on a level line.
     *
     * @param column The source color, in {@code [0, getPalette().getColorCount())}.
     * @param line The level line.
     * @param depth The color depth.
     * @return The color, {@code 0xRRGGBB}: the source color itself when it has no stops.
     */
    int getColor(int column, long line, int depth)
    {
        final ThemeStops color = stops[column];
        return color == null ? palette.getSource(column) : color.getColor(line, depth);
    }

    /**
     * Writes the rows of the gradation into the pixels of a palette image, from a row: the colors of each band.
     *
     * @param target The pixels, as wide as the palette has source colors.
     * @param firstRow The row of the first band.
     * @param depth The color depth.
     */
    void writeRows(PixelBuffer target, int firstRow, int depth)
    {
        final int count = palette.getColorCount();
        for (int i = 0; i < bandCount; i++)
        {
            for (int column = 0; column < count; column++)
            {
                final int rgb = getColor(column, (long) i * band, depth);
                target.setPixel(column, firstRow + i, Argb.OPAQUE | rgb);
            }
        }
    }

    /**
     * Writes the rows of one step of a fade into the pixels of a palette image: the bands of this gradation, each
     * color the interpolation of the colors of both gradations on the first level line of the band, quantized to the
     * color depth of this one. The colors of this gradation are kept as they are on the step {@code 0}, and a color
     * both gradations share is kept on every step: a source color without stops is not quantized.
     *
     * @param other The gradation faded to, of the same source colors.
     * @param otherDepth The color depth of the other gradation.
     * @param target The pixels, as wide as the palette has source colors.
     * @param firstRow The row of the first band of the step.
     * @param step The step, in {@code [0, steps]}.
     * @param steps The number of steps.
     * @param depth The color depth of this gradation.
     */
    void writeFade(ThemeGradation other,
                   int otherDepth,
                   PixelBuffer target,
                   int firstRow,
                   int step,
                   int steps,
                   int depth)
    {
        final int count = palette.getColorCount();
        for (int i = 0; i < bandCount; i++)
        {
            final long line = (long) i * band;
            for (int column = 0; column < count; column++)
            {
                final int from = getColor(column, line, depth);
                final int to = other.getColor(column, line, otherDepth);
                int rgb = from;
                if (step > 0 && from != to)
                {
                    rgb = ThemeColors.quantize(ThemeColors.mix(from, to, step, steps), depth);
                }
                target.setPixel(column, firstRow + i, Argb.OPAQUE | rgb);
            }
        }
    }

    /**
     * Writes the source colors into the first row of the pixels of a palette image.
     *
     * @param target The pixels, as wide as the palette has source colors.
     */
    void writeSources(PixelBuffer target)
    {
        final int count = palette.getColorCount();
        for (int column = 0; column < count; column++)
        {
            target.setPixel(column, 0, Argb.OPAQUE | palette.getSource(column));
        }
    }

    /**
     * Creates the error of a source color.
     *
     * @param element The configuration of the colors of the source.
     * @param message The start of the message.
     * @param source The source color.
     * @return The error, located at the source.
     */
    private static DefinitionException refuse(Configuration element, String message, int source)
    {
        return element.createError(ThemeSchema.SOURCE.getName(), message + Argb.toRgbText(source));
    }
}
