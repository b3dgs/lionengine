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
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The colors between two themes, computed once for every step of the first one (ADR-0439, ADR-0503): the bands of the
 * sky, the rows of the gradation and the tints, with what is drawn on a step. A {@link ThemeFade} has one, a
 * {@link ThemeCycle} one per theme of its ring, the rows of all of them in one line palette.
 *
 * <p>
 * Immutable, and owner of nothing: the themes stay those of the code that made them. Every method but the constructor
 * and {@link #createLinePalette(ThemeBlend[])} allocates nothing.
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
     * Creates the line palette of blends that follow each other: the source colors, then the bands of every step of
     * each blend.
     *
     * @param blends The blends, each starting at the row the one before ends on, the first at the row {@code 1}.
     * @return The line palette, in the texture store of the first theme; {@code null} without gradation.
     */
    static LinePalette createLinePalette(ThemeBlend[] blends)
    {
        final Theme theme = blends[0].first;
        final ThemeGradation gradation = theme.getDefinition().getGradation();
        LinePalette created = null;
        if (gradation != null)
        {
            final PixelBuffer pixels = new PixelBuffer(gradation.getPalette().getColorCount(),
                                                       blends[blends.length - 1].getEndRow());
            gradation.writeSources(pixels);
            for (final ThemeBlend blend : blends)
            {
                blend.writeRows(pixels);
            }
            created = new LinePalette(theme.getTextures(), RasterPalette.of(pixels), theme.getLineCount());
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
    private final SkyBands sky;
    /** The tints of every step. */
    private final ThemeFadeTints tints;
    /** The row of the first band of the first step in the line palette. */
    private final int firstRow;
    /** Height of a band of the gradation, in level lines; {@code 0} without gradation. */
    private final int band;
    /** Number of bands of the gradation of one step; {@code 0} without gradation. */
    private final int bandCount;

    /**
     * Computes the colors of every step.
     *
     * @param first The theme at the step {@code 0}, open (never {@code null}).
     * @param second The theme at the last step, open, of the same number of lines (never {@code null}).
     * @param firstRow The row of the first band of the first step in the line palette.
     * @throws IllegalArgumentException If a theme is {@code null}, the themes have other numbers of lines, or one only
     *             has a gradation, or their gradations have other source colors.
     * @throws IllegalStateException If a theme is closed.
     */
    ThemeBlend(Theme first, Theme second, int firstRow)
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
        this.firstRow = firstRow;
        steps = from.getSteps();
        sameBackground = from.getBackgroundKey() != null && from.getBackgroundKey().equals(to.getBackgroundKey());
        sky = SkyBands.fade(from, to, steps, first.getLineCount());
        tints = new ThemeFadeTints(from.getTints(), to.getTints(), steps, from.getColorDepth());
        band = gradation == null ? 0 : gradation.getBand();
        bandCount = gradation == null ? 0 : gradation.getBandCount();
    }

    /**
     * Writes the rows of every step, both themes having a gradation.
     *
     * @param pixels The pixels of the palette image.
     */
    private void writeRows(PixelBuffer pixels)
    {
        final ThemeDefinition from = first.getDefinition();
        final ThemeDefinition to = second.getDefinition();
        final ThemeGradation gradation = from.getGradation();
        for (int step = 0; step <= steps; step++)
        {
            final int row = getRow(step);
            gradation.writeFade(to.getGradation(), to.getColorDepth(), pixels, row, step, steps, from.getColorDepth());
        }
    }

    /**
     * Returns the row of the first band of a step.
     *
     * @param step The step.
     * @return The row in the line palette.
     */
    private int getRow(int step)
    {
        return firstRow + step * bandCount;
    }

    /**
     * Returns the row after the last one of the blend.
     *
     * @return The first row of the blend that follows; the first row of this one without gradation.
     */
    int getEndRow()
    {
        return getRow(steps + 1);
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
     * @param width The width of the frame.
     * @param height The height of the frame.
     */
    void renderSky(CommandBuffer commands, int step, int width, int height)
    {
        if (sky != null)
        {
            sky.render(commands, first.getShapes(), step, width, height);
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
     * Writes the bands of the gradation of a step into a line program, nothing without gradation.
     *
     * @param program The line program.
     * @param cameraY The level line shown by the line {@code 0} of the frame.
     * @param step The step.
     */
    void apply(LineProgram program, int cameraY, int step)
    {
        if (bandCount > 0)
        {
            Theme.writeBands(program, cameraY, band, bandCount, getRow(step));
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
