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
 * The result of the comparison of a frame with a reference picture (reference-checks.md, REQ-FE-005, ADR-0432),
 * given by {@link FrameComparison#compare(int[], int, int, PixelBuffer, PixelBuffer)}. Immutable.
 *
 * @param passed {@code true} if the frame matches the reference within the tolerance and the share accepted.
 * @param reason Why it did not pass, in English; empty when it passed.
 * @param actual The size of the frame compared.
 * @param reference The size of the reference.
 * @param pixels The counts of pixels; all zero when the sizes differ (nothing else is compared then).
 * @param largest The largest difference of each channel among the compared pixels.
 * @param box The bounding box of the different pixels, empty when none.
 * @since 11.0.0
 */
public record FrameDifference(boolean passed,
                              String reason,
                              FrameDifference.Size actual,
                              FrameDifference.Size reference,
                              FrameDifference.Counts pixels,
                              FrameDifference.Largest largest,
                              FrameDifference.Box box)
{
    /**
     * Tells whether the frame and the reference have the same size.
     *
     * @return {@code true} if both sizes are equal.
     */
    public boolean isSameSize()
    {
        return actual.equals(reference);
    }

    /**
     * Returns the share of different pixels among the compared ones.
     *
     * @return The share in {@code [0, 1]}, {@code 0} when no pixel was compared.
     */
    public double getShare()
    {
        final double share;
        if (pixels.compared() == 0L)
        {
            share = 0.0;
        }
        else
        {
            share = (double) pixels.different() / pixels.compared();
        }
        return share;
    }

    /**
     * The size of a picture.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     */
    public record Size(int width, int height)
    {
        // Record
    }

    /**
     * The counts of pixels.
     *
     * @param compared The pixels compared (not masked).
     * @param masked The pixels the mask hides.
     * @param different The compared pixels that differ beyond the tolerance.
     */
    public record Counts(long compared, long masked, long different)
    {
        // Record
    }

    /**
     * The largest absolute difference of each channel, in {@code [0, 255]}.
     *
     * @param red The red channel.
     * @param green The green channel.
     * @param blue The blue channel.
     * @param alpha The alpha channel.
     */
    public record Largest(int red, int green, int blue, int alpha)
    {
        // Record
    }

    /**
     * A box of pixels; empty when its width is {@code 0}.
     *
     * @param x The left column.
     * @param y The top row.
     * @param width The width in pixels, {@code 0} for no pixel.
     * @param height The height in pixels, {@code 0} for no pixel.
     */
    public record Box(int x, int y, int width, int height)
    {
        /**
         * Tells whether the box holds no pixel.
         *
         * @return {@code true} if the box is empty.
         */
        public boolean isEmpty()
        {
            return width == 0 || height == 0;
        }
    }
}
