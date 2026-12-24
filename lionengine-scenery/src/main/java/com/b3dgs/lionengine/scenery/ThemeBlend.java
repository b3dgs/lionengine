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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The colors between two themes, by the steps of the first one (ADR-0439, ADR-0503, ADR-0511): the bands of the sky,
 * the rows of the gradation and the tints, with what is drawn on a step. A {@link ThemeFade} has one, and the rows of
 * every step in its line palette; a {@link ThemeCycle} has one per theme of its ring, and the rows of the step it shows
 * in its line palette.
 *
 * <p>
 * Owner of nothing: the themes stay those of the code that made them, and a line palette it creates belongs to the view
 * that asked for it. Every method but those that create allocates nothing.
 * </p>
 */
final class ThemeBlend
{
    /** Start of the expected value of a message. */
    private static final String EXPECTED = ", expected ";

    /**
     * Checks that two gradations can fade.
     *
     * @param from The gradation of the first theme, maybe {@code null}.
     * @param to The gradation of the second theme, maybe {@code null}.
     * @throws IllegalArgumentException If one only is {@code null} or they have other source colors.
     */
    private static void checkGradations(ThemeGradation from, ThemeGradation to)
    {
        if ((from == null) != (to == null))
        {
            throw new IllegalArgumentException("Gradation in one theme only");
        }
        if (from != null && !from.getPalette().getSourceKey().equals(to.getPalette().getSourceKey()))
        {
            throw new IllegalArgumentException("Other source colors: "
                                               + to.getPalette().getSourceKey()
                                               + EXPECTED
                                               + from.getPalette().getSourceKey());
        }
    }

    /**
     * Creates the line palette of the blends of a cycle: the source colors, then as many rows as the blend with the
     * most bands has, which take the colors of a step by {@link #writeRows(PixelBuffer, int, int)}.
     *
     * @param blends The blends, at least one.
     * @return The line palette, in the texture store of the first theme, its rows holding the source colors;
     *         {@code null} without gradation.
     */
    static ThemeLines createCycleLines(ThemeBlend[] blends)
    {
        int rows = 0;
        for (final ThemeBlend blend : blends)
        {
            rows = Math.max(rows, blend.bandCount);
        }
        ThemeLines created = null;
        if (rows > 0)
        {
            final PixelBuffer pixels = blends[0].createPixels(rows);
            for (int row = 1; row <= rows; row++)
            {
                for (int column = 0; column < pixels.getWidth(); column++)
                {
                    pixels.setPixel(column, row, pixels.getPixel(column, 0));
                }
            }
            created = blends[0].create(pixels, true);
        }
        return created;
    }

    /** The first theme. */
    private final Theme first;
    /** The second theme. */
    private final Theme second;
    /** Number of steps. */
    private final int steps;
    /** {@code true} if both themes name the same background file. */
    private final boolean sameBackground;
    /** The bands of the sky, {@code null} for none. */
    private final ThemeSkyBands sky;
    /** The tints of every step. */
    private final ThemeFadeTints tints;
    /** Height of a band of the gradation, in level lines; {@code 0} without gradation. */
    private final int band;
    /** Number of bands of the gradation of one step; {@code 0} without gradation. */
    private final int bandCount;

    /**
     * Reads the colors of the sky of both themes and computes the tints of every step.
     *
     * @param first The theme at the step {@code 0}, open (never {@code null}).
     * @param second The theme at the last step, open, of the same number of lines (never {@code null}).
     * @throws IllegalArgumentException If a theme is {@code null}, the themes have other numbers of lines, or one only
     *             has a gradation, or their gradations have other source colors.
     * @throws IllegalStateException If a theme is closed.
     */
    ThemeBlend(Theme first, Theme second)
    {
        Checks.notNull(first, "First");
        Checks.notNull(second, "Second");
        first.checkOpen();
        second.checkOpen();
        if (first.getLineCount() != second.getLineCount())
        {
            throw new IllegalArgumentException("Other lines: "
                                               + second.getLineCount()
                                               + EXPECTED
                                               + first.getLineCount());
        }
        final ThemeDefinition from = first.getDefinition();
        final ThemeDefinition to = second.getDefinition();
        final ThemeGradation gradation = from.getGradation();
        checkGradations(gradation, to.getGradation());
        this.first = first;
        this.second = second;
        steps = from.getSteps();
        sameBackground = from.getBackgroundKey() != null && from.getBackgroundKey().equals(to.getBackgroundKey());
        sky = ThemeSkyBands.fade(from, to, steps, first.getLineCount());
        tints = new ThemeFadeTints(from.getTints(), to.getTints(), steps, from.getColorDepth());
        band = gradation == null ? 0 : gradation.getBand();
        bandCount = gradation == null ? 0 : gradation.getBandCount();
    }

    /**
     * Creates the line palette of a fade: the source colors, then the bands of every step.
     *
     * @return The line palette, in the texture store of the first theme; {@code null} without gradation.
     */
    ThemeLines createLines()
    {
        ThemeLines created = null;
        if (bandCount > 0)
        {
            final PixelBuffer pixels = createPixels((steps + 1) * bandCount);
            for (int step = 0; step <= steps; step++)
            {
                writeRows(pixels, getRow(step), step);
            }
            created = create(pixels, false);
        }
        return created;
    }

    /**
     * Creates the pixels of a palette, both themes having a gradation.
     *
     * @param rows The number of rows after the source colors.
     * @return The pixels, the source colors on the first row, the others transparent.
     */
    private PixelBuffer createPixels(int rows)
    {
        final ThemeGradation gradation = first.getDefinition().getGradation();
        final PixelBuffer pixels = new PixelBuffer(gradation.getPalette().getColorCount(), 1 + rows);
        gradation.writeSources(pixels);
        return pixels;
    }

    /**
     * Creates a line palette in the texture store of the first theme.
     *
     * @param pixels The pixels of the palette.
     * @param changing {@code true} if the colors of the rows change.
     * @return The line palette.
     */
    private ThemeLines create(PixelBuffer pixels, boolean changing)
    {
        return ThemeLines.create(first.getTextures(), pixels, first.getLineCount(), changing);
    }

    /**
     * Writes the rows of a step, both themes having a gradation.
     *
     * @param pixels The pixels of the palette.
     * @param row The row of the first band.
     * @param step The step.
     */
    void writeRows(PixelBuffer pixels, int row, int step)
    {
        final ThemeDefinition from = first.getDefinition();
        final ThemeDefinition to = second.getDefinition();
        from.getGradation()
            .writeFade(to.getGradation(), to.getColorDepth(), pixels, row, step, steps, from.getColorDepth());
    }

    /**
     * Returns the row of the first band of a step in the line palette of a fade ({@link #createLines()}).
     *
     * @param step The step.
     * @return The row.
     */
    int getRow(int step)
    {
        return 1 + step * bandCount;
    }

    /**
     * Returns the color depth of the colors.
     *
     * @return The color depth of the first theme.
     */
    int getColorDepth()
    {
        return first.getDefinition().getColorDepth();
    }

    /**
     * Returns the number of steps.
     *
     * @return The steps of the first theme.
     */
    int getSteps()
    {
        return steps;
    }

    /**
     * Returns the weight of the second theme on a step.
     *
     * @param step The step.
     * @return The weight, in {@code [0, 1]}.
     */
    double getWeight(int step)
    {
        return (double) step / steps;
    }

    /**
     * Returns the theme whose water is shown on a step: the second one from the half.
     *
     * @param step The step.
     * @return The theme.
     */
    Theme getWaterTheme(int step)
    {
        return step * 2 >= steps ? second : first;
    }

    /**
     * Draws the sky of a step, nothing without sky.
     *
     * @param commands The render commands.
     * @param step The step.
     * @param light The light, opaque.
     * @param width The width of the frame.
     * @param height The height of the frame.
     */
    void renderSky(CommandBuffer commands, int step, int light, int width, int height)
    {
        if (sky != null)
        {
            sky.render(commands, first.getShapes(), step, light, width, height);
        }
    }

    /**
     * Draws the backgrounds of a step: the one of the first theme alone when both name the same file, otherwise both,
     * at the opacity of their theme.
     *
     * @param commands The render commands.
     * @param step The step.
     * @param scrollX The left edge of the view.
     * @param scrollY The bottom edge of the view.
     * @param width The width of the frame.
     * @param height The height of the frame.
     */
    void renderBackgrounds(CommandBuffer commands, int step, double scrollX, double scrollY, int width, int height)
    {
        if (sameBackground)
        {
            first.renderBackground(commands, scrollX, scrollY, width, height, 1.0F);
        }
        else
        {
            final double weight = getWeight(step);
            first.renderBackground(commands, scrollX, scrollY, width, height, (float) (1.0 - weight));
            second.renderBackground(commands, scrollX, scrollY, width, height, (float) weight);
        }
    }

    /**
     * Writes the bands of the gradation into a line program, nothing without gradation.
     *
     * @param program The line program.
     * @param cameraY The level line shown by the line {@code 0} of the frame.
     * @param row The row of the first band in the line palette.
     */
    void apply(LineProgram program, int cameraY, int row)
    {
        if (bandCount > 0)
        {
            Theme.writeBands(program, cameraY, band, bandCount, row);
        }
    }

    /**
     * Returns the tint of a group on a step.
     *
     * @param group The group, maybe {@code null}.
     * @param step The step.
     * @return The color transform, {@link ColorTransform#NONE} for a group neither theme lists.
     */
    ColorTransform getTint(String group, int step)
    {
        return tints.get(group, step);
    }
}
