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
package com.b3dgs.lionengine.platform;

import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Where the logical frame is presented on the output surface (ADR-0006, ADR-0035, ADR-0043, ADR-0046, ADR-0459,
 * REQ-DISPLAY-004, REQ-DISPLAY-007).
 *
 * <p>
 * The rectangle is in device pixels of the output surface, origin at the top-left, Y down; the scales convert
 * logical-frame pixels to device pixels on each axis (equal for {@code FIT} and {@code INTEGER}, possibly different
 * for {@code STRETCH}). The platform computes it from the effective scaling policy, the logical frame size and the
 * surface size, at the frame boundary of each change. Render backends present with it; input adapters convert
 * device-pixel pointer positions back with {@link #toLogicalX(double)} and {@link #toLogicalY(double)}, at inbox
 * delivery on the runtime thread.
 * </p>
 *
 * <p>
 * {@link #of(ScalingPolicy, int, int, int, int)} is the one scaling function of the engine, so every platform and
 * backend gets the same values:
 * </p>
 *
 * <ul>
 * <li>{@link ScalingPolicy#FIT}: scale {@code min(surface width / logical width, surface height / logical height)} on
 * both axes; the presented size is the logical size times the scale, rounded to the nearest pixel and never larger
 * than the surface; centered.</li>
 * <li>{@link ScalingPolicy#INTEGER}: the largest integer scale at which the logical frame fits, centered; {@code FIT}
 * when the surface is smaller than the logical frame on an axis.</li>
 * <li>{@link ScalingPolicy#STRETCH}: the whole surface, with the scale of each axis.</li>
 * </ul>
 *
 * <p>
 * Centering puts the extra pixel of an odd margin on the right or bottom. An empty surface (a minimized window) gives
 * an empty rectangle at {@code (0, 0)} and scales of {@code 1}. Immutable and thread-safe.
 * </p>
 *
 * @param x The left edge of the presented frame, in device pixels.
 * @param y The top edge of the presented frame, in device pixels.
 * @param width The width of the presented frame, in device pixels (not negative).
 * @param height The height of the presented frame, in device pixels (not negative).
 * @param scaleX The horizontal scale from logical-frame pixels to device pixels (positive).
 * @param scaleY The vertical scale from logical-frame pixels to device pixels (positive).
 * @since 11.0.0
 */
public record PresentationGeometry(int x, int y, int width, int height, double scaleX, double scaleY)
{
    /** Scale of an empty surface. */
    private static final double EMPTY_SCALE = 1.0;

    /**
     * Scales the logical frame to the output surface.
     *
     * @param policy The scaling policy (never {@code null}); {@link ScalingPolicy#INTEGER} gives the geometry of
     *            {@link ScalingPolicy#FIT} when the logical frame does not fit in the surface.
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param surfaceWidth The surface width in device pixels (not negative).
     * @param surfaceHeight The surface height in device pixels (not negative).
     * @return The presented rectangle and its scales.
     * @throws IllegalArgumentException If {@code policy} is {@code null}, a logical size is not positive or a surface
     *             size is negative.
     */
    public static PresentationGeometry of(ScalingPolicy policy,
                                          int logicalWidth,
                                          int logicalHeight,
                                          int surfaceWidth,
                                          int surfaceHeight)
    {
        final ScalingPolicy applied = getApplied(policy, logicalWidth, logicalHeight, surfaceWidth, surfaceHeight);
        final double ratioX = surfaceWidth / (double) logicalWidth;
        final double ratioY = surfaceHeight / (double) logicalHeight;
        final PresentationGeometry geometry;
        if (surfaceWidth == 0 || surfaceHeight == 0)
        {
            geometry = new PresentationGeometry(0, 0, 0, 0, EMPTY_SCALE, EMPTY_SCALE);
        }
        else if (applied == ScalingPolicy.STRETCH)
        {
            geometry = new PresentationGeometry(0, 0, surfaceWidth, surfaceHeight, ratioX, ratioY);
        }
        else
        {
            final double fit = Math.min(ratioX, ratioY);
            final double scale = applied == ScalingPolicy.INTEGER ? Math.floor(fit) : fit;
            final int width = (int) Math.min(surfaceWidth, Math.round(logicalWidth * scale));
            final int height = (int) Math.min(surfaceHeight, Math.round(logicalHeight * scale));
            geometry = new PresentationGeometry((surfaceWidth - width) / 2,
                                                (surfaceHeight - height) / 2,
                                                width,
                                                height,
                                                scale,
                                                scale);
        }
        return geometry;
    }

    /**
     * Returns the policy applied for a requested one: {@code INTEGER} falls back to {@code FIT} when the surface is
     * smaller than the logical frame on an axis (ADR-0006), as an empty surface is.
     *
     * @param policy The requested scaling policy (never {@code null}).
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param surfaceWidth The surface width in device pixels (not negative).
     * @param surfaceHeight The surface height in device pixels (not negative).
     * @return The policy applied.
     * @throws IllegalArgumentException If {@code policy} is {@code null}, a logical size is not positive or a surface
     *             size is negative.
     */
    static ScalingPolicy getApplied(ScalingPolicy policy,
                                    int logicalWidth,
                                    int logicalHeight,
                                    int surfaceWidth,
                                    int surfaceHeight)
    {
        if (policy == null)
        {
            throw new IllegalArgumentException("Scaling policy must not be null");
        }
        if (logicalWidth <= 0 || logicalHeight <= 0 || surfaceWidth < 0 || surfaceHeight < 0)
        {
            throw new IllegalArgumentException("Invalid scaling of " + logicalWidth + 'x' + logicalHeight + " to "
                                               + surfaceWidth + 'x' + surfaceHeight);
        }
        final boolean smaller = surfaceWidth < logicalWidth || surfaceHeight < logicalHeight;
        return policy == ScalingPolicy.INTEGER && smaller ? ScalingPolicy.FIT : policy;
    }

    /**
     * Creates a geometry.
     *
     * @param x The left edge of the presented frame, in device pixels.
     * @param y The top edge of the presented frame, in device pixels.
     * @param width The width of the presented frame, in device pixels (not negative).
     * @param height The height of the presented frame, in device pixels (not negative).
     * @param scaleX The horizontal scale from logical-frame pixels to device pixels (positive and finite).
     * @param scaleY The vertical scale from logical-frame pixels to device pixels (positive and finite).
     * @throws IllegalArgumentException If a size is negative or a scale is not positive and finite.
     */
    public PresentationGeometry
    {
        if (width < 0 || height < 0 || !isValidScale(scaleX) || !isValidScale(scaleY))
        {
            throw new IllegalArgumentException("Invalid presentation geometry");
        }
    }

    /**
     * Tells whether a scale is valid.
     *
     * @param scale The scale.
     * @return {@code true} if the scale is positive and finite.
     */
    private static boolean isValidScale(double scale)
    {
        return scale > 0.0 && !Double.isInfinite(scale);
    }

    /**
     * Tells whether a device-pixel position is inside the presented frame.
     *
     * @param deviceX The horizontal position in device pixels.
     * @param deviceY The vertical position in device pixels.
     * @return {@code true} if the position is inside the presented frame.
     */
    public boolean contains(double deviceX, double deviceY)
    {
        return deviceX >= x && deviceY >= y && deviceX < x + width && deviceY < y + height;
    }

    /**
     * Converts a horizontal device-pixel position to logical-frame pixels.
     *
     * @param deviceX The horizontal position in device pixels.
     * @return The horizontal position in logical-frame pixels, outside {@code [0, logical width)} when the device
     *         position is outside the presented frame.
     */
    public double toLogicalX(double deviceX)
    {
        return (deviceX - x) / scaleX;
    }

    /**
     * Converts a vertical device-pixel position to logical-frame pixels.
     *
     * @param deviceY The vertical position in device pixels.
     * @return The vertical position in logical-frame pixels, outside {@code [0, logical height)} when the device
     *         position is outside the presented frame.
     */
    public double toLogicalY(double deviceY)
    {
        return (deviceY - y) / scaleY;
    }
}
