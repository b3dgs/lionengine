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
package com.b3dgs.lionengine.render;

/**
 * Output size of a pass of a filter, on each axis relative to the size of its source, relative to the size of the
 * output of the filter, or absolute (ADR-0131, ADR-0135, REQ-FILTER-007).
 *
 * <p>
 * The size on an axis is the source size or the output size times the factor, truncated to a whole number of pixels
 * and at least {@code 1}, or the factor itself for {@link Type#ABSOLUTE}. The source of a pass is the output of the
 * previous pass, the input of the filter for the first one; the output of the filter is the presentation geometry size
 * (ADR-0064). Immutable and thread-safe.
 * </p>
 *
 * @param typeX The type of the horizontal size (never {@code null}).
 * @param x The horizontal factor: finite and positive, a whole number of pixels from {@code 1} for
 *            {@link Type#ABSOLUTE}.
 * @param typeY The type of the vertical size (never {@code null}).
 * @param y The vertical factor: finite and positive, a whole number of pixels from {@code 1} for
 *            {@link Type#ABSOLUTE}.
 * @since 11.0.0
 */
public record PassScale(Type typeX, float x, Type typeY, float y)
{
    /** The size of the output of the filter on both axes. */
    public static final PassScale OUTPUT_SIZE = output(1.0F);
    /** The size of the source of the pass on both axes. */
    public static final PassScale SOURCE_SIZE = source(1.0F);

    /** Error message of an invalid scale. */
    private static final String ERROR = "Invalid pass scale: ";

    /**
     * Creates a scale relative to the source on both axes.
     *
     * @param factor The factor, finite and positive.
     * @return The scale.
     * @throws IllegalArgumentException If the factor is not finite and positive.
     */
    public static PassScale source(float factor)
    {
        return new PassScale(Type.SOURCE, factor, Type.SOURCE, factor);
    }

    /**
     * Creates a scale relative to the output of the filter on both axes.
     *
     * @param factor The factor, finite and positive.
     * @return The scale.
     * @throws IllegalArgumentException If the factor is not finite and positive.
     */
    public static PassScale output(float factor)
    {
        return new PassScale(Type.OUTPUT, factor, Type.OUTPUT, factor);
    }

    /**
     * Creates an absolute scale.
     *
     * @param width The width in pixels, from {@code 1}.
     * @param height The height in pixels, from {@code 1}.
     * @return The scale.
     * @throws IllegalArgumentException If a size is below {@code 1}.
     */
    public static PassScale absolute(int width, int height)
    {
        return new PassScale(Type.ABSOLUTE, (float) width, Type.ABSOLUTE, (float) height);
    }

    /**
     * Tells whether a factor is valid for a type.
     *
     * @param type The type.
     * @param factor The factor.
     * @return {@code true} if the factor is finite and positive, and a whole number of pixels from {@code 1} for
     *         {@link Type#ABSOLUTE}.
     */
    private static boolean isValid(Type type, float factor)
    {
        final boolean positive = Float.isFinite(factor) && factor > 0.0F;
        if (type == Type.ABSOLUTE)
        {
            return positive && factor >= 1.0F && Float.compare(factor, (float) Math.floor(factor)) == 0;
        }
        return positive;
    }

    /**
     * Computes a size on one axis.
     *
     * @param type The type of the axis.
     * @param factor The factor of the axis.
     * @param source The source size in pixels.
     * @param output The output size of the filter in pixels.
     * @return The size in pixels, at least {@code 1}.
     */
    private static int size(Type type, float factor, int source, int output)
    {
        final double size = switch (type)
        {
            case SOURCE -> factor * (double) source;
            case OUTPUT -> factor * (double) output;
            case ABSOLUTE -> factor;
        };
        return Math.max(1, (int) Math.min(size, Integer.MAX_VALUE));
    }

    /**
     * Creates a scale.
     *
     * @param typeX The type of the horizontal size (never {@code null}).
     * @param x The horizontal factor: finite and positive, a whole number of pixels from {@code 1} for
     *            {@link Type#ABSOLUTE}.
     * @param typeY The type of the vertical size (never {@code null}).
     * @param y The vertical factor: finite and positive, a whole number of pixels from {@code 1} for
     *            {@link Type#ABSOLUTE}.
     * @throws IllegalArgumentException If a type is {@code null} or a factor is not valid for its type.
     */
    public PassScale
    {
        if (typeX == null || typeY == null || !isValid(typeX, x) || !isValid(typeY, y))
        {
            throw new IllegalArgumentException(ERROR + typeX + ' ' + x + ", " + typeY + ' ' + y);
        }
    }

    /**
     * Computes the width of the output of a pass.
     *
     * @param sourceWidth The width of the source of the pass in pixels.
     * @param outputWidth The width of the output of the filter in pixels.
     * @return The width in pixels, at least {@code 1}.
     */
    public int width(int sourceWidth, int outputWidth)
    {
        return size(typeX, x, sourceWidth, outputWidth);
    }

    /**
     * Computes the height of the output of a pass.
     *
     * @param sourceHeight The height of the source of the pass in pixels.
     * @param outputHeight The height of the output of the filter in pixels.
     * @return The height in pixels, at least {@code 1}.
     */
    public int height(int sourceHeight, int outputHeight)
    {
        return size(typeY, y, sourceHeight, outputHeight);
    }

    /**
     * What the size of a pass on one axis is relative to.
     */
    public enum Type
    {
        /** The size of the source of the pass times the factor. */
        SOURCE,
        /** The size of the output of the filter times the factor. */
        OUTPUT,
        /** The factor, a number of pixels. */
        ABSOLUTE
    }
}
