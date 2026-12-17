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
 * A sided cell in world coordinates: an axis-aligned box and its solid sides, the mask of {@link TileSides}
 * (REQ-MAP-021, ADR-0423).
 *
 * <p>
 * A plain mutable value, reused by its owner so that collision paths allocate nothing. The box is set as a
 * {@link Box} is: its center ({@link #getX()}, {@link #getY()}) and its full size ({@link #getWidth()},
 * {@link #getHeight()}) in meters, X right and Y up, its bounds computed as {@link Box} computes them, so the box of a
 * sided cell and the box of a solid shape of the same place are the same to the last bit; {@link #toBox(Box)} writes
 * it into a box. Each solid side blocks a mover crossing it from outside; a mover already inside the box is not pushed
 * by a side it was not beyond. The collision decides how a mover meets them.
 * </p>
 *
 * <p>
 * Invariants checked by {@link #set(double, double, double, double, int)}: every value is finite, the size is positive
 * or zero and the sides are a mask of {@link TileSides} ({@link TileSides#isValid(int)}). A new sided box is at
 * {@code (0, 0)} with a size of {@code 0} and no side.
 * </p>
 *
 * <p>
 * Not thread-safe; a sided box is owned by one caller at a time. No ECS, tile map or platform type.
 * </p>
 *
 * @since 11.0.0
 */
public final class SidedBox
{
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
    /** The solid sides, a mask of {@link TileSides}. */
    private int sides;

    /**
     * Creates a sided box at {@code (0, 0)} with a size of {@code 0} and no side.
     */
    public SidedBox()
    {
        super();
    }

    /**
     * Creates a sided box.
     *
     * @param x The center horizontal coordinate of the box, in meters, finite.
     * @param y The center vertical coordinate of the box, in meters, finite.
     * @param width The full width of the box, in meters, positive or zero, finite.
     * @param height The full height of the box, in meters, positive or zero, finite.
     * @param sides The solid sides, a mask of {@link TileSides}.
     * @throws IllegalArgumentException If a value is not finite, a size is negative or the sides are not a mask of
     *             {@link TileSides}.
     */
    public SidedBox(double x, double y, double width, double height, int sides)
    {
        super();

        set(x, y, width, height, sides);
    }

    /**
     * Sets the sided box.
     *
     * @param x The center horizontal coordinate of the box, in meters, finite.
     * @param y The center vertical coordinate of the box, in meters, finite.
     * @param width The full width of the box, in meters, positive or zero, finite.
     * @param height The full height of the box, in meters, positive or zero, finite.
     * @param sides The solid sides, a mask of {@link TileSides}.
     * @throws IllegalArgumentException If a value is not finite, a size is negative or the sides are not a mask of
     *             {@link TileSides}; the sided box is left unchanged.
     */
    public void set(double x, double y, double width, double height, int sides)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("Sided box center is not finite: " + x + SEPARATOR + y);
        }
        if (!isSize(width) || !isSize(height))
        {
            throw new IllegalArgumentException("Sided box size is negative or not finite: "
                                               + width
                                               + SEPARATOR
                                               + height);
        }
        if (!TileSides.isValid(sides))
        {
            throw new IllegalArgumentException("Sides are not a mask of TileSides: " + sides);
        }
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.sides = sides;
    }

    /**
     * Copies another sided box.
     *
     * @param other The sided box copied.
     * @throws IllegalArgumentException If the sided box is {@code null}.
     */
    public void set(SidedBox other)
    {
        if (other == null)
        {
            throw new IllegalArgumentException("Sided box is null");
        }
        x = other.x;
        y = other.y;
        width = other.width;
        height = other.height;
        sides = other.sides;
    }

    /**
     * Tells whether the box overlaps an area, by the strict test of {@link Box#overlaps(Box)}: a box that only touches
     * the area by an edge or a corner does not overlap it.
     *
     * @param area The area.
     * @return {@code true} if the box and the area overlap on both axes.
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
     * Writes the box into a box, without its sides. Allocates nothing.
     *
     * @param box The box written.
     * @throws IllegalArgumentException If the box is {@code null}.
     */
    public void toBox(Box box)
    {
        if (box == null)
        {
            throw new IllegalArgumentException("Box is null");
        }
        box.set(x, y, width, height);
    }

    /**
     * Tells whether a side is solid.
     *
     * @param side One side of {@link TileSides}, or a mask of several.
     * @return {@code true} if every side of the mask is solid.
     */
    public boolean has(int side)
    {
        return (sides & side) == side;
    }

    /**
     * Returns the solid sides.
     *
     * @return The mask of {@link TileSides}.
     */
    public int getSides()
    {
        return sides;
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
     * Returns the left bound of the box.
     *
     * @return {@code x - width / 2}, in meters.
     */
    public double getMinX()
    {
        return x - width * HALF;
    }

    /**
     * Returns the right bound of the box.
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
     * Describes the sided box.
     *
     * @return The center, the size and the sides.
     */
    @Override
    public String toString()
    {
        return "SidedBox[x=" + x + SEPARATOR + "y=" + y + SEPARATOR + "width=" + width + SEPARATOR + "height=" + height
               + SEPARATOR + "sides=" + sides + "]";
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
}
