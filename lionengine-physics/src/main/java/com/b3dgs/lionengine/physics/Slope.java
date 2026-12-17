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
package com.b3dgs.lionengine.physics;

/**
 * A floor slope in world coordinates: an axis-aligned box, solid under a straight surface that goes from a height at
 * its left edge to a height at its right edge, in meters (REQ-MAP-014, ADR-0229, ADR-0240).
 *
 * <p>
 * A plain mutable value, reused by its owner so that collision paths allocate nothing. The box is set as a
 * {@link Box} is: its center ({@link #getX()}, {@link #getY()}) and its full size ({@link #getWidth()},
 * {@link #getHeight()}) in meters, X right and Y up, its bounds computed as {@link Box} computes them, so the box of a
 * slope and the box of a solid shape of the same place are the same to the last bit. The surface is given by two
 * heights, fractions of the height of the box in {@code [}{@value #MIN_HEIGHT}{@code , }{@value #MAX_HEIGHT}{@code ]}:
 * {@link #getLeft()} at the left edge and {@link #getRight()} at the right edge, so the line of the surface goes from
 * {@code (minX, minY + left * height)} to {@code (maxX, minY + right * height)}, of gradient {@code right - left}
 * ({@link #getGradient()}). {@code 0} to {@code 1} rises 45 degrees to the right in a square box, {@code 1} to
 * {@code 0} to the left, equal heights a flat floor, {@code 0} to {@code 2} rises 2 for 1 (REQ-MAP-022).
 * </p>
 *
 * <p>
 * The line is clipped to the box (ADR-0424): where it is in {@code [0, 1]} it is the floor; where it is above the top
 * of the box the floor is the top of the box (the box is full up to its top there); where it is under the bottom of the
 * box there is no floor ({@link #hasFloor(double)}), the surface being in the box below. So a rise of 2 for 1 is the
 * two boxes of one column {@code (0, 2)} under {@code (-1, 1)}, and a slope with both heights in {@code [0, 1]} is the
 * slope of 45 degrees and gentler of ADR-0240. A slope is a floor only: it has no ceiling, and its box tells where it
 * is, the place a query finds it and a collision reports it.
 * </p>
 *
 * <p>
 * Invariants checked by {@link #set(double, double, double, double, double, double)}: every value is finite, the size
 * is positive or zero and both heights are in {@code [}{@value #MIN_HEIGHT}{@code , }{@value #MAX_HEIGHT}{@code ]}
 * ({@link #isHeight(double)}). A new slope is at {@code (0, 0)} with a size of {@code 0} and both heights {@code 0}.
 * </p>
 *
 * <p>
 * Not thread-safe; a slope is owned by one caller at a time. No ECS, tile map or platform type.
 * </p>
 *
 * @since 11.0.0
 */
public final class Slope
{
    /**
     * The lowest height of the surface at an edge, a fraction of the height of the box (REQ-MAP-022, ADR-0424).
     *
     * @since 11.0.0
     */
    public static final double MIN_HEIGHT = -1.0;
    /**
     * The highest height of the surface at an edge, a fraction of the height of the box (REQ-MAP-022, ADR-0424).
     *
     * @since 11.0.0
     */
    public static final double MAX_HEIGHT = 2.0;

    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";

    /** Center horizontal coordinate, in meters. */
    private double x;
    /** Center vertical coordinate, in meters. */
    private double y;
    /** Full width, in meters. */
    private double width;
    /** Full height, in meters. */
    private double height;
    /** Height of the surface at the left edge, a fraction of the height in {@code [-1, 2]}. */
    private double left;
    /** Height of the surface at the right edge, a fraction of the height in {@code [-1, 2]}. */
    private double right;

    /**
     * Creates a slope at {@code (0, 0)} with a size of {@code 0} and both heights {@code 0}.
     */
    public Slope()
    {
        super();
    }

    /**
     * Creates a slope.
     *
     * @param x The center horizontal coordinate of the box, in meters, finite.
     * @param y The center vertical coordinate of the box, in meters, finite.
     * @param width The full width of the box, in meters, positive or zero, finite.
     * @param height The full height of the box, in meters, positive or zero, finite.
     * @param left The height of the surface at the left edge, a fraction of the height in {@code [-1, 2]}.
     * @param right The height of the surface at the right edge, a fraction of the height in {@code [-1, 2]}.
     * @throws IllegalArgumentException If a value is not finite, a size is negative or a height is outside
     *             {@code [-1, 2]}.
     */
    public Slope(double x, double y, double width, double height, double left, double right)
    {
        super();

        set(x, y, width, height, left, right);
    }

    /**
     * Sets the slope.
     *
     * @param x The center horizontal coordinate of the box, in meters, finite.
     * @param y The center vertical coordinate of the box, in meters, finite.
     * @param width The full width of the box, in meters, positive or zero, finite.
     * @param height The full height of the box, in meters, positive or zero, finite.
     * @param left The height of the surface at the left edge, a fraction of the height in {@code [-1, 2]}.
     * @param right The height of the surface at the right edge, a fraction of the height in {@code [-1, 2]}.
     * @throws IllegalArgumentException If a value is not finite, a size is negative or a height is outside
     *             {@code [-1, 2]}; the slope is left unchanged.
     */
    public void set(double x, double y, double width, double height, double left, double right)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("Slope center is not finite: " + x + SEPARATOR + y);
        }
        if (!isSize(width) || !isSize(height))
        {
            throw new IllegalArgumentException("Slope size is negative or not finite: " + width + SEPARATOR + height);
        }
        if (!isHeight(left) || !isHeight(right))
        {
            throw new IllegalArgumentException("Slope height not in [-1, 2]: " + left + SEPARATOR + right);
        }
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.left = left;
        this.right = right;
    }

    /**
     * Copies another slope.
     *
     * @param other The slope copied.
     * @throws IllegalArgumentException If the slope is {@code null}.
     */
    public void set(Slope other)
    {
        if (other == null)
        {
            throw new IllegalArgumentException("Slope is null");
        }
        x = other.x;
        y = other.y;
        width = other.width;
        height = other.height;
        left = other.left;
        right = other.right;
    }

    /**
     * Tells whether the box of this slope overlaps an area, by the strict test of {@link Box#overlaps(Box)}: a slope
     * whose box only touches the area by an edge or a corner does not overlap it, wherever its surface is.
     *
     * @param area The area.
     * @return {@code true} if the box of the slope and the area overlap on both axes.
     * @throws IllegalArgumentException If the area is {@code null}.
     */
    public boolean overlaps(Box area)
    {
        if (area == null)
        {
            throw new IllegalArgumentException("Area is null");
        }
        return Box.overlaps(getMinX(), getMaxX(), area.getMinX(), area.getMaxX())
               && Box.overlaps(getMinY(), getMaxY(), area.getMinY(), area.getMaxY());
    }

    /**
     * Returns the vertical coordinate of the floor at a horizontal coordinate: the line of the surface, from the left
     * end to the right end, the left height at and before the left edge, the right height at and after the right edge
     * (the left height first when the box has no width), clipped to the box: the top of the box where the line is above
     * it, the bottom of the box where the line is under it, where there is no floor ({@link #hasFloor(double)}).
     * Allocates nothing.
     *
     * @param atX The horizontal coordinate, in meters.
     * @return The vertical coordinate of the floor, in meters, in {@code [minY, maxY]} up to the rounding, never
     *         {@code NaN}.
     * @throws IllegalArgumentException If the coordinate is not a number.
     */
    public double getSurfaceY(double atX)
    {
        final double fraction = Math.clamp(getLine(atX), 0.0, 1.0);
        return getMinY() + fraction * height;
    }

    /**
     * Tells whether the slope has a floor at a horizontal coordinate: its line, as {@link #getSurfaceY(double)} takes
     * it, is at or above the bottom of the box there (REQ-MAP-022, ADR-0424). Allocates nothing.
     *
     * @param atX The horizontal coordinate, in meters.
     * @return {@code true} if the line is at or above the bottom of the box, {@code false} if the surface is in the box
     *         below.
     * @throws IllegalArgumentException If the coordinate is not a number.
     * @since 11.0.0
     */
    public boolean hasFloor(double atX)
    {
        return getLine(atX) >= 0.0;
    }

    /**
     * Returns the gradient of the surface: its rise over its run, both in sides of the box, {@code right - left}; the
     * rise over the run in meters in a square box (REQ-MAP-022, ADR-0424).
     *
     * @return The gradient, in {@code [-3, 3]}, positive rising to the right.
     * @since 11.0.0
     */
    public double getGradient()
    {
        return right - left;
    }

    /**
     * Tells whether a value is a valid height of the surface at an edge: in
     * {@code [}{@value #MIN_HEIGHT}{@code , }{@value #MAX_HEIGHT}{@code ]}, so that a gradient is at most {@code 3}
     * (about 71.6 degrees), not a number excluded (REQ-MAP-022, ADR-0424).
     *
     * @param height The height, a fraction of the height of the box.
     * @return {@code true} if valid.
     * @since 11.0.0
     */
    public static boolean isHeight(double height)
    {
        return height >= MIN_HEIGHT && height <= MAX_HEIGHT;
    }

    /**
     * Returns the center horizontal coordinate of the box.
     *
     * @return The center X, in meters.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the center vertical coordinate of the box.
     *
     * @return The center Y, in meters.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the full width of the box.
     *
     * @return The width, in meters, positive or zero.
     */
    public double getWidth()
    {
        return width;
    }

    /**
     * Returns the full height of the box.
     *
     * @return The height, in meters, positive or zero.
     */
    public double getHeight()
    {
        return height;
    }

    /**
     * Returns the height of the surface at the left edge.
     *
     * @return The height, a fraction of the height of the box in {@code [-1, 2]}.
     */
    public double getLeft()
    {
        return left;
    }

    /**
     * Returns the height of the surface at the right edge.
     *
     * @return The height, a fraction of the height of the box in {@code [-1, 2]}.
     */
    public double getRight()
    {
        return right;
    }

    /**
     * Returns the left bound of the box, where the surface starts.
     *
     * @return {@code x - width / 2}, in meters.
     */
    public double getMinX()
    {
        return x - width * HALF;
    }

    /**
     * Returns the right bound of the box, where the surface ends.
     *
     * @return {@code x + width / 2}, in meters.
     */
    public double getMaxX()
    {
        return x + width * HALF;
    }

    /**
     * Returns the bottom bound of the box.
     *
     * @return {@code y - height / 2}, in meters.
     */
    public double getMinY()
    {
        return y - height * HALF;
    }

    /**
     * Returns the top bound of the box.
     *
     * @return {@code y + height / 2}, in meters.
     */
    public double getMaxY()
    {
        return y + height * HALF;
    }

    /**
     * Describes the slope.
     *
     * @return The center, the size and the heights.
     */
    @Override
    public String toString()
    {
        return "Slope[x=" + x + SEPARATOR + "y=" + y + SEPARATOR + "width=" + width + SEPARATOR + "height=" + height
               + SEPARATOR + "left=" + left + SEPARATOR + "right=" + right + "]";
    }

    /**
     * Tells whether a value is a valid size.
     *
     * @param size The size.
     * @return {@code true} if positive or zero and finite.
     */
    private static boolean isSize(double size)
    {
        return size >= 0.0 && size < Double.POSITIVE_INFINITY;
    }

    /**
     * Returns the line of the surface at a horizontal coordinate, before the clipping to the box.
     *
     * @param atX The horizontal coordinate, in meters.
     * @return The height of the line, a fraction of the height of the box.
     * @throws IllegalArgumentException If the coordinate is not a number.
     */
    private double getLine(double atX)
    {
        if (Double.isNaN(atX))
        {
            throw new IllegalArgumentException("Slope coordinate is not a number");
        }
        final double minX = getMinX();
        final double maxX = getMaxX();
        final double fraction;
        if (atX <= minX)
        {
            fraction = left;
        }
        else if (atX >= maxX)
        {
            fraction = right;
        }
        else
        {
            fraction = left + (right - left) * ((atX - minX) / (maxX - minX));
        }
        return fraction;
    }
}
