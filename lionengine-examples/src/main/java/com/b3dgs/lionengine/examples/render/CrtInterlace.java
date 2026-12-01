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
package com.b3dgs.lionengine.examples.render;

import com.b3dgs.lionengine.render.CpuFilter;

/**
 * CPU version of the interlace of {@link CrtExample}: the field alternates at each call, one call per presented frame,
 * and the rows of the other field, counted from the top, keep {@code 1 - strength} of their light. Allocates nothing.
 */
final class CrtInterlace implements CpuFilter
{
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Byte mask of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Shift of the red channel. */
    private static final int RED = 16;
    /** Shift of the green channel. */
    private static final int GREEN = 8;

    /**
     * Returns a channel multiplied by a light, rounded.
     *
     * @param pixel The pixel.
     * @param shift The shift of the channel.
     * @param light The light, from {@code 0} to {@code 1}.
     * @return The channel at its shift.
     */
    private static int channel(int pixel, int shift, double light)
    {
        return (int) Math.round((pixel >> shift & CHANNEL) * light) << shift;
    }

    /**
     * Darkens a pixel.
     *
     * @param pixel The pixel.
     * @param light The light it keeps.
     * @return The pixel darkened, opaque.
     */
    private static int darken(int pixel, double light)
    {
        return OPAQUE | channel(pixel, RED, light) | channel(pixel, GREEN, light) | channel(pixel, 0, light);
    }

    /** Field of the next frame: {@code 0} darkens the odd rows, {@code 1} the even rows. */
    private int field;
    /** Strength of the interlace. */
    private float strength = CrtExample.STRENGTH.defaultValue();

    /**
     * Creates the filter.
     */
    CrtInterlace()
    {
        super();
    }

    @Override
    public void apply(int[] source,
                      int sourceWidth,
                      int sourceHeight,
                      int[] target,
                      int targetWidth,
                      int targetHeight)
    {
        final double light = 1.0 - strength;
        for (int y = 0; y < targetHeight; y++)
        {
            final boolean dark = (y & 1) != field;
            final int row = y * targetWidth;
            for (int x = 0; x < targetWidth; x++)
            {
                final int pixel = source[row + x];
                target[row + x] = dark ? darken(pixel, light) : pixel;
            }
        }
        field = 1 - field;
    }

    /**
     * Receives the strength, the only parameter of the interlace.
     *
     * @param name The name of the parameter, {@link CrtExample#STRENGTH}.
     * @param value The strength.
     */
    @Override
    public void setParameter(String name, float value)
    {
        if (CrtExample.STRENGTH.name().equals(name))
        {
            strength = value;
        }
    }
}
