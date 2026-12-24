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
package com.b3dgs.lionengine.camera;

/**
 * The bounds of a {@link Camera}: an optional world rectangle in meters that the view stays inside (REQ-CAM-010,
 * ADR-0034, ADR-0095, ADR-0484).
 *
 * <p>
 * Each camera owns one, reached by {@link Camera#getBounds()}; it is created with the camera, without edges, and never
 * replaced. {@link Camera#update(double)} clamps the center after the follow, its smoothing and the zoom, with the view
 * size at the zoom of the step, before the shake, so a shake may show a little outside the bounds; on an axis where the
 * view is at least as large as the bounds, the view is centered on them. {@link Camera#snap()} clamps too.
 * </p>
 *
 * <p>
 * Not thread-safe: runtime thread only, in the update phase (REQ-LOOP-003). No method allocates except the message of a
 * refusal.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraBounds
{
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** {@code true} if bounds are set. */
    private boolean set;
    /** Left edge, in meters, {@link Double#NEGATIVE_INFINITY} without bounds. */
    private double minX = Double.NEGATIVE_INFINITY;
    /** Bottom edge, in meters, {@link Double#NEGATIVE_INFINITY} without bounds. */
    private double minY = Double.NEGATIVE_INFINITY;
    /** Right edge, in meters, {@link Double#POSITIVE_INFINITY} without bounds. */
    private double maxX = Double.POSITIVE_INFINITY;
    /** Top edge, in meters, {@link Double#POSITIVE_INFINITY} without bounds. */
    private double maxY = Double.POSITIVE_INFINITY;

    /**
     * Creates no bounds. Only the camera creates it.
     */
    CameraBounds()
    {
        super();
    }

    /**
     * Clamps a center on one axis so that the view stays inside the bounds, or centers it on the bounds when the view
     * is at least as large as them (the lowest center allowed is not below the highest one).
     *
     * @param center The center, in meters.
     * @param half The half size of the view, in meters, positive.
     * @param min The lowest edge of the bounds, in meters.
     * @param max The highest edge of the bounds, in meters, at least {@code min}.
     * @return The clamped center, in meters.
     */
    private static double clamp(double center, double half, double min, double max)
    {
        final double low = min + half;
        final double high = max - half;
        final double clamped;
        if (low >= high)
        {
            clamped = min * HALF + max * HALF;
        }
        else
        {
            clamped = Math.clamp(center, low, high);
        }
        return clamped;
    }

    /**
     * Sets the bounds: from the next {@link Camera#update(double)}, the view stays inside this world rectangle.
     * Replaces the previous bounds.
     *
     * @param left The left edge, in meters, finite.
     * @param bottom The bottom edge, in meters, Y up, finite.
     * @param right The right edge, in meters, finite, at least {@code left}.
     * @param top The top edge, in meters, Y up, finite, at least {@code bottom}.
     * @throws IllegalArgumentException If an edge is not finite, or a lowest edge is above its highest edge; the bounds
     *             are left unchanged.
     */
    public void set(double left, double bottom, double right, double top)
    {
        if (!isEdge(left, right) || !isEdge(bottom, top))
        {
            throw new IllegalArgumentException("Camera bounds not finite and ordered: "
                                               + left
                                               + CameraMath.SEPARATOR
                                               + bottom
                                               + CameraMath.SEPARATOR
                                               + right
                                               + CameraMath.SEPARATOR
                                               + top);
        }
        minX = left;
        minY = bottom;
        maxX = right;
        maxY = top;
        set = true;
    }

    /**
     * Removes the bounds: the view moves freely from now on. Does nothing without bounds.
     */
    public void clear()
    {
        minX = Double.NEGATIVE_INFINITY;
        minY = Double.NEGATIVE_INFINITY;
        maxX = Double.POSITIVE_INFINITY;
        maxY = Double.POSITIVE_INFINITY;
        set = false;
    }

    /**
     * Tells whether bounds are set.
     *
     * @return {@code true} if bounds are set.
     */
    public boolean isSet()
    {
        return set;
    }

    /**
     * Returns the left edge.
     *
     * @return The edge, in meters, {@link Double#NEGATIVE_INFINITY} without bounds.
     */
    public double getMinX()
    {
        return minX;
    }

    /**
     * Returns the bottom edge.
     *
     * @return The edge, in meters, Y up, {@link Double#NEGATIVE_INFINITY} without bounds.
     */
    public double getMinY()
    {
        return minY;
    }

    /**
     * Returns the right edge.
     *
     * @return The edge, in meters, {@link Double#POSITIVE_INFINITY} without bounds.
     */
    public double getMaxX()
    {
        return maxX;
    }

    /**
     * Returns the top edge.
     *
     * @return The edge, in meters, Y up, {@link Double#POSITIVE_INFINITY} without bounds.
     */
    public double getMaxY()
    {
        return maxY;
    }

    /**
     * Clamps a horizontal center. See {@link #clamp(double, double, double, double)}.
     *
     * @param center The center, in meters.
     * @param halfWidth The half width of the view, in meters, positive.
     * @return The clamped center, in meters, the center itself without bounds.
     */
    double clampX(double center, double halfWidth)
    {
        return set ? clamp(center, halfWidth, minX, maxX) : center;
    }

    /**
     * Clamps a vertical center. See {@link #clamp(double, double, double, double)}.
     *
     * @param center The center, in meters.
     * @param halfHeight The half height of the view, in meters, positive.
     * @return The clamped center, in meters, the center itself without bounds.
     */
    double clampY(double center, double halfHeight)
    {
        return set ? clamp(center, halfHeight, minY, maxY) : center;
    }

    /**
     * Returns the zoom under which the view is larger than the bounds on one axis at least.
     *
     * @param viewWidth The width of the view at zoom {@code 1}, in meters, positive.
     * @param viewHeight The height of the view at zoom {@code 1}, in meters, positive.
     * @return The zoom, {@code 0} without bounds, infinite for bounds without size on an axis.
     */
    double getLowestZoom(double viewWidth, double viewHeight)
    {
        return Math.max(viewWidth / (maxX - minX), viewHeight / (maxY - minY));
    }

    /**
     * Tells whether two edges of an axis are valid.
     *
     * @param min The lowest edge.
     * @param max The highest edge.
     * @return {@code true} if both are finite and {@code min} is at most {@code max}.
     */
    private static boolean isEdge(double min, double max)
    {
        return Double.isFinite(min) && Double.isFinite(max) && min <= max;
    }
}
