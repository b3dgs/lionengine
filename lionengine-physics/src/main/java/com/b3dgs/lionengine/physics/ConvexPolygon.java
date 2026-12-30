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

import com.b3dgs.lionengine.Checks;

/**
 * A convex polygon of 3 to 8 vertices placed in world coordinates by a position and an angle (REQ-PHYS-003, ADR-0013,
 * ADR-0014, ADR-0016, ADR-0221, ADR-0224, ADR-0227).
 *
 * <p>
 * A plain mutable value like {@link Box}, reused by its owner so that collision paths allocate nothing. Its vertices
 * are given once in its own coordinates ({@link #setVertices(double[])}), in meters, X right and Y up, in
 * counter-clockwise order; its pose ({@link #setPose(double, double, double)}) places them in the world: each vertex is
 * turned about the local origin by the angle, in degrees counter-clockwise from {@code +X}, then moved by the position
 * ({@link #getX()}, {@link #getY()}), in meters. The angle is kept as given, any finite value (ADR-0016). The polygon
 * covers the closed area inside its edges.
 * </p>
 *
 * <p>
 * The vertices are refused unless they form a strictly convex polygon in counter-clockwise order: every vertex
 * strictly to the left of every edge it is not an end of, so that no three vertices are on one line, no edge has a
 * length of zero, the polygon does not cross itself and its area is positive. The world vertices
 * ({@link #getVertexX(int)}, {@link #getVertexY(int)}) are computed when the vertices or the pose are set, with the
 * same bits on every platform; the bounds {@link #getMinX()} to {@link #getMaxY()} are those of the axis-aligned box
 * around them, for a broad phase. The local origin need not be the centroid: {@link MassData} gives the center of mass.
 * The contacts are given by {@link ContactManifold}, the rays by {@link Ray}.
 * </p>
 *
 * <p>
 * Not thread-safe; a polygon is owned by one caller at a time. No ECS, tile map or platform type.
 * </p>
 *
 * @since 11.0.0
 */
public final class ConvexPolygon extends ConvexShape
{
    /** Fewest vertices of a polygon. */
    public static final int MIN_VERTICES = 3;
    /** Most vertices of a polygon. */
    public static final int MAX_VERTICES = Hull.MAX_VERTICES;

    /**
     * Creates a polygon at {@code (0, 0)} with an angle of {@code 0}.
     *
     * @param coordinates The local vertices, {@code x0, y0, x1, y1, ...}, in meters, finite, from 3 to 8 vertices in
     *            counter-clockwise order forming a strictly convex polygon; copied.
     * @throws IllegalArgumentException If the coordinates are {@code null} or do not form such a polygon.
     */
    public ConvexPolygon(double[] coordinates)
    {
        super();
        setVertices(coordinates);
    }

    /**
     * Sets the local vertices, keeping the pose.
     *
     * @param coordinates The local vertices, {@code x0, y0, x1, y1, ...}, in meters, finite, from 3 to 8 vertices in
     *            counter-clockwise order forming a strictly convex polygon; copied.
     * @throws IllegalArgumentException If the coordinates are {@code null} or do not form such a polygon; the polygon
     *             is left unchanged.
     */
    public void setVertices(double[] coordinates)
    {
        Checks.notNull(coordinates, "Polygon coordinates");
        setVertices(coordinates, coordinates.length);
    }

    /**
     * Sets the local vertices from the first values of an array, keeping the pose. Allocates nothing.
     *
     * @param coordinates The local vertices, {@code x0, y0, x1, y1, ...}, in meters; copied.
     * @param length The number of values read, at most the length of the array.
     * @throws IllegalArgumentException If the values do not form a strictly convex counter-clockwise polygon of 3 to 8
     *             vertices with finite coordinates; the polygon is left unchanged.
     */
    void setVertices(double[] coordinates, int length)
    {
        checkVertices(coordinates, length);
        getHull().setLocal(coordinates, length / 2);
        place(getX(), getY(), getAngle());
    }

    /**
     * Copies another polygon, its vertices and its pose.
     *
     * @param other The polygon copied.
     * @throws IllegalArgumentException If the polygon is {@code null}.
     */
    public void set(ConvexPolygon other)
    {
        Checks.notNull(other, "Convex polygon");
        copy(other);
    }

    /**
     * Describes the polygon.
     *
     * @return The pose and the vertex count.
     */
    @Override
    public String toString()
    {
        return "ConvexPolygon[x="
               + getX()
               + SEPARATOR
               + "y="
               + getY()
               + SEPARATOR
               + "angle="
               + getAngle()
               + SEPARATOR
               + "vertices="
               + getVertexCount()
               + "]";
    }

    /**
     * Checks the local vertices of a polygon.
     *
     * @param coordinates The coordinates.
     * @param length The number of values read.
     * @throws IllegalArgumentException If they do not form a strictly convex counter-clockwise polygon of 3 to 8
     *             vertices with finite coordinates.
     */
    private static void checkVertices(double[] coordinates, int length)
    {
        if (length % 2 != 0 || length < MIN_VERTICES * 2 || length > MAX_VERTICES * 2)
        {
            throw new IllegalArgumentException("Polygon needs 3 to 8 vertices as x, y pairs: " + length + " values");
        }
        for (int i = 0; i < length; i++)
        {
            if (!Double.isFinite(coordinates[i]))
            {
                throw new IllegalArgumentException("Polygon coordinate " + i + " is not finite: " + coordinates[i]);
            }
        }
        final int count = length / 2;
        for (int i = 0; i < count; i++)
        {
            if (!isLeftOfEdge(coordinates, count, i))
            {
                throw new IllegalArgumentException("Polygon is not strictly convex in counter-clockwise order at edge "
                                                   + i);
            }
        }
    }

    /**
     * Tells whether every vertex that is not an end of an edge is strictly to the left of it.
     *
     * @param coordinates The coordinates.
     * @param count The vertex count.
     * @param edge The edge index.
     * @return {@code true} if every other vertex is strictly to the left.
     */
    private static boolean isLeftOfEdge(double[] coordinates, int count, int edge)
    {
        final int next = (edge + 1) % count;
        final double ax = coordinates[edge * 2];
        final double ay = coordinates[edge * 2 + 1];
        final double ex = coordinates[next * 2] - ax;
        final double ey = coordinates[next * 2 + 1] - ay;
        boolean left = true;
        for (int j = (next + 1) % count; j != edge && left; j = (j + 1) % count)
        {
            final double cross = ex * (coordinates[j * 2 + 1] - ay) - ey * (coordinates[j * 2] - ax);
            left = cross > 0.0;
        }
        return left;
    }
}
