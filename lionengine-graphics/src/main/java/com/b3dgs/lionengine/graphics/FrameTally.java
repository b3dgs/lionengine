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
 * The counters of one scan of a frame by {@link FrameComparison}: the pixels compared, masked and different, the
 * largest difference of each channel and the bounding box of the different pixels. Not thread-safe, one per scan.
 */
final class FrameTally
{
    /** The position of alpha, in bits. */
    static final int ALPHA_SHIFT = 24;
    /** The position of red, in bits. */
    static final int RED_SHIFT = 16;
    /** The position of green, in bits. */
    static final int GREEN_SHIFT = 8;
    /** The mask of a channel. */
    private static final int CHANNEL = 0xFF;

    /**
     * Returns the absolute difference of one channel.
     *
     * @param a The first pixel.
     * @param b The second pixel.
     * @param shift The position of the channel, in bits.
     * @return The difference in {@code [0, 255]}.
     */
    static int channel(int a, int b, int shift)
    {
        return Math.abs((a >>> shift & CHANNEL) - (b >>> shift & CHANNEL));
    }

    /** The pixels compared. */
    long compared;
    /** The pixels masked. */
    long masked;
    /** The pixels different. */
    long different;
    /** The largest difference of red. */
    int red;
    /** The largest difference of green. */
    int green;
    /** The largest difference of blue. */
    int blue;
    /** The largest difference of alpha. */
    int alpha;
    /** The leftmost column of a different pixel. */
    int minX = Integer.MAX_VALUE;
    /** The topmost row of a different pixel. */
    int minY = Integer.MAX_VALUE;
    /** The rightmost column of a different pixel. */
    int maxX = -1;
    /** The bottommost row of a different pixel. */
    int maxY = -1;

    /**
     * Creates the counters.
     */
    FrameTally()
    {
        super();
    }

    /**
     * Keeps the largest differences of the channels.
     *
     * @param a The pixel of the frame.
     * @param b The pixel of the reference.
     */
    void largest(int a, int b)
    {
        alpha = Math.max(alpha, channel(a, b, ALPHA_SHIFT));
        red = Math.max(red, channel(a, b, RED_SHIFT));
        green = Math.max(green, channel(a, b, GREEN_SHIFT));
        blue = Math.max(blue, channel(a, b, 0));
    }

    /**
     * Counts a different pixel.
     *
     * @param x The column.
     * @param y The row.
     */
    void addDifferent(int x, int y)
    {
        different++;
        minX = Math.min(minX, x);
        minY = Math.min(minY, y);
        maxX = Math.max(maxX, x);
        maxY = Math.max(maxY, y);
    }

    /**
     * Returns the bounding box of the different pixels.
     *
     * @return The box, empty when none.
     */
    FrameDifference.Box box()
    {
        final FrameDifference.Box box;
        if (different == 0L)
        {
            box = new FrameDifference.Box(0, 0, 0, 0);
        }
        else
        {
            box = new FrameDifference.Box(minX, minY, maxX - minX + 1, maxY - minY + 1);
        }
        return box;
    }
}
