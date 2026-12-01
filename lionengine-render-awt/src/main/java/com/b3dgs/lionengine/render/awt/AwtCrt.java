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
package com.b3dgs.lionengine.render.awt;

import com.b3dgs.lionengine.render.CpuFilter;

/**
 * Standard CRT post filter on the CPU (ADR-0033, ADR-0127, REQ-FILTER-001): the computation of the CRT shader of
 * {@code render-opengl}, pixel by pixel in double precision, so that both renderers give the same image within the
 * rounding of their arithmetic.
 *
 * <p>
 * The source is the frame scaled to the geometry size, the target has the same size. For each target pixel, the texture
 * coordinate of its center, from the bottom-left corner as on the GPU, is centered ({@code -1} to {@code 1}) and
 * curved: each axis multiplied by {@code 1} plus {@link #CURVATURE} times the square of the other axis. Outside the
 * source after the curvature the pixel is black; otherwise the source pixel under the curved coordinate is taken,
 * nearest-neighbor, and its channels multiplied by the scanline and the vignette, rounded. The scanline follows the
 * rows of the logical frame, counted from the top: at the position {@code p} in its row ({@code 0} at the top), the
 * light is {@code 1 - SCANLINE * (0.5 - 0.5 * sin(2 * pi * p))}, from a table of {@value #SCAN_STEPS} steps (half a
 * step of error at most). The vignette is {@code 1 - VIGNETTE * 0.5 * (x * x + y * y)} of the curved coordinate. The
 * result is opaque. Allocates nothing; stateless after its creation.
 * </p>
 */
final class AwtCrt implements CpuFilter
{
    /** Curvature: the corners are cut by this fraction of the half size (the value of the shader). */
    static final double CURVATURE = 0.03;
    /** Darkness of the scanlines: the darkest part of each logical row keeps {@code 1} less this value. */
    static final double SCANLINE = 0.3;
    /** Darkness of the vignette: the corners keep {@code 1} less this value. */
    static final double VIGNETTE = 0.2;
    /** Steps of the scanline table over one logical row. */
    static final int SCAN_STEPS = 1024;
    /** Half. */
    private static final double HALF = 0.5;
    /** Opaque black. */
    private static final int OPAQUE = 0xFF000000;
    /** Shift of the red channel. */
    private static final int RED = 16;
    /** Shift of the green channel. */
    private static final int GREEN = 8;
    /** Light of the scanline at the center of each step of a logical row. */
    private static final double[] SCAN = new double[SCAN_STEPS];

    static
    {
        for (int i = 0; i < SCAN_STEPS; i++)
        {
            final double position = (i + HALF) / SCAN_STEPS;
            SCAN[i] = 1.0 - SCANLINE * (HALF - HALF * Math.sin(2.0 * Math.PI * position));
        }
    }

    /**
     * Returns a channel multiplied by a light, rounded.
     *
     * @param pixel The pixel, {@code 0xAARRGGBB}.
     * @param shift The shift of the channel.
     * @param light The light, from {@code 0} to {@code 1}.
     * @return The channel, from {@code 0} to {@code 255}, at its shift.
     */
    private static int channel(int pixel, int shift, double light)
    {
        return Math.min(255, (int) ((pixel >> shift & 255) * light + HALF)) << shift;
    }

    /**
     * Returns the index of the texel under a texture coordinate, nearest-neighbor, clamped to the edge.
     *
     * @param coordinate The texture coordinate, from {@code 0} to {@code 1}.
     * @param size The size of the texture on that axis.
     * @return The index, from {@code 0} to {@code size - 1}.
     */
    private static int texel(double coordinate, int size)
    {
        return Math.min(size - 1, (int) (coordinate * size));
    }

    /**
     * Tells whether a curved texture coordinate is on the source.
     *
     * @param coordinate The texture coordinate.
     * @return {@code true} from {@code 0} to {@code 1} included.
     */
    private static boolean isInside(double coordinate)
    {
        return coordinate >= 0.0 && coordinate <= 1.0;
    }

    /** Height of the logical frame, in rows. */
    private final double frameHeight;

    /**
     * Creates the filter of a logical frame.
     *
     * @param frameHeight The logical frame height in pixels, whose rows the scanlines follow.
     */
    AwtCrt(int frameHeight)
    {
        this.frameHeight = frameHeight;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException If the target size differs from the source size, or a buffer is smaller than its
     *             size.
     */
    @Override
    public void apply(int[] source, int sourceWidth, int sourceHeight, int[] target, int targetWidth, int targetHeight)
    {
        final boolean sameSize = sourceWidth == targetWidth && sourceHeight == targetHeight;
        if (!sameSize || source.length < sourceWidth * sourceHeight || target.length < targetWidth * targetHeight)
        {
            throw new IllegalArgumentException("CRT needs a target of the source size: "
                                               + sourceWidth
                                               + 'x'
                                               + sourceHeight
                                               + " to "
                                               + targetWidth
                                               + 'x'
                                               + targetHeight);
        }
        for (int y = 0; y < targetHeight; y++)
        {
            final double centeredY = (targetHeight - y - HALF) / targetHeight * 2.0 - 1.0;
            final int row = y * targetWidth;
            for (int x = 0; x < targetWidth; x++)
            {
                final double centeredX = (x + HALF) / targetWidth * 2.0 - 1.0;
                target[row + x] = pixel(source, sourceWidth, sourceHeight, centeredX, centeredY);
            }
        }
    }

    /**
     * Computes a target pixel.
     *
     * @param source The source pixels.
     * @param width The source width.
     * @param height The source height.
     * @param centeredX The centered x of the target pixel, from {@code -1} (left) to {@code 1}.
     * @param centeredY The centered y of the target pixel, from {@code -1} (bottom) to {@code 1}.
     * @return The pixel, opaque.
     */
    private int pixel(int[] source, int width, int height, double centeredX, double centeredY)
    {
        final double curvedX = centeredX * (1.0 + CURVATURE * centeredY * centeredY);
        final double curvedY = centeredY * (1.0 + CURVATURE * centeredX * centeredX);
        final double u = curvedX * HALF + HALF;
        final double v = curvedY * HALF + HALF;
        if (!isInside(u) || !isInside(v))
        {
            return OPAQUE;
        }
        final double position = (1.0 - v) * frameHeight;
        final double fraction = position - Math.floor(position);
        final double scan = SCAN[Math.min(SCAN_STEPS - 1, (int) (fraction * SCAN_STEPS))];
        final double vignette = 1.0 - VIGNETTE * HALF * (curvedX * curvedX + curvedY * curvedY);
        final double light = scan * vignette;
        final int texel = source[(height - 1 - texel(v, height)) * width + texel(u, width)];
        return OPAQUE | channel(texel, RED, light) | channel(texel, GREEN, light) | channel(texel, 0, light);
    }
}
