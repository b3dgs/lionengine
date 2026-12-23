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
package com.b3dgs.lionengine.debug.drawing;

/**
 * The default colors of the markers of a debug drawing: a hue per index (REQ-DEBUG-005, ADR-0431).
 *
 * @since 11.0.0
 */
final class MarkerColors
{
    /** Number of sectors of the hue circle. */
    private static final double SECTORS = 6.0;
    /** Center of the sector where red is full. */
    private static final double RED_CENTER = 3.0;
    /** Center of the sector where green is full. */
    private static final double GREEN_CENTER = 2.0;
    /** Center of the sector where blue is full. */
    private static final double BLUE_CENTER = 4.0;
    /** Width of the sector where red is not full on its side. */
    private static final double RED_EDGE = 1.0;
    /** Width of the sector where green is not full on its side. */
    private static final double GREEN_EDGE = 2.0;
    /** Largest value of a channel. */
    private static final int CHANNEL = 255;
    /** Bits of a byte. */
    private static final int BYTE = 8;
    /** Bits of two bytes. */
    private static final int TWO_BYTES = 16;
    /** Bits of three bytes. */
    private static final int THREE_BYTES = 24;

    /**
     * Private constructor.
     */
    private MarkerColors()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the color of an index: its hue is its share of the circle, at full saturation and value.
     *
     * @param index The index, from {@code 0} to {@code count} excluded.
     * @param count The number of indexes, positive.
     * @param alpha The alpha of the color, from {@code 0} to {@code 255}.
     * @return The color, packed {@code 0xAARRGGBB}.
     */
    static int mark(int index, int count, int alpha)
    {
        final double position = (double) index / count * SECTORS;
        final double red = Math.clamp(Math.abs(position - RED_CENTER) - RED_EDGE, 0.0, 1.0);
        final double green = Math.clamp(GREEN_EDGE - Math.abs(position - GREEN_CENTER), 0.0, 1.0);
        final double blue = Math.clamp(GREEN_EDGE - Math.abs(position - BLUE_CENTER), 0.0, 1.0);
        return alpha << THREE_BYTES | channel(red) << TWO_BYTES | channel(green) << BYTE | channel(blue);
    }

    /**
     * Converts a channel.
     *
     * @param value The value, from {@code 0.0} to {@code 1.0}.
     * @return The channel, from {@code 0} to {@code 255}.
     */
    private static int channel(double value)
    {
        return (int) Math.round(value * CHANNEL);
    }
}
