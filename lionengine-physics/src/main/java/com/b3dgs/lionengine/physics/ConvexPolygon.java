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
 * A convex polygon of 3 to 8 vertices placed in world coordinates by a position and an angle (REQ-PHYS-003, ADR-0013,
 * ADR-0014, ADR-0016, ADR-0221, ADR-0222).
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
 * ({@link #getVertexX(int)}, {@link #getVertexY(int)}) are computed when the vertices or the pose are set, with
 * {@link Math#cos(double)} and {@link Math#sin(double)}; the bounds {@link #getMinX()} to {@link #getMaxY()} are those
 * of the axis-aligned box around them, for a broad phase. The local origin need not be the centroid: {@link MassData}
 * gives the center of mass. The contacts are given by {@link ContactManifold}.
 * </p>
 *
 * <p>
 * Not thread-safe; a polygon is owned by one caller at a time. No ECS, tile map or platform type.
 * </p>
 *
 * @since 11.0.0
 */
public final class ConvexPolygon
{
    /** Fewest vertices of a polygon. */
    public static final int MIN_VERTICES = 3;
    /** Most vertices of a polygon. */
    public static final int MAX_VERTICES = Hull.MAX_VERTICES;

    /** Message of a {@code null} polygon. */
    private static final String NULL_POLYGON = "Convex polygon is null";

    /** Vertices and normals. */
    private final Hull hull = new Hull();
    /** Position horizontal coordinate, in meters. */
    private double x;
    /** Position vertical coordinate, in meters. */
    private double y;
    /** Angle, in degrees. */
    private double angle;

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
        checkVertices(coordinates);
        hull.setLocal(coordinates, coordinates.length / 2);
        place(x, y, angle);
    }

    /**
     * Places the polygon, keeping its local vertices.
     *
     * @param x The position of the local origin, horizontal, in meters, finite.
     * @param y The position of the local origin, vertical, in meters, finite.
     * @param angle The angle, in degrees, counter-clockwise from {@code +X}, finite.
     * @throws IllegalArgumentException If a value is not finite; the polygon is left unchanged.
     */
    public void setPose(double x, double y, double angle)
    {
        OrientedBox.checkPose(x, y, angle);
        place(x, y, angle);
    }

    /**
     * Copies another polygon, its vertices and its pose.
     *
     * @param other The polygon copied.
     * @throws IllegalArgumentException If the polygon is {@code null}.
     */
    public void set(ConvexPolygon other)
    {
        if (other == null)
        {
            throw new IllegalArgumentException(NULL_POLYGON);
        }
        x = other.x;
        y = other.y;
        angle = other.angle;
        hull.set(other.hull);
    }

    /**
     * Returns the position horizontal coordinate.
     *
     * @return The world X of the local origin, in meters.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the position vertical coordinate.
     *
     * @return The world Y of the local origin, in meters, Y up.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the angle, as given.
     *
     * @return The angle, in degrees, counter-clockwise from {@code +X}.
     */
    public double getAngle()
    {
        return angle;
    }

    /**
     * Returns the vertex count.
     *
     * @return The vertex count, from {@code 3} to {@code 8}.
     */
    public int getVertexCount()
    {
        return hull.getCount();
    }

    /**
     * Returns the world horizontal coordinate of a vertex.
     *
     * @param index The vertex index, in the order of the local vertices.
     * @return The vertex X, in meters.
     * @throws IllegalArgumentException If the index is outside {@code [0, getVertexCount())}.
     */
    public double getVertexX(int index)
    {
        checkVertex(index);
        return hull.x[index];
    }

    /**
     * Returns the world vertical coordinate of a vertex.
     *
     * @param index The vertex index, in the order of the local vertices.
     * @return The vertex Y, in meters.
     * @throws IllegalArgumentException If the index is outside {@code [0, getVertexCount())}.
     */
    public double getVertexY(int index)
    {
        checkVertex(index);
        return hull.y[index];
    }

    /**
     * Returns the left bound of the bounding box.
     *
     * @return The smallest vertex X, in meters.
     */
    public double getMinX()
    {
        return hull.getMinX();
    }

    /**
     * Returns the right bound of the bounding box.
     *
     * @return The largest vertex X, in meters.
     */
    public double getMaxX()
    {
        return hull.getMaxX();
    }

    /**
     * Returns the bottom bound of the bounding box.
     *
     * @return The smallest vertex Y, in meters.
     */
    public double getMinY()
    {
        return hull.getMinY();
    }

    /**
     * Returns the top bound of the bounding box.
     *
     * @return The largest vertex Y, in meters.
     */
    public double getMaxY()
    {
        return hull.getMaxY();
    }

    /**
     * Describes the polygon.
     *
     * @return The pose and the vertex count.
     */
    @Override
    public String toString()
    {
        return "ConvexPolygon[x=" + x + ", y=" + y + ", angle=" + angle + ", vertices=" + hull.getCount() + "]";
    }

    /**
     * Returns the vertices and normals.
     *
     * @return The hull, owned by this polygon.
     */
    Hull getHull()
    {
        return hull;
    }

    /**
     * Places the polygon, its values checked.
     *
     * @param x The position horizontal coordinate, in meters.
     * @param y The position vertical coordinate, in meters.
     * @param angle The angle, in degrees.
     */
    private void place(double x, double y, double angle)
    {
        this.x = x;
        this.y = y;
        this.angle = angle;
        final double radians = Math.toRadians(angle);
        hull.place(x, y, Math.cos(radians), Math.sin(radians));
    }

    /**
     * Checks a vertex index.
     *
     * @param index The index.
     * @throws IllegalArgumentException If the index is outside {@code [0, getVertexCount())}.
     */
    private void checkVertex(int index)
    {
        if (index < 0 || index >= hull.getCount())
        {
            throw new IllegalArgumentException("Vertex outside [0, " + hull.getCount() + "): " + index);
        }
    }

    /**
     * Checks the local vertices of a polygon.
     *
     * @param coordinates The coordinates.
     * @throws IllegalArgumentException If they do not form a strictly convex counter-clockwise polygon of 3 to 8
     *             vertices with finite coordinates.
     */
    private static void checkVertices(double[] coordinates)
    {
        if (coordinates == null)
        {
            throw new IllegalArgumentException("Polygon coordinates are null");
        }
        final int length = coordinates.length;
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
