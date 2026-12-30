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
package com.b3dgs.lionengine.dynamics;

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * The parts of the polygon or the compound of a {@link RigidBody} as the body keeps them, value by value: what a codec
 * writes to send the shape and reads to give another body the same one, bit for bit (REQ-DYN-006, REQ-MP-013,
 * ADR-0624).
 *
 * <p>
 * Each part is a circle of three values, the center then the radius, or a convex polygon of {@code 3} to {@code 8}
 * vertices, two values each, counter-clockwise. In meters, X right and Y up, around the center of mass of the body at
 * an angle of {@code 0}. A polygon is one part, not a compound.
 * </p>
 *
 * <p>
 * Owned by a body: {@link #get(RigidBody)} gives the parts of its shape, read only, and {@link #edit(RigidBody)} an
 * instance to fill, applied by {@link #apply(RigidBody)}. The values are taken as they come, checked when they are
 * applied. Allocates only to hold more values than ever before. Not thread-safe.
 * </p>
 *
 * <p>
 * A circle and a box have no parts to read, their sizes are enough: {@link #setCircle(RigidBody, double)} and
 * {@link #setBox(RigidBody, double, double)} give them to a body without a shape to copy (ADR-0625).
 * </p>
 *
 * @since 11.0.0
 */
public final class ShapeParts
{
    /** Values of a circle. */
    private static final int CIRCLE_VALUES = 3;
    /** Parts the arrays first hold. */
    private static final int PARTS = 4;
    /** Values the array first holds. */
    private static final int CAPACITY = PARTS * 8;

    /**
     * Returns the parts of the polygon or the compound of a body, as it keeps them around its center of mass: the same
     * values give another body the same shape, bit for bit (ADR-0624), which its placed vertices do not.
     *
     * @param body The body.
     * @return The parts, owned by the body: read only, until its shape changes.
     * @throws IllegalStateException If the shape is not a polygon or a compound.
     */
    public static ShapeParts get(RigidBody body)
    {
        return body.geometry.getParts();
    }

    /**
     * Returns the parts to fill for the next {@link #apply(RigidBody)}: call {@link #clear(boolean)} on them first. The
     * shape of the body does not change before it, and the parts applied are to be filled again.
     *
     * @param body The body.
     * @return The parts, owned by the body.
     */
    public static ShapeParts edit(RigidBody body)
    {
        return body.geometry.edit();
    }

    /**
     * Sets the shape of a body to the parts filled in {@link #edit(RigidBody)}, in place: neither shifted nor turned,
     * since they come from {@link #get(RigidBody)}. A body that already has these parts keeps its shape. Allocates
     * nothing once the body held shapes as large.
     *
     * @param body The body.
     * @return {@code true} if the body has this shape; {@code false} if the parts are refused, the shape left
     *         unchanged: a value missing or left over, not finite, a radius not positive, vertices that do not form a
     *         strictly convex counter-clockwise polygon, a polygon of several parts or a compound without part.
     */
    public static boolean apply(RigidBody body)
    {
        return body.geometry.apply(body.getDensity());
    }

    /**
     * Sets the shape of a body to a circle centered on its center of mass, as {@link RigidBody#setShape(Circle)} does,
     * in place. Allocates nothing.
     *
     * @param body The body.
     * @param radius The radius, in meters, positive and finite.
     * @throws IllegalArgumentException If the radius is not positive and finite; the shape is left unchanged.
     */
    public static void setCircle(RigidBody body, double radius)
    {
        Checks.positive(radius, "Circle radius");
        body.geometry.setCircle(radius);
        body.geometry.compute(body.getDensity());
    }

    /**
     * Sets the shape of a body to a box centered on its center of mass at the angle of the body, as
     * {@link RigidBody#setShape(ConvexShape)} does with an {@link OrientedBox}, in place. Allocates nothing.
     *
     * @param body The body.
     * @param halfWidth The half width, in meters, positive and finite.
     * @param halfHeight The half height, in meters, positive and finite.
     * @throws IllegalArgumentException If a half extent is not positive and finite; the shape is left unchanged.
     */
    public static void setBox(RigidBody body, double halfWidth, double halfHeight)
    {
        body.geometry.setBox(halfWidth, halfHeight);
        body.geometry.compute(body.getDensity());
    }

    /** The vertices of each part, {@code 0} for a circle. */
    private int[] vertices = new int[PARTS];
    /** The values of the parts, one after the other. */
    private double[] values = new double[CAPACITY];
    /** The number of parts. */
    private int count;
    /** The number of values. */
    private int size;
    /** The number of values the parts need. */
    private int expected;
    /** Whether the shape is a compound. */
    private boolean compound;

    /**
     * Creates an empty instance.
     */
    ShapeParts()
    {
        super();
    }

    /**
     * Removes the parts.
     *
     * @param compound {@code true} for the parts of a compound, {@code false} for a single polygon.
     */
    public void clear(boolean compound)
    {
        this.compound = compound;
        count = 0;
        size = 0;
        expected = 0;
    }

    /**
     * Adds a part after the last one, its values given next by {@link #addValue(double)}.
     *
     * @param vertexCount The number of vertices of a polygon, in {@code [3, 8]}, or {@code 0} for a circle.
     * @throws IllegalArgumentException If the number is neither.
     */
    public void addPart(int vertexCount)
    {
        if (vertexCount != 0 && (vertexCount < ConvexPolygon.MIN_VERTICES || vertexCount > ConvexPolygon.MAX_VERTICES))
        {
            throw new IllegalArgumentException("Part needs 0 or 3 to 8 vertices: " + vertexCount);
        }
        if (count == vertices.length)
        {
            vertices = Arrays.copyOf(vertices, count * 2 + 1);
        }
        vertices[count] = vertexCount;
        count++;
        expected += valueCount(vertexCount);
    }

    /**
     * Adds a value after the last one: for a circle the coordinates of its center then its radius, for a polygon the
     * coordinates of its vertices, counter-clockwise.
     *
     * @param value The value, in meters.
     */
    public void addValue(double value)
    {
        if (size == values.length)
        {
            values = Arrays.copyOf(values, size * 2 + 1);
        }
        values[size] = value;
        size++;
    }

    /**
     * Tells whether the parts are those of a compound.
     *
     * @return {@code true} for a compound, {@code false} for a polygon.
     */
    public boolean isCompound()
    {
        return compound;
    }

    /**
     * Returns the number of parts.
     *
     * @return The number of parts, {@code 1} for a polygon.
     */
    public int getPartCount()
    {
        return count;
    }

    /**
     * Returns the number of vertices of a part.
     *
     * @param part The part index, in {@code [0, getPartCount())}.
     * @return The number of vertices, {@code 0} for a circle.
     * @throws IllegalArgumentException If the index is outside the parts.
     */
    public int getVertexCount(int part)
    {
        check(part, count);
        return vertices[part];
    }

    /**
     * Returns the number of values of all the parts.
     *
     * @return The number of values: {@code 3} per circle, {@code 2} per vertex.
     */
    public int getValueCount()
    {
        return size;
    }

    /**
     * Returns a value, those of the parts following each other in their order.
     *
     * @param index The value index, in {@code [0, getValueCount())}.
     * @return The value, in meters.
     * @throws IllegalArgumentException If the index is outside the values.
     */
    public double getValue(int index)
    {
        check(index, size);
        return values[index];
    }

    /**
     * Tells whether other parts are the same.
     *
     * @param other The other parts.
     * @return {@code true} if every part has the same values, bit for bit.
     */
    boolean isSame(ShapeParts other)
    {
        boolean same = compound == other.compound && count == other.count && size == other.size;
        for (int i = 0; same && i < count; i++)
        {
            same = vertices[i] == other.vertices[i];
        }
        for (int i = 0; same && i < size; i++)
        {
            same = Double.compare(values[i], other.values[i]) == 0;
        }
        return same;
    }

    /**
     * Copies values.
     *
     * @param from The index of the first value.
     * @param target The array filled.
     */
    void copy(int from, double[] target)
    {
        System.arraycopy(values, from, target, 0, target.length);
    }

    /**
     * Tells whether the values are as many as the parts need.
     *
     * @return {@code true} if there is one part or more, one for a polygon, and no value missing nor left over.
     */
    boolean isComplete()
    {
        return size == expected && (compound ? count > 0 : count == 1 && vertices[0] > 0);
    }

    /**
     * Returns the number of values of a part.
     *
     * @param vertexCount The number of vertices, {@code 0} for a circle.
     * @return The number of values.
     */
    static int valueCount(int vertexCount)
    {
        return vertexCount == 0 ? CIRCLE_VALUES : vertexCount * 2;
    }

    /**
     * Checks an index.
     *
     * @param index The index.
     * @param limit The number of elements.
     * @throws IllegalArgumentException If the index is outside {@code [0, limit)}.
     */
    private static void check(int index, int limit)
    {
        if (index < 0 || index >= limit)
        {
            throw new IllegalArgumentException("Index outside [0, " + limit + "): " + index);
        }
    }
}
