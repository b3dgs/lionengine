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

/**
 * The arithmetic of the colors of a theme (ADR-0439): the quantization to a color depth and the linear interpolation
 * of two colors, component by component, rounded to the nearest.
 *
 * <p>
 * Colors are {@code 0xRRGGBB}; the bits above are ignored and cleared. Allocates nothing.
 * </p>
 */
final class ThemeColors
{
    /** Mask of the red, green and blue of a color. */
    static final int RGB = 0xFFFFFF;
    /** Alpha of an opaque color, in place. */
    static final int OPAQUE = 0xFF000000;
    /** Shift of the alpha of a color. */
    static final int ALPHA_SHIFT = 24;

    /** Shift of the red of a color, the last component. */
    private static final int RED_SHIFT = 16;
    /** Shift between two components. */
    private static final int COMPONENT_SHIFT = 8;
    /** Mask of a component. */
    private static final int COMPONENT = 0xFF;
    /** Distance between two levels of a component at 4 bits: {@code 255 / 15}. */
    private static final int LEVEL = 17;
    /** Half of a level, rounded down: a component is rounded to the nearest level. */
    private static final int HALF_LEVEL = 8;

    /**
     * Quantizes a color to a color depth: at {@link ThemeSchema#DEPTH_LOW}, each component is rounded to the nearest
     * multiple of {@code 17}; at another depth, the color is kept.
     *
     * @param rgb The color, {@code 0xRRGGBB}.
     * @param depth The color depth, {@code 8} or {@code 4} bits per component.
     * @return The color, {@code 0xRRGGBB}.
     */
    static int quantize(int rgb, int depth)
    {
        int result = rgb & RGB;
        if (depth == ThemeSchema.DEPTH_LOW)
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
     * @param whole The whole, positive.
     * @return The color, {@code 0xRRGGBB}.
     */
    static int mix(int first, int second, long part, long whole)
    {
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
     * Private constructor.
     */
    private ThemeColors()
    {
        throw new UnsupportedOperationException();
    }
}
