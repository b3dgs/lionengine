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

import java.util.Arrays;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.Checks;

/**
 * Several convex shapes held together, placed in world coordinates by one pose: a hammer, a cup, an anchor, any shape
 * one {@link ConvexShape} cannot give (REQ-PHYS-004, ADR-0590).
 *
 * <p>
 * Each part is a circle ({@link #add(Circle)}) or a convex polygon ({@link #add(ConvexShape)}, a box becoming the
 * polygon of its four corners), given where it stands in the coordinates of the compound; an outline that is not convex
 * is cut into convex parts ({@link #addOutline(double[])}). The pose ({@link #getX()}, {@link #getY()},
 * {@link #getAngle()}) turns the parts about the origin of these coordinates, then moves it. The parts may touch or
 * overlap: each one keeps its own area, so an overlap counts twice in the mass
 * ({@link MassData#compute(CompoundShape, double)}).
 * </p>
 *
 * <p>
 * Adding a part allocates, unless {@link #clear()} left the instance of a former part of the same kind at its index;
 * placing the compound does not. A new compound has no part and is at {@code (0, 0)} with an angle of {@code 0}.
 * Meters, degrees counter-clockwise, Y up. Not thread-safe; owned by one caller at a time.
 * </p>
 *
 * @since 11.0.0
 */
public final class CompoundShape
{
    /** The number of parts the arrays first hold. */
    private static final int CAPACITY = 4;
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";

    /** The coordinates of the polygon being added, two values each vertex. */
    private final double[] added = new double[ConvexPolygon.MAX_VERTICES * 2];
    /** Whether each part is a circle. */
    private boolean[] round = new boolean[CAPACITY];
    /** The placed circles, at the index of a polygon or after the last part one to use again or {@code null}. */
    private Circle[] circles = new Circle[CAPACITY];
    /** The placed polygons, at the index of a circle or after the last part one to use again or {@code null}. */
    private ConvexPolygon[] polygons = new ConvexPolygon[CAPACITY];
    /** The local centers of the circles, two values each. */
    private double[] centers = new double[CAPACITY * 2];
    /** The number of parts. */
    private int count;
    /** The horizontal position, in meters. */
    private double x;
    /** The vertical position, in meters. */
    private double y;
    /** The angle, in degrees. */
    private double angle;
    /** The left bound of the placed parts. */
    private double minX;
    /** The right bound of the placed parts. */
    private double maxX;
    /** The bottom bound of the placed parts. */
    private double minY;
    /** The top bound of the placed parts. */
    private double maxY;

    /**
     * Creates a compound without part.
     */
    public CompoundShape()
    {
        super();
    }

    /**
     * Adds a circle, its center read in the coordinates of the compound.
     *
     * @param circle The circle, copied, of positive radius.
     * @throws IllegalArgumentException If the circle is {@code null} or its radius is {@code 0}; the compound is left
     *             unchanged.
     */
    public void add(Circle circle)
    {
        Checks.notNull(circle, "Circle");
        Checks.positive(circle.getRadius(), "Circle radius");
        reserve();
        if (circles[count] == null)
        {
            circles[count] = new Circle();
        }
        circles[count].set(circle.getX(), circle.getY(), circle.getRadius());
        round[count] = true;
        centers[count * 2] = circle.getX();
        centers[count * 2 + 1] = circle.getY();
        count++;
        place();
    }

    /**
     * Adds a box or a convex polygon, its placed vertices read in the coordinates of the compound: the pose of the
     * shape is its place in the compound.
     *
     * @param shape The shape, copied.
     * @throws IllegalArgumentException If the shape is {@code null}; the compound is left unchanged.
     */
    public void add(ConvexShape shape)
    {
        Checks.notNull(shape, "Convex shape");
        final int vertices = shape.getVertexCount();
        for (int i = 0; i < vertices; i++)
        {
            added[i * 2] = shape.getVertexX(i);
            added[i * 2 + 1] = shape.getVertexY(i);
        }
        reserve();
        if (polygons[count] == null)
        {
            polygons[count] = new ConvexPolygon(Arrays.copyOf(added, vertices * 2));
        }
        else
        {
            polygons[count].setVertices(added, vertices * 2);
        }
        round[count] = false;
        count++;
        place();
    }

    /**
     * Adds the parts of an outline, convex or not: a closed line without crossing nor hole, cut into convex polygons of
     * at most {@link ConvexPolygon#MAX_VERTICES} vertices that cover it without overlap. The cut depends only on the
     * vertices and their order.
     *
     * @param coordinates The vertices in the coordinates of the compound, {@code x0, y0, x1, y1, ...}, in meters, at
     *            least three, counter-clockwise; a vertex on the straight line between its neighbours is left out.
     * @throws IllegalArgumentException If the coordinates are {@code null}, odd in number, fewer than six or not
     *             finite, or if the outline is clockwise, has no area, repeats a vertex or crosses itself; the compound
     *             is left unchanged.
     */
    public void addOutline(double[] coordinates)
    {
        for (final double[] part : OutlineCutter.cut(coordinates))
        {
            reserve();
            polygons[count] = new ConvexPolygon(part);
            round[count] = false;
            count++;
        }
        place();
    }

    /**
     * Removes every part, the pose kept. The next parts use their instances again.
     */
    public void clear()
    {
        count = 0;
        place();
    }

    /**
     * Places the compound. Allocates nothing.
     *
     * @param x The horizontal position of its origin, in meters, finite.
     * @param y The vertical position of its origin, in meters, finite.
     * @param angle The angle, in degrees, counter-clockwise, finite; kept as given.
     * @throws IllegalArgumentException If a value is not finite; the pose is left unchanged.
     */
    public void setPose(double x, double y, double angle)
    {
        ConvexShape.checkPose(x, y, angle);
        this.x = x;
        this.y = y;
        this.angle = angle;
        place();
    }

    /**
     * Returns the horizontal position.
     *
     * @return The horizontal position of the origin, in meters.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position.
     *
     * @return The vertical position of the origin, in meters.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the angle.
     *
     * @return The angle, in degrees, counter-clockwise, as given.
     */
    public double getAngle()
    {
        return angle;
    }

    /**
     * Returns the number of parts.
     *
     * @return The number of parts, positive or zero.
     */
    public int getPartCount()
    {
        return count;
    }

    /**
     * Tells whether a part is a circle.
     *
     * @param part The part index, in {@code [0, getPartCount())}, in the order they were added.
     * @return {@code true} for a circle, {@code false} for a polygon.
     * @throws IllegalArgumentException If the index is outside the parts.
     */
    public boolean isCircle(int part)
    {
        checkPart(part);
        return round[part];
    }

    /**
     * Returns a part that is a circle, placed by the pose.
     *
     * @param part The part index, in {@code [0, getPartCount())}.
     * @return The circle, owned by the compound: read only.
     * @throws IllegalArgumentException If the index is outside the parts or the part is a polygon.
     */
    public Circle getCircle(int part)
    {
        if (!isCircle(part))
        {
            throw new IllegalArgumentException("Part is not a circle: " + part);
        }
        return circles[part];
    }

    /**
     * Returns a part that is a polygon, placed by the pose.
     *
     * @param part The part index, in {@code [0, getPartCount())}.
     * @return The polygon, owned by the compound: read only.
     * @throws IllegalArgumentException If the index is outside the parts or the part is a circle.
     */
    public ConvexPolygon getPolygon(int part)
    {
        if (isCircle(part))
        {
            throw new IllegalArgumentException("Part is not a polygon: " + part);
        }
        return polygons[part];
    }

    /**
     * Returns the left bound of the placed parts.
     *
     * @return The left bound, in meters; the horizontal position without part.
     */
    public double getMinX()
    {
        return minX;
    }

    /**
     * Returns the right bound of the placed parts.
     *
     * @return The right bound, in meters; the horizontal position without part.
     */
    public double getMaxX()
    {
        return maxX;
    }

    /**
     * Returns the bottom bound of the placed parts.
     *
     * @return The bottom bound, in meters; the vertical position without part.
     */
    public double getMinY()
    {
        return minY;
    }

    /**
     * Returns the top bound of the placed parts.
     *
     * @return The top bound, in meters; the vertical position without part.
     */
    public double getMaxY()
    {
        return maxY;
    }

    /**
     * Describes the compound.
     *
     * @return The pose and the number of parts.
     */
    @Override
    public String toString()
    {
        return "CompoundShape[x="
               + x
               + SEPARATOR
               + "y="
               + y
               + SEPARATOR
               + "angle="
               + angle
               + SEPARATOR
               + "parts="
               + count
               + "]";
    }

    /**
     * Makes room for one more part.
     */
    private void reserve()
    {
        if (count == circles.length)
        {
            round = Arrays.copyOf(round, count * 2);
            circles = Arrays.copyOf(circles, count * 2);
            polygons = Arrays.copyOf(polygons, count * 2);
            centers = Arrays.copyOf(centers, count * 2 * 2);
        }
    }

    /**
     * Places every part at the pose and computes the bounds.
     */
    private void place()
    {
        final double cos = Angles.cos(angle);
        final double sin = Angles.sin(angle);
        minX = count == 0 ? x : Double.POSITIVE_INFINITY;
        maxX = count == 0 ? x : Double.NEGATIVE_INFINITY;
        minY = count == 0 ? y : Double.POSITIVE_INFINITY;
        maxY = count == 0 ? y : Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            if (round[i])
            {
                final Circle circle = circles[i];
                final double radius = circle.getRadius();
                final double localX = centers[i * 2];
                final double localY = centers[i * 2 + 1];
                final double centerX = x + cos * localX - sin * localY;
                final double centerY = y + sin * localX + cos * localY;
                circle.set(centerX, centerY, radius);
                include(centerX - radius, centerY - radius, centerX + radius, centerY + radius);
            }
            else
            {
                final ConvexPolygon polygon = polygons[i];
                polygon.place(x, y, angle);
                include(polygon.getMinX(), polygon.getMinY(), polygon.getMaxX(), polygon.getMaxY());
            }
        }
    }

    /**
     * Grows the bounds to hold a part.
     *
     * @param left The left bound of the part.
     * @param bottom The bottom bound of the part.
     * @param right The right bound of the part.
     * @param top The top bound of the part.
     */
    private void include(double left, double bottom, double right, double top)
    {
        minX = Math.min(minX, left);
        minY = Math.min(minY, bottom);
        maxX = Math.max(maxX, right);
        maxY = Math.max(maxY, top);
    }

    /**
     * Checks a part index.
     *
     * @param part The part index.
     * @throws IllegalArgumentException If the index is outside the parts.
     */
    private void checkPart(int part)
    {
        if (part < 0 || part >= count)
        {
            throw new IllegalArgumentException("Part outside [0, " + count + "): " + part);
        }
    }
}
