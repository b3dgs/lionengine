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

/**
 * The arithmetic of the colors of a theme (ADR-0439): the quantization to a color depth and the linear interpolation
 * of two colors, component by component, rounded to the nearest.
 *
 * <p>
 * Colors are {@code 0xRRGGBB}; the bits above are ignored and cleared. Public for the tools that write a theme file or
 * show one, so that they round as the loader and the fades do (ADR-0483): a game gives colors to its theme file and
 * reads none here. Allocates nothing; any thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThemeColors
{
    /** Color depth of 8 bits per component, the default of a theme: every color is kept. */
    public static final int DEPTH_FULL = 8;
    /** Color depth of 4 bits per component: each component is a multiple of {@code 17}. */
    public static final int DEPTH_LOW = 4;

    /** Mask of the red, green and blue of a color. */
    static final int RGB = 0xFFFFFF;

    /** Shift between two components. */
    private static final int COMPONENT_SHIFT = 8;
    /** Shift of the highest component, the red one. */
    private static final int RED_SHIFT = 2 * COMPONENT_SHIFT;
    /** Mask of a component. */
    private static final int COMPONENT = 0xFF;
    /** Distance between two levels of a component at 4 bits: {@code 255 / 15}. */
    private static final int LEVEL = 17;
    /** Half of a level, rounded down: a component is rounded to the nearest level. */
    private static final int HALF_LEVEL = 8;

    /**
     * Quantizes a color to a color depth: at {@link #DEPTH_LOW}, each component is rounded to the nearest
     * multiple of {@code 17}; at another depth, the color is kept.
     *
     * @param rgb The color, {@code 0xRRGGBB}.
     * @param depth The color depth, {@link #DEPTH_FULL} or {@link #DEPTH_LOW} bits per component.
     * @return The color, {@code 0xRRGGBB}.
     */
    public static int quantize(int rgb, int depth)
    {
        int result = rgb & RGB;
        if (depth == DEPTH_LOW)
        {
            result = 0;
            for (int shift = 0; shift <= RED_SHIFT; shift += COMPONENT_SHIFT)
            {
                final int component = rgb >>> shift & COMPONENT;
                result |= (component + HALF_LEVEL) / LEVEL * LEVEL << shift;
            }
        }
        return result;
    }

    /**
     * Interpolates two colors linearly, component by component, rounded to the nearest (a half rounded up).
     *
     * @param first The color at the part {@code 0}, {@code 0xRRGGBB}.
     * @param second The color at the part {@code whole}, {@code 0xRRGGBB}.
     * @param part The part, in {@code [0, whole]}.
     * @param whole The whole, positive and at most {@code 2^50}, so that no product overflows.
     * @return The color, {@code 0xRRGGBB}.
     * @throws IllegalArgumentException If the whole is not positive or the part is outside {@code [0, whole]}.
     */
    public static int mix(int first, int second, long part, long whole)
    {
        if (whole <= 0L || part < 0L || part > whole)
        {
            throw new IllegalArgumentException("Part not in [0, " + whole + "]: " + part);
        }
        int result = 0;
        for (int shift = 0; shift <= RED_SHIFT; shift += COMPONENT_SHIFT)
        {
            final long from = first >>> shift & COMPONENT;
            final long to = second >>> shift & COMPONENT;
            final long value = (from * (whole - part) * 2 + to * part * 2 + whole) / (whole * 2);
            result |= (int) value << shift;
        }
        return result;
    }

    /**
     * Returns the color to multiply pixels with for a tint: white moved toward a color by an amount.
     *
     * @param rgb The color, {@code 0xRRGGBB}.
     * @param amount The amount, in {@code [0, 1]}.
     * @return The tint, {@code 0xFFRRGGBB}, white for the amount {@code 0}.
     */
    static int toTint(int rgb, double amount)
    {
        int result = Argb.OPAQUE;
        for (int shift = 0; shift <= RED_SHIFT; shift += COMPONENT_SHIFT)
        {
            final int component = rgb >>> shift & COMPONENT;
            result |= (int) Math.round(COMPONENT + (component - COMPONENT) * amount) << shift;
        }
        return result;
    }

    /**
     * Returns a color under a light: the product of both, component by component, rounded to the nearest, then
     * quantized to a color depth.
     *
     * @param argb The color, {@code 0xAARRGGBB} or {@code 0xRRGGBB}: its alpha is kept.
     * @param light The light, opaque: {@link CommandBuffer#NO_TINT} keeps the color as it is, not quantized.
     * @param depth The color depth, {@link #DEPTH_FULL} or {@link #DEPTH_LOW} bits per component.
     * @return The color under the light, with the alpha of the color.
     */
    static int light(int argb, int light, int depth)
    {
        int result = argb;
        if (light != CommandBuffer.NO_TINT)
        {
            result = argb & Argb.OPAQUE | quantize(Argb.multiply(argb, light), depth);
        }
        return result;
    }

    /**
     * Private constructor.
     */
    private ThemeColors()
    {
        throw new UnsupportedOperationException();
    }
}
