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

import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * The bands of the sky of a view (ADR-0439, ADR-0511): one color per band of lines from the top of the frame, each
 * drawn as one tinted rectangle of the width of the frame. The colors of a band in the two themes of a fade are read
 * once; those of a step under a light are computed when the step or the light changes, in one array kept for the life
 * of the view. The sky of a theme alone is the step {@code 0} of a fade to a theme without sky.
 *
 * <p>
 * The colors are {@code 0xAARRGGBB}: the alpha is the opacity of the band, a band of opacity {@code 0} is not drawn.
 * The last band reaches the bottom of the frame. Drawing allocates nothing once the buffer fits the frame.
 * </p>
 */
final class ThemeSkyBands
{
    /** Opacity of an opaque band, out of {@code 255}. */
    private static final int OPACITY = 255;

    /**
     * Reads the bands of the sky of a theme.
     *
     * @param definition The definition of the theme.
     * @param lines The number of lines of the frame.
     * @return The bands, of the step {@code 0} only; {@code null} if the theme has no sky.
     */
    static ThemeSkyBands of(ThemeDefinition definition, int lines)
    {
        final ThemeSky sky = definition.getSky();
        ThemeSkyBands bands = null;
        if (sky != null)
        {
            bands = new ThemeSkyBands(sky, lines, definition.getColorDepth(), 1);
            readColors(definition, bands.band, bands.first);
            bands.hasFirst = true;
        }
        return bands;
    }

    /**
     * Reads the bands of the sky of a fade: the bands of the sky of the first theme, or of the second when the first
     * has none. When both themes have a sky, the color of a band is the interpolation of the colors of both skies on
     * its first line, quantized to the color depth of the first; when one only has a sky, its colors are drawn at the
     * opacity of its theme.
     *
     * @param first The definition of the first theme.
     * @param second The definition of the second theme.
     * @param steps The number of steps of the fade.
     * @param lines The number of lines of the frame.
     * @return The bands; {@code null} if neither theme has a sky.
     */
    static ThemeSkyBands fade(ThemeDefinition first, ThemeDefinition second, int steps, int lines)
    {
        final ThemeSky from = first.getSky();
        final ThemeSky to = second.getSky();
        ThemeSkyBands bands = null;
        if (from != null || to != null)
        {
            bands = new ThemeSkyBands(from == null ? to : from, lines, first.getColorDepth(), steps);
            bands.hasFirst = from != null;
            bands.hasSecond = to != null;
            readColors(first, bands.band, bands.first);
            readColors(second, bands.band, bands.second);
        }
        return bands;
    }

    /**
     * Reads the color of a theme on the first line of each band, nothing for a theme without sky.
     *
     * @param definition The definition of the theme.
     * @param band The height of a band.
     * @param target The colors, {@code 0xRRGGBB}, one per band.
     */
    private static void readColors(ThemeDefinition definition, int band, int[] target)
    {
        final ThemeSky sky = definition.getSky();
        if (sky != null)
        {
            for (int i = 0; i < target.length; i++)
            {
                target[i] = sky.getColor(i * band, definition.getHorizon(), definition.getColorDepth());
            }
        }
    }

    /**
     * Returns a part of an opacity, rounded to the nearest.
     *
     * @param part The part, in {@code [0, whole]}.
     * @param whole The whole, positive.
     * @return The opacity, in {@code [0, 255]}.
     */
    private static int weigh(int part, int whole)
    {
        return (OPACITY * part * 2 + whole) / (whole * 2);
    }

    /** Height of a band, in lines. */
    private final int band;
    /** The color depth of the first theme. */
    private final int depth;
    /** The number of steps. */
    private final int steps;
    /** The colors of the first theme, {@code 0xRRGGBB}. */
    private final int[] first;
    /** The colors of the second theme, {@code 0xRRGGBB}. */
    private final int[] second;
    /** The colors of the step and the light shown, {@code 0xAARRGGBB}. */
    private final int[] shown;
    /** Whether the first theme has a sky. */
    private boolean hasFirst;
    /** Whether the second theme has a sky. */
    private boolean hasSecond;
    /** The step shown, {@code -1} for none. */
    private int shownStep = -1;
    /** The light shown. */
    private int shownLight;

    /**
     * Creates the bands, without their colors.
     *
     * @param shape The sky that gives the bands.
     * @param lines The number of lines of the frame.
     * @param depth The color depth of the first theme.
     * @param steps The number of steps, positive.
     */
    private ThemeSkyBands(ThemeSky shape, int lines, int depth, int steps)
    {
        super();

        band = shape.getBand();
        this.depth = depth;
        this.steps = steps;
        final int count = shape.getBandCount(lines);
        first = new int[count];
        second = new int[count];
        shown = new int[count];
    }

    /**
     * Draws the bands of a step in the layer of the sky.
     *
     * @param commands The render commands of the frame.
     * @param shapes The shapes drawing the rectangles, whose layer is set to the one of the sky.
     * @param step The step, in {@code [0, steps]}.
     * @param light The light, opaque.
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    void render(CommandBuffer commands, Shapes shapes, int step, int light, int width, int height)
    {
        show(step, light);
        shapes.layer(Theme.SKY_LAYER);
        for (int i = 0; i < shown.length && (long) i * band < height; i++)
        {
            final int top = i * band;
            final int bottom = i == shown.length - 1 ? height : Math.min(height, top + band);
            final int argb = shown[i];
            if (argb >>> Argb.ALPHA_SHIFT != 0)
            {
                final int rowsHeight = bottom - top;
                shapes.color(argb).fillRectangle(commands, 0.0F, (float) top, (float) width, (float) rowsHeight);
            }
        }
    }

    /**
     * Computes the colors of a step under a light, nothing when they are the ones shown.
     *
     * @param step The step.
     * @param light The light, opaque.
     */
    private void show(int step, int light)
    {
        if (step != shownStep || light != shownLight)
        {
            shownStep = step;
            shownLight = light;
            for (int i = 0; i < shown.length; i++)
            {
                shown[i] = ThemeColors.light(getColor(i, step), light, depth);
            }
        }
    }

    /**
     * Computes the color of a band on a step, without light.
     *
     * @param index The band.
     * @param step The step.
     * @return The color, {@code 0xAARRGGBB}.
     */
    private int getColor(int index, int step)
    {
        final int argb;
        if (hasFirst && hasSecond)
        {
            final int mixed = ThemeColors.mix(first[index], second[index], step, steps);
            argb = Argb.OPAQUE | ThemeColors.quantize(mixed, depth);
        }
        else if (hasFirst)
        {
            argb = weigh(steps - step, steps) << Argb.ALPHA_SHIFT | first[index];
        }
        else
        {
            argb = weigh(step, steps) << Argb.ALPHA_SHIFT | second[index];
        }
        return argb;
    }
}
