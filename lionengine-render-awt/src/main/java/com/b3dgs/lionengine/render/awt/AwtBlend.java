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

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.RenderCommand;

/**
 * The blend modes of the AWT renderer other than {@link BlendMode#NORMAL}, which Java2D has no composite for (ADR-0196,
 * REQ-SPRITE-014).
 *
 * <p>
 * Such an entry is drawn by Java2D, as a normal entry is (its transform, nearest-neighbor sampling, its tinted copy),
 * on a transparent premultiplied image of the logical frame size, without opacity; an entry that is not rotated nor
 * scaled is copied there by {@link AwtScaled} instead, with the pixels Java2D gives it, through
 * {@link #getPixels()} (ADR-0300). The pixels of its bounds inside its
 * viewport are then combined with the frame on the CPU by the formula of its mode, its opacity (its alpha times the
 * alpha of its tint) applied there, each channel rounded half up; then its bounds are cleared, so that the image is
 * transparent again for the next entry. A source pixel is the color of the texture premultiplied by its alpha, rounded
 * to 8 bits by Java2D: the result is the exact formula for an opaque texel, and within one unit for a translucent one.
 * </p>
 *
 * <p>
 * The image is made at the first such entry. Allocation: only when the bounds of an entry hold more pixels than any
 * before (two arrays, grown), besides what Java2D allocates to draw a rotated or a scaled entry. Runtime thread only.
 * </p>
 */
final class AwtBlend
{
    /** Maximum value of a color channel. */
    private static final double CHANNEL_MAX = 255.0;
    /** Half a unit, for the rounding. */
    private static final double HALF = 0.5;
    /** Mask of a color channel. */
    private static final int CHANNEL = 0xFF;
    /** Bits of a color channel. */
    private static final int CHANNEL_BITS = 8;
    /** Shift of the red channel, the highest color channel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the alpha channel. */
    private static final int ALPHA_SHIFT = 24;
    /** Corners of the rectangle of an entry. */
    private static final int CORNER_COUNT = 4;
    /** Index of the horizontal coordinate of the second corner. */
    private static final int SECOND_X = 2;
    /** Index of the vertical coordinate of the third corner. */
    private static final int THIRD_Y = 5;
    /** Index of the horizontal coordinate of the fourth corner. */
    private static final int FOURTH_X = 6;
    /** Index of the vertical coordinate of the fourth corner. */
    private static final int FOURTH_Y = 7;

    /**
     * Returns a coordinate as a pixel edge inside a size.
     *
     * @param value The coordinate, maybe outside {@code [0, size]} or not a number.
     * @param size The size.
     * @return The edge in {@code [0, size]}, {@code 0} for a value that is not a number.
     */
    private static int edge(double value, int size)
    {
        return (int) Math.clamp(value, 0.0, size);
    }

    /**
     * Adds a source pixel to a frame pixel: each channel {@code d + s * a}, rounded half up, at most 255.
     *
     * @param target The frame pixel.
     * @param source The source pixel, premultiplied by its alpha.
     * @param opacity The opacity of the entry, multiplying the source.
     * @return The frame pixel.
     */
    static int add(int target, int source, double opacity)
    {
        int result = 0;
        for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
        {
            final int sum = (int) ((target >> shift & CHANNEL) + (source >> shift & CHANNEL) * opacity + HALF);
            result |= Math.min(sum, CHANNEL) << shift;
        }
        return result;
    }

    /**
     * Multiplies a frame pixel by a source pixel blended toward white by its opacity: each channel
     * {@code d * (1 - a + a * s / 255)}, rounded half up.
     *
     * @param target The frame pixel.
     * @param source The source pixel, premultiplied by its alpha.
     * @param opacity The opacity of the entry, multiplying the source and its alpha.
     * @return The frame pixel.
     */
    static int multiply(int target, int source, double opacity)
    {
        final double kept = CHANNEL_MAX - (source >>> ALPHA_SHIFT) * opacity;
        int result = 0;
        for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
        {
            final double factor = kept + (source >> shift & CHANNEL) * opacity;
            result |= (int) ((target >> shift & CHANNEL) * factor / CHANNEL_MAX + HALF) << shift;
        }
        return result;
    }

    /** Corners of the rectangle of the entry, in its own space: x and y of each. */
    private final double[] corners = new double[CORNER_COUNT * 2];
    /** Corners of the rectangle of the entry, on the frame. */
    private final double[] transformed = new double[CORNER_COUNT * 2];
    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Transparent image the entries are drawn on, {@code null} until the first one. */
    private BufferedImage image;
    /** Graphics of the image. */
    private Graphics2D graphics;
    /** Pixels of the image, premultiplied. */
    private int[] pixels;
    /** Pixels of the image in the bounds of the entry, grown when needed. */
    private int[] sources = new int[0];
    /** Pixels of the frame combined with the entry, grown when needed. */
    private int[] targets = new int[0];
    /** Left edge of the bounds of the entry. */
    private int left;
    /** Top edge of the bounds of the entry. */
    private int top;
    /** Right edge of the bounds of the entry, excluded. */
    private int right;
    /** Bottom edge of the bounds of the entry, excluded. */
    private int bottom;

    /**
     * Creates the blending of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    AwtBlend(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    /**
     * Prepares the drawing of an entry: its bounds on the frame, a pixel more on each side than its transformed
     * rectangle.
     *
     * @param transform The transform of the entry, from its source rectangle to the frame.
     * @param sourceWidth The width of its source rectangle.
     * @param sourceHeight The height of its source rectangle.
     * @return The graphics to draw it with, its transform set; {@code null} when it covers no pixel of the frame.
     */
    Graphics2D begin(AffineTransform transform, int sourceWidth, int sourceHeight)
    {
        corners[SECOND_X] = sourceWidth;
        corners[THIRD_Y] = sourceHeight;
        corners[FOURTH_X] = sourceWidth;
        corners[FOURTH_Y] = sourceHeight;
        transform.transform(corners, 0, transformed, 0, CORNER_COUNT);
        double minX = transformed[0];
        double maxX = minX;
        double minY = transformed[1];
        double maxY = minY;
        for (int i = 2; i < transformed.length; i += 2)
        {
            minX = Math.min(minX, transformed[i]);
            maxX = Math.max(maxX, transformed[i]);
            minY = Math.min(minY, transformed[i + 1]);
            maxY = Math.max(maxY, transformed[i + 1]);
        }
        left = edge(Math.floor(minX) - 1.0, width);
        right = edge(Math.ceil(maxX) + 1.0, width);
        top = edge(Math.floor(minY) - 1.0, height);
        bottom = edge(Math.ceil(maxY) + 1.0, height);
        if (left >= right || top >= bottom)
        {
            return null;
        }
        if (image == null)
        {
            image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
            graphics = image.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                                      RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            graphics.setComposite(AlphaComposite.Src);
            pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        }
        graphics.setTransform(transform);
        return graphics;
    }

    /**
     * Returns the pixels of the image the entries are drawn on, for an entry written there directly between
     * {@link #begin(AffineTransform, int, int)} and {@link #end(BufferedImage, RenderCommand)}.
     *
     * @return The pixels, of the logical frame size, premultiplied; {@code null} before the first entry begun.
     */
    int[] getPixels()
    {
        return pixels;
    }

    /**
     * Combines the entry drawn since {@link #begin(AffineTransform, int, int)} with the frame, inside its viewport, by
     * its blend mode, then clears its bounds.
     *
     * @param frame The image of the logical frame.
     * @param command The entry.
     */
    void end(BufferedImage frame, RenderCommand command)
    {
        final int boundsWidth = right - left;
        final int count = boundsWidth * (bottom - top);
        if (sources.length < count)
        {
            sources = new int[count];
            targets = new int[count];
        }
        image.getRaster().getDataElements(left, top, boundsWidth, bottom - top, sources);
        final int x = Math.max(left, command.getViewportX());
        final int y = Math.max(top, command.getViewportY());
        final int areaWidth = Math.min(right, command.getViewportX() + command.getViewportWidth()) - x;
        final int areaHeight = Math.min(bottom, command.getViewportY() + command.getViewportHeight()) - y;
        if (areaWidth > 0 && areaHeight > 0)
        {
            frame.getRaster().getDataElements(x, y, areaWidth, areaHeight, targets);
            final boolean additive = command.getBlend() == BlendMode.ADDITIVE;
            final double opacity = command.getAlpha() * ((command.getTint() >>> ALPHA_SHIFT) / CHANNEL_MAX);
            for (int row = 0; row < areaHeight; row++)
            {
                final int offset = (y - top + row) * boundsWidth + x - left;
                for (int column = 0; column < areaWidth; column++)
                {
                    combine(sources[offset + column], row * areaWidth + column, opacity, additive);
                }
            }
            frame.getRaster().setDataElements(x, y, areaWidth, areaHeight, targets);
        }
        Arrays.fill(sources, 0, count, 0);
        image.getRaster().setDataElements(left, top, boundsWidth, bottom - top, sources);
    }

    /**
     * Combines a source pixel with a frame pixel of {@link #targets}.
     *
     * @param source The source pixel, premultiplied by its alpha; {@code 0} changes nothing.
     * @param index The index of the frame pixel.
     * @param opacity The opacity of the entry.
     * @param additive {@code true} to add, {@code false} to multiply.
     */
    private void combine(int source, int index, double opacity, boolean additive)
    {
        if (source != 0)
        {
            final int target = targets[index];
            targets[index] = additive ? add(target, source, opacity) : multiply(target, source, opacity);
        }
    }
}
