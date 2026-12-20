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
import com.b3dgs.lionengine.render.FilterParameter;

/**
 * Standard CRT post filter on the CPU (ADR-0033, ADR-0127, ADR-0131, REQ-FILTER-001, REQ-FILTER-005): the computation
 * of the CRT shader of {@code render-opengl}, pixel by pixel in double precision, so that both renderers give the same
 * image within the rounding of their arithmetic.
 *
 * <p>
 * The source is the frame scaled to the geometry size, the target has the same size. For each target pixel, the texture
 * coordinate of its center, from the bottom-left corner as on the GPU, is centered ({@code -1} to {@code 1}) and
 * curved: each axis multiplied by {@code 1} plus the curvature times the square of the other axis. Outside the source
 * after the curvature the pixel is black; otherwise the source pixel under the curved coordinate is taken,
 * nearest-neighbor, and its channels multiplied by the scanline, the vignette and the aperture grille, rounded. The
 * scanline follows the rows of the logical frame, counted from the top: at the position {@code p} in its row ({@code 0}
 * at the top), the light is {@code 1 - scanline * (0.5 - 0.5 * sin(2 * pi * p))}, the sine from a table of
 * {@value #SCAN_STEPS} steps (half a step of error at most). The vignette is
 * {@code 1 - vignette * 0.5 * (x * x + y * y)} of the curved coordinate. The grille keeps, in each group of three
 * columns of the target from the left, the red of the first, the green of the second and the blue of the third, and
 * multiplies the other channels by {@code 1 - mask}. The result is opaque.
 * </p>
 *
 * <p>
 * The parameters are those of {@link FilterParameter#standard(com.b3dgs.lionengine.render.OutputFilter)}, at their
 * defaults until {@link #setParameter(String, float)} changes them. The terms that depend on one axis only (the
 * centered coordinate and the curvature factor of each column and of each row) are computed once for a target size and
 * again only when the curvature changes, not for each pixel. They are kept in arrays created at the first frame of a
 * size, so a frame allocates nothing afterwards.
 * </p>
 */
final class AwtCrt implements CpuFilter
{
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
    /** Channels of a pixel, the width of a group of the grille. */
    private static final int CHANNELS = 3;
    /** Darkness of the scanline at the center of each step of a logical row, before its strength. */
    private static final double[] DARK = new double[SCAN_STEPS];

    static
    {
        for (int i = 0; i < SCAN_STEPS; i++)
        {
            final double position = (i + HALF) / SCAN_STEPS;
            DARK[i] = HALF - HALF * Math.sin(2.0 * Math.PI * position);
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

    /** Factor of each channel (red, green, blue) in each column of a group of the grille, by column then channel. */
    private final double[] grille = new double[CHANNELS * CHANNELS];
    /** Height of the logical frame, in rows. */
    private double frameHeight;
    /** Centered x of each column of the target, from {@code -1} (left) to {@code 1}. */
    private double[] columnX = new double[0];
    /** Curvature factor of each column, {@code 1} plus the curvature times the square of its centered x. */
    private double[] columnCurve = new double[0];
    /** Centered y of each row of the target, from {@code 1} (top) to {@code -1}. */
    private double[] rowY = new double[0];
    /** Curvature factor of each row, {@code 1} plus the curvature times the square of its centered y. */
    private double[] rowCurve = new double[0];
    /** Whether the curvature factors no longer match {@link #curvature}. */
    private boolean curveDirty = true;
    /** Strength of the scanlines. */
    private double scanline = FilterParameter.CRT_SCANLINE.defaultValue();
    /** Curvature. */
    private double curvature = FilterParameter.CRT_CURVATURE.defaultValue();
    /** Darkness of the vignette. */
    private double vignette = FilterParameter.CRT_VIGNETTE.defaultValue();

    /**
     * Creates the filter of a logical frame, its parameters at their defaults.
     *
     * @param frameHeight The logical frame height in pixels, whose rows the scanlines follow.
     */
    AwtCrt(int frameHeight)
    {
        this.frameHeight = frameHeight;
        setMask(FilterParameter.CRT_MASK.defaultValue());
    }

    /**
     * Sets the height of the logical frame, after a switch of the logical frame size (ADR-0451).
     *
     * @param height The logical frame height in pixels, whose rows the scanlines follow.
     */
    void setFrameHeight(int height)
    {
        frameHeight = height;
    }

    /**
     * Sets the strength of the grille.
     *
     * @param mask The strength, from {@code 0} to {@code 1}.
     */
    private void setMask(double mask)
    {
        for (int column = 0; column < CHANNELS; column++)
        {
            for (int channel = 0; channel < CHANNELS; channel++)
            {
                grille[column * CHANNELS + channel] = column == channel ? 1.0 : 1.0 - mask;
            }
        }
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
        prepare(targetWidth, targetHeight);
        for (int y = 0; y < targetHeight; y++)
        {
            final double centeredY = rowY[y];
            final double yCurve = rowCurve[y];
            final int row = y * targetWidth;
            for (int x = 0; x < targetWidth; x++)
            {
                target[row + x] = pixel(source,
                                        sourceWidth,
                                        sourceHeight,
                                        columnX[x] * yCurve,
                                        centeredY * columnCurve[x],
                                        x % CHANNELS);
            }
        }
    }

    /**
     * Computes the terms of each column and of each row, when the size changed or the curvature did.
     *
     * @param width The target width.
     * @param height The target height.
     */
    private void prepare(int width, int height)
    {
        if (columnX.length != width || rowY.length != height)
        {
            columnX = new double[width];
            columnCurve = new double[width];
            rowY = new double[height];
            rowCurve = new double[height];
            for (int x = 0; x < width; x++)
            {
                columnX[x] = (x + HALF) / width * 2.0 - 1.0;
            }
            for (int y = 0; y < height; y++)
            {
                rowY[y] = (height - y - HALF) / height * 2.0 - 1.0;
            }
            curveDirty = true;
        }
        if (curveDirty)
        {
            for (int x = 0; x < width; x++)
            {
                columnCurve[x] = 1.0 + curvature * columnX[x] * columnX[x];
            }
            for (int y = 0; y < height; y++)
            {
                rowCurve[y] = 1.0 + curvature * rowY[y] * rowY[y];
            }
            curveDirty = false;
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The names are those of {@link FilterParameter#CRT_SCANLINE}, {@link FilterParameter#CRT_MASK},
     * {@link FilterParameter#CRT_CURVATURE} and {@link FilterParameter#CRT_VIGNETTE}; the backend checks the range.
     * </p>
     *
     * @throws IllegalArgumentException If the name is not one of a CRT parameter.
     */
    @Override
    public void setParameter(String name, float value)
    {
        switch (name)
        {
            case "scanline" -> scanline = value;
            case "mask" -> setMask(value);
            case "curvature" ->
            {
                curvature = value;
                curveDirty = true;
            }
            case "vignette" -> vignette = value;
            default -> throw new IllegalArgumentException("No CRT parameter " + name);
        }
    }

    /**
     * Computes a target pixel.
     *
     * @param source The source pixels.
     * @param width The source width.
     * @param height The source height.
     * @param curvedX The curved x of the target pixel, from {@code -1} (left) to {@code 1} inside the curved screen.
     * @param curvedY The curved y of the target pixel, from {@code -1} (bottom) to {@code 1} inside the curved screen.
     * @param column The column of the target pixel in its group of the grille, from {@code 0} to {@code 2}.
     * @return The pixel, opaque.
     */
    private int pixel(int[] source, int width, int height, double curvedX, double curvedY, int column)
    {
        final double u = curvedX * HALF + HALF;
        final double v = curvedY * HALF + HALF;
        if (!isInside(u) || !isInside(v))
        {
            return OPAQUE;
        }
        final double position = (1.0 - v) * frameHeight;
        final double fraction = position - Math.floor(position);
        final double scan = 1.0 - scanline * DARK[Math.min(SCAN_STEPS - 1, (int) (fraction * SCAN_STEPS))];
        final double shade = 1.0 - vignette * HALF * (curvedX * curvedX + curvedY * curvedY);
        final double light = scan * shade;
        final int texel = source[(height - 1 - texel(v, height)) * width + texel(u, width)];
        final int group = column * CHANNELS;
        return OPAQUE
               | channel(texel, RED, light * grille[group])
               | channel(texel, GREEN, light * grille[group + 1])
               | channel(texel, 0, light * grille[group + 2]);
    }
}
